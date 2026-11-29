package com.infinitystones.tensura.compat.create;

import com.infinitystones.tensura.registry.ModItems;
import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.foundation.item.SmartInventory;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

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

        if (rpm < 0.1f) {
            state = MachineState.IDLE;
            syncStateIfChanged(prevState);
            return;
        }

        if (rpm > MAX_RPM) {
            state = MachineState.OVERLOADED;
            syncStateIfChanged(prevState);
            return;
        }

        if (rpm < MIN_RPM) {
            state = MachineState.STARTING;
            syncStateIfChanged(prevState);
            return;
        }

        // Check if we have a gem and valid input
        ItemStack gemStack = inventory.getStackInSlot(SLOT_GEM);
        ItemStack inputStack = inventory.getStackInSlot(SLOT_INPUT);
        ItemStack outputStack = inventory.getStackInSlot(SLOT_OUTPUT);

        if (gemStack.isEmpty() || !isInfinityStone(gemStack)) {
            state = MachineState.IDLE;
            syncStateIfChanged(prevState);
            return;
        }

        if (inputStack.isEmpty()) {
            state = MachineState.IDLE;
            syncStateIfChanged(prevState);
            return;
        }

        // Try to find a matching recipe
        Optional<RecipeHolder<StellarFusionRecipe>> recipeOpt = findMatchingRecipe(inputStack, gemStack);
        if (recipeOpt.isEmpty()) {
            state = MachineState.IDLE;
            syncStateIfChanged(prevState);
            return;
        }

        StellarFusionRecipe recipe = recipeOpt.get().value();

        // Check minimum RPM requirement
        if (rpm < recipe.getMinimumRPM()) {
            state = MachineState.STARTING;
            syncStateIfChanged(prevState);
            return;
        }

        // Check output space
        if (!canOutput(recipe, outputStack)) {
            state = MachineState.COMPLETED;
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

        if (progress >= maxProgress) {
            completeRecipe(recipe, inputStack);
            progress = 0;
            state = MachineState.COMPLETED;
        } else {
            state = MachineState.WORKING;
        }

        syncStateIfChanged(prevState);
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

    public SmartInventory getInventory() {
        return inventory;
    }

    public MachineState getMachineState() {
        return state;
    }

    public int getProgress() {
        return progress;
    }

    public int getMaxProgress() {
        return maxProgress;
    }

    public float getProgressRatio() {
        return maxProgress > 0 ? (float) progress / maxProgress : 0;
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        tooltip.add(Component.translatable("tooltip.infinity.stellar_crucible.title")
                .withStyle(ChatFormatting.AQUA));
        tooltip.add(Component.translatable("tooltip.infinity.stellar_crucible.state",
                        Component.translatable("tooltip.infinity.stellar_crucible.state." + state.name().toLowerCase()))
                .withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.infinity.stellar_crucible.rpm",
                        String.format("%.1f", Math.abs(getSpeed())))
                .withStyle(ChatFormatting.WHITE));
        tooltip.add(Component.translatable("tooltip.infinity.stellar_crucible.stress",
                        String.format("%.1f", lastStressApplied))
                .withStyle(ChatFormatting.YELLOW));
        if (state == MachineState.WORKING && maxProgress > 0) {
            int pct = (int) (getProgressRatio() * 100);
            tooltip.add(Component.translatable("tooltip.infinity.stellar_crucible.progress", pct)
                    .withStyle(ChatFormatting.GREEN));
        }
        if (!activeGemId.isEmpty()) {
            tooltip.add(Component.translatable("tooltip.infinity.stellar_crucible.gem", activeGemId)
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
    }
}