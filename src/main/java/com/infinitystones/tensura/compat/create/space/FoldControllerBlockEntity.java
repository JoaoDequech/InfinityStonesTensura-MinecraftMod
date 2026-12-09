package com.infinitystones.tensura.compat.create.space;

import com.infinitystones.tensura.client.wheel.GateService;
import com.infinitystones.tensura.compat.create.CreateBlocks;
import com.infinitystones.tensura.compat.create.CreateItems;
import com.infinitystones.tensura.skill.Stone;
import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.content.kinetics.base.HorizontalKineticBlock;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.UUID;

/**
 * Fold Ring controller (Space line, tier 2). Sits in the middle of the bottom edge of an upright square ring (5x5 up to 15x15) of Fold
 * Casing; linked to another ring with a Fold Card, the two hollow 3x3 centres become one stable portal (the Space
 * stone's gate: live window, any distance, any dimension). Kept open by rotation (one end is enough) and paid per
 * crossing in Void Dust, or free next to a seated Space stone. The ring that sorts first (dimension + position) runs
 * the gate; the other only reports its state.
 */
public class FoldControllerBlockEntity extends KineticBlockEntity implements IHaveGoggleInformation {
    public static final int MIN_RPM = 32, CAPACITY = 256;
    @Nullable private ResourceKey<Level> linkDim;
    @Nullable private BlockPos linkPos;
    @Nullable private UUID owner;
    private boolean formed, socket;
    /** Half the ring's width: 2 = 5x5 (3x3 opening) up to MAX_SPAN = 15x15. Set when the ring forms. */
    private int span = 2;
    public static final int MIN_SPAN = 2, MAX_SPAN = 7;
    /** Ring pieces are block states; rings formed before they existed (or edited while unloaded) get them on the first check. */
    private boolean shapedOnce;
    @Nullable private UUID gate;
    private long lastWarn;
    public final DustBuffer dust = new DustBuffer(CreateItems.VOID_DUST, CAPACITY, () -> { setChanged(); sendData(); });
    /** The reservoir also takes Void Dust piped in as a stream (1 dust = 100 mB). */
    public final DustTank tank = new DustTank(dust::amount, v -> { dust.set(v); setChanged(); sendData(); }, CAPACITY, true, false);
    public com.simibubi.create.foundation.blockEntity.behaviour.filtering.FilteringBehaviour filter;
    public com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollOptionBehaviour<PassMode> mode;

    @Override
    public void addBehaviours(List<com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour> list) {
        super.addBehaviours(list);
        // item filter on the front band, pass mode on the back band (same slots as Create's machines)
        filter = new com.simibubi.create.foundation.blockEntity.behaviour.filtering.FilteringBehaviour(this, band(true)).showCount();
        mode = new com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollOptionBehaviour<>(PassMode.class,
                Component.translatable("infinity.fold.mode"), this, band(false));
        list.add(filter);
        list.add(mode);
    }

    private static com.simibubi.create.foundation.blockEntity.behaviour.CenteredSideValueBoxTransform band(boolean front) {
        return new com.simibubi.create.foundation.blockEntity.behaviour.CenteredSideValueBoxTransform(
                (s, d) -> d == (front ? s.getValue(HorizontalKineticBlock.HORIZONTAL_FACING) : s.getValue(HorizontalKineticBlock.HORIZONTAL_FACING).getOpposite())) {
            @Override protected Vec3 getSouthLocation() { return new Vec3(0.5, 14 / 16.0, 15.75 / 16.0); }
        };
    }

    /** Lit and turning: formed and fed (rotation or a seated stone). Read by the renderer. */
    public boolean active() { return formed && powered(); }

    /** Mode and item filter of this ring; items over the filter amount leave the rest behind. */
    boolean admits(Entity e) {
        if (mode != null && !mode.get().allows(e)) return false;
        if (e instanceof net.minecraft.world.entity.item.ItemEntity it && filter != null && !filter.getFilter().isEmpty()) {
            if (!filter.test(it.getItem())) return false;
            int amt = Math.max(1, filter.getAmount());
            if (it.getItem().getCount() > amt && it.level() instanceof ServerLevel sl) {
                net.minecraft.world.item.ItemStack rest = it.getItem().split(it.getItem().getCount() - amt);
                net.minecraft.world.entity.item.ItemEntity left = new net.minecraft.world.entity.item.ItemEntity(sl, it.getX(), it.getY(), it.getZ(), rest, 0, 0, 0);
                left.setPickUpDelay(20);
                sl.addFreshEntity(left);
            }
        }
        return true;
    }

