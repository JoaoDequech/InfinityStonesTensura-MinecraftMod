package com.infinitystones.tensura.entity.boss;

import com.infinitystones.tensura.skill.ability.extra.Fx;
import com.infinitystones.tensura.skill.ability.extra.fx.FxNet;
import net.minecraft.core.BlockPos;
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
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Titan of Magma and Chains — the Power Stone guardian (design: notes/1.2.0/boss-power.md). Slow, heavy, brute force,
 * reach by chains, a floor that shakes. Every blow is telegraphed (ground marks + sound) before it lands; nothing hits
 * out of nowhere. Health and damage scale with the players inside the arena (count, their max health and attack), a
 * single hit never takes more than 4% of its health, it never despawns and resets if the arena stays empty.
 * Phases: Chains (100-66%) → Eruption (66-33%, faster, Molten Tide / Geysers) → Exposed Core (33-0%, the chest plates
 * open, the core takes double damage from the front, Forge Combo, Ember Rain, one Last Strike at 10%).
 */
public class TitanEntity extends Monster {
    private static final EntityDataAccessor<Integer> PHASE = SynchedEntityData.defineId(TitanEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> ATTACK = SynchedEntityData.defineId(TitanEntity.class, EntityDataSerializers.INT);
    /** Remaining frozen ticks (intro / phase change); the client plays the matching cinematic pose. */
    private static final EntityDataAccessor<Integer> FROZEN = SynchedEntityData.defineId(TitanEntity.class, EntityDataSerializers.INT);
    /** True while it still holds the Power Stone in its chest (only when summoned by the rite and the stone is unclaimed). */
    private static final EntityDataAccessor<Boolean> CARRIES = SynchedEntityData.defineId(TitanEntity.class, EntityDataSerializers.BOOLEAN);

    public static final int ATK_NONE = 0, ATK_SLAM = 1, ATK_LASH = 2, ATK_HOOK = 3, ATK_STOMP = 4, ATK_GEYSER = 5,
            ATK_TIDE = 6, ATK_EMBERS = 7, ATK_COMBO = 8, ATK_LAST = 9, ATK_INTRO = 10, ATK_BREAK = 11,
            ATK_RUSH = 12, ATK_LEAP = 13, ATK_BEAM = 14,
            // Power Stone powers: the Titan carries the real stone, not a residue
            ATK_ORBS = 15, ATK_GRIP = 16, ATK_NOVA = 17, ATK_FIST = 18, ATK_OVERLOAD = 19, ATK_RIFT = 20;
    /** Wind-up (telegraph) length per attack, in ticks: the client times its anticipation pose to it. */
    public static int windup(int atk) {
        return switch (atk) {
            case ATK_SLAM -> 24; case ATK_LASH -> 18; case ATK_HOOK -> 16; case ATK_STOMP -> 12; case ATK_GEYSER -> 20;
            case ATK_TIDE -> 30; case ATK_EMBERS -> 25; case ATK_COMBO -> 12; case ATK_LAST -> 50;
            case ATK_RUSH -> 22; case ATK_LEAP -> 20; case ATK_BEAM -> 30;
            case ATK_ORBS -> 26; case ATK_GRIP -> 24; case ATK_NOVA -> 30; case ATK_FIST -> 18; case ATK_OVERLOAD -> 40; case ATK_RIFT -> 20;
            default -> 20;
        };
    }

    public static final int INTRO_TICKS = 90, BREAK_TICKS = 70, DEATH_TICKS = 120;
    public static final double ARENA_RADIUS = 24;
    private static final int MAGMA = 0x8A3CFF, EMBER = 0xC890FF, WHITE_HOT = 0xF4E8FF, WARN = 0xFF3A6A, POWER = 0xA040FF, POWER_HOT = 0xF0D8FF;
    public static final int RUSH_TICKS = 12, LEAP_AIR = 16, BEAM_SWEEP = 40, GRIP_HOLD = 18, OVERLOAD_VOLLEYS = 5;

    private final ServerBossEvent bar = new ServerBossEvent(getDisplayName(), BossEvent.BossBarColor.PURPLE, BossEvent.BossBarOverlay.NOTCHED_10);
    @Nullable private BlockPos center;
    private boolean started, lastStrikeUsed;
    private int cooldown = 40, emptyTicks, lastAtk, atkTick, barkAt = -400;

    /** The Titan speaks: crazed, laughing, begging for more (see BossVoice). */
    private void say(String line, int life) { BossVoice.say(this, "titan", line, EMBER, BossVoice.STYLE_MAD, life); barkAt = tickCount; }

    private float scaledMax = 900;
    private final Map<UUID, Float> damageBy = new HashMap<>();
    private record Pending(int at, Runnable run) {}
    private final List<Pending> pending = new ArrayList<>();

    public TitanEntity(EntityType<? extends TitanEntity> type, Level level) {
        super(type, level);
        setPersistenceRequired();
        xpReward = 400;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 900)
                .add(Attributes.ATTACK_DAMAGE, 12)
                .add(Attributes.MOVEMENT_SPEED, 0.17)
                .add(Attributes.FOLLOW_RANGE, 48)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.STEP_HEIGHT, 1.5)
                .add(Attributes.ARMOR, 12);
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
    public boolean coreOpen() { return phase() >= 3; }
    public boolean carriesStone() { return entityData.get(CARRIES); }
    public void setCarriesStone(boolean v) { entityData.set(CARRIES, v); }

    // ------------------------------------------------------------------ persistence

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("TitanPhase", phase());
        tag.putBoolean("TitanStarted", started);
        tag.putBoolean("TitanLast", lastStrikeUsed);
        tag.putFloat("TitanMax", scaledMax);
        tag.putBoolean("TitanStone", carriesStone());
        if (center != null) tag.putLong("TitanCenter", center.asLong());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        entityData.set(PHASE, Math.max(1, tag.getInt("TitanPhase")));
        started = tag.getBoolean("TitanStarted");
        lastStrikeUsed = tag.getBoolean("TitanLast");
        if (tag.contains("TitanMax")) scaledMax = tag.getFloat("TitanMax");
        setCarriesStone(tag.getBoolean("TitanStone"));
        if (tag.contains("TitanCenter")) center = BlockPos.of(tag.getLong("TitanCenter"));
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
        if (center == null) center = blockPosition();
        bar.setProgress(Mth.clamp(getHealth() / getMaxHealth(), 0, 1));
        runPending();
        if (isDeadOrDying()) return;
        List<ServerPlayer> inside = arenaPlayers(l);

