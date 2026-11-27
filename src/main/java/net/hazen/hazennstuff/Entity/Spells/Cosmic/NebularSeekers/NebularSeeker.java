package net.hazen.hazennstuff.Entity.Spells.Cosmic.NebularSeekers;

import io.redspace.ironsspellbooks.api.registry.SpellRegistry;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import io.redspace.ironsspellbooks.api.util.Utils;
import io.redspace.ironsspellbooks.capabilities.magic.MagicManager;
import io.redspace.ironsspellbooks.damage.DamageSources;
import io.redspace.ironsspellbooks.entity.spells.AbstractMagicProjectile;
import io.redspace.ironsspellbooks.registries.SoundRegistry;
import mod.azure.azurelib.core.utils.MathHelper;
import net.acetheeldritchking.aces_spell_utils.utils.RibbonHandler;
import net.acetheeldritchking.aces_spell_utils.vfx.ribbon.ColorRamp;
import net.acetheeldritchking.aces_spell_utils.vfx.ribbon.Curve;
import net.acetheeldritchking.aces_spell_utils.vfx.ribbon.Easing;
import net.acetheeldritchking.aces_spell_utils.vfx.ribbon.RibbonConfig;
import net.hazen.hazennstuff.Registries.HnSEntityRegistry;
import net.hazen.hazennstuff.Registries.HnSParticleHelper;
import net.hazen.hazennstuff.Registries.HnSSounds;
import net.hazen.hazennstuff.Spells.HnSSpellRegistries;
import net.minecraft.core.Holder;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;

public class NebularSeeker extends AbstractMagicProjectile {
    private int phase = 0;
    private int phaseTick = 0;
    private int delay = 14;
    private Vec3 launchDir = null;

    private static final double LAUNCH_SPEED = 0.8D;
    private static final double DRAG = 0.8D;
    private static final double HOVER_SPEED = 0.03D;

    public void setDelay(int delay) {
        this.delay = delay;
    }

    private int duration = 20 * 15 * 2;

    public int getDuration() {
        return duration;
    }

    public void setDuration(int duration) {
        this.duration = duration;
    }

    public void setDamage(float damage) {
        this.damage = damage;
    }

    public float getDamage() {
        return damage;
    }

    public NebularSeeker(EntityType<? extends Projectile> pEntityType, Level pLevel) {
        super(pEntityType, pLevel);
        this.setNoGravity(true);
    }

    public NebularSeeker(Level level, LivingEntity shooter)
    {
        this(HnSEntityRegistry.NEBULAR_SEEKER.get(), level);
        setOwner(shooter);
    }

    private void fire() {
        this.phase = 1;
        this.phaseTick = 0;

        // aim at the nearest target if there is one, otherwise the original direction
        lockedTarget = findNearestTarget();
        Vec3 dir = launchDir != null ? launchDir : this.getDeltaMovement().normalize();
        if (lockedTarget != null) {
            dir = lockedTarget.getEyePosition().subtract(this.position()).normalize();
        }

        this.setDeltaMovement(dir.scale(this.getSpeed()));
        ProjectileUtil.rotateTowardsMovement(this, 1.0F);
        this.yRotO = this.getYRot();
        this.xRotO = this.getXRot();
        this.hasImpulse = true;
    }

    public void setLaunchDir(Vec3 dir) {
        this.launchDir = dir.normalize();
        this.setDeltaMovement(this.launchDir.scale(LAUNCH_SPEED));

        ProjectileUtil.rotateTowardsMovement(this, 1.0F);

        this.yRotO = this.getYRot();
        this.xRotO = this.getXRot();
    }

    public void travel() {
        this.setPos(this.position().add(this.getDeltaMovement()));
        if (!this.isNoGravity())
        {
            Vec3 vec3 = this.getDeltaMovement();
            this.setDeltaMovement(vec3.x, vec3.y - 0.05000000074505806, vec3.z);
        }
    }

    private LivingEntity findNearestTarget() {
        List<LivingEntity> entities = level.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(12),
                e -> e != this.getOwner() && e.isAlive() && !e.isInvisible());

