package com.infinitystones.tensura.entity.boss;

import com.infinitystones.tensura.skill.ability.extra.Fx;
import com.infinitystones.tensura.skill.ability.extra.fx.FxNet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import javax.annotation.Nullable;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The Four-Armed Clockmaker — the Time Stone guardian (design: notes/1.2.0/BOSSES-JOIAS.md, Tempo). He CARRIES the
 * stone (it pins the hands of the dial in his chest), so he bends time itself: freezes players in place, rewinds his
 * own wounds, sends echoes of the past, swings a pendulum across the arena, calls the storm of ages, drowns the floor
 * in hourglass sand and, at the end, stops time. Calm, unhurried, never gives the stone up. Every power is telegraphed
 * (ground marks + sound); health scales with the players in the arena; a single hit never takes more than 4%.
 * Phases: Tick (100-66%) → Tock (66-33%, rewinds, storm, slow field) → Midnight (33-0%, everything is faster, the
 * bell tolls twelve, one Time Stop at 10%).
 */
public class ClockmakerEntity extends Monster {
    private static final EntityDataAccessor<Integer> PHASE = SynchedEntityData.defineId(ClockmakerEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> ATTACK = SynchedEntityData.defineId(ClockmakerEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> FROZEN = SynchedEntityData.defineId(ClockmakerEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> CARRIES = SynchedEntityData.defineId(ClockmakerEntity.class, EntityDataSerializers.BOOLEAN);

    public static final int ATK_NONE = 0, ATK_TICK = 1, ATK_STOPWATCH = 2, ATK_REWIND = 3, ATK_ECHO = 4, ATK_DASH = 5,
            ATK_SLOW = 6, ATK_PENDULUM = 7, ATK_STORM = 8, ATK_SAND = 9, ATK_MIDNIGHT = 10, ATK_LAST = 11,
            ATK_INTRO = 12, ATK_BREAK = 13;

    /** Wind-up (telegraph) per attack, ticks; the client times its anticipation pose to it. */
    public static int windup(int atk) {
        return switch (atk) {
            case ATK_TICK -> 10; case ATK_STOPWATCH -> 26; case ATK_REWIND -> 40; case ATK_ECHO -> 22; case ATK_DASH -> 12;
            case ATK_SLOW -> 20; case ATK_PENDULUM -> 30; case ATK_STORM -> 24; case ATK_SAND -> 20; case ATK_MIDNIGHT -> 30;
            case ATK_LAST -> 40;
            default -> 20;
        };
    }

    public static final int INTRO_TICKS = 100, BREAK_TICKS = 60, DEATH_TICKS = 140;
    public static final double ARENA_RADIUS = 24;
    public static final int TIME = 0x40FF70, BRIGHT = 0xC8FFD6, GOLD = 0xE8C060, WARN = 0xFF3A6A, DEEP = 0x14A050;
    public static final int PENDULUM_SWING = 30, STOP_TICKS = 70;

    private final ServerBossEvent bar = new ServerBossEvent(getDisplayName(), BossEvent.BossBarColor.GREEN, BossEvent.BossBarOverlay.NOTCHED_12);
    @Nullable private BlockPos center;
    private boolean started, lastUsed, channeling;
    private int cooldown = 40, emptyTicks, lastAtk, atkTick, barkAt = -400;
    private float channelDamage, scaledMax = 820;
    private final Map<UUID, Float> damageBy = new HashMap<>();
    private record Pending(int at, Runnable run) {}
    private final List<Pending> pending = new ArrayList<>();
    /** Players held still in frozen time: where they stand and until when. */
    private record Held(Vec3 pos, int until) {}
    private final Map<UUID, Held> held = new HashMap<>();
    /** Where each player stood over the last 3 s (every 5 ticks), for Rewind. */
    private final Map<UUID, ArrayDeque<Vec3>> trail = new HashMap<>();
    /** His own position and health over the last 5 s (every 10 ticks), for Rewind. */
    private final ArrayDeque<float[]> self = new ArrayDeque<>();

    /** The Clockmaker speaks: calm, measured, a little amused (see BossVoice). */
    private void say(String line, int life) { BossVoice.say(this, "clockmaker", line, BRIGHT, BossVoice.STYLE_CALM, life); barkAt = tickCount; }

    public ClockmakerEntity(EntityType<? extends ClockmakerEntity> type, Level level) {
        super(type, level);
        setPersistenceRequired();
        xpReward = 400;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 820)
                .add(Attributes.ATTACK_DAMAGE, 10)
                .add(Attributes.MOVEMENT_SPEED, 0.30)
                .add(Attributes.FOLLOW_RANGE, 48)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.STEP_HEIGHT, 1.5)
                .add(Attributes.ARMOR, 10);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder b) {
        super.defineSynchedData(b);
        b.define(PHASE, 1);
        b.define(ATTACK, ATK_NONE);
        b.define(FROZEN, 0);
        b.define(CARRIES, false);
    }

    public int phase() { return entityData.get(PHASE); }
    public int attack() { return entityData.get(ATTACK); }
    public int frozen() { return entityData.get(FROZEN); }
    public boolean carriesStone() { return entityData.get(CARRIES); }
    public void setCarriesStone(boolean v) { entityData.set(CARRIES, v); }
    /** Ticks since the current attack started. */
    public int attackAge() { return tickCount - atkTick; }

    // ------------------------------------------------------------------ persistence

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("ClockPhase", phase());
        tag.putBoolean("ClockStarted", started);
        tag.putBoolean("ClockLast", lastUsed);
        tag.putFloat("ClockMax", scaledMax);
        tag.putBoolean("ClockStone", carriesStone());
        if (center != null) tag.putLong("ClockCenter", center.asLong());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        entityData.set(PHASE, Math.max(1, tag.getInt("ClockPhase")));
        started = tag.getBoolean("ClockStarted");
        lastUsed = tag.getBoolean("ClockLast");
        if (tag.contains("ClockMax")) scaledMax = tag.getFloat("ClockMax");
        setCarriesStone(tag.getBoolean("ClockStone"));
        if (tag.contains("ClockCenter")) center = BlockPos.of(tag.getLong("ClockCenter"));
        bar.setName(getDisplayName());
    }

    @Override public boolean removeWhenFarAway(double d) { return false; }
    @Override public boolean requiresCustomPersistence() { return true; }
    @Override protected boolean shouldDespawnInPeaceful() { return false; }
    @Override public boolean causeFallDamage(float d, float m, DamageSource s) { return false; }
    @Override public boolean fireImmune() { return true; }
    @Override public void knockback(double s, double x, double z) { }
    @Override public boolean isPushable() { return false; }

    @Override public void startSeenByPlayer(ServerPlayer p) { super.startSeenByPlayer(p); bar.addPlayer(p); }
    @Override public void stopSeenByPlayer(ServerPlayer p) { super.stopSeenByPlayer(p); bar.removePlayer(p); }

