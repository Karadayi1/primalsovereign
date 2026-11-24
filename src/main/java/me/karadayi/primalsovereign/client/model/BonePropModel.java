package me.karadayi.primalsovereign.client.model;

import me.karadayi.primalsovereign.Primalsovereign;
import me.karadayi.primalsovereign.block.entity.BonePropBlockEntity;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;

/**
 * Shared GeckoLib GeoModel for placed {@link BonePropBlockEntity} props.
 */
public class BonePropModel extends GeoModel<BonePropBlockEntity> {
    private static final ResourceLocation ANIM_LOC = new ResourceLocation(Primalsovereign.MODID, "animations/props.animation.json");

    public static ResourceLocation geoResource(String propId) {
        return new ResourceLocation(Primalsovereign.MODID, "geo/" + propId + ".geo.json");
    }

    public static ResourceLocation textureResource(String propId) {
        return new ResourceLocation(Primalsovereign.MODID, "textures/block/" + propId + ".png");
    }

    public static ResourceLocation animationResource() {
        return ANIM_LOC;
    }

    @Override
    public ResourceLocation getModelResource(BonePropBlockEntity animatable) {
        return geoResource(animatable.getPropId());
    }

    @Override
    public ResourceLocation getTextureResource(BonePropBlockEntity animatable) {
        return textureResource(animatable.getPropId());
    }

    @Override
    public ResourceLocation getAnimationResource(BonePropBlockEntity animatable) {
        return animationResource();
    }
}