        return entities.stream()
                .min(Comparator.comparingDouble(e -> e.distanceToSqr(this)))
                .orElse(null);
    }


    private LivingEntity lockedTarget = null;
    private float getYawFromVec(Vec3 vec) {
        return (float)(Math.toDegrees(Math.atan2(vec.z, vec.x)) - 180.0F);
    }

    private float getPitchFromVec(Vec3 vec) {
        return (float)(-Math.toDegrees(Math.atan2(vec.y, vec.horizontalDistance())));
    }

    private float rotLerp(float lerpSpeed, float current, float target) {
        float delta = MathHelper.wrapDegrees(target - current);
        return current + delta * Math.min(lerpSpeed * 0.05f, 1.0f);
    }

    @Override
    public void tick() {
        if (phase == 0) {
            phaseTick++;
            Vec3 motion = this.getDeltaMovement().scale(DRAG);
            if (motion.length() < HOVER_SPEED && launchDir != null) {
                motion = launchDir.scale(HOVER_SPEED);
            }
            this.setDeltaMovement(motion);

            if (phaseTick >= delay && !level.isClientSide) {
                fire();
            }
        }

        super.tick();

        if (!level.isClientSide) {
            if (tickCount == 1) {
                trail();
            }

            if (phase == 1) {
                if (lockedTarget == null || !lockedTarget.isAlive()) {
                    lockedTarget = findNearestTarget();
                }

                if (lockedTarget != null) {
                    Vec3 toTarget = lockedTarget.getEyePosition().subtract(this.position());
                    Vec3 currentMotion = this.getDeltaMovement();

                    double homingStrength = 0.05;
                    double speed = currentMotion.length();

                    Vec3 newDirection = currentMotion.normalize().scale(1.0 - homingStrength)
                            .add(toTarget.normalize().scale(homingStrength))
                            .normalize();

                    this.setDeltaMovement(newDirection.scale(speed));
                }
            }
        }
    }

    private void trail() {
        if (!level.isClientSide && !RibbonHandler.isAttached(this)) {
            RibbonHandler.attach(this, new RibbonConfig(
                    new ColorRamp(
                            new int[]{0xe9adf1, 0x7931f5, 0x6ef2ff},
                            Easing.LINEAR
                    ),
                    new Curve(0.18F, 0.0F, Easing.EASE_OUT_QUAD),
                    new Curve(1.0F, 0.0F, Easing.LINEAR),
                    24,
                    true
            ));
        }
    }

    @Override
    public void trailParticles() {
    }

    @Override
    public void impactParticles(double x, double y, double z) {
    }

    @Override
    public float getSpeed() {
        return 0.9f;
    }

    @Override
    public Optional<Holder<SoundEvent>> getImpactSound() {
        return Optional.of(HnSSounds.BRIMSTONE_HELLBLAST_IMPACT);
    }

    @Override
    protected void doImpactSound(Holder<SoundEvent> sound) {
        level.playSound(null, getX(), getY(), getZ(), sound, SoundSource.NEUTRAL, 1.5f, 1.0f);
    }

    protected void onHitBlock(BlockHitResult blockHitResult) {
        super.onHitBlock(blockHitResult);
        this.discard();
    }

    protected void onHitEntity(@NotNull EntityHitResult entityHitResult) {
        super.onHitEntity(entityHitResult);
        Entity target = entityHitResult.getEntity();
        DamageSources.applyDamage(target, this.getDamage(), ((AbstractSpell) HnSSpellRegistries.NEBULAR_SEEKERS.get()).getDamageSource(this, this.getOwner()));
        this.consumeEntityImpact(entityHitResult, true);
    }

    private void handleClientEffects(Vec3 center) {
        if (!level().isClientSide) {
            if (tickCount > duration) {
                this.discard();
                this.playSound(SoundRegistry.BLACK_HOLE_CAST.get(), 0.5f, 1);
                MagicManager.spawnParticles(level(), HnSParticleHelper.COSMIC_EMBER_PARTICLE, getX(), getY() + 0.5f, getZ(), 200, 1, 1, 1, 1, true);
            } else if ((tickCount - 1) % loopSoundDurationInTicks == 0 && (duration < loopSoundDurationInTicks || tickCount + loopSoundDurationInTicks < duration)) {
                this.playSound(SoundRegistry.BLACK_HOLE_LOOP.get(), 0.5f, .9f + Utils.random.nextFloat() * .2f);
            }
        }
    }


    private static final int loopSoundDurationInTicks = 40;
}