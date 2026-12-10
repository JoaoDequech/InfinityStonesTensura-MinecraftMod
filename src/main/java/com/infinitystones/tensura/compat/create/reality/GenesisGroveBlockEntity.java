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
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.items.IItemHandler;

import java.util.List;
import java.util.UUID;

/**
 * Genesis Grove: every pulse speeds up everything that grows around it (9x9, one layer down to two up): bone meal
 * where it works (crops, saplings into trees, mushrooms, bamboo...), extra growth ticks where it does not (cane,
 * cactus, nether wart, chorus, vines). Ripe crops are reaped and replanted at once, like Create's harvester, and the
 * harvest goes into any inventory touching it (chest, vault...) or waits in its 9-stack store; nothing is dropped. It acts as its owner, so land claims keep it out.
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

    private final it.unimi.dsi.fastutil.longs.Long2BooleanOpenHashMap claims = new it.unimi.dsi.fastutil.longs.Long2BooleanOpenHashMap();

    private void pulse(ServerLevel sl) {
        var fake = FakePlayerFactory.get(sl, new GameProfile(owner == null ? UUID.nameUUIDFromBytes("infinity_grove".getBytes()) : owner, ownerName.isEmpty() ? "[Genesis Grove]" : ownerName));
        flush(sl);                                               // empty the store first so there is room to reap
        if (sl.getGameTime() % 1200 < PULSE) claims.clear();     // claims can change: re-ask once a minute
        int strength = rpm() >= 128 ? 3 : rpm() >= 64 ? 2 : 1, grown = 0, reaped = 0;
        for (BlockPos p : BlockPos.betweenClosed(worldPosition.offset(-RADIUS, -1, -RADIUS), worldPosition.offset(RADIUS, 2, RADIUS))) {
            BlockState st = sl.getBlockState(p);
            if (st.isAir() || st.is(IGNORE)) continue;
            BlockPos at = p.immutable();
            // ripe crops: reap and replant at once (keeps one seed back for the new plant)
            BlockState replant = replanted(st);
            if (replant != null) {
                if (!room()) continue;
                // claims checked directly (cached per chunk); a fake BreakEvent makes other mods act on the crop
                if (owner != null && !com.infinitystones.tensura.skill.ability.extra.Terrain.may(owner, sl.getServer().getPlayerList().getPlayer(owner), sl, at, claims)) continue;
                List<ItemStack> drops = net.minecraft.world.level.block.Block.getDrops(st, sl, at, null, fake, ItemStack.EMPTY);
                Item seed = st.getBlock().getCloneItemStack(sl, at, st).getItem();
                for (ItemStack d : drops) if (d.is(seed)) { d.shrink(1); break; }
                for (ItemStack d : drops) {
                    if (d.isEmpty()) continue;
                    // the harvest flies into the grove (count 0: the offsets are the particle's velocity)
                    Vec3 v = Vec3.atCenterOf(worldPosition).subtract(Vec3.atCenterOf(at)).scale(0.12);
                    sl.sendParticles(new net.minecraft.core.particles.ItemParticleOption(ParticleTypes.ITEM, d), at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5, 0, v.x, v.y + 0.15, v.z, 1);
                    store(d);
                }
                sl.setBlock(at, replant, 3);
                sl.sendParticles(ParticleTypes.COMPOSTER, at.getX() + 0.5, at.getY() + 0.3, at.getZ() + 0.5, 4, 0.2, 0.1, 0.2, 0);
                reaped++;
                continue;
            }
            boolean any = false;
            if (st.getBlock() instanceof BonemealableBlock b && b.isValidBonemealTarget(sl, at, st)) {
                for (int k = 0; k < strength; k++) {
                    if (!BoneMealItem.applyBonemeal(new ItemStack(Items.BONE_MEAL), sl, at, fake)) break;
                    any = true;
                }
            } else if (st.isRandomlyTicking() && grows(st)) {
                // plants bone meal does not touch (cane, cactus, nether wart, chorus, vines...): extra growth ticks
                BlockState up0 = sl.getBlockState(at.above());
                for (int k = 0; k < strength * 4; k++) {
                    BlockState now = sl.getBlockState(at);
                    if (!now.isRandomlyTicking()) break;
                    now.randomTick(sl, at, sl.random);
                }
                any = !sl.getBlockState(at).equals(st) || !sl.getBlockState(at.above()).equals(up0);
            }
            if (any) {
                grown++;
                sl.sendParticles(UncrafterBlockEntity.CRIMSON, at.getX() + 0.5, at.getY() + 0.6, at.getZ() + 0.5, 6, 0.3, 0.3, 0.3, 0.02);
                sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, at.getX() + 0.5, at.getY() + 0.6, at.getZ() + 0.5, 3, 0.3, 0.3, 0.3, 0);
            }
        }
        if (reaped > 0) flush(sl);
        if (grown == 0 && reaped == 0) return;                   // nothing left to grow or reap: no pulse, no cost
        if (!socket && ++pulses >= PULSES_PER_DUST) { pulses = 0; aether--; }
        lastPulse = (int) sl.getGameTime();
        sl.playSound(null, worldPosition, RealitySounds.GROVE_PULSE.get(), SoundSource.BLOCKS, 0.7F, 0.95F + sl.random.nextFloat() * 0.1F);
        setChanged(); sendData();
    }

    /** Plants that grow on random ticks without bone meal. */
    private static boolean grows(BlockState st) {
        var b = st.getBlock();
        return b instanceof net.minecraft.world.level.block.SugarCaneBlock || b instanceof net.minecraft.world.level.block.CactusBlock
                || b instanceof net.minecraft.world.level.block.NetherWartBlock || b instanceof net.minecraft.world.level.block.ChorusFlowerBlock
                || b instanceof net.minecraft.world.level.block.VineBlock || b instanceof net.minecraft.world.level.block.GrowingPlantHeadBlock
                || b instanceof net.minecraft.world.level.block.BushBlock;
    }

    /** The replanted state if this is a ripe crop (age reset), else null. Cocoa keeps its facing, berries keep a stub. */
    private static BlockState replanted(BlockState st) {
        var b = st.getBlock();
        if (b instanceof net.minecraft.world.level.block.CropBlock c) return c.isMaxAge(st) ? c.getStateForAge(0) : null;
        if (b instanceof net.minecraft.world.level.block.NetherWartBlock) return st.getValue(net.minecraft.world.level.block.NetherWartBlock.AGE) == 3 ? st.setValue(net.minecraft.world.level.block.NetherWartBlock.AGE, 0) : null;
        if (b instanceof net.minecraft.world.level.block.CocoaBlock) return st.getValue(net.minecraft.world.level.block.CocoaBlock.AGE) == 2 ? st.setValue(net.minecraft.world.level.block.CocoaBlock.AGE, 0) : null;
        if (b instanceof net.minecraft.world.level.block.SweetBerryBushBlock) return st.getValue(net.minecraft.world.level.block.SweetBerryBushBlock.AGE) == 3 ? st.setValue(net.minecraft.world.level.block.SweetBerryBushBlock.AGE, 1) : null;
        return null;
    }

    /** The harvest store: 9 stacks, emptied by funnels, chutes or hoppers (or popped out when the block breaks). */
    private final ItemStack[] store = new ItemStack[9];
    { java.util.Arrays.fill(store, ItemStack.EMPTY); }

    /** What did not fit in the store: kept (never dropped in the world); reaping waits until it is gone. */
    private final List<ItemStack> overflow = new java.util.ArrayList<>();

    private boolean room() {
        if (!overflow.isEmpty()) return false;
        for (ItemStack s : store) if (s.isEmpty() || s.getCount() < s.getMaxStackSize() / 2) return true;
        return false;
    }

    private void store(ItemStack d) {
        for (int i = 0; i < store.length && !d.isEmpty(); i++) {
            if (store[i].isEmpty()) { store[i] = d.copy(); d.setCount(0); }
            else if (ItemStack.isSameItemSameComponents(store[i], d)) { int n = Math.min(d.getCount(), store[i].getMaxStackSize() - store[i].getCount()); store[i].grow(n); d.shrink(n); }
        }
        if (!d.isEmpty()) overflow.add(d.copy());
    }

    /** Inventories picked with the item before placing (Create arm style); harvest goes there first. */
    private final List<BlockPos> targets = new java.util.ArrayList<>();
    /** Last inventory that got harvest, and when (synced: the renderer flies an orb there). */
    private BlockPos sentTo = null;
    private long sentAt = -100;
    public BlockPos sentTo() { return sentTo; }
    public float sinceSent(float pt) { return level == null ? 999 : level.getGameTime() - sentAt + pt; }
    private int held() { int n = 0; for (ItemStack x : store) n += x.getCount(); for (ItemStack x : overflow) n += x.getCount(); return n; }

    void setTargets(List<BlockPos> t) { targets.clear(); targets.addAll(t); setChanged(); sendData(); }
    public List<BlockPos> targets() { return targets; }

    /** Pushes the harvest into the picked inventories, then into any inventory touching the grove (chest, vaults, funnels...). */
    private void flush(ServerLevel sl) {
        List<net.neoforged.neoforge.items.IItemHandler> outs = new java.util.ArrayList<>();
        List<BlockPos> where = new java.util.ArrayList<>();
        for (BlockPos t : targets) if (sl.isLoaded(t)) {
            var h = sl.getCapability(net.neoforged.neoforge.capabilities.Capabilities.ItemHandler.BLOCK, t, null);
            if (h == null) h = sl.getCapability(net.neoforged.neoforge.capabilities.Capabilities.ItemHandler.BLOCK, t, net.minecraft.core.Direction.UP);
            if (h != null) { outs.add(h); where.add(t); }
        }
        for (var dir : net.minecraft.core.Direction.values()) {
            var h = sl.getCapability(net.neoforged.neoforge.capabilities.Capabilities.ItemHandler.BLOCK, worldPosition.relative(dir), dir.getOpposite());
            if (h != null) { outs.add(h); where.add(worldPosition.relative(dir)); }
        }
        for (int o = 0; o < outs.size(); o++) {
            var h = outs.get(o);
            if (h == handler) continue;
            int before = held();
            for (int i = 0; i < store.length; i++) if (!store[i].isEmpty()) store[i] = net.neoforged.neoforge.items.ItemHandlerHelper.insertItem(h, store[i], false);
            overflow.replaceAll(x -> net.neoforged.neoforge.items.ItemHandlerHelper.insertItem(h, x, false));
            overflow.removeIf(ItemStack::isEmpty);
            if (held() < before && !where.get(o).equals(sentTo)) { sentTo = where.get(o); }
            if (held() < before) { sentAt = sl.getGameTime(); sendData(); }      // clients fly a red orb to that inventory
        }
        for (ItemStack o : List.copyOf(overflow)) { overflow.remove(o); store(o); }   // back into the store if room opened
    }

    List<ItemStack> harvest() { var l = new java.util.ArrayList<>(java.util.Arrays.stream(store).filter(x -> !x.isEmpty()).toList()); l.addAll(overflow); return l; }

    void addAether(ItemStack st) {
        int n = Math.min(st.getCount(), AETHER_MAX - aether);
        if (n <= 0) return;
        aether += n; st.shrink(n); setChanged(); sendData();
    }

    public final DustTank tank = new DustTank(() -> aether, v -> { aether = Math.max(0, Math.min(AETHER_MAX, v)); setChanged(); sendData(); },
            AETHER_MAX, true, false, () -> DustFluid.AETHER_SOURCE.get());

    public final IItemHandler handler = new IItemHandler() {
        @Override public int getSlots() { return 1 + store.length; }
        @Override public ItemStack getStackInSlot(int s) { return s == 0 ? (aether == 0 ? ItemStack.EMPTY : new ItemStack(CreateItems.AETHER_DUST.get(), aether)) : store[s - 1]; }
        @Override public int getSlotLimit(int s) { return s == 0 ? AETHER_MAX : 64; }
        @Override public boolean isItemValid(int s, ItemStack st) { return s == 0 && st.is(CreateItems.AETHER_DUST.get()); }
        @Override public ItemStack insertItem(int s, ItemStack st, boolean sim) {
            if (s != 0 || !st.is(CreateItems.AETHER_DUST.get())) return st;
            int n = Math.min(st.getCount(), AETHER_MAX - aether);
            if (n <= 0) return st;
            if (!sim) { aether += n; setChanged(); sendData(); }
            return st.copyWithCount(st.getCount() - n);
        }
        @Override public ItemStack extractItem(int s, int n, boolean sim) {
            if (s == 0 || store[s - 1].isEmpty()) return ItemStack.EMPTY;
            ItemStack out = store[s - 1].copyWithCount(Math.min(n, store[s - 1].getCount()));
            if (!sim) { store[s - 1].shrink(out.getCount()); if (store[s - 1].isEmpty()) store[s - 1] = ItemStack.EMPTY; setChanged(); }
            return out;
        }
    };

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean sneaking) {
        tooltip.add(Component.literal("    ").append(Component.translatable("block.infinity.genesis_grove")).withStyle(ChatFormatting.RED));
        tooltip.add(Component.literal("    ").append(Component.translatable("infinity.genesis_grove.goggles.area", RADIUS * 2 + 1)).withStyle(ChatFormatting.GRAY));
        if (socket) tooltip.add(Component.literal("    ").append(Component.translatable("infinity.machine.socket")).withStyle(ChatFormatting.LIGHT_PURPLE));
        else tooltip.add(Component.literal("    ").append(Component.translatable("infinity.reality_fan.goggles.aether", aether, AETHER_MAX)).withStyle(aether > 0 ? ChatFormatting.RED : ChatFormatting.DARK_RED));
        if (targets.isEmpty()) tooltip.add(Component.literal("    ").append(Component.translatable("infinity.genesis_grove.goggles.adjacent")).withStyle(ChatFormatting.DARK_GRAY));
        else tooltip.add(Component.literal("    ").append(Component.translatable("infinity.genesis_grove.goggles.targets", targets.size())).withStyle(ChatFormatting.GRAY));
        super.addToGoggleTooltip(tooltip, sneaking);
        return true;
    }

    @Override
    public void write(CompoundTag tag, HolderLookup.Provider reg, boolean client) {
        super.write(tag, reg, client);
        tag.putInt("Aether", aether); tag.putInt("Pulses", pulses); tag.putInt("LastPulse", lastPulse); tag.putBoolean("Socket", socket);
        if (owner != null) { tag.putUUID("Owner", owner); tag.putString("OwnerName", ownerName); }
        tag.putLongArray("Targets", targets.stream().mapToLong(BlockPos::asLong).toArray());
        if (client && sentTo != null) { tag.putLong("SentTo", sentTo.asLong()); tag.putLong("SentAt", sentAt); }
        if (!client) {
            var list = new net.minecraft.nbt.ListTag();
            for (ItemStack x : store) if (!x.isEmpty()) list.add(x.save(reg));
            for (ItemStack x : overflow) if (!x.isEmpty()) list.add(x.save(reg));
            tag.put("Harvest", list);
        }
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider reg, boolean client) {
        super.read(tag, reg, client);
        aether = tag.getInt("Aether"); pulses = tag.getInt("Pulses"); lastPulse = tag.getInt("LastPulse"); socket = tag.getBoolean("Socket");
        owner = tag.hasUUID("Owner") ? tag.getUUID("Owner") : null; ownerName = tag.getString("OwnerName");
        targets.clear(); for (long l : tag.getLongArray("Targets")) targets.add(BlockPos.of(l));
        if (client && tag.contains("SentTo")) { sentTo = BlockPos.of(tag.getLong("SentTo")); sentAt = tag.getLong("SentAt"); }
        if (!client && tag.contains("Harvest")) {
            java.util.Arrays.fill(store, ItemStack.EMPTY);
            var list = tag.getList("Harvest", 10);
            overflow.clear();
            for (int k = 0; k < list.size(); k++) { ItemStack x = ItemStack.parseOptional(reg, list.getCompound(k)); if (k < store.length) store[k] = x; else overflow.add(x); }
        }
    }
}