    public FoldControllerBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) { super(type, pos, state); }

    Direction facing() { return getBlockState().getValue(HorizontalKineticBlock.HORIZONTAL_FACING); }
    BlockPos gatePos() { return worldPosition.above(); }
    Vec3 normal() { Direction f = facing(); return new Vec3(f.getStepX(), 0, f.getStepZ()); }
    public boolean formed() { return formed; }
    public int span() { return span; }
    /** Portal scale for this ring: the 3-wide opening of the smallest ring is scale 1. */
    float gateSize() { return (2 * span - 1) / 3F; }
    boolean powered() { return socket || Math.abs(getSpeed()) >= MIN_RPM; }
    void owner(UUID u) { owner = u; setChanged(); }

    void link(ResourceKey<Level> dim, BlockPos pos) {
        closeGate();
        linkDim = dim; linkPos = pos.immutable();
        setChanged(); sendData();
    }

    /** The upright square ring (5x5 up to 15x15) standing on the controller: casing on the edge, open inside. 0 = not formed. */
    int checkFormed() {
        if (level == null) return 0;
        for (int sp = MIN_SPAN; sp <= MAX_SPAN; sp++) if (formedAt(sp)) return sp;
        return 0;
    }

    private boolean formedAt(int sp) {
        Direction right = facing().getClockWise();
        // the bottom bar first: a smaller or larger ring fails there in a few lookups
        for (int u = -sp; u <= sp; u++) if (u != 0 && !level.getBlockState(worldPosition.relative(right, u)).is(CreateBlocks.FOLD_CASING.get())) return false;
        for (int u = -sp; u <= sp; u++) for (int v = 1; v <= 2 * sp; v++) {
            BlockPos p = worldPosition.relative(right, u).above(v);
            BlockState s = level.getBlockState(p);
            boolean edge = Math.abs(u) == sp || v == 2 * sp;
            if (edge ? !s.is(CreateBlocks.FOLD_CASING.get()) : !s.getCollisionShape(level, p).isEmpty()) return false;
        }
        return true;
    }

    /** Turns the ring's casings into ring pieces (bars, corner emitter bases), or back into loose casing. */
    void shapeRing(boolean on) {
        if (!(level instanceof ServerLevel)) return;
        Direction right = facing().getClockWise();
        boolean rightPositive = right.getAxisDirection() == Direction.AxisDirection.POSITIVE;
        int sp = span, top = 2 * sp;
        for (int u = -sp; u <= sp; u++) for (int v = 0; v <= top; v++) {
            if (u == 0 && v == 0 || Math.abs(u) != sp && v != 0 && v != top) continue;
            BlockPos p = worldPosition.relative(right, u).above(v);
            BlockState s = level.getBlockState(p);
            if (!(s.getBlock() instanceof FoldCasingBlock)) continue;
            FoldCasingBlock.Part part = !on ? FoldCasingBlock.Part.LOOSE
                    : Math.abs(u) == sp && (v == 0 || v == top) ? FoldCasingBlock.Part.corner(rightPositive == (u < 0), v == 0)
                    : Math.abs(u) == sp ? FoldCasingBlock.Part.BAR_V : FoldCasingBlock.Part.BAR_H;
            BlockState ns = s.setValue(FoldCasingBlock.PART, part).setValue(FoldCasingBlock.AXIS, right.getAxis());
            if (ns != s) level.setBlock(p, ns, Block.UPDATE_ALL);
        }
    }

    @Override
    protected net.minecraft.world.phys.AABB createRenderBoundingBox() {
        return new net.minecraft.world.phys.AABB(worldPosition).inflate(span + 1).expandTowards(0, 2 * span, 0);
    }

    private boolean master() {
        if (linkDim == null || linkPos == null || level == null) return false;
        String me = level.dimension().location() + "@" + worldPosition.asLong(), them = linkDim.location() + "@" + linkPos.asLong();
        return me.compareTo(them) < 0;
    }

    @Nullable
    private FoldControllerBlockEntity other(boolean mayLoad) {
        if (!(level instanceof ServerLevel sl) || linkDim == null || linkPos == null) return null;
        ServerLevel ol = sl.getServer().getLevel(linkDim);
        if (ol == null || !mayLoad && !ol.isLoaded(linkPos)) return null;
        return ol.getBlockEntity(linkPos) instanceof FoldControllerBlockEntity f
                && level.dimension().equals(f.linkDim) && worldPosition.equals(f.linkPos) ? f : null;
    }

    @Override
    public float calculateStressApplied() {
        float impact = socket ? 0 : 8;
        lastStressApplied = impact;
        return impact;
    }

    @Override
    public void tick() {
        super.tick();
        if (level instanceof ServerLevel fx && formed && level.getGameTime() % 2 == 0) trainFx(fx);
        if (!(level instanceof ServerLevel sl) || level.getGameTime() % 10 != 0) return;
        int fs = checkFormed();
        boolean f = fs > 0, s = SocketIndex.powered(level, worldPosition, Stone.SPACE);
        if (!shapedOnce) { shapedOnce = true; if (f == formed && (!f || fs == span)) { shapeRing(f); FoldRingTrains.veil(level, worldPosition, facing(), span, f); } }
        if (f != formed || f && fs != span || s != socket) {
            if (f != formed || f && fs != span) {
                // the old shape goes back to loose casing first, then the new size is shaped
                if (formed) { shapeRing(false); FoldRingTrains.veil(level, worldPosition, facing(), span, false); closeGate(); }
                if (f) { span = fs; shapeRing(true); FoldRingTrains.veil(level, worldPosition, facing(), span, true); }
            }
            formed = f;
            if (s != socket) { socket = s; if (hasNetwork()) getOrCreateNetwork().updateStressFor(this, calculateStressApplied()); }
            sendData();
        }
        if (!master()) return;
        boolean open = GateService.isOpen(gate);
        FoldControllerBlockEntity o = other(open || level.getGameTime() % 100 == 0);
        if (o == null && !open && level.getGameTime() % 100 != 0) return;
        boolean want = formed && o != null && o.formed() && (powered() || o.powered());
        if (want && !open) {
            // the two rings may differ in size: the portal takes the smaller opening, so it fits both
            gate = GateService.openMachine(sl, gatePos(), normal(), (ServerLevel) o.getLevel(), o.gatePos(), o.normal(),
                    owner == null ? new UUID(0, 0) : owner, this::toll, Math.min(gateSize(), o.gateSize()));
        } else if (!want && open) closeGate();
    }

    /** Crossing cost: 1 Void Dust (2 between dimensions) from the ring walked into, else from the other. */
    private boolean toll(Entity e, boolean enteredHere) {
        FoldControllerBlockEntity o = other(false);
        FoldControllerBlockEntity entered = enteredHere || o == null ? this : o;
        if (!entered.admits(e)) {
            if (e instanceof ServerPlayer p && level != null && level.getGameTime() - lastWarn > 40) {
                lastWarn = level.getGameTime();
                p.displayClientMessage(Component.translatable("infinity.fold.filtered").withStyle(ChatFormatting.GOLD), true);
            }
            return false;
        }
        if (socket || o != null && o.socket) return true;
        int cost = o != null && o.getLevel() != level ? 2 : 1;
        FoldControllerBlockEntity first = enteredHere || o == null ? this : o, second = first == this ? o : this;
        if (first.dust.spend(cost) || second != null && second.dust.spend(cost)) return true;
        if (e instanceof ServerPlayer p && level != null && level.getGameTime() - lastWarn > 40) {
            lastWarn = level.getGameTime();
            p.displayClientMessage(Component.translatable("infinity.fold.no_dust").withStyle(ChatFormatting.RED), true);
        }
        return false;
    }

    /** Either end of the pair is running an open portal (only the master ring keeps the gate). */
    /** Carriages seen in the opening lately (entity id, last tick): the chime plays once per pass. */
    private final java.util.Map<Integer, Long> passing = new java.util.HashMap<>();
    private static final org.joml.Vector3f SPACE_BLUE = new org.joml.Vector3f(0.35F, 0.62F, 1F);

    /** A Create carriage crossing the open ring: a blue ripple where it cuts the veil, and a deep chime as it enters. */
    private void trainFx(ServerLevel sl) {
        Direction f = facing(), right = f.getClockWise();
        Vec3 c = Vec3.atCenterOf(worldPosition.above(span));
        double half = span - 0.5;
        net.minecraft.world.phys.AABB plane = new net.minecraft.world.phys.AABB(c, c)
                .inflate(Math.abs(right.getStepX()) * half + Math.abs(f.getStepX()) * 0.6, half, Math.abs(right.getStepZ()) * half + Math.abs(f.getStepZ()) * 0.6);
        List<Entity> cars = sl.getEntitiesOfClass(Entity.class, plane, e -> {
            var k = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(e.getType());
            return "create".equals(k.getNamespace()) && k.getPath().contains("contraption");
        });
        long now = sl.getGameTime();
        passing.values().removeIf(t -> now - t > 40);
        if (cars.isEmpty() || !portalOpen()) return;
        for (Entity e : cars) {
            net.minecraft.world.phys.AABB cut = e.getBoundingBox().intersect(plane);
            if (passing.put(e.getId(), now) == null) {
                sl.playSound(null, c.x, c.y, c.z, net.minecraft.sounds.SoundEvents.BEACON_POWER_SELECT, net.minecraft.sounds.SoundSource.BLOCKS, 1.2F, 0.55F);
                sl.playSound(null, c.x, c.y, c.z, net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_RESONATE, net.minecraft.sounds.SoundSource.BLOCKS, 1F, 0.7F);
                sl.sendParticles(net.minecraft.core.particles.ParticleTypes.FLASH, cut.getCenter().x, cut.getCenter().y, cut.getCenter().z, 1, 0, 0, 0, 0);
            }
            // ripple around the cut: points on the outline of the carriage's slice through the veil
            for (int i = 0; i < 14; i++) {
                double t = sl.random.nextDouble();
                boolean side = sl.random.nextBoolean();
                double h = side ? cut.minY + t * (cut.maxY - cut.minY) : (sl.random.nextBoolean() ? cut.minY : cut.maxY);
                double w = side ? (sl.random.nextBoolean() ? 0 : 1) : t;
                double x = cut.minX + w * (cut.maxX - cut.minX), z = cut.minZ + w * (cut.maxZ - cut.minZ);
                sl.sendParticles(new net.minecraft.core.particles.DustParticleOptions(SPACE_BLUE, 1.3F), x, h, z, 1, 0.05, 0.05, 0.05, 0);
                if (i % 3 == 0) sl.sendParticles(net.minecraft.core.particles.ParticleTypes.REVERSE_PORTAL, x, h, z, 1, 0.1, 0.1, 0.1, 0.05);
            }
        }
    }

    boolean portalOpen() {
        if (GateService.isOpen(gate)) return true;
        FoldControllerBlockEntity o = other(false);
        return o != null && GateService.isOpen(o.gate);
    }

    @Nullable FoldControllerBlockEntity pairedRing() { return other(true); }

    /** Is pos right next to this ring's edge (outside the opening)? Fold Ports attach there. */
    boolean touches(BlockPos pos) {
        Direction right = facing().getClockWise();
        int sp = span, top = 2 * sp;
        for (int u = -sp; u <= sp; u++) for (int v = 0; v <= top; v++) {
            if (u == 0 && v == 0 || Math.abs(u) != sp && v != 0 && v != top) continue;
            BlockPos e = worldPosition.relative(right, u).above(v);
            if (e.distManhattan(pos) == 1 && !inside(pos)) return true;
        }
        return false;
    }

    boolean inside(BlockPos p) {
        Direction right = facing().getClockWise();
        BlockPos rel = p.subtract(worldPosition);
        int u = rel.getX() * right.getStepX() + rel.getZ() * right.getStepZ();
        int n = rel.getX() * right.getStepZ() - rel.getZ() * right.getStepX();   // off the ring's plane
        return n == 0 && Math.abs(u) < span && rel.getY() >= 1 && rel.getY() < 2 * span;
    }

    /** The first Fold Port attached to this ring. */
    @Nullable FoldPortBlockEntity findPort() {
        if (level == null) return null;
        for (BlockPos p : BlockPos.betweenClosed(worldPosition.offset(-span - 1, -1, -span - 1), worldPosition.offset(span + 1, 2 * span + 1, span + 1)))
            if (level.getBlockEntity(p) instanceof FoldPortBlockEntity port && touches(p)) return port;
        return null;
    }

    /** How many of this stack one port batch may carry: the pass mode must let items through, the filter must match. */
    int batchFor(net.minecraft.world.item.ItemStack st, int max) {
        if (mode != null && mode.get() == PassMode.PLAYERS) return 0;
        if (filter != null && !filter.getFilter().isEmpty()) {
            if (!filter.test(st)) return 0;
            max = Math.min(max, Math.max(1, filter.getAmount()));
        }
        return Math.min(max, st.getCount());
    }

    /** A port batch costs like one crossing: free next to a seated stone, else 1 dust (2 between dimensions). */
    boolean payItems(@Nullable FoldControllerBlockEntity o) {
        if (socket || o != null && o.socket) return true;
        int cost = o != null && o.getLevel() != level ? 2 : 1;
        return dust.spend(cost) || o != null && o.dust.spend(cost);
    }

    private void closeGate() {
        if (gate != null) GateService.removeGate(gate);
        gate = null;
    }

    @Override
    public void remove() {
        closeGate();
        if (level != null && !level.isClientSide) FoldRingTrains.veil(level, worldPosition, facing(), span, false);
        super.remove();
    }

    @Override
    public void onChunkUnloaded() {
        closeGate();
        super.onChunkUnloaded();
    }

    Component status() {
        if (!formed) return Component.translatable("infinity.fold.status.unformed");
        if (linkPos == null) return Component.translatable("infinity.fold.status.unlinked");
        if (!powered() && !GateService.isOpen(gate)) return Component.translatable("infinity.fold.status.unpowered", MIN_RPM);
        return Component.translatable("infinity.fold.status.linked", linkPos.getX(), linkPos.getY(), linkPos.getZ(), linkDim == null ? "?" : linkDim.location().getPath());
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean sneaking) {
        tooltip.add(Component.literal("    ").append(Component.translatable("block.infinity.fold_controller")).withStyle(ChatFormatting.AQUA));
        tooltip.add(Component.literal("    ").append(status()).withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.literal("    ").append(Component.translatable("infinity.machine.dust", dust.amount(), CAPACITY)).withStyle(ChatFormatting.DARK_AQUA));
        if (socket) tooltip.add(Component.literal("    ").append(Component.translatable("infinity.machine.socket")).withStyle(ChatFormatting.LIGHT_PURPLE));
        else {
            boolean cross = linkDim != null && level != null && !linkDim.equals(level.dimension());
            tooltip.add(Component.literal("    ").append(Component.translatable("infinity.fold.cost", cross ? 2 : 1)).withStyle(ChatFormatting.GRAY));
            float rpm = Math.abs(getSpeed());
            tooltip.add(Component.literal("    ").append(Component.translatable(rpm >= MIN_RPM ? "infinity.machine.running" : "infinity.machine.min_rpm", MIN_RPM, (int) rpm))
                    .withStyle(rpm >= MIN_RPM ? ChatFormatting.GREEN : ChatFormatting.RED));
        }
        if (mode != null) tooltip.add(Component.literal("    ").append(Component.translatable("infinity.fold.mode.line", Component.translatable(mode.get().getTranslationKey()))).withStyle(ChatFormatting.GRAY));
        if (filter != null && !filter.getFilter().isEmpty())
            tooltip.add(Component.literal("    ").append(Component.translatable("infinity.fold.filter.line", filter.getFilter().getHoverName(), filter.getAmount())).withStyle(ChatFormatting.GRAY));
        super.addToGoggleTooltip(tooltip, sneaking);
        return true;
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider reg, boolean client) {
        super.write(tag, reg, client);
        if (linkDim != null && linkPos != null) { tag.putString("LinkDim", linkDim.location().toString()); tag.putLong("LinkPos", linkPos.asLong()); }
        if (owner != null) tag.putUUID("Owner", owner);
        tag.putInt("Dust", dust.amount());
        tag.putBoolean("Formed", formed);
        tag.putInt("Span", span);
        tag.putBoolean("Socket", socket);
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider reg, boolean client) {
        super.read(tag, reg, client);
        ResourceLocation d = tag.contains("LinkDim") ? ResourceLocation.tryParse(tag.getString("LinkDim")) : null;
        linkDim = d == null ? null : ResourceKey.create(Registries.DIMENSION, d);
        linkPos = tag.contains("LinkPos") ? BlockPos.of(tag.getLong("LinkPos")) : null;
        owner = tag.hasUUID("Owner") ? tag.getUUID("Owner") : null;
        dust.set(tag.getInt("Dust"));
        formed = tag.getBoolean("Formed");
        span = tag.contains("Span") ? Math.max(MIN_SPAN, Math.min(MAX_SPAN, tag.getInt("Span"))) : MIN_SPAN;
        socket = tag.getBoolean("Socket");
    }
}
