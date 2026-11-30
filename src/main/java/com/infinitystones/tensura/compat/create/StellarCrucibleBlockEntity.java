package com.infinitystones.tensura.compat.create;

import com.infinitystones.tensura.registry.ModItems;
import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.foundation.item.SmartInventory;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import com.infinitystones.tensura.registry.ModMisc;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.wrapper.CombinedInvWrapper;
import net.neoforged.neoforge.items.wrapper.InvWrapper;

import javax.annotation.Nullable;
import java.util.List;
import java.util.Optional;

/**
 * Block entity for the Stellar Crucible. Consumes Create rotation within an RPM band to
 * process items through stellar fusion recipes. An Infinity Stone in the gem slot acts as
 * a permanent catalyst that determines which recipes are available and modifies outputs.
 *
 * <p>States: IDLE (no rotation or no valid input), STARTING (RPM >= MIN but below WORKING),
 * WORKING (processing at optimal speed), OVERLOADED (RPM above MAX, progress stalls),
 * COMPLETED (output ready, waiting for extraction).</p>
 */
public class StellarCrucibleBlockEntity extends KineticBlockEntity implements IHaveGoggleInformation {
    public static final int MIN_RPM = 32;
    public static final int MAX_RPM = 256;
    public static final int OPTIMAL_RPM = 128;
    public static final float BASE_STRESS = 8.0f;
    public static final float MAX_STRESS = 24.0f;

    // Inventory slots: 0=input, 1=output, 2=gem
    public static final int SLOT_INPUT = 0;
    public static final int SLOT_OUTPUT = 1;
    public static final int SLOT_GEM = 2;

    private SmartInventory inventory;
    private int progress;
    private int maxProgress;
    private MachineState state = MachineState.IDLE;
    private String activeGemId = "";
    private long cosmicEnergyAccumulated;

    // Sound tracking (server-side only triggers; actual playback is client-side)
    private boolean soundActivateFired;
    private int overloadTicks;
    private static final int OVERLOAD_THRESHOLD_TICKS = 40;

    public enum MachineState {
        IDLE, STARTING, WORKING, OVERLOADED, COMPLETED
    }

