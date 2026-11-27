package net.hazen.hazennstuff.Entity.Mobs.Mobs.VoidWanderer;

import io.redspace.ironsspellbooks.entity.mobs.abstract_spell_casting_mob.AbstractSpellCastingMob;
import io.redspace.ironsspellbooks.entity.mobs.abstract_spell_casting_mob.TransformStack;
import net.hazen.hazennstuff.HazenNStuff;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector2f;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.constant.DataTickets;
import software.bernie.geckolib.model.GeoModel;

public class VoidWandererModel extends GeoModel<VoidWanderer> {
    private long lastRenderedInstance = -1;
    protected TransformStack transformStack = new TransformStack();


    @Override
    public ResourceLocation getTextureResource(VoidWanderer mob) {
        return ResourceLocation.fromNamespaceAndPath(HazenNStuff.MOD_ID, "textures/mobs/void_wanderer.png");
    }

    @Override
    public ResourceLocation getModelResource(VoidWanderer animatable) {
        return ResourceLocation.fromNamespaceAndPath(HazenNStuff.MOD_ID, "geo/entities/mobs/void_wanderer.geo.json");
    }

    @Override
    public ResourceLocation getAnimationResource(VoidWanderer animatable) {
        return ResourceLocation.fromNamespaceAndPath(HazenNStuff.MOD_ID, "animations/entities/mobs/void_wanderer.animation.json");
    }

    @Override
    public void handleAnimations(VoidWanderer entity, long instanceId, AnimationState<VoidWanderer> animationState, float partialTick) {
        var manager = entity.getAnimatableInstanceCache().getManagerForId(instanceId);
        Double currentTick = animationState.getData(DataTickets.TICK);

        double currentFrameTime = currentTick + partialTick;

        boolean isReRender = !manager.isFirstTick()
                && currentFrameTime == manager.getLastUpdateTime();

        if (isReRender && instanceId == this.lastRenderedInstance)
            return;

        this.lastRenderedInstance = instanceId;

        transformStack.resetDirty();

        super.handleAnimations(entity, instanceId, animationState, partialTick);

        transformStack.popStack();
    }

    @Override
    public void setCustomAnimations(VoidWanderer entity, long instanceId, AnimationState<VoidWanderer> animationState) {
        super.setCustomAnimations(entity, instanceId, animationState);

        if (entity.shouldBeExtraAnimated()) {
            float partialTick = animationState.getPartialTick();

            GeoBone head = getAnimationProcessor().getBone("head");

            if (head != null) {
                float headPitch = Mth.lerp(partialTick, entity.xRotO, entity.getXRot()) * Mth.DEG_TO_RAD;
                float headYaw = Mth.lerp(partialTick, Mth.wrapDegrees(entity.yHeadRotO - entity.yBodyRotO), Mth.wrapDegrees(entity.yHeadRot - entity.yBodyRot)) * Mth.DEG_TO_RAD;

                transformStack.pushRotation(head, -headPitch, -headYaw, 0.0F);
            }
        }
    }


}
