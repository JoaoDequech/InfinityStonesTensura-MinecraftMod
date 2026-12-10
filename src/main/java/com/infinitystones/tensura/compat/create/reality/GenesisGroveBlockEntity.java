package com.infinitystones.tensura.compat.create.reality;

import com.infinitystones.tensura.compat.create.CreateItems;
import com.infinitystones.tensura.compat.create.space.DustFluid;
import com.infinitystones.tensura.compat.create.space.DustTank;
import com.infinitystones.tensura.compat.create.space.SocketIndex;
import com.infinitystones.tensura.skill.Stone;
import com.mojang.authlib.GameProfile;
import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.BoneMealItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.items.IItemHandler;

import java.util.List;
import java.util.UUID;

/**
 * Genesis Grove: every pulse, the plants around it ({@link #RADIUS} blocks, one layer up or down) take a burst of
 * growth, the way bone meal works, as many times as the pulse is strong. It acts as the player who placed it (a fake
 * player with their name), so land-claim mods that guard bone meal keep it out of land that is not theirs.
 * 32 RPM from below; 1 Aether Dust feeds 4 pulses; a seated Reality Stone nearby feeds all.
 */
public class GenesisGroveBlockEntity extends KineticBlockEntity implements IHaveGoggleInformation {
    public static final int RADIUS = 4, MIN_RPM = 32, AETHER_MAX = 64, PULSE = 80, PULSES_PER_DUST = 4;
    /** Bonemealable blocks it leaves alone (spreaders: grass, moss, nylium...). */
    public static final net.minecraft.tags.TagKey<net.minecraft.world.level.block.Block> IGNORE =
            net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.BLOCK, com.infinitystones.tensura.InfinityStones.id("grove_ignore"));
    private int aether, timer, pulses, lastPulse = -1000;
    private boolean socket;
    private UUID owner;
    private String ownerName = "";

    public GenesisGroveBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) { super(type, pos, state); }

    void setOwner(UUID id, String name) { owner = id; ownerName = name; setChanged(); }
    public int aether() { return aether; }
    public boolean socketPowered() { return socket; }
    private float rpm() { return socket ? 128 : Math.abs(getSpeed()); }
    public boolean running() { return rpm() >= MIN_RPM && (socket || aether > 0); }
    /** Ticks since the last growth pulse (client draws the wave from it). */
    public int sincePulse() { return level == null ? 1000 : (int) (level.getGameTime() - lastPulse); }

    @Override
    public float calculateStressApplied() {
        float impact = socket ? 0 : 8;
        lastStressApplied = impact;
        return impact;
    }

    @Override
    public void tick() {
        super.tick();
        if (level == null || level.isClientSide) return;
        if (level.getGameTime() % 20 == 0) {
            boolean s = SocketIndex.powered(level, worldPosition, Stone.REALITY);
            if (s != socket) { socket = s; if (hasNetwork()) getOrCreateNetwork().updateStressFor(this, calculateStressApplied()); sendData(); }
        }
        if (!running()) { timer = 0; return; }
        timer += Math.max(1, (int) (rpm() / 32));
        if (timer < PULSE) return;
        timer = 0;
        pulse((ServerLevel) level);
    }

    private void pulse(ServerLevel sl) {
        var fake = FakePlayerFactory.get(sl, new GameProfile(owner == null ? UUID.nameUUIDFromBytes("infinity_grove".getBytes()) : owner, ownerName.isEmpty() ? "[Genesis Grove]" : ownerName));
        int strength = rpm() >= 128 ? 3 : rpm() >= 64 ? 2 : 1, grown = 0;
        for (BlockPos p : BlockPos.betweenClosed(worldPosition.offset(-RADIUS, -1, -RADIUS), worldPosition.offset(RADIUS, 1, RADIUS))) {
            BlockState st = sl.getBlockState(p);
            if (!(st.getBlock() instanceof BonemealableBlock b) || st.is(IGNORE)) continue;   // never spreads grass, moss or nylium over the land
            if (!b.isValidBonemealTarget(sl, p, st)) continue;
            BlockPos at = p.immutable();
            boolean any = false;
            for (int k = 0; k < strength; k++) {
                if (!BoneMealItem.applyBonemeal(new ItemStack(Items.BONE_MEAL), sl, at, fake)) break;
                any = true;
            }
            if (any) {
                grown++;
                sl.sendParticles(UncrafterBlockEntity.CRIMSON, at.getX() + 0.5, at.getY() + 0.6, at.getZ() + 0.5, 6, 0.3, 0.3, 0.3, 0.02);
                sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, at.getX() + 0.5, at.getY() + 0.6, at.getZ() + 0.5, 3, 0.3, 0.3, 0.3, 0);
            }
        }
        if (grown == 0) return;                                 // nothing left to grow: no pulse, no cost
        if (!socket && ++pulses >= PULSES_PER_DUST) { pulses = 0; aether--; }
        lastPulse = (int) sl.getGameTime();
        sl.playSound(null, worldPosition, RealitySounds.GROVE_PULSE.get(), SoundSource.BLOCKS, 0.7F, 0.95F + sl.random.nextFloat() * 0.1F);
        setChanged(); sendData();
    }

    void addAether(ItemStack st) {
        int n = Math.min(st.getCount(), AETHER_MAX - aether);
        if (n <= 0) return;
        aether += n; st.shrink(n); setChanged(); sendData();
    }

    public final DustTank tank = new DustTank(() -> aether, v -> { aether = Math.max(0, Math.min(AETHER_MAX, v)); setChanged(); sendData(); },
            AETHER_MAX, true, false, () -> DustFluid.AETHER_SOURCE.get());

    public final IItemHandler handler = new IItemHandler() {
        @Override public int getSlots() { return 1; }
        @Override public ItemStack getStackInSlot(int s) { return aether == 0 ? ItemStack.EMPTY : new ItemStack(CreateItems.AETHER_DUST.get(), aether); }
        @Override public int getSlotLimit(int s) { return AETHER_MAX; }
        @Override public boolean isItemValid(int s, ItemStack st) { return st.is(CreateItems.AETHER_DUST.get()); }
        @Override public ItemStack insertItem(int s, ItemStack st, boolean sim) {
            if (!st.is(CreateItems.AETHER_DUST.get())) return st;
            int n = Math.min(st.getCount(), AETHER_MAX - aether);
            if (n <= 0) return st;
            if (!sim) { aether += n; setChanged(); sendData(); }
            return st.copyWithCount(st.getCount() - n);
        }
        @Override public ItemStack extractItem(int s, int n, boolean sim) { return ItemStack.EMPTY; }
    };

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean sneaking) {
        tooltip.add(Component.literal("    ").append(Component.translatable("block.infinity.genesis_grove")).withStyle(ChatFormatting.RED));
        tooltip.add(Component.literal("    ").append(Component.translatable("infinity.genesis_grove.goggles.area", RADIUS * 2 + 1)).withStyle(ChatFormatting.GRAY));
        if (socket) tooltip.add(Component.literal("    ").append(Component.translatable("infinity.machine.socket")).withStyle(ChatFormatting.LIGHT_PURPLE));
        else tooltip.add(Component.literal("    ").append(Component.translatable("infinity.reality_fan.goggles.aether", aether, AETHER_MAX)).withStyle(aether > 0 ? ChatFormatting.RED : ChatFormatting.DARK_RED));
        super.addToGoggleTooltip(tooltip, sneaking);
        return true;
    }

    @Override
    public void write(CompoundTag tag, HolderLookup.Provider reg, boolean client) {
        super.write(tag, reg, client);
        tag.putInt("Aether", aether); tag.putInt("Pulses", pulses); tag.putInt("LastPulse", lastPulse); tag.putBoolean("Socket", socket);
        if (owner != null) { tag.putUUID("Owner", owner); tag.putString("OwnerName", ownerName); }
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider reg, boolean client) {
        super.read(tag, reg, client);
        aether = tag.getInt("Aether"); pulses = tag.getInt("Pulses"); lastPulse = tag.getInt("LastPulse"); socket = tag.getBoolean("Socket");
        owner = tag.hasUUID("Owner") ? tag.getUUID("Owner") : null; ownerName = tag.getString("OwnerName");
    }
}
