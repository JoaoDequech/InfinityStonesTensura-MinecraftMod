package com.infinitystones.tensura.compat.create.reality;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.EnumSet;

/** Where the laws take hold: player ticks, damage, spawns, trampling, and the pylon's own world tick. */
public final class LawEvents {
    private static final String FLIGHT_TAG = "infinity_law_flight", FLOAT_TAG = "infinity_law_float";

    /** The laws over this player right now (only pylons whose target setting reaches them). */
    static EnumSet<Law> over(Player p) {
        EnumSet<Law> out = EnumSet.noneOf(Law.class);
        Vec3 v = p.position();
        for (var be : LawIndex.all(p.level())) if (be.law.onPlayers() && !be.isRemoved() && be.contains(v) && be.touches(p)) out.add(be.law);
        return out;
    }

    @SubscribeEvent
    public static void playerTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.tickCount % 10 != 0) return;
        var laws = over(p);
        for (Law l : laws) if (l.effect != null)
            p.addEffect(new MobEffectInstance(l.effect, l.effect == MobEffects.NIGHT_VISION ? 300 : 60, l.amp, true, false, true));
        if (laws.contains(Law.LOW_GRAVITY)) p.addEffect(new MobEffectInstance(MobEffects.JUMP, 60, 1, true, false, true));
        var data = p.getPersistentData();
        if (laws.contains(Law.FLIGHT)) {
            if (!p.getAbilities().mayfly) { p.getAbilities().mayfly = true; data.putBoolean(FLIGHT_TAG, true); p.onUpdateAbilities(); }
        } else if (data.getBoolean(FLIGHT_TAG)) {
            data.remove(FLIGHT_TAG);
            if (!p.isCreative() && !p.isSpectator()) {
                boolean wasFlying = p.getAbilities().flying;
                p.getAbilities().mayfly = false; p.getAbilities().flying = false; p.onUpdateAbilities();
                if (wasFlying) p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 200, 0, true, false, true));  // leaving the area mid-air is not a death sentence
            }
        }
    }

    @SubscribeEvent
    public static void damage(LivingIncomingDamageEvent e) {
        if (!(e.getEntity() instanceof Player p) || p.level().isClientSide) return;
        var laws = over(p);
        if (laws.isEmpty()) return;
        var src = e.getSource();
        if (laws.contains(Law.SANCTUARY) && !src.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) e.setCanceled(true);
        else if (laws.contains(Law.NO_FALL) && src.is(DamageTypeTags.IS_FALL)) e.setCanceled(true);
        else if (laws.contains(Law.NO_PVP) && src.getEntity() instanceof Player attacker && attacker != p) e.setCanceled(true);
    }

    @SubscribeEvent
    public static void spawn(FinalizeSpawnEvent e) {
        var type = e.getSpawnType();
        if (!(e.getEntity() instanceof Enemy) || (type != MobSpawnType.NATURAL && type != MobSpawnType.CHUNK_GENERATION && type != MobSpawnType.PATROL && type != MobSpawnType.REINFORCEMENT)) return;
        if (e.getLevel() instanceof Level l && LawIndex.any(l, new Vec3(e.getX(), e.getY(), e.getZ()), Law.NO_SPAWNS)) e.setSpawnCancelled(true);
    }

    @SubscribeEvent
    public static void trample(BlockEvent.FarmlandTrampleEvent e) {
        if (e.getLevel() instanceof Level l && LawIndex.any(l, net.minecraft.world.phys.Vec3.atCenterOf(e.getPos()), Law.NO_TRAMPLING)) e.setCanceled(true);
    }

    @SubscribeEvent
    public static void stopped(ServerStoppedEvent e) { LawIndex.clear(); }

    /** Every 5 ticks, from the pylon: the world laws. */
    static void worldTick(Level level, LawPylonBlockEntity be) {
        double r = be.radius;
        AABB box = new AABB(be.getBlockPos()).inflate(r + 1);
        if (be.law == Law.FLOATING_ITEMS) {
            for (ItemEntity it : level.getEntitiesOfClass(ItemEntity.class, box)) {
                boolean in = be.contains(it.position());
                if (in) {
                    if (!it.isNoGravity()) { it.setNoGravity(true); it.getPersistentData().putBoolean(FLOAT_TAG, true); }
                    it.setDeltaMovement(it.getDeltaMovement().multiply(0.9, 0.5, 0.9).add(0, Math.sin((level.getGameTime() + it.getId() * 7) * 0.1) * 0.004, 0));
                } else if (it.getPersistentData().getBoolean(FLOAT_TAG)) { it.setNoGravity(false); it.getPersistentData().remove(FLOAT_TAG); }
            }
        } else if (be.law == Law.PACIFY) {
            for (Mob m : level.getEntitiesOfClass(Mob.class, box, m -> m instanceof Enemy && be.contains(m.position())))
                if (m.getTarget() instanceof Player) m.setTarget(null);
        }
    }

    /** The pylon went dark or was removed: undo what does not wear off by itself. */
    static void release(Level level, LawPylonBlockEntity be) {
        if (be.law != Law.FLOATING_ITEMS) return;
        for (ItemEntity it : level.getEntitiesOfClass(ItemEntity.class, new AABB(be.getBlockPos()).inflate(be.radius + 1)))
            if (it.getPersistentData().getBoolean(FLOAT_TAG)) { it.setNoGravity(false); it.getPersistentData().remove(FLOAT_TAG); }
    }

    private LawEvents() {}
}
