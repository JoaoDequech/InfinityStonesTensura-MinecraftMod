package com.infinitystones.tensura.entity.boss;

import com.infinitystones.tensura.registry.ModEntities;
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
import net.minecraft.sounds.SoundEvent;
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
 * The Whispering Oracle — the Mind Stone guardian (design: notes/1.2.0/BOSSES-JOIAS.md, Mente). A seer of the End who
 * listened to the scepter's stone until every thought around her was a voice. She CARRIES the stone (the third eye in
 * her mask), so she fights with the mind: lances of thought, copies of herself, whispers from the wrong side, a tint
 * that bends the screen, a hand that turns your head, telegraphs that lie, panic, a sweeping lance, a prison of
 * thought, the spectral hands that lift and slam you, and at the end Ego Death: five of her, one real. Calm, kind,
 * terrifying; she speaks as if she already knows what you will do. Every power is telegraphed (the lying telegraphs
 * flicker); health scales with the players in the arena; a single hit never takes more than 4%.
 * Phases: Listening (100-66%) → Speaking (66-33%, copies, control, prison, lying telegraphs) → Chorus (33-0%,
 * everything faster, she blinks behind you, one Ego Death at 10%).
 */
public class WhisperingOracleEntity extends Monster {
    private static final EntityDataAccessor<Integer> PHASE = SynchedEntityData.defineId(WhisperingOracleEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> ATTACK = SynchedEntityData.defineId(WhisperingOracleEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> FROZEN = SynchedEntityData.defineId(WhisperingOracleEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> CARRIES = SynchedEntityData.defineId(WhisperingOracleEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> HIDDEN = SynchedEntityData.defineId(WhisperingOracleEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> COPY = SynchedEntityData.defineId(WhisperingOracleEntity.class, EntityDataSerializers.BOOLEAN);

    public static final int ATK_NONE = 0, ATK_SPIKE = 1, ATK_COPIES = 2, ATK_WHISPERS = 3, ATK_DISTORT = 4, ATK_CONTROL = 5,
            ATK_LIES = 6, ATK_PANIC = 7, ATK_LANCE = 8, ATK_PRISON = 9, ATK_HURL = 10, ATK_BLINK = 11, ATK_LAST = 12,
            ATK_INTRO = 13, ATK_BREAK = 14;

    /** Wind-up (telegraph) per attack, ticks; the client times its anticipation pose to it. */
    public static int windup(int atk) {
        return switch (atk) {
            case ATK_SPIKE -> 18; case ATK_COPIES -> 20; case ATK_WHISPERS -> 24; case ATK_DISTORT -> 22; case ATK_CONTROL -> 20;
            case ATK_LIES -> 28; case ATK_PANIC -> 20; case ATK_LANCE -> 30; case ATK_PRISON -> 22; case ATK_HURL -> 22;
            case ATK_BLINK -> 12; case ATK_LAST -> 40;
            default -> 20;
        };
    }

    public static final int INTRO_TICKS = 100, BREAK_TICKS = 60, DEATH_TICKS = 140, EGO = 220, COPY_LIFE = 160;
    public static final double ARENA_RADIUS = 24;
    public static final int MIND = 0xFFD040, BRIGHT = 0xFFF0A0, DEEP = 0x2A1A40, VIOLET = 0x8A50D0, PALE = 0xF0F0FF;

    private final ServerBossEvent bar = new ServerBossEvent(getDisplayName(), BossEvent.BossBarColor.YELLOW, BossEvent.BossBarOverlay.NOTCHED_10);
    @Nullable private BlockPos center;
    private boolean started, lastUsed, arriving;
    private int cooldown = 40, emptyTicks, lastAtk, atkTick, barkAt = -400;
    private float scaledMax = 900;
    private final Map<UUID, Float> damageBy = new HashMap<>();
    private record Pending(int at, Runnable run) {}
    private final List<Pending> pending = new ArrayList<>();
    /** Her illusions (False Copies, Ego Death): same body, one hit breaks them. */
    private final List<WhisperingOracleEntity> copies = new ArrayList<>();
    @Nullable private WhisperingOracleEntity owner;
    private int egoEnd;
    private double orbit;

    /** The Oracle speaks: calm, kind, certain (see BossVoice). */
    private void say(String line, int life) { BossVoice.say(this, "whispering_oracle", line, BRIGHT, BossVoice.STYLE_CALM, life); barkAt = tickCount; }

    public WhisperingOracleEntity(EntityType<? extends WhisperingOracleEntity> type, Level level) {
        super(type, level);
        setPersistenceRequired();
        setNoGravity(true);
        xpReward = 440;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 900)
                .add(Attributes.ATTACK_DAMAGE, 10)
                .add(Attributes.MOVEMENT_SPEED, 0.28)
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
        b.define(COPY, false);
    }

    public int phase() { return entityData.get(PHASE); }
    public int attack() { return entityData.get(ATTACK); }
    public int frozen() { return entityData.get(FROZEN); }
    public boolean carriesStone() { return entityData.get(CARRIES); }
    public void setCarriesStone(boolean v) { entityData.set(CARRIES, v); }
    /** Between a blink's two ends: not drawn, not hittable. */
    public boolean hidden() { return entityData.get(HIDDEN); }
    private void setHidden(boolean v) { entityData.set(HIDDEN, v); }
    /** One of her illusions. */
    public boolean isCopy() { return entityData.get(COPY); }
    /** The rite is still drawing her into the hall: she does nothing until it lets go. */
    public void setArriving(boolean v) { arriving = v; }
    public int attackAge() { return tickCount - atkTick; }

    // ------------------------------------------------------------------ persistence

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("OraclePhase", phase());
        tag.putBoolean("OracleStarted", started);
        tag.putBoolean("OracleLast", lastUsed);
        tag.putFloat("OracleMax", scaledMax);
        tag.putBoolean("OracleStone", carriesStone());
        tag.putBoolean("OracleCopy", isCopy());
        if (center != null) tag.putLong("OracleCenter", center.asLong());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        entityData.set(PHASE, Math.max(1, tag.getInt("OraclePhase")));
        started = tag.getBoolean("OracleStarted");
        lastUsed = tag.getBoolean("OracleLast");
        if (tag.contains("OracleMax")) scaledMax = tag.getFloat("OracleMax");
        setCarriesStone(tag.getBoolean("OracleStone"));
        entityData.set(COPY, tag.getBoolean("OracleCopy"));
        if (tag.contains("OracleCenter")) center = BlockPos.of(tag.getLong("OracleCenter"));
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

    @Override public void startSeenByPlayer(ServerPlayer p) { super.startSeenByPlayer(p); if (!isCopy()) bar.addPlayer(p); }
    @Override public void stopSeenByPlayer(ServerPlayer p) { super.stopSeenByPlayer(p); bar.removePlayer(p); }

    // ------------------------------------------------------------------ main loop

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel l)) return;
        if (isCopy()) { tickCopy(l); return; }
        bar.setProgress(Mth.clamp(getHealth() / getMaxHealth(), 0, 1));
        if (arriving) return;
        if (center == null) center = BlockPos.containing(getX(), floorY(l, getX(), getZ(), getY()), getZ());
        runPending();
        if (isDeadOrDying()) return;
        copies.removeIf(c -> !c.isAlive());
        if (attack() == ATK_LAST && egoEnd > 0) tickEgo(l);
        List<ServerPlayer> inside = arenaPlayers(l);
        // pages drift off her and turn to motes of light
        if (tickCount % 4 == 0 && !hidden()) l.sendParticles(new DustParticleOptions(new Vector3f(1F, 0.82F, 0.25F), 0.9F), getX(), getY() + 1.5, getZ(), 2, 0.6, 1.0, 0.6, 0);
        if (tickCount % 80 == 0) Fx.sound(l, position(), BossSounds.t(BossSounds.Theme.ORACLE, SoundEvents.AMETHYST_BLOCK_RESONATE), 0.6F, 0.7F);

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
            if (pending.isEmpty() && egoEnd == 0) { entityData.set(ATTACK, ATK_NONE); setPause(); return; }
            if (attack() != ATK_BLINK && attack() != ATK_LAST) hover(l, position(), 0.05);
            if (target != null && !hidden()) getLookControl().setLookAt(target, 30, 30);
            return;
        }
        if (target == null) return;
        setTarget(target);
        getLookControl().setLookAt(target, 30, 30);
        // she drifts at a distance, a little above the floor, always facing you: she wants to watch
        orbit += (phase() == 3 ? 0.025 : 0.015) * (tickCount / 240 % 2 == 0 ? 1 : -1);
        double want = phase() == 1 ? 8 : 7;
        Vec3 spot = target.position().add(Math.cos(orbit) * want, 0, Math.sin(orbit) * want);
        Vec3 c = Vec3.atBottomCenterOf(center);
        if (horiz(spot, c) > ARENA_RADIUS - 3) spot = c.add(spot.subtract(c).normalize().scale(ARENA_RADIUS - 3));
        hover(l, spot, 0.22);

        if (phase() == 3 && !lastUsed && getHealth() <= getMaxHealth() * 0.10F) { lastUsed = true; startAttack(l, ATK_LAST, target, inside); return; }
        if (--cooldown > 0) return;
        startAttack(l, pick(target, inside), target, inside);
    }

