package com.infinitystones.tensura.entity.boss;

import net.minecraft.core.BlockPos;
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

    // Regional hitbox multipliers
    public static final float HIT_CHEST = 2.0f;
    public static final float HIT_HEAD = 1.5f;
    public static final float HIT_ARM = 1.0f;
    public static final float HIT_VOID = 0.5f;

    // Phase transition timing
    private static final int TRANSITION_TICKS = 60; // 3 seconds at 20 tps
    private int transitionTimer = 0;

    // Arena anchor (set on spawn or first tick)
    @Nullable
    private BlockPos arenaCenter;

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
                .add(Attributes.MOVEMENT_SPEED, 0.3)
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
        tag.putInt("HeadHits", headHitCount);
        tag.putBoolean("LeftArmDisabled", isLeftArmDisabled());
        tag.putBoolean("RightArmDisabled", isRightArmDisabled());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        entityData.set(PHASE, tag.getInt("Phase"));
        entityData.set(TRANSITIONING, tag.getBoolean("Transitioning"));
        if (tag.contains("ArenaX")) {
            arenaCenter = new BlockPos(tag.getInt("ArenaX"), tag.getInt("ArenaY"), tag.getInt("ArenaZ"));
        }
        headHitCount = tag.getInt("HeadHits");
        entityData.set(LEFT_ARM_DISABLED, tag.getBoolean("LeftArmDisabled"));
        entityData.set(RIGHT_ARM_DISABLED, tag.getBoolean("RightArmDisabled"));
        updateBossBar();
    }

    // =========================================================================
    // AI Goals
    // =========================================================================

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new PhaseTransitionGoal(this));
        goalSelector.addGoal(1, new WardenAttackGoal(this));
        goalSelector.addGoal(2, new ArenaReturnGoal(this));
        goalSelector.addGoal(3, new LookAtPlayerGoal(this, Player.class, 48.0f));
        goalSelector.addGoal(4, new RandomLookAroundGoal(this));

        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    // =========================================================================
    // Tick
    // =========================================================================

    @Override
    public void tick() {
        super.tick();

        if (!level().isClientSide) {
            updateBossBar();

            // Set arena center on first tick if not set
            if (arenaCenter == null) {
                arenaCenter = blockPosition();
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
    }

    private void startPhaseTransition() {
        entityData.set(TRANSITIONING, true);
        entityData.set(ATTACK_STATE, ATK_NONE);
        transitionTimer = TRANSITION_TICKS;
        getNavigation().stop();
        // Sound and particles handled by renderer/sound system
    }

    private void completePhaseTransition() {
        entityData.set(PHASE, PHASE_2);
        entityData.set(TRANSITIONING, false);
        entityData.set(ATTACK_STATE, ATK_NONE);
        // Speed boost in phase 2 (+50%)
        getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.45);
    }

    // =========================================================================
    // Damage Handling & Regional Hitboxes
    // =========================================================================

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (source.is(DamageTypeTags.IS_FIRE)) return false; // Fire immune
        if (isTransitioning()) return false; // Invulnerable during transition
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

    @Override
    public void die(DamageSource cause) {
        super.die(cause);
        if (!level().isClientSide) {
            bossEvent.setProgress(0.0f);
        }
    }

    // =========================================================================
    // Boss Bar
    // =========================================================================

    @Override
    public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        bossEvent.addPlayer(player);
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

    /**
     * Main attack controller: selects attacks based on phase and distance,
     * respects cooldown timers, and executes attack logic.
     */
    static class WardenAttackGoal extends Goal {
        private final HollowWardenEntity warden;
        private int currentAttack = ATK_NONE;
        private int attackTimer = 0;

        WardenAttackGoal(HollowWardenEntity warden) {
            this.warden = warden;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            if (warden.isTransitioning() || warden.stunTimer > 0) return false;
            if (warden.attackCooldown > 0) return false;
            LivingEntity target = warden.getTarget();
            return target != null && target.isAlive();
        }

        @Override
        public void start() {
            LivingEntity target = warden.getTarget();
            if (target == null) return;

            int phase = warden.getPhase();
            double dist = warden.distanceTo(target);

            currentAttack = selectAttack(phase, dist);
            warden.setAttackState(currentAttack);
            attackTimer = getWindupTicks(currentAttack);
        }

        @Override
        public void tick() {
            LivingEntity target = warden.getTarget();
            if (target == null || !target.isAlive()) {
                warden.setAttackState(ATK_NONE);
                return;
            }

            warden.getLookControl().setLookAt(target, 30.0f, 30.0f);

            if (attackTimer > 0) {
                attackTimer--;
                if (attackTimer == 0) {
                    executeAttack(currentAttack, target);
                    warden.setAttackState(ATK_NONE);
                    int interval = warden.getPhase() == PHASE_2 ? MIN_ATTACK_INTERVAL_P2 : MIN_ATTACK_INTERVAL_P1;
                    warden.attackCooldown = interval;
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
            if (phase == PHASE_1) {
                if (dist < 6.0) return ATK_GRASP;
                if (dist < 16.0) return randomChoice(ATK_GRASP, ATK_LAMENT);
                if (dist < 32.0) return randomChoice(ATK_ECHO_STEP, ATK_GAZE);
                return ATK_ECHO_STEP;
            } else {
                // Phase 2: all attacks available, weighted toward aggressive ones
                if (dist < 6.0) return randomChoice(ATK_RENDING_GRASP, ATK_PILLAR_SMASH);
                if (dist < 16.0) return randomChoice(ATK_RENDING_GRASP, ATK_SHATTER_LAMENT, ATK_PILLAR_SMASH);
                if (dist < 32.0) return randomChoice(ATK_COLLAPSE_STEP, ATK_UNMAKING_GAZE, ATK_SHATTER_LAMENT);
                return ATK_COLLAPSE_STEP;
            }
        }

        private int getWindupTicks(int attack) {
            return switch (attack) {
                case ATK_GRASP -> 16;           // 0.8s
                case ATK_LAMENT -> 24;          // 1.2s
                case ATK_ECHO_STEP -> 10;       // 0.5s
                case ATK_GAZE -> 20;            // 1.0s
                case ATK_RENDING_GRASP -> 12;   // 0.6s
                case ATK_SHATTER_LAMENT -> 20;  // 1.0s
                case ATK_COLLAPSE_STEP -> 8;    // 0.4s
                case ATK_UNMAKING_GAZE -> 16;   // 0.8s
                case ATK_PILLAR_SMASH -> 30;    // 1.5s
                default -> 20;
            };
        }

        private void executeAttack(int attack, LivingEntity target) {
            Level level = warden.level();
            if (level.isClientSide) return;

            switch (attack) {
                case ATK_GRASP -> executeGrasp(target, 6.0, 3.0f, false);
                case ATK_LAMENT -> executeLament(16.0, 4.0f, false);
                case ATK_ECHO_STEP -> executeEchoStep(target);
                case ATK_GAZE -> executeGaze(target, 2.0, false);
                case ATK_RENDING_GRASP -> executeGrasp(target, 8.0, 4.0f, true);
                case ATK_SHATTER_LAMENT -> executeLament(16.0, 4.0f, true);
                case ATK_COLLAPSE_STEP -> executeCollapseStep(target);
                case ATK_UNMAKING_GAZE -> executeGaze(target, 3.0, true);
                case ATK_PILLAR_SMASH -> executePillarSmash(target);
                default -> {}
            }
        }

        // --- Attack Implementations ---

        private void executeGrasp(LivingEntity target, double range, float damage, boolean rending) {
            List<Player> nearby = warden.level().getEntitiesOfClass(Player.class,
                    warden.getBoundingBox().inflate(range), p -> p.isAlive() && !p.isSpectator());
            for (Player p : nearby) {
                p.hurt(warden.damageSources().mobAttack(warden), damage);
                // Pull toward warden
                Vec3 pull = warden.position().subtract(p.position()).normalize().scale(0.5);
                p.push(pull.x, 0.1, pull.z);
                if (rending) {
                    p.addDeltaMovement(new Vec3(0, 0.4, 0)); // Lift
                }
            }
        }

        private void executeLament(double radius, float damage, boolean shatter) {
            List<Player> nearby = warden.level().getEntitiesOfClass(Player.class,
                    warden.getBoundingBox().inflate(radius), p -> p.isAlive() && !p.isSpectator());
            for (Player p : nearby) {
                p.hurt(warden.damageSources().mobAttack(warden), damage);
            }
            // Shatter variant: environmental effect handled by arena system (not entity scope)
        }

        private void executeEchoStep(LivingEntity target) {
            // Teleport near target and ground slam
            Vec3 tp = target.position().add(
                    (warden.getRandom().nextDouble() - 0.5) * 6,
                    0,
                    (warden.getRandom().nextDouble() - 0.5) * 6
            );
            warden.teleportTo(tp.x, tp.y, tp.z);
            // Ground slam AoE
            List<Player> nearby = warden.level().getEntitiesOfClass(Player.class,
                    warden.getBoundingBox().inflate(4.0), p -> p.isAlive() && !p.isSpectator());
            for (Player p : nearby) {
                p.hurt(warden.damageSources().mobAttack(warden), 4.0f);
            }
        }

        private void executeCollapseStep(LivingEntity target) {
            // Simplified: teleport to one of three positions, others are visual-only (renderer handles decoys)
            executeEchoStep(target);
        }

        private void executeGaze(LivingEntity target, double width, boolean unmaking) {
            // Beam damage applied over ticks via separate tick handler or ability system
            // For now: single burst representing sustained beam contact
            if (warden.hasLineOfSight(target)) {
                float dmg = unmaking ? 3.0f : 2.0f;
                target.hurt(warden.damageSources().mobAttack(warden), dmg);
            }
        }

        private void executePillarSmash(LivingEntity target) {
            // Directional cone damage in front of warden
            Vec3 forward = warden.getForward();
            List<Player> nearby = warden.level().getEntitiesOfClass(Player.class,
                    warden.getBoundingBox().inflate(8.0), p -> p.isAlive() && !p.isSpectator());
            for (Player p : nearby) {
                Vec3 toPlayer = p.position().subtract(warden.position()).normalize();
                if (forward.dot(toPlayer) > 0.5) { // Within ~60° cone
                    p.hurt(warden.damageSources().mobAttack(warden), 4.0f);
                    Vec3 kb = forward.scale(1.5);
                    p.push(kb.x, 0.2, kb.z);
                }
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