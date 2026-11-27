package net.hazen.hazennstuff.Entity.Mobs.Mobs.VoidWanderer;

import io.redspace.ironsspellbooks.api.registry.AttributeRegistry;
import io.redspace.ironsspellbooks.api.registry.SpellRegistry;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import io.redspace.ironsspellbooks.api.spells.CastType;
import io.redspace.ironsspellbooks.api.util.Utils;
import io.redspace.ironsspellbooks.entity.mobs.IAnimatedAttacker;
import io.redspace.ironsspellbooks.entity.mobs.abstract_spell_casting_mob.AbstractSpellCastingMob;
import io.redspace.ironsspellbooks.entity.mobs.goals.*;
import io.redspace.ironsspellbooks.entity.mobs.goals.melee.AttackAnimationData;
import io.redspace.ironsspellbooks.entity.mobs.wizards.fire_boss.NotIdioticNavigation;
import java.util.List;
import io.redspace.ironsspellbooks.api.magic.MagicData;

import io.redspace.ironsspellbooks.registries.SoundRegistry;
import net.acetheeldritchking.aces_spell_utils.registries.ASAttributeRegistry;
import net.hazen.hazennstuff.Registries.HnSEntityRegistry;
import net.hazen.hazennstuff.Spells.HnSSpellRegistries;
import net.hazen.hazentouvelib.Datagen.HLTags;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.FlyingMoveControl;
import net.minecraft.world.entity.ai.control.LookControl;
import net.minecraft.world.entity.ai.control.MoveControl;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.*;
import software.bernie.geckolib.animation.AnimationController.State;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.util.GeckoLibUtil;

import javax.annotation.Nullable;

public class VoidWanderer extends AbstractSpellCastingMob implements Enemy, IAnimatedAttacker {
    private final AnimatableInstanceCache cache;
    RawAnimation animationToPlay = null;
    private boolean continuousCastAnimation = false;

    private final AnimationController<VoidWanderer> attackAnimationController;
    private final AnimationController<VoidWanderer> idleAnimationController; // plays "idle" (body)
    private final AnimationController<VoidWanderer> headAnimationController; // plays "idle_head"

    public enum CombatPhase {
        CAST, MELEE
    }
    private CombatPhase phase = CombatPhase.MELEE;
    private int phaseTicks = 0;
    private boolean hadTarget = false;
    private boolean meleeBusy = false;

    private static final int MELEE_PHASE_TICKS = 160;
    private static final int MIN_PHASE_TICKS = 40;
    private static final int CAST_PHASE_TICKS = 200;

    private static final double CLOSE = 4.0;
    private static final double FAR = 14.0;

    private final MoveControl groundMoveControl;
    private final MoveControl flyingMoveControl;

    private int castsThisPhase = 0;
    private int nextHeightOffsetChangeTick;
    private float allowedHeightOffset = 0.25F;

    public VoidWanderer(EntityType<? extends AbstractSpellCastingMob> entityType, Level level) {
        super(entityType, level);
        this.cache = GeckoLibUtil.createInstanceCache(this);
        this.setPathfindingMalus(PathType.WATER, -1.0F);
        this.setPathfindingMalus(PathType.LAVA, 8.0F);
        this.setPathfindingMalus(PathType.DANGER_FIRE, 0.0F);
        this.setPathfindingMalus(PathType.DAMAGE_FIRE, 0.0F);

        this.animationToPlay = null;

        // make attack controller check more often so animations start quickly
        this.attackAnimationController = new AnimationController<>(this, "attack_controller", 5, this::attackPredicate);
        this.idleAnimationController = new AnimationController<>(this, "idle_controller", 2, this::idlePredicate);
        this.headAnimationController = new AnimationController<>(this, "head_controller", 2, this::headPredicate);

        this.xpReward = 0;
        this.lookControl = this.createLookControl();
        this.groundMoveControl = this.createMoveControl();
        this.flyingMoveControl = new FlyingMoveControl(this, 20, true) {
            @Override
            public void tick() {
                super.tick();
                if (VoidWanderer.this.isCastPhase()) {
                    VoidWanderer.this.faceTarget();
                }
            }
        };
        this.moveControl = this.groundMoveControl;
        this.noCulling = true;

        xpReward = 50;
    }