    /** Glides toward {@code want}, floating a little over the floor, with a slow swell. */
    private void hover(ServerLevel l, Vec3 want, double speed) {
        double y = floorY(l, want.x, want.z, getY()) + 0.6 + Math.sin(tickCount * 0.05) * 0.2;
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
        List<Integer> o = new ArrayList<>();
        o.add(ATK_SPIKE); o.add(ATK_SPIKE);
        o.add(ATK_WHISPERS);
        o.add(ATK_DISTORT);
        o.add(ATK_LANCE);
        o.add(ATK_HURL);
        if (phase() >= 2) { o.add(ATK_COPIES); o.add(ATK_CONTROL); o.add(ATK_LIES); o.add(ATK_PRISON); o.add(ATK_PANIC); }
        if (phase() == 3) { o.add(ATK_BLINK); o.add(ATK_BLINK); o.add(ATK_LIES); }
        if (!copies.isEmpty()) o.removeIf(a -> a == ATK_COPIES);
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
        FxNet.runes(l, FxNet.newId(), at.add(0, 0.05, 0), 9, MIND, INTRO_TICKS, 0.6F);
        Fx.sound(l, at, BossSounds.t(BossSounds.Theme.ORACLE, SoundEvents.AMETHYST_BLOCK_RESONATE), 2F, 0.5F);
        later(12, () -> say(random.nextBoolean() ? "intro1" : "intro2", 120));
        later(70, () -> {
            FxNet.shockwave(l, at.add(0, 0.1, 0), 16, MIND, 30);
            FxNet.flare(l, at.add(0, 3.2, 0), 4F, BRIGHT, 16);
            Fx.sound(l, at, BossSounds.t(BossSounds.Theme.ORACLE, SoundEvents.BEACON_ACTIVATE), 2.5F, 0.6F);
            for (ServerPlayer p : arenaPlayers(l)) whisper(l, p, 3);
        });
        later(INTRO_TICKS, this::setPause);
    }

