package com.infinitystones.tensura.entity.boss;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.EnumSet;
import java.util.List;

/**
 * The Hollow Warden — persistent boss entity for the Infinity Gauntlet encounter.
 * Lives in the Nether's Hollow Sanctum structure. Drops infinity:infinity_gauntlet on defeat.
 * Two combat phases with regional hitboxes (chest core, head, arms, void trail).
 */
public class HollowWardenEntity extends Monster {

    // --- Synched data ---
    private static final EntityDataAccessor<Integer> PHASE =
            SynchedEntityData.defineId(HollowWardenEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> TRANSITIONING =
            SynchedEntityData.defineId(HollowWardenEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> ATTACK_STATE =
            SynchedEntityData.defineId(HollowWardenEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> STUNNED =
            SynchedEntityData.defineId(HollowWardenEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> LEFT_ARM_DISABLED =
            SynchedEntityData.defineId(HollowWardenEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> RIGHT_ARM_DISABLED =
            SynchedEntityData.defineId(HollowWardenEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DECOY =
            SynchedEntityData.defineId(HollowWardenEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> INTRO =
            SynchedEntityData.defineId(HollowWardenEntity.class, EntityDataSerializers.INT);
    /** After death: 0 fighting, 1 seated holding the gauntlet, 2 seated empty-handed, 3 rising with it, 4 rising empty (it re-forms). */
    private static final EntityDataAccessor<Integer> CORPSE =
            SynchedEntityData.defineId(HollowWardenEntity.class, EntityDataSerializers.INT);
    /** Ticks since CORPSE last changed (drives the sit-down and stand-up animations). */
    private static final EntityDataAccessor<Integer> CORPSE_T =
            SynchedEntityData.defineId(HollowWardenEntity.class, EntityDataSerializers.INT);
    /** Length of the entrance: rises out of the void, unfolds, roars. */
    public static final int INTRO_TICKS = 80;
    boolean introduced;

    // --- Constants ---
    public static final int PHASE_1 = 0;
    public static final int PHASE_2 = 1;
    public static final float MAX_HP = 1000.0f;
    public static final float PHASE_THRESHOLD = 500.0f;
    public static final float ARENA_RADIUS = 24.0f;
    public static final double DETECTION_RANGE = 48.0;

    // Attack state IDs (synced to client for renderer)
    public static final int ATK_NONE = 0;
    public static final int ATK_GRASP = 1;
    public static final int ATK_LAMENT = 2;
    public static final int ATK_ECHO_STEP = 3;
    public static final int ATK_GAZE = 4;
    public static final int ATK_RENDING_GRASP = 5;
    public static final int ATK_SHATTER_LAMENT = 6;
    public static final int ATK_COLLAPSE_STEP = 7;
    public static final int ATK_UNMAKING_GAZE = 8;
    public static final int ATK_PILLAR_SMASH = 9;
    // the second and third form of each stone (HollowWardenArsenal)
    public static final int ATK_METEOR_LEAP = 10;      // Power
    public static final int ATK_PUPPET_STRINGS = 11;   // Mind
    public static final int ATK_PSYCHIC_LANCES = 12;   // Mind
    public static final int ATK_GRAVITY_WELL = 13;     // Space
    public static final int ATK_MIRROR_LEGION = 14;    // Reality
    public static final int ATK_SOUL_LEGION = 15;      // Soul
    public static final int ATK_REAPER_CHAINS = 16;    // Soul
    public static final int ATK_TEMPEST = 17;          // Time (weather)
    public static final int ATK_REWIND = 18;           // Time

    /** Which stone an attack belongs to: 1 power, 2 mind, 3 space, 4 reality, 5 soul, 6 time, 0 none. */
    public static int stone(int atk) {
        return switch (atk) {
            case ATK_GRASP, ATK_PILLAR_SMASH, ATK_METEOR_LEAP -> 1;
            case ATK_LAMENT, ATK_PUPPET_STRINGS, ATK_PSYCHIC_LANCES -> 2;
            case ATK_ECHO_STEP, ATK_COLLAPSE_STEP, ATK_GRAVITY_WELL -> 3;
            case ATK_GAZE, ATK_UNMAKING_GAZE, ATK_MIRROR_LEGION -> 4;
            case ATK_RENDING_GRASP, ATK_SOUL_LEGION, ATK_REAPER_CHAINS -> 5;
            case ATK_SHATTER_LAMENT, ATK_TEMPEST, ATK_REWIND -> 6;
            default -> 0;
        };
    }
    private static final int[] STONE_RGB = {0xC4956A, 0xA040FF, 0xFFD040, 0x3C8CFF, 0xFF2E2E, 0xFF8A20, 0x40FF70};

    // Regional hitbox multipliers
    public static final float HIT_CHEST = 2.0f;
    public static final float HIT_HEAD = 1.5f;
    public static final float HIT_ARM = 1.0f;
    public static final float HIT_VOID = 0.5f;

    // Phase transition timing
    public static final int TRANSITION_TICKS = 120; // 6 s: kneels, rises, the six stones tear out, orbit and slam back in
    /** The stones tear out and the body bursts at 172; loot at 176. */
    public static final int BLAST_TICKS = 200;

    /** Then the body drifts to the throne and sits: the death ends there (it stays, seated). */
    public static final int DEATH_TICKS = 196;
    /** The throw into the throne; standing up from it before walking off. */
    public static final int SIT_TICKS = 14, RISE_STAND = 44;
    private int transitionTimer = 0;

    // Arena anchor (set on spawn or first tick)
    @Nullable
    private BlockPos arenaCenter;
    /** The altar it was called at; the arena centre drifts (it sits on the altar column), this does not. */
    @Nullable private BlockPos altarTop;

    // Boss bar
    private final ServerBossEvent bossEvent = new ServerBossEvent(
            getDisplayName(), BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.PROGRESS);

    // Cooldown tracking (no cooldown per mod rules, but attack pacing for gameplay)
    private int attackCooldown = 0;
    private static final int MIN_ATTACK_INTERVAL_P1 = 240; // ~12s
    private static final int MIN_ATTACK_INTERVAL_P2 = 160; // ~8s

    // Head stun counter
    private int headHitCount = 0;
    private int stunTimer = 0;

    public HollowWardenEntity(EntityType<? extends HollowWardenEntity> type, Level level) {
        super(type, level);
        setPersistenceRequired();
        xpReward = 500;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, MAX_HP)
                .add(Attributes.ATTACK_DAMAGE, 25.0)
                .add(Attributes.MOVEMENT_SPEED, 0.22)
                .add(Attributes.FOLLOW_RANGE, 64.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.8)
                .add(Attributes.STEP_HEIGHT, 2.0)
                .add(Attributes.ARMOR, 10.0);
    }

    // =========================================================================
    // Registration & Data Sync
    // =========================================================================

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(PHASE, PHASE_1);
        builder.define(TRANSITIONING, false);
        builder.define(ATTACK_STATE, ATK_NONE);
        builder.define(STUNNED, false);
        builder.define(LEFT_ARM_DISABLED, false);
        builder.define(RIGHT_ARM_DISABLED, false);
        builder.define(INTRO, 0);
        builder.define(DECOY, false);
        builder.define(CORPSE, 0);
        builder.define(CORPSE_T, 0);
    }

    // ---------------------------------------------------------------- Mirror Legion (Reality): it splits into three
    // smaller copies; the two false ones fight too, and shatter at the first touch. Hitting the true one ends it.
    public boolean isDecoy() { return entityData.get(DECOY); }
    public int corpseState() { return entityData.get(CORPSE); }
    public int corpseTicks() { return entityData.get(CORPSE_T); }
    /** Whether the gauntlet is on its hand right now (seated, or re-formed while it stands up). */
    public boolean holdsGauntlet() {
        int c = corpseState();
        return c == 0 || c == 1 || c == 3 || c == 5 || (c == 4 && corpseTicks() >= 34);
    }
    @Nullable java.util.UUID decoyOwner;
    int decoyLife, legionLeft;
    /** Damage scale for everything it deals: the false copies hit for less. */
    float dmgScale() { return isDecoy() ? 0.4F : 1F; }
    void setDecoyFlag() { entityData.set(DECOY, true); }
    void copyPhase(HollowWardenEntity from) { entityData.set(PHASE, from.getPhase()); }
    /** Test hook: /data merge entity <warden> {ForceAttack:14} makes the next attack that one. */
    int forceAttack;

    /** Ticks left of the entrance (0 = over). */
    public int introLeft() {
        return entityData.get(INTRO);
    }

    public boolean isStunned() {
        return entityData.get(STUNNED);
    }

    public boolean isLeftArmDisabled() {
        return entityData.get(LEFT_ARM_DISABLED);
    }

    public boolean isRightArmDisabled() {
        return entityData.get(RIGHT_ARM_DISABLED);
    }

    public void setLeftArmDisabled(boolean disabled) {
        entityData.set(LEFT_ARM_DISABLED, disabled);
    }

    public void setRightArmDisabled(boolean disabled) {
        entityData.set(RIGHT_ARM_DISABLED, disabled);
    }

    // =========================================================================
    // Save / Load
    // =========================================================================

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Phase", getPhase());
        tag.putBoolean("Transitioning", isTransitioning());
        if (arenaCenter != null) {
            tag.putInt("ArenaX", arenaCenter.getX());
            tag.putInt("ArenaY", arenaCenter.getY());
            tag.putInt("ArenaZ", arenaCenter.getZ());
        }
        if (altarTop != null) {
            tag.putLong("AltarTop", altarTop.asLong());
        }
        tag.putInt("HeadHits", headHitCount);
        tag.putBoolean("LeftArmDisabled", isLeftArmDisabled());
        tag.putBoolean("RightArmDisabled", isRightArmDisabled());
        tag.putBoolean("Introduced", introduced || introLeft() > 0);
        int c = corpseState();
        if (c != 0) tag.putInt("Corpse", c == 3 || c == 5 ? 1 : (c == 4 ? 2 : c));   // a rise cut by a restart waits for the next rite
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        entityData.set(PHASE, tag.getInt("Phase"));
        entityData.set(TRANSITIONING, tag.getBoolean("Transitioning"));
        if (tag.contains("ArenaX")) {
            arenaCenter = new BlockPos(tag.getInt("ArenaX"), tag.getInt("ArenaY"), tag.getInt("ArenaZ"));
        }
        if (tag.contains("AltarTop")) altarTop = BlockPos.of(tag.getLong("AltarTop"));
        headHitCount = tag.getInt("HeadHits");
        entityData.set(LEFT_ARM_DISABLED, tag.getBoolean("LeftArmDisabled"));
        entityData.set(RIGHT_ARM_DISABLED, tag.getBoolean("RightArmDisabled"));
        introduced = tag.getBoolean("Introduced");
        if (tag.contains("ForceAttack")) forceAttack = tag.getInt("ForceAttack");
        entityData.set(CORPSE, tag.getInt("Corpse"));
        entityData.set(CORPSE_T, SIT_TICKS);
        updateBossBar();
    }

    // =========================================================================
    // AI Goals
    // =========================================================================

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new PhaseTransitionGoal(this));
        goalSelector.addGoal(1, new WardenAttackGoal(this));
        goalSelector.addGoal(2, new PursueGoal(this));
        goalSelector.addGoal(3, new ArenaReturnGoal(this));
        goalSelector.addGoal(4, new LookAtPlayerGoal(this, Player.class, 48.0f));
        goalSelector.addGoal(5, new RandomLookAroundGoal(this));

        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    // =========================================================================
    // Tick
    // =========================================================================

    @Override
    public void tick() {
        if (corpseState() != 0) {
            super.tick();
            setDeltaMovement(Vec3.ZERO);
            if (level().isClientSide) deathTime = 0;
            else tickCorpse();
            return;
        }
        super.tick();

        if (!level().isClientSide && isDecoy()) {
            runPending();
            tickFrozen();
            Entity owner = decoyOwner == null ? null : ((net.minecraft.server.level.ServerLevel) level()).getEntity(decoyOwner);
            if (--decoyLife <= 0 || !(owner instanceof HollowWardenEntity o) || !o.isAlive() || o.legionLeft <= 0) HollowWardenArsenal.shatter(this, false);
            return;
        }
        if (!level().isClientSide) {
            updateBossBar();
            runPending();
            if (legionLeft > 0 && --legionLeft == 0) HollowWardenArsenal.endLegion(this);
            if (!introduced) {
                introduced = true;
                startIntro();
            }
            if (introLeft() <= 0 && !isDeadOrDying() && getTarget() != null && !isTransitioning()) {
                if (!lastSaid && getHealth() < getMaxHealth() * 0.25F) { lastSaid = true; say("last", 80); }
                else if (tickCount - voiceAt > 520 && getAttackState() == ATK_NONE && random.nextInt(40) == 0) say("taunt" + (1 + random.nextInt(4)), 90);
            }
            if (introLeft() > 0) {
                entityData.set(INTRO, introLeft() - 1);
                getNavigation().stop();
            }

            // Set arena center on first tick if not set
            // the arena centre is where it first stands, never a point in the air (a /summon in mid-air used to make
            // the rift-back below bounce it forever); a centre saved in the air is dropped onto the ground under it
            if (arenaCenter == null && onGround()) arenaCenter = blockPosition();
            if (arenaCenter != null && tickCount % 20 == 0) arenaCenter = groundUnder(arenaCenter);
            tickFrozen();
            // never lost: fell out of the arena or got pushed far away -> rifts back to the centre
            if (arenaCenter != null && tickCount % 10 == 0 && !isDeadOrDying()) {
                Vec3 c = Vec3.atBottomCenterOf(arenaCenter);
                double hd = Math.hypot(getX() - c.x, getZ() - c.z);
                if (getY() < c.y - 8 || getY() < level().getMinBuildHeight() + 2 || hd > ARENA_RADIUS * 2.5) {
                    particle(net.minecraft.core.particles.ParticleTypes.REVERSE_PORTAL, position().add(0, 4, 0), 120, 1.5, 0.4);
                    teleportTo(c.x, c.y, c.z);
                    setDeltaMovement(Vec3.ZERO);
                    sfx(HollowWardenSounds.SPACE_BLINK.get(), 4.0F, 0.8F);
                    particle(net.minecraft.core.particles.ParticleTypes.PORTAL, c.add(0, 6, 0), 160, 1.5, 1.2);
                }
            }

            // Phase check
            if (!isTransitioning() && getPhase() == PHASE_1 && getHealth() <= PHASE_THRESHOLD) {
                startPhaseTransition();
            }

            // Stun timer
            if (stunTimer > 0) {
                stunTimer--;
                entityData.set(STUNNED, true);
                if (stunTimer <= 0) {
                    entityData.set(STUNNED, false);
                    entityData.set(ATTACK_STATE, ATK_NONE);
                }
            }

            // Attack cooldown
            if (attackCooldown > 0) {
                attackCooldown--;
            }
        }
    }

    // heavy footfalls: one every ~2.4 blocks walked, a deep thud and a burst of the block it stands on
    @Override
    protected float nextStep() {
        return this.moveDist + 4.4F;                // one footfall per stride of the 3.5x legs
    }

    @Override
    protected void playStepSound(BlockPos pos, net.minecraft.world.level.block.state.BlockState state) {
        playSound(BossSounds.t(BossSounds.Theme.HOLLOW, SoundEvents.WARDEN_STEP), 3.0F, 0.5F + random.nextFloat() * 0.1F);
        playSound(BossSounds.t(BossSounds.Theme.HOLLOW, SoundEvents.RAVAGER_STEP), 1.6F, 0.55F);
        if (level() instanceof net.minecraft.server.level.ServerLevel sl && !state.isAir())
            sl.sendParticles(new net.minecraft.core.particles.BlockParticleOption(net.minecraft.core.particles.ParticleTypes.BLOCK, state),
                    getX(), getY() + 0.1, getZ(), 16, 1.0, 0.05, 1.0, 0.12);
    }

    /** The first standable spot at or below pos (up to 48 blocks down); pos itself if nothing solid is found. */
    private BlockPos groundUnder(BlockPos pos) {
        BlockPos.MutableBlockPos m = pos.mutable();
        for (int i = 0; i < 48 && m.getY() > level().getMinBuildHeight(); i++, m.move(0, -1, 0)) {
            if (!level().getBlockState(m.below()).getCollisionShape(level(), m.below()).isEmpty()
                    && level().getBlockState(m).getCollisionShape(level(), m).isEmpty()) return m.immutable();
        }
        return pos;
    }

    @Override
    public void aiStep() {
        if (stunTimer > 0) {
            // Frozen during stun
            getNavigation().stop();
            super.aiStep();
            return;
        }
        super.aiStep();
    }

    // =========================================================================
    // Phase System
    // =========================================================================

    public int getPhase() {
        return entityData.get(PHASE);
    }

    public boolean isTransitioning() {
        return entityData.get(TRANSITIONING);
    }

    public int getAttackState() {
        return entityData.get(ATTACK_STATE);
    }

    public void setAttackState(int state) {
        entityData.set(ATTACK_STATE, state);
        String line = switch (state) {
            case ATK_METEOR_LEAP -> "meteor"; case ATK_PUPPET_STRINGS -> "strings"; case ATK_PSYCHIC_LANCES -> "lance";
            case ATK_GRAVITY_WELL -> "gravity"; case ATK_MIRROR_LEGION -> "mirror"; case ATK_SOUL_LEGION -> "legion";
            case ATK_REAPER_CHAINS -> "chains"; case ATK_TEMPEST -> "tempest"; case ATK_REWIND -> "rewind";
            default -> null;
        };
        if (line != null && tickCount - voiceAt > 140) say(line, 50);
    }

    // ---- voice: a dry, close whisper; never from the copies
    private int voiceAt = -1000;
    private boolean lastSaid;
    private void say(String line, int life) {
        if (level().isClientSide || isDecoy()) return;
        BossVoice.say(this, "hollow_warden", line, 0xC4956A, BossVoice.STYLE_CALM, life);
        voiceAt = tickCount;
    }

    private void startPhaseTransition() {
        if (legionLeft > 0) { legionLeft = 0; HollowWardenArsenal.endLegion(this); }
        entityData.set(TRANSITIONING, true);
        entityData.set(ATTACK_STATE, ATK_NONE);
        transitionTimer = TRANSITION_TICKS;
        getNavigation().stop();
        pending.clear();
        // the residue of all six stones tears loose at once
        later(12, () -> say("phase2", 110));
        sfx(HollowWardenSounds.PHASE_CHOIR.get(), 6.0F, 1.0F);
        sfx(BossSounds.t(BossSounds.Theme.HOLLOW, SoundEvents.WITHER_SPAWN), 4.0F, 0.6F);
        sfx(BossSounds.t(BossSounds.Theme.HOLLOW, SoundEvents.WARDEN_EMERGE), 4.0F, 0.5F);
        int[] gems = {0xA040FF, 0xFFD040, 0x3C8CFF, 0xFF2E2E, 0xFF8A20, 0x40FF70};
        // 0-20: it buckles to one knee, the core cracks
        later(4, () -> { sfx(BossSounds.t(BossSounds.Theme.HOLLOW, SoundEvents.ANVIL_LAND), 3.0F, 0.4F); particle(net.minecraft.core.particles.ParticleTypes.LARGE_SMOKE, position(), 80, 3.0, 0.05); });
        // 24-84: rises, one stone tears out of the gauntlet every 10 ticks
        for (int g = 0; g < 6; g++) {
            int gg = g;
            later(24 + g * 10, () -> {
                sfx(BossSounds.t(BossSounds.Theme.HOLLOW, SoundEvents.BELL_BLOCK), 4.0F, 0.5F + gg * 0.1F);
                sfx(BossSounds.t(BossSounds.Theme.HOLLOW, SoundEvents.AMETHYST_BLOCK_BREAK), 4.0F, 0.6F);
                sparks(core(), gems[gg], 140, 1.5, 0.9);
                dust(core().add(0, 2, 0), gems[gg], 3.5F, 60, 1.0, 0.4);
                particle(net.minecraft.core.particles.ParticleTypes.FLASH, core(), 1, 0, 0);
            });
        }
        for (int k = 20; k < 96; k += 4) {
            int kk = k;
            later(k, () -> {
                ring(position(), 3 + (kk % 24) / 2.0, gems[(kk / 4) % 6], 50);
                particle(net.minecraft.core.particles.ParticleTypes.REVERSE_PORTAL, core(), 30, 4.0, 0.3);
            });
        }
        // 90-110: the stones slam back in; it convulses, light pours out of the cracks
        later(90, () -> { sfx(HollowWardenSounds.CHARGE_POWER.get(), 5.0F, 0.6F); sfx(BossSounds.t(BossSounds.Theme.HOLLOW, SoundEvents.WARDEN_SONIC_CHARGE), 4.0F, 0.5F); });
        for (int k = 96; k < 116; k += 3) {
            int kk = k;
            later(k, () -> { for (int g = 0; g < 6; g++) sparks(core(), gems[g], 25, 0.6, 1.2); });
        }
        later(TRANSITION_TICKS - 2, () -> {
            sfx(HollowWardenSounds.GEM_SHATTER.get(), 6.0F, 1.0F);
            sfx(BossSounds.t(BossSounds.Theme.HOLLOW, SoundEvents.WARDEN_ROAR), 4.0F, 0.45F);
            particle(net.minecraft.core.particles.ParticleTypes.EXPLOSION_EMITTER, core(), 3, 2.0, 0);
            for (Player p : playersIn(position(), 16)) {
                Vec3 out = p.position().subtract(position()).multiply(1, 0, 1).normalize();
                p.push(out.x * 2.2, 0.9, out.z * 2.2);
                p.hurtMarked = true;
                p.hurt(hit(), dmgScale() * 8.0F);
            }
        });
    }

    private void completePhaseTransition() {
        entityData.set(PHASE, PHASE_2);
        entityData.set(TRANSITIONING, false);
        entityData.set(ATTACK_STATE, ATK_NONE);
        // Speed boost in phase 2 (+50%)
        getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.28);
    }

    // =========================================================================
    // Damage Handling & Regional Hitboxes
    // =========================================================================

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (corpseState() != 0) return false;
        if (source.is(DamageTypeTags.IS_FIRE)) return false; // Fire immune
        if (isDecoy()) {
            if (!level().isClientSide && source.getEntity() instanceof Player) HollowWardenArsenal.shatter(this, true);
            return false;
        }
        if (legionLeft > 0 && !level().isClientSide && source.getEntity() instanceof Player) {
            legionLeft = 0;
            HollowWardenArsenal.endLegion(this);
        }
        if (isTransitioning()) return false; // Invulnerable during transition
        if (introLeft() > 0) return false;
        if (stunTimer > 0 && source.getEntity() instanceof Player) {
            // Bonus damage window during stun
            amount *= 1.5f;
        }

        // Regional hitbox detection based on hit position relative to entity
        float multiplier = computeHitMultiplier(source);
        float scaledDamage = amount * multiplier;

        boolean result = super.hurt(source, scaledDamage);

        if (result && !level().isClientSide) {
            // Head stun mechanic: every 5th head hit stuns
            if (multiplier >= HIT_HEAD - 0.01f) {
                headHitCount++;
                if (headHitCount % 5 == 0) {
                    stunTimer = 20; // 1 second stun
                    entityData.set(ATTACK_STATE, ATK_NONE);
                    headHitCount = 0;
                }
            }
        }

        return result;
    }

    /**
     * Determines which regional hitbox was struck based on the damage source position
     * relative to the Warden's bounding box.
     */
    private float computeHitMultiplier(DamageSource source) {
        Entity attacker = source.getEntity();
        if (attacker == null) return HIT_ARM; // Default for indirect damage

        Vec3 hitPos = source.getSourcePosition();
        if (hitPos == null) {
            hitPos = attacker.position();
        }

        AABB bb = getBoundingBox();
        double relY = (hitPos.y - bb.minY) / (bb.maxY - bb.minY);
        double centerX = (bb.minX + bb.maxX) / 2.0;
        double centerZ = (bb.minZ + bb.maxZ) / 2.0;
        double dx = hitPos.x - centerX;
        double dz = hitPos.z - centerZ;
        double horizDist = Math.sqrt(dx * dx + dz * dz);

        // Chest core: middle of body, close to center axis
        if (relY > 0.35 && relY < 0.65 && horizDist < 1.5) {
            return HIT_CHEST;
        }
        // Head: top 15% of bounding box
        if (relY > 0.85) {
            return HIT_HEAD;
        }
        // Void trail: bottom 20%
        if (relY < 0.20) {
            return HIT_VOID;
        }
        // Arms: everything else at mid-height, outer region
        return HIT_ARM;
    }

    @Override
    public boolean isInvulnerableTo(DamageSource source) {
        if (source.is(DamageTypeTags.IS_FIRE)) return true;
        if (source.is(DamageTypeTags.IS_FALL)) return true;
        return super.isInvulnerableTo(source);
    }

    @Override
    public void knockback(double strength, double x, double z) {
        // 80% knockback reduction
        super.knockback(strength * 0.2, x, z);
    }

    // =========================================================================
    // Death
    // =========================================================================

    private DamageSource deathCause;
    private boolean lootDropped;

    @Override
    public void die(DamageSource cause) {
        super.die(cause);
        if (!level().isClientSide) {
            bossEvent.setProgress(0.0f);
            pending.clear();
            entityData.set(ATTACK_STATE, ATK_NONE);
            frozen.clear();
        }
    }

    @Override
    public boolean killedEntity(net.minecraft.server.level.ServerLevel l, LivingEntity victim) {
        if (victim instanceof net.minecraft.world.entity.player.Player p && !isDecoy()) {
            StoneBossLedger.get(l.getServer()).addKill("hollow_warden", p.getGameProfile().getName());
            later(12, () -> say(random.nextBoolean() ? "kill1" : "kill2", 70));
        }
        return super.killedEntity(l, victim);
    }

    /** Loot waits for the end of the death sequence (see tickDeath). */
    @Override
    protected void dropAllDeathLoot(net.minecraft.server.level.ServerLevel level, DamageSource source) {
        if (isDecoy()) return;
        deathCause = source;
    }

    /**
     * Death: it wails and freezes, the six stones are torn out of it one by one and fly into the sky, it sinks
     * to its knees while black ash rises, everything is sucked into the core, silence, then it detonates
     * into light and the gauntlet falls where its heart was.
     */
    @Override
    protected void tickDeath() {
        if (isDecoy()) { remove(RemovalReason.KILLED); return; }
        ++deathTime;
        setDeltaMovement(Vec3.ZERO);
        if (level().isClientSide) return;
        int t = deathTime;
        int[] gems = {0xA040FF, 0xFFD040, 0x3C8CFF, 0xFF2E2E, 0xFF8A20, 0x40FF70};
        if (t == 1) {
            say("death", 120);
            sfx(HollowWardenSounds.ROAR_LAYER.get(), 6.0F, 0.6F);
            sfx(HollowWardenSounds.DEATH_TOLL.get(), 8.0F, 1.0F);
            sfx(BossSounds.t(BossSounds.Theme.HOLLOW, SoundEvents.WARDEN_DEATH), 4.0F, 0.4F);
            sfx(BossSounds.t(BossSounds.Theme.HOLLOW, SoundEvents.WITHER_DEATH), 2.0F, 0.5F);
        }
        if (t >= 10 && t <= 76 && (t - 10) % 12 == 0) {                         // the stones tear out
            int g = (t - 10) / 12;
            sfx(BossSounds.t(BossSounds.Theme.HOLLOW, SoundEvents.BELL_BLOCK), 5.0F, 0.45F + g * 0.08F);
            sfx(HollowWardenSounds.IMPACT_POWER.get(), 3.0F, 1.4F);
            sparks(core(), gems[g], 200, 1.2, 1.1);
            particle(net.minecraft.core.particles.ParticleTypes.FLASH, core(), 1, 0, 0);
        }
        if (t > 10 && t < 140 && t % 2 == 0) {                                  // black ash and souls rising
            particle(net.minecraft.core.particles.ParticleTypes.LARGE_SMOKE, position().add(0, 3, 0), 12, 2.5, 0.06);
            dust(position().add(0, 5 + random.nextDouble() * 6, 0), 0x140A12, 3.5F, 10, 2.0, 0.02);
            if (t % 6 == 0) particle(net.minecraft.core.particles.ParticleTypes.SOUL, position().add(0, 4, 0), 10, 3.0, 0.05);
        }
        if (t == 84) { sfx(BossSounds.t(BossSounds.Theme.HOLLOW, SoundEvents.ANVIL_LAND), 4.0F, 0.35F); particle(net.minecraft.core.particles.ParticleTypes.EXPLOSION, position(), 6, 3.0, 0); debris(position(), 200, 4.0); }
        if (t == 140) { sfx(HollowWardenSounds.SPACE_CHARGE.get(), 6.0F, 0.5F); sfx(BossSounds.t(BossSounds.Theme.HOLLOW, SoundEvents.BEACON_DEACTIVATE), 5.0F, 0.4F); }
        if (t > 140 && t < 170) particle(net.minecraft.core.particles.ParticleTypes.REVERSE_PORTAL, core(), 40, 6.0, 0.6);
        if (t == 172) {                                                          // detonation
            sfx(HollowWardenSounds.GEM_SHATTER.get(), 8.0F, 0.8F);
            sfx(BossSounds.t(BossSounds.Theme.HOLLOW, SoundEvents.GENERIC_EXPLODE), 6.0F, 0.4F);
            sfx(BossSounds.t(BossSounds.Theme.HOLLOW, SoundEvents.TOTEM_USE), 3.0F, 0.5F);
            particle(net.minecraft.core.particles.ParticleTypes.EXPLOSION_EMITTER, core(), 4, 2.5, 0);
            particle(net.minecraft.core.particles.ParticleTypes.FLASH, core(), 3, 1.0, 0);
            for (int g = 0; g < 6; g++) sparks(core(), gems[g], 120, 3.0, 1.4);
            particle(net.minecraft.core.particles.ParticleTypes.END_ROD, core(), 200, 1.0, 0.8);
            for (int r = 4; r <= 28; r += 4) ring(position(), r, 0xFFFFFF, r * 8);
        }
        if (t == 176 && !lootDropped && level() instanceof net.minecraft.server.level.ServerLevel sl) {
            lootDropped = true;
            DamageSource src = deathCause != null ? deathCause : damageSources().generic();
            super.dropAllDeathLoot(sl, src);
            BossDiary.drop(sl, "hollow_warden", core());
            for (var pl : sl.getEntitiesOfClass(net.minecraft.world.entity.player.Player.class, getBoundingBox().inflate(64), pl -> !pl.isSpectator()))
                com.infinitystones.tensura.residue.Residues.hollowReward(pl);
            HollowWardenRitual.markRelics(sl, core(), 6.0);
        }
        if (t >= DEATH_TICKS) startWalk();
    }

    @Nullable private HollowThrone.Seat seat;
    private int raised = HollowThrone.TOP + 1;                    // throne layers already up
    @Nullable private Vec3 riseTo, throwFrom;
    private final java.util.ArrayList<Vec3> path = new java.util.ArrayList<>();

    private BlockPos altarNear(net.minecraft.server.level.ServerLevel sl) {
        if (altarTop != null && HollowWardenRitual.isAltar(sl, altarTop)) return altarTop;
        BlockPos c = arenaCenter != null ? arenaCenter : blockPosition();
        // the temple repeats the altar's block pattern under the floor: only an altar open to the room counts
        BlockPos best = null;
        for (BlockPos p : BlockPos.betweenClosed(c.offset(-8, -6, -8), c.offset(8, 14, 8)))
            if (HollowWardenRitual.isAltar(sl, p) && sl.getBlockState(p.above()).getCollisionShape(sl, p.above()).isEmpty()
                    && (best == null || p.distSqr(c) < best.distSqr(c))) best = p.immutable();
        return best != null ? best : c.above(2);
    }

    /** End of the blast: the dead thing gets up and staggers to its throne (state 5). */
    private void startWalk() {
        dead = false;
        deathTime = 0;
        setHealth(getMaxHealth());
        setNoAi(true);
        setNoGravity(true);
        setPersistenceRequired();
        setTarget(null);
        entityData.set(PHASE, PHASE_1);
        entityData.set(TRANSITIONING, false);
        setLeftArmDisabled(false);
        setRightArmDisabled(false);
        bossEvent.removeAllPlayers();
        BlockPos altar = level() instanceof net.minecraft.server.level.ServerLevel sl ? altarNear(sl) : blockPosition();
        seat = level() instanceof net.minecraft.server.level.ServerLevel sl ? HollowThrone.place(sl, altar) : null;
        if (seat == null) seat = new HollowThrone.Seat(position(), getYRot(), position(), blockPosition(), Direction.NORTH, true);
        raised = seat.ready() ? HollowThrone.TOP + 1 : 0;
        route(position(), seat.front(), Vec3.atBottomCenterOf(altar));
        com.infinitystones.tensura.InfinityStones.LOGGER.debug("[throne] walk from {} via {} to seat {}", position(), path, seat.pos());
        entityData.set(CORPSE, 5);
        entityData.set(CORPSE_T, 0);
    }

    /** A straight walk, stepping around the altar when it stands in the way. */
    private void route(Vec3 from, Vec3 to, Vec3 altar) {
        path.clear();
        Vec3 d = to.subtract(from).multiply(1, 0, 1);
        double len = d.length();
        if (len > 1) {
            Vec3 a = altar.subtract(from).multiply(1, 0, 1);
            double along = Mth.clamp(a.dot(d) / (len * len), 0, 1);
            Vec3 closest = from.add(d.scale(along));
            if (closest.multiply(1, 0, 1).distanceTo(altar.multiply(1, 0, 1)) < 4.5 && along > 0.05 && along < 0.95) {
                Vec3 side = new Vec3(-d.z, 0, d.x).normalize();
                if (side.dot(closest.subtract(altar)) < 0) side = side.scale(-1);
                path.add(altar.add(side.scale(6.5)).with(net.minecraft.core.Direction.Axis.Y, Mth.lerp(along, from.y, to.y)));
            }
        }
        path.add(to);
    }

    /** Puts up the next throne layer (all the rest when finish), with stone grinding and dust. */
    private void raiseThrone(boolean finish) {
        if (seat == null || raised > HollowThrone.TOP || !(level() instanceof net.minecraft.server.level.ServerLevel sl)) return;
        do {
            HollowThrone.raise(sl, seat, raised);
            Vec3 at = Vec3.atBottomCenterOf(seat.base()).add(0, raised, 0);
            sl.playSound(null, at.x, at.y, at.z, SoundEvents.DEEPSLATE_BRICKS_PLACE, net.minecraft.sounds.SoundSource.HOSTILE, 1.6F, 0.5F + raised * 0.03F);
            if (raised % 3 == 0) sl.playSound(null, at.x, at.y, at.z, SoundEvents.GRINDSTONE_USE, net.minecraft.sounds.SoundSource.HOSTILE, 1.0F, 0.4F);
            sl.sendParticles(net.minecraft.core.particles.ParticleTypes.LARGE_SMOKE, at.x, at.y, at.z, 10, 2.5, 0.3, 2.5, 0.01);
            sl.sendParticles(net.minecraft.core.particles.ParticleTypes.SOUL, at.x, at.y + 0.5, at.z, 4, 2.0, 0.3, 2.0, 0.02);
            raised++;
        } while (finish && raised <= HollowThrone.TOP);
    }

    /** One stride along the path; true once at its end. */
    private boolean walk(int ct) {
        if (path.isEmpty()) return true;
        Vec3 next = path.get(0);
        Vec3 d = next.subtract(position());
        double flat = Math.sqrt(d.x * d.x + d.z * d.z);
        double step = 0.17 * (0.55 + 0.45 * Math.abs(Mth.sin(ct * 0.21F)));     // a limp: lurch, drag, lurch
        noPhysics = true;
        if (flat <= step) { setPos(next.x, next.y, next.z); path.remove(0); return path.isEmpty(); }
        setPos(getX() + d.x / flat * step, getY() + d.y * step / flat, getZ() + d.z / flat * step);
        float want = (float) (Mth.atan2(d.z, d.x) * Mth.RAD_TO_DEG) - 90F;
        setYRot(Mth.rotLerp(0.25F, getYRot(), want));
        yBodyRot = yHeadRot = getYRot();
        if (ct % 14 == 0) sfx(BossSounds.t(BossSounds.Theme.HOLLOW, SoundEvents.NETHERITE_BLOCK_STEP), 2.5F, 0.4F);
        return false;
    }

    private void tickCorpse() {
        int c = corpseState(), ct = corpseTicks();
        if (ct < 4000) entityData.set(CORPSE_T, ct + 1);
        if (c == 5) {                                             // staggering to the throne
            if (ct == 2) sfx(HollowWardenSounds.ROAR_LAYER.get(), 2.0F, 0.35F);
            if (ct >= 10 && ct % 3 == 0) raiseThrone(false);      // the throne grows out of the floor as it limps over
            if (ct > 30 && walk(ct)) {                            // at its foot: turns and throws itself into it
                raiseThrone(true);
                throwFrom = position();
                entityData.set(CORPSE, 1);
                entityData.set(CORPSE_T, 0);
            }
            return;
        }
        if ((c == 1 || c == 2) && ct <= SIT_TICKS && seat != null && throwFrom != null) {
            float k = Mth.clamp(ct / (float) SIT_TICKS, 0F, 1F);
            float e = 1F - (1F - k) * (1F - k) * (1F - k);       // drops hard
            Vec3 p = throwFrom.lerp(seat.pos(), e).add(0, Mth.sin(k * Mth.PI) * 1.2, 0);
            setPos(p.x, p.y, p.z);
            setYRot(Mth.rotLerp(Math.min(1F, k * 1.6F), getYRot(), seat.yaw()));
            yBodyRot = yHeadRot = getYRot();
            if (ct == SIT_TICKS) {
                noPhysics = false;
                moveTo(seat.pos().x, seat.pos().y, seat.pos().z, seat.yaw(), 0F);
                yBodyRot = yHeadRot = seat.yaw();
                sfx(BossSounds.t(BossSounds.Theme.HOLLOW, SoundEvents.ANVIL_LAND), 3.0F, 0.3F);
                sfx(BossSounds.t(BossSounds.Theme.HOLLOW, SoundEvents.CHAIN_BREAK), 2.0F, 0.4F);
                particle(net.minecraft.core.particles.ParticleTypes.LARGE_SMOKE, position().add(0, 1, 0), 30, 1.5, 0.02);
                particle(net.minecraft.core.particles.ParticleTypes.ASH, position().add(0, 3, 0), 40, 2.0, 0.02);
                throwFrom = null;
            }
        }
        if ((c == 1 || c == 2) && tickCount % 40 == 0)
            particle(net.minecraft.core.particles.ParticleTypes.ASH, position().add(0, 3, 0), 6, 1.5, 0.01);
        if (c == 4 && ct == 34) {                                 // the gauntlet re-forms on its hand
            sfx(HollowWardenSounds.GEM_SHATTER.get(), 2.0F, 1.6F);
            sfx(BossSounds.t(BossSounds.Theme.HOLLOW, SoundEvents.BEACON_POWER_SELECT), 2.0F, 0.6F);
            int[] gems = {0xA040FF, 0xFFD040, 0x3C8CFF, 0xFF2E2E, 0xFF8A20, 0x40FF70};
            for (int g = 0; g < 6; g++) sparks(position().add(0, 3, 0), gems[g], 20, 0.8, 0.3);
        }
        if (c == 3 || c == 4) {                                   // woken: stands, steps off the dais, walks back to the altar
            if (ct == 4) { sfx(HollowWardenSounds.ROAR_LAYER.get(), 3.0F, 0.5F); sfx(BossSounds.t(BossSounds.Theme.HOLLOW, SoundEvents.CHAIN_BREAK), 3.0F, 0.5F); }
            if (ct == RISE_STAND) {
                noPhysics = true;
                Vec3 front = seat != null ? seat.front() : position().add(Vec3.directionFromRotation(0, getYRot()).scale(5));
                path.clear();
                path.add(front);
                if (riseTo != null) path.add(riseTo);
            }
            if (ct > RISE_STAND && walk(ct)) finishRise();
        }
    }


    @Nullable private BlockPos riseArena;

    /** The rite wakes the seated body: it stands, the gauntlet re-forms if someone took it, it returns to the altar. */
    void rise(Vec3 to, BlockPos arena) {

        riseTo = to;
        riseArena = arena;
        entityData.set(CORPSE, corpseState() == 2 ? 4 : 3);
        entityData.set(CORPSE_T, 0);
    }

    private void finishRise() {
        noPhysics = false;
        if (riseTo != null) setPos(riseTo.x, riseTo.y, riseTo.z);
        if (riseArena != null) arenaCenter = riseArena;
        entityData.set(CORPSE, 0);
        entityData.set(CORPSE_T, 0);
        setNoAi(false);
        setNoGravity(false);
        setHealth(getMaxHealth());
        getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.22);
        headHitCount = 0;
        lootDropped = false;
        deathCause = null;
        lastSaid = false;
        introduced = false;                                   // the next tick plays the entrance
        if (level() instanceof net.minecraft.server.level.ServerLevel sl)
            for (ServerPlayer p : sl.players()) if (p.distanceToSqr(this) < 96 * 96) bossEvent.addPlayer(p);
    }

