package me.karadayi.primalsovereign.client.model;

import me.karadayi.primalsovereign.item.BonePropBlockItem;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;

/**
 * Shared GeckoLib GeoModel for {@link BonePropBlockItem} in hands and inventories.
 */
public class BonePropItemModel extends GeoModel<BonePropBlockItem> {
    @Override
    public ResourceLocation getModelResource(BonePropBlockItem animatable) {
        return BonePropModel.geoResource(animatable.getPropId());
    }

    @Override
    public ResourceLocation getTextureResource(BonePropBlockItem animatable) {
        return BonePropModel.textureResource(animatable.getPropId());
    }

    @Override
    public ResourceLocation getAnimationResource(BonePropBlockItem animatable) {
        return BonePropModel.animationResource();
    }
}
