package com.infinitystones.tensura.entity.boss;

import com.infinitystones.tensura.skill.ability.extra.Fx;
import com.infinitystones.tensura.skill.ability.extra.fx.FxNet;
import net.minecraft.core.BlockPos;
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
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The Rift Warden — the Space Stone guardian (design: notes/1.2.0/BOSSES-JOIAS.md, Espaço). A star-navigator of the
 * old northern village who opened the Tesseract to see every shore at once and never closed it. She CARRIES the stone
 * (it hangs in the window of her chest), so distance means nothing to her: she floats, steps through portals, fires
 * from rifts all around the arena, swaps places with you, folds the arena shut, drops a star on you, cages you in a
 * cube of folded space, pulls everything into the void and, at the end, becomes a singularity. Lonely, polite and a
 * little sad; she will not let the stone go. Every power is telegraphed; health scales with the players in the arena;
 * a single hit never takes more than 4%.
 * Phases: Drift (100-66%) → Fold (66-33%, swaps, cages, folding) → Collapse (33-0%, everything faster, the arena
 * breaks into quadrants, one Singularity at 10%).
 */
public class RiftWardenEntity extends Monster {
    private static final EntityDataAccessor<Integer> PHASE = SynchedEntityData.defineId(RiftWardenEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> ATTACK = SynchedEntityData.defineId(RiftWardenEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> FROZEN = SynchedEntityData.defineId(RiftWardenEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> CARRIES = SynchedEntityData.defineId(RiftWardenEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> HIDDEN = SynchedEntityData.defineId(RiftWardenEntity.class, EntityDataSerializers.BOOLEAN);

    public static final int ATK_NONE = 0, ATK_CUT = 1, ATK_BLINK = 2, ATK_BARRAGE = 3, ATK_SUMMON = 4, ATK_GRAVITY = 5,
            ATK_SWAP = 6, ATK_FOLD = 7, ATK_STAR = 8, ATK_CAGE = 9, ATK_VOID = 10, ATK_COLLAPSE = 11, ATK_LAST = 12,
            ATK_INTRO = 13, ATK_BREAK = 14;

    /** Wind-up (telegraph) per attack, ticks; the client times its anticipation pose to it. */
    public static int windup(int atk) {
        return switch (atk) {
            case ATK_CUT -> 12; case ATK_BLINK -> 14; case ATK_BARRAGE -> 18; case ATK_SUMMON -> 30; case ATK_GRAVITY -> 24;
            case ATK_SWAP -> 22; case ATK_FOLD -> 20; case ATK_STAR -> 40; case ATK_CAGE -> 22; case ATK_VOID -> 16;
            case ATK_COLLAPSE -> 30; case ATK_LAST -> 40;
            default -> 20;
        };
    }

    public static final int INTRO_TICKS = 100, BREAK_TICKS = 60, DEATH_TICKS = 140, SINGULARITY = 110;
    public static final double ARENA_RADIUS = 24;
    public static final int SPACE = 0x3C8CFF, BRIGHT = 0xBFE0FF, CYAN = 0x7FE8FF, VOIDC = 0x10123A, GOLD = 0xE8C060, WARN = 0xFF3A6A;
    private static final int MAX_MINIONS = 6;
    private static final String MINION_TAG = "infinity_rift_minion";

    private final ServerBossEvent bar = new ServerBossEvent(getDisplayName(), BossEvent.BossBarColor.BLUE, BossEvent.BossBarOverlay.NOTCHED_10);
    @Nullable private BlockPos center;
    private boolean started, lastUsed, arriving;
    private int cooldown = 40, emptyTicks, lastAtk, atkTick, barkAt = -400;
    private float scaledMax = 860;
    /** Damage taken while a channel is open (cage, singularity); enough of it breaks the channel. */
    private float channelDamage, channelNeed;
    private int channel;                     // 0 none, ATK_CAGE or ATK_LAST
    private final Map<UUID, Float> damageBy = new HashMap<>();
    private record Pending(int at, Runnable run) {}
    private final List<Pending> pending = new ArrayList<>();
    /** Players shut in a cube of folded space: its centre and until when. */
    private record Caged(Vec3 c, int until) {}
    private final Map<UUID, Caged> caged = new HashMap<>();
    private final List<UUID> minions = new ArrayList<>();
    private double orbit;                    // where on her circle around the target she drifts

    /** The Warden speaks: soft, lonely, polite (see BossVoice). */
    private void say(String line, int life) { BossVoice.say(this, "rift_warden", line, BRIGHT, BossVoice.STYLE_CALM, life); barkAt = tickCount; }

    public RiftWardenEntity(EntityType<? extends RiftWardenEntity> type, Level level) {
        super(type, level);
        setPersistenceRequired();
        setNoGravity(true);
        xpReward = 420;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 860)
                .add(Attributes.ATTACK_DAMAGE, 10)
                .add(Attributes.MOVEMENT_SPEED, 0.30)
                .add(Attributes.FOLLOW_RANGE, 48)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.ARMOR, 8);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder b) {
        super.defineSynchedData(b);
        b.define(PHASE, 1);
        b.define(ATTACK, ATK_NONE);
        b.define(FROZEN, 0);
        b.define(CARRIES, false);
        b.define(HIDDEN, false);
    }

    public int phase() { return entityData.get(PHASE); }
    public int attack() { return entityData.get(ATTACK); }
    public int frozen() { return entityData.get(FROZEN); }
    public boolean carriesStone() { return entityData.get(CARRIES); }
    public void setCarriesStone(boolean v) { entityData.set(CARRIES, v); }
    /** Gone through a portal (between a blink's two ends): not drawn, not hittable. */
    public boolean hidden() { return entityData.get(HIDDEN); }
    private void setHidden(boolean v) { entityData.set(HIDDEN, v); }
    /** The rite is still drawing her out of the rift: she does nothing until it lets go. */
    public void setArriving(boolean v) { arriving = v; }
    public int attackAge() { return tickCount - atkTick; }

    // ------------------------------------------------------------------ persistence

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("RiftPhase", phase());
        tag.putBoolean("RiftStarted", started);
        tag.putBoolean("RiftLast", lastUsed);
        tag.putFloat("RiftMax", scaledMax);
        tag.putBoolean("RiftStone", carriesStone());
        if (center != null) tag.putLong("RiftCenter", center.asLong());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        entityData.set(PHASE, Math.max(1, tag.getInt("RiftPhase")));
        started = tag.getBoolean("RiftStarted");
        lastUsed = tag.getBoolean("RiftLast");
        if (tag.contains("RiftMax")) scaledMax = tag.getFloat("RiftMax");
        setCarriesStone(tag.getBoolean("RiftStone"));
        if (tag.contains("RiftCenter")) center = BlockPos.of(tag.getLong("RiftCenter"));
        bar.setName(getDisplayName());
        setNoGravity(true);
    }

    @Override public boolean removeWhenFarAway(double d) { return false; }
    @Override public boolean requiresCustomPersistence() { return true; }
    @Override protected boolean shouldDespawnInPeaceful() { return false; }
    @Override public boolean causeFallDamage(float d, float m, DamageSource s) { return false; }
    @Override public boolean fireImmune() { return true; }
    @Override public void knockback(double s, double x, double z) { }
    @Override public boolean isPushable() { return false; }
    @Override public boolean isNoGravity() { return true; }

    @Override public void startSeenByPlayer(ServerPlayer p) { super.startSeenByPlayer(p); bar.addPlayer(p); }
    @Override public void stopSeenByPlayer(ServerPlayer p) { super.stopSeenByPlayer(p); bar.removePlayer(p); }

    // ------------------------------------------------------------------ main loop

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel l)) return;
        bar.setProgress(Mth.clamp(getHealth() / getMaxHealth(), 0, 1));
        if (arriving) return;
        if (center == null) center = BlockPos.containing(getX(), floorY(l, getX(), getZ(), getY()), getZ());
        runPending();
        tickCaged(l);
        if (isDeadOrDying()) return;
        List<ServerPlayer> inside = arenaPlayers(l);
        // stars fall off her hem; the folded space hums
        if (tickCount % 3 == 0 && !hidden()) Fx.at(l, ParticleTypes.END_ROD, position().add(0, 0.6, 0), 1, 0.4, 0.01);
        if (tickCount % 40 == 0) Fx.sound(l, position(), BossSounds.t(BossSounds.Theme.RIFT, SoundEvents.BEACON_AMBIENT), 0.6F, 1.6F);

        if (!started) {
            if (!inside.isEmpty()) beginFight(l, inside);
            else hover(l, position(), 0.1);
            return;
        }
        if (inside.isEmpty()) {
            hover(l, position(), 0.1);
            if (++emptyTicks > 300) resetFight(l);
            return;
        }
        emptyTicks = 0;

        int fz = frozen();
        if (fz > 0) {
            entityData.set(FROZEN, fz - 1);
            setDeltaMovement(Vec3.ZERO);
            if (fz == 1) entityData.set(ATTACK, ATK_NONE);
            return;
        }
        LivingEntity target = nearest(inside);
        if (attack() != ATK_NONE) {
            if (pending.isEmpty()) { entityData.set(ATTACK, ATK_NONE); setPause(); return; }
            if (attack() != ATK_LAST) hover(l, position(), 0.05);
            if (target != null && !hidden()) getLookControl().setLookAt(target, 30, 30);
            return;
        }
        if (target == null) return;
        setTarget(target);
        getLookControl().setLookAt(target, 30, 30);
        // she drifts around the target at arm's length of her glaive, never touching the floor
        orbit += (phase() == 3 ? 0.035 : 0.022) * (tickCount / 160 % 2 == 0 ? 1 : -1);
        double want = distanceTo(target) < 5 ? 7 : 6.5;
        Vec3 spot = target.position().add(Math.cos(orbit) * want, 0, Math.sin(orbit) * want);
        Vec3 c = Vec3.atBottomCenterOf(center);
        if (horiz(spot, c) > ARENA_RADIUS - 3) spot = c.add(spot.subtract(c).normalize().scale(ARENA_RADIUS - 3));
        hover(l, spot, 0.28);

        if (phase() == 3 && !lastUsed && getHealth() <= getMaxHealth() * 0.10F) { lastUsed = true; startAttack(l, ATK_LAST, target, inside); return; }
        if (--cooldown > 0) return;
        startAttack(l, pick(target, inside), target, inside);
    }

    /** Glides toward {@code want}, holding herself 1.2 blocks over the floor with a slow bob. */
    private void hover(ServerLevel l, Vec3 want, double speed) {
        double y = floorY(l, want.x, want.z, getY()) + 1.2 + Math.sin(tickCount * 0.08) * 0.3;
        Vec3 d = new Vec3(want.x, y, want.z).subtract(position());
        double len = d.length();
        setDeltaMovement(len < 0.05 ? Vec3.ZERO : d.scale(Math.min(speed, len * 0.3) / len));
    }

    /** Top of the first solid block under (x, z), looking from a little above {@code from} down 10 blocks. */
    /** The farthest point toward angle a (inside the arena) with a floor and room to stand, walking inward. */
    private static Vec3 safeEdge(ServerLevel l, Vec3 c, double a, double fromY) {
        for (double d = ARENA_RADIUS - 5; d >= 4; d -= 1) {
            double x = c.x + Math.cos(a) * d, z = c.z + Math.sin(a) * d;
            double y = floorY(l, x, z, fromY + 3);
            BlockPos feet = BlockPos.containing(x, y, z);
            if (l.getBlockState(feet.below()).getCollisionShape(l, feet.below()).isEmpty()) continue;   // floorY found nothing
            if (!l.getBlockState(feet).getCollisionShape(l, feet).isEmpty() || !l.getBlockState(feet.above()).getCollisionShape(l, feet.above()).isEmpty()) continue;
            return new Vec3(x, y, z);
        }
        return null;
    }

    private static double floorY(ServerLevel l, double x, double z, double from) {
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int dy = 1; dy > -10; dy--) {
            m.set(x, from + dy, z);
            if (!l.getBlockState(m).getCollisionShape(l, m).isEmpty()) return m.getY() + 1;
        }
        return from - 1.2;
    }

    private int pick(LivingEntity target, List<ServerPlayer> inside) {
        double d = distanceTo(target);
        List<Integer> o = new ArrayList<>();
        if (d < 6) { o.add(ATK_CUT); o.add(ATK_CUT); }
        o.add(ATK_BLINK);
        o.add(ATK_BARRAGE);
        o.add(ATK_GRAVITY);
        o.add(ATK_STAR);
        o.add(ATK_VOID);
        if (aliveMinions() < MAX_MINIONS / 2) o.add(ATK_SUMMON);
        if (phase() >= 2) { o.add(ATK_SWAP); o.add(ATK_CAGE); o.add(ATK_FOLD); o.add(ATK_BLINK); }
        if (phase() == 3) { o.add(ATK_COLLAPSE); o.add(ATK_COLLAPSE); o.add(ATK_BARRAGE); }
        int a, guard = 0;
        do a = o.get(random.nextInt(o.size())); while (a == lastAtk && ++guard < 8);
        return a;
    }

    private void setPause() {
        cooldown = switch (phase()) { case 1 -> 18 + random.nextInt(18); case 2 -> 12 + random.nextInt(14); default -> 6 + random.nextInt(10); };
    }

    /** Telegraphs get shorter in the last phase. */
    private int w(int atk) { return phase() == 3 ? (int) (windup(atk) * 0.8F) : windup(atk); }

    // ------------------------------------------------------------------ lifecycle

    private void beginFight(ServerLevel l, List<ServerPlayer> inside) {
        started = true;
        rescale(inside);
        setHealth(getMaxHealth());
        entityData.set(ATTACK, ATK_INTRO);
        entityData.set(FROZEN, INTRO_TICKS);
        Vec3 at = position();
        FxNet.runes(l, FxNet.newId(), at.add(0, -1.1, 0), 8, SPACE, INTRO_TICKS, 1.2F);
        FxNet.portal(l, FxNet.newId(), at.add(0, 4, 0), new Vec3(0, -1, 0), 3F, CYAN, INTRO_TICKS);
        Fx.sound(l, at, BossSounds.t(BossSounds.Theme.RIFT, SoundEvents.PORTAL_TRIGGER), 1.6F, 1.4F);
        later(12, () -> say(random.nextBoolean() ? "intro1" : "intro2", 120));
        later(70, () -> {
            FxNet.shockwave(l, at.add(0, -1.0, 0), 16, SPACE, 30);
            FxNet.flare(l, at.add(0, 1.6, 0), 4F, BRIGHT, 16);
            Fx.sound(l, at, BossSounds.t(BossSounds.Theme.RIFT, SoundEvents.BEACON_ACTIVATE), 2.5F, 0.8F);
            Fx.sound(l, at, BossSounds.t(BossSounds.Theme.RIFT, SoundEvents.END_PORTAL_SPAWN), 1.2F, 1.4F);
        });
        later(INTRO_TICKS, this::setPause);
    }

    private void resetFight(ServerLevel l) {
        started = false;
        emptyTicks = 0;
        pending.clear();
        caged.clear();
        damageBy.clear();
        channel = 0;
        setHidden(false);
        clearMinions(l);
        entityData.set(PHASE, 1);
        entityData.set(ATTACK, ATK_NONE);
        entityData.set(FROZEN, 0);
        lastUsed = false;
        setHealth(getMaxHealth());
        if (center != null) teleportTo(center.getX() + 0.5, center.getY() + 1.2, center.getZ() + 0.5);
    }

    /** Same scaling as the Titan: P = clamp(sqrt(H/20)·sqrt(A/7), 1, 12); health = 860·P·(1 + 0.65·(N−1)). */
    private void rescale(List<ServerPlayer> inside) {
        int n = Math.min(8, Math.max(1, inside.size()));
        double h = 0, a = 0;
        for (ServerPlayer p : inside) { h += p.getMaxHealth(); a += p.getAttributeValue(Attributes.ATTACK_DAMAGE); }
        h /= Math.max(1, inside.size());
        a /= Math.max(1, inside.size());
        double pw = Mth.clamp(Math.sqrt(h / 20) * Math.sqrt(Math.max(a, 1) / 7), 1, 12);
        float max = (float) (860 * pw * (1 + 0.65 * (n - 1)));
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
        channel = 0;
        caged.clear();
        setHidden(false);
        entityData.set(ATTACK, ATK_BREAK);
        entityData.set(FROZEN, BREAK_TICKS);
        rescale(arenaPlayers(l));
        Vec3 at = position();
        later(10, () -> say(want == 2 ? "phase2" : "phase3", 100));
        // the frame on her back unfolds and the stars in her chest flare; in the last phase the sky goes to night
        FxNet.runes(l, FxNet.newId(), at.add(0, -1.1, 0), want == 2 ? 10 : 14, want == 2 ? SPACE : CYAN, BREAK_TICKS, want == 2 ? 2F : -3F);
        FxNet.cube(l, FxNet.newId(), at.add(0, 1.5, 0), 2.5F, CYAN, BREAK_TICKS, getId());
        for (int k = 0; k < 6; k++) { final float pitch = 0.6F + k * 0.1F; later(k * 6, () -> Fx.sound(l, at, BossSounds.t(BossSounds.Theme.RIFT, SoundEvents.AMETHYST_BLOCK_CHIME), 2F, pitch)); }
        later(40, () -> {
            FxNet.shockwave(l, at.add(0, -1.0, 0), 18, SPACE, 30);
            FxNet.flare(l, at.add(0, 1.6, 0), 5F, BRIGHT, 20);
            FxNet.shake(l, at, 40, 0.8F, 20);
            if (want == 3) FxNet.flashAround(l, at, 40, VOIDC, 0.45F, 30);
            Fx.sound(l, at, BossSounds.t(BossSounds.Theme.RIFT, SoundEvents.WARDEN_SONIC_BOOM), 1.6F, 1.2F);
            Fx.sound(l, at, BossSounds.t(BossSounds.Theme.RIFT, SoundEvents.END_PORTAL_SPAWN), 1.4F, 0.8F);
        });
        later(BREAK_TICKS, this::setPause);
    }

    // ------------------------------------------------------------------ attacks

    private void startAttack(ServerLevel l, int atk, LivingEntity target, List<ServerPlayer> inside) {
        lastAtk = atk;
        atkTick = tickCount;
        entityData.set(ATTACK, atk);
        String bark = switch (atk) {
            case ATK_CUT -> "cut"; case ATK_BLINK -> "blink"; case ATK_BARRAGE -> "barrage"; case ATK_SUMMON -> "summon";
            case ATK_GRAVITY -> "gravity"; case ATK_SWAP -> "swap"; case ATK_FOLD -> "fold"; case ATK_STAR -> "star";
            case ATK_CAGE -> "cage"; case ATK_VOID -> "void"; case ATK_COLLAPSE -> "collapse"; case ATK_LAST -> "last"; default -> null; };
        if (bark != null && (atk == ATK_LAST || atk == ATK_COLLAPSE || atk == ATK_STAR || (tickCount - barkAt > 140 && random.nextFloat() < 0.6F))) say(bark, 70);
        else if (tickCount - barkAt > 420 && random.nextFloat() < 0.45F) say("taunt" + (1 + random.nextInt(4)), 90);
        switch (atk) {
            case ATK_CUT -> riftCut(l, target);
            case ATK_BLINK -> blink(l, target);
            case ATK_BARRAGE -> barrage(l, target);
            case ATK_SUMMON -> summon(l);
            case ATK_GRAVITY -> gravity(l, target);
            case ATK_SWAP -> swap(l, target, inside);
            case ATK_FOLD -> fold(l);
            case ATK_STAR -> starFall(l, target);
            case ATK_CAGE -> cage(l, target);
            case ATK_VOID -> voidPull(l);
            case ATK_COLLAPSE -> collapse(l);
            case ATK_LAST -> singularity(l, inside);
            default -> { }
        }
    }

    /** Lab test harness only (/infinity_dev_boss, -Dinfinity.dev): interrupts whatever she does and forces one attack. */
    public boolean devAttack(int atk) {
        if (!(level() instanceof ServerLevel l) || !started || frozen() > 0) return false;
        pending.clear();
        channel = 0;
        setHidden(false);
        entityData.set(ATTACK, ATK_NONE);
        List<ServerPlayer> inside = arenaPlayers(l);
        LivingEntity target = nearest(inside);
        if (target == null) return false;
        startAttack(l, atk, target, inside);
        return true;
    }

    private void finish(int at) {
        later(at, () -> { entityData.set(ATTACK, ATK_NONE); channel = 0; setHidden(false); setPause(); });
    }

    private Vec3 fwd() { return Vec3.directionFromRotation(0, getYRot()); }
    private Vec3 floorAt(ServerLevel l, Vec3 p) { return new Vec3(p.x, floorY(l, p.x, p.z, p.y), p.z); }

    /** Rift Cut: a sweep of the glaive in front of her, then the glaive's ring opens behind the target and the blade
     *  stabs out of it (turn around or step aside). */
    private void riftCut(ServerLevel l, LivingEntity target) {
        int w = w(ATK_CUT);
        later(0, () -> {
            for (int j = -2; j <= 2; j++) {
                double a = Math.toRadians(getYRot() + 90 + j * 27);
                Vec3 base = floorAt(l, position());
                FxNet.beam(l, base.add(0, 0.06, 0), base.add(Math.cos(a) * 5, 0.06, Math.sin(a) * 5), WARN, 0.06F, w);
            }
            Fx.sound(l, position(), BossSounds.t(BossSounds.Theme.RIFT, SoundEvents.AMETHYST_BLOCK_RESONATE), 1.4F, 1.6F);
        });
        later(w, () -> {
            Vec3 at0 = position();
            Vec3 f = fwd();
            for (int j = -2; j <= 2; j++) {
                double a = Math.toRadians(getYRot() + 90 + j * 27);
                FxNet.beam(l, at0.add(0, 1.2, 0), at0.add(Math.cos(a) * 5, 0.8, Math.sin(a) * 5), SPACE, 0.18F, 5);
            }
            Fx.sound(l, at0, BossSounds.t(BossSounds.Theme.RIFT, SoundEvents.PLAYER_ATTACK_SWEEP), 1.6F, 1.3F);
            for (ServerPlayer p : arenaPlayers(l)) {
                Vec3 to = p.position().subtract(at0);
                double d = Math.sqrt(to.x * to.x + to.z * to.z);
                if (d > 5 || d < 0.1 || (to.x * f.x + to.z * f.z) / d < 0.55) continue;
                hurtPlayer(p, 5, 0.06F);
            }
        });
        // the ring behind the target
        Vec3[] back = new Vec3[1];
        later(w + 4, () -> {
            Vec3 tp = target.position();
            Vec3 tf = Vec3.directionFromRotation(0, target.getYRot());
            back[0] = tp.subtract(tf.x * 2.2, 0, tf.z * 2.2).add(0, 1.2, 0);
            FxNet.portal(l, FxNet.newId(), back[0], tf, 1.2F, CYAN, 16);
            FxNet.beam(l, back[0], tp.add(tf.x * 1.5, 1.2, tf.z * 1.5), WARN, 0.05F, 12);
            Fx.sound(l, back[0], BossSounds.t(BossSounds.Theme.RIFT, SoundEvents.PORTAL_TRIGGER), 1.0F, 2F);
        });
        later(w + 16, () -> {
            if (back[0] == null) return;
            Vec3 tp = target.position();
            Vec3 dir = tp.add(0, 1.2, 0).subtract(back[0]).normalize();
            Vec3 end = back[0].add(dir.scale(4));
            FxNet.beam(l, back[0], end, SPACE, 0.3F, 6);
            FxNet.beam(l, back[0], end, BRIGHT, 0.1F, 6);
            Fx.sound(l, back[0], BossSounds.t(BossSounds.Theme.RIFT, SoundEvents.TRIDENT_THROW), 1.6F, 1.4F);
            for (ServerPlayer p : arenaPlayers(l)) if (distToSegment3(p.position().add(0, 1, 0), back[0], end) < 1.1) hurtPlayer(p, 6, 0.08F);
        });
        finish(w + 26);
    }

    /** Blink Strike: she sinks into a portal and is gone; a ring opens behind a player, she steps out of it and cuts
     *  all around her. Twice (three times in the last phase), each ring shown before she arrives. */
    private void blink(ServerLevel l, LivingEntity first) {
        int w = w(ATK_BLINK);
        int n = phase() == 3 ? 3 : 2;
        later(0, () -> {
            FxNet.portal(l, FxNet.newId(), position().add(0, 0.2, 0), new Vec3(0, 1, 0), 1.6F, CYAN, w);
            Fx.sound(l, position(), BossSounds.t(BossSounds.Theme.RIFT, SoundEvents.PORTAL_TRIGGER), 1.2F, 1.8F);
        });
        later(w - 4, () -> {
            setHidden(true);
            Fx.at(l, ParticleTypes.REVERSE_PORTAL, position().add(0, 1.4, 0), 40, 0.6, 0.15);
            Fx.sound(l, position(), BossSounds.t(BossSounds.Theme.RIFT, SoundEvents.ENDERMAN_TELEPORT), 1.6F, 0.8F);
        });
        for (int i = 0; i < n; i++) {
            final int k = i;
            int tell = w + i * 26, strike = tell + 16;
            Vec3[] spot = new Vec3[1];
            later(tell, () -> {
                List<ServerPlayer> ps = arenaPlayers(l);
                LivingEntity t = k == 0 || ps.isEmpty() ? first : ps.get(random.nextInt(ps.size()));
                Vec3 tf = Vec3.directionFromRotation(0, t.getYRot());
                spot[0] = floorAt(l, t.position().subtract(tf.x * 2.5, 0, tf.z * 2.5));
                FxNet.runes(l, FxNet.newId(), spot[0].add(0, 0.06, 0), 3.2F, WARN, 18, 4F);
                FxNet.portal(l, FxNet.newId(), spot[0].add(0, 1.4, 0), tf, 1.4F, CYAN, 18);
                Fx.sound(l, spot[0], BossSounds.t(BossSounds.Theme.RIFT, SoundEvents.PORTAL_TRIGGER), 1.0F, 2F);
            });
            later(strike, () -> {
                if (spot[0] == null) return;
                teleportTo(spot[0].x, spot[0].y + 1.2, spot[0].z);
                setHidden(false);
                for (ServerPlayer p : arenaPlayers(l)) if (horiz(p.position(), spot[0]) < 4) { lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, p.position()); break; }
                FxNet.shockwave(l, spot[0].add(0, 0.1, 0), 3.5F, SPACE, 10);
                FxNet.flare(l, spot[0].add(0, 1.4, 0), 2.2F, BRIGHT, 8);
                Fx.sound(l, spot[0], BossSounds.t(BossSounds.Theme.RIFT, SoundEvents.ENDERMAN_TELEPORT), 1.6F, 1.4F);
                Fx.sound(l, spot[0], BossSounds.t(BossSounds.Theme.RIFT, SoundEvents.PLAYER_ATTACK_SWEEP), 1.6F, 0.9F);
                for (ServerPlayer p : arenaPlayers(l)) if (horiz(p.position(), spot[0]) < 3.2 && Math.abs(p.getY() - spot[0].y) < 3) hurtPlayer(p, 6, 0.08F);
            });
            if (i < n - 1) later(strike + 8, () -> { setHidden(true); Fx.at(l, ParticleTypes.REVERSE_PORTAL, position().add(0, 1.4, 0), 30, 0.6, 0.15); });
        }
        finish(w + (n - 1) * 26 + 16 + 10);
    }

    /** Portal Barrage: rifts open all around the arena edge facing the players; each shows its line, then fires. */
    private void barrage(ServerLevel l, LivingEntity target) {
        int w = w(ATK_BARRAGE);
        Vec3 c = Vec3.atBottomCenterOf(center);
        int n = phase() == 3 ? 10 : phase() == 2 ? 8 : 6;
        double base = random.nextDouble() * Math.PI * 2;
        Fx.sound(l, c, BossSounds.t(BossSounds.Theme.RIFT, SoundEvents.END_PORTAL_FRAME_FILL), 2F, 0.8F);
        for (int i = 0; i < n; i++) {
            double a = base + i * Math.PI * 2 / n;
            final float pitch = 1.6F + 0.04F * (i % 5);
            int open = i * 5, fire = w + i * 5;
            final Vec3 from = c.add(Math.cos(a) * (ARENA_RADIUS - 4), 3 + (i % 3), Math.sin(a) * (ARENA_RADIUS - 4));
            Vec3[] aim = new Vec3[1];
            later(open, () -> {
                List<ServerPlayer> ps = arenaPlayers(l);
                LivingEntity t = ps.isEmpty() ? target : ps.get(random.nextInt(ps.size()));
                aim[0] = t.position().add(0, 1, 0);
                Vec3 dir = aim[0].subtract(from).normalize();
                FxNet.portal(l, FxNet.newId(), from, dir, 1.3F, CYAN, w + 8);
                FxNet.beam(l, from, from.add(dir.scale(40)), WARN, 0.04F, w);
                Fx.sound(l, from, BossSounds.t(BossSounds.Theme.RIFT, SoundEvents.PORTAL_TRIGGER), 0.8F, pitch);
            });
            later(fire, () -> {
                if (aim[0] == null) return;
                Vec3 dir = aim[0].subtract(from).normalize();
                Vec3 end = from.add(dir.scale(40));
                FxNet.beam(l, from, end, SPACE, 0.32F, 6);
                FxNet.beam(l, from, end, BRIGHT, 0.1F, 6);
                Fx.sound(l, from, BossSounds.t(BossSounds.Theme.RIFT, SoundEvents.SHULKER_SHOOT), 1.6F, 1.2F);
                for (ServerPlayer p : arenaPlayers(l)) if (distToSegment3(p.position().add(0, 1, 0), from, end) < 1.0) hurtPlayer(p, 4, 0.06F);
            });
        }
        finish(w + n * 5 + 8);
    }

    /** Summon Rift: a great rift tears open beside her; things from far shores crawl and fly out of it. */
    private void summon(ServerLevel l) {
        int w = w(ATK_SUMMON);
        Vec3 side = position().add(fwd().yRot((float) Math.PI / 2).scale(4));
        Vec3 at = floorAt(l, side).add(0, 2.2, 0);
        FxNet.portal(l, FxNet.newId(), at, fwd(), 2.6F, SPACE, w + 40);
        FxNet.spiral(l, at, 2.4F, 0.5F, CYAN, w + 40, -1);
        Fx.sound(l, at, BossSounds.t(BossSounds.Theme.RIFT, SoundEvents.END_PORTAL_SPAWN), 1.4F, 1.2F);
        for (int t = 0; t < w; t += 6) later(t, () -> Fx.sound(l, at, BossSounds.t(BossSounds.Theme.RIFT, SoundEvents.ENDERMAN_AMBIENT), 1.2F, 0.6F));
        later(w, () -> {
            int room = MAX_MINIONS - aliveMinions();
            List<EntityType<? extends Mob>> kinds = new ArrayList<>();
            kinds.add(EntityType.ENDERMITE); kinds.add(EntityType.ENDERMITE); kinds.add(EntityType.ENDERMITE);
            if (phase() >= 2) { kinds.add(EntityType.PHANTOM); kinds.add(EntityType.PHANTOM); }
            if (phase() == 3) kinds.add(0, EntityType.SHULKER);
            for (int i = 0; i < Math.min(room, kinds.size()); i++) {
                final EntityType<? extends Mob> kind = kinds.get(i);
                later(i * 5, () -> spawnMinion(l, kind, at));
            }
            FxNet.flare(l, at, 3F, BRIGHT, 10);
        });
        finish(w + 36);
    }

    private void spawnMinion(ServerLevel l, EntityType<? extends Mob> kind, Vec3 at) {
        Mob m = kind.create(l);
        if (m == null) return;
        Vec3 p = kind == EntityType.PHANTOM ? at.add(0, 4, 0) : floorAt(l, at.add(random.nextGaussian(), 0, random.nextGaussian()));
        m.moveTo(p.x, p.y, p.z, random.nextFloat() * 360, 0);
        m.finalizeSpawn(l, l.getCurrentDifficultyAt(m.blockPosition()), MobSpawnType.MOB_SUMMONED, null);
        m.addTag(MINION_TAG);
        LivingEntity t = nearest(arenaPlayers(l));
        if (t != null) m.setTarget(t);
        l.addFreshEntity(m);
        minions.add(m.getUUID());
        FxNet.flare(l, p.add(0, 0.5, 0), 1.2F, CYAN, 8);
        Fx.sound(l, p, BossSounds.t(BossSounds.Theme.RIFT, SoundEvents.ENDERMAN_TELEPORT), 1F, 1.2F);
    }

    private int aliveMinions() {
        if (!(level() instanceof ServerLevel l)) return 0;
        minions.removeIf(id -> { Entity e = l.getEntity(id); return e == null || !e.isAlive(); });
        return minions.size();
    }

    private void clearMinions(ServerLevel l) {
        for (UUID id : minions) {
            Entity e = l.getEntity(id);
            if (e != null && e.isAlive()) { Fx.at(l, ParticleTypes.REVERSE_PORTAL, e.position().add(0, 0.5, 0), 20, 0.4, 0.1); e.discard(); }
        }
        minions.clear();
    }

    /** Gravity Well: a ring opens under the target; whoever is still inside is lifted into the air, held, and thrown
     *  back down when she closes her hand. */
    private void gravity(ServerLevel l, LivingEntity target) {
        int w = w(ATK_GRAVITY);
        Vec3 c = floorAt(l, target.position());
        final double R = phase() == 3 ? 5.5 : 4.5;
        FxNet.runes(l, FxNet.newId(), c.add(0, 0.06, 0), (float) R, WARN, w, 2F);
        FxNet.runes(l, FxNet.newId(), c.add(0, 0.07, 0), (float) R * 0.5F, SPACE, w, -3F);
        for (int i = 0; i < 4; i++) later(i * (w / 4), () -> Fx.sound(l, c, BossSounds.t(BossSounds.Theme.RIFT, SoundEvents.AMETHYST_BLOCK_CHIME), 1.6F, 0.6F + 0.15F * (tickCount % 4)));
        List<ServerPlayer> lifted = new ArrayList<>();
        later(w, () -> {
            FxNet.pillar(l, FxNet.newId(), c, (float) R, 8, SPACE, 34);
            Fx.sound(l, c, BossSounds.t(BossSounds.Theme.RIFT, SoundEvents.BEACON_ACTIVATE), 2F, 1.6F);
            for (ServerPlayer p : arenaPlayers(l))
                if (horiz(p.position(), c) <= R && Math.abs(p.getY() - c.y) < 3 && !p.isCreative()) {
                    lifted.add(p);
                    p.addEffect(new MobEffectInstance(MobEffects.LEVITATION, 26, 3, false, false, true));
                }
        });
        later(w + 30, () -> {
            Fx.sound(l, c, BossSounds.t(BossSounds.Theme.RIFT, SoundEvents.WARDEN_SONIC_BOOM), 1.4F, 1.6F);
            for (ServerPlayer p : lifted) {
                if (!p.isAlive()) continue;
                p.removeEffect(MobEffects.LEVITATION);
                p.setDeltaMovement(0, -2.6, 0);
                p.hurtMarked = true;
                FxNet.beam(l, p.position().add(0, 1, 0), floorAt(l, p.position()), SPACE, 0.25F, 6);
            }
        });
        later(w + 36, () -> {
            FxNet.shockwave(l, c.add(0, 0.1, 0), (float) R + 1, BRIGHT, 14);
            FxNet.shake(l, c, 16, 0.6F, 8);
            for (ServerPlayer p : lifted) if (p.isAlive()) hurtPlayer(p, 6, 0.10F);
        });
        finish(w + 44);
    }

    /** Swap: a tether to the player farthest from her; when it snaps tight they trade places, and the spot she left
     *  (where that player now stands) bursts a moment later. */
    private void swap(ServerLevel l, LivingEntity target, List<ServerPlayer> inside) {
        int w = w(ATK_SWAP);
        ServerPlayer far = null;
        double fd = -1;
        for (ServerPlayer p : inside) { double d = distanceToSqr(p); if (d > fd && !p.isCreative()) { fd = d; far = p; } }
        final LivingEntity who = far != null ? far : target;
        int tid = FxNet.newId();
        FxNet.tether(l, tid, this, who, CYAN, 0.08F, w);
        Vec3 mine = floorAt(l, position());
        FxNet.runes(l, FxNet.newId(), mine.add(0, 0.06, 0), 3F, WARN, w + 14, 3F);
        Fx.sound(l, position(), BossSounds.t(BossSounds.Theme.RIFT, SoundEvents.CHAIN_PLACE), 1.6F, 1.6F);
        later(w, () -> {
            if (!who.isAlive()) return;
            Vec3 a = position(), b = who.position();
            FxNet.beam(l, a.add(0, 1.2, 0), b.add(0, 1.2, 0), BRIGHT, 0.2F, 8);
            teleportTo(b.x, b.y + 1.2, b.z);
            who.teleportTo(mine.x, mine.y, mine.z);
            if (who instanceof ServerPlayer sp) FxNet.flash(sp, SPACE, 0.3F, 8);
            Fx.sound(l, a, BossSounds.t(BossSounds.Theme.RIFT, SoundEvents.ENDERMAN_TELEPORT), 1.6F, 1F);
            Fx.sound(l, b, BossSounds.t(BossSounds.Theme.RIFT, SoundEvents.ENDERMAN_TELEPORT), 1.6F, 1.3F);
        });
        later(w + 14, () -> {
            FxNet.shockwave(l, mine.add(0, 0.1, 0), 3.5F, SPACE, 12);
            FxNet.flare(l, mine.add(0, 1, 0), 2.5F, BRIGHT, 8);
            Fx.sound(l, mine, BossSounds.t(BossSounds.Theme.RIFT, SoundEvents.GENERIC_EXPLODE), 1.2F, 1.6F);
            for (ServerPlayer p : arenaPlayers(l)) if (horiz(p.position(), mine) < 3 && Math.abs(p.getY() - mine.y) < 3) hurtPlayer(p, 7, 0.10F);
        });
        finish(w + 22);
    }

    /** Fold: a wall of folded space rings the arena and closes in to a small circle; whoever is caught outside it is
     *  cut and dragged through. Then it springs back open. */
    private void fold(ServerLevel l) {
        int w = w(ATK_FOLD);
        Vec3 c = Vec3.atBottomCenterOf(center);
        final double R0 = ARENA_RADIUS - 2, R1 = 8;
        final int CLOSE = 60;
        FxNet.runes(l, FxNet.newId(), c.add(0, 0.06, 0), (float) R1, SPACE, w + CLOSE + 20, 0.5F);
        Fx.sound(l, c, BossSounds.t(BossSounds.Theme.RIFT, SoundEvents.END_PORTAL_FRAME_FILL), 2.5F, 0.5F);
        for (int t = 0; t <= w + CLOSE; t += 4) {
            final int tt = t;
            later(t, () -> {
                double r = tt < w ? R0 : Mth.lerp(ease((tt - w) / (double) CLOSE), R0, R1);
                int col = tt < w ? WARN : CYAN;
                for (int i = 0; i < 16; i++) {
                    double a = i * Math.PI / 8 + tt * 0.01;
                    Vec3 p = c.add(Math.cos(a) * r, 0, Math.sin(a) * r);
                    FxNet.beam(l, p.add(0, 0.1, 0), p.add(0, 5, 0), col, 0.12F, 5);
                }
                if (tt % 12 == 0) Fx.sound(l, c, BossSounds.t(BossSounds.Theme.RIFT, SoundEvents.PORTAL_AMBIENT), 1.2F, 0.6F + tt * 0.01F);
                if (tt < w) return;
                for (ServerPlayer p : arenaPlayers(l)) {
                    double d = horiz(p.position(), c);
                    if (d <= r + 0.5 || p.isCreative()) continue;
                    Vec3 in = c.add(p.position().subtract(c).normalize().scale(r - 1.5));
                    FxNet.beam(l, p.position().add(0, 1, 0), in.add(0, 1, 0), SPACE, 0.12F, 6);
                    p.teleportTo(in.x, floorY(l, in.x, in.z, p.getY()), in.z);
                    hurtPlayer(p, 4, 0.05F);
                }
            });
        }
        later(w + CLOSE + 12, () -> {
            FxNet.shockwave(l, c.add(0, 0.1, 0), (float) R0, SPACE, 22);
            FxNet.shake(l, c, 30, 0.7F, 12);
            Fx.sound(l, c, BossSounds.t(BossSounds.Theme.RIFT, SoundEvents.WARDEN_SONIC_BOOM), 1.6F, 1.4F);
            for (ServerPlayer p : arenaPlayers(l)) if (horiz(p.position(), c) < 3) hurtPlayer(p, 6, 0.08F);
        });
        finish(w + CLOSE + 20);
    }

    /** Star Fall: a star is pulled out of the sky through a rift over the target; its shadow grows on the floor until
     *  it lands. Then its pieces scatter across the arena. */
    private void starFall(ServerLevel l, LivingEntity target) {
        int w = w(ATK_STAR);
        Vec3 c = floorAt(l, target.position());
        final double R = 7;
        Vec3 sky = c.add(0, 22, 0);
        FxNet.portal(l, FxNet.newId(), sky, new Vec3(0, -1, 0), 5F, CYAN, w + 6);
        Fx.sound(l, c, BossSounds.t(BossSounds.Theme.RIFT, SoundEvents.END_PORTAL_SPAWN), 2F, 0.6F);
        for (int t = 0; t < w; t += 4) {
            final int tt = t;
            later(t, () -> {
                float r = (float) (R * (0.35 + 0.65 * tt / (double) w));
                FxNet.runes(l, FxNet.newId(), c.add(0, 0.06, 0), r, WARN, 5, 2F);
                Vec3 star = sky.add(0, -22.0 * tt / w, 0);
                FxNet.flare(l, star, 2.4F + 1.6F * tt / w, BRIGHT, 5);
                if (tt % 8 == 0) Fx.sound(l, star, BossSounds.t(BossSounds.Theme.RIFT, SoundEvents.FIRECHARGE_USE), 1.6F, 0.4F + tt / (float) w);
            });
        }
        later(w, () -> {
            FxNet.flare(l, c.add(0, 1, 0), 6F, BRIGHT, 16);
            FxNet.shockwave(l, c.add(0, 0.1, 0), (float) R + 2, SPACE, 22);
            FxNet.pillar(l, FxNet.newId(), c, 2.5F, 26, CYAN, 16);
            FxNet.shake(l, c, 40, 1.1F, 18);
            Fx.sound(l, c, BossSounds.t(BossSounds.Theme.RIFT, SoundEvents.GENERIC_EXPLODE), 3F, 0.6F);
            Fx.sound(l, c, BossSounds.t(BossSounds.Theme.RIFT, SoundEvents.WARDEN_SONIC_BOOM), 2F, 0.6F);
            for (ServerPlayer p : arenaPlayers(l)) {
                double d = horiz(p.position(), c);
                if (d < R && Math.abs(p.getY() - c.y) < 4) { hurtPlayer(p, 8, 0.14F * (float) (1 - d / R) + 0.06F); Vec3 out = p.position().subtract(c).normalize(); p.push(out.x * 1.2, 0.6, out.z * 1.2); p.hurtMarked = true; }
            }
        });
        // the shards
        int shards = phase() == 3 ? 10 : 7;
        for (int i = 0; i < shards; i++) {
            double a = random.nextDouble() * Math.PI * 2, r = R + 2 + random.nextDouble() * 9;
            Vec3 s = floorAt(l, c.add(Math.cos(a) * r, 0, Math.sin(a) * r));
            int land = w + 14 + i * 3;
            later(w + 2, () -> FxNet.runes(l, FxNet.newId(), s.add(0, 0.06, 0), 2F, WARN, land - w - 2, 3F));
            later(land, () -> {
                FxNet.beam(l, c.add(0, 2, 0), s.add(0, 0.3, 0), BRIGHT, 0.14F, 5);
                FxNet.shockwave(l, s.add(0, 0.1, 0), 2.4F, CYAN, 8);
                Fx.sound(l, s, BossSounds.t(BossSounds.Theme.RIFT, SoundEvents.AMETHYST_BLOCK_BREAK), 1.4F, 1.2F);
                for (ServerPlayer p : arenaPlayers(l)) if (horiz(p.position(), s) < 2) hurtPlayer(p, 4, 0.06F);
            });
        }
        finish(w + 14 + shards * 3 + 8);
    }

    /** Tesseract Cage: a cube of folded space draws itself around the target; step out before it closes or be shut
     *  in it. Inside, the cube shrinks until it crushes, unless someone hurts her enough to break it. */
    private void cage(ServerLevel l, LivingEntity target) {
        int w = w(ATK_CAGE);
        Vec3 c = floorAt(l, target.position());
        final int HOLD = 50;
        FxNet.cube(l, FxNet.newId(), c.add(0, 1.2, 0), 1.6F, WARN, w, -1);
        FxNet.runes(l, FxNet.newId(), c.add(0, 0.06, 0), 1.8F, WARN, w, 5F);
        for (int i = 0; i < 4; i++) later(i * (w / 4), () -> Fx.sound(l, c, BossSounds.t(BossSounds.Theme.RIFT, SoundEvents.AMETHYST_CLUSTER_PLACE), 1.6F, 1.2F + 0.1F * (tickCount % 4)));
        later(w, () -> {
            boolean any = false;
            for (ServerPlayer p : arenaPlayers(l)) {
                if (p.isCreative() || horiz(p.position(), c) > 1.6 || Math.abs(p.getY() - c.y) > 2.5) continue;
                caged.put(p.getUUID(), new Caged(c, tickCount + HOLD));
                FxNet.flash(p, SPACE, 0.3F, 8);
                any = true;
            }
            if (!any) { Fx.sound(l, c, BossSounds.t(BossSounds.Theme.RIFT, SoundEvents.GLASS_BREAK), 1.4F, 1.4F); return; }
            FxNet.cube(l, FxNet.newId(), c.add(0, 1.2, 0), 1.6F, SPACE, HOLD, -1);
            Fx.sound(l, c, BossSounds.t(BossSounds.Theme.RIFT, SoundEvents.BEACON_ACTIVATE), 2F, 1.8F);
            channel = ATK_CAGE;
            channelDamage = 0;
            channelNeed = getMaxHealth() * 0.025F;
        });
        later(w + HOLD, () -> {
            if (channel != ATK_CAGE) return;
            channel = 0;
            FxNet.flare(l, c.add(0, 1.2, 0), 2.6F, BRIGHT, 10);
            Fx.sound(l, c, BossSounds.t(BossSounds.Theme.RIFT, SoundEvents.GLASS_BREAK), 2F, 0.5F);
            Fx.sound(l, c, BossSounds.t(BossSounds.Theme.RIFT, SoundEvents.WARDEN_SONIC_BOOM), 1.2F, 1.8F);
            for (UUID id : new ArrayList<>(caged.keySet())) {
                ServerPlayer p = l.getServer().getPlayerList().getPlayer(id);
                if (p != null && p.isAlive()) hurtPlayer(p, 6, 0.16F);
            }
            caged.clear();
        });
        finish(w + HOLD + 6);
    }

    /** Void Pull: a hole of night opens in her chest and drags everyone toward her; then its event horizon bursts.
     *  Run against the pull. */
    private void voidPull(ServerLevel l) {
        int w = w(ATK_VOID);
        final int PULL = 40;
        final double R = 6;
        Vec3 c = position().add(0, 1.4, 0);
        int oid = FxNet.newId();
        FxNet.orb(l, oid, c, 0.8F, VOIDC, w + PULL + 4, getId(), new Vec3(0, 1.4, 0));
        FxNet.runes(l, FxNet.newId(), floorAt(l, c).add(0, 0.06, 0), (float) R, WARN, w + PULL, -4F);
        Fx.sound(l, c, BossSounds.t(BossSounds.Theme.RIFT, SoundEvents.PORTAL_TRIGGER), 2F, 0.5F);
        for (int t = w; t < w + PULL; t += 2) {
            final int tt = t;
            later(t, () -> {
                Vec3 h = position().add(0, 1.4, 0);
                double k = 0.06 + 0.10 * (tt - w) / (double) PULL;
                for (ServerPlayer p : arenaPlayers(l)) {
                    if (p.isCreative()) continue;
                    Vec3 to = h.subtract(p.position());
                    double d = Math.max(1, Math.sqrt(to.x * to.x + to.z * to.z));
                    p.push(to.x / d * k, 0, to.z / d * k);
                    p.hurtMarked = true;
                }
                if (tt % 4 == 0) for (int i = 0; i < 8; i++) {
                    double a = random.nextDouble() * Math.PI * 2, r = 4 + random.nextDouble() * 8;
                    Vec3 s = h.add(Math.cos(a) * r, random.nextDouble() * 2 - 1, Math.sin(a) * r);
                    l.sendParticles(ParticleTypes.REVERSE_PORTAL, s.x, s.y, s.z, 0, (h.x - s.x) * 0.08, (h.y - s.y) * 0.08, (h.z - s.z) * 0.08, 1);
                }
                if (tt % 10 == 0) Fx.sound(l, h, BossSounds.t(BossSounds.Theme.RIFT, SoundEvents.PORTAL_AMBIENT), 1.6F, 0.5F);
            });
        }
        later(w + PULL, () -> {
            Vec3 h = position();
            FxNet.shockwave(l, floorAt(l, h).add(0, 0.1, 0), (float) R, VOIDC, 14);
            FxNet.flare(l, h.add(0, 1.4, 0), 4F, BRIGHT, 10);
            FxNet.shake(l, h, 20, 0.8F, 10);
            Fx.sound(l, h, BossSounds.t(BossSounds.Theme.RIFT, SoundEvents.WARDEN_SONIC_BOOM), 2F, 0.9F);
            for (ServerPlayer p : arenaPlayers(l)) if (horiz(p.position(), h) < R) { hurtPlayer(p, 8, 0.12F); Vec3 out = p.position().subtract(h).normalize(); p.push(out.x * 1.4, 0.5, out.z * 1.4); p.hurtMarked = true; }
        });
        finish(w + PULL + 10);
    }

    /** Collapse (last phase): the arena splits into four quarters; three are marked and fall into the void, one is
     *  left. Three times, the safe quarter moving and the warning shorter each time. */
    private void collapse(ServerLevel l) {
        Vec3 c = Vec3.atBottomCenterOf(center);
        int t = 0;
        int safe = random.nextInt(4);
        for (int round = 0; round < 3; round++) {
            final int s = (safe + round * (1 + random.nextInt(3))) % 4;
            final int tell = round == 0 ? w(ATK_COLLAPSE) : round == 1 ? 22 : 16;
            final int start = t;
            later(start, () -> {
                for (int q = 0; q < 4; q++) {
                    double mid = q * Math.PI / 2 + Math.PI / 4;
                    for (double r = 4; r < ARENA_RADIUS - 1; r += 5)
                        FxNet.runes(l, FxNet.newId(), floorAt(l, c.add(Math.cos(mid) * r, 0, Math.sin(mid) * r)).add(0, 0.06, 0), 2.6F, q == s ? SPACE : WARN, tell, q == s ? 0.5F : 3F);
                }
                for (int k = 0; k < 4; k++) {                               // the cracks along the axes
                    double a = k * Math.PI / 2;
                    FxNet.beam(l, c.add(0, 0.08, 0), c.add(Math.cos(a) * ARENA_RADIUS, 0.08, Math.sin(a) * ARENA_RADIUS), CYAN, 0.1F, tell);
                }
                Fx.sound(l, c, BossSounds.t(BossSounds.Theme.RIFT, SoundEvents.END_PORTAL_FRAME_FILL), 2F, 0.5F + 0.2F * s);
            });
            later(start + tell, () -> {
                FxNet.shake(l, c, 40, 1.0F, 12);
                Fx.sound(l, c, BossSounds.t(BossSounds.Theme.RIFT, SoundEvents.GENERIC_EXPLODE), 2.5F, 0.6F);
                Fx.sound(l, c, BossSounds.t(BossSounds.Theme.RIFT, SoundEvents.WARDEN_SONIC_BOOM), 1.6F, 0.8F);
                for (int q = 0; q < 4; q++) {
                    if (q == s) continue;
                    double mid = q * Math.PI / 2 + Math.PI / 4;
                    for (double r = 4; r < ARENA_RADIUS - 1; r += 5)
                        FxNet.pillar(l, FxNet.newId(), floorAt(l, c.add(Math.cos(mid) * r, 0, Math.sin(mid) * r)), 2.4F, 7, VOIDC, 10);
                }
                for (ServerPlayer p : arenaPlayers(l)) {
                    Vec3 rel = p.position().subtract(c);
                    int q = quarter(rel.x, rel.z);
                    if (q != s && horiz(p.position(), c) > 1.5) { hurtPlayer(p, 7, 0.12F); p.push(0, 0.9, 0); p.hurtMarked = true; }
                }
            });
            t += tell + 10;
        }
        finish(t + 4);
    }

    /** Quarter 0..3 of a point around the centre, matching the marks (0 = +x+z, then clockwise in angle). */
    private static int quarter(double x, double z) {
        double a = Math.atan2(z, x);
        if (a < 0) a += Math.PI * 2;
        return Math.min(3, (int) (a / (Math.PI / 2)));
    }

    /** Singularity (once, at 10%): she rises over the middle of the arena and becomes a hole in the world. Everyone is
     *  thrown to the edge; a sphere of night grows toward them, hurting whoever it covers. Hurt her enough and it
     *  collapses; if it reaches the wall, it bursts. */
    private void singularity(ServerLevel l, List<ServerPlayer> inside) {
        int w = w(ATK_LAST);
        Vec3 c = Vec3.atBottomCenterOf(center);
        Vec3 top = c.add(0, 5, 0);
        later(0, () -> { teleportTo(top.x, top.y, top.z); FxNet.flashAround(l, c, 40, VOIDC, 0.35F, w + SINGULARITY); });
        FxNet.orb(l, FxNet.newId(), top.add(0, 1.4, 0), 1.2F, VOIDC, w + SINGULARITY, getId(), new Vec3(0, 1.4, 0));
        for (int i = 0; i < 6; i++) later(i * (w / 6), () -> Fx.sound(l, c, BossSounds.t(BossSounds.Theme.RIFT, SoundEvents.PORTAL_TRIGGER), 2F, 0.4F + 0.05F * (tickCount % 6)));
        later(w, () -> {
            Fx.sound(l, c, BossSounds.t(BossSounds.Theme.RIFT, SoundEvents.END_PORTAL_SPAWN), 3F, 0.4F);
            int i = 0;
            for (ServerPlayer p : arenaPlayers(l)) {
                if (p.isCreative()) continue;
                double a = i++ * Math.PI * 2 / Math.max(1, inside.size()) + random.nextDouble() * 0.4;
                Vec3 edge = safeEdge(l, c, a, p.getY());
                if (edge == null) continue;   // nowhere solid to stand: leave them where they are
                FxNet.beam(l, p.position().add(0, 1, 0), edge.add(0, 1, 0), SPACE, 0.12F, 10);
                p.teleportTo(edge.x, edge.y, edge.z);
                FxNet.flash(p, VOIDC, 0.4F, 10);
            }
            channel = ATK_LAST;
            channelDamage = 0;
            channelNeed = getMaxHealth() * 0.05F;
        });
        for (int t = 0; t <= SINGULARITY; t += 5) {
            final int tt = t;
            later(w + t, () -> {
                if (channel != ATK_LAST) return;
                float r = 2 + (float) (ARENA_RADIUS - 4) * tt / SINGULARITY;
                FxNet.dome(l, FxNet.newId(), c, r, VOIDC, 6);
                if (tt % 10 == 0) {
                    Fx.sound(l, c, BossSounds.t(BossSounds.Theme.RIFT, SoundEvents.PORTAL_AMBIENT), 2F, 0.4F + 0.3F * tt / SINGULARITY);
                    for (ServerPlayer p : arenaPlayers(l)) if (p.position().distanceTo(c) < r) hurtPlayer(p, 2, 0.04F);
                }
            });
        }
        later(w + SINGULARITY + 2, () -> {
            if (channel != ATK_LAST) return;
            channel = 0;
            FxNet.flare(l, top.add(0, 1.4, 0), 8F, BRIGHT, 20);
            FxNet.shockwave(l, c.add(0, 0.1, 0), (float) ARENA_RADIUS, SPACE, 26);
            FxNet.shake(l, c, 48, 1.4F, 24);
            Fx.sound(l, c, BossSounds.t(BossSounds.Theme.RIFT, SoundEvents.GENERIC_EXPLODE), 3F, 0.4F);
            Fx.sound(l, c, BossSounds.t(BossSounds.Theme.RIFT, SoundEvents.WARDEN_SONIC_BOOM), 3F, 0.5F);
            for (ServerPlayer p : arenaPlayers(l)) hurtPlayer(p, 8, 0.28F);
        });
        finish(w + SINGULARITY + 10);
    }

    // ------------------------------------------------------------------ the cage

    private void tickCaged(ServerLevel l) {
        if (caged.isEmpty()) return;
        var blue = new DustParticleOptions(new Vector3f(0.4F, 0.7F, 1F), 1.0F);
        caged.entrySet().removeIf(en -> {
            ServerPlayer p = l.getServer().getPlayerList().getPlayer(en.getKey());
            if (p == null || !p.isAlive() || tickCount > en.getValue().until || isDeadOrDying() || channel != ATK_CAGE) return true;
            Vec3 c = en.getValue().c;
            if (horiz(p.position(), c) > 1.2 || Math.abs(p.getY() - c.y) > 2) { p.teleportTo(c.x, c.y, c.z); p.setDeltaMovement(Vec3.ZERO); p.hurtMarked = true; }
            if (tickCount % 3 == 0) l.sendParticles(blue, c.x, c.y + 1.2, c.z, 4, 0.9, 0.9, 0.9, 0);
            return false;
        });
    }

    // ------------------------------------------------------------------ damage

    private void hurtPlayer(ServerPlayer p, float base, float pct) {
        GuardianDamage.hit(this, p, base, pct);
    }

    @Override
    public boolean hurt(DamageSource src, float amount) {
        if (level().isClientSide) return super.hurt(src, amount);
        if (src.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) return super.hurt(src, amount);
        if (!started || frozen() > 0 || hidden() || arriving) return false;
        if (src.getEntity() == this || (src.getEntity() != null && src.getEntity().getTags().contains(MINION_TAG))) return false;
        float dealt = Math.min(amount, getMaxHealth() * 0.04F);
        boolean ok = super.hurt(src, dealt);
        if (ok && src.getEntity() instanceof ServerPlayer p) damageBy.merge(p.getUUID(), dealt, Float::sum);
        if (ok && channel != 0 && level() instanceof ServerLevel l) {
            channelDamage += dealt;
            if (channelDamage >= channelNeed) {
                // the cage or the singularity breaks: the folded space snaps back and she reels, open for a moment
                boolean last = channel == ATK_LAST;
                channel = 0;
                caged.clear();
                pending.clear();
                entityData.set(ATTACK, ATK_NONE);
                cooldown = last ? 70 : 40;
                FxNet.flare(l, position().add(0, 1.6, 0), 3F, WARN, 12);
                Fx.sound(l, position(), BossSounds.t(BossSounds.Theme.RIFT, SoundEvents.GLASS_BREAK), 2F, 0.6F);
                if (last && center != null) { Vec3 c = Vec3.atBottomCenterOf(center); teleportTo(c.x, c.y + 1.2, c.z); FxNet.shockwave(l, c.add(0, 0.1, 0), 8, BRIGHT, 16); }
                say("broken", 70);
            }
        }
        if (ok) checkPhase();
        return ok;
    }

    // ------------------------------------------------------------------ death: the frame breaks, she drifts up and comes apart into stars

    @Override
    public void die(DamageSource cause) {
        super.die(cause);
        pending.clear();
        caged.clear();
        channel = 0;
        setHidden(false);
        entityData.set(ATTACK, ATK_NONE);
        bar.setProgress(0);
        if (level() instanceof ServerLevel l) {
            clearMinions(l);
            say("death", 120);
            Fx.sound(l, position(), BossSounds.t(BossSounds.Theme.RIFT, SoundEvents.END_PORTAL_SPAWN), 2F, 0.6F);
            FxNet.runes(l, FxNet.newId(), floorAt(l, position()).add(0, 0.06, 0), 8, SPACE, DEATH_TICKS, -2F);
        }
    }

    @Override
    protected void tickDeath() {
        ++deathTime;
        setDeltaMovement(0, 0.012, 0);
        move(net.minecraft.world.entity.MoverType.SELF, getDeltaMovement());
        if (level() instanceof ServerLevel l) {
            Vec3 at = position();
            if (deathTime % 4 == 0) {
                Fx.at(l, ParticleTypes.END_ROD, at.add(0, 1.4, 0), 6, 0.8, 0.06);
                Fx.at(l, ParticleTypes.REVERSE_PORTAL, at.add(0, 1.4, 0), 6, 0.6, 0.05);
            }
            if (deathTime % 20 == 0) Fx.sound(l, at, BossSounds.t(BossSounds.Theme.RIFT, SoundEvents.AMETHYST_BLOCK_CHIME), 1.4F, 1.8F - deathTime / (float) DEATH_TICKS);
            if (deathTime == DEATH_TICKS - 10) {
                FxNet.shockwave(l, floorAt(l, at).add(0, 0.1, 0), 12, SPACE, 24);
                FxNet.flare(l, at.add(0, 1.6, 0), 5F, BRIGHT, 16);
                Fx.sound(l, at, BossSounds.t(BossSounds.Theme.RIFT, SoundEvents.AMETHYST_BLOCK_BREAK), 2F, 0.5F);
            }
            if (deathTime >= DEATH_TICKS) {
                dropRewards(l);
                if (carriesStone()) StoneSeats.release(l, StoneSeats.SPACE, at.add(0, 1.4, 0));
                remove(RemovalReason.KILLED);
                bar.removeAllPlayers();
            }
        }
    }

    @Override
    public boolean killedEntity(ServerLevel l, LivingEntity victim) {
        if (victim instanceof Player p) {
            StoneBossLedger.get(l.getServer()).addKill("rift_warden", p.getGameProfile().getName());
            later(10, () -> say(random.nextBoolean() ? "kill1" : "kill2", 80));
        }
        return super.killedEntity(l, victim);
    }

    @Override
    public void remove(RemovalReason reason) {
        if (level() instanceof ServerLevel l && reason.shouldDestroy()) clearMinions(l);
        super.remove(reason);
    }

    private void dropRewards(ServerLevel l) {
        float total = 0;
        for (float f : damageBy.values()) total += f;
        for (Map.Entry<UUID, Float> en : damageBy.entrySet()) {
            if (total > 0 && en.getValue() / total < 0.05F) continue;
            Player p = l.getPlayerByUUID(en.getKey());
            if (p == null) continue;
            give(p, new ItemStack(com.infinitystones.tensura.registry.ModEntities.RIFT_HEART.get()));
            com.infinitystones.tensura.residue.Residues.bossReward(p, com.infinitystones.tensura.skill.Stone.SPACE, !carriesStone());
        }
        BossDiary.drop(l, "rift_warden", position().add(0, 1, 0));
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

    private static double ease(double x) { x = Mth.clamp(x, 0, 1); return x * x * (3 - 2 * x); }

    private static double horiz(Vec3 a, Vec3 b) {
        double dx = a.x - b.x, dz = a.z - b.z;
        return Math.sqrt(dx * dx + dz * dz);
    }

    /** 3D distance from p to the segment a-b. */
    private static double distToSegment3(Vec3 p, Vec3 a, Vec3 b) {
        Vec3 ab = b.subtract(a);
        double len = ab.lengthSqr();
        double t = len < 1e-6 ? 0 : Mth.clamp(p.subtract(a).dot(ab) / len, 0, 1);
        return p.distanceTo(a.add(ab.scale(t)));
    }

    private void later(int ticks, Runnable r) { pending.add(new Pending(tickCount + ticks, r)); }

    private void runPending() {
        if (pending.isEmpty()) return;
        List<Pending> due = new ArrayList<>();
        pending.removeIf(p -> { if (p.at <= tickCount) { due.add(p); return true; } return false; });
        for (Pending p : due) p.run.run();
    }
}
