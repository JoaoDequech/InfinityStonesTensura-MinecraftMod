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
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The Crimson Weaver — the Reality Stone guardian (design: notes/1.2.0/BOSSES-JOIAS.md, Realidade). A dark-elf
 * loremaster of Svartalheim who tried to rewrite his dying realm with the Aether and can no longer tell what is real.
 * He CARRIES the stone (it beats in the cage of his ribs), so the world obeys him: his right arm is liquid Aether
 * that becomes a blade or a hammer, the floor grows spikes or turns to sand, walls of red light sweep the hall,
 * tendrils root you, a tear in reality crosses the room, a wave unwrites your blessings, red rain falls, he melts into
 * the floor and comes up under you, and at the end he unmakes the hall unless four anchors are held. Theatrical,
 * playful, laughing; he will not let the stone go. Every power is telegraphed; health scales with the players in the
 * arena; a single hit never takes more than 4%.
 * Phases: Rehearsal (100-66%) → Rewrite (66-33%, walls, tendrils, the tear) → Unmade (33-0%, everything faster,
 * he melts and resurfaces, one Unmaking at 10%).
 */
public class CrimsonWeaverEntity extends Monster {
    private static final EntityDataAccessor<Integer> PHASE = SynchedEntityData.defineId(CrimsonWeaverEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> ATTACK = SynchedEntityData.defineId(CrimsonWeaverEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> FROZEN = SynchedEntityData.defineId(CrimsonWeaverEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> CARRIES = SynchedEntityData.defineId(CrimsonWeaverEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> HIDDEN = SynchedEntityData.defineId(CrimsonWeaverEntity.class, EntityDataSerializers.BOOLEAN);

    public static final int ATK_NONE = 0, ATK_BLADE = 1, ATK_HAMMER = 2, ATK_SPIKES = 3, ATK_SAND = 4, ATK_WALLS = 5,
            ATK_PETRIFY = 6, ATK_TENDRILS = 7, ATK_TEAR = 8, ATK_UNWRITE = 9, ATK_RAIN = 10, ATK_MELT = 11, ATK_LAST = 12,
            ATK_INTRO = 13, ATK_BREAK = 14;

    /** Wind-up (telegraph) per attack, ticks; the client times its anticipation pose to it. */
    public static int windup(int atk) {
        return switch (atk) {
            case ATK_BLADE -> 14; case ATK_HAMMER -> 20; case ATK_SPIKES -> 22; case ATK_SAND -> 26; case ATK_WALLS -> 24;
            case ATK_PETRIFY -> 18; case ATK_TENDRILS -> 24; case ATK_TEAR -> 26; case ATK_UNWRITE -> 30; case ATK_RAIN -> 20;
            case ATK_MELT -> 16; case ATK_LAST -> 40;
            default -> 20;
        };
    }

    public static final int INTRO_TICKS = 100, BREAK_TICKS = 60, DEATH_TICKS = 140, UNMAKING = 220;
    public static final double ARENA_RADIUS = 24;
    public static final int REALITY = 0xE0203A, BRIGHT = 0xFF8A9A, DEEP = 0x3A0610, GOLD = 0xE8C060, WARN = 0xFFD040;

    private final ServerBossEvent bar = new ServerBossEvent(getDisplayName(), BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.NOTCHED_10);
    @Nullable private BlockPos center;
    private boolean started, lastUsed, arriving;
    private int cooldown = 40, emptyTicks, lastAtk, atkTick, barkAt = -400;
    private float scaledMax = 900;
    private final Map<UUID, Float> damageBy = new HashMap<>();
    private record Pending(int at, Runnable run) {}
    private final List<Pending> pending = new ArrayList<>();
    /** The Unmaking: four anchors at the edge of the hall and how long players have held each. */
    private final List<Vec3> anchors = new ArrayList<>();
    private final int[] held = new int[4];
    private int unmakeEnd;
    private double orbit;

    /** The Weaver speaks: theatrical, mocking, laughing (see BossVoice). */
    private void say(String line, int life) { BossVoice.say(this, "crimson_weaver", line, BRIGHT, BossVoice.STYLE_CALM, life); barkAt = tickCount; }

    public CrimsonWeaverEntity(EntityType<? extends CrimsonWeaverEntity> type, Level level) {
        super(type, level);
        setPersistenceRequired();
        setNoGravity(true);
        xpReward = 440;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 900)
                .add(Attributes.ATTACK_DAMAGE, 11)
                .add(Attributes.MOVEMENT_SPEED, 0.28)
                .add(Attributes.FOLLOW_RANGE, 48)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.ARMOR, 10);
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
    /** Melted into the floor (between a Melt's two ends): not drawn, not hittable. */
    public boolean hidden() { return entityData.get(HIDDEN); }
    private void setHidden(boolean v) { entityData.set(HIDDEN, v); }
    /** The rite is still weaving him out of the floor: he does nothing until it lets go. */
    public void setArriving(boolean v) { arriving = v; }
    public int attackAge() { return tickCount - atkTick; }

    // ------------------------------------------------------------------ persistence

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("WeaverPhase", phase());
        tag.putBoolean("WeaverStarted", started);
        tag.putBoolean("WeaverLast", lastUsed);
        tag.putFloat("WeaverMax", scaledMax);
        tag.putBoolean("WeaverStone", carriesStone());
        if (center != null) tag.putLong("WeaverCenter", center.asLong());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        entityData.set(PHASE, Math.max(1, tag.getInt("WeaverPhase")));
        started = tag.getBoolean("WeaverStarted");
        lastUsed = tag.getBoolean("WeaverLast");
        if (tag.contains("WeaverMax")) scaledMax = tag.getFloat("WeaverMax");
        setCarriesStone(tag.getBoolean("WeaverStone"));
        if (tag.contains("WeaverCenter")) center = BlockPos.of(tag.getLong("WeaverCenter"));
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
        if (isDeadOrDying()) return;
        if (attack() == ATK_LAST && !anchors.isEmpty()) tickUnmaking(l);
        List<ServerPlayer> inside = arenaPlayers(l);
        // drops of Aether fall off him and hiss on the floor
        if (tickCount % 3 == 0 && !hidden()) l.sendParticles(new DustParticleOptions(new Vector3f(0.9F, 0.1F, 0.18F), 1.1F), getX(), getY() + 0.3, getZ(), 2, 0.5, 0.1, 0.5, 0);
        if (tickCount % 50 == 0) Fx.sound(l, position(), BossSounds.t(BossSounds.Theme.WEAVER, SoundEvents.BREWING_STAND_BREW), 0.7F, 0.6F);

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
            if (attack() != ATK_LAST && attack() != ATK_BLADE && attack() != ATK_MELT) hover(l, position(), 0.05);
            if (target != null && !hidden()) getLookControl().setLookAt(target, 30, 30);
            return;
        }
        if (target == null) return;
        setTarget(target);
        getLookControl().setLookAt(target, 30, 30);
        // he glides on his pool of Aether, closer than the navigator ever came: he wants to see your face
        orbit += (phase() == 3 ? 0.03 : 0.018) * (tickCount / 200 % 2 == 0 ? 1 : -1);
        double want = phase() == 1 ? 5.5 : 5;
        Vec3 spot = target.position().add(Math.cos(orbit) * want, 0, Math.sin(orbit) * want);
        Vec3 c = Vec3.atBottomCenterOf(center);
        if (horiz(spot, c) > ARENA_RADIUS - 3) spot = c.add(spot.subtract(c).normalize().scale(ARENA_RADIUS - 3));
        hover(l, spot, 0.24);

        if (phase() == 3 && !lastUsed && getHealth() <= getMaxHealth() * 0.10F) { lastUsed = true; startAttack(l, ATK_LAST, target, inside); return; }
        if (--cooldown > 0) return;
        startAttack(l, pick(target, inside), target, inside);
    }

    /** Glides toward {@code want}, a hand's width over the floor, with a slow swell. */
    private void hover(ServerLevel l, Vec3 want, double speed) {
        double y = floorY(l, want.x, want.z, getY()) + 0.15 + Math.sin(tickCount * 0.06) * 0.08;
        Vec3 d = new Vec3(want.x, y, want.z).subtract(position());
        double len = d.length();
        setDeltaMovement(len < 0.05 ? Vec3.ZERO : d.scale(Math.min(speed, len * 0.3) / len));
    }

    /** Top of the first solid block under (x, z), looking from a little above {@code from} down 10 blocks. */
    private static double floorY(ServerLevel l, double x, double z, double from) {
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int dy = 2; dy > -10; dy--) {
            m.set(x, from + dy, z);
            if (!l.getBlockState(m).getCollisionShape(l, m).isEmpty() && l.getBlockState(m.above()).getCollisionShape(l, m.above()).isEmpty()) return m.getY() + 1;
        }
        return from;
    }

