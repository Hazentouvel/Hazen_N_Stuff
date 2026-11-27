package net.hazen.hazennstuff.Spells.Schools.Evocation;

import io.redspace.ironsspellbooks.api.config.DefaultConfig;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.registry.SchoolRegistry;
import io.redspace.ironsspellbooks.api.spells.*;
import io.redspace.ironsspellbooks.api.util.AnimationHolder;
import io.redspace.ironsspellbooks.api.util.Utils;
import io.redspace.ironsspellbooks.capabilities.magic.PlayerRecasts;
import io.redspace.ironsspellbooks.capabilities.magic.RecastInstance;
import net.acetheeldritchking.aces_spell_utils.utils.ImpactFrameHandler;
import net.hazen.hazennstuff.Registries.HnSSounds;
import net.hazen.hazennstuff.HnSUtilities.Animations.HnSPlayerAnimations;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

public class ParrySpell extends AbstractSpell {
    private final ResourceLocation spellId = ResourceLocation.fromNamespaceAndPath("hazennstuff", "parry");
    private final DefaultConfig defaultConfig;

    public ParrySpell() {
        this.defaultConfig = (new DefaultConfig())
                .setMinRarity(SpellRarity.RARE)
                .setSchoolResource(SchoolRegistry.EVOCATION_RESOURCE)
                .setMaxLevel(5)
                .setCooldownSeconds((double)3.0F)
                .build();
        this.manaCostPerLevel = 15;
        this.baseSpellPower = 5;
        this.spellPowerPerLevel = 1;
        this.castTime = 0;
        this.baseManaCost = 30;
    }

    public CastType getCastType() {
        return CastType.INSTANT;
    }

    public DefaultConfig getDefaultConfig() {
        return this.defaultConfig;
    }

    public ResourceLocation getSpellResource() {
        return this.spellId;
    }

    public void onClientCast(Level level, int spellLevel, LivingEntity entity, ICastData castData) {
        super.onClientCast(level, spellLevel, entity, castData);
        entity.setYBodyRot(entity.getYRot());
    }

    public Optional<SoundEvent> getCastFinishSound() {
        return Optional.of(HnSSounds.PUNCH.get());
    }

    @Override
    public int getRecastCount(int spellLevel, @Nullable LivingEntity entity) {
        return spellLevel;
    }

    public void onCast(Level level, int spellLevel, LivingEntity entity, CastSource castSource, MagicData playerMagicData) {
        PlayerRecasts recasts = playerMagicData.getPlayerRecasts();

        if (!recasts.hasRecastForSpell(this.getSpellId())) {
            recasts.addRecast(
                    new RecastInstance(this.getSpellId(), spellLevel, this.getRecastCount(spellLevel, entity), 120, castSource, null),
                    playerMagicData
            );
        }

        float distance = 6.0F;
        Vec3 forward = entity.getForward();
        Vec3 end = Utils.raycastForBlock(level, entity.getEyePosition(), entity.getEyePosition().add(forward.scale((double)distance)), Fluid.NONE).getLocation();

        AABB hitbox = entity.getHitbox().expandTowards(end.subtract(entity.getEyePosition()))
                .inflate(4.0D);

        List<Entity> targetableEntities = level.getEntities(entity, hitbox, (e) -> !e.isSpectator() && e instanceof Projectile && e.getBoundingBox().getCenter().subtract(entity.getBoundingBox().getCenter()).normalize().dot(entity.getForward()) >= 0.85);
        targetableEntities.sort(Comparator.comparingDouble((e) -> e.distanceToSqr(entity)));
        if (!targetableEntities.isEmpty() && targetableEntities.get(0).distanceToSqr(entity) < (double)(distance * distance)) {
            Entity closestEntity = targetableEntities.get(0);

            float radius = 3.0F;
            AABB damageBox = AABB.ofSize(closestEntity.getBoundingBox().getCenter(), (double)radius, (double)(radius + 1.0F), (double)radius).move(forward.scale((double)(radius / 2.0F)));
            List<Entity> damageEntities = level.getEntities(entity, damageBox);
            boolean projectileEffects = false;

            for (Entity targetEntity : damageEntities) {
                if (targetEntity instanceof Projectile) {
                    Projectile projectile = (Projectile) targetEntity;
                    if (!projectile.noPhysics) {
                        projectileEffects = true;

                        projectile.setOwner(entity);
                        projectile.shoot(forward.x, forward.y, forward.z, (float) projectile.getDeltaMovement().length() * 3, 0.0F);

                        triggerImpactFrame(entity);
                        level.playSound((Player) null, projectile.getX(), projectile.getY(), projectile.getZ(), HnSSounds.PARRY.get(), entity.getSoundSource());
                    }
                }
            }
        }

        super.onCast(level, spellLevel, entity, castSource, playerMagicData);
    }

    private void triggerImpactFrame(LivingEntity entity) {
        if (entity instanceof ServerPlayer serverPlayer) {
            ImpactFrameHandler.trigger(serverPlayer, 0xffffff, 0x000000, 0.5f, ImpactFrameHandler.DEFAULT_THRESHOLD, 5, 1, 0.1f);
        }
    }

    public AnimationHolder getCastStartAnimation() {
        return HnSPlayerAnimations.PARRY;
    }
}