    public StellarCrucibleBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
        this.inventory = new SmartInventory(3, this)
                .allowInsertion()
                .allowExtraction()
                .whenContentsChanged(slot -> {
                    if (slot == SLOT_GEM) updateGemState();
                    notifyUpdate();
                });
        this.progress = 0;
        this.maxProgress = 200;
        this.cosmicEnergyAccumulated = 0;
        this.soundActivateFired = false;
        this.overloadTicks = 0;
    }

    @Override
    public float calculateStressApplied() {
        float rpm = Math.abs(getSpeed());
        if (rpm < 0.1f) {
            lastStressApplied = 0;
            return 0;
        }
        float ratio = Math.min(1.0f, Math.max(0.0f, (rpm - MIN_RPM) / (float) (MAX_RPM - MIN_RPM)));
        float stress = BASE_STRESS + (MAX_STRESS - BASE_STRESS) * ratio;
        lastStressApplied = stress;
        return stress;
    }

    @Override
    public void tick() {
        super.tick();
        if (level == null || level.isClientSide) return;

        float rpm = Math.abs(getSpeed());
        MachineState prevState = state;

        // No rotation → idle
        if (rpm < 0.1f) {
            state = MachineState.IDLE;
            overloadTicks = 0;
            handleSoundTransition(prevState, state);
            syncStateIfChanged(prevState);
            return;
        }

        // Overloaded: RPM above MAX
        if (rpm > MAX_RPM) {
            overloadTicks++;
            state = MachineState.OVERLOADED;
            if (overloadTicks >= OVERLOAD_THRESHOLD_TICKS && prevState != MachineState.OVERLOADED) {
                playServerSound(StellarCrucibleSounds.CRUCIBLE_OVERLOAD.get());
            }
            handleSoundTransition(prevState, state);
            syncStateIfChanged(prevState);
            return;
        }

        // Below minimum RPM
        if (rpm < MIN_RPM) {
            overloadTicks = 0;
            state = MachineState.STARTING;
            handleSoundTransition(prevState, state);
            syncStateIfChanged(prevState);
            return;
        }

        overloadTicks = 0;

        // Check if we have a gem and valid input
        ItemStack gemStack = inventory.getStackInSlot(SLOT_GEM);
        ItemStack inputStack = inventory.getStackInSlot(SLOT_INPUT);
        ItemStack outputStack = inventory.getStackInSlot(SLOT_OUTPUT);

        if (gemStack.isEmpty() || !isInfinityStone(gemStack)) {
            state = MachineState.IDLE;
            handleSoundTransition(prevState, state);
            syncStateIfChanged(prevState);
            return;
        }

        if (inputStack.isEmpty()) {
            state = MachineState.IDLE;
            handleSoundTransition(prevState, state);
            syncStateIfChanged(prevState);
            return;
        }

        // Try to find a matching recipe
        Optional<RecipeHolder<StellarFusionRecipe>> recipeOpt = findMatchingRecipe(inputStack, gemStack);
        if (recipeOpt.isEmpty()) {
            state = MachineState.IDLE;
            handleSoundTransition(prevState, state);
            syncStateIfChanged(prevState);
            return;
        }

        StellarFusionRecipe recipe = recipeOpt.get().value();

        // Check minimum RPM requirement
        if (rpm < recipe.getMinimumRPM()) {
            state = MachineState.STARTING;
            handleSoundTransition(prevState, state);
            syncStateIfChanged(prevState);
            return;
        }

        // Check output space
        if (!canOutput(recipe, outputStack)) {
            state = MachineState.COMPLETED;
            handleSoundTransition(prevState, state);
            syncStateIfChanged(prevState);
            return;
        }

        // Processing
        if (maxProgress != recipe.getProcessingDuration()) {
            maxProgress = recipe.getProcessingDuration();
            progress = 0;
        }

        float speedMultiplier = rpm / (float) OPTIMAL_RPM;
        progress += Math.max(1, (int) (speedMultiplier * 2));

        // Accumulate cosmic energy while working
        cosmicEnergyAccumulated += (long) Math.max(1, speedMultiplier);

        if (progress >= maxProgress) {
            completeRecipe(recipe, inputStack);
            progress = 0;
            state = MachineState.COMPLETED;
            playServerSound(StellarCrucibleSounds.CRUCIBLE_COMPLETE.get());
        } else {
            state = MachineState.WORKING;
        }

        handleSoundTransition(prevState, state);
        syncStateIfChanged(prevState);
    }

    /**
     * Server-side sound trigger. Plays a one-shot sound at the block position.
     * Looping hum sounds are managed entirely on the client side via StellarCrucibleSoundInstance.
     */
    private void playServerSound(SoundEvent event) {
        if (level == null || level.isClientSide) return;
        level.playSound(null, worldPosition, event, SoundSource.BLOCKS, 0.45F, 1.0F);
    }

    /**
     * Handle one-shot sound effects on state transitions. The looping hum is client-side only.
     */
    private void handleSoundTransition(MachineState from, MachineState to) {
        if (from == to) return;

        // Activate: entering WORKING from non-working state
        if (to == MachineState.WORKING && from != MachineState.WORKING) {
            if (!soundActivateFired) {
                playServerSound(StellarCrucibleSounds.CRUCIBLE_ACTIVATE.get());
                soundActivateFired = true;
            }
        }

        // Shutdown: leaving any active state to IDLE
        if (to == MachineState.IDLE && from != MachineState.IDLE) {
            playServerSound(StellarCrucibleSounds.CRUCIBLE_SHUTDOWN.get());
            soundActivateFired = false;
        }

        // Beam sound when starting to work (recipe processing begins)
        if (to == MachineState.WORKING && (from == MachineState.STARTING || from == MachineState.IDLE)) {
            playServerSound(StellarCrucibleSounds.CRUCIBLE_BEAM.get());
        }

        // Reset activate flag when going back to idle
        if (to == MachineState.IDLE) {
            soundActivateFired = false;
        }
    }

    /**
     * Client-side particle spawning. Called from the renderer or a client tick handler.
     * This method is safe to call from either side but only produces particles on the client.
     */
    public void spawnParticlesForState() {
        if (level == null || !level.isClientSide) return;

        switch (state) {
            case STARTING -> {
                // Stardust rising gently from the base
                for (int i = 0; i < 2; i++) {
                    double dx = worldPosition.getX() + (level.random.nextDouble() - 0.5) * 0.6;
                    double dy = worldPosition.getY() + 0.2 + level.random.nextDouble() * 0.3;
                    double dz = worldPosition.getZ() + (level.random.nextDouble() - 0.5) * 0.6;
                    level.addParticle(ModMisc.STARDUST_SUCK.get(), dx, dy, dz, 0, 0.02, 0);
                }
            }
            case WORKING -> {
                // Colored sparks flying outward from rings
                for (int i = 0; i < 3; i++) {
                    double angle = level.random.nextDouble() * Math.PI * 2;
                    double radius = 0.4 + level.random.nextDouble() * 0.3;
                    double dx = worldPosition.getX() + 0.5 + Math.cos(angle) * radius;
                    double dy = worldPosition.getY() + 0.5 + (level.random.nextDouble() - 0.5) * 0.4;
                    double dz = worldPosition.getZ() + 0.5 + Math.sin(angle) * radius;
                    level.addParticle(ModMisc.SPARK_COLORED.get(), dx, dy, dz,
                            Math.cos(angle) * 0.02, 0.01, Math.sin(angle) * 0.02);
                }
                // Plasma orbiting the mini-star
                if (level.random.nextInt(3) == 0) {
                    level.addParticle(ModMisc.PLASMA_ORBIT.get(),
                            worldPosition.getX() + 0.5, worldPosition.getY() + 0.75, worldPosition.getZ() + 0.5,
                            0, 0, 0);
                }
                // Stardust being sucked toward center
                if (level.random.nextInt(4) == 0) {
                    level.addParticle(ModMisc.STARDUST_SUCK.get(),
                            worldPosition.getX(), worldPosition.getY() + 0.5, worldPosition.getZ(),
                            0, 0, 0);
                }
            }
            case OVERLOADED -> {
                // Incandescent embers falling from overheated rings
                for (int i = 0; i < 4; i++) {
                    double dx = worldPosition.getX() + 0.5 + (level.random.nextDouble() - 0.5) * 0.8;
                    double dy = worldPosition.getY() + 0.8 + level.random.nextDouble() * 0.3;
                    double dz = worldPosition.getZ() + 0.5 + (level.random.nextDouble() - 0.5) * 0.8;
                    level.addParticle(ModMisc.EMBER_DROP.get(), dx, dy, dz,
                            (level.random.nextDouble() - 0.5) * 0.02, -0.01, (level.random.nextDouble() - 0.5) * 0.02);
                }
            }
            case COMPLETED -> {
                // Brief burst of colored sparks on completion
                if (level.random.nextInt(8) == 0) {
                    for (int i = 0; i < 5; i++) {
                        double angle = level.random.nextDouble() * Math.PI * 2;
                        double dx = worldPosition.getX() + 0.5 + Math.cos(angle) * 0.2;
                        double dy = worldPosition.getY() + 0.75;
                        double dz = worldPosition.getZ() + 0.5 + Math.sin(angle) * 0.2;
                        level.addParticle(ModMisc.SPARK_COLORED.get(), dx, dy, dz,
                                Math.cos(angle) * 0.04, 0.03, Math.sin(angle) * 0.04);
                    }
                }
            }
            default -> { /* IDLE: no particles */ }
        }
    }

    private void syncStateIfChanged(MachineState prevState) {
        if (prevState != state) {
            updateBlockState();
            notifyUpdate();
        }
    }

    private void updateBlockState() {
        if (level == null) return;
        BlockState current = getBlockState();
        boolean shouldBeActive = state == MachineState.WORKING || state == MachineState.COMPLETED;
        boolean shouldBeOverloaded = state == MachineState.OVERLOADED;
        if (current.getValue(StellarCrucibleBlock.ACTIVE) != shouldBeActive
                || current.getValue(StellarCrucibleBlock.OVERLOADED) != shouldBeOverloaded) {
            level.setBlockAndUpdate(worldPosition, current
                    .setValue(StellarCrucibleBlock.ACTIVE, shouldBeActive)
                    .setValue(StellarCrucibleBlock.OVERLOADED, shouldBeOverloaded));
        }
    }

    private boolean isInfinityStone(ItemStack stack) {
        Item item = stack.getItem();
        return item == ModItems.SPACE_STONE.get()
                || item == ModItems.TIME_STONE.get()
                || item == ModItems.POWER_STONE.get()
                || item == ModItems.REALITY_STONE.get()
                || item == ModItems.SOUL_STONE.get()
                || item == ModItems.MIND_STONE.get();
    }

    private void updateGemState() {
        ItemStack gemStack = inventory.getStackInSlot(SLOT_GEM);
        if (gemStack.isEmpty()) {
            activeGemId = "";
        } else {
            activeGemId = gemStack.getItem().builtInRegistryHolder().key().location().toString();
        }
    }

    @SuppressWarnings("unchecked")
    private Optional<RecipeHolder<StellarFusionRecipe>> findMatchingRecipe(ItemStack input, ItemStack gem) {
        if (level == null) return Optional.empty();
        for (var holder : level.getRecipeManager().getAllRecipesFor(InfinityRecipeTypes.STELLAR_FUSION.getType())) {
            StellarFusionRecipe recipe = (StellarFusionRecipe) holder.value();
            if (recipe.matchesWithGem(input, gem)) {
                return Optional.of((RecipeHolder<StellarFusionRecipe>) (RecipeHolder<?>) holder);
            }
        }
        return Optional.empty();
    }

    private boolean canOutput(StellarFusionRecipe recipe, ItemStack currentOutput) {
        ItemStack result = recipe.getResultItem(level.registryAccess());
        if (currentOutput.isEmpty()) return true;
        if (!ItemStack.isSameItemSameComponents(currentOutput, result)) return false;
        return currentOutput.getCount() + result.getCount() <= currentOutput.getMaxStackSize();
    }

    private void completeRecipe(StellarFusionRecipe recipe, ItemStack input) {
        input.shrink(1);
        if (input.isEmpty()) {
            inventory.setStackInSlot(SLOT_INPUT, ItemStack.EMPTY);
        }
        ItemStack result = recipe.getResultItem(level.registryAccess());
        ItemStack currentOutput = inventory.getStackInSlot(SLOT_OUTPUT);
        if (currentOutput.isEmpty()) {
            inventory.setStackInSlot(SLOT_OUTPUT, result.copy());
        } else {
            currentOutput.grow(result.getCount());
        }
    }

    public SmartInventory getInventory() { return inventory; }
    public MachineState getMachineState() { return state; }
    public int getProgress() { return progress; }
    public int getMaxProgress() { return maxProgress; }
    public float getProgressRatio() { return maxProgress > 0 ? (float) progress / maxProgress : 0; }
    public long getCosmicEnergyAccumulated() { return cosmicEnergyAccumulated; }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        tooltip.add(Component.translatable("tooltip.infinity.stellar_crucible.title")
                .withStyle(ChatFormatting.AQUA));
        tooltip.add(Component.translatable("tooltip.infinity.stellar_crucible.state",
                        Component.translatable("tooltip.infinity.stellar_crucible.state." + state.name().toLowerCase()))
                .withStyle(ChatFormatting.GRAY));

        float rpm = Math.abs(getSpeed());
        tooltip.add(Component.translatable("tooltip.infinity.stellar_crucible.rpm",
                        String.format("%.1f", rpm))
                .withStyle(ChatFormatting.WHITE));
        tooltip.add(Component.translatable("tooltip.infinity.stellar_crucible.rpm_band",
                        MIN_RPM, MAX_RPM)
                .withStyle(ChatFormatting.DARK_GRAY));

        tooltip.add(Component.translatable("tooltip.infinity.stellar_crucible.stress",
                        String.format("%.1f", lastStressApplied))
                .withStyle(ChatFormatting.YELLOW));

        if (state == MachineState.WORKING && maxProgress > 0) {
            int pct = (int) (getProgressRatio() * 100);
            tooltip.add(Component.translatable("tooltip.infinity.stellar_crucible.progress", pct)
                    .withStyle(ChatFormatting.GREEN));
        }

        if (cosmicEnergyAccumulated > 0) {
            tooltip.add(Component.translatable("tooltip.infinity.stellar_crucible.cosmic_energy",
                            cosmicEnergyAccumulated)
                    .withStyle(ChatFormatting.DARK_PURPLE));
        }

        ItemStack gemStack = inventory.getStackInSlot(SLOT_GEM);
        if (!gemStack.isEmpty()) {
            tooltip.add(Component.translatable("tooltip.infinity.stellar_crucible.gem",
                            gemStack.getHoverName())
                    .withStyle(ChatFormatting.LIGHT_PURPLE));
        }

        return true;
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        tag.put("Inventory", inventory.serializeNBT(registries));
        tag.putInt("Progress", progress);
        tag.putInt("MaxProgress", maxProgress);
        tag.putString("State", state.name());
        tag.putString("ActiveGem", activeGemId);
        tag.putLong("CosmicEnergy", cosmicEnergyAccumulated);
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        if (tag.contains("Inventory")) {
            inventory.deserializeNBT(registries, tag.getCompound("Inventory"));
        }
        progress = tag.getInt("Progress");
        maxProgress = tag.getInt("MaxProgress");
        if (tag.contains("State")) {
            try {
                state = MachineState.valueOf(tag.getString("State"));
            } catch (IllegalArgumentException e) {
                state = MachineState.IDLE;
            }
        }
        activeGemId = tag.getString("ActiveGem");
        cosmicEnergyAccumulated = tag.getLong("CosmicEnergy");
    }

    /**
     * Expose inventory as IItemHandler for NeoForge capability system.
     * Side-aware: bottom extracts output only, top/sides insert into input/gem slots.
     */
    @Nullable
    public IItemHandler getItemHandlerCapability(@Nullable Direction side) {
        InvWrapper inv = new InvWrapper(inventory);
        if (side == Direction.DOWN) {
            // Bottom: only allow extraction from output slot
            return new SlotFilteredHandler(inv, SLOT_OUTPUT);
        }
        // Top and sides: full access (SmartInventory already enforces slot restrictions)
        return inv;
    }

    /**
     * Simple IItemHandler wrapper that restricts access to a single slot.
     * Used for bottom-side extraction (output only).
     */
    private static class SlotFilteredHandler implements IItemHandler {
        private final InvWrapper parent;
        private final int allowedSlot;

        SlotFilteredHandler(InvWrapper parent, int allowedSlot) {
            this.parent = parent;
            this.allowedSlot = allowedSlot;
        }

        @Override public int getSlots() { return 1; }
        @Override public ItemStack getStackInSlot(int slot) {
            return slot == 0 ? parent.getStackInSlot(allowedSlot) : ItemStack.EMPTY;
        }
        @Override public int getSlotLimit(int slot) {
            return slot == 0 ? parent.getSlotLimit(allowedSlot) : 0;
        }
        @Override public boolean isItemValid(int slot, ItemStack stack) {
            return false; // Output-only: no insertion from bottom
        }
        @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            return stack; // Reject all inserts from bottom
        }
        @Override public ItemStack extractItem(int slot, int amount, boolean simulate) {
            return slot == 0 ? parent.extractItem(allowedSlot, amount, simulate) : ItemStack.EMPTY;
        }
    }
}