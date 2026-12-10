package com.infinitystones.tensura.compat.create.reality;

import com.infinitystones.tensura.compat.create.CreateItems;
import com.infinitystones.tensura.compat.create.space.SocketIndex;
import com.infinitystones.tensura.config.ServerRules;
import com.infinitystones.tensura.skill.Stone;
import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.items.IItemHandler;
import org.joml.Vector3f;

import java.util.List;
import java.util.UUID;

/**
 * Law Pylon: writes one {@link Law} over a sphere around it (radius set in its panel, up to the server's limit).
 * Only the player who placed it (or an operator) may open the panel. Burns Aether faster the bigger the area,
 * twice as fast for strong laws; a seated Reality Stone nearby pays for all of it.
 */
public class LawPylonBlockEntity extends SmartBlockEntity implements IHaveGoggleInformation {
    public static final int AETHER_MAX = 64, MIN_RADIUS = 4;
    /** Who the player laws touch. */
    public static final int TARGET_ALL = 0, TARGET_OTHERS = 1, TARGET_OWNER = 2;
    private static final DustParticleOptions MOTE = new DustParticleOptions(new Vector3f(0.89F, 0.17F, 0.23F), 0.55F);

    Law law = Law.NO_FALL;
    int radius = 16, target = TARGET_ALL, maxRadius = 64;
    boolean showArea = true;
    private int aether, burn;
    private boolean socket, wasActive;
    UUID owner;
    String ownerName = "";