    // ------------------------------------------------------------------ main loop

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel l)) return;
        if (center == null && !isNoGravity()) center = blockPosition();   // not while descending from the rite's dial
        bar.setProgress(Mth.clamp(getHealth() / getMaxHealth(), 0, 1));
        runPending();
        tickHeld(l);
        if (isDeadOrDying()) return;
        List<ServerPlayer> inside = arenaPlayers(l);
        if (tickCount % 5 == 0) recordTrails(inside);
        if (tickCount % 10 == 0) { self.addLast(new float[]{(float) getX(), (float) getY(), (float) getZ(), getHealth()}); while (self.size() > 10) self.removeFirst(); }
        // a slow tick-tock follows him; the dust of the hours falls from the halo
        if (tickCount % 20 == 0) Fx.sound(l, position(), BossSounds.t(BossSounds.Theme.CLOCK, SoundEvents.NOTE_BLOCK_HAT), 0.6F, tickCount % 40 == 0 ? 0.6F : 0.5F);
        if (tickCount % 4 == 0) Fx.at(l, ParticleTypes.END_ROD, position().add(0, 3.6, 0), 1, 0.6, 0.01);

        if (!started) {
            if (!inside.isEmpty() && !isNoGravity()) beginFight(l, inside);
            return;
        }
        if (inside.isEmpty()) {
            if (++emptyTicks > 300) resetFight();
            return;
        }
        emptyTicks = 0;

        int fz = frozen();
        if (fz > 0) {
            entityData.set(FROZEN, fz - 1);
            getNavigation().stop();
            setDeltaMovement(0, getDeltaMovement().y, 0);
            if (fz == 1) entityData.set(ATTACK, ATK_NONE);
            return;
        }
        if (attack() != ATK_NONE) {
            if (pending.isEmpty()) { entityData.set(ATTACK, ATK_NONE); setPause(); return; }
            getNavigation().stop();
            return;
        }

        LivingEntity target = nearest(inside);
        if (target == null) return;
        setTarget(target);
        getLookControl().setLookAt(target, 30, 30);
        // he keeps a duelist's distance: close enough to cut, never cornered
        double d = distanceTo(target);
        if (d > 7) getNavigation().moveTo(target, 1.0);
        else if (d < 3) { Vec3 away = position().subtract(target.position()).normalize().scale(4); getNavigation().moveTo(getX() + away.x, getY(), getZ() + away.z, 1.1); }
        else getNavigation().stop();
        Vec3 c = Vec3.atBottomCenterOf(center);
        if (position().distanceTo(c) > ARENA_RADIUS - 3) getNavigation().moveTo(c.x, c.y, c.z, 1.0);

        if (phase() == 3 && !lastUsed && getHealth() <= getMaxHealth() * 0.10F) { lastUsed = true; startAttack(l, ATK_LAST, target, inside); return; }
        if (--cooldown > 0) return;
        startAttack(l, pick(target, inside), target, inside);
    }

    private int pick(LivingEntity target, List<ServerPlayer> inside) {
        double d = distanceTo(target);
        List<Integer> o = new ArrayList<>();
        if (d < 6) { o.add(ATK_TICK); o.add(ATK_TICK); }
        o.add(ATK_DASH);
        o.add(ATK_PENDULUM);
        o.add(ATK_SAND);
        o.add(ATK_STOPWATCH);
        o.add(ATK_ECHO);
        if (phase() >= 2) { o.add(ATK_SLOW); o.add(ATK_STORM); o.add(ATK_STOPWATCH); if (getHealth() < getMaxHealth() * 0.6F && self.size() >= 8) o.add(ATK_REWIND); }
        if (phase() == 3) { o.add(ATK_MIDNIGHT); o.add(ATK_ECHO); o.add(ATK_DASH); }
        int a, guard = 0;
        do a = o.get(random.nextInt(o.size())); while (a == lastAtk && ++guard < 8);
        return a;
    }

    private void setPause() {
        cooldown = switch (phase()) { case 1 -> 18 + random.nextInt(18); case 2 -> 12 + random.nextInt(14); default -> 6 + random.nextInt(10); };
    }

    /** Telegraphs get shorter at Midnight. */
    private int w(int atk) { return phase() == 3 ? (int) (windup(atk) * 0.8F) : windup(atk); }

    // ------------------------------------------------------------------ lifecycle

    private void beginFight(ServerLevel l, List<ServerPlayer> inside) {
        started = true;
        rescale(inside);
        setHealth(getMaxHealth());
        entityData.set(ATTACK, ATK_INTRO);
        entityData.set(FROZEN, INTRO_TICKS);
        Vec3 at = position();
        FxNet.clock(l, FxNet.newId(), at.add(0, 0.08, 0), 9, GOLD, INTRO_TICKS, 4F);
        Fx.sound(l, at, BossSounds.t(BossSounds.Theme.CLOCK, SoundEvents.BELL_BLOCK), 2.5F, 0.5F);
        for (int k = 0; k < 4; k++) later(16 + k * 12, () -> Fx.sound(l, at, BossSounds.t(BossSounds.Theme.CLOCK, SoundEvents.BELL_BLOCK), 2.5F, 0.5F));
        later(12, () -> say(random.nextBoolean() ? "intro1" : "intro2", 120));
        later(70, () -> {
            FxNet.shockwave(l, at.add(0, 0.1, 0), 16, TIME, 30);
            FxNet.flare(l, at.add(0, 2.4, 0), 4F, BRIGHT, 16);
            FxNet.runes(l, FxNet.newId(), at.add(0, 0.05, 0), 6, TIME, 60, -1.5F);
            Fx.sound(l, at, BossSounds.t(BossSounds.Theme.CLOCK, SoundEvents.BEACON_ACTIVATE), 2.5F, 0.6F);
            Fx.sound(l, at, BossSounds.t(BossSounds.Theme.CLOCK, SoundEvents.AMETHYST_BLOCK_RESONATE), 2.5F, 0.5F);
        });
        later(INTRO_TICKS, this::setPause);
    }

    private void resetFight() {
        started = false;
        emptyTicks = 0;
        pending.clear();
        held.clear();
        damageBy.clear();
        channeling = false;
        entityData.set(PHASE, 1);
        entityData.set(ATTACK, ATK_NONE);
        entityData.set(FROZEN, 0);
        lastUsed = false;
        setHealth(getMaxHealth());
        if (center != null) teleportTo(center.getX() + 0.5, center.getY(), center.getZ() + 0.5);
    }

    /** Same scaling as the Titan: P = clamp(sqrt(H/20)·sqrt(A/7), 1, 12); health = 820·P·(1 + 0.65·(N−1)). */
    private void rescale(List<ServerPlayer> inside) {
        int n = Math.min(8, Math.max(1, inside.size()));
        double h = 0, a = 0;
        for (ServerPlayer p : inside) { h += p.getMaxHealth(); a += p.getAttributeValue(Attributes.ATTACK_DAMAGE); }
        h /= Math.max(1, inside.size());
        a /= Math.max(1, inside.size());
        double pw = Mth.clamp(Math.sqrt(h / 20) * Math.sqrt(Math.max(a, 1) / 7), 1, 12);
        float max = (float) (820 * pw * (1 + 0.65 * (n - 1)));
        float ratio = getHealth() / getMaxHealth();
        scaledMax = max;
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(max);
        setHealth(max * ratio);
    }

    private void checkPhase() {
        if (!(level() instanceof ServerLevel l)) return;
        float r = getHealth() / getMaxHealth();
        int want = r > 0.66F ? 1 : r > 0.33F ? 2 : 3;
        if (want <= phase()) return;
        entityData.set(PHASE, want);
        pending.clear();
        channeling = false;
        entityData.set(ATTACK, ATK_BREAK);
        entityData.set(FROZEN, BREAK_TICKS);
        rescale(arenaPlayers(l));
        Vec3 at = position();
        later(10, () -> say(want == 2 ? "phase2" : "phase3", 100));
        // the halo spins up, the hours fall around him; at Midnight the dial burns and the sky goes dark green
        FxNet.clock(l, FxNet.newId(), at.add(0, 0.08, 0), want == 2 ? 10 : 14, want == 2 ? GOLD : TIME, BREAK_TICKS, want == 2 ? 6F : -10F);
        for (int k = 0; k < (want == 2 ? 6 : 12); k++) later(k * 4, () -> Fx.sound(l, at, BossSounds.t(BossSounds.Theme.CLOCK, SoundEvents.BELL_BLOCK), 2F, want == 2 ? 0.7F : 0.5F));
        later(40, () -> {
            FxNet.shockwave(l, at.add(0, 0.1, 0), 18, TIME, 30);
            FxNet.flare(l, at.add(0, 2.4, 0), 5F, BRIGHT, 20);
            FxNet.shake(l, at, 40, 0.8F, 20);
            if (want == 3) FxNet.flashAround(l, at, 40, DEEP, 0.35F, 30);
            Fx.sound(l, at, BossSounds.t(BossSounds.Theme.CLOCK, SoundEvents.WARDEN_SONIC_BOOM), 1.6F, 0.7F);
        });
        later(BREAK_TICKS, this::setPause);
    }

    // ------------------------------------------------------------------ attacks

    private void startAttack(ServerLevel l, int atk, LivingEntity target, List<ServerPlayer> inside) {
        lastAtk = atk;
        atkTick = tickCount;
        entityData.set(ATTACK, atk);
        String bark = switch (atk) {
            case ATK_TICK -> "tick"; case ATK_STOPWATCH -> "stopwatch"; case ATK_REWIND -> "rewind"; case ATK_ECHO -> "echo";
            case ATK_DASH -> "dash"; case ATK_SLOW -> "slow"; case ATK_PENDULUM -> "pendulum"; case ATK_STORM -> "storm";
            case ATK_SAND -> "sand"; case ATK_MIDNIGHT -> "midnight"; case ATK_LAST -> "last"; default -> null; };
        if (bark != null && (atk == ATK_LAST || atk == ATK_MIDNIGHT || atk == ATK_REWIND || (tickCount - barkAt > 140 && random.nextFloat() < 0.6F))) say(bark, 70);
        else if (tickCount - barkAt > 420 && random.nextFloat() < 0.45F) say("taunt" + (1 + random.nextInt(4)), 90);
        switch (atk) {
            case ATK_TICK -> tickSlash(l, target);
            case ATK_STOPWATCH -> stopwatch(l, target);
            case ATK_REWIND -> rewind(l, inside);
            case ATK_ECHO -> echoes(l, target);
            case ATK_DASH -> hasteDash(l, target);
            case ATK_SLOW -> slowField(l);
            case ATK_PENDULUM -> pendulum(l, target);
            case ATK_STORM -> storm(l);
            case ATK_SAND -> sand(l, target);
            case ATK_MIDNIGHT -> midnight(l);
            case ATK_LAST -> timeStop(l, inside);
            default -> { }
        }
    }

    /** Lab test harness only (/infinity_dev_boss, -Dinfinity.dev): interrupts whatever it does and forces one attack. */
    public boolean devAttack(int atk) {
        if (!(level() instanceof ServerLevel l) || !started || frozen() > 0) return false;
        pending.clear();
        channeling = false;
        entityData.set(ATTACK, ATK_NONE);
        List<ServerPlayer> inside = arenaPlayers(l);
        LivingEntity target = nearest(inside);
        if (target == null) return false;
        startAttack(l, atk, target, inside);
        return true;
    }

    private void finish(int at) {
        later(at, () -> { entityData.set(ATTACK, ATK_NONE); channeling = false; setPause(); });
    }

    /** Tick Slash: four cuts on the beat of the second hand, a step forward with each; each cut covers a 100° arc. */
    private void tickSlash(ServerLevel l, LivingEntity target) {
        int w = w(ATK_TICK);
        for (int i = 0; i < 4; i++) {
            final int k = i;
            int at = w + i * 7;
            later(at - 6, () -> {
                Vec3 fwd = Vec3.directionFromRotation(0, getYRot());
                for (int j = -2; j <= 2; j++) {
                    double a = Math.toRadians(getYRot() + 90 + j * 25);
                    FxNet.beam(l, position().add(0, 0.06, 0), position().add(Math.cos(a) * 4.5, 0.06, Math.sin(a) * 4.5), WARN, 0.06F, 6);
                }
                Fx.sound(l, position(), BossSounds.t(BossSounds.Theme.CLOCK, SoundEvents.NOTE_BLOCK_HAT), 1.6F, 1.2F + k * 0.1F);
                getLookControl().setLookAt(target, 60, 60);
                setYRot(yHeadRot);
                setDeltaMovement(fwd.x * 0.55, 0.05, fwd.z * 0.55);
            });
            later(at, () -> {
                Vec3 at0 = position();
                Vec3 fwd = Vec3.directionFromRotation(0, getYRot());
                for (int j = -2; j <= 2; j++) {
                    double a = Math.toRadians(getYRot() + 90 + j * 25 + (k % 2 == 0 ? 10 : -10));
                    FxNet.beam(l, at0.add(0, 1.6, 0), at0.add(Math.cos(a) * 4.5, 1.0 + k * 0.2, Math.sin(a) * 4.5), TIME, 0.16F, 4);
                }
                Fx.sound(l, at0, BossSounds.t(BossSounds.Theme.CLOCK, SoundEvents.PLAYER_ATTACK_SWEEP), 1.6F, 1.1F + k * 0.12F);
                for (ServerPlayer p : arenaPlayers(l)) {
                    Vec3 to = p.position().subtract(at0);
                    double d = Math.sqrt(to.x * to.x + to.z * to.z);
                    if (d > 4.5 || d < 0.1 || (to.x * fwd.x + to.z * fwd.z) / d < 0.64) continue;
                    hurtPlayer(p, 4, 0.05F);
                }
            });
        }
        finish(w + 4 * 7 + 10);
    }

    /** Stopwatch: a dial opens under the target; whoever is inside when it clicks is frozen, then cut. */
    private void stopwatch(ServerLevel l, LivingEntity target) {
        int w = w(ATK_STOPWATCH);
        Vec3 c = target.position();
        later(0, () -> {
            FxNet.clock(l, FxNet.newId(), c.add(0, 0.07, 0), 4.5F, WARN, w + 4, 6F);
            FxNet.runes(l, FxNet.newId(), c.add(0, 0.05, 0), 4.5F, GOLD, w + 4, 1F);
            for (int i = 0; i < 6; i++) later(i * (w / 6), () -> Fx.sound(l, c, BossSounds.t(BossSounds.Theme.CLOCK, SoundEvents.NOTE_BLOCK_HAT), 1.6F, 1.5F));
        });
        later(w, () -> {
            Fx.sound(l, c, BossSounds.t(BossSounds.Theme.CLOCK, SoundEvents.BELL_BLOCK), 2F, 1.2F);
            Fx.sound(l, c, BossSounds.t(BossSounds.Theme.CLOCK, SoundEvents.AMETHYST_BLOCK_CHIME), 2F, 0.6F);
            FxNet.dome(l, FxNet.newId(), c, 4.5F, TIME, 50);
            for (ServerPlayer p : arenaPlayers(l))
                if (horiz(p.position(), c) <= 4.5 && Math.abs(p.getY() - c.y) < 3) hold(p, 50);
        });
        // he walks the frozen time: a cut on everyone held, from behind
        later(w + 22, () -> {
            for (ServerPlayer p : arenaPlayers(l)) {
                if (!held.containsKey(p.getUUID())) continue;
                Vec3 back = p.position().subtract(Vec3.directionFromRotation(0, p.getYRot()).scale(1.6));
                FxNet.beam(l, position().add(0, 1.5, 0), back.add(0, 1.2, 0), TIME, 0.12F, 8);
                Fx.sound(l, back, BossSounds.t(BossSounds.Theme.CLOCK, SoundEvents.ENDERMAN_TELEPORT), 1.2F, 1.4F);
                Fx.sound(l, p.position(), BossSounds.t(BossSounds.Theme.CLOCK, SoundEvents.PLAYER_ATTACK_SWEEP), 1.6F, 0.8F);
                hurtPlayer(p, 6, 0.10F);
            }
        });
        finish(w + 40);
    }

    /** Rewind: the halo spins backwards for 2 s; if not interrupted (3% of his health in damage) his wounds and
     *  place go back 5 s, and every player inside is dragged back to where they stood 3 s ago. */
    private void rewind(ServerLevel l, List<ServerPlayer> inside) {
        int w = w(ATK_REWIND);
        channeling = true;
        channelDamage = 0;
        Vec3 at = position();
        FxNet.clock(l, FxNet.newId(), at.add(0, 0.08, 0), 6, GOLD, w, -8F);
        FxNet.crown(l, FxNet.newId(), this, TIME, w);
        for (int i = 0; i < w; i += 5) later(i, () -> Fx.sound(l, at, BossSounds.t(BossSounds.Theme.CLOCK, SoundEvents.NOTE_BLOCK_HAT), 1.4F, 0.5F + (tickCount % 10) * 0.03F));
        later(w, () -> {
            if (!channeling) return;
            channeling = false;
            float[] old = self.peekFirst();
            if (old != null) {
                float back = Math.min(old[3], getHealth() + getMaxHealth() * 0.08F);
                if (back > getHealth()) setHealth(back);
                Vec3 to = new Vec3(old[0], old[1], old[2]);
                if (center == null || horiz(to, Vec3.atBottomCenterOf(center)) < ARENA_RADIUS - 2) {
                    FxNet.beam(l, position().add(0, 1.5, 0), to.add(0, 1.5, 0), TIME, 0.2F, 12);
                    teleportTo(to.x, to.y, to.z);
                }
            }
            for (ServerPlayer p : arenaPlayers(l)) {
                ArrayDeque<Vec3> tr = trail.get(p.getUUID());
                if (tr == null || tr.isEmpty() || p.isCreative()) continue;
                Vec3 was = tr.peekFirst();
                FxNet.beam(l, p.position().add(0, 1, 0), was.add(0, 1, 0), GOLD, 0.1F, 14);
                p.teleportTo(was.x, was.y, was.z);
                FxNet.flash(p, TIME, 0.25F, 10);
            }
            FxNet.shockwave(l, position().add(0, 0.1, 0), 10, TIME, 20);
            Fx.sound(l, position(), BossSounds.t(BossSounds.Theme.CLOCK, SoundEvents.BEACON_DEACTIVATE), 2F, 1.6F);
            Fx.sound(l, position(), BossSounds.t(BossSounds.Theme.CLOCK, SoundEvents.AMETHYST_BLOCK_RESONATE), 2F, 1.4F);
        });
        finish(w + 12);
    }

    /** Echo Clones: three echoes of the past take their places around the target and cut through it, one by one. */
    private void echoes(ServerLevel l, LivingEntity target) {
        int w = w(ATK_ECHO);
        Vec3 c = target.position();
        double base = random.nextDouble() * Math.PI * 2;
        int n = phase() == 3 ? 4 : 3;
        for (int i = 0; i < n; i++) {
            double a = base + i * Math.PI * 2 / n;
            Vec3 from = c.add(Math.cos(a) * 7, 0, Math.sin(a) * 7);
            Vec3 to = c.add(-Math.cos(a) * 7, 0, -Math.sin(a) * 7);
            int strike = w + i * 9;
            later(i * 4, () -> {
                FxNet.flare(l, from.add(0, 1.4, 0), 1.8F, TIME, strike - 0 + 4);
                FxNet.spiral(l, from, 0.9F, 3F, TIME, strike + 4, -1);
                FxNet.beam(l, from.add(0, 0.08, 0), to.add(0, 0.08, 0), WARN, 0.08F, strike - (int) 0);
                Fx.sound(l, from, BossSounds.t(BossSounds.Theme.CLOCK, SoundEvents.ILLUSIONER_MIRROR_MOVE), 1.4F, 0.8F + 0.1F * (float) Math.sin(a));
            });
            later(strike, () -> {
                FxNet.beam(l, from.add(0, 1.2, 0), to.add(0, 1.2, 0), TIME, 0.35F, 6);
                FxNet.beam(l, from.add(0, 1.2, 0), to.add(0, 1.2, 0), BRIGHT, 0.12F, 6);
                Fx.sound(l, from, BossSounds.t(BossSounds.Theme.CLOCK, SoundEvents.PLAYER_ATTACK_SWEEP), 1.6F, 1.3F);
                for (ServerPlayer p : arenaPlayers(l))
                    if (distToSegment(p.position(), from, to) < 1.3 && Math.abs(p.getY() - c.y) < 2.5) hurtPlayer(p, 5, 0.07F);
            });
        }
        finish(w + n * 9 + 8);
    }

    /** Haste Dash: four zig-zag blinks through the arena, each shown by a line a beat before. */
    private void hasteDash(ServerLevel l, LivingEntity target) {
        int w = w(ATK_DASH);
        int n = phase() == 3 ? 5 : 4;
        int t = 0;
        for (int i = 0; i < n; i++) {
            final int k = i;
            int tell = t, strike = t + w;
            later(tell, () -> {
                Vec3 from = position();
                Vec3 to = dashTarget(l, target, k);
                FxNet.beam(l, from.add(0, 0.08, 0), to.add(0, 0.08, 0), WARN, 0.12F, w);
                Fx.sound(l, from, BossSounds.t(BossSounds.Theme.CLOCK, SoundEvents.NOTE_BLOCK_HAT), 1.6F, 1.6F);
                later(w, () -> {
                    Vec3 f = position();
                    FxNet.beam(l, f.add(0, 1.4, 0), to.add(0, 1.4, 0), TIME, 0.3F, 8);
                    FxNet.beam(l, f.add(0, 1.4, 0), to.add(0, 1.4, 0), BRIGHT, 0.1F, 8);
                    Fx.at(l, ParticleTypes.END_ROD, f.add(0, 1.4, 0), 10, 0.5, 0.05);
                    Fx.sound(l, f, BossSounds.t(BossSounds.Theme.CLOCK, SoundEvents.ENDERMAN_TELEPORT), 1.4F, 1.6F);
                    Fx.sound(l, to, BossSounds.t(BossSounds.Theme.CLOCK, SoundEvents.PLAYER_ATTACK_SWEEP), 1.4F, 1.4F);
                    for (ServerPlayer p : arenaPlayers(l)) if (distToSegment(p.position(), f, to) < 1.4) hurtPlayer(p, 5, 0.06F);
                    teleportTo(to.x, to.y, to.z);
                    lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, target.position());
                });
            });
            t = strike + 4;
        }
        finish(t + 8);
    }

    /** A point past the target on a zig-zag, on solid floor inside the arena; falls back to beside the target. */
    private Vec3 dashTarget(ServerLevel l, LivingEntity target, int k) {
        Vec3 dir = target.position().subtract(position());
        dir = new Vec3(dir.x, 0, dir.z);
        if (dir.lengthSqr() < 0.01) dir = Vec3.directionFromRotation(0, getYRot());
        dir = dir.normalize().yRot((float) Math.toRadians(k % 2 == 0 ? 35 : -35));
        Vec3 to = target.position().add(dir.scale(4));
        Vec3 c = center == null ? position() : Vec3.atBottomCenterOf(center);
        if (horiz(to, c) > ARENA_RADIUS - 3) to = target.position().add(dir.scale(-2));
        BlockPos p = BlockPos.containing(to);
        for (int dy = 0; dy < 3; dy++) if (!l.getBlockState(p.above(dy)).getCollisionShape(l, p.above(dy)).isEmpty()) return target.position();
        if (l.getBlockState(p.below()).getCollisionShape(l, p.below()).isEmpty()) return target.position();
        return Vec3.atBottomCenterOf(p);
    }

    /** Slow Field: a great dial around him; everyone inside moves as through syrup while the second hand fires. */
    private void slowField(ServerLevel l) {
        int w = w(ATK_SLOW);
        Vec3 c = position();
        final double R = 10;
        FxNet.clock(l, FxNet.newId(), c.add(0, 0.07, 0), (float) R, GOLD, w + 90, 0.6F);
        FxNet.runes(l, FxNet.newId(), c.add(0, 0.05, 0), (float) R, TIME, w + 90, 0.4F);
        Fx.sound(l, c, BossSounds.t(BossSounds.Theme.CLOCK, SoundEvents.BEACON_AMBIENT), 2.5F, 0.5F);
        for (int t = w; t < w + 90; t += 5) later(t, () -> {
            for (ServerPlayer p : arenaPlayers(l)) if (horiz(p.position(), c) <= R) {
                p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 12, 3, false, false, true));
                p.addEffect(new MobEffectInstance(MobEffects.JUMP, 12, 128, false, false, false));   // no jumping out of it
                Fx.at(l, ParticleTypes.REVERSE_PORTAL, p.position().add(0, 1, 0), 2, 0.4, 0.01);
            }
        });
        for (int v = 0; v < 6; v++) {
            int tell = w + 6 + v * 14;
            later(tell, () -> {
                for (ServerPlayer p : arenaPlayers(l)) {
                    if (horiz(p.position(), c) > R + 2) continue;
                    Vec3 aim = p.position();
                    FxNet.beam(l, position().add(0, 2.2, 0), aim.add(0, 1, 0), WARN, 0.04F, 8);
                    later(8, () -> {
                        FxNet.beam(l, position().add(0, 2.2, 0), aim.add(0, 1, 0), TIME, 0.14F, 4);
                        Fx.sound(l, aim, BossSounds.t(BossSounds.Theme.CLOCK, SoundEvents.NOTE_BLOCK_HAT), 1.6F, 2F);
                        if (p.isAlive() && p.position().distanceTo(aim) < 1.2) hurtPlayer(p, 3, 0.04F);
                    });
                }
            });
        }
        finish(w + 96);
    }

    /** Pendulum: a blade on a chain sweeps the arena twice along a marked band; leave the band or time the pass. */
    private void pendulum(ServerLevel l, LivingEntity target) {
        int w = w(ATK_PENDULUM);
        Vec3 c = center == null ? position() : Vec3.atBottomCenterOf(center);
        Vec3 u = target.position().subtract(c);
        u = new Vec3(u.x, 0, u.z);
        u = u.lengthSqr() < 0.01 ? new Vec3(1, 0, 0) : u.normalize();
        Vec3 v = new Vec3(-u.z, 0, u.x);
        final Vec3 fu = u, fv = v;
        final double half = 6.5, reach = 15;
        later(0, () -> {
            FxNet.beam(l, c.add(fu.scale(-reach)).add(fv.scale(half)).add(0, 0.07, 0), c.add(fu.scale(reach)).add(fv.scale(half)).add(0, 0.07, 0), WARN, 0.12F, w + PENDULUM_SWING * 2);
            FxNet.beam(l, c.add(fu.scale(-reach)).add(fv.scale(-half)).add(0, 0.07, 0), c.add(fu.scale(reach)).add(fv.scale(-half)).add(0, 0.07, 0), WARN, 0.12F, w + PENDULUM_SWING * 2);
            FxNet.portal(l, FxNet.newId(), c.add(0, 14, 0), new Vec3(0, -1, 0), 3F, GOLD, w + PENDULUM_SWING * 2);
            Fx.sound(l, c, BossSounds.t(BossSounds.Theme.CLOCK, SoundEvents.CHAIN_PLACE), 2.5F, 0.6F);
        });
        Map<UUID, Integer> lastHit = new HashMap<>();
        for (int t = 0; t <= PENDULUM_SWING * 2; t++) {
            final int tt = t;
            later(w + t, () -> {
                double s = reach * Math.cos(Math.PI * tt / PENDULUM_SWING);
                Vec3 mid = c.add(fu.scale(s));
                Vec3 a = mid.add(fv.scale(half)).add(0, 1.0, 0), b = mid.add(fv.scale(-half)).add(0, 1.0, 0);
                FxNet.beam(l, a, b, GOLD, 0.45F, 2);
                FxNet.beam(l, a.add(0, 0.2, 0), b.add(0, 0.2, 0), TIME, 0.18F, 2);
                if (tt % 3 == 0) FxNet.beam(l, c.add(0, 14, 0), mid.add(0, 1.4, 0), 0x8A8070, 0.06F, 3);
                if (tt % 10 == 0) Fx.sound(l, mid, BossSounds.t(BossSounds.Theme.CLOCK, SoundEvents.PLAYER_ATTACK_SWEEP), 2F, 0.5F);
                for (ServerPlayer p : arenaPlayers(l)) {
                    Vec3 rel = p.position().subtract(c);
                    double along = rel.x * fu.x + rel.z * fu.z, side = rel.x * fv.x + rel.z * fv.z;
                    if (Math.abs(along - s) < 1.2 && Math.abs(side) < half && p.getY() - c.y < 3) {
                        Integer h = lastHit.get(p.getUUID());
                        if (h != null && tt - h < 12) continue;
                        lastHit.put(p.getUUID(), tt);
                        hurtPlayer(p, 8, 0.12F);
                        p.push(fu.x * Math.signum(-Math.sin(Math.PI * tt / PENDULUM_SWING)) * 1.2, 0.5, fu.z * Math.signum(-Math.sin(Math.PI * tt / PENDULUM_SWING)) * 1.2);
                        p.hurtMarked = true;
                    }
                }
            });
        }
        finish(w + PENDULUM_SWING * 2 + 8);
    }

    /** Storm of Ages: three waves of marked strikes under every player (lightning of the hours) with hail. */
    private void storm(ServerLevel l) {
        int w = w(ATK_STORM);
        Vec3 c = center == null ? position() : Vec3.atBottomCenterOf(center);
        FxNet.flashAround(l, c, 40, 0x103820, 0.25F, w + 90);
        Fx.sound(l, c, BossSounds.t(BossSounds.Theme.CLOCK, SoundEvents.LIGHTNING_BOLT_THUNDER), 2F, 0.5F);
        for (int t = 0; t < w + 90; t += 3) later(t, () -> {
            for (int i = 0; i < 6; i++) {
                double a = random.nextDouble() * Math.PI * 2, r = random.nextDouble() * ARENA_RADIUS;
                Vec3 p = c.add(Math.cos(a) * r, 9, Math.sin(a) * r);
                l.sendParticles(ParticleTypes.ITEM_SNOWBALL, p.x, p.y, p.z, 1, 0.2, 0.2, 0.2, 0.05);
            }
        });
        for (int wave = 0; wave < 3; wave++) {
            final int ww = wave;
            later(wave * 28, () -> {
                for (ServerPlayer p : arenaPlayers(l)) {
                    int marks = ww == 2 ? 3 : 1;
                    for (int m = 0; m < marks; m++) {
                        Vec3 spot = m == 0 ? p.position() : p.position().add(random.nextGaussian() * 3, 0, random.nextGaussian() * 3);
                        FxNet.runes(l, FxNet.newId(), spot.add(0, 0.06, 0), 2.2F, WARN, w, 3F);
                        later(w, () -> {
                            LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(l);
                            if (bolt != null) { bolt.moveTo(spot.x, spot.y, spot.z); bolt.setVisualOnly(true); l.addFreshEntity(bolt); }
                            FxNet.pillar(l, FxNet.newId(), spot, 1.2F, 12, TIME, 10);
                            FxNet.shockwave(l, spot.add(0, 0.1, 0), 3, BRIGHT, 10);
                            for (ServerPlayer q : arenaPlayers(l)) if (horiz(q.position(), spot) < 2.2) hurtPlayer(q, 6, 0.08F);
                        });
                    }
                }
            });
        }
        finish(w + 3 * 28 + 10);
    }

    /** Hourglass Sand: the hourglass empties onto the floor; a vortex of sand drags everyone toward its grinding heart. */
    private void sand(ServerLevel l, LivingEntity target) {
        int w = w(ATK_SAND);
        Vec3 c = target.position();
        var dust = new BlockParticleOption(ParticleTypes.FALLING_DUST, Blocks.SAND.defaultBlockState());
        FxNet.runes(l, FxNet.newId(), c.add(0, 0.06, 0), 8, GOLD, w + 70, -2F);
        FxNet.runes(l, FxNet.newId(), c.add(0, 0.07, 0), 1.8F, WARN, w + 70, 4F);
        Fx.sound(l, c, BossSounds.t(BossSounds.Theme.CLOCK, SoundEvents.SAND_BREAK), 2F, 0.5F);
        for (int t = 0; t < w + 70; t += 2) {
            final int tt = t;
            later(t, () -> {
                for (int i = 0; i < 8; i++) {
                    double a = tt * 0.3 + i * Math.PI / 4, r = 8 - (tt % 20) * 0.35;
                    Vec3 p = c.add(Math.cos(a) * r, 0.2, Math.sin(a) * r);
                    l.sendParticles(dust, p.x, p.y + 1.5, p.z, 1, 0.2, 0.3, 0.2, 0);
                }
                if (tt % 8 == 0) Fx.sound(l, c, BossSounds.t(BossSounds.Theme.CLOCK, SoundEvents.SAND_STEP), 1.5F, 0.6F);
                if (tt < w) return;
                for (ServerPlayer p : arenaPlayers(l)) {
                    double d = horiz(p.position(), c);
                    if (d > 8.5 || p.isCreative()) continue;
                    Vec3 pull = c.subtract(p.position());
                    double k = 0.11 * (phase() == 3 ? 1.4 : 1.0);
                    p.push(pull.x / Math.max(d, 0.5) * k, 0, pull.z / Math.max(d, 0.5) * k);
                    p.hurtMarked = true;
                    if (d < 1.8 && tt % 10 == 0) hurtPlayer(p, 3, 0.05F);
                }
            });
        }
        later(w + 70, () -> {
            FxNet.shockwave(l, c.add(0, 0.1, 0), 6, GOLD, 16);
            l.sendParticles(dust, c.x, c.y + 1, c.z, 60, 2, 1, 2, 0);
            Fx.sound(l, c, BossSounds.t(BossSounds.Theme.CLOCK, SoundEvents.SAND_BREAK), 2.5F, 0.4F);
            for (ServerPlayer p : arenaPlayers(l)) if (horiz(p.position(), c) < 3) hurtPlayer(p, 6, 0.08F);
        });
        finish(w + 78);
    }

    /** Midnight: twelve hours light around the arena one after another and burst; when the hands meet at twelve, a
     *  ring rolls out from him (jump it). */
    private void midnight(ServerLevel l) {
        int w = w(ATK_MIDNIGHT);
        Vec3 c = center == null ? position() : Vec3.atBottomCenterOf(center);
        FxNet.clock(l, FxNet.newId(), c.add(0, 0.07, 0), 11, TIME, w + 12 * 6 + 40, 2F);
        for (int h = 0; h < 12; h++) {
            double a = -Math.PI / 2 + h * Math.PI / 6;
            Vec3 spot = c.add(Math.cos(a) * 9.5, 0, Math.sin(a) * 9.5);
            int lit = w + h * 6;
            later(lit - 16, () -> {
                FxNet.runes(l, FxNet.newId(), spot.add(0, 0.06, 0), 2.4F, WARN, 18, 2F);
                Fx.sound(l, spot, BossSounds.t(BossSounds.Theme.CLOCK, SoundEvents.BELL_BLOCK), 1.6F, 0.5F + 0.04F * (float) Math.cos(a));
            });
            later(lit, () -> {
                FxNet.pillar(l, FxNet.newId(), spot, 1.6F, 10, TIME, 12);
                FxNet.flare(l, spot.add(0, 1, 0), 2F, BRIGHT, 8);
                for (ServerPlayer p : arenaPlayers(l)) if (horiz(p.position(), spot) < 2.4) hurtPlayer(p, 7, 0.10F);
            });
        }
        int ring = w + 12 * 6 + 10;
        later(ring - 14, () -> { FxNet.runes(l, FxNet.newId(), c.add(0, 0.05, 0), 4, WARN, 16, 3F); Fx.sound(l, c, BossSounds.t(BossSounds.Theme.CLOCK, SoundEvents.BELL_BLOCK), 3F, 0.4F); });
        later(ring, () -> { FxNet.shockwave(l, c.add(0, 0.1, 0), 16, TIME, 26); FxNet.shake(l, c, 32, 0.9F, 14); Fx.sound(l, c, BossSounds.t(BossSounds.Theme.CLOCK, SoundEvents.WARDEN_SONIC_BOOM), 2F, 0.8F); });
        for (int s = 0; s < 16; s++) {
            final double r0 = s, r1 = s + 1.2;
            later(ring + 1 + s, () -> {
                for (ServerPlayer p : arenaPlayers(l)) {
                    double d = horiz(p.position(), c);
                    if (d >= r0 && d < r1 && p.onGround() && Math.abs(p.getY() - c.y) < 2.5) { hurtPlayer(p, 8, 0.12F); p.push(0, 0.8, 0); p.hurtMarked = true; }
                }
            });
        }
        finish(ring + 22);
    }

    /** Time Stop (once, at 10%): the world goes still and green; he walks to each frozen player and leaves a cut that
     *  lands all at once when time starts again. */
    private void timeStop(ServerLevel l, List<ServerPlayer> inside) {
        int w = w(ATK_LAST);
        Vec3 c = position();
        FxNet.clock(l, FxNet.newId(), c.add(0, 0.08, 0), 18, BRIGHT, w + STOP_TICKS + 10, -0.2F);
        for (int i = 0; i < 6; i++) later(i * (w / 6), () -> Fx.sound(l, c, BossSounds.t(BossSounds.Theme.CLOCK, SoundEvents.NOTE_BLOCK_HAT), 2F, 0.5F));
        later(w, () -> {
            Fx.sound(l, c, BossSounds.t(BossSounds.Theme.CLOCK, SoundEvents.BELL_BLOCK), 3F, 0.3F);
            Fx.sound(l, c, BossSounds.t(BossSounds.Theme.CLOCK, SoundEvents.BEACON_DEACTIVATE), 3F, 0.4F);
            FxNet.flashAround(l, c, 40, DEEP, 0.45F, STOP_TICKS);
            for (ServerPlayer p : arenaPlayers(l)) hold(p, STOP_TICKS);
        });
        List<ServerPlayer> marked = new ArrayList<>(inside);
        int per = Math.max(8, (STOP_TICKS - 20) / Math.max(1, marked.size()));
        for (int i = 0; i < marked.size(); i++) {
            ServerPlayer p = marked.get(i);
            later(w + 6 + i * per, () -> {
                if (!p.isAlive()) return;
                Vec3 by = p.position().add(Vec3.directionFromRotation(0, p.getYRot()).scale(-1.8));
                FxNet.beam(l, position().add(0, 1.4, 0), by.add(0, 1.4, 0), TIME, 0.15F, STOP_TICKS);
                teleportTo(by.x, by.y, by.z);
                Fx.sound(l, by, BossSounds.t(BossSounds.Theme.CLOCK, SoundEvents.ENDERMAN_TELEPORT), 1.2F, 0.6F);
                FxNet.beam(l, p.position().add(-1, 2, -1), p.position().add(1, 0.2, 1), WARN, 0.06F, STOP_TICKS);
            });
        }
        later(w + STOP_TICKS, () -> {
            Fx.sound(l, position(), BossSounds.t(BossSounds.Theme.CLOCK, SoundEvents.WARDEN_SONIC_BOOM), 2F, 1.2F);
            for (ServerPlayer p : marked) if (p.isAlive() && arenaPlayers(l).contains(p)) {
                FxNet.flare(l, p.position().add(0, 1, 0), 2.5F, BRIGHT, 10);
                hurtPlayer(p, 6, 0.30F);
            }
            held.clear();
        });
        finish(w + STOP_TICKS + 14);
    }

    // ------------------------------------------------------------------ frozen time / trails

    private void hold(ServerPlayer p, int ticks) {
        if (p.isCreative() || p.isSpectator()) return;
        held.put(p.getUUID(), new Held(p.position(), tickCount + ticks));
        FxNet.flash(p, TIME, 0.3F, 8);
    }

    private void tickHeld(ServerLevel l) {
        if (held.isEmpty()) return;
        var green = new DustParticleOptions(new Vector3f(0.3F, 1F, 0.45F), 1.0F);
        held.entrySet().removeIf(en -> {
            ServerPlayer p = l.getServer().getPlayerList().getPlayer(en.getKey());
            if (p == null || !p.isAlive() || tickCount > en.getValue().until || isDeadOrDying()) return true;
            Vec3 at = en.getValue().pos;
            if (p.position().distanceToSqr(at) > 0.01) p.teleportTo(at.x, at.y, at.z);
            p.setDeltaMovement(Vec3.ZERO);
            p.hurtMarked = true;
            p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 4, 9, false, false, false));
            if (tickCount % 3 == 0) l.sendParticles(green, at.x, at.y + 1, at.z, 3, 0.35, 0.6, 0.35, 0);
            return false;
        });
    }

    private void recordTrails(List<ServerPlayer> inside) {
        for (ServerPlayer p : inside) {
            ArrayDeque<Vec3> q = trail.computeIfAbsent(p.getUUID(), k -> new ArrayDeque<>());
            q.addLast(p.position());
            while (q.size() > 12) q.removeFirst();
        }
        if (trail.size() > 16) trail.clear();
    }

    // ------------------------------------------------------------------ damage

    private void hurtPlayer(ServerPlayer p, float base, float pct) {
        GuardianDamage.hit(this, p, base, pct);
    }

    @Override
    public boolean hurt(DamageSource src, float amount) {
        if (level().isClientSide) return super.hurt(src, amount);
        if (src.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) return super.hurt(src, amount);
        if (!started || frozen() > 0) return false;
        if (src.getEntity() == this) return false;
        float dealt = Math.min(amount, getMaxHealth() * 0.04F);
        boolean ok = super.hurt(src, dealt);
        if (ok && src.getEntity() instanceof ServerPlayer p) damageBy.merge(p.getUUID(), dealt, Float::sum);
        if (ok && channeling && level() instanceof ServerLevel l) {
            channelDamage += dealt;
            if (channelDamage >= getMaxHealth() * 0.03F) {
                // Rewind broken: the halo cracks and he staggers, open for a moment
                channeling = false;
                pending.clear();
                entityData.set(ATTACK, ATK_NONE);
                cooldown = 50;
                FxNet.flare(l, position().add(0, 3.6, 0), 3F, WARN, 12);
                Fx.sound(l, position(), BossSounds.t(BossSounds.Theme.CLOCK, SoundEvents.GLASS_BREAK), 2F, 0.6F);
                say("broken", 70);
            }
        }
        if (ok) checkPhase();
        return ok;
    }

    // ------------------------------------------------------------------ death: the hands run backwards and he comes apart into gears

    @Override
    public void die(DamageSource cause) {
        super.die(cause);
        pending.clear();
        held.clear();
        entityData.set(ATTACK, ATK_NONE);
        bar.setProgress(0);
        if (level() instanceof ServerLevel l) {
            say("death", 120);
            Fx.sound(l, position(), BossSounds.t(BossSounds.Theme.CLOCK, SoundEvents.BELL_BLOCK), 3F, 0.4F);
            FxNet.clock(l, FxNet.newId(), position().add(0, 0.08, 0), 8, GOLD, DEATH_TICKS, -12F);
        }
    }

    @Override
    protected void tickDeath() {
        ++deathTime;
        if (level() instanceof ServerLevel l) {
            Vec3 at = position();
            if (deathTime % 5 == 0) {
                Fx.at(l, ParticleTypes.END_ROD, at.add(0, 2, 0), 6, 0.8, 0.06);
                Fx.sound(l, at, BossSounds.t(BossSounds.Theme.CLOCK, SoundEvents.NOTE_BLOCK_HAT), 1.2F, 2F - deathTime / (float) DEATH_TICKS * 1.5F);
            }
            if (deathTime % 20 == 0) Fx.sound(l, at, BossSounds.t(BossSounds.Theme.CLOCK, SoundEvents.CHAIN_BREAK), 1.4F, 1.2F);
            if (deathTime == DEATH_TICKS - 10) {
                FxNet.shockwave(l, at.add(0, 0.1, 0), 12, TIME, 24);
                FxNet.flare(l, at.add(0, 2.2, 0), 5F, BRIGHT, 16);
                Fx.sound(l, at, BossSounds.t(BossSounds.Theme.CLOCK, SoundEvents.AMETHYST_BLOCK_BREAK), 2F, 0.5F);
            }
            if (deathTime >= DEATH_TICKS) {
                dropRewards(l);
                if (carriesStone()) StoneSeats.release(l, StoneSeats.TIME, at.add(0, 2.2, 0));
                remove(RemovalReason.KILLED);
                bar.removeAllPlayers();
            }
        }
    }

    @Override
    public boolean killedEntity(ServerLevel l, LivingEntity victim) {
        if (victim instanceof Player p) {
            StoneBossLedger.get(l.getServer()).addKill("clockmaker", p.getGameProfile().getName());
            later(10, () -> say(random.nextBoolean() ? "kill1" : "kill2", 80));
        }
        return super.killedEntity(l, victim);
    }

    private void dropRewards(ServerLevel l) {
        float total = 0;
        for (float f : damageBy.values()) total += f;
        for (Map.Entry<UUID, Float> en : damageBy.entrySet()) {
            if (total > 0 && en.getValue() / total < 0.05F) continue;
            Player p = l.getPlayerByUUID(en.getKey());
            if (p == null) continue;
            give(p, new ItemStack(com.infinitystones.tensura.registry.ModEntities.CLOCKWORK_HEART.get()));
            com.infinitystones.tensura.residue.Residues.bossReward(p, com.infinitystones.tensura.skill.Stone.TIME, !carriesStone());
        }
        BossDiary.drop(l, "clockmaker", position().add(0, 1, 0));
    }

    private static void give(Player p, ItemStack s) { if (!p.getInventory().add(s)) p.drop(s, false); }

    @Override protected void dropCustomDeathLoot(ServerLevel l, DamageSource s, boolean b) { }

    // ------------------------------------------------------------------ helpers

    private List<ServerPlayer> arenaPlayers(ServerLevel l) {
        Vec3 c = center == null ? position() : Vec3.atBottomCenterOf(center);
        List<ServerPlayer> out = new ArrayList<>();
        for (ServerPlayer p : l.getEntitiesOfClass(ServerPlayer.class, new AABB(c, c).inflate(ARENA_RADIUS, 12, ARENA_RADIUS)))
            if (p.isAlive() && !p.isSpectator() && horiz(p.position(), c) <= ARENA_RADIUS) out.add(p);
        return out;
    }

    @Nullable
    private LivingEntity nearest(List<ServerPlayer> list) {
        ServerPlayer best = null;
        double bd = Double.MAX_VALUE;
        for (ServerPlayer p : list) { double d = distanceToSqr(p); if (d < bd && !p.isCreative()) { bd = d; best = p; } }
        return best == null && !list.isEmpty() ? list.get(0) : best;
    }

    private static double horiz(Vec3 a, Vec3 b) {
        double dx = a.x - b.x, dz = a.z - b.z;
        return Math.sqrt(dx * dx + dz * dz);
    }

    /** Horizontal distance from p to the segment a-b. */
    private static double distToSegment(Vec3 p, Vec3 a, Vec3 b) {
        double abx = b.x - a.x, abz = b.z - a.z, len = abx * abx + abz * abz;
        double t = len < 1e-6 ? 0 : Mth.clamp(((p.x - a.x) * abx + (p.z - a.z) * abz) / len, 0, 1);
        double x = a.x + abx * t - p.x, z = a.z + abz * t - p.z;
        return Math.sqrt(x * x + z * z);
    }

    private void later(int ticks, Runnable r) { pending.add(new Pending(tickCount + ticks, r)); }

    private void runPending() {
        if (pending.isEmpty()) return;
        List<Pending> due = new ArrayList<>();
        pending.removeIf(p -> { if (p.at <= tickCount) { due.add(p); return true; } return false; });
        for (Pending p : due) p.run.run();
    }
}
