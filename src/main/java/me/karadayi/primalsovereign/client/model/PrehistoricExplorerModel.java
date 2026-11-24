package me.karadayi.primalsovereign.client.model;

import me.karadayi.primalsovereign.Primalsovereign;
import me.karadayi.primalsovereign.entity.PrehistoricExplorerEntity;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import software.bernie.geckolib.constant.DataTickets;
import software.bernie.geckolib.core.animatable.model.CoreGeoBone;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.model.data.EntityModelData;

/**
 * GeckoLib GeoModel for {@link PrehistoricExplorerEntity}, including natural head look tracking.
 */
public class PrehistoricExplorerModel extends GeoModel<PrehistoricExplorerEntity> {
    private static final ResourceLocation MODEL =
            new ResourceLocation(Primalsovereign.MODID, "geo/prehistoric_explorer.geo.json");
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(Primalsovereign.MODID, "textures/entity/prehistoric_explorer.png");
    private static final ResourceLocation ANIMATIONS =
            new ResourceLocation(Primalsovereign.MODID, "animations/prehistoric_explorer.animation.json");

    @Override
    public ResourceLocation getModelResource(PrehistoricExplorerEntity animatable) {
        return MODEL;
    }

    @Override
    public ResourceLocation getTextureResource(PrehistoricExplorerEntity animatable) {
        return TEXTURE;
    }

    @Override
    public ResourceLocation getAnimationResource(PrehistoricExplorerEntity animatable) {
        return ANIMATIONS;
    }

    @Override
    public void setCustomAnimations(PrehistoricExplorerEntity animatable, long instanceId,
                                    AnimationState<PrehistoricExplorerEntity> animationState) {
        super.setCustomAnimations(animatable, instanceId, animationState);
        CoreGeoBone head = this.getAnimationProcessor().getBone("head");
        if (head != null) {
            EntityModelData entityData = animationState.getData(DataTickets.ENTITY_MODEL_DATA);
            if (entityData != null) {
                head.setRotX(entityData.headPitch() * Mth.DEG_TO_RAD);
                head.setRotY(entityData.netHeadYaw() * Mth.DEG_TO_RAD);
            }
        }
    }
}
