package me.karadayi.primalsovereign.client.renderer;

import me.karadayi.primalsovereign.item.BonePropBlockItem;
import mod.azure.azurelib.render.item.AzItemRenderer;
import mod.azure.azurelib.render.item.AzItemRendererConfig;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/**
 * AzureLib item renderer for bone prop BlockItems.
 */
public class BonePropItemRenderer extends AzItemRenderer {
    public BonePropItemRenderer() {
        super(AzItemRendererConfig.builder(
                BonePropItemRenderer::resolveGeo,
                BonePropItemRenderer::resolveTexture
        ).useNewOffset(true).build());
    }

    private static ResourceLocation resolveGeo(ItemStack stack) {
        String propId = stack.getItem() instanceof BonePropBlockItem prop ? prop.getPropId() : "craneo_triceratops";
        return BonePropRenderer.geoResource(propId);
    }

    private static ResourceLocation resolveTexture(ItemStack stack) {
        String propId = stack.getItem() instanceof BonePropBlockItem prop ? prop.getPropId() : "craneo_triceratops";
        return BonePropRenderer.textureResource(propId);
    }
}