    private int pick(LivingEntity target, List<ServerPlayer> inside) {
        double d = distanceTo(target);
        List<Integer> o = new ArrayList<>();
        if (d < 6) { o.add(ATK_BLADE); o.add(ATK_BLADE); o.add(ATK_HAMMER); }
        else o.add(ATK_HAMMER);
        o.add(ATK_SPIKES);
        o.add(ATK_SAND);
        o.add(ATK_PETRIFY);
        o.add(ATK_RAIN);
        if (phase() >= 2) { o.add(ATK_WALLS); o.add(ATK_TENDRILS); o.add(ATK_TEAR); o.add(ATK_UNWRITE); }
        if (phase() == 3) { o.add(ATK_MELT); o.add(ATK_MELT); o.add(ATK_SPIKES); }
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
        FxNet.runes(l, FxNet.newId(), at.add(0, 0.05, 0), 9, REALITY, INTRO_TICKS, 1.0F);
        Fx.sound(l, at, BossSounds.t(BossSounds.Theme.WEAVER, SoundEvents.RESPAWN_ANCHOR_CHARGE), 1.6F, 0.6F);
        later(12, () -> say(random.nextBoolean() ? "intro1" : "intro2", 120));
        later(70, () -> {
            FxNet.shockwave(l, at.add(0, 0.1, 0), 16, REALITY, 30);
            FxNet.flare(l, at.add(0, 2.2, 0), 4F, BRIGHT, 16);
            Fx.sound(l, at, BossSounds.t(BossSounds.Theme.WEAVER, SoundEvents.RESPAWN_ANCHOR_SET_SPAWN), 2.5F, 0.6F);
            Fx.sound(l, at, BossSounds.t(BossSounds.Theme.WEAVER, SoundEvents.WITCH_CELEBRATE), 1.2F, 0.7F);
        });
        later(INTRO_TICKS, this::setPause);
    }

    private void resetFight(ServerLevel l) {
        started = false;
        emptyTicks = 0;
        pending.clear();
        anchors.clear();
        damageBy.clear();
        setHidden(false);
        entityData.set(PHASE, 1);
        entityData.set(ATTACK, ATK_NONE);
        entityData.set(FROZEN, 0);
        lastUsed = false;
        setHealth(getMaxHealth());
        if (center != null) teleportTo(center.getX() + 0.5, center.getY() + 0.15, center.getZ() + 0.5);
    }