    private void resetFight(ServerLevel l) {
        started = false;
        emptyTicks = 0;
        pending.clear();
        clearCopies(l);
        damageBy.clear();
        egoEnd = 0;
        setHidden(false);
        entityData.set(PHASE, 1);
        entityData.set(ATTACK, ATK_NONE);
        entityData.set(FROZEN, 0);
        lastUsed = false;
        setHealth(getMaxHealth());
        if (center != null) teleportTo(center.getX() + 0.5, center.getY() + 0.6, center.getZ() + 0.5);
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
        clearCopies(l);
        egoEnd = 0;
        setHidden(false);
        entityData.set(ATTACK, ATK_BREAK);
        entityData.set(FROZEN, BREAK_TICKS);
        rescale(arenaPlayers(l));
        Vec3 at = position();
        later(10, () -> say(want == 2 ? "phase2" : "phase3", 100));
        // the third eye opens wider; the whispers become a chorus
        FxNet.runes(l, FxNet.newId(), at.add(0, 0.05, 0), want == 2 ? 11 : 15, want == 2 ? MIND : BRIGHT, BREAK_TICKS, want == 2 ? 1.5F : -2.5F);
        FxNet.pillar(l, FxNet.newId(), at, 1.4F, 14F, MIND, BREAK_TICKS);
        for (int k = 0; k < 6; k++) { final float pitch = 0.6F + k * 0.1F; later(k * 6, () -> Fx.sound(l, at, BossSounds.t(BossSounds.Theme.ORACLE, SoundEvents.AMETHYST_BLOCK_CHIME), 1.6F, pitch)); }
        later(40, () -> {
            FxNet.shockwave(l, at.add(0, 0.1, 0), 18, MIND, 30);
            FxNet.flare(l, at.add(0, 3.2, 0), 5F, BRIGHT, 20);
            FxNet.shake(l, at, 40, 0.6F, 20);
            for (ServerPlayer p : arenaPlayers(l)) { whisper(l, p, 5); if (want == 3) FxNet.screen(p, FxNet.AVATAR_TINT, 40); }
            Fx.sound(l, at, BossSounds.t(BossSounds.Theme.ORACLE, SoundEvents.BEACON_POWER_SELECT), 2F, 0.5F);
        });
        later(BREAK_TICKS, this::setPause);
    }

    // ------------------------------------------------------------------ attacks

    private void startAttack(ServerLevel l, int atk, LivingEntity target, List<ServerPlayer> inside) {
        lastAtk = atk;
        atkTick = tickCount;
        entityData.set(ATTACK, atk);
        String bark = switch (atk) {
            case ATK_SPIKE -> "spike"; case ATK_COPIES -> "copies"; case ATK_WHISPERS -> "whispers"; case ATK_DISTORT -> "distort";
            case ATK_CONTROL -> "control"; case ATK_LIES -> "lies"; case ATK_PANIC -> "panic"; case ATK_LANCE -> "lance";
            case ATK_PRISON -> "prison"; case ATK_HURL -> "hurl"; case ATK_BLINK -> "blink"; case ATK_LAST -> "last"; default -> null; };
        if (bark != null && (atk == ATK_LAST || atk == ATK_COPIES || atk == ATK_PRISON || (tickCount - barkAt > 140 && random.nextFloat() < 0.6F))) say(bark, 70);
        else if (tickCount - barkAt > 420 && random.nextFloat() < 0.45F) say("taunt" + (1 + random.nextInt(4)), 90);
        switch (atk) {
            case ATK_SPIKE -> spike(l, target);
            case ATK_COPIES -> falseCopies(l, target);
            case ATK_WHISPERS -> whispers(l, inside);
            case ATK_DISTORT -> distort(l);
            case ATK_CONTROL -> control(l, inside);
            case ATK_LIES -> lies(l, inside);
            case ATK_PANIC -> panic(l, inside);
            case ATK_LANCE -> lance(l);
            case ATK_PRISON -> prison(l, inside);
            case ATK_HURL -> hurl(l, inside);
            case ATK_BLINK -> blink(l, target);
            case ATK_LAST -> egoDeath(l);
            default -> { }
        }
    }

    /** Lab test harness only (/infinity_dev_boss, -Dinfinity.dev): interrupts whatever she does and forces one attack. */
    public boolean devAttack(int atk) {
        if (!(level() instanceof ServerLevel l) || isCopy() || !started || frozen() > 0) return false;
        pending.clear();
        clearCopies(l);
        egoEnd = 0;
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

    private Vec3 eye() { return position().add(0, 3.3, 0); }
    private Vec3 floorAt(ServerLevel l, Vec3 p) { return new Vec3(p.x, floorY(l, p.x, p.z, p.y), p.z); }
    private static DustParticleOptions gold(float s) { return new DustParticleOptions(new Vector3f(1F, 0.82F, 0.25F), s); }

    /** A whisper heard from somewhere around the player that is NOT where she is. */
    private void whisper(ServerLevel l, ServerPlayer p, int n) {
        for (int k = 0; k < n; k++) {
            final int kk = k;
            later(k * 5, () -> {
                double a = random.nextDouble() * Math.PI * 2;
                Vec3 from = p.position().add(Math.cos(a) * 4, 1.6, Math.sin(a) * 4);
                SoundEvent s = kk % 3 == 0 ? BossSounds.t(BossSounds.Theme.ORACLE, SoundEvents.SOUL_ESCAPE) : kk % 3 == 1 ? BossSounds.t(BossSounds.Theme.ORACLE, SoundEvents.AMBIENT_SOUL_SAND_VALLEY_MOOD) : BossSounds.t(BossSounds.Theme.ORACLE, SoundEvents.ALLAY_AMBIENT_WITHOUT_ITEM);
                p.connection.send(new net.minecraft.network.protocol.game.ClientboundSoundPacket(net.minecraft.core.Holder.direct(s), net.minecraft.sounds.SoundSource.HOSTILE,
                        from.x, from.y, from.z, 1.2F, 0.5F + random.nextFloat() * 0.4F, random.nextLong()));
            });
        }
    }

    /** Mind Spike: three lances of thought, one after another, each where you stood when its line lit. */
    private void spike(ServerLevel l, LivingEntity target) {
        int w = w(ATK_SPIKE);
        for (int k = 0; k < 3; k++) {
            final int kk = k;
            later(kk * 12, () -> {
                Vec3 to = floorAt(l, target.position());
                FxNet.runes(l, FxNet.newId(), to.add(0, 0.05, 0), 1.4F, MIND, w, 4F);
                FxNet.beam(l, eye(), to.add(0, 0.5, 0), MIND, 0.06F, w);
                Fx.sound(l, eye(), BossSounds.t(BossSounds.Theme.ORACLE, SoundEvents.AMETHYST_BLOCK_CHIME), 1.6F, 1.2F + kk * 0.2F);
                later(w, () -> {
                    FxNet.beam(l, eye(), to.add(0, 0.3, 0), BRIGHT, 0.45F, 8);
                    FxNet.pillar(l, FxNet.newId(), to, 0.7F, 3F, MIND, 10);
                    FxNet.flare(l, to.add(0, 0.6, 0), 1.6F, BRIGHT, 8);
                    Fx.sound(l, to, BossSounds.t(BossSounds.Theme.ORACLE, SoundEvents.AMETHYST_CLUSTER_BREAK), 2F, 0.6F);
                    for (ServerPlayer p : arenaPlayers(l)) if (horiz(p.position(), to) < 1.5 && Math.abs(p.getY() - to.y) < 2.5) hurtPlayer(p, 7, 0.05F);
                });
            });
        }
        finish(w + 40);
    }

    /** False Copies: she folds into light and comes back as four; only one is her. A copy breaks with one hit and bites back. */
    private void falseCopies(ServerLevel l, LivingEntity target) {
        int w = w(ATK_COPIES);
        Fx.sound(l, position(), BossSounds.t(BossSounds.Theme.ORACLE, SoundEvents.ILLUSIONER_PREPARE_MIRROR), 2F, 0.8F);
        FxNet.runes(l, FxNet.newId(), floorAt(l, position()).add(0, 0.05, 0), 2.5F, MIND, w, 3F);
        later(w, () -> {
            Vec3 c = target.position();
            List<Vec3> spots = new ArrayList<>();
            double base = random.nextDouble() * Math.PI * 2;
            for (int k = 0; k < 4; k++) spots.add(c.add(Math.cos(base + k * Math.PI / 2) * 7, 0, Math.sin(base + k * Math.PI / 2) * 7));
            int real = random.nextInt(4);
            Fx.sound(l, position(), BossSounds.t(BossSounds.Theme.ORACLE, SoundEvents.ILLUSIONER_MIRROR_MOVE), 2F, 0.8F);
            for (int k = 0; k < 4; k++) {
                Vec3 s = floorAt(l, spots.get(k).add(0, 2, 0)).add(0, 0.6, 0);
                FxNet.flare(l, s.add(0, 1.6, 0), 2F, BRIGHT, 8);
                if (k == real) { teleportTo(s.x, s.y, s.z); continue; }
                spawnCopy(l, s, COPY_LIFE);
            }
        });
        finish(w + 10);
    }

    private void spawnCopy(ServerLevel l, Vec3 at, int life) {
        WhisperingOracleEntity c = ModEntities.WHISPERING_ORACLE.get().create(l);
        if (c == null) return;
        c.entityData.set(COPY, true);
        c.owner = this;
        c.setCarriesStone(carriesStone());
        c.moveTo(at.x, at.y, at.z, getYRot(), 0);
        c.copyLife = life;
        c.started = true;
        c.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1);
        c.setHealth(1);
        l.addFreshEntity(c);
        copies.add(c);
    }

