package me.karadayi.primalsovereign.client.model;

import me.karadayi.primalsovereign.Primalsovereign;
import me.karadayi.primalsovereign.entity.AcrocanthosaurusEntity;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import software.bernie.geckolib.core.animatable.model.CoreGeoBone;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.model.GeoModel;

/**
 * GeckoLib GeoModel for {@link AcrocanthosaurusEntity}, including smooth additive turn banking.
 */
public class AcrocanthosaurusModel extends GeoModel<AcrocanthosaurusEntity> {
    private static final ResourceLocation MODEL =
            new ResourceLocation(Primalsovereign.MODID, "geo/acrocanthosaurus.geo.json");
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(Primalsovereign.MODID, "textures/entity/acrocanthosaurus.png");
    private static final ResourceLocation TEXTURE_PHASE_2 =
            new ResourceLocation(Primalsovereign.MODID, "textures/entity/acrocanthosaurus_p2.png");
    private static final ResourceLocation TEXTURE_SLEEPING =
            new ResourceLocation(Primalsovereign.MODID, "textures/entity/acrocanthosaurus_sleeping.png");
    private static final ResourceLocation ANIMATIONS =
            new ResourceLocation(Primalsovereign.MODID, "animations/acrocanthosaurus.animation.json");

    @Override
    public ResourceLocation getModelResource(AcrocanthosaurusEntity animatable) {
        return MODEL;
    }

    @Override
    public ResourceLocation getTextureResource(AcrocanthosaurusEntity animatable) {
        if (animatable.areEyesClosed()) {
            return TEXTURE_SLEEPING;
        }
        return animatable.hasPhase2Eyes() ? TEXTURE_PHASE_2 : TEXTURE;
    }

    @Override
    public ResourceLocation getAnimationResource(AcrocanthosaurusEntity animatable) {
        return ANIMATIONS;
    }

    @Override
    public void setCustomAnimations(AcrocanthosaurusEntity animatable, long instanceId, AnimationState<AcrocanthosaurusEntity> animationState) {
        super.setCustomAnimations(animatable, instanceId, animationState);

        float lean = animatable.getSmoothedTurnLean(animationState.getPartialTick());
        if (Math.abs(lean) <= 0.005F) {
            return;
        }

        // Additive yaw/roll curve on top of walk/run without overwriting pitch or leg cycles
        addBoneRotation("body_1", 0.0F, -lean * 7.0F, lean * 3.0F);
        addBoneRotation("head_1", 0.0F, -lean * 9.0F, 0.0F);
        addBoneRotation("line", 0.0F, lean * 8.0F, 0.0F);
        addBoneRotation("line2", 0.0F, lean * 11.0F, 0.0F);
        addBoneRotation("line3", 0.0F, lean * 14.0F, 0.0F);
    }

    private void addBoneRotation(String boneName, float degX, float degY, float degZ) {
        CoreGeoBone bone = this.getAnimationProcessor().getBone(boneName);
        if (bone == null) {
            return;
        }
        if (degX != 0.0F) {
            bone.setRotX(bone.getRotX() + degX * Mth.DEG_TO_RAD);
        }
        if (degY != 0.0F) {
            bone.setRotY(bone.getRotY() + degY * Mth.DEG_TO_RAD);
        }
        if (degZ != 0.0F) {
            bone.setRotZ(bone.getRotZ() + degZ * Mth.DEG_TO_RAD);
        }
    }
}