    /** Same scaling as the Titan: P = clamp(sqrt(H/20)·sqrt(A/7), 1, 12); health = 900·P·(1 + 0.65·(N−1)). */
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
        anchors.clear();
        setHidden(false);
        entityData.set(ATTACK, ATK_BREAK);
        entityData.set(FROZEN, BREAK_TICKS);
        rescale(arenaPlayers(l));
        Vec3 at = position();
        later(10, () -> say(want == 2 ? "phase2" : "phase3", 100));
        // the mask splits wider, the Aether in his ribs flares; in the last phase the hall goes red
        FxNet.runes(l, FxNet.newId(), at.add(0, 0.05, 0), want == 2 ? 11 : 15, want == 2 ? REALITY : BRIGHT, BREAK_TICKS, want == 2 ? 2F : -3F);
        FxNet.pillar(l, FxNet.newId(), at, 1.6F, 12F, REALITY, BREAK_TICKS);
        for (int k = 0; k < 5; k++) { final float pitch = 0.5F + k * 0.12F; later(k * 7, () -> Fx.sound(l, at, BossSounds.t(BossSounds.Theme.WEAVER, SoundEvents.WITCH_CELEBRATE), 1.4F, pitch)); }
        later(40, () -> {
            FxNet.shockwave(l, at.add(0, 0.1, 0), 18, REALITY, 30);
            FxNet.flare(l, at.add(0, 2.2, 0), 5F, BRIGHT, 20);
            FxNet.shake(l, at, 40, 0.8F, 20);
            if (want == 3) FxNet.flashAround(l, at, 40, REALITY, 0.35F, 30);
            Fx.sound(l, at, BossSounds.t(BossSounds.Theme.WEAVER, SoundEvents.RESPAWN_ANCHOR_DEPLETE), 2F, 0.6F);
            Fx.sound(l, at, BossSounds.t(BossSounds.Theme.WEAVER, SoundEvents.GENERIC_EXPLODE), 1.2F, 0.6F);
        });
        later(BREAK_TICKS, this::setPause);
    }

    // ------------------------------------------------------------------ attacks

    private void startAttack(ServerLevel l, int atk, LivingEntity target, List<ServerPlayer> inside) {
        lastAtk = atk;
        atkTick = tickCount;
        entityData.set(ATTACK, atk);
        String bark = switch (atk) {
            case ATK_BLADE -> "blade"; case ATK_HAMMER -> "hammer"; case ATK_SPIKES -> "spikes"; case ATK_SAND -> "sand";
            case ATK_WALLS -> "walls"; case ATK_PETRIFY -> "petrify"; case ATK_TENDRILS -> "tendrils"; case ATK_TEAR -> "tear";
            case ATK_UNWRITE -> "unwrite"; case ATK_RAIN -> "rain"; case ATK_MELT -> "melt"; case ATK_LAST -> "last"; default -> null; };
        if (bark != null && (atk == ATK_LAST || atk == ATK_UNWRITE || atk == ATK_TEAR || (tickCount - barkAt > 140 && random.nextFloat() < 0.6F))) say(bark, 70);
        else if (tickCount - barkAt > 420 && random.nextFloat() < 0.45F) say("taunt" + (1 + random.nextInt(4)), 90);
        switch (atk) {
            case ATK_BLADE -> blade(l, target);
            case ATK_HAMMER -> hammer(l, target);
            case ATK_SPIKES -> spikes(l, inside);
            case ATK_SAND -> sand(l, inside);
            case ATK_WALLS -> walls(l);
            case ATK_PETRIFY -> petrify(l, target);
            case ATK_TENDRILS -> tendrils(l, inside);
            case ATK_TEAR -> tear(l, target);
            case ATK_UNWRITE -> unwrite(l);
            case ATK_RAIN -> rain(l, inside);
            case ATK_MELT -> melt(l, target);
            case ATK_LAST -> unmaking(l);
            default -> { }
        }
    }

    /** Lab test harness only (/infinity_dev_boss, -Dinfinity.dev): interrupts whatever he does and forces one attack. */
    public boolean devAttack(int atk) {
        if (!(level() instanceof ServerLevel l) || !started || frozen() > 0) return false;
        pending.clear();
        anchors.clear();
        setHidden(false);
        entityData.set(ATTACK, ATK_NONE);
        List<ServerPlayer> inside = arenaPlayers(l);
        LivingEntity target = nearest(inside);
        if (target == null) return false;
        startAttack(l, atk, target, inside);
        return true;
    }

    private void finish(int at) {
        later(at, () -> { entityData.set(ATTACK, ATK_NONE); setHidden(false); setPause(); });
    }

    private Vec3 fwd() { return Vec3.directionFromRotation(0, getYRot()); }
    private Vec3 floorAt(ServerLevel l, Vec3 p) { return new Vec3(p.x, floorY(l, p.x, p.z, p.y), p.z); }
    private static DustParticleOptions red(float s) { return new DustParticleOptions(new Vector3f(0.88F, 0.12F, 0.22F), s); }

    /** Blade: the arm runs into a long blade; he lunges and sweeps a wide arc in front of him, then a back-cut. */
    private void blade(ServerLevel l, LivingEntity target) {
        int w = w(ATK_BLADE);
        Fx.sound(l, position(), BossSounds.t(BossSounds.Theme.WEAVER, SoundEvents.BUCKET_FILL_LAVA), 1.4F, 1.4F);
        later(0, () -> {
            for (int j = -3; j <= 3; j++) {
                double a = Math.toRadians(getYRot() + 90 + j * 22);
                Vec3 p = position().add(Math.cos(a) * 4.5, 0.05, Math.sin(a) * 4.5);
                l.sendParticles(red(1.4F), p.x, p.y, p.z, 4, 0.2, 0, 0.2, 0);
            }
        });
        later(w - 4, () -> { Vec3 d = target.position().subtract(position()); d = new Vec3(d.x, 0, d.z); if (d.length() > 2.5) setDeltaMovement(d.normalize().scale(0.9)); });
        for (int cut = 0; cut < 2; cut++) {
            final int c = cut;
            later(w + cut * 12, () -> {
                setDeltaMovement(Vec3.ZERO);
                Vec3 f = fwd();
                Fx.sound(l, position(), BossSounds.t(BossSounds.Theme.WEAVER, SoundEvents.PLAYER_ATTACK_SWEEP), 2F, c == 0 ? 0.6F : 0.8F);
                FxNet.shockwave(l, position().add(f.scale(2)).add(0, 0.2, 0), 4.5F, REALITY, 8);
                for (ServerPlayer p : arenaPlayers(l)) {
                    Vec3 to = p.position().subtract(position());
                    double dist = Math.sqrt(to.x * to.x + to.z * to.z);
                    double dot = dist < 0.01 ? 1 : (to.x * f.x + to.z * f.z) / dist;
                    if (dist < 5.5 && dot > (c == 0 ? -0.1 : 0.3)) {
                        hurtPlayer(p, 8, 0.06F);
                        p.push(to.x / Math.max(dist, 0.5) * 0.9, 0.35, to.z / Math.max(dist, 0.5) * 0.9);
                        p.hurtMarked = true;
                    }
                }
            });
        }
        finish(w + 30);
    }

    /** Hammer: the arm swells into a hammer, raised high, brought down: a line of cracks races forward from the blow. */
    private void hammer(ServerLevel l, LivingEntity target) {
        int w = w(ATK_HAMMER);
        Vec3 dir0 = target.position().subtract(position());
        Vec3 dir = new Vec3(dir0.x, 0, dir0.z).normalize();
        Vec3 start = floorAt(l, position());
        for (int i = 1; i <= 14; i++) {                                   // the telegraph: the line glows on the floor
            Vec3 p = start.add(dir.scale(i * 1.2));
            l.sendParticles(red(1.6F), p.x, p.y + 0.05, p.z, 3, 0.25, 0, 0.25, 0);
        }
        Fx.sound(l, position(), BossSounds.t(BossSounds.Theme.WEAVER, SoundEvents.ANVIL_PLACE), 0.8F, 0.5F);
        later(w, () -> {
            Fx.sound(l, position(), BossSounds.t(BossSounds.Theme.WEAVER, SoundEvents.GENERIC_EXPLODE), 1.6F, 0.7F);
            FxNet.shockwave(l, start.add(0, 0.1, 0), 5, REALITY, 12);
            FxNet.shake(l, start, 20, 0.7F, 10);
        });
        for (int i = 1; i <= 14; i++) {
            final int k = i;
            later(w + i, () -> {
                Vec3 p = start.add(dir.scale(k * 1.2));
                l.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.RED_NETHER_BRICKS.defaultBlockState()), p.x, p.y + 0.2, p.z, 10, 0.4, 0.3, 0.4, 0.1);
                if (k % 3 == 0) FxNet.pillar(l, FxNet.newId(), p, 0.7F, 2.5F, REALITY, 10);
                for (ServerPlayer pl : arenaPlayers(l))
                    if (horiz(pl.position(), p) < 1.4 && Math.abs(pl.getY() - p.y) < 2) { hurtPlayer(pl, 7, 0.05F); pl.push(0, 0.7, 0); pl.hurtMarked = true; }
            });
        }
        finish(w + 24);
    }

    /** Terraform Spikes: from under him, three lines of red spikes burst out of the floor toward each player in turn. */
    private void spikes(ServerLevel l, List<ServerPlayer> inside) {
        int w = w(ATK_SPIKES);
        Vec3 from = floorAt(l, position());
        int n = 0;
        for (ServerPlayer p : inside) {
            if (n++ >= 4) break;
            Vec3 d0 = p.position().subtract(from);
            for (int line = -1; line <= 1; line++) {
                Vec3 dir = new Vec3(d0.x, 0, d0.z).normalize().yRot(line * 0.28F);
                for (int i = 1; i <= 12; i++) {
                    final int k = i;
                    Vec3 at = from.add(dir.scale(i * 1.4));
                    later(w - 10 + i / 2, () -> l.sendParticles(red(1.2F), at.x, at.y + 0.05, at.z, 2, 0.15, 0, 0.15, 0));
                    later(w + k * 2, () -> {
                        Vec3 a2 = floorAt(l, at.add(0, 1, 0));
                        FxNet.pillar(l, FxNet.newId(), a2, 0.45F, 2.6F, REALITY, 14);
                        l.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.POINTED_DRIPSTONE.defaultBlockState()), a2.x, a2.y + 0.6, a2.z, 6, 0.2, 0.5, 0.2, 0.1);
                        if (k % 4 == 0) Fx.sound(l, a2, BossSounds.t(BossSounds.Theme.WEAVER, SoundEvents.POINTED_DRIPSTONE_LAND), 1.2F, 0.6F);
                        for (ServerPlayer pl : arenaPlayers(l))
                            if (horiz(pl.position(), a2) < 1.0 && Math.abs(pl.getY() - a2.y) < 2.5) { hurtPlayer(pl, 6, 0.05F); pl.push(0, 0.9, 0); pl.hurtMarked = true; }
                    });
                }
            }
        }
        Fx.sound(l, position(), BossSounds.t(BossSounds.Theme.WEAVER, SoundEvents.POINTED_DRIPSTONE_FALL), 2F, 0.5F);
        finish(w + 30);
    }

    /** Matter Swap: under each player a circle of the floor turns to red sand: inside, you sink and slow and burn. */
    private void sand(ServerLevel l, List<ServerPlayer> inside) {
        int w = w(ATK_SAND);
        List<Vec3> spots = new ArrayList<>();
        for (ServerPlayer p : inside) spots.add(floorAt(l, p.position()));
        for (Vec3 s : spots) FxNet.runes(l, FxNet.newId(), s.add(0, 0.05, 0), 3.2F, REALITY, w + 50, 1.5F);
        Fx.sound(l, position(), BossSounds.t(BossSounds.Theme.WEAVER, SoundEvents.SAND_BREAK), 2F, 0.5F);
        for (int t = 0; t < 50; t += 5) {
            final int tt = t;
            later(w + t, () -> {
                for (Vec3 s : spots) {
                    l.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.RED_SAND.defaultBlockState()), s.x, s.y + 0.2, s.z, 14, 1.6, 0.1, 1.6, 0.05);
                    if (tt % 15 == 0) Fx.sound(l, s, BossSounds.t(BossSounds.Theme.WEAVER, SoundEvents.SAND_FALL), 1.2F, 0.6F);
                    for (ServerPlayer pl : arenaPlayers(l))
                        if (horiz(pl.position(), s) < 3.2 && Math.abs(pl.getY() - s.y) < 2) {
                            pl.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 20, 3, false, false));
                            pl.setDeltaMovement(pl.getDeltaMovement().multiply(0.3, 1, 0.3).add(0, -0.08, 0));
                            pl.hurtMarked = true;
                            if (tt % 10 == 0) hurtPlayer(pl, 2, 0.015F);
                        }
                }
            });
        }
        finish(w + 54);
    }

    /** Red Walls: four walls of light grow out of him like the arms of a cross and sweep half a turn round the hall. */
    private void walls(ServerLevel l) {
        int w = w(ATK_WALLS);
        Vec3 c = floorAt(l, position());
        double base = Math.toRadians(getYRot());
        double dirSpin = random.nextBoolean() ? 1 : -1;
        for (int k = 0; k < 4; k++) {                                     // the telegraph: four thin red lines
            double a = base + k * Math.PI / 2;
            for (int i = 1; i <= 16; i += 2) l.sendParticles(red(1.3F), c.x + Math.cos(a) * i, c.y + 0.05, c.z + Math.sin(a) * i, 2, 0.1, 0, 0.1, 0);
        }
        Fx.sound(l, c, BossSounds.t(BossSounds.Theme.WEAVER, SoundEvents.BEACON_POWER_SELECT), 2F, 0.5F);
        for (int t = 0; t <= 60; t += 2) {
            final int tt = t;
            later(w + t, () -> {
                double spin = dirSpin * Math.PI * (tt / 60.0);
                for (int k = 0; k < 4; k++) {
                    double a = base + k * Math.PI / 2 + spin;
                    Vec3 dir = new Vec3(Math.cos(a), 0, Math.sin(a));
                    for (int i = 2; i <= 18; i += 2) {
                        Vec3 p = c.add(dir.scale(i));
                        if (tt % 4 == 0) l.sendParticles(red(1.8F), p.x, p.y + 0.4 + (i % 4) * 0.4, p.z, 1, 0.05, 0.4, 0.05, 0);
                    }
                    if (tt % 6 == 0) FxNet.beam(l, c.add(dir.scale(1.5)).add(0, 1.2, 0), c.add(dir.scale(18)).add(0, 1.2, 0), REALITY, 1.6F, 6);
                    for (ServerPlayer pl : arenaPlayers(l)) {
                        Vec3 rel = pl.position().subtract(c);
                        double along = rel.x * dir.x + rel.z * dir.z;
                        double side = Math.abs(rel.x * dir.z - rel.z * dir.x);
                        if (along > 1 && along < 18.5 && side < 0.9 && pl.getY() - c.y < 2.2) {
                            hurtPlayer(pl, 5, 0.04F);
                            pl.push(-dir.z * dirSpin * 0.9, 0.3, dir.x * dirSpin * 0.9);
                            pl.hurtMarked = true;
                        }
                    }
                }
                if (tt % 10 == 0) Fx.sound(l, c, BossSounds.t(BossSounds.Theme.WEAVER, SoundEvents.BEACON_AMBIENT), 1.6F, 1.4F);
            });
        }
        finish(w + 66);
    }

    /** Petrify: a grey-red ray from the smiling eye; whoever it touches turns to stone for a moment. */
    private void petrify(ServerLevel l, LivingEntity target) {
        int w = w(ATK_PETRIFY);
        Vec3 eye = position().add(0, 3.6, 0);
        FxNet.flare(l, eye, 1.4F, BRIGHT, w);
        Fx.sound(l, eye, BossSounds.t(BossSounds.Theme.WEAVER, SoundEvents.EVOKER_PREPARE_ATTACK), 1.6F, 0.6F);
        later(w, () -> {
            Vec3 to = target.position().add(0, 1, 0);
            FxNet.beam(l, eye, to, 0xB0A0A0, 0.6F, 12);
            FxNet.beam(l, eye, to, REALITY, 0.25F, 12);
            Fx.sound(l, to, BossSounds.t(BossSounds.Theme.WEAVER, SoundEvents.STONE_PLACE), 2F, 0.5F);
            for (ServerPlayer pl : arenaPlayers(l)) {
                if (distToSegment3(pl.position().add(0, 1, 0), eye, to) > 1.2) continue;
                pl.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 6, false, true));
                pl.addEffect(new MobEffectInstance(MobEffects.DIG_SLOWDOWN, 60, 3, false, true));
                pl.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 60, 1, false, true));
                hurtPlayer(pl, 4, 0.03F);
                for (int k = 0; k < 6; k++) { final int kk = k; later(kk * 10, () -> l.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.STONE.defaultBlockState()), pl.getX(), pl.getY() + 1, pl.getZ(), 12, 0.3, 0.6, 0.3, 0.05)); }
            }
        });
        finish(w + 20);
    }

    /** Aether Tendrils: red circles under everyone; tendrils of Aether burst out, hold you, then drag you to him. */
    private void tendrils(ServerLevel l, List<ServerPlayer> inside) {
        int w = w(ATK_TENDRILS);
        List<ServerPlayer> caught = new ArrayList<>();
        for (ServerPlayer p : inside) FxNet.runes(l, FxNet.newId(), floorAt(l, p.position()).add(0, 0.05, 0), 1.8F, REALITY, w, 3F);
        Fx.sound(l, position(), BossSounds.t(BossSounds.Theme.WEAVER, SoundEvents.SCULK_VEIN_PLACE), 2F, 0.5F);
        later(w, () -> {
            for (ServerPlayer p : arenaPlayers(l)) {
                boolean hit = false;
                for (ServerPlayer q : inside) if (q == p && p.onGround()) hit = true;
                if (!hit) continue;
                caught.add(p);
                FxNet.chain(l, FxNet.newId(), this, floorAt(l, p.position()), p, REALITY, 40);
                p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 9, false, false));
                hurtPlayer(p, 4, 0.03F);
            }
            Fx.sound(l, position(), BossSounds.t(BossSounds.Theme.WEAVER, SoundEvents.SCULK_SHRIEKER_SHRIEK), 1.2F, 1.4F);
        });
        later(w + 36, () -> {
            for (ServerPlayer p : caught) {
                if (!p.isAlive()) continue;
                Vec3 d = position().subtract(p.position());
                p.setDeltaMovement(d.normalize().scale(Math.min(2.2, d.length() * 0.22)).add(0, 0.35, 0));
                p.hurtMarked = true;
                hurtPlayer(p, 4, 0.03F);
            }
            Fx.sound(l, position(), BossSounds.t(BossSounds.Theme.WEAVER, SoundEvents.FISHING_BOBBER_RETRIEVE), 2F, 0.5F);
        });
        finish(w + 48);
    }

    /** Reality Tear: a rip in the air opens at one wall and crosses the hall through where you stood, pulling you in. */
    private void tear(ServerLevel l, LivingEntity target) {
        int w = w(ATK_TEAR);
        Vec3 c = Vec3.atBottomCenterOf(center);
        Vec3 through = target.position();
        Vec3 d0 = through.subtract(position());
        Vec3 dir = new Vec3(d0.x, 0, d0.z).normalize();
        Vec3 side = new Vec3(-dir.z, 0, dir.x);
        Vec3 start = new Vec3(through.x, c.y, through.z).subtract(side.scale(16));
        Vec3 end = new Vec3(through.x, c.y, through.z).add(side.scale(16));
        for (int i = 0; i <= 32; i += 2) { Vec3 p = start.lerp(end, i / 32.0); l.sendParticles(red(1.4F), p.x, p.y + 0.05, p.z, 2, 0.1, 0, 0.1, 0); }
        int id = FxNet.newId();
        Fx.sound(l, start, BossSounds.t(BossSounds.Theme.WEAVER, SoundEvents.PORTAL_TRIGGER), 1.6F, 0.6F);
        for (int t = 0; t <= 60; t += 3) {
            final int tt = t;
            later(w + t, () -> {
                Vec3 p = start.lerp(end, tt / 60.0).add(0, 1.6, 0);
                FxNet.portal(l, id, p, dir, 2.2F, REALITY, 6);
                l.sendParticles(ParticleTypes.REVERSE_PORTAL, p.x, p.y, p.z, 10, 0.3, 1.0, 0.3, 0.05);
                if (tt % 9 == 0) Fx.sound(l, p, BossSounds.t(BossSounds.Theme.WEAVER, SoundEvents.ENDERMAN_TELEPORT), 1.2F, 0.5F);
                for (ServerPlayer pl : arenaPlayers(l)) {
                    double dd = pl.position().add(0, 1, 0).distanceTo(p);
                    if (dd < 5) { Vec3 pull = p.subtract(pl.position()).normalize().scale(0.12); pl.push(pull.x, 0, pull.z); pl.hurtMarked = true; }
                    if (dd < 1.6) hurtPlayer(pl, 5, 0.05F);
                }
            });
        }
        finish(w + 64);
    }

    /** Unwrite: he claps; a red ring rolls out across the floor. Whoever is on the floor when it passes loses every
     *  blessing they carried and is weakened. Jump it. */
    private void unwrite(ServerLevel l) {
        int w = w(ATK_UNWRITE);
        Vec3 c = floorAt(l, position());
        FxNet.runes(l, FxNet.newId(), c.add(0, 0.05, 0), 3, BRIGHT, w, -4F);
        Fx.sound(l, c, BossSounds.t(BossSounds.Theme.WEAVER, SoundEvents.ILLUSIONER_PREPARE_MIRROR), 2F, 0.6F);
        later(w, () -> { FxNet.shockwave(l, c.add(0, 0.15, 0), 22, REALITY, 36); Fx.sound(l, c, BossSounds.t(BossSounds.Theme.WEAVER, SoundEvents.ILLUSIONER_CAST_SPELL), 2.5F, 0.5F); });
        List<UUID> done = new ArrayList<>();
        for (int t = 0; t <= 36; t++) {
            final int tt = t;
            later(w + t, () -> {
                double ring = 22 * (tt / 36.0);
                for (ServerPlayer pl : arenaPlayers(l)) {
                    if (done.contains(pl.getUUID())) continue;
                    double d = horiz(pl.position(), c);
                    if (Math.abs(d - ring) > 0.9) continue;
                    done.add(pl.getUUID());
                    if (!pl.onGround()) continue;                      // jumped over it
                    for (var inst : List.copyOf(pl.getActiveEffects())) if (inst.getEffect().value().isBeneficial()) pl.removeEffect(inst.getEffect());
                    pl.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 120, 1, false, true));
                    pl.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 1, false, true));
                    hurtPlayer(pl, 5, 0.04F);
                    l.sendParticles(ParticleTypes.ENCHANT, pl.getX(), pl.getY() + 1.2, pl.getZ(), 30, 0.4, 0.6, 0.4, 0.4);
                }
            });
        }
        finish(w + 40);
    }

    /** Aether Rain: red drops fall over the hall; each one marks its spot first. */
    private void rain(ServerLevel l, List<ServerPlayer> inside) {
        int w = w(ATK_RAIN);
        Vec3 c = Vec3.atBottomCenterOf(center);
        List<Vec3> marks = new ArrayList<>();
        for (ServerPlayer p : inside) for (int k = 0; k < 4; k++) marks.add(p.position().add(random.nextGaussian() * 2.5, 0, random.nextGaussian() * 2.5));
        for (int k = 0; k < 10; k++) { double a = random.nextDouble() * Math.PI * 2, r = random.nextDouble() * (ARENA_RADIUS - 6); marks.add(c.add(Math.cos(a) * r, 0, Math.sin(a) * r)); }
        Fx.sound(l, position(), BossSounds.t(BossSounds.Theme.WEAVER, SoundEvents.WEATHER_RAIN_ABOVE), 2F, 0.5F);
        for (int i = 0; i < marks.size(); i++) {
            Vec3 m = floorAt(l, marks.get(i).add(0, 2, 0));
            int at = w + i * 3;
            later(at - 14, () -> FxNet.runes(l, FxNet.newId(), m.add(0, 0.05, 0), 1.3F, REALITY, 16, 4F));
            later(at, () -> {
                FxNet.beam(l, m.add(0, 14, 0), m, REALITY, 0.5F, 6);
                FxNet.flare(l, m.add(0, 0.3, 0), 1.6F, BRIGHT, 6);
                l.sendParticles(ParticleTypes.FALLING_LAVA, m.x, m.y + 0.4, m.z, 6, 0.4, 0.1, 0.4, 0);
                Fx.sound(l, m, BossSounds.t(BossSounds.Theme.WEAVER, SoundEvents.LAVA_POP), 1.6F, 0.6F);
                for (ServerPlayer pl : arenaPlayers(l)) if (horiz(pl.position(), m) < 1.6 && Math.abs(pl.getY() - m.y) < 2.5) hurtPlayer(pl, 6, 0.045F);
            });
        }
        finish(w + marks.size() * 3 + 10);
    }

    /** Melt: he pours himself into the floor, a red pool chases you, and he rises out of it under you with an uppercut. */
    private void melt(ServerLevel l, LivingEntity target) {
        int w = w(ATK_MELT);
        Fx.sound(l, position(), BossSounds.t(BossSounds.Theme.WEAVER, SoundEvents.BUCKET_EMPTY_LAVA), 2F, 0.6F);
        later(w, () -> { setHidden(true); FxNet.shockwave(l, floorAt(l, position()).add(0, 0.1, 0), 3, REALITY, 10); });
        int id = FxNet.newId();
        for (int t = 0; t < 30; t += 3) {
            final int tt = t;
            later(w + 4 + t, () -> {
                Vec3 p = floorAt(l, position().lerp(target.position(), Math.min(1, (tt + 3) / 24.0)));
                teleportTo(p.x, p.y + 0.15, p.z);
                FxNet.runes(l, id, p.add(0, 0.05, 0), 1.6F, REALITY, 6, 6F);
                l.sendParticles(red(1.6F), p.x, p.y + 0.1, p.z, 10, 0.6, 0, 0.6, 0);
                if (tt % 6 == 0) Fx.sound(l, p, BossSounds.t(BossSounds.Theme.WEAVER, SoundEvents.LAVA_AMBIENT), 1.4F, 0.6F);
            });
        }
        later(w + 38, () -> {
            setHidden(false);
            Vec3 p = position();
            FxNet.pillar(l, FxNet.newId(), p, 1.4F, 5F, REALITY, 12);
            FxNet.flare(l, p.add(0, 1.5, 0), 3F, BRIGHT, 10);
            Fx.sound(l, p, BossSounds.t(BossSounds.Theme.WEAVER, SoundEvents.GENERIC_EXPLODE), 1.4F, 0.9F);
            for (ServerPlayer pl : arenaPlayers(l)) if (horiz(pl.position(), p) < 2.6) { hurtPlayer(pl, 9, 0.07F); pl.push(0, 1.1, 0); pl.hurtMarked = true; }
        });
        finish(w + 50);
    }

    /** The Unmaking (10%, once): he rises in the middle and starts to unmake the hall. Four anchors light at its edge;
     *  each must be held by a player standing in it until it fades. Hold all four before he is done, or the hall
     *  comes undone around everyone in it. */
    private void unmaking(ServerLevel l) {
        Vec3 c = Vec3.atBottomCenterOf(center);
        teleportTo(c.x, c.y + 0.15, c.z);
        anchors.clear();
        for (int k = 0; k < 4; k++) {
            double a = k * Math.PI / 2 + Math.PI / 4;
            anchors.add(floorAt(l, c.add(Math.cos(a) * 13, 1, Math.sin(a) * 13)));
            held[k] = 0;
        }
        unmakeEnd = tickCount + UNMAKING;
        FxNet.flashAround(l, c, 40, REALITY, 0.3F, 20);
        Fx.sound(l, c, BossSounds.t(BossSounds.Theme.WEAVER, SoundEvents.WITHER_SPAWN), 1.2F, 0.6F);
        for (int k = 0; k < 4; k++) FxNet.pillar(l, FxNet.newId(), anchors.get(k), 1.6F, 10F, WARN, UNMAKING);
        later(UNMAKING + 1, () -> { });                                   // keeps the attack open while the anchors tick
    }

    private void tickUnmaking(ServerLevel l) {
        Vec3 c = Vec3.atBottomCenterOf(center);
        boolean all = true;
        for (int k = 0; k < 4; k++) {
            Vec3 a = anchors.get(k);
            if (held[k] < 40) {
                all = false;
                boolean someone = false;
                for (ServerPlayer p : arenaPlayers(l)) if (horiz(p.position(), a) < 2.0) someone = true;
                if (someone) {
                    held[k]++;
                    if (held[k] % 8 == 0) Fx.sound(l, a, BossSounds.t(BossSounds.Theme.WEAVER, SoundEvents.AMETHYST_BLOCK_CHIME), 1.6F, 0.6F + held[k] / 40F);
                    if (held[k] == 40) { FxNet.flare(l, a.add(0, 1, 0), 4F, GOLD, 16); Fx.sound(l, a, BossSounds.t(BossSounds.Theme.WEAVER, SoundEvents.BEACON_DEACTIVATE), 2F, 1.2F); }
                }
                if (tickCount % 4 == 0) l.sendParticles(new DustParticleOptions(new Vector3f(1F, 0.82F, 0.25F), 1.4F), a.x, a.y + 0.1, a.z, 6, 1.4, 0.05, 1.4, 0);
            }
        }
        if (tickCount % 10 == 0) FxNet.runes(l, FxNet.newId(), c.add(0, 0.05, 0), 2 + 14 * (1 - (unmakeEnd - tickCount) / (float) UNMAKING), REALITY, 12, 3F);
        if (all) {
            // every anchor held: the unmaking snaps back on him and he reels, open
            anchors.clear();
            pending.clear();
            entityData.set(ATTACK, ATK_NONE);
            cooldown = 70;
            FxNet.flare(l, position().add(0, 2, 0), 4F, GOLD, 14);
            FxNet.shockwave(l, c.add(0, 0.1, 0), 10, GOLD, 16);
            Fx.sound(l, position(), BossSounds.t(BossSounds.Theme.WEAVER, SoundEvents.GLASS_BREAK), 2F, 0.5F);
            say("broken", 70);
            return;
        }
        if (tickCount >= unmakeEnd) {
            anchors.clear();
            pending.clear();
            entityData.set(ATTACK, ATK_NONE);
            cooldown = 50;
            FxNet.flashAround(l, c, 40, 0xFFFFFF, 0.8F, 14);
            FxNet.shockwave(l, c.add(0, 0.1, 0), 26, REALITY, 24);
            FxNet.shake(l, c, 40, 1.6F, 24);
            Fx.sound(l, c, BossSounds.t(BossSounds.Theme.WEAVER, SoundEvents.GENERIC_EXPLODE), 3F, 0.5F);
            for (ServerPlayer p : arenaPlayers(l)) hurtPlayer(p, 10, 0.4F);
        }
    }

    // ------------------------------------------------------------------ damage

    private void hurtPlayer(ServerPlayer p, float base, float pct) {
        GuardianDamage.hit(this, p, base, pct);
    }

    @Override
    public boolean hurt(DamageSource src, float amount) {
        if (level().isClientSide) return super.hurt(src, amount);
        if (src.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) return super.hurt(src, amount);
        if (!started || frozen() > 0 || hidden() || arriving || (attack() == ATK_LAST && !anchors.isEmpty())) return false;
        if (src.getEntity() == this) return false;
        float dealt = Math.min(amount, getMaxHealth() * 0.04F);
        boolean ok = super.hurt(src, dealt);
        if (ok && src.getEntity() instanceof ServerPlayer p) damageBy.merge(p.getUUID(), dealt, Float::sum);
        if (ok) checkPhase();
        return ok;
    }

    // ------------------------------------------------------------------ death: the mask falls apart and he pours away

    @Override
    public void die(DamageSource cause) {
        super.die(cause);
        pending.clear();
        anchors.clear();
        setHidden(false);
        entityData.set(ATTACK, ATK_NONE);
        bar.setProgress(0);
        if (level() instanceof ServerLevel l) {
            say("death", 120);
            Fx.sound(l, position(), BossSounds.t(BossSounds.Theme.WEAVER, SoundEvents.RESPAWN_ANCHOR_DEPLETE), 2F, 0.5F);
            FxNet.runes(l, FxNet.newId(), floorAt(l, position()).add(0, 0.06, 0), 8, REALITY, DEATH_TICKS, -2F);
        }
    }

    @Override
    protected void tickDeath() {
        ++deathTime;
        setDeltaMovement(0, -0.008, 0);                                   // he sinks into his own pool
        move(net.minecraft.world.entity.MoverType.SELF, getDeltaMovement());
        if (level() instanceof ServerLevel l) {
            Vec3 at = position();
            if (deathTime % 4 == 0) {
                l.sendParticles(red(1.6F), at.x, at.y + 1.5, at.z, 8, 0.6, 1.0, 0.6, 0);
                l.sendParticles(ParticleTypes.DRIPPING_LAVA, at.x, at.y + 2.4, at.z, 4, 0.5, 0.6, 0.5, 0);
            }
            if (deathTime % 20 == 0) Fx.sound(l, at, BossSounds.t(BossSounds.Theme.WEAVER, SoundEvents.LAVA_EXTINGUISH), 1.4F, 0.6F + deathTime / (float) DEATH_TICKS);
            if (deathTime == DEATH_TICKS - 10) {
                FxNet.shockwave(l, floorAt(l, at).add(0, 0.1, 0), 12, REALITY, 24);
                FxNet.flare(l, at.add(0, 2, 0), 5F, BRIGHT, 16);
                Fx.sound(l, at, BossSounds.t(BossSounds.Theme.WEAVER, SoundEvents.GLASS_BREAK), 2F, 0.4F);
            }
            if (deathTime >= DEATH_TICKS) {
                dropRewards(l);
                if (carriesStone()) StoneSeats.release(l, StoneSeats.REALITY, at.add(0, 1.6, 0));
                remove(RemovalReason.KILLED);
                bar.removeAllPlayers();
            }
        }
    }

    @Override
    public boolean killedEntity(ServerLevel l, LivingEntity victim) {
        if (victim instanceof Player p) {
            StoneBossLedger.get(l.getServer()).addKill("crimson_weaver", p.getGameProfile().getName());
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
            give(p, new ItemStack(com.infinitystones.tensura.registry.ModEntities.WEAVER_SPOOL.get()));
            com.infinitystones.tensura.residue.Residues.bossReward(p, com.infinitystones.tensura.skill.Stone.REALITY, !carriesStone());
        }
        BossDiary.drop(l, "crimson_weaver", position().add(0, 1, 0));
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
