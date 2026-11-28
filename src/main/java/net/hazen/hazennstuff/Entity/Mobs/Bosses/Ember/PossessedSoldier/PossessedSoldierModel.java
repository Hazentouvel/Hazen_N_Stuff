package net.hazen.hazennstuff.Entity.Mobs.Bosses.Ember.PossessedSoldier;

import io.redspace.ironsspellbooks.IronsSpellbooks;
import io.redspace.ironsspellbooks.api.util.Utils;
import io.redspace.ironsspellbooks.entity.mobs.abstract_spell_casting_mob.AbstractSpellCastingMob;
import io.redspace.ironsspellbooks.entity.mobs.abstract_spell_casting_mob.AbstractSpellCastingMobModel;
import io.redspace.ironsspellbooks.util.ParticleHelper;
import net.hazen.hazennstuff.HazenNStuff;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.cache.object.GeoBone;

public class PossessedSoldierModel extends AbstractSpellCastingMobModel {
    public static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(IronsSpellbooks.MODID, "textures/entity/keeper/keeper.png");
    public static final ResourceLocation modelResource = ResourceLocation.fromNamespaceAndPath(HazenNStuff.MOD_ID, "geo/entities/mobs/possessed_soldier.geo.json");

    int lastTick;

    @Override
    public ResourceLocation getTextureResource(AbstractSpellCastingMob object) {
        return TEXTURE;
    }

    @Override
    public ResourceLocation getModelResource(AbstractSpellCastingMob object) {
        return modelResource;
    }

    @Override
    public void setCustomAnimations(AbstractSpellCastingMob entity, long instanceId, AnimationState<AbstractSpellCastingMob> animationState) {
        if (Minecraft.getInstance().isPaused()) {
            return;
        }
        if (entity instanceof PossessedSoldierEntity fireBossEntity) {
            handleParticles(fireBossEntity);
        }
    }

    public void handleParticles(PossessedSoldierEntity entity) {
        GeoBone particleEmitter = this.getAnimationProcessor().getBone("particle_emitter");

        if (particleEmitter == null) {
            return;
        }

        particleEmitter.setTrackingMatrices(true);

        if (lastTick != entity.tickCount) {
            lastTick = entity.tickCount;

            Vec3 entityMotion = entity.getDeltaMovement()
                    .add(0, entity.getGravity(), 0);

            Vector3d headPos = particleEmitter.getWorldPosition()
                    .add(entityMotion.x * 3, entityMotion.y * 3, entityMotion.z * 3)
                    .add(0, 0.2 * entity.getScale(), 0);

            Vec3 random = Utils.getRandomVec3(0.25);

            entity.level.addParticle(ParticleHelper.SOUL_FIRE, headPos.x + random.x, headPos.y + random.y, headPos.z + random.z, entityMotion.x * 0.5, entityMotion.y * 0.5, entityMotion.z * 0.5
            );
        }
    }


}