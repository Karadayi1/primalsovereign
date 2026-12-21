package me.karadayi.primalsovereign.client.renderer;

import me.karadayi.primalsovereign.Primalsovereign;
import me.karadayi.primalsovereign.block.entity.BonePropBlockEntity;
import mod.azure.azurelib.render.block.AzBlockEntityRenderer;
import mod.azure.azurelib.render.block.AzBlockEntityRendererConfig;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.resources.ResourceLocation;

/**
 * AzureLib renderer for placed bone prop blocks.
 */
public class BonePropRenderer extends AzBlockEntityRenderer<BonePropBlockEntity> {
    public BonePropRenderer(BlockEntityRendererProvider.Context context) {
        super(AzBlockEntityRendererConfig.<BonePropBlockEntity>builder(
                entity -> geoResource(entity.getPropId()),
                entity -> textureResource(entity.getPropId())
        ).build());
    }

    public static ResourceLocation geoResource(String propId) {
        return new ResourceLocation(Primalsovereign.MODID, "geo/" + propId + ".geo.json");
    }

    public static ResourceLocation textureResource(String propId) {
        return new ResourceLocation(Primalsovereign.MODID, "textures/block/" + propId + ".png");
    }

    @Override
    public int getViewDistance() {
        return 128;
    }
}