    public LawPylonBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) { super(type, pos, state); }

    @Override public void addBehaviours(List<BlockEntityBehaviour> behaviours) {}

    public Law law() { return law; }
    public int radius() { return radius; }
    public int target() { return target; }
    public int maxRadius() { return maxRadius; }
    public boolean showArea() { return showArea; }
    public int aether() { return aether; }
    public boolean socketPowered() { return socket; }
    public boolean active() { return (socket || aether > 0) && (level == null || level.isClientSide || ServerRules.lawAllowed(law.id)); }

    public boolean canEdit(Player p) { return owner == null || owner.equals(p.getUUID()) || p.hasPermissions(2); }

    public boolean contains(Vec3 v) { return v.distanceToSqr(Vec3.atCenterOf(worldPosition)) <= (double) radius * radius; }

    /** Whether a player-law reaches this player (target setting). */
    public boolean touches(Player p) {
        boolean isOwner = owner != null && owner.equals(p.getUUID());
        return target == TARGET_ALL || (target == TARGET_OWNER) == isOwner;
    }

    void apply(Law l, int r, int t, boolean show) {
        law = l; radius = Math.max(MIN_RADIUS, Math.min(ServerRules.maxRadius(), r)); target = Math.floorMod(t, 3); showArea = show;
        if (level != null) level.playSound(null, worldPosition, RealitySounds.LAW_DECREE.get(), SoundSource.BLOCKS, 0.9F, 1F);
        setChanged(); sendData();
    }

    void setOwner(UUID id, String name) { owner = id; ownerName = name; setChanged(); }

    private int ticksPerDust() { return Math.max(120, 38400 / radius / (law.strong ? 2 : 1)); }

    @Override
    public void tick() {
        super.tick();
        if (level == null) return;
        boolean on = active();
        if (level.isClientSide) return;
        if (level.getGameTime() % 20 == 0) {
            boolean s = SocketIndex.powered(level, worldPosition, Stone.REALITY);
            int mr = ServerRules.maxRadius();
            if (s != socket || mr != maxRadius) { socket = s; maxRadius = mr; radius = Math.min(radius, mr); sendData(); }
        }
        if (on) LawIndex.put(level, worldPosition, this); else LawIndex.remove(level, worldPosition);
        if (on != wasActive) {
            wasActive = on;
            level.playSound(null, worldPosition, on ? RealitySounds.LAW_DECREE.get() : RealitySounds.LAW_FADE.get(), SoundSource.BLOCKS, 0.8F, on ? 1F : 0.8F);
            if (!on) LawEvents.release(level, this);
        }
        if (!on) return;
        if (!socket && ++burn >= ticksPerDust()) { burn = 0; aether--; setChanged(); sendData(); }
        if (level.getGameTime() % 5 == 0) LawEvents.worldTick(level, this);
    }

    /** The area shell: a few faint crimson motes on the sphere near the viewer, a slow drift up. Light on purpose. */
    private long lastMote;

    /** Called by the renderer (client) with the viewer's eye; at most once every 2 game ticks. */
    public void motes(Vec3 eye) {
        if (level == null || !active() || !showArea || level.getGameTime() - lastMote < 2) return;
        lastMote = level.getGameTime();
        Vec3 c = Vec3.atCenterOf(worldPosition);
        if (eye.distanceTo(c) > radius + 32) return;
        var rnd = level.random;
        int n = 2 + radius / 16;
        for (int i = 0; i < n * 3 && n > 0; i++) {
            double u = rnd.nextDouble() * 2 - 1, a = rnd.nextDouble() * Math.PI * 2, s = Math.sqrt(1 - u * u);
            Vec3 p = c.add(Math.cos(a) * s * radius, u * radius, Math.sin(a) * s * radius);
            if (p.distanceToSqr(eye) > 24 * 24 || !level.getBlockState(BlockPos.containing(p)).isAir()) continue;
            level.addParticle(MOTE, p.x, p.y, p.z, 0, 0.01, 0);
            n--;
        }
    }

    void addAether(ItemStack st) {
        int n = Math.min(st.getCount(), AETHER_MAX - aether);
        if (n <= 0) return;
        aether += n; st.shrink(n); setChanged(); sendData();
    }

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
    public void remove() {
        if (level != null && !level.isClientSide) { LawIndex.remove(level, worldPosition); LawEvents.release(level, this); }
        super.remove();
    }

    @Override protected AABB createRenderBoundingBox() { return new AABB(worldPosition).inflate(2); }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean sneaking) {
        tooltip.add(Component.literal("    ").append(Component.translatable("block.infinity.law_pylon")).withStyle(ChatFormatting.RED));
        tooltip.add(Component.literal("    ").append(Component.translatable("infinity.law." + law.id)).withStyle(ChatFormatting.GOLD));
        tooltip.add(Component.literal("    ").append(Component.translatable("infinity.law_pylon.radius", radius)).withStyle(ChatFormatting.GRAY));
        if (!ownerName.isEmpty()) tooltip.add(Component.literal("    ").append(Component.translatable("infinity.law_pylon.owner", ownerName)).withStyle(ChatFormatting.DARK_GRAY));
        if (socket) tooltip.add(Component.literal("    ").append(Component.translatable("infinity.machine.socket")).withStyle(ChatFormatting.LIGHT_PURPLE));
        else tooltip.add(Component.literal("    ").append(Component.translatable("infinity.reality_fan.goggles.aether", aether, AETHER_MAX)).withStyle(aether > 0 ? ChatFormatting.RED : ChatFormatting.DARK_RED));
        return true;
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider reg, boolean client) {
        super.write(tag, reg, client);
        tag.putString("Law", law.id); tag.putInt("Radius", radius); tag.putInt("Target", target); tag.putBoolean("ShowArea", showArea);
        tag.putInt("Aether", aether); tag.putInt("Burn", burn); tag.putBoolean("Socket", socket); tag.putInt("MaxRadius", maxRadius);
        if (owner != null) { tag.putUUID("Owner", owner); tag.putString("OwnerName", ownerName); }
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider reg, boolean client) {
        super.read(tag, reg, client);
        String id = tag.getString("Law");
        for (Law l : Law.values()) if (l.id.equals(id)) law = l;
        if (tag.contains("Radius")) radius = tag.getInt("Radius");
        target = tag.getInt("Target"); showArea = !tag.contains("ShowArea") || tag.getBoolean("ShowArea");
        aether = tag.getInt("Aether"); burn = tag.getInt("Burn"); socket = tag.getBoolean("Socket");
        if (tag.contains("MaxRadius")) maxRadius = tag.getInt("MaxRadius");
        owner = tag.hasUUID("Owner") ? tag.getUUID("Owner") : null; ownerName = tag.getString("OwnerName");
    }
}
