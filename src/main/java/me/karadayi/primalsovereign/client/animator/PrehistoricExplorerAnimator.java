package me.karadayi.primalsovereign.client.animator;

import me.karadayi.primalsovereign.Primalsovereign;
import me.karadayi.primalsovereign.entity.PrehistoricExplorerEntity;
import mod.azure.azurelib.animation.AzAnimatorConfig;
import mod.azure.azurelib.animation.controller.AzAnimationController;
import mod.azure.azurelib.animation.controller.AzAnimationControllerContainer;
import mod.azure.azurelib.animation.impl.AzEntityAnimator;
import mod.azure.azurelib.model.AzBone;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * AzureLib 3.x animator for {@link PrehistoricExplorerEntity}, including natural head look tracking.
 */
public class PrehistoricExplorerAnimator extends AzEntityAnimator<PrehistoricExplorerEntity> {
    private static final ResourceLocation ANIMATIONS =
            new ResourceLocation(Primalsovereign.MODID, "animations/prehistoric_explorer.animation.json");

    public PrehistoricExplorerAnimator() {
        super(AzAnimatorConfig.defaultConfig());
    }

    @Override
    public void registerControllers(AzAnimationControllerContainer<PrehistoricExplorerEntity> container) {
        container.add(
                AzAnimationController.builder(this, "movement")
                        .setTransitionLength(4)
                        .build()
        );
    }

    @Override
    public ResourceLocation getAnimationLocation(PrehistoricExplorerEntity animatable) {
        return ANIMATIONS;
    }

    @Override
    public void setCustomAnimations(PrehistoricExplorerEntity animatable, float partialTick) {
        super.setCustomAnimations(animatable, partialTick);
        AzBone head = this.context().boneCache().getBakedModel().getBoneOrNull("head");
        if (head != null) {
            float bodyYaw = Mth.rotLerp(partialTick, animatable.yBodyRotO, animatable.yBodyRot);
            float headYaw = Mth.rotLerp(partialTick, animatable.yHeadRotO, animatable.yHeadRot);
            float netHeadYaw = -Mth.wrapDegrees(headYaw - bodyYaw);
            float headPitch = -Mth.lerp(partialTick, animatable.xRotO, animatable.getXRot());
            head.setRotX(headPitch * Mth.DEG_TO_RAD);
            head.setRotY(netHeadYaw * Mth.DEG_TO_RAD);
        }
    }
}