    private int copyLife;

    private void tickCopy(ServerLevel l) {
        if (owner == null || !owner.isAlive() || tickCount > copyLife) { popCopy(l, false); return; }
        setDeltaMovement(Vec3.ZERO);
        Player p = l.getNearestPlayer(this, 40);
        if (p != null) getLookControl().setLookAt(p, 30, 30);
        if (tickCount % 4 == 0) l.sendParticles(gold(0.7F), getX(), getY() + 1.5, getZ(), 1, 0.5, 1.0, 0.5, 0);
    }

    private void popCopy(ServerLevel l, boolean bite) {
        FxNet.flare(l, position().add(0, 1.8, 0), 2.4F, BRIGHT, 8);
        l.sendParticles(ParticleTypes.ENCHANT, getX(), getY() + 1.8, getZ(), 40, 0.5, 1.0, 0.5, 0.6);
        Fx.sound(l, position(), BossSounds.t(BossSounds.Theme.ORACLE, SoundEvents.ILLUSIONER_MIRROR_MOVE), 1.4F, 1.4F);
        if (bite && owner != null)
            for (ServerPlayer pl : l.getEntitiesOfClass(ServerPlayer.class, getBoundingBox().inflate(4))) {
                owner.hurtPlayer(pl, 3, 0.02F);
                pl.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30, 1, false, true));
            }
        discard();
    }

    private void clearCopies(ServerLevel l) {
        for (WhisperingOracleEntity c : copies) if (c.isAlive()) c.popCopy(l, false);
        copies.clear();
    }

    /** Whisper Storm: whispers from every wrong side; slow motes of thought drift out of her toward each of you. */
    private void whispers(ServerLevel l, List<ServerPlayer> inside) {
        int w = w(ATK_WHISPERS);
        for (ServerPlayer p : inside) whisper(l, p, 8);
        FxNet.orb(l, FxNet.newId(), eye(), 0.6F, MIND, w, getId(), new Vec3(0, 3.3, 0));
        later(w, () -> {
            for (ServerPlayer p : arenaPlayers(l)) {
                for (int m = 0; m < 3; m++) {
                    final Vec3[] at = {eye().add(random.nextGaussian() * 0.8, random.nextGaussian() * 0.5, random.nextGaussian() * 0.8)};
                    final boolean[] spent = {false};
                    for (int t = 0; t < 60; t += 2) {
                        final int tt = t;
                        later(m * 8 + t, () -> {
                            if (spent[0] || !p.isAlive()) return;
                            Vec3 to = p.position().add(0, 1.1, 0).subtract(at[0]);
                            at[0] = at[0].add(to.normalize().scale(Math.min(to.length(), 0.32)));   // slow enough to outrun
                            l.sendParticles(gold(1.4F), at[0].x, at[0].y, at[0].z, 3, 0.08, 0.08, 0.08, 0);
                            if (tt % 10 == 0) l.sendParticles(ParticleTypes.ENCHANT, at[0].x, at[0].y, at[0].z, 4, 0.1, 0.1, 0.1, 0.3);
                            if (at[0].distanceTo(p.position().add(0, 1.1, 0)) < 0.9) {
                                spent[0] = true;
                                hurtPlayer(p, 4, 0.03F);
                                Fx.sound(l, at[0], BossSounds.t(BossSounds.Theme.ORACLE, SoundEvents.AMETHYST_BLOCK_HIT), 1.6F, 1.4F);
                            }
                        });
                    }
                }
            }
        });
        finish(w + 90);
    }

    /** Screen Distort: the third eye flares; whoever looks at it sees the world bend for a moment, and a ring rolls out. */
    private void distort(ServerLevel l) {
        int w = w(ATK_DISTORT);
        FxNet.flare(l, eye(), 1.8F, BRIGHT, w);
        Fx.sound(l, eye(), BossSounds.t(BossSounds.Theme.ORACLE, SoundEvents.BEACON_AMBIENT), 2F, 1.6F);
        later(w, () -> {
            Vec3 c = floorAt(l, position());
            FxNet.shockwave(l, c.add(0, 0.2, 0), 18, MIND, 30);
            Fx.sound(l, c, BossSounds.t(BossSounds.Theme.ORACLE, SoundEvents.WARDEN_SONIC_BOOM), 1.2F, 1.6F);
            for (ServerPlayer p : arenaPlayers(l)) {
                Vec3 look = p.getLookAngle();
                Vec3 to = eye().subtract(p.getEyePosition()).normalize();
                boolean saw = look.dot(to) > 0.6;
                if (saw) { FxNet.screen(p, FxNet.AVATAR_TINT, 50); p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 50, 2, false, true)); hurtPlayer(p, 5, 0.03F); }
            }
        });
        // the ring that follows the flash: on the floor when it passes, you are knocked back
        List<UUID> done = new ArrayList<>();
        for (int t = 0; t <= 30; t++) {
            final int tt = t;
            later(w + t, () -> {
                Vec3 c = position();
                double ring = 18 * (tt / 30.0);
                for (ServerPlayer p : arenaPlayers(l)) {
                    if (done.contains(p.getUUID()) || Math.abs(horiz(p.position(), c) - ring) > 0.9) continue;
                    done.add(p.getUUID());
                    if (!p.onGround()) continue;
                    Vec3 d = p.position().subtract(c).normalize();
                    p.push(d.x * 1.1, 0.35, d.z * 1.1);
                    p.hurtMarked = true;
                    hurtPlayer(p, 3, 0.02F);
                }
            });
        }
        finish(w + 34);
    }

    /** Control: a spectral hand takes your head and turns it away from her; then a lance comes from where she really is. */
    private void control(ServerLevel l, List<ServerPlayer> inside) {
        int w = w(ATK_CONTROL);
        for (ServerPlayer p : inside) FxNet.chain(l, FxNet.newId(), this, p.getEyePosition(), p, MIND, w + 6);
        Fx.sound(l, position(), BossSounds.t(BossSounds.Theme.ORACLE, SoundEvents.EVOKER_PREPARE_SUMMON), 1.6F, 1.2F);
        later(w, () -> {
            for (ServerPlayer p : arenaPlayers(l)) {
                float turn = random.nextBoolean() ? 150 : -150;
                p.connection.teleport(p.getX(), p.getY(), p.getZ(), p.getYRot() + turn, p.getXRot() * 0.5F);
                FxNet.screen(p, FxNet.AVATAR_TINT, 20);
                Fx.sound(l, p.position(), BossSounds.t(BossSounds.Theme.ORACLE, SoundEvents.PLAYER_ATTACK_SWEEP), 1.4F, 1.6F);
            }
        });
        later(w + 14, () -> {
            for (ServerPlayer p : arenaPlayers(l)) {
                Vec3 to = p.position().add(0, 1, 0);
                FxNet.beam(l, eye(), to, BRIGHT, 0.4F, 8);
                if (distToSegment3(p.position().add(0, 1, 0), eye(), to) < 1.2) hurtPlayer(p, 6, 0.04F);
            }
            Fx.sound(l, eye(), BossSounds.t(BossSounds.Theme.ORACLE, SoundEvents.AMETHYST_CLUSTER_BREAK), 2F, 0.8F);
        });
        finish(w + 24);
    }

    /** Lying Telegraphs: three circles light under each of you; only one strikes. The lies flicker. */
    private void lies(ServerLevel l, List<ServerPlayer> inside) {
        int w = w(ATK_LIES);
        Fx.sound(l, position(), BossSounds.t(BossSounds.Theme.ORACLE, SoundEvents.ILLUSIONER_CAST_SPELL), 2F, 1.2F);
        for (ServerPlayer p : inside) {
            Vec3 base = floorAt(l, p.position());
            int real = random.nextInt(3);
            double a0 = random.nextDouble() * Math.PI * 2;
            for (int k = 0; k < 3; k++) {
                Vec3 s = k == 0 ? base : base.add(Math.cos(a0 + k * 2.1) * 3.2, 0, Math.sin(a0 + k * 2.1) * 3.2);
                Vec3 at = floorAt(l, s.add(0, 1.5, 0));
                if (k == real) {
                    FxNet.runes(l, FxNet.newId(), at.add(0, 0.05, 0), 2.2F, MIND, w, 2F);
                    later(w, () -> {
                        FxNet.pillar(l, FxNet.newId(), at, 2.2F, 6F, BRIGHT, 12);
                        FxNet.shockwave(l, at.add(0, 0.1, 0), 3, MIND, 10);
                        Fx.sound(l, at, BossSounds.t(BossSounds.Theme.ORACLE, SoundEvents.BEACON_DEACTIVATE), 2F, 1.4F);
                        for (ServerPlayer q : arenaPlayers(l)) if (horiz(q.position(), at) < 2.3) hurtPlayer(q, 8, 0.06F);
                    });
                } else {
                    for (int t = 0; t < w; t += 6) {                                   // the lie: it flickers on and off
                        final int tt = t;
                        later(t, () -> { if (tt / 6 % 2 == 0) FxNet.runes(l, FxNet.newId(), at.add(0, 0.05, 0), 2.2F, MIND, 4, 2F); });
                    }
                    later(w, () -> l.sendParticles(ParticleTypes.ENCHANT, at.x, at.y + 0.3, at.z, 30, 1.0, 0.1, 1.0, 0.4));
                }
            }
        }
        finish(w + 16);
    }

    /** Panic: the hall goes dark, your heart pounds; she comes close in the dark and strikes once, twice. */
    private void panic(ServerLevel l, List<ServerPlayer> inside) {
        int w = w(ATK_PANIC);
        for (ServerPlayer p : inside) {
            p.addEffect(new MobEffectInstance(MobEffects.DARKNESS, w + 70, 0, false, false));
            for (int k = 0; k < 8; k++) { final int kk = k; later(kk * 10, () -> p.connection.send(new net.minecraft.network.protocol.game.ClientboundSoundPacket(
                    net.minecraft.core.Holder.direct(BossSounds.t(BossSounds.Theme.ORACLE, SoundEvents.WARDEN_HEARTBEAT)), net.minecraft.sounds.SoundSource.HOSTILE, p.getX(), p.getY(), p.getZ(), 1.4F, 1F + kk * 0.06F, random.nextLong()))); }
        }
        for (int hit = 0; hit < 2; hit++) {
            final int hh = hit;
            later(w + 20 + hit * 26, () -> {
                List<ServerPlayer> in = arenaPlayers(l);
                if (in.isEmpty()) return;
                ServerPlayer p = in.get(random.nextInt(in.size()));
                Vec3 back = p.position().subtract(p.getLookAngle().multiply(1, 0, 1).normalize().scale(2.2));
                FxNet.flare(l, position().add(0, 2, 0), 2F, BRIGHT, 6);
                teleportTo(back.x, floorY(l, back.x, back.z, p.getY()) + 0.6, back.z);
                lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, p.getEyePosition());
                later(6, () -> {
                    FxNet.shockwave(l, p.position().add(0, 0.2, 0), 3, MIND, 8);
                    Fx.sound(l, p.position(), BossSounds.t(BossSounds.Theme.ORACLE, SoundEvents.PLAYER_ATTACK_STRONG), 2F, 0.7F + hh * 0.2F);
                    if (p.distanceTo(this) < 4) { hurtPlayer(p, 7, 0.05F); p.push(p.getLookAngle().x * 0.8, 0.3, p.getLookAngle().z * 0.8); p.hurtMarked = true; }
                });
            });
        }
        finish(w + 80);
    }

    /** Psychic Lance: a beam out of the third eye sweeps half the hall at knee height. Jump it or be out of its way. */
    private void lance(ServerLevel l) {
        int w = w(ATK_LANCE);
        Vec3 c = floorAt(l, position());
        double base = Math.toRadians(getYRot() + 90) - Math.PI / 2;
        double spin = random.nextBoolean() ? 1 : -1;
        for (int i = 2; i <= 20; i += 2) {                                         // where it starts
            Vec3 p = c.add(Math.cos(base) * i, 0.05, Math.sin(base) * i);
            l.sendParticles(gold(1.3F), p.x, p.y, p.z, 2, 0.1, 0, 0.1, 0);
        }
        FxNet.flare(l, eye(), 1.4F, BRIGHT, w);
        Fx.sound(l, eye(), BossSounds.t(BossSounds.Theme.ORACLE, SoundEvents.BEACON_POWER_SELECT), 2F, 1.4F);
        for (int t = 0; t <= 50; t += 2) {
            final int tt = t;
            later(w + t, () -> {
                double a = base + spin * Math.PI * (tt / 50.0);
                Vec3 dir = new Vec3(Math.cos(a), 0, Math.sin(a));
                Vec3 from = position().add(0, 0.7, 0);
                Vec3 to = from.add(dir.scale(22));
                FxNet.beam(l, eye(), from.add(dir.scale(1.5)), MIND, 0.3F, 3);
                FxNet.beam(l, from.add(dir.scale(1.5)), to, MIND, 0.35F, 3);
                if (tt % 8 == 0) Fx.sound(l, from, BossSounds.t(BossSounds.Theme.ORACLE, SoundEvents.BEACON_AMBIENT), 1.4F, 1.8F);
                for (ServerPlayer p : arenaPlayers(l)) {
                    Vec3 rel = p.position().subtract(from);
                    double along = rel.x * dir.x + rel.z * dir.z;
                    double side = Math.abs(rel.x * dir.z - rel.z * dir.x);
                    if (along > 1 && along < 22 && side < 0.8 && p.getY() < from.y + 0.4) {    // feet under the beam: jumping clears it
                        hurtPlayer(p, 5, 0.04F);
                        p.push(-dir.z * spin * 0.6, 0.4, dir.x * spin * 0.6);
                        p.hurtMarked = true;
                    }
                }
            });
        }
        finish(w + 54);
    }

    /** Thought Prison: a cube of light closes on the farthest of you; inside, you cannot move and the walls bite. */
    private void prison(ServerLevel l, List<ServerPlayer> inside) {
        int w = w(ATK_PRISON);
        ServerPlayer far = null;
        double fd = -1;
        for (ServerPlayer p : inside) { double d = distanceTo(p); if (d > fd) { fd = d; far = p; } }
        if (far == null) { finish(10); return; }
        final ServerPlayer p = far;
        Vec3 at = p.position().add(0, 1, 0);
        int id = FxNet.newId();
        FxNet.cube(l, id, at, 2.4F, MIND, w, -1);
        Fx.sound(l, at, BossSounds.t(BossSounds.Theme.ORACLE, SoundEvents.AMETHYST_BLOCK_RESONATE), 2F, 0.6F);
        later(w, () -> {
            Vec3 c = p.position().add(0, 1, 0);
            FxNet.cube(l, FxNet.newId(), c, 1.2F, BRIGHT, 70, -1);
            Fx.sound(l, c, BossSounds.t(BossSounds.Theme.ORACLE, SoundEvents.IRON_DOOR_CLOSE), 2F, 0.5F);
            for (int t = 0; t < 70; t += 2) {
                final int tt = t;
                later(t, () -> {
                    if (!p.isAlive()) return;
                    Vec3 d = c.subtract(0, 1, 0).subtract(p.position());
                    p.setDeltaMovement(d.x * 0.5, Math.min(0, p.getDeltaMovement().y), d.z * 0.5);
                    p.hurtMarked = true;
                    if (tt % 14 == 0) { hurtPlayer(p, 2, 0.02F); l.sendParticles(ParticleTypes.ENCHANT, c.x, c.y, c.z, 20, 0.6, 0.8, 0.6, 0.5); }
                });
            }
            later(70, () -> { FxNet.flare(l, c, 2F, BRIGHT, 8); Fx.sound(l, c, BossSounds.t(BossSounds.Theme.ORACLE, SoundEvents.GLASS_BREAK), 1.6F, 1.2F); });
        });
        finish(w + 74);
    }

    /** Hurl: the spectral hands lift every one of you, hold you up, and throw you down. */
    private void hurl(ServerLevel l, List<ServerPlayer> inside) {
        int w = w(ATK_HURL);
        for (ServerPlayer p : inside) FxNet.runes(l, FxNet.newId(), floorAt(l, p.position()).add(0, 0.05, 0), 1.6F, MIND, w, 3F);
        Fx.sound(l, position(), BossSounds.t(BossSounds.Theme.ORACLE, SoundEvents.EVOKER_PREPARE_ATTACK), 1.6F, 1.2F);
        List<ServerPlayer> lifted = new ArrayList<>();
        later(w, () -> {
            for (ServerPlayer p : arenaPlayers(l)) {
                lifted.add(p);
                FxNet.tether(l, FxNet.newId(), this, p, MIND, 0.25F, 34);
                p.addEffect(new MobEffectInstance(MobEffects.LEVITATION, 22, 3, false, false));
                hurtPlayer(p, 2, 0.01F);
            }
            Fx.sound(l, position(), BossSounds.t(BossSounds.Theme.ORACLE, SoundEvents.ILLUSIONER_CAST_SPELL), 2F, 0.8F);
        });
        later(w + 30, () -> {
            for (ServerPlayer p : lifted) {
                if (!p.isAlive()) continue;
                p.removeEffect(MobEffects.LEVITATION);
                p.setDeltaMovement(0, -2.2, 0);
                p.hurtMarked = true;
            }
        });
        later(w + 40, () -> {
            for (ServerPlayer p : lifted) {
                if (!p.isAlive()) continue;
                p.fallDistance = 0;                                                       // the slam is the damage, not the fall
                FxNet.shockwave(l, p.position().add(0, 0.1, 0), 3, MIND, 10);
                Fx.sound(l, p.position(), BossSounds.t(BossSounds.Theme.ORACLE, SoundEvents.GENERIC_EXPLODE), 1F, 1.2F);
                hurtPlayer(p, 7, 0.05F);
            }
        });
        finish(w + 46);
    }

    /** Blink: she is gone, and she is behind you, the scepter already falling. */
    private void blink(ServerLevel l, LivingEntity target) {
        int w = w(ATK_BLINK);
        FxNet.flare(l, position().add(0, 2, 0), 2.2F, BRIGHT, w);
        Fx.sound(l, position(), BossSounds.t(BossSounds.Theme.ORACLE, SoundEvents.ILLUSIONER_MIRROR_MOVE), 2F, 1.2F);
        later(w - 6, () -> setHidden(true));
        later(w, () -> {
            Vec3 back = target.position().subtract(target.getLookAngle().multiply(1, 0, 1).normalize().scale(2.4));
            teleportTo(back.x, floorY(l, back.x, back.z, target.getY()) + 0.6, back.z);
            lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, target.getEyePosition());
            setHidden(false);
            FxNet.flare(l, position().add(0, 2, 0), 2F, BRIGHT, 6);
            if (target instanceof ServerPlayer sp) whisper(l, sp, 1);
        });
        later(w + 8, () -> {
            Vec3 f = Vec3.directionFromRotation(0, getYRot());
            Vec3 hit = position().add(f.scale(1.8));
            FxNet.shockwave(l, hit.add(0, 0.2, 0), 3, MIND, 8);
            Fx.sound(l, hit, BossSounds.t(BossSounds.Theme.ORACLE, SoundEvents.PLAYER_ATTACK_STRONG), 2F, 0.6F);
            for (ServerPlayer p : arenaPlayers(l)) if (p.position().distanceTo(hit) < 2.6) { hurtPlayer(p, 8, 0.06F); p.push(f.x * 1.0, 0.4, f.z * 1.0); p.hurtMarked = true; }
        });
        finish(w + 20);
    }

    /** Ego Death (10%, once): the hall goes dark and there are five of her round its edge, all speaking. Strike the one
     *  who is real before she finishes; every false one you strike bites back. */
    private void egoDeath(ServerLevel l) {
        Vec3 c = Vec3.atBottomCenterOf(center);
        double base = random.nextDouble() * Math.PI * 2;
        int real = random.nextInt(5);
        for (int k = 0; k < 5; k++) {
            double a = base + k * Math.PI * 2 / 5;
            Vec3 s = floorAt(l, c.add(Math.cos(a) * 11, 2, Math.sin(a) * 11)).add(0, 0.6, 0);
            FxNet.flare(l, s.add(0, 2, 0), 2.4F, BRIGHT, 10);
            if (k == real) teleportTo(s.x, s.y, s.z);
            else spawnCopy(l, s, EGO + 10);
        }
        egoEnd = tickCount + EGO;
        Fx.sound(l, c, BossSounds.t(BossSounds.Theme.ORACLE, SoundEvents.WITHER_SPAWN), 1F, 1.4F);
        for (ServerPlayer p : arenaPlayers(l)) { p.addEffect(new MobEffectInstance(MobEffects.DARKNESS, EGO, 0, false, false)); FxNet.screen(p, FxNet.AVATAR_TINT, EGO); whisper(l, p, 10); }
    }

    private void tickEgo(ServerLevel l) {
        Vec3 c = Vec3.atBottomCenterOf(center);
        if (tickCount % 10 == 0) FxNet.runes(l, FxNet.newId(), c.add(0, 0.05, 0), 2 + 12 * (1 - (egoEnd - tickCount) / (float) EGO), MIND, 12, 2F);
        if (tickCount % 30 == 0) for (ServerPlayer p : arenaPlayers(l)) whisper(l, p, 2);
        if (tickCount >= egoEnd) {
            egoEnd = 0;
            clearCopies(l);
            pending.clear();
            entityData.set(ATTACK, ATK_NONE);
            cooldown = 50;
            FxNet.flashAround(l, c, 40, 0xFFFFFF, 0.8F, 14);
            FxNet.shockwave(l, c.add(0, 0.1, 0), 26, MIND, 24);
            FxNet.shake(l, c, 40, 1.4F, 24);
            Fx.sound(l, c, BossSounds.t(BossSounds.Theme.ORACLE, SoundEvents.GENERIC_EXPLODE), 3F, 0.7F);
            for (ServerPlayer p : arenaPlayers(l)) { FxNet.screen(p, FxNet.AVATAR_TINT, 0); hurtPlayer(p, 10, 0.4F); }
        }
    }

    /** The real one was struck during Ego Death: the illusion collapses on her. */
    private void egoBroken(ServerLevel l) {
        egoEnd = 0;
        clearCopies(l);
        pending.clear();
        entityData.set(ATTACK, ATK_NONE);
        cooldown = 70;
        FxNet.flare(l, position().add(0, 2, 0), 4F, PALE, 14);
        FxNet.shockwave(l, Vec3.atBottomCenterOf(center).add(0, 0.1, 0), 10, PALE, 16);
        Fx.sound(l, position(), BossSounds.t(BossSounds.Theme.ORACLE, SoundEvents.GLASS_BREAK), 2F, 0.6F);
        for (ServerPlayer p : arenaPlayers(l)) { p.removeEffect(MobEffects.DARKNESS); FxNet.screen(p, FxNet.AVATAR_TINT, 0); }
        say("broken", 70);
    }

    // ------------------------------------------------------------------ damage

    private void hurtPlayer(ServerPlayer p, float base, float pct) {
        GuardianDamage.hit(this, p, base, pct);
    }

    @Override
    public boolean hurt(DamageSource src, float amount) {
        if (level().isClientSide) return super.hurt(src, amount);
        if (isCopy()) {
            if (level() instanceof ServerLevel l && src.getEntity() instanceof Player) popCopy(l, true);
            return false;
        }
        if (src.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) return super.hurt(src, amount);
        if (!started || frozen() > 0 || hidden() || arriving) return false;
        if (src.getEntity() == this) return false;
        if (attack() == ATK_LAST && egoEnd > 0) {
            if (src.getEntity() instanceof Player && level() instanceof ServerLevel l) egoBroken(l);
            return false;
        }
        float dealt = Math.min(amount, getMaxHealth() * 0.04F);
        boolean ok = super.hurt(src, dealt);
        if (ok && src.getEntity() instanceof ServerPlayer p) damageBy.merge(p.getUUID(), dealt, Float::sum);
        if (ok) checkPhase();
        return ok;
    }

    // ------------------------------------------------------------------ death: the third eye closes and she unravels into pages

    @Override
    public void die(DamageSource cause) {
        super.die(cause);
        pending.clear();
        egoEnd = 0;
        setHidden(false);
        entityData.set(ATTACK, ATK_NONE);
        bar.setProgress(0);
        if (level() instanceof ServerLevel l) {
            clearCopies(l);
            for (ServerPlayer p : arenaPlayers(l)) FxNet.screen(p, FxNet.AVATAR_TINT, 0);
            say("death", 120);
            Fx.sound(l, position(), BossSounds.t(BossSounds.Theme.ORACLE, SoundEvents.BEACON_DEACTIVATE), 2F, 0.5F);
            FxNet.runes(l, FxNet.newId(), floorAt(l, position()).add(0, 0.06, 0), 8, MIND, DEATH_TICKS, -1.5F);
        }
    }

    @Override
    protected void tickDeath() {
        ++deathTime;
        if (isCopy()) { remove(RemovalReason.KILLED); return; }
        setDeltaMovement(0, 0.006, 0);                                    // she rises a little as she comes apart
        move(net.minecraft.world.entity.MoverType.SELF, getDeltaMovement());
        if (level() instanceof ServerLevel l) {
            Vec3 at = position();
            if (deathTime % 3 == 0) {
                l.sendParticles(gold(1.2F), at.x, at.y + 2, at.z, 6, 0.6, 1.2, 0.6, 0);
                l.sendParticles(ParticleTypes.ENCHANT, at.x, at.y + 2.5, at.z, 10, 0.8, 1.2, 0.8, 0.5);
            }
            if (deathTime % 20 == 0) Fx.sound(l, at, BossSounds.t(BossSounds.Theme.ORACLE, SoundEvents.BOOK_PAGE_TURN), 2F, 0.6F + deathTime / (float) DEATH_TICKS);
            if (deathTime == DEATH_TICKS - 10) {
                FxNet.shockwave(l, floorAt(l, at).add(0, 0.1, 0), 12, MIND, 24);
                FxNet.flare(l, at.add(0, 3, 0), 5F, BRIGHT, 16);
                Fx.sound(l, at, BossSounds.t(BossSounds.Theme.ORACLE, SoundEvents.AMETHYST_CLUSTER_BREAK), 2F, 0.4F);
            }
            if (deathTime >= DEATH_TICKS) {
                dropRewards(l);
                if (carriesStone()) StoneSeats.release(l, StoneSeats.MIND, at.add(0, 3.2, 0));
                remove(RemovalReason.KILLED);
                bar.removeAllPlayers();
            }
        }
    }

    @Override
    public boolean killedEntity(ServerLevel l, LivingEntity victim) {
        if (victim instanceof Player p && !isCopy()) {
            StoneBossLedger.get(l.getServer()).addKill("whispering_oracle", p.getGameProfile().getName());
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
            give(p, new ItemStack(ModEntities.ORACLE_LENS.get()));
            com.infinitystones.tensura.residue.Residues.bossReward(p, com.infinitystones.tensura.skill.Stone.MIND, !carriesStone());
        }
        BossDiary.drop(l, "whispering_oracle", position().add(0, 1, 0));
    }

    private static void give(Player p, ItemStack s) { if (!p.getInventory().add(s)) p.drop(s, false); }

    @Override protected void dropCustomDeathLoot(ServerLevel l, DamageSource s, boolean b) { }
    @Override protected boolean shouldDropLoot() { return !isCopy(); }
    @Override public boolean shouldBeSaved() { return !isCopy() && super.shouldBeSaved(); }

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