        if (!started) {
            if (!inside.isEmpty()) beginFight(l, inside);
            return;
        }
        // anti-cheese: nobody in the arena for 15 s → walk home, full health, the fight starts over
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
            if (pending.isEmpty()) { entityData.set(ATTACK, ATK_NONE); setPause(); return; }   // watchdog: an attack with nothing left to run is over
            getNavigation().stop();
            return; // the pending timeline clears it
        }

        LivingEntity target = nearest(inside);
        if (target == null) return;
        setTarget(target);
        getLookControl().setLookAt(target, 20, 20);
        // phase 1: chained, never further than 10 blocks from the centre
        double leash = phase() == 1 ? 10 : ARENA_RADIUS - 3;
        Vec3 c = Vec3.atBottomCenterOf(center);
        if (distanceToSqr(target) > 36 && target.position().distanceTo(c) < leash + 4) getNavigation().moveTo(target, phase() == 1 ? 0.8 : 0.95);
        else getNavigation().stop();
        if (position().distanceTo(c) > leash) getNavigation().moveTo(c.x, c.y, c.z, 0.9);

        if (phase() == 3 && !lastStrikeUsed && getHealth() <= getMaxHealth() * 0.10F) { lastStrikeUsed = true; startAttack(l, ATK_LAST, target, inside); return; }
        if (--cooldown > 0) return;
        startAttack(l, pick(target, inside), target, inside);
    }

    private int pick(LivingEntity target, List<ServerPlayer> inside) {
        double d = distanceTo(target);
        List<Integer> opts = new ArrayList<>();
        opts.add(ATK_SLAM);
        opts.add(ATK_LASH);
        if (d < 4.5 && phase() < 3) { opts.add(ATK_STOMP); opts.add(ATK_STOMP); }
        if (d > 10 && phase() != 2) { opts.add(ATK_HOOK); opts.add(ATK_HOOK); }
        if (d > 6) opts.add(ATK_RUSH);
        if (phase() >= 2 && d > 5) { opts.add(ATK_LEAP); opts.add(ATK_LEAP); }
        if (phase() == 3) opts.add(ATK_BEAM);
        if (phase() == 2) { opts.add(ATK_GEYSER); opts.add(ATK_TIDE); }
        if (phase() == 3) { opts.add(ATK_COMBO); opts.add(ATK_EMBERS); opts.add(ATK_GEYSER); }
        if (inside.size() > 1 && phase() >= 2) opts.add(ATK_GEYSER);
        // the stone's own powers, more of them the deeper the fight goes
        opts.add(ATK_ORBS);
        if (d > 7) { opts.add(ATK_FIST); opts.add(ATK_FIST); }
        if (d < 9) opts.add(ATK_RIFT);
        if (phase() >= 2) { opts.add(ATK_GRIP); opts.add(ATK_NOVA); opts.add(ATK_ORBS); }
        if (phase() == 3) { opts.add(ATK_OVERLOAD); opts.add(ATK_NOVA); }
        int a;
        int guard = 0;
        do a = opts.get(random.nextInt(opts.size())); while (a == lastAtk && !(phase() == 3 && a == ATK_SLAM) && ++guard < 8);
        return a;
    }

    private void setPause() {
        cooldown = switch (phase()) { case 1 -> 20 + random.nextInt(21); case 2 -> 15 + random.nextInt(16); default -> 8 + random.nextInt(13); };
    }

    // ------------------------------------------------------------------ fight lifecycle

    private void beginFight(ServerLevel l, List<ServerPlayer> inside) {
        started = true;
        rescale(inside);
        setHealth(getMaxHealth());
        entityData.set(ATTACK, ATK_INTRO);
        entityData.set(FROZEN, INTRO_TICKS);
        Vec3 at = position();
        Fx.sound(l, at, BossSounds.t(BossSounds.Theme.TITAN, SoundEvents.CHAIN_BREAK), 2.0F, 0.5F);
        // chains snap one by one, the magma surges, the roar
        for (int k = 0; k < 4; k++) {
            final int kk = k;
            later(10 + k * 8, () -> {
                double ang = Math.PI / 2 * kk;
                Vec3 anchor = at.add(Math.cos(ang) * 9, 0.2, Math.sin(ang) * 9);
                FxNet.beam(l, at.add(0, 2.2, 0), anchor, EMBER, 0.12F, 14);
                FxNet.flare(l, anchor.add(0, 0.6, 0), 1.6F, EMBER, 12);
                Fx.sound(l, anchor, BossSounds.t(BossSounds.Theme.TITAN, SoundEvents.CHAIN_BREAK), 1.6F, 0.6F + kk * 0.08F);
                Fx.at(l, ParticleTypes.WITCH, anchor, 10, 0.4, 0.1);
            });
        }
        later(50, () -> {
            FxNet.shockwave(l, at.add(0, 0.1, 0), 16, MAGMA, 30);
            FxNet.shockwave(l, at.add(0, 0.2, 0), 10, WHITE_HOT, 20);
            FxNet.runes(l, FxNet.newId(), at.add(0, 0.05, 0), 7, MAGMA, 60, 1.5F);
            FxNet.shake(l, at, 48, 1.1F, 30);
            Fx.sound(l, at, BossSounds.t(BossSounds.Theme.TITAN, SoundEvents.RAVAGER_ROAR), 3.0F, 0.45F);
            Fx.sound(l, at, BossSounds.t(BossSounds.Theme.TITAN, SoundEvents.GENERIC_EXPLODE), 1.5F, 0.5F);
            Fx.at(l, ParticleTypes.WITCH, at.add(0, 1, 0), 40, 2.5, 0.2);
            Fx.at(l, ParticleTypes.LARGE_SMOKE, at.add(0, 1, 0), 60, 3.0, 0.05);
        });
        later(14, () -> say(random.nextBoolean() ? "intro1" : "intro2", 110));
        later(INTRO_TICKS, this::setPause);
    }

    private void resetFight() {
        started = false;
        emptyTicks = 0;
        pending.clear();
        damageBy.clear();
        entityData.set(PHASE, 1);
        entityData.set(ATTACK, ATK_NONE);
        entityData.set(FROZEN, 0);
        lastStrikeUsed = false;
        setHealth(getMaxHealth());
        if (center != null) teleportTo(center.getX() + 0.5, center.getY(), center.getZ() + 0.5);
    }

    /** P = clamp(sqrt(H/20)·sqrt(A/7), 1, 12); health = 900·P·(1 + 0.65·(N−1)). */
    private void rescale(List<ServerPlayer> inside) {
        int n = Math.min(8, Math.max(1, inside.size()));
        double h = 0, a = 0;
        for (ServerPlayer p : inside) { h += p.getMaxHealth(); a += p.getAttributeValue(Attributes.ATTACK_DAMAGE); }
        h /= Math.max(1, inside.size());
        a /= Math.max(1, inside.size());
        double pw = Mth.clamp(Math.sqrt(h / 20) * Math.sqrt(Math.max(a, 1) / 7), 1, 12);
        float max = (float) (900 * pw * (1 + 0.65 * (n - 1)));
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
        entityData.set(ATTACK, ATK_BREAK);
        entityData.set(FROZEN, BREAK_TICKS);
        rescale(arenaPlayers(l));
        Vec3 at = position();
        Fx.sound(l, at, BossSounds.t(BossSounds.Theme.TITAN, SoundEvents.RAVAGER_ROAR), 3.0F, want == 2 ? 0.5F : 0.4F);
        later(18, () -> say(want == 2 ? "phase2" : "phase3", 90));
        FxNet.shake(l, at, 48, 1.3F, 40);
        if (want == 2) {
            // the remaining anchors are torn out, the floor cracks and the magma rises through the fissures
            for (int k = 0; k < 8; k++) {
                double ang = Math.PI / 4 * k + random.nextDouble() * 0.3;
                Vec3 end = at.add(Math.cos(ang) * 16, 0.1, Math.sin(ang) * 16);
                later(10 + k * 3, () -> { FxNet.beam(l, at.add(0, 0.1, 0), end, MAGMA, 0.35F, 120); Fx.sound(l, end, BossSounds.t(BossSounds.Theme.TITAN, SoundEvents.LAVA_POP), 1.5F, 0.6F); });
            }
            later(40, () -> { FxNet.shockwave(l, at.add(0, 0.1, 0), 18, MAGMA, 30); Fx.sound(l, at, BossSounds.t(BossSounds.Theme.TITAN, SoundEvents.GENERIC_EXPLODE), 1.6F, 0.55F); });
        } else {
            // the chest opens: white-hot core
            later(30, () -> {
                FxNet.flare(l, at.add(0, 3.4, 0), 4F, carriesStone() ? POWER : WHITE_HOT, 30);
                FxNet.shockwave(l, at.add(0, 3.2, 0), 12, carriesStone() ? POWER : WHITE_HOT, 24);
                Fx.sound(l, at, BossSounds.t(BossSounds.Theme.TITAN, SoundEvents.BLAZE_SHOOT), 2F, 0.5F);
                Fx.sound(l, at, BossSounds.t(BossSounds.Theme.TITAN, SoundEvents.ANVIL_LAND), 2F, 0.4F);
            });
        }
        later(BREAK_TICKS, this::setPause);
    }

    // ------------------------------------------------------------------ attacks

    private void startAttack(ServerLevel l, int atk, LivingEntity target, List<ServerPlayer> inside) {
        lastAtk = atk;
        atkTick = tickCount;
        entityData.set(ATTACK, atk);
        String bark = switch (atk) { case ATK_SLAM -> "slam"; case ATK_RUSH -> "rush"; case ATK_LEAP -> "leap"; case ATK_BEAM -> "beam";
            case ATK_HOOK -> "hook"; case ATK_GEYSER -> "eruption"; case ATK_TIDE -> "tide"; case ATK_LAST -> "last";
            case ATK_ORBS -> "orbs"; case ATK_GRIP -> "grip"; case ATK_NOVA -> "nova"; case ATK_FIST -> "fist"; case ATK_OVERLOAD -> "overload"; case ATK_RIFT -> "rift";
            default -> null; };
        if (bark != null && (atk == ATK_LAST || atk == ATK_OVERLOAD || (tickCount - barkAt > 140 && random.nextFloat() < 0.6F))) say(bark, bark.length() < 6 ? 34 : 60);
        else if (tickCount - barkAt > 420 && random.nextFloat() < 0.45F) say(random.nextFloat() < 0.3F ? "laugh" : "taunt" + (1 + random.nextInt(4)), 80);
        float speed = phase() == 3 && atk != ATK_LAST ? 0.75F : 1F;  // shorter telegraphs only inside the Forge Combo
        switch (atk) {
            case ATK_SLAM -> finish(slam(l, 0, 1F));
            case ATK_LASH -> finish(lash(l, 0, 1F));
            case ATK_HOOK -> finish(hook(l, target, 0, 1F));
            case ATK_STOMP -> stomp(l, 0);
            case ATK_GEYSER -> geysers(l, inside, 0);
            case ATK_TIDE -> tide(l, 0);
            case ATK_EMBERS -> embers(l, 0);
            case ATK_COMBO -> {
                int t = hook(l, target, 0, speed);
                t = slam(l, t + 6, speed);
                t = lash(l, t + 6, speed);
                finish(t + 10);
                return;
            }
            case ATK_LAST -> lastStrike(l);
            case ATK_RUSH -> rush(l, target);
            case ATK_LEAP -> leap(l, target);
            case ATK_BEAM -> stoneBeam(l, target);
            case ATK_ORBS -> orbs(l, inside);
            case ATK_GRIP -> grip(l, inside);
            case ATK_NOVA -> nova(l);
            case ATK_FIST -> powerFist(l, target);
            case ATK_OVERLOAD -> overload(l);
            case ATK_RIFT -> rift(l);
            default -> { }
        }
    }

    /** Lab test harness only (/infinity_dev_boss, -Dinfinity.dev): forces one attack right now. */
    public boolean devAttack(int atk) {
        if (!(level() instanceof ServerLevel l) || !started || frozen() > 0) return false;
        pending.clear();                                   // interrupt whatever it was doing, the lab wants this one now
        entityData.set(ATTACK, ATK_NONE);
        List<ServerPlayer> inside = arenaPlayers(l);
        LivingEntity target = nearest(inside);
        if (target == null) return false;
        startAttack(l, atk, target, inside);
        return true;
    }

    private void finish(int at) {
        later(at, () -> { entityData.set(ATTACK, ATK_NONE); setPause(); });
    }

    /** Seismic Slam: orange cracks light up in a ring, then a shock ring rolls out to radius 14 (jump it). */
    private int slam(ServerLevel l, int t0, float k) {
        int w = (int) (windup(ATK_SLAM) * k);
        Vec3 at = position();
        later(t0, () -> {
            FxNet.runes(l, FxNet.newId(), at.add(0, 0.05, 0), 4.5F, WARN, w + 4, 2F);
            for (int i = 0; i < 6; i++) {
                double a = Math.PI / 3 * i;
                FxNet.beam(l, at.add(0, 0.06, 0), at.add(Math.cos(a) * 14, 0.06, Math.sin(a) * 14), WARN, 0.08F, w);
            }
            Fx.sound(l, at, BossSounds.t(BossSounds.Theme.TITAN, SoundEvents.IRON_GOLEM_ATTACK), 2F, 0.5F);
        });
        later(t0 + w, () -> {
            FxNet.shockwave(l, at.add(0, 0.1, 0), 14, MAGMA, 26);
            FxNet.shockwave(l, at.add(0, 0.2, 0), 9, WHITE_HOT, 16);
            FxNet.flare(l, at.add(0, 0.5, 0), 3F, EMBER, 10);
            FxNet.shake(l, at, 32, 1.0F, 16);
            Fx.sound(l, at, BossSounds.t(BossSounds.Theme.TITAN, SoundEvents.GENERIC_EXPLODE), 2F, 0.45F);
            Fx.sound(l, at, BossSounds.t(BossSounds.Theme.TITAN, SoundEvents.ANVIL_LAND), 1.4F, 0.35F);
            Fx.at(l, ParticleTypes.WITCH, at, 24, 2, 0.2);
        });
        // the ring travels ~0.9 block/tick: hit whoever is on the ground when it passes
        for (int s = 0; s < 14; s++) {
            final double r0 = s, r1 = s + 1.2;
            later(t0 + w + 1 + s, () -> {
                for (ServerPlayer p : arenaPlayers(l)) {
                    double d = horiz(p.position(), at);
                    if (d >= r0 && d < r1 && p.onGround() && Math.abs(p.getY() - at.y) < 2.5) {
                        hurtPlayer(p, 8, 0.14F);
                        p.push(0, 0.9, 0);
                        p.hurtMarked = true;
                    }
                }
            });
        }
        return t0 + w + 18;
    }

    /** Chain Lash: the chain glows, a red band marks a 120° arc in front; a sweep that pushes. */
    private int lash(ServerLevel l, int t0, float k) {
        int w = (int) (windup(ATK_LASH) * k);
        later(t0, () -> {
            Vec3 at = position();
            float yaw = getYRot();
            for (int i = -3; i <= 3; i++) {
                double a = Math.toRadians(yaw + 90 + i * 20);
                FxNet.beam(l, at.add(0, 0.07, 0), at.add(Math.cos(a) * 7.5, 0.07, Math.sin(a) * 7.5), WARN, 0.1F, w);
            }
            Fx.sound(l, at, BossSounds.t(BossSounds.Theme.TITAN, SoundEvents.CHAIN_PLACE), 2F, 0.5F);
            Fx.sound(l, at, BossSounds.t(BossSounds.Theme.TITAN, SoundEvents.FIRECHARGE_USE), 1F, 0.6F);
        });
        later(t0 + w, () -> {
            Vec3 at = position();
            Vec3 fwd = Vec3.directionFromRotation(0, getYRot());
            for (int i = -3; i <= 3; i++) {
                double a = Math.toRadians(getYRot() + 90 + i * 20);
                Vec3 tip = at.add(Math.cos(a) * 7.5, 1.0, Math.sin(a) * 7.5);
                FxNet.beam(l, at.add(0, 1.4, 0), tip, MAGMA, 0.22F, 6);
            }
            FxNet.shake(l, at, 20, 0.5F, 8);
            Fx.sound(l, at, BossSounds.t(BossSounds.Theme.TITAN, SoundEvents.PLAYER_ATTACK_SWEEP), 2F, 0.4F);
            Fx.sound(l, at, BossSounds.t(BossSounds.Theme.TITAN, SoundEvents.CHAIN_BREAK), 1.5F, 0.5F);
            for (ServerPlayer p : arenaPlayers(l)) {
                Vec3 to = p.position().subtract(at);
                double d = Math.sqrt(to.x * to.x + to.z * to.z);
                if (d > 7.5 || d < 0.1) continue;
                double dot = (to.x * fwd.x + to.z * fwd.z) / d;
                if (dot < 0.5) continue;                        // outside the 120° arc
                if (d < 2.2 && p.isCrouching()) continue;       // ducked inside the inner arc, by the legs
                hurtPlayer(p, 6, 0.12F);
                p.push(to.x / d * 1.4, 0.4, to.z / d * 1.4);
                p.hurtMarked = true;
            }
        });
        return t0 + w + 10;
    }

    /** Chain Hook: the arm glows, a thin line runs to a far target, then the chain flies and drags them close. */
    private int hook(ServerLevel l, @Nullable LivingEntity target, int t0, float k) {
        int w = (int) (windup(ATK_HOOK) * k);
        if (target == null) return t0;
        later(t0, () -> {
            FxNet.tether(l, FxNet.newId(), this, target, WARN, 0.04F, w);
            Fx.sound(l, position(), BossSounds.t(BossSounds.Theme.TITAN, SoundEvents.CHAIN_PLACE), 2F, 0.4F);
        });
        later(t0 + w, () -> {
            if (!target.isAlive()) return;
            Vec3 hand = position().add(0, 2.4, 0);
            Vec3 to = target.position().add(0, target.getBbHeight() * 0.5, 0);
            // dodged sideways: the chain misses if they moved away from where the line pointed
            if (to.distanceTo(hand) > 26) return;
            FxNet.chain(l, FxNet.newId(), this, to, target, MAGMA, 14);
            Fx.sound(l, to, BossSounds.t(BossSounds.Theme.TITAN, SoundEvents.CHAIN_HIT), 2F, 0.5F);
            if (target instanceof ServerPlayer p) hurtPlayer(p, 3, 0.05F);
            Vec3 pull = position().subtract(target.position());
            double d = pull.length();
            if (d > 3) {
                target.push(pull.x / d * Math.min(2.6, d * 0.22), 0.55, pull.z / d * Math.min(2.6, d * 0.22));
                target.hurtMarked = true;
            }
        });
        return t0 + w + 16;
    }

    /** Anvil Stomp: the leg lifts (dust), then a stomp around the feet. */
    private void stomp(ServerLevel l, int t0) {
        int w = windup(ATK_STOMP);
        Vec3 at = position();
        later(t0, () -> {
            FxNet.shockwave(l, at.add(0, 0.05, 0), 4.5F, WARN, w);
            Fx.at(l, ParticleTypes.CAMPFIRE_COSY_SMOKE, at, 10, 1.5, 0.02);
        });
        later(t0 + w, () -> {
            FxNet.shockwave(l, at.add(0, 0.1, 0), 5, MAGMA, 12);
            FxNet.shake(l, at, 16, 0.8F, 10);
            Fx.sound(l, at, BossSounds.t(BossSounds.Theme.TITAN, SoundEvents.ANVIL_LAND), 2F, 0.3F);
            for (ServerPlayer p : arenaPlayers(l))
                if (horiz(p.position(), at) < 4.5 && Math.abs(p.getY() - at.y) < 2) hurtPlayer(p, 10, 0.16F);
        });
        finish(t0 + w + 14);
    }

    /** Geyser Burst: a glowing circle under every player, then a magma column. */
    private void geysers(ServerLevel l, List<ServerPlayer> inside, int t0) {
        int w = windup(ATK_GEYSER);
        Fx.sound(l, position(), BossSounds.t(BossSounds.Theme.TITAN, SoundEvents.LAVA_AMBIENT), 2F, 0.5F);
        for (ServerPlayer p : inside) {
            Vec3 spot = new Vec3(p.getX(), p.getY(), p.getZ());
            later(t0, () -> FxNet.runes(l, FxNet.newId(), spot.add(0, 0.05, 0), 1.6F, WARN, w, 3F));
            later(t0 + w, () -> {
                FxNet.pillar(l, FxNet.newId(), spot, 1.2F, 7F, POWER, 18);
                FxNet.pillar(l, FxNet.newId(), spot, 0.5F, 9F, POWER_HOT, 14);
                FxNet.flare(l, spot.add(0, 1, 0), 2.2F, POWER, 10);
                Fx.at(l, ParticleTypes.WITCH, spot, 20, 0.6, 0.3);
                Fx.sound(l, spot, BossSounds.t(BossSounds.Theme.TITAN, SoundEvents.BLAZE_SHOOT), 1.6F, 0.5F);
                for (ServerPlayer q : arenaPlayers(l))
                    if (horiz(q.position(), spot) < 1.8 && q.getY() - spot.y < 4) { hurtPlayer(q, 5, 0.09F); q.push(0, 1.1, 0); q.hurtMarked = true; q.igniteForSeconds(3); }
            });
        }
        finish(t0 + w + 12);
    }

    /** Molten Tide: two opposite slices (of 8) bubble for 3 s, then burn for 6 s. */
    private void tide(ServerLevel l, int t0) {
        int w = 60;
        Vec3 c = Vec3.atBottomCenterOf(center);
        int slice = random.nextInt(4);
        for (int half = 0; half < 2; half++) {
            double a0 = Math.PI / 4 * (slice + half * 4);
            later(t0, () -> {
                for (int r = 3; r <= 21; r += 3) {
                    Vec3 p0 = c.add(Math.cos(a0) * r, 0.06, Math.sin(a0) * r), p1 = c.add(Math.cos(a0 + Math.PI / 4) * r, 0.06, Math.sin(a0 + Math.PI / 4) * r);
                    FxNet.beam(l, p0, p1, WARN, 0.12F, w);
                }
                FxNet.beam(l, c.add(0, 0.06, 0), c.add(Math.cos(a0) * 22, 0.06, Math.sin(a0) * 22), WARN, 0.12F, w);
                FxNet.beam(l, c.add(0, 0.06, 0), c.add(Math.cos(a0 + Math.PI / 4) * 22, 0.06, Math.sin(a0 + Math.PI / 4) * 22), WARN, 0.12F, w);
            });
            for (int s = 0; s < 6; s++) {
                later(t0 + w + s * 20, () -> {
                    for (int r = 3; r <= 21; r += 4) {
                        double a = a0 + Math.PI / 8;
                        Fx.at(l, ParticleTypes.WITCH, c.add(Math.cos(a) * r, 0.2, Math.sin(a) * r), 3, r * 0.25, 0.05);
                    }
                    for (ServerPlayer p : arenaPlayers(l)) {
                        Vec3 d = p.position().subtract(c);
                        double ang = Mth.positiveModulo(Math.atan2(d.z, d.x) - a0, Math.PI * 2);
                        if (ang < Math.PI / 4 && Math.sqrt(d.x * d.x + d.z * d.z) > 2.5) { hurtPlayer(p, 2, 0.04F); p.igniteForSeconds(2); }
                    }
                });
            }
        }
        Fx.sound(l, c, BossSounds.t(BossSounds.Theme.TITAN, SoundEvents.LAVA_AMBIENT), 3F, 0.4F);
        finish(t0 + 30);  // the tide keeps burning while the titan moves on
    }

    /** Ember Rain: 12 marks on the floor, then embers fall from the cave roof. */
    private void embers(ServerLevel l, int t0) {
        int w = windup(ATK_EMBERS);
        Vec3 c = Vec3.atBottomCenterOf(center);
        for (int i = 0; i < 12; i++) {
            double a = random.nextDouble() * Math.PI * 2, r = 3 + random.nextDouble() * 17;
            Vec3 spot = c.add(Math.cos(a) * r, 0, Math.sin(a) * r);
            int delay = t0 + i * 2;
            later(delay, () -> FxNet.runes(l, FxNet.newId(), spot.add(0, 0.05, 0), 1.4F, WARN, w, 2F));
            later(delay + w, () -> {
                FxNet.beam(l, spot.add(0, 12, 0), spot.add(0, 0.2, 0), EMBER, 0.25F, 5);
                FxNet.shockwave(l, spot.add(0, 0.1, 0), 2.2F, MAGMA, 10);
                Fx.at(l, ParticleTypes.WITCH, spot, 6, 0.5, 0.2);
                Fx.sound(l, spot, BossSounds.t(BossSounds.Theme.TITAN, SoundEvents.FIRECHARGE_USE), 1F, 0.5F);
                for (ServerPlayer p : arenaPlayers(l)) if (horiz(p.position(), spot) < 1.6) { hurtPlayer(p, 4, 0.06F); p.igniteForSeconds(2); }
            });
        }
        finish(t0 + 24 + w + 6);
    }

    /** Last Strike (once, at 10%): the core flashes white, the whole arena shakes — be in the air or behind a pillar. */
    private void lastStrike(ServerLevel l) {
        int w = windup(ATK_LAST);
        Vec3 at = position();
        for (int i = 0; i < 5; i++) later(i * 10, () -> { FxNet.flare(l, at.add(0, 3.4, 0), 3F, POWER, 8); Fx.sound(l, at, BossSounds.t(BossSounds.Theme.TITAN, SoundEvents.BEACON_POWER_SELECT), 2F, 0.5F + 0.1F * (tickCount % 5)); });
        later(0, () -> FxNet.runes(l, FxNet.newId(), Vec3.atBottomCenterOf(center).add(0, 0.05, 0), (float) ARENA_RADIUS, WARN, w, 1F));
        later(w, () -> {
            FxNet.shockwave(l, at.add(0, 0.1, 0), (float) ARENA_RADIUS, POWER_HOT, 30);
            FxNet.shockwave(l, at.add(0, 0.2, 0), (float) ARENA_RADIUS * 0.7F, POWER, 24);
            FxNet.flare(l, at.add(0, 3, 0), 8F, POWER, 20);
            FxNet.shake(l, at, 64, 2.0F, 40);
            Fx.sound(l, at, BossSounds.t(BossSounds.Theme.TITAN, SoundEvents.GENERIC_EXPLODE), 3F, 0.35F);
            Fx.sound(l, at, BossSounds.t(BossSounds.Theme.TITAN, SoundEvents.RAVAGER_ROAR), 3F, 0.35F);
            for (ServerPlayer p : arenaPlayers(l)) if (p.onGround()) hurtPlayer(p, 12, 0.35F);
        });
        finish(w + 20);
    }

    /** Bull Rush: drops its shoulder, a line burns on the floor towards the target, then it charges straight through.
     *  Hitting a wall stuns it for 1.5 s (the opening to punish it). */
    private void rush(ServerLevel l, LivingEntity target) {
        int w = windup(ATK_RUSH);
        Vec3 from = position();
        Vec3 dir = target.position().subtract(from).multiply(1, 0, 1).normalize();
        Vec3 c = Vec3.atBottomCenterOf(center);
        double len = 18;
        for (double s = 2; s <= 18; s += 1) if (from.add(dir.scale(s)).distanceTo(c) > ARENA_RADIUS - 1) { len = s; break; }
        Vec3 end = from.add(dir.scale(len));
        setYRot((float) Math.toDegrees(Math.atan2(dir.z, dir.x)) - 90); yBodyRot = getYRot(); yHeadRot = getYRot();
        Vec3 side = new Vec3(-dir.z, 0, dir.x).scale(1.4);
        FxNet.beam(l, from.add(side).add(0, 0.06, 0), end.add(side).add(0, 0.06, 0), WARN, 0.1F, w);
        FxNet.beam(l, from.subtract(side).add(0, 0.06, 0), end.subtract(side).add(0, 0.06, 0), WARN, 0.1F, w);
        FxNet.beam(l, from.add(0, 0.07, 0), end.add(0, 0.07, 0), POWER, 0.05F, w);
        Fx.sound(l, from, BossSounds.t(BossSounds.Theme.TITAN, SoundEvents.RAVAGER_STEP), 2.5F, 0.4F);
        Fx.sound(l, from, BossSounds.t(BossSounds.Theme.TITAN, SoundEvents.HOGLIN_ANGRY), 2F, 0.4F);
        java.util.Set<UUID> hit = new java.util.HashSet<>();
        double step = len / RUSH_TICKS;
        boolean[] stopped = {false};
        for (int i = 0; i < RUSH_TICKS; i++) {
            final int ii = i;
            later(w + i, () -> {
                if (stopped[0]) return;
                Vec3 before = position();
                setYRot((float) Math.toDegrees(Math.atan2(dir.z, dir.x)) - 90); yBodyRot = getYRot();
                move(net.minecraft.world.entity.MoverType.SELF, dir.scale(step));
                if (position().distanceTo(before) < step * 0.4) {     // slammed into something solid
                    stopped[0] = true;
                    FxNet.shake(l, position(), 32, 1.2F, 16);
                    FxNet.flare(l, position().add(dir.scale(1.5)).add(0, 2, 0), 3F, EMBER, 10);
                    Fx.sound(l, position(), BossSounds.t(BossSounds.Theme.TITAN, SoundEvents.ANVIL_LAND), 2.5F, 0.3F);
                    Fx.sound(l, position(), BossSounds.t(BossSounds.Theme.TITAN, SoundEvents.GENERIC_EXPLODE), 1.5F, 0.6F);
                    pending.removeIf(p -> p.at > tickCount);
                    entityData.set(ATTACK, ATK_BREAK);
                    entityData.set(FROZEN, 30);                          // dazed: ATTACK is cleared when FROZEN runs out
                    later(30, this::setPause);
                    return;
                }
                if (ii % 2 == 0) { Fx.sound(l, position(), BossSounds.t(BossSounds.Theme.TITAN, SoundEvents.RAVAGER_STEP), 2F, 0.5F); FxNet.shake(l, position(), 16, 0.5F, 4); }
                Fx.at(l, ParticleTypes.CAMPFIRE_COSY_SMOKE, position(), 6, 1.0, 0.02);
                Fx.at(l, ParticleTypes.WITCH, position(), 2, 0.8, 0.1);
                for (ServerPlayer p : arenaPlayers(l)) {
                    if (hit.contains(p.getUUID()) || p.distanceTo(this) > 2.6) continue;
                    hit.add(p.getUUID());
                    hurtPlayer(p, 9, 0.15F);
                    Vec3 away = p.position().subtract(position()).multiply(1, 0, 1).normalize();
                    p.push(dir.x * 1.6 + away.x * 0.8, 0.7, dir.z * 1.6 + away.z * 0.8);
                    p.hurtMarked = true;
                    Fx.sound(l, p.position(), BossSounds.t(BossSounds.Theme.TITAN, SoundEvents.PLAYER_ATTACK_KNOCKBACK), 2F, 0.5F);
                }
            });
        }
        later(w + RUSH_TICKS, () -> { if (!stopped[0]) { FxNet.shockwave(l, position().add(0, 0.1, 0), 4, MAGMA, 10); Fx.sound(l, position(), BossSounds.t(BossSounds.Theme.TITAN, SoundEvents.RAVAGER_STUNNED), 1.5F, 0.4F); } });
        finish(w + RUSH_TICKS + 14);
    }

    /** Titan Leap: crouches, a ring locks on where the target stood, then it vaults and crashes down there. */
    private void leap(ServerLevel l, LivingEntity target) {
        int w = windup(ATK_LEAP);
        Vec3 from = position();
        Vec3 c = Vec3.atBottomCenterOf(center);
        Vec3 land = new Vec3(target.getX(), from.y, target.getZ());
        if (land.distanceTo(c) > ARENA_RADIUS - 3) land = c.add(land.subtract(c).normalize().scale(ARENA_RADIUS - 3));
        final Vec3 to = land;
        FxNet.runes(l, FxNet.newId(), to.add(0, 0.05, 0), 3.5F, WARN, w + LEAP_AIR, 3F);
        FxNet.shockwave(l, to.add(0, 0.05, 0), 6, WARN, w + LEAP_AIR);
        Fx.sound(l, from, BossSounds.t(BossSounds.Theme.TITAN, SoundEvents.IRON_GOLEM_ATTACK), 2F, 0.4F);
        later(w, () -> {
            setNoGravity(true);
            FxNet.shockwave(l, from.add(0, 0.1, 0), 5, MAGMA, 12);
            Fx.sound(l, from, BossSounds.t(BossSounds.Theme.TITAN, SoundEvents.GENERIC_EXPLODE), 1.2F, 0.7F);
            Fx.at(l, ParticleTypes.LARGE_SMOKE, from, 20, 1.5, 0.05);
        });
        for (int i = 1; i <= LEAP_AIR; i++) {
            final float k = i / (float) LEAP_AIR;
            later(w + i, () -> {
                Vec3 p = from.lerp(to, k);
                double h = 4 * 9 * k * (1 - k);                      // 9-block apex
                setPos(p.x, p.y + h, p.z);
                setDeltaMovement(Vec3.ZERO);
                Fx.at(l, ParticleTypes.WITCH, position(), 1, 0.5, 0);
            });
        }
        later(w + LEAP_AIR, () -> {
            setNoGravity(false);
            setPos(to.x, to.y, to.z);
            FxNet.shockwave(l, to.add(0, 0.1, 0), 9, POWER, 22);
            FxNet.shockwave(l, to.add(0, 0.2, 0), 5, WHITE_HOT, 14);
            FxNet.flare(l, to.add(0, 0.5, 0), 4F, POWER, 12);
            FxNet.shake(l, to, 40, 1.4F, 20);
            Fx.sound(l, to, BossSounds.t(BossSounds.Theme.TITAN, SoundEvents.GENERIC_EXPLODE), 2.5F, 0.4F);
            Fx.sound(l, to, BossSounds.t(BossSounds.Theme.TITAN, SoundEvents.ANVIL_LAND), 2F, 0.3F);
            Fx.at(l, ParticleTypes.EXPLOSION, to, 6, 2, 0);
            Fx.at(l, ParticleTypes.WITCH, to, 30, 2.5, 0.3);
            for (ServerPlayer p : arenaPlayers(l)) {
                double d = horiz(p.position(), to);
                if (d > 6 || Math.abs(p.getY() - to.y) > 3) continue;
                hurtPlayer(p, d < 3.2 ? 14 : 6, d < 3.2 ? 0.22F : 0.08F);
                Vec3 away = p.position().subtract(to).multiply(1, 0, 1).normalize();
                p.push(away.x * 1.3, 0.8, away.z * 1.3);
                p.hurtMarked = true;
            }
        });
        finish(w + LEAP_AIR + 22);
    }

    /** Stone Beam (phase 3): the Power Stone in its open chest charges, then a violet beam sweeps 120° across the
     *  arena. Pillars and walls block it; get behind cover or out of the arc. */
    private void stoneBeam(ServerLevel l, LivingEntity target) {
        int w = windup(ATK_BEAM);
        Vec3 dir0 = target.position().subtract(position()).multiply(1, 0, 1).normalize();
        float yaw0 = (float) Math.toDegrees(Math.atan2(dir0.z, dir0.x));
        boolean cw = random.nextBoolean();
        for (int i = 0; i < 6; i++) later(i * 5, () -> {
            FxNet.flare(l, chest(), 1F + tickCount % 6 * 0.4F, POWER, 6);
            Fx.sound(l, chest(), BossSounds.t(BossSounds.Theme.TITAN, SoundEvents.BEACON_AMBIENT), 2.5F, 0.6F + (tickCount % 30) / 30F);
        });
        // the arc it will sweep, burned on the floor
        for (int i = -3; i <= 3; i++) {
            double a = Math.toRadians(yaw0 + i * 20);
            FxNet.beam(l, position().add(0, 0.06, 0), position().add(Math.cos(a) * 20, 0.06, Math.sin(a) * 20), WARN, 0.06F, w);
        }
        Fx.sound(l, position(), BossSounds.t(BossSounds.Theme.TITAN, SoundEvents.WARDEN_SONIC_CHARGE), 3F, 0.7F);
        java.util.Map<UUID, Integer> lastHit = new HashMap<>();
        for (int i = 0; i <= BEAM_SWEEP; i++) {
            final float k = i / (float) BEAM_SWEEP;
            later(w + i, () -> {
                float yaw = yaw0 + (cw ? 1 : -1) * (-60 + 120 * k);
                setYRot(yaw - 90); yBodyRot = getYRot(); yHeadRot = getYRot();
                Vec3 o = chest();
                Vec3 d = new Vec3(Math.cos(Math.toRadians(yaw)), -0.12, Math.sin(Math.toRadians(yaw))).normalize();
                Vec3 far = o.add(d.scale(24));
                var hitRes = l.clip(new net.minecraft.world.level.ClipContext(o, far, net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, this));
                Vec3 end = hitRes.getType() == net.minecraft.world.phys.HitResult.Type.MISS ? far : hitRes.getLocation();
                FxNet.beam(l, o, end, POWER, 0.55F, 3);
                FxNet.beam(l, o, end, POWER_HOT, 0.2F, 3);
                if (tickCount % 3 == 0) { FxNet.flare(l, end, 1.6F, POWER, 4); Fx.at(l, ParticleTypes.WITCH, end, 2, 0.3, 0.1); }
                if (tickCount % 6 == 0) Fx.sound(l, o, BossSounds.t(BossSounds.Theme.TITAN, SoundEvents.BEACON_POWER_SELECT), 2F, 1.6F);
                Vec3 seg = end.subtract(o);
                double segLen = seg.length();
                for (ServerPlayer p : arenaPlayers(l)) {
                    Vec3 pc = p.position().add(0, p.getBbHeight() * 0.5, 0);
                    double t = Mth.clamp(pc.subtract(o).dot(seg) / (segLen * segLen), 0, 1);
                    if (pc.distanceTo(o.add(seg.scale(t))) > 1.3) continue;
                    int last = lastHit.getOrDefault(p.getUUID(), -99);
                    if (tickCount - last < 5) continue;
                    lastHit.put(p.getUUID(), tickCount);
                    hurtPlayer(p, 3, 0.05F);
                    p.igniteForSeconds(2);
                }
            });
        }
        later(w + BEAM_SWEEP, () -> { FxNet.flare(l, chest(), 3F, POWER_HOT, 10); Fx.sound(l, chest(), BossSounds.t(BossSounds.Theme.TITAN, SoundEvents.BEACON_DEACTIVATE), 2.5F, 0.6F); });
        finish(w + BEAM_SWEEP + 14);
    }


    // ------------------------------------------------------------------ Power Stone powers

    /** Annihilation Orbs: five violet orbs gather around the stone, then fly one by one at the players and burst. */
    private void orbs(ServerLevel l, List<ServerPlayer> inside) {
        int w = windup(ATK_ORBS), n = phase() == 3 ? 7 : 5;
        Fx.sound(l, chest(), BossSounds.t(BossSounds.Theme.TITAN, SoundEvents.BEACON_ACTIVATE), 2.5F, 1.4F);
        Fx.sound(l, chest(), BossSounds.t(BossSounds.Theme.TITAN, SoundEvents.EVOKER_PREPARE_ATTACK), 2F, 0.5F);
        Vec3[] pos = new Vec3[n];
        for (int t = 0; t < w; t += 2) {
            final int tt = t;
            later(t, () -> {
                for (int i = 0; i < n; i++) {
                    double a = i * Math.PI * 2 / n + tt * 0.25;
                    double r = 1.2 + 1.6 * tt / w;
                    pos[i] = chest().add(Math.cos(a) * r, 0.6 + Math.sin(tt * 0.3 + i) * 0.4, Math.sin(a) * r);
                    FxNet.flare(l, pos[i], 0.7F + 0.5F * tt / w, i % 2 == 0 ? POWER : POWER_HOT, 3);
                }
                if (tt % 6 == 0) Fx.sound(l, chest(), BossSounds.t(BossSounds.Theme.TITAN, SoundEvents.AMETHYST_BLOCK_RESONATE), 2F, 0.6F + tt / (float) w);
            });
        }
        for (int i = 0; i < n; i++) {
            final int ii = i;
            int launch = w + i * 6;
            later(launch, () -> {
                List<ServerPlayer> ps = arenaPlayers(l);
                if (ps.isEmpty() || pos[ii] == null) return;
                ServerPlayer tgt = ps.get(ii % ps.size());
                Vec3 from = pos[ii];
                Vec3 aim = tgt.position().add(tgt.getDeltaMovement().scale(6)).add(0, 0.8, 0);  // leads a running target
                Vec3 dir = aim.subtract(from).normalize();
                Fx.sound(l, from, BossSounds.t(BossSounds.Theme.TITAN, SoundEvents.BLAZE_SHOOT), 1.8F, 0.6F);
                Vec3[] at = {from};
                boolean[] done = {false};
                for (int f = 1; f <= 28; f++) {
                    final int ff = f;
                    later(ff, () -> {
                        if (done[0]) return;
                        Vec3 next = at[0].add(dir.scale(0.95));
                        var hit = l.clip(new net.minecraft.world.level.ClipContext(at[0], next, net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, this));
                        boolean wall = hit.getType() != net.minecraft.world.phys.HitResult.Type.MISS;
                        at[0] = wall ? hit.getLocation() : next;
                        FxNet.flare(l, at[0], 1.1F, POWER, 3);
                        FxNet.beam(l, at[0].subtract(dir.scale(1.6)), at[0], POWER_HOT, 0.18F, 3);
                        Fx.at(l, ParticleTypes.WITCH, at[0], 2, 0.15, 0.02);
                        boolean near = false;
                        for (ServerPlayer p : arenaPlayers(l)) if (p.position().add(0, 0.9, 0).distanceTo(at[0]) < 1.4) near = true;
                        if (wall || near || ff == 28) { done[0] = true; burst(l, at[0], 3.2F, 6, 0.10F); }
                    });
                }
            });
        }
        finish(w + n * 6 + 30);
    }

    /** A violet burst of the stone's force: ring, flash, sound, damage and a shove away from the centre. */
    private void burst(ServerLevel l, Vec3 at, float r, float base, float pct) {
        FxNet.shockwave(l, at, r, POWER, 12);
        FxNet.shockwave(l, at, r * 0.6F, POWER_HOT, 8);
        FxNet.flare(l, at, r * 0.9F, POWER, 8);
        Fx.sound(l, at, BossSounds.t(BossSounds.Theme.TITAN, SoundEvents.GENERIC_EXPLODE), 1.4F, 0.8F);
        Fx.sound(l, at, BossSounds.t(BossSounds.Theme.TITAN, SoundEvents.AMETHYST_CLUSTER_BREAK), 2F, 0.5F);
        Fx.at(l, ParticleTypes.WITCH, at, 14, r * 0.4, 0.2);
        for (ServerPlayer p : arenaPlayers(l)) {
            double d = p.position().add(0, 0.9, 0).distanceTo(at);
            if (d > r) continue;
            hurtPlayer(p, base, pct);
            Vec3 away = p.position().subtract(at).multiply(1, 0, 1).normalize();
            p.push(away.x * 0.9, 0.45, away.z * 0.9);
            p.hurtMarked = true;
        }
    }

    /** Force Grip (phase 2+): it closes its fist and the stone lifts everyone near it into the air, holds them, then
     *  crushes them into the floor. Breaking line of sight (a pillar between you) frees you. */
    private void grip(ServerLevel l, List<ServerPlayer> inside) {
        int w = windup(ATK_GRIP);
        Vec3 at = position();
        Fx.sound(l, at, BossSounds.t(BossSounds.Theme.TITAN, SoundEvents.WARDEN_SONIC_CHARGE), 2.5F, 0.5F);
        List<ServerPlayer> caught = new ArrayList<>();
        for (ServerPlayer p : inside) if (p.distanceTo(this) < 16) {
            caught.add(p);
            FxNet.runes(l, FxNet.newId(), p.position().add(0, 0.05, 0), 1.6F, WARN, w, 4F);
        }
        later(w, () -> {
            FxNet.flare(l, chest(), 3F, POWER, 10);
            Fx.sound(l, at, BossSounds.t(BossSounds.Theme.TITAN, SoundEvents.EVOKER_CAST_SPELL), 2.5F, 0.4F);
            caught.removeIf(p -> !p.isAlive() || !hasLineOfSight(p) || p.distanceTo(this) > 18);
            for (ServerPlayer p : caught) FxNet.tether(l, FxNet.newId(), this, p, POWER, 0.25F, GRIP_HOLD + 8);
        });
        for (int i = 1; i <= GRIP_HOLD; i++) {
            final int ii = i;
            later(w + i, () -> {
                for (ServerPlayer p : caught) {
                    double up = ii < 8 ? 0.42 : 0.04;                         // rise, then hover
                    p.setDeltaMovement(p.getDeltaMovement().x * 0.3, up, p.getDeltaMovement().z * 0.3);
                    p.hurtMarked = true;
                    p.fallDistance = 0;
                    if (ii % 3 == 0) Fx.at(l, ParticleTypes.WITCH, p.position(), 3, 0.4, 0.05);
                }
                if (ii % 6 == 0) Fx.sound(l, position(), BossSounds.t(BossSounds.Theme.TITAN, SoundEvents.CHAIN_PLACE), 2F, 0.4F + ii * 0.02F);
            });
        }
        later(w + GRIP_HOLD, () -> {
            for (ServerPlayer p : caught) {
                p.setDeltaMovement(0, -3.2, 0);
                p.hurtMarked = true;
            }
            Fx.sound(l, position(), BossSounds.t(BossSounds.Theme.TITAN, SoundEvents.RAVAGER_ROAR), 2.5F, 0.6F);
        });
        later(w + GRIP_HOLD + 5, () -> {
            for (ServerPlayer p : caught) {
                p.fallDistance = 0;
                hurtPlayer(p, 10, 0.16F);
                FxNet.shockwave(l, p.position().add(0, 0.1, 0), 3.5F, POWER, 12);
                FxNet.shake(l, p.position(), 12, 1.2F, 10);
                Fx.sound(l, p.position(), BossSounds.t(BossSounds.Theme.TITAN, SoundEvents.ANVIL_LAND), 1.8F, 0.4F);
                Fx.at(l, ParticleTypes.EXPLOSION, p.position(), 1, 0, 0);
            }
        });
        finish(w + GRIP_HOLD + 18);
    }

    /** Infinity Nova (phase 2+): the stone pulses three times; each pulse raises a ring of violet pillars a little
     *  further out. Stand between the rings. */
    private void nova(ServerLevel l) {
        int w = windup(ATK_NOVA);
        Vec3 c = position();
        Fx.sound(l, c, BossSounds.t(BossSounds.Theme.TITAN, SoundEvents.BEACON_POWER_SELECT), 3F, 0.5F);
        for (int i = 0; i < 4; i++) later(i * 7, () -> { FxNet.flare(l, chest(), 1.5F + tickCount % 4, POWER, 6); Fx.sound(l, chest(), BossSounds.t(BossSounds.Theme.TITAN, SoundEvents.CONDUIT_AMBIENT_SHORT), 2.5F, 0.6F); });
        int rings = phase() == 3 ? 4 : 3;
        for (int k = 0; k < rings; k++) {
            final float r = 4.5F + k * 4.5F;
            int warn = w + k * 14;
            later(k * 14, () -> FxNet.runes(l, FxNet.newId(), c.add(0, 0.05, 0), r, WARN, w + 2, 0.6F));
            later(warn, () -> {
                FxNet.flare(l, chest(), 3F, POWER_HOT, 8);
                FxNet.shockwave(l, c.add(0, 0.15, 0), r, POWER, 14);
                int pts = Math.max(10, (int) (r * 2.2));
                for (int j = 0; j < pts; j++) {
                    double a = j * Math.PI * 2 / pts;
                    FxNet.pillar(l, FxNet.newId(), c.add(Math.cos(a) * r, 0, Math.sin(a) * r), 0.7F, 6F, POWER, 14);
                }
                Fx.sound(l, c, BossSounds.t(BossSounds.Theme.TITAN, SoundEvents.EVOKER_FANGS_ATTACK), 2.5F, 0.5F);
                Fx.sound(l, c, BossSounds.t(BossSounds.Theme.TITAN, SoundEvents.GENERIC_EXPLODE), 1.5F, 0.6F + r * 0.02F);
                FxNet.shake(l, c, 40, 0.8F, 10);
                for (ServerPlayer p : arenaPlayers(l)) {
                    double d = horiz(p.position(), c);
                    if (Math.abs(d - r) > 1.5 || p.getY() - c.y > 5) continue;
                    hurtPlayer(p, 7, 0.12F);
                    p.push(0, 0.9, 0); p.hurtMarked = true;
                }
            });
        }
        finish(w + rings * 14 + 12);
    }

    /** Power Fist: it punches the air and a fist of force crosses the arena in a straight line. Huge knockback. */
    private void powerFist(ServerLevel l, LivingEntity target) {
        int w = windup(ATK_FIST);
        Vec3 dir = target.position().subtract(position()).multiply(1, 0, 1).normalize();
        setYRot((float) Math.toDegrees(Math.atan2(dir.z, dir.x)) - 90); yBodyRot = getYRot(); yHeadRot = getYRot();
        Vec3 o = position().add(0, 1.6, 0);
        Vec3 end = o.add(dir.scale(26));
        FxNet.beam(l, position().add(0, 0.06, 0), position().add(dir.scale(26)).add(0, 0.06, 0), WARN, 0.9F, w);
        Fx.sound(l, o, BossSounds.t(BossSounds.Theme.TITAN, SoundEvents.IRON_GOLEM_ATTACK), 2.5F, 0.4F);
        later(w - 6, () -> FxNet.flare(l, o.add(dir.scale(2)), 2F, POWER, 6));
        later(w, () -> {
            FxNet.tunnel(l, o.add(dir.scale(1.5)), end, 1.8F, POWER, 10);
            FxNet.beam(l, o, end, POWER_HOT, 0.5F, 6);
            FxNet.shockwave(l, o.add(dir.scale(2)), 3F, POWER_HOT, 8);
            FxNet.shake(l, o, 30, 1.0F, 10);
            Fx.sound(l, o, BossSounds.t(BossSounds.Theme.TITAN, SoundEvents.GENERIC_EXPLODE), 2F, 0.5F);
            Fx.sound(l, o, BossSounds.t(BossSounds.Theme.TITAN, SoundEvents.WARDEN_SONIC_BOOM), 2F, 0.7F);
            Vec3 seg = end.subtract(o);
            for (ServerPlayer p : arenaPlayers(l)) {
                Vec3 pc = p.position().add(0, 0.9, 0);
                double t = Mth.clamp(pc.subtract(o).dot(seg) / seg.lengthSqr(), 0, 1);
                if (pc.distanceTo(o.add(seg.scale(t))) > 2.2) continue;
                hurtPlayer(p, 9, 0.14F);
                p.push(dir.x * 3.2, 0.9, dir.z * 3.2);
                p.hurtMarked = true;
                Fx.sound(l, p.position(), BossSounds.t(BossSounds.Theme.TITAN, SoundEvents.PLAYER_ATTACK_KNOCKBACK), 2F, 0.5F);
            }
        });
        finish(w + 16);
    }

    /** Stone Overload (phase 3): the stone screams, the Titan glows white-violet and the sky of the Forge rains
     *  force onto every player, again and again. Keep moving. */
    private void overload(ServerLevel l) {
        int w = windup(ATK_OVERLOAD);
        Vec3 at = position();
        FxNet.crown(l, FxNet.newId(), this, POWER, w + OVERLOAD_VOLLEYS * 12 + 10);
        for (int i = 0; i < 8; i++) later(i * 5, () -> {
            FxNet.flare(l, chest(), 1.5F + (tickCount % 5) * 0.6F, tickCount % 2 == 0 ? POWER : POWER_HOT, 5);
            Fx.sound(l, chest(), BossSounds.t(BossSounds.Theme.TITAN, SoundEvents.BEACON_AMBIENT), 3F, 0.5F + (tickCount % 8) * 0.12F);
        });
        Fx.sound(l, at, BossSounds.t(BossSounds.Theme.TITAN, SoundEvents.ELDER_GUARDIAN_CURSE), 2.5F, 0.5F);
        later(w - 4, () -> { FxNet.flashAround(l, at, 40, POWER, 0.35F, 10); FxNet.shockwave(l, at.add(0, 0.2, 0), 10, POWER_HOT, 14); Fx.sound(l, at, BossSounds.t(BossSounds.Theme.TITAN, SoundEvents.RAVAGER_ROAR), 3F, 0.5F); });
        for (int v = 0; v < OVERLOAD_VOLLEYS; v++) {
            int t0 = w + v * 12;
            later(t0, () -> {
                for (ServerPlayer p : arenaPlayers(l)) {
                    Vec3 spot = p.position().add(p.getDeltaMovement().scale(4)).multiply(1, 0, 1).add(0, p.getY(), 0);
                    FxNet.runes(l, FxNet.newId(), spot.add(0, 0.05, 0), 2.2F, WARN, 14, 3F);
                    later(14, () -> {
                        FxNet.beam(l, spot.add(0, 18, 0), spot.add(0, 0.2, 0), POWER, 0.9F, 6);
                        FxNet.beam(l, spot.add(0, 18, 0), spot.add(0, 0.2, 0), POWER_HOT, 0.35F, 6);
                        burst(l, spot.add(0, 0.3, 0), 2.6F, 6, 0.09F);
                    });
                }
            });
        }
        finish(w + OVERLOAD_VOLLEYS * 12 + 22);
    }

    /** Shatter Ground: it stamps and six cracks race out across the floor, then violet force erupts along them. */
    private void rift(ServerLevel l) {
        int w = windup(ATK_RIFT);
        Vec3 c = position();
        int lines = phase() == 1 ? 4 : 6;
        double off = random.nextDouble() * Math.PI;
        Fx.sound(l, c, BossSounds.t(BossSounds.Theme.TITAN, SoundEvents.RAVAGER_STEP), 3F, 0.4F);
        for (int k = 0; k < lines; k++) {
            double a = off + k * Math.PI * 2 / lines;
            Vec3 dir = new Vec3(Math.cos(a), 0, Math.sin(a));
            FxNet.beam(l, c.add(dir.scale(1.5)).add(0, 0.06, 0), c.add(dir.scale(18)).add(0, 0.06, 0), WARN, 0.35F, w + 18);
            for (int s = 2; s <= 18; s += 2) {
                final Vec3 spot = c.add(dir.scale(s));
                later(w + s, () -> {
                    FxNet.pillar(l, FxNet.newId(), spot, 0.8F, 3.5F, POWER, 10);
                    Fx.at(l, ParticleTypes.WITCH, spot, 4, 0.4, 0.15);
                    if ((int) spot.x % 2 == 0) Fx.sound(l, spot, BossSounds.t(BossSounds.Theme.TITAN, SoundEvents.EVOKER_FANGS_ATTACK), 1.4F, 0.6F);
                    for (ServerPlayer p : arenaPlayers(l)) if (horiz(p.position(), spot) < 1.5 && p.getY() - spot.y < 2.5) {
                        hurtPlayer(p, 6, 0.09F);
                        p.push(0, 0.8, 0); p.hurtMarked = true;
                    }
                });
            }
        }
        later(w, () -> { FxNet.shockwave(l, c.add(0, 0.1, 0), 4, POWER, 10); FxNet.shake(l, c, 32, 1.0F, 12); Fx.sound(l, c, BossSounds.t(BossSounds.Theme.TITAN, SoundEvents.GENERIC_EXPLODE), 1.6F, 0.5F); });
        finish(w + 18 + 14);
    }

    /** World position of the core in its chest (renderer scale 2). */
    private Vec3 chest() {
        Vec3 fwd = Vec3.directionFromRotation(0, yBodyRot);
        return position().add(fwd.x * 1.1, 3.3, fwd.z * 1.1);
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
        float mult = 1F;
        if (coreOpen() && src.getEntity() != null) {
            // the core takes double damage from the front (50° cone of the chest)
            Vec3 to = src.getEntity().position().subtract(position());
            Vec3 fwd = Vec3.directionFromRotation(0, yBodyRot);
            double d = Math.sqrt(to.x * to.x + to.z * to.z);
            if (d > 0.1 && (to.x * fwd.x + to.z * fwd.z) / d > Math.cos(Math.toRadians(25))) mult = 2F;
        }
        float cap = getMaxHealth() * 0.04F;
        float dealt = Math.min(amount * mult, cap);
        boolean ok = super.hurt(src, dealt);
        if (ok && src.getEntity() instanceof ServerPlayer p) damageBy.merge(p.getUUID(), dealt, Float::sum);
        if (ok && mult > 1 && level() instanceof ServerLevel l) FxNet.flare(l, position().add(0, 3.4, 0), 1.4F, carriesStone() ? POWER : WHITE_HOT, 6);
        if (ok) checkPhase();
        return ok;
    }

    // ------------------------------------------------------------------ death: cools into a kneeling basalt statue

    @Override
    public void die(DamageSource cause) {
        super.die(cause);
        pending.clear();
        entityData.set(ATTACK, ATK_NONE);
        bar.setProgress(0);
        if (level() instanceof ServerLevel l) {
            say("death", 90);
            Fx.sound(l, position(), BossSounds.t(BossSounds.Theme.TITAN, SoundEvents.RAVAGER_DEATH), 3F, 0.4F);
            FxNet.shake(l, position(), 48, 1.2F, 30);
        }
    }

    @Override
    protected void tickDeath() {
        ++deathTime;
        if (level() instanceof ServerLevel l) {
            Vec3 at = position();
            if (deathTime % 6 == 0) {
                Fx.at(l, ParticleTypes.LARGE_SMOKE, at.add(0, 2, 0), 8, 1.4, 0.04);
                Fx.at(l, ParticleTypes.CLOUD, at.add(0, 1.5, 0), 4, 1.2, 0.02);
                Fx.sound(l, at, BossSounds.t(BossSounds.Theme.TITAN, SoundEvents.FIRE_EXTINGUISH), 1.2F, 0.5F + deathTime / (float) DEATH_TICKS);
            }
            if (deathTime == DEATH_TICKS - 10) {
                FxNet.shockwave(l, at.add(0, 0.1, 0), 10, EMBER, 20);
                Fx.sound(l, at, BossSounds.t(BossSounds.Theme.TITAN, SoundEvents.BASALT_BREAK), 2F, 0.4F);
            }
            if (deathTime >= DEATH_TICKS) {
                dropRewards(l);
                if (carriesStone()) StoneSeats.release(l, StoneSeats.POWER, at.add(0, 2.4, 0));
                remove(RemovalReason.KILLED);
                bar.removeAllPlayers();
            }
        }
    }

    @Override
    public boolean killedEntity(ServerLevel l, LivingEntity victim) {
        if (victim instanceof Player p) {
            StoneBossLedger.get(l.getServer()).addKill("titan", p.getGameProfile().getName());
            later(10, () -> say(random.nextBoolean() ? "kill1" : "kill2", 60));
        }
        return super.killedEntity(l, victim);
    }

    /** Each player who dealt at least 5% of the damage gets their own loot. */
    private void dropRewards(ServerLevel l) {
        float total = 0;
        for (float f : damageBy.values()) total += f;
        for (Map.Entry<UUID, Float> en : damageBy.entrySet()) {
            if (total > 0 && en.getValue() / total < 0.05F) continue;
            Player p = l.getPlayerByUUID(en.getKey());
            if (p == null) continue;
            give(p, new ItemStack(com.infinitystones.tensura.registry.ModEntities.TITAN_CORE.get()));
            com.infinitystones.tensura.residue.Residues.bossReward(p, com.infinitystones.tensura.skill.Stone.POWER, !carriesStone());
            give(p, new ItemStack(com.infinitystones.tensura.registry.ModEntities.MOLTEN_CHAIN_LINK.get(), 3 + random.nextInt(4)));
        }
        BossDiary.drop(l, "titan", position().add(0, 1, 0));
    }

    private static void give(Player p, ItemStack s) {
        if (!p.getInventory().add(s)) p.drop(s, false);
    }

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

    private void later(int ticks, Runnable r) { pending.add(new Pending(tickCount + ticks, r)); }

    private void runPending() {
        if (pending.isEmpty()) return;
        List<Pending> due = new ArrayList<>();
        pending.removeIf(p -> { if (p.at <= tickCount) { due.add(p); return true; } return false; });
        for (Pending p : due) p.run.run();
    }

    /** Ticks since the current attack started (client animation uses its own copy). */
    public int attackAge() { return tickCount - atkTick; }
}