    public VoidWanderer(Level level, LivingEntity owner, boolean playAnimation) {
        this(HnSEntityRegistry.VOID_WANDERER.get(), level);
    }

    protected LookControl createLookControl() {
        return new LookControl(this) {
            protected float rotateTowards(float from, float to, float maxDelta) {
                return super.rotateTowards(from, to, maxDelta * 2.5F);
            }

            protected boolean resetXRotOnTick() {
                return VoidWanderer.this.getTarget() == null;
            }
        };
    }

    protected MoveControl createMoveControl() {
        return new MoveControl(this) {
            protected float rotlerp(float sourceAngle, float targetAngle, float maximumChange) {
                double x = this.wantedX - this.mob.getX();
                double z = this.wantedZ - this.mob.getZ();
                return x * x + z * z < (double)0.5F ? sourceAngle : super.rotlerp(sourceAngle, targetAngle, maximumChange * 0.25F);
            }
        };
    }

    protected PathNavigation createNavigation(Level level) {
        return new NotIdioticNavigation(this, level);
    }

    @Override
    public void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));

        this.goalSelector.addGoal(3, new VoidWandererCastGoal(this, 1.0, 40, 80)
                .setPreferredHeight(4.0F)
                .setCombatRanges(3.0F, 9.0F, 20.0F)
                .setSpells(
                        List.of(
                                HnSSpellRegistries.COSMIC_BOLT.get(),
                                HnSSpellRegistries.COSMIC_BOLT.get()
                        ),
                        List.of(),
                        List.of(),
                        List.of()
                ));

        // Melee
        this.goalSelector.addGoal(3, new VoidWandererAttackGoal(this, 1.0F, 10, 30));

        this.goalSelector.addGoal(5, new PatrolNearLocationGoal(this, 30, .75f));
        this.goalSelector.addGoal(6, new MoveTowardsRestrictionGoal(this, 1.0D));
        this.goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        this.goalSelector.addGoal(8, new WaterAvoidingRandomStrollGoal(this, 0.9D));
        this.goalSelector.addGoal(9, new LookAtPlayerGoal(this, Player.class, 3.0F, 1.0F));
        this.goalSelector.addGoal(10, new LookAtPlayerGoal(this, Mob.class, 8.0F));
        this.goalSelector.addGoal(11, new LookAtPlayerGoal(this, Player.class, 8.0F));

        this.targetSelector.addGoal(1, new HurtByTargetGoal(this).setAlertOthers());
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
        this.targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, Mob.class, true,
                e -> !e.getType().is(HLTags.ASTRAL_CONSTRUCT)));
        this.targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, Mob.class, true,
                e -> e.getType().is(HLTags.SPAWNS_OF_ENDER)));
    }

    public static enum AttackType {
        Punch_1(10, "punch_1", new int[]{3}),
        Punch_2(50, "punch_2", new int[]{18, 23, 30}),
        Dash(27, "dash", new int[]{5, 8, 10, 13, 15, 18, 20}),
        Spin(43, "spin", new int[]{10, 13, 15, 18, 21, 25, 28, 30, 33, 36}),
        Slam(20, "slam", new int[]{10})
        ;

        public final AttackAnimationData data;

        private AttackType(int lengthInTicks, String animationId, int... attackTimestamps) {
            this.data = new AttackAnimationData(lengthInTicks, animationId, attackTimestamps);
        }
    }



    public static AttributeSupplier.Builder prepareAttributes() {
        return LivingEntity.createLivingAttributes()
                .add(Attributes.ATTACK_DAMAGE, 8.0)
                .add(Attributes.ATTACK_KNOCKBACK, 2.0)
                .add(Attributes.MAX_HEALTH, 150.0)
                .add(Attributes.ARMOR, 10.0)
                .add(Attributes.ARMOR_TOUGHNESS, 15.0)
                .add(AttributeRegistry.SPELL_RESIST, 15.0)
                .add(ASAttributeRegistry.SPELL_RES_PENETRATION, 5.0)
                .add(Attributes.FOLLOW_RANGE, 48.0)
                .add(Attributes.MOVEMENT_SPEED, .3)
                .add(Attributes.ENTITY_INTERACTION_RANGE, 6.0)
                .add(Attributes.FLYING_SPEED, 0.6)
                ;
    }

    public boolean isAlliedTo(Entity pEntity) {
        return super.isAlliedTo(pEntity) || pEntity.getType().is(HLTags.ASTRAL_CONSTRUCT);
    }

    @Override
    public SpawnGroupData finalizeSpawn(@NotNull ServerLevelAccessor pLevel, @NotNull DifficultyInstance pDifficulty, @NotNull MobSpawnType pReason, @Nullable SpawnGroupData pSpawnData) {
        RandomSource randomsource = Utils.random;
        this.populateDefaultEquipmentSlots(randomsource, pDifficulty);
        return super.finalizeSpawn(pLevel, pDifficulty, pReason, pSpawnData);
    }

    protected @Nullable SoundEvent getAmbientSound() {
        return SoundRegistry.KEEPER_IDLE.get();
    }

    protected SoundEvent getHurtSound(DamageSource damageSource) {
        return SoundRegistry.KEEPER_HURT.get();
    }

    protected SoundEvent getDeathSound() {
        return SoundRegistry.KEEPER_DEATH.get();
    }

    protected void playStepSound(BlockPos pos, BlockState state) {
    }

    public boolean canDisableShield() {
        return true;
    }

    protected void customServerAiStep() {
        updateCombatPhase();

        --this.nextHeightOffsetChangeTick;
        if (this.nextHeightOffsetChangeTick <= 0) {
            this.nextHeightOffsetChangeTick = 100;
            this.allowedHeightOffset = (float) this.random.triangle(0.5F, 6.891);
        }

        LivingEntity livingentity = this.getTarget();
        if (isMeleePhase() && livingentity != null
                && livingentity.getEyeY() > this.getEyeY() + this.allowedHeightOffset
                && this.canAttack(livingentity)) {
            Vec3 vec3 = this.getDeltaMovement();
            this.setDeltaMovement(vec3.add(0.0, (0.3 - vec3.y) * 0.3, 0.0));
            this.hasImpulse = true;
        }

        super.customServerAiStep();
    }

    // Animation

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(idleAnimationController);
        controllers.add(headAnimationController);
        controllers.add(attackAnimationController);
    }

    @Override
    public void initiateCastSpell(AbstractSpell spell, int spellLevel) {

        if (spell.getCastType() == CastType.INSTANT) {
            serverTriggerAnimation("instant_cast");
        } else if (spell.getCastType() == CastType.CONTINUOUS) {
            serverTriggerAnimation("continuous_cast");
        }

        super.initiateCastSpell(spell, spellLevel);
    }

    @Override
    public void castComplete() {
        super.castComplete();
        if (isCastPhase()) castsThisPhase++;
    }

    @Override
    public void playAnimation(String animationId) {
        this.continuousCastAnimation = animationId.equals("continuous_cast");

        if (this.continuousCastAnimation) {
            this.animationToPlay = RawAnimation.begin()
                    .then("continuous_cast", Animation.LoopType.LOOP);
        } else {
            this.animationToPlay = RawAnimation.begin().thenPlay(animationId);
        }
    }

    private PlayState attackPredicate(AnimationState<VoidWanderer> event) {
        AnimationController<VoidWanderer> controller = event.getController();

        if (this.animationToPlay != null) {
            controller.forceAnimationReset();
            controller.setAnimation(this.animationToPlay);
            this.animationToPlay = null;
            return PlayState.CONTINUE;
        }

        if (this.continuousCastAnimation && !this.isCasting()) {
            this.continuousCastAnimation = false;
            return PlayState.STOP;
        }

        return controller.getAnimationState() != State.STOPPED
                ? PlayState.CONTINUE
                : PlayState.STOP;
    }

    private PlayState idlePredicate(AnimationState<VoidWanderer> event) {
        var controller = event.getController();

        if (controller.getAnimationState() == State.STOPPED) {
            controller.forceAnimationReset();
            controller.setAnimation(RawAnimation.begin().then("idle", Animation.LoopType.LOOP));
        }

        return PlayState.CONTINUE;
    }

    private PlayState headPredicate(AnimationState<VoidWanderer> event) {
        var controller = event.getController();

        if (controller.getAnimationState() == State.STOPPED) {
            controller.forceAnimationReset();
            controller.setAnimation(RawAnimation.begin().then("idle_head", Animation.LoopType.LOOP));
        }

        return PlayState.CONTINUE;
    }

    public boolean isMeleePhase() {
        return phase == CombatPhase.MELEE;
    }
    public boolean isCastPhase() {
        return phase == CombatPhase.CAST;
    }
    public void setMeleeBusy(boolean busy) {
        this.meleeBusy = busy;
    }

    private void setPhase(CombatPhase newPhase) {
        this.phase = newPhase;
        this.phaseTicks = 0;
        this.castsThisPhase = 0;
        if (newPhase == CombatPhase.CAST) {
            this.moveControl = this.flyingMoveControl;
            this.setNoGravity(true);
        } else {
            this.moveControl = this.groundMoveControl;
            this.setNoGravity(false);
        }
        this.getNavigation().stop();
    }

    private void updateCombatPhase() {
        LivingEntity target = this.getTarget();
        if (target == null || !target.isAlive()) {
            hadTarget = false;
            if (this.phase == CombatPhase.CAST) setPhase(CombatPhase.MELEE);
            return;
        }

        double dist = Math.sqrt(this.distanceToSqr(target));

        if (!hadTarget) {
            hadTarget = true;
            setPhase(dist > CLOSE * 2 ? CombatPhase.CAST : CombatPhase.MELEE);
            return;
        }

        if (this.isCasting() || this.meleeBusy) return;

        phaseTicks++;
        boolean dwellComplete = phaseTicks >= MIN_PHASE_TICKS;

        if (this.phase == CombatPhase.CAST) {
            if (dwellComplete && dist < CLOSE) setPhase(CombatPhase.MELEE);
            else if (phaseTicks >= CAST_PHASE_TICKS && castsThisPhase >= 2) setPhase(CombatPhase.MELEE);
            else if (phaseTicks >= CAST_PHASE_TICKS * 3) setPhase(CombatPhase.MELEE);
        } else {
            if (dwellComplete && dist > FAR) setPhase(CombatPhase.CAST);
            else if (phaseTicks >= MELEE_PHASE_TICKS) setPhase(CombatPhase.CAST);
        }
    }

    private void faceTarget() {
        LivingEntity target = this.getTarget();
        if (target == null || !target.isAlive()) {
            return;
        }

        Vec3 look = target.getEyePosition().subtract(this.getEyePosition());
        float targetYaw = (float) (Mth.atan2(look.z, look.x) * Mth.RAD_TO_DEG) - 90.0F;
        float targetPitch = (float) (-Mth.atan2(look.y, look.horizontalDistance()) * Mth.RAD_TO_DEG);
        float yaw = Mth.approachDegrees(this.getYRot(), targetYaw, 30.0F);
        float pitch = Mth.approachDegrees(this.getXRot(), targetPitch, 30.0F);
        this.setYRot(yaw);
        this.setYHeadRot(yaw);
        this.setYBodyRot(yaw);
        this.setXRot(pitch);
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false; // it floats down from cast phase
    }

    public boolean isAnimating() {
        return attackAnimationController.getAnimationState() != State.STOPPED
                || super.isAnimating();
    }
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.cache;
    }

    @Override
    protected boolean shouldDespawnInPeaceful() {
        return true;
    }
}