    @Override
    protected net.minecraft.world.InteractionResult mobInteract(Player p, net.minecraft.world.InteractionHand hand) {
        if (corpseState() != 1) return super.mobInteract(p, hand);
        if (!level().isClientSide) {
            net.minecraft.world.item.ItemStack g = new net.minecraft.world.item.ItemStack(com.infinitystones.tensura.registry.ModItems.INFINITY_GAUNTLET.get());
            if (!p.getInventory().add(g)) p.drop(g, false);
            entityData.set(CORPSE, 2);
            entityData.set(CORPSE_T, SIT_TICKS);
            sfx(BossSounds.t(BossSounds.Theme.HOLLOW, SoundEvents.CHAIN_BREAK), 2.0F, 0.6F);
            sfx(BossSounds.t(BossSounds.Theme.HOLLOW, SoundEvents.SOUL_ESCAPE.value()), 3.0F, 0.5F);
            particle(net.minecraft.core.particles.ParticleTypes.SOUL, p.position().add(0, 1, 0), 12, 0.5, 0.05);
        }
        return net.minecraft.world.InteractionResult.sidedSuccess(level().isClientSide);
    }

    @Override
    public boolean isPushable() { return corpseState() == 0 && super.isPushable(); }

    @Override
    protected net.minecraft.world.entity.EntityDimensions getDefaultDimensions(net.minecraft.world.entity.Pose pose) {
        var d = super.getDefaultDimensions(pose);
        return corpseState() == 1 || corpseState() == 2 ? d.scale(2.3F, 0.6F) : d;   // wide enough to reach the knees and chest in front of the seat
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (CORPSE.equals(key)) refreshDimensions();
    }

    // =========================================================================
    // Boss Bar
    // =========================================================================

    @Override
    public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        if (!isDecoy() && corpseState() == 0) bossEvent.addPlayer(player);
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        bossEvent.removePlayer(player);
    }

    private void updateBossBar() {
        bossEvent.setName(getDisplayName());
        bossEvent.setProgress(Mth.clamp(getHealth() / getMaxHealth(), 0.0f, 1.0f));
        bossEvent.setColor(getPhase() == PHASE_2 ? BossEvent.BossBarColor.BLUE : BossEvent.BossBarColor.RED);
    }

    // =========================================================================
    // Arena Awareness
    // =========================================================================

    @Nullable
    public BlockPos getArenaCenter() {
        return arenaCenter;
    }

    public void setArenaCenter(BlockPos pos) {
        this.arenaCenter = pos;
    }

    void setAltar(BlockPos top) {
        this.altarTop = top.immutable();
    }

    public boolean isInArena() {
        if (arenaCenter == null) return true;
        double dist = position().distanceTo(Vec3.atBottomCenterOf(arenaCenter));
        return dist <= ARENA_RADIUS;
    }

    // =========================================================================
    // AI Goal Classes
    // =========================================================================

    /**
     * Handles the phase transition pause: freezes the Warden for 3 seconds,
     * then completes the transition to Phase 2.
     */
    static class PhaseTransitionGoal extends Goal {
        private final HollowWardenEntity warden;

        PhaseTransitionGoal(HollowWardenEntity warden) {
            this.warden = warden;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
        }

        @Override
        public boolean canUse() {
            return warden.isTransitioning();
        }

        @Override
        public void start() {
            warden.transitionTimer = TRANSITION_TICKS;
            warden.getNavigation().stop();
        }

        @Override
        public void tick() {
            warden.transitionTimer--;
            if (warden.transitionTimer <= 0) {
                warden.completePhaseTransition();
            }
        }

        @Override
        public boolean canContinueToUse() {
            return warden.isTransitioning();
        }
    }

    // =========================================================================
    // Gem-remnant combat (CLAUDE 05/12): every attack carries the residue of one stone.
    // Power = purple slam, Mind = yellow scream, Space = blue rift step, Reality = red gaze,
    // Soul = orange drain, Time = green freeze. Visual heavy lifting runs on the client
    // (HollowWardenFx) from the synced attack state; the server owns damage, effects, sound.
    // =========================================================================

    /** Wind-up per attack, shared with the client model (anticipation length). */
    public static int windupTicks(int attack) {
        return switch (attack) {
            case ATK_GRASP -> 16;
            case ATK_LAMENT -> 24;
            case ATK_ECHO_STEP -> 10;
            case ATK_GAZE -> 20;
            case ATK_RENDING_GRASP -> 12;
            case ATK_SHATTER_LAMENT -> 20;
            case ATK_COLLAPSE_STEP -> 8;
            case ATK_UNMAKING_GAZE -> 16;
            case ATK_PILLAR_SMASH -> 30;
            case ATK_METEOR_LEAP -> 20;
            case ATK_PUPPET_STRINGS -> 22;
            case ATK_PSYCHIC_LANCES -> 18;
            case ATK_GRAVITY_WELL -> 18;
            case ATK_MIRROR_LEGION -> 26;
            case ATK_SOUL_LEGION -> 20;
            case ATK_REAPER_CHAINS -> 18;
            case ATK_TEMPEST -> 24;
            case ATK_REWIND -> 16;
            default -> 20;
        };
    }

    /** Telegraph radius drawn on the ground while winding up (client reads this too). */
    public static float telegraphRadius(int attack) {
        return switch (attack) {
            case ATK_GRASP -> 7F;
            case ATK_RENDING_GRASP -> 12F;
            case ATK_LAMENT, ATK_SHATTER_LAMENT -> 20F;
            case ATK_PILLAR_SMASH -> 10F;
            case ATK_ECHO_STEP, ATK_COLLAPSE_STEP -> 5F;
            default -> 0F;
        };
    }

    /** Gem colour of an attack, 0xRRGGBB (TASTE-GUIDE §3). */
    public static int gemColor(int attack) {
        return STONE_RGB[stone(attack)];
    }

    /** Beam direction is frozen when the gaze fires; the sweep is deterministic so client and server agree. */
    public static float gazeYaw(float baseYaw, int attack, float ticksSinceStrike) {
        if (attack != ATK_UNMAKING_GAZE) return baseYaw;
        return baseYaw + Mth.sin(Mth.clamp(ticksSinceStrike / GAZE_TICKS, 0F, 1F) * Mth.PI * 2F) * 45F;
    }
    public static final int GAZE_TICKS = 24;

    // ---------------------------------------------------------------- timed events
    private record Pending(int at, Runnable run) { }
    private final List<Pending> pending = new java.util.ArrayList<>();

    void later(int ticks, Runnable r) {
        pending.add(new Pending(tickCount + ticks, r));
    }

    private void runPending() {
        if (pending.isEmpty()) return;
        List<Pending> due = new java.util.ArrayList<>();
        pending.removeIf(p -> {
            if (p.at() <= tickCount) { due.add(p); return true; }
            return false;
        });
        for (Pending p : due) p.run().run();
    }

    // ---------------------------------------------------------------- sound & particles
    void sfx(net.minecraft.sounds.SoundEvent s, float vol, float pitch) {
        level().playSound(null, getX(), getY() + 6, getZ(), s, net.minecraft.sounds.SoundSource.HOSTILE, vol, pitch);
    }

    void sfx(net.minecraft.core.Holder<net.minecraft.sounds.SoundEvent> s, float vol, float pitch) {
        level().playSound(null, getX(), getY() + 6, getZ(), s, net.minecraft.sounds.SoundSource.HOSTILE, vol, pitch);
    }

    void sfxAt(Vec3 at, net.minecraft.sounds.SoundEvent s, float vol, float pitch) {
        level().playSound(null, at.x, at.y, at.z, s, net.minecraft.sounds.SoundSource.HOSTILE, vol, pitch);
    }

    static org.joml.Vector3f rgb(int c) {
        return new org.joml.Vector3f(((c >> 16) & 255) / 255F, ((c >> 8) & 255) / 255F, (c & 255) / 255F);
    }

    void dust(Vec3 at, int color, float size, int count, double spread, double speed) {
        if (level() instanceof net.minecraft.server.level.ServerLevel sl) {
            sl.sendParticles(new net.minecraft.core.particles.DustParticleOptions(rgb(color), size),
                    at.x, at.y, at.z, count, spread, spread, spread, speed);
        }
    }

    void particle(net.minecraft.core.particles.ParticleOptions o, Vec3 at, int count, double spread, double speed) {
        if (level() instanceof net.minecraft.server.level.ServerLevel sl) {
            sl.sendParticles(o, at.x, at.y, at.z, count, spread, spread * 0.5, spread, speed);
        }
    }

    /** Ring of particles on the ground (server side, seen by everyone). */
    void ring(Vec3 c, double r, int color, int points) {
        for (int i = 0; i < points; i++) {
            double a = i * Math.PI * 2 / points;
            dust(new Vec3(c.x + Math.cos(a) * r, c.y + 0.2, c.z + Math.sin(a) * r), color, 2.2F, 1, 0.05, 0);
        }
    }

    /** Coloured sparks that fade to white as they fly (the stone residue tearing loose). */
    void sparks(Vec3 at, int color, int count, double spread, double speed) {
        if (level() instanceof net.minecraft.server.level.ServerLevel sl) {
            sl.sendParticles(new net.minecraft.core.particles.DustColorTransitionOptions(rgb(color), new org.joml.Vector3f(1F, 0.97F, 0.9F), 1.4F),
                    at.x, at.y, at.z, count, spread, spread, spread, speed);
            sl.sendParticles(new net.minecraft.core.particles.DustParticleOptions(rgb(color), 3.5F),
                    at.x, at.y, at.z, count / 3, spread * 0.6, spread * 0.6, spread * 0.6, speed * 0.5);
        }
    }

    /** Entrance: the void opens under it, it rises folded, unfolds and roars. */
    private void startIntro() {
        entityData.set(INTRO, INTRO_TICKS);
        later(34, () -> say(random.nextBoolean() ? "intro1" : "intro2", 110));
        sfx(BossSounds.t(BossSounds.Theme.HOLLOW, SoundEvents.WARDEN_EMERGE), 4.0F, 0.5F);
        sfx(HollowWardenSounds.INTRO_RISE.get(), 6.0F, 1.0F);
        for (int k = 0; k < INTRO_TICKS - 20; k += 4) {
            int kk = k;
            later(k, () -> {
                ring(position(), 2 + kk * 0.12, 0xC4956A, 40);
                particle(net.minecraft.core.particles.ParticleTypes.LARGE_SMOKE, position().add(0, 0.5, 0), 25, 2.5, 0.05);
                dust(position().add(0, kk * 0.15, 0), 0x2A1E36, 3.0F, 30, 2.0, 0.05);
            });
        }
        later(INTRO_TICKS - 22, () -> sfx(BossSounds.t(BossSounds.Theme.HOLLOW, SoundEvents.WARDEN_HEARTBEAT), 4.0F, 0.5F));
        later(INTRO_TICKS - 14, () -> {
            sfx(HollowWardenSounds.ROAR_LAYER.get(), 6.0F, 0.9F);
            sfx(HollowWardenSounds.IMPACT_POWER.get(), 4.0F, 0.7F);
            sfx(BossSounds.t(BossSounds.Theme.HOLLOW, SoundEvents.WARDEN_ROAR), 4.0F, 0.5F);
            sfx(BossSounds.t(BossSounds.Theme.HOLLOW, SoundEvents.ENDER_DRAGON_GROWL), 3.0F, 0.6F);
            sparks(core(), 0xC4956A, 160, 2.5, 0.6);
            particle(net.minecraft.core.particles.ParticleTypes.EXPLOSION_EMITTER, position(), 2, 1.0, 0);
            for (int r = 3; r <= 18; r += 3) ring(position(), r, 0xC4956A, r * 10);
        });
    }

    /** Chunks of the floor it stands on, thrown up by a blow. */
    void debris(Vec3 at, int count, double spread) {
        if (!(level() instanceof net.minecraft.server.level.ServerLevel sl)) return;
        var state = level().getBlockState(net.minecraft.core.BlockPos.containing(at).below());
        if (state.isAir()) return;
        sl.sendParticles(new net.minecraft.core.particles.BlockParticleOption(net.minecraft.core.particles.ParticleTypes.BLOCK, state), at.x, at.y + 0.5, at.z, count, spread, 0.6, spread, 0.4);
        sl.sendParticles(net.minecraft.core.particles.ParticleTypes.CAMPFIRE_COSY_SMOKE, at.x, at.y + 0.3, at.z, count / 8, spread, 0.2, spread, 0.03);
    }

    private final java.util.Map<java.util.UUID, Integer> frozen = new java.util.HashMap<>();

    /** Time stop: the player is held where they stand (no walking, no jumping, no flying off). */
    void freeze(Player p, int ticks) {
        frozen.put(p.getUUID(), tickCount + ticks);
        p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN, ticks, 9, false, false));
    }

    private void tickFrozen() {
        if (frozen.isEmpty()) return;
        frozen.entrySet().removeIf(en -> {
            Player p = level().getPlayerByUUID(en.getKey());
            if (p == null || tickCount > en.getValue()) return true;
            Vec3 v = p.getDeltaMovement();
            p.setDeltaMovement(0, Math.min(v.y, 0), 0);
            p.hurtMarked = true;
            if (tickCount % 4 == 0) dust(p.position().add(0, 1, 0), gemColor(ATK_SHATTER_LAMENT), 1.5F, 6, 0.4, 0.0);
            return false;
        });
    }

    /** Where a teleport may land: inside the arena, on solid ground with room to stand; else near the fallback. */
    Vec3 safeSpot(Vec3 want, Vec3 fallback) {
        Vec3 c = arenaCenter == null ? fallback : Vec3.atBottomCenterOf(arenaCenter);
        Vec3 d = new Vec3(want.x - c.x, 0, want.z - c.z);
        double max = ARENA_RADIUS - 3;
        if (d.length() > max) want = c.add(d.normalize().scale(max)).add(0, want.y - c.y, 0);
        for (Vec3 cand : new Vec3[]{want, want.add(fallback.subtract(want).scale(0.5)), fallback}) {
            for (int dy = 4; dy >= -8; dy--) {
                net.minecraft.core.BlockPos bp = net.minecraft.core.BlockPos.containing(cand.x, cand.y + dy, cand.z);
                if (!level().getBlockState(bp.below()).isFaceSturdy(level(), bp.below(), net.minecraft.core.Direction.UP)) continue;
                Vec3 at = new Vec3(cand.x, bp.getY(), cand.z);
                if (level().noCollision(this, getBoundingBox().move(at.subtract(position())))) return at;
            }
        }
        return position();
    }

    @Override
    public boolean causeFallDamage(float dist, float mult, net.minecraft.world.damagesource.DamageSource src) {
        return false;
    }

    @Override
    public boolean shouldBeSaved() {
        return !isDecoy() && super.shouldBeSaved();
    }

    @Override
    protected boolean shouldDespawnInPeaceful() {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double dist) {
        return false;
    }

    List<Player> playersIn(Vec3 c, double r) {
        return level().getEntitiesOfClass(Player.class, new AABB(c, c).inflate(r, 8, r),
                p -> p.isAlive() && !p.isSpectator() && !p.isCreative() && p.position().distanceTo(c) <= r + 0.5);
    }

    DamageSource hit() {
        return damageSources().mobAttack(this);
    }

    Vec3 core() {
        return position().add(0, 7.5 * getScale(), 0);
    }

    Vec3 eye() {
        return position().add(0, 11.8 * getScale(), 0);
    }

    @Override
    protected net.minecraft.sounds.SoundEvent getAmbientSound() {
        return HollowWardenSounds.AMBIENT.get();
    }

    @Override
    public int getAmbientSoundInterval() {
        return 140;
    }

    @Override
    protected net.minecraft.sounds.SoundEvent getHurtSound(DamageSource src) {
        if (random.nextInt(3) == 0) sfx(BossSounds.t(BossSounds.Theme.HOLLOW, SoundEvents.WARDEN_HURT), 2.0F, 0.55F + random.nextFloat() * 0.1F);
        return HollowWardenSounds.HURT.get();
    }

    @Override
    protected net.minecraft.sounds.SoundEvent getDeathSound() {
        sfx(BossSounds.t(BossSounds.Theme.HOLLOW, SoundEvents.WARDEN_DEATH), 4.0F, 0.5F);
        sfx(BossSounds.t(BossSounds.Theme.HOLLOW, SoundEvents.WITHER_DEATH), 3.0F, 0.6F);
        return HollowWardenSounds.DEATH.get();
    }

    @Override
    protected float getSoundVolume() {
        return 4.0F;   // variable-range events: 16 * volume = heard across the arena
    }

    // ---------------------------------------------------------------- pursuit
    /** Stalks toward the target on foot: keeps a mid distance so every attack has room to read. */
    static class PursueGoal extends Goal {
        private final HollowWardenEntity w;
        PursueGoal(HollowWardenEntity w) { this.w = w; setFlags(EnumSet.of(Flag.MOVE)); }
        @Override public boolean canUse() {
            LivingEntity t = w.getTarget();
            return t != null && t.isAlive() && !w.isTransitioning() && w.stunTimer <= 0
                    && w.getAttackState() == ATK_NONE && w.introLeft() <= 0 && w.distanceTo(t) > 9;
        }
        @Override public boolean canContinueToUse() { return canUse() && !w.getNavigation().isDone(); }
        /** Walks in when close, breaks into a run when the target keeps its distance. */
        private double pace(LivingEntity t) { return w.distanceTo(t) > 18 ? 1.45 : 0.85; }
        @Override public void start() {
            LivingEntity t = w.getTarget();
            if (t != null) w.getNavigation().moveTo(t, pace(t));
        }
        @Override public void tick() {
            LivingEntity t = w.getTarget();
            if (t != null && w.tickCount % 10 == 0) w.getNavigation().moveTo(t, pace(t));
        }
        @Override public void stop() { w.getNavigation().stop(); }
    }

    /**
     * Main attack controller: picks a remnant power by phase and distance, telegraphs it
     * (the client draws the danger zone during the wind-up) and resolves it.
     */
    static class WardenAttackGoal extends Goal {
        private final HollowWardenEntity warden;
        private int currentAttack = ATK_NONE;
        private int attackTimer = 0;
        private int lastAttack = ATK_NONE;

        WardenAttackGoal(HollowWardenEntity warden) {
            this.warden = warden;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            if (warden.isTransitioning() || warden.stunTimer > 0 || warden.introLeft() > 0) return false;
            if (warden.attackCooldown > 0) return false;
            LivingEntity target = warden.getTarget();
            return target != null && target.isAlive() && warden.distanceTo(target) < 40;
        }

        @Override
        public void start() {
            LivingEntity target = warden.getTarget();
            if (target == null) return;
            currentAttack = warden.forceAttack > 0 ? warden.forceAttack : selectAttack(warden.getPhase(), warden.distanceTo(target));
            warden.forceAttack = 0;
            lastAttack = currentAttack;
            warden.setAttackState(currentAttack);
            attackTimer = windupTicks(currentAttack);
            warden.getNavigation().stop();
            windupSound(currentAttack);
        }

        @Override
        public void tick() {
            LivingEntity target = warden.getTarget();
            if (target == null || !target.isAlive()) {
                warden.setAttackState(ATK_NONE);
                attackTimer = 0;
                return;
            }
            warden.getLookControl().setLookAt(target, 30.0f, 30.0f);
            // gathering energy around the core during the wind-up
            if (warden.tickCount % 2 == 0) {
                Vec3 c = warden.core();
                double a = warden.tickCount * 0.6;
                warden.dust(c.add(Math.cos(a) * 3, Math.sin(a * 0.7) * 1.5, Math.sin(a) * 3), gemColor(currentAttack), 2.5F, 2, 0.1, 0.0);
            }
            if (attackTimer > 0) {
                attackTimer--;
                if (attackTimer == 0) {
                    executeAttack(currentAttack, target);
                    warden.setAttackState(ATK_NONE);
                    warden.attackCooldown = warden.getPhase() == PHASE_2 ? 34 + warden.random.nextInt(16) : 55 + warden.random.nextInt(25);
                    // combos: sometimes it chains straight into another stone (more often once it is wounded)
                    if (warden.random.nextFloat() < (warden.getPhase() == PHASE_2 ? 0.35F : 0.15F)) warden.attackCooldown = 12;
                }
            }
        }

        @Override
        public boolean canContinueToUse() {
            return attackTimer > 0 && !warden.isTransitioning() && warden.stunTimer <= 0;
        }

        @Override
        public void stop() {
            warden.setAttackState(ATK_NONE);
            currentAttack = ATK_NONE;
        }

        private int selectAttack(int phase, double dist) {
            int pick;
            int tries = 0;
            boolean legionOk = !warden.isDecoy() && warden.legionLeft <= 0;
            do {
                if (phase == PHASE_1) {
                    // three forms per stone; phase 1 leans on the lighter ones, phase 2 opens everything
                    if (dist < 7.0) pick = randomChoice(ATK_GRASP, ATK_GRASP, ATK_LAMENT, ATK_RENDING_GRASP, ATK_REAPER_CHAINS, ATK_GRAVITY_WELL);
                    else if (dist < 16.0) pick = randomChoice(ATK_GRASP, ATK_LAMENT, ATK_GAZE, ATK_ECHO_STEP, ATK_SHATTER_LAMENT, ATK_RENDING_GRASP,
                            ATK_METEOR_LEAP, ATK_PSYCHIC_LANCES, ATK_SOUL_LEGION, ATK_REWIND);
                    else pick = randomChoice(ATK_ECHO_STEP, ATK_GAZE, ATK_METEOR_LEAP, ATK_PUPPET_STRINGS, ATK_PSYCHIC_LANCES, ATK_SOUL_LEGION, ATK_TEMPEST);
                } else {
                    if (dist < 7.0) pick = randomChoice(ATK_RENDING_GRASP, ATK_PILLAR_SMASH, ATK_SHATTER_LAMENT, ATK_REAPER_CHAINS, ATK_GRAVITY_WELL, ATK_REWIND);
                    else if (dist < 16.0) pick = randomChoice(ATK_RENDING_GRASP, ATK_SHATTER_LAMENT, ATK_PILLAR_SMASH, ATK_UNMAKING_GAZE, ATK_COLLAPSE_STEP,
                            ATK_METEOR_LEAP, ATK_MIRROR_LEGION, ATK_PSYCHIC_LANCES, ATK_SOUL_LEGION, ATK_TEMPEST, ATK_GRAVITY_WELL);
                    else pick = randomChoice(ATK_COLLAPSE_STEP, ATK_UNMAKING_GAZE, ATK_METEOR_LEAP, ATK_PUPPET_STRINGS, ATK_TEMPEST, ATK_MIRROR_LEGION, ATK_SOUL_LEGION);
                }
                if (pick == ATK_MIRROR_LEGION && !legionOk) pick = lastAttack;
            } while (pick == lastAttack && ++tries < 4);   // never the same power twice in a row
            return pick;
        }

        private void windupSound(int a) {
            HollowWardenEntity w = warden;
            if (a == ATK_GRASP || a == ATK_PILLAR_SMASH || a == ATK_RENDING_GRASP || a == ATK_COLLAPSE_STEP || a == ATK_LAMENT)
                w.later(Math.max(0, windupTicks(a) - 7), () -> w.sfx(HollowWardenSounds.SWING_HEAVY.get(), 4.0F, 0.85F + w.random.nextFloat() * 0.2F));
            // the domain stinger: the arena turns into that stone's scenery (HollowWardenDomains draws it)
            var domain = switch (stone(a)) {
                case 1 -> HollowWardenSounds.DOMAIN_POWER;
                case 2 -> HollowWardenSounds.DOMAIN_MIND;
                case 3 -> HollowWardenSounds.DOMAIN_SPACE;
                case 4 -> HollowWardenSounds.DOMAIN_REALITY;
                case 5 -> HollowWardenSounds.DOMAIN_SOUL;
                case 6 -> HollowWardenSounds.DOMAIN_TIME;
                default -> null;
            };
            if (domain != null) w.sfx(domain.get(), 5.0F, 1.0F);
            switch (a) {
                case ATK_GRASP, ATK_PILLAR_SMASH -> { w.sfx(HollowWardenSounds.CHARGE_POWER.get(), 4.0F, a == ATK_GRASP ? 1.15F : 0.9F); w.sfx(BossSounds.t(BossSounds.Theme.HOLLOW, SoundEvents.WARDEN_SONIC_CHARGE), 2.0F, 0.4F); }
                case ATK_LAMENT -> { w.sfx(HollowWardenSounds.MIND_LAMENT.get(), 4.0F, 1.0F); w.sfx(BossSounds.t(BossSounds.Theme.HOLLOW, SoundEvents.WARDEN_TENDRIL_CLICKS), 3.0F, 0.5F); }
                case ATK_SHATTER_LAMENT -> { w.sfx(HollowWardenSounds.TIME_CHARGE.get(), 4.0F, 1.0F); w.sfx(BossSounds.t(BossSounds.Theme.HOLLOW, SoundEvents.CONDUIT_DEACTIVATE), 3.0F, 0.5F); }
                case ATK_ECHO_STEP, ATK_COLLAPSE_STEP -> w.sfx(HollowWardenSounds.SPACE_CHARGE.get(), 4.0F, 1.0F);
                case ATK_GAZE, ATK_UNMAKING_GAZE -> { w.sfx(HollowWardenSounds.REALITY_CHARGE.get(), 4.0F, 1.0F); w.sfx(BossSounds.t(BossSounds.Theme.HOLLOW, SoundEvents.WARDEN_SONIC_CHARGE), 4.0F, 0.6F); }
                case ATK_RENDING_GRASP -> { w.sfx(BossSounds.t(BossSounds.Theme.HOLLOW, SoundEvents.SOUL_ESCAPE), 4.0F, 0.5F); w.sfx(BossSounds.t(BossSounds.Theme.HOLLOW, SoundEvents.WARDEN_HEARTBEAT), 4.0F, 0.6F); }
                default -> HollowWardenArsenal.windup(w, a);
            }
        }

        private void executeAttack(int attack, LivingEntity target) {
            if (warden.level().isClientSide) return;
            switch (attack) {
                case ATK_GRASP -> dashPunch(target);
                case ATK_PILLAR_SMASH -> powerSlam(3, 10.0, 15.0F);
                case ATK_LAMENT -> mindLament(20.0, 7.0F);
                case ATK_SHATTER_LAMENT -> timeFreeze(24.0);
                case ATK_ECHO_STEP -> spaceStep(target, 1);
                case ATK_COLLAPSE_STEP -> spaceStep(target, 3);
                case ATK_GAZE -> realityGaze(false);
                case ATK_UNMAKING_GAZE -> realityGaze(true);
                case ATK_RENDING_GRASP -> soulDrain(12.0, 8.0F);
                case ATK_METEOR_LEAP -> HollowWardenArsenal.meteorLeap(warden, target);
                case ATK_PUPPET_STRINGS -> HollowWardenArsenal.puppetStrings(warden);
                case ATK_PSYCHIC_LANCES -> HollowWardenArsenal.psychicLances(warden);
                case ATK_GRAVITY_WELL -> HollowWardenArsenal.gravityWell(warden, target);
                case ATK_MIRROR_LEGION -> HollowWardenArsenal.mirrorLegion(warden, target);
                case ATK_SOUL_LEGION -> HollowWardenArsenal.soulLegion(warden);
                case ATK_REAPER_CHAINS -> HollowWardenArsenal.reaperChains(warden);
                case ATK_TEMPEST -> HollowWardenArsenal.tempest(warden);
                case ATK_REWIND -> HollowWardenArsenal.rewind(warden);
                default -> { }
            }
        }

        // --- Power: gauntlet slam, expanding shockwave rings that hit as they pass ---
        /** Power: it lunges at the target across the arena and drives the gauntlet in, then the ground erupts. */
        private void dashPunch(LivingEntity target) {
            HollowWardenEntity w = warden;
            Vec3 from = w.position();
            Vec3 dir = target.position().subtract(from).multiply(1, 0, 1);
            double dist = dir.length();
            if (dist < 4.0) { powerSlam(1, 7.0, 11.0F); return; }
            dir = dir.normalize();
            Vec3 to = w.safeSpot(target.position().subtract(dir.scale(2.5)), from);
            w.sfx(HollowWardenSounds.SWING_HEAVY.get(), 5.0F, 0.7F);
            w.sfx(BossSounds.t(BossSounds.Theme.HOLLOW, SoundEvents.BREEZE_JUMP), 4.0F, 0.5F);
            w.sfx(HollowWardenSounds.DASH_WHOOSH.get(), 5.0F, 0.9F + w.random.nextFloat() * 0.15F);
            final int steps = 5;
            for (int i = 1; i <= steps; i++) {
                double u = i / (double) steps;
                double e = 1 - (1 - u) * (1 - u);                       // fast out, braking into the hit
                Vec3 p = from.lerp(to, e);
                w.later(i, () -> {
                    w.moveTo(p.x, p.y, p.z, w.getYRot(), w.getXRot());
                    w.sparks(p.add(0, 6, 0), gemColor(ATK_GRASP), 40, 1.5, 0.05);
                    w.particle(net.minecraft.core.particles.ParticleTypes.SOUL_FIRE_FLAME, p.add(0, 2, 0), 20, 1.2, 0.02);
                    w.particle(net.minecraft.core.particles.ParticleTypes.LARGE_SMOKE, p, 12, 1.5, 0.02);
                });
            }
            final Vec3 fdir = dir;
            w.later(steps, () -> {
                for (Player p : w.playersIn(w.position().add(fdir.scale(2)), 4.5)) {    // the fist itself
                    p.hurt(w.hit(), w.dmgScale() * 13.0F);
                    p.push(fdir.x * 2.4, 0.7, fdir.z * 2.4);
                    p.hurtMarked = true;
                }
                w.sfx(BossSounds.t(BossSounds.Theme.HOLLOW, SoundEvents.MACE_SMASH_AIR), 5.0F, 0.6F);
            });
            w.later(steps, () -> powerSlam(1, 7.0, 9.0F));
        }

        private void powerSlam(int waves, double radius, float damage) {
            HollowWardenEntity w = warden;
            for (int k = 0; k < waves; k++) {
                int delay = k * 9;
                double rMax = radius + k * 3;
                w.later(delay, () -> {
                    w.sfx(HollowWardenSounds.IMPACT_POWER.get(), 5.0F, 0.9F + w.random.nextFloat() * 0.15F);
                    w.sfx(BossSounds.t(BossSounds.Theme.HOLLOW, SoundEvents.MACE_SMASH_GROUND_HEAVY), 4.0F, 0.5F);
                    w.debris(w.position(), 160, 5.0);
                    w.sfx(BossSounds.t(BossSounds.Theme.HOLLOW, SoundEvents.GENERIC_EXPLODE), 2.0F, 0.5F);
                    w.particle(net.minecraft.core.particles.ParticleTypes.EXPLOSION_EMITTER, w.position(), 1, 0, 0);
                    w.sparks(w.position().add(0, 1, 0), gemColor(ATK_GRASP), 220, 3.0, 0.9);
                    w.particle(net.minecraft.core.particles.ParticleTypes.FLASH, w.position().add(0, 1, 0), 1, 0, 0);
                    w.particle(net.minecraft.core.particles.ParticleTypes.LARGE_SMOKE, w.position(), 60, 4.0, 0.08);
                    w.particle(new net.minecraft.core.particles.BlockParticleOption(net.minecraft.core.particles.ParticleTypes.BLOCK,
                            w.level().getBlockState(w.blockPosition().below())), w.position().add(0, 0.5, 0), 120, 4.0, 0.4);
                });
                java.util.Set<Player> struck = new java.util.HashSet<>();
                for (int step = 0; step <= 6; step++) {
                    double r = rMax * (step + 1) / 7.0;
                    w.later(delay + step, () -> {
                        w.ring(w.position(), r, gemColor(ATK_GRASP), (int) (r * 8));
                        for (Player p : w.playersIn(w.position(), r)) {
                            if (!struck.add(p) || !p.onGround() && p.getY() > w.getY() + 1.5) continue;   // jump the wave
                            p.hurt(w.hit(), w.dmgScale() * damage);
                            Vec3 out = p.position().subtract(w.position()).multiply(1, 0, 1).normalize();
                            p.push(out.x * 1.3, 0.55, out.z * 1.3);
                            p.hurtMarked = true;
                        }
                    });
                }
            }
        }

        // --- Mind: a scream that blinds, sickens and slows; sonic rings roll outward ---
        private void mindLament(double radius, float damage) {
            HollowWardenEntity w = warden;
            w.sfx(HollowWardenSounds.ROAR_LAYER.get(), 5.0F, 1.0F);
                    w.sfx(HollowWardenSounds.MIND_WAVE.get(), 4.0F, 1.0F);
            w.sfx(BossSounds.t(BossSounds.Theme.HOLLOW, SoundEvents.WARDEN_ROAR), 4.0F, 0.55F);
            w.sfx(BossSounds.t(BossSounds.Theme.HOLLOW, SoundEvents.ELDER_GUARDIAN_CURSE), 3.0F, 0.6F);
            for (int k = 0; k < 6; k++) {
                int kk = k;
                w.later(k * 2, () -> {
                    Vec3 head = w.eye();
                    w.particle(net.minecraft.core.particles.ParticleTypes.SONIC_BOOM, head.add(w.getLookAngle().scale(2 + kk * 2.5)), 1, 0, 0);
                    w.ring(w.position().add(0, 1 + kk, 0), 3 + kk * 3, gemColor(ATK_LAMENT), 40 + kk * 10);
                    w.sparks(head, gemColor(ATK_LAMENT), 60, 1.5 + kk, 0.5);
                });
            }
            for (Player p : w.playersIn(w.position(), radius)) {
                p.hurt(w.hit(), w.dmgScale() * damage);
                p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.DARKNESS, 120, 0));
                p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.CONFUSION, 140, 0));
                p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN, 80, 1));
            }
        }

        // --- Time: freezes everyone in place, then three blasts land where they stood ---
        private void timeFreeze(double radius) {
            HollowWardenEntity w = warden;
            w.sfx(HollowWardenSounds.TIME_FREEZE.get(), 5.0F, 1.0F);
            w.sfx(BossSounds.t(BossSounds.Theme.HOLLOW, SoundEvents.BELL_RESONATE), 4.0F, 0.5F);
            w.sfx(BossSounds.t(BossSounds.Theme.HOLLOW, SoundEvents.AMETHYST_BLOCK_RESONATE), 2.0F, 0.5F);
            for (Player p : w.playersIn(w.position(), radius)) {
                p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN, 40, 9, false, false));
                w.freeze(p, 40);   // pinned in place (jump boost 200 launched players in 1.21)
                p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.DIG_SLOWDOWN, 40, 4, false, false));
                Vec3 spot = p.position();
                for (int k = 0; k < 3; k++) {
                    Vec3 at = spot.add((w.random.nextDouble() - 0.5) * 3 * k, 0, (w.random.nextDouble() - 0.5) * 3 * k);
                    for (int t = 0; t < 28; t += 4) w.later(t, () -> w.ring(at, 2.5, gemColor(ATK_SHATTER_LAMENT), 18));   // telegraph
                    w.later(30 + k * 6, () -> {
                        w.sfxAt(at, BossSounds.t(BossSounds.Theme.HOLLOW, SoundEvents.WARDEN_SONIC_BOOM), 3.0F, 0.9F);
                        w.sfxAt(at, HollowWardenSounds.IMPACT_POWER.get(), 3.0F, 1.3F);
                        w.particle(net.minecraft.core.particles.ParticleTypes.EXPLOSION, at.add(0, 0.5, 0), 4, 1.0, 0);
                        w.dust(at.add(0, 1, 0), gemColor(ATK_SHATTER_LAMENT), 3.0F, 60, 1.2, 0.2);
                        w.sparks(at.add(0, 1, 0), gemColor(ATK_SHATTER_LAMENT), 120, 1.2, 0.8);
                        w.particle(net.minecraft.core.particles.ParticleTypes.FLASH, at.add(0, 1, 0), 1, 0, 0);
                        for (Player q : w.playersIn(at, 2.6)) {
                            q.hurt(w.hit(), w.dmgScale() * 10.0F);
                            q.push(0, 0.8, 0);
                            q.hurtMarked = true;
                        }
                    });
                }
            }
        }

        // --- Space: tears open, vanishes, steps out of a rift behind the target and slams ---
        private void spaceStep(LivingEntity target, int jumps) {
            HollowWardenEntity w = warden;
            for (int k = 0; k < jumps; k++) {
                boolean last = k == jumps - 1;
                w.later(k * 10, () -> {
                    LivingEntity t = w.getTarget() != null ? w.getTarget() : target;
                    Vec3 from = w.position();
                    Vec3 back = t.getLookAngle().multiply(1, 0, 1).normalize().scale(-(last ? 9 : 12));
                    Vec3 side = new Vec3(-back.z, 0, back.x).normalize().scale(last ? 0 : (w.random.nextBoolean() ? 6 : -6));
                    Vec3 to = w.safeSpot(t.position().add(back).add(side), t.position());
                    w.particle(net.minecraft.core.particles.ParticleTypes.REVERSE_PORTAL, from.add(0, 6, 0), 160, 1.5, 0.6);
                    w.dust(from.add(0, 6, 0), gemColor(ATK_ECHO_STEP), 3.0F, 80, 1.5, 0.1);
                    w.sparks(from.add(0, 6, 0), gemColor(ATK_ECHO_STEP), 140, 2.0, 0.7);
                                        w.sfxAt(from, HollowWardenSounds.SPACE_BLINK.get(), 4.0F, 1.0F);
                    w.teleportTo(to.x, to.y, to.z);
                    w.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, t.getEyePosition());
                    w.particle(net.minecraft.core.particles.ParticleTypes.PORTAL, to.add(0, 6, 0), 160, 1.5, 1.2);
                    w.sfxAt(to, HollowWardenSounds.SPACE_BLINK.get(), 4.0F, 0.85F);
                    if (last) {
                        w.later(3, () -> {
                            w.sfx(BossSounds.t(BossSounds.Theme.HOLLOW, SoundEvents.MACE_SMASH_GROUND_HEAVY), 4.0F, 0.6F);
                            w.sfx(HollowWardenSounds.SPACE_SLAM.get(), 5.0F, 1.0F);
                            w.debris(w.position(), 120, 4.0);
                            w.ring(w.position(), 3, gemColor(ATK_ECHO_STEP), 30);
                            w.sparks(w.position().add(0, 1, 0), gemColor(ATK_ECHO_STEP), 200, 3.0, 0.9);
                            w.particle(net.minecraft.core.particles.ParticleTypes.FLASH, w.position().add(0, 1, 0), 1, 0, 0);
                            w.ring(w.position(), 5, gemColor(ATK_ECHO_STEP), 45);
                            for (Player p : w.playersIn(w.position(), 9.5)) {
                                p.hurt(w.hit(), w.dmgScale() * 10.0F);
                                Vec3 out = p.position().subtract(w.position()).multiply(1, 0, 1).normalize();
                                p.push(out.x, 0.5, out.z);
                                p.hurtMarked = true;
                            }
                        });
                    }
                });
            }
        }

        // --- Reality: a beam out of the face slit; where it passes, reality stays torn and burns ---
        private void realityGaze(boolean unmaking) {
            HollowWardenEntity w = warden;
            float baseYaw = w.getYHeadRot();
            float pitch = w.getXRot();
            w.sfx(BossSounds.t(BossSounds.Theme.HOLLOW, SoundEvents.WARDEN_SONIC_BOOM), 4.0F, 0.6F);
            w.sfx(HollowWardenSounds.REALITY_BEAM.get(), 5.0F, 0.9F);
            java.util.Map<Player, Integer> lastHit = new java.util.HashMap<>();
            int dur = unmaking ? GAZE_TICKS : GAZE_TICKS / 2;
            for (int t = 0; t <= dur; t++) {
                int tt = t;
                w.later(t, () -> {
                    float yaw = gazeYaw(baseYaw, unmaking ? ATK_UNMAKING_GAZE : ATK_GAZE, tt);
                    Vec3 dir = Vec3.directionFromRotation(pitch, yaw);
                    Vec3 o = w.eye();
                    for (double d = 2; d < 40; d += 1.0) {
                        Vec3 p = o.add(dir.scale(d));
                        if (!w.level().getBlockState(net.minecraft.core.BlockPos.containing(p)).isAir()) {
                            if (tt % 3 == 0) tear(p);
                            if (tt % 2 == 0) w.sparks(p, gemColor(ATK_GAZE), 30, 0.6, 0.6);
                            break;
                        }
                        if (tt % 2 == 0 && ((int) d) % 3 == 0) w.dust(p, gemColor(ATK_GAZE), 2.0F, 1, 0.15, 0);
                        for (Player pl : w.playersIn(p, 1.4)) {
                            if (Math.abs(pl.getY() + 1 - p.y) > 2.2) continue;
                            Integer lh = lastHit.get(pl);
                            if (lh != null && w.tickCount - lh < 5) continue;
                            lastHit.put(pl, w.tickCount);
                            pl.hurt(w.hit(), w.dmgScale() * (unmaking ? 6.0F : 5.0F));
                            pl.igniteForSeconds(3);
                        }
                    }
                    if (tt % 14 == 0 && tt > 0) w.sfx(HollowWardenSounds.REALITY_BEAM.get(), 4.0F, 0.85F + w.random.nextFloat() * 0.1F);
                });
            }
        }

        /** A burning tear in reality at a beam impact: lingers 6 s, hurts whoever stands in it. */
        private void tear(Vec3 at) {
            HollowWardenEntity w = warden;
            Vec3 ground = at.add(0, 0.2, 0);
            for (int t = 0; t < 120; t += 5) {
                int tt = t;
                w.later(t, () -> {
                    w.dust(ground, gemColor(ATK_GAZE), 1.6F, 6, 0.8, 0.02);
                    if (tt % 15 == 0) w.particle(net.minecraft.core.particles.ParticleTypes.LAVA, ground, 2, 0.5, 0);
                    for (Player p : w.playersIn(ground, 1.6)) p.hurt(w.damageSources().magic(), 2.0F);
                });
            }
        }

        // --- Soul: rips the soul out of everyone nearby, drags them in and heals on it ---
        private void soulDrain(double radius, float damage) {
            HollowWardenEntity w = warden;
            w.sfx(BossSounds.t(BossSounds.Theme.HOLLOW, SoundEvents.WARDEN_ROAR), 3.0F, 0.8F);
            w.sfx(HollowWardenSounds.SOUL_DRAIN.get(), 5.0F, 1.0F);
            float healed = 0;
            for (Player p : w.playersIn(w.position(), radius)) {
                p.hurt(w.hit(), w.dmgScale() * damage);
                healed += damage * 2.5F;
                Vec3 pull = w.position().subtract(p.position()).multiply(1, 0, 1).normalize().scale(1.4);
                p.push(pull.x, 0.35, pull.z);
                p.hurtMarked = true;
                p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.WEAKNESS, 120, 1));
                Vec3 from = p.position().add(0, 1, 0);
                Vec3 to = w.core();
                for (int i = 0; i < 12; i++) {
                    int ii = i;
                    w.later(i, () -> {
                        Vec3 at = from.lerp(to, ii / 12.0);
                        w.particle(net.minecraft.core.particles.ParticleTypes.SOUL_FIRE_FLAME, at, 6, 0.25, 0.01);
                        w.dust(at, gemColor(ATK_RENDING_GRASP), 2.0F, 3, 0.2, 0);
                    });
                }
            }
            if (healed > 0) {
                float h = healed;
                w.later(12, () -> {
                    w.heal(h);
                    w.sparks(w.core(), gemColor(ATK_RENDING_GRASP), 160, 2.0, 0.5);
                    w.sfx(HollowWardenSounds.SOUL_HEAL.get(), 4.0F, 1.0F);
                    w.particle(net.minecraft.core.particles.ParticleTypes.SCULK_SOUL, w.core(), 30, 1.0, 0.1);
                });
            }
        }

        private static int randomChoice(int... options) {
            return options[(int) (Math.random() * options.length)];
        }
    }

    /**
     * Returns the Warden to the arena center if it wanders too far.
     */
    static class ArenaReturnGoal extends Goal {
        private final HollowWardenEntity warden;

        ArenaReturnGoal(HollowWardenEntity warden) {
            this.warden = warden;
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            return !warden.isInArena() && !warden.isTransitioning();
        }

        @Override
        public void start() {
            BlockPos center = warden.getArenaCenter();
            if (center != null) {
                warden.getNavigation().moveTo(center.getX(), center.getY(), center.getZ(), 1.0);
            }
        }

        @Override
        public boolean canContinueToUse() {
            return !warden.isInArena() && !warden.getNavigation().isDone();
        }
    }
}