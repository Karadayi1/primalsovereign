package me.karadayi.primalsovereign.client.renderer;

import me.karadayi.primalsovereign.Primalsovereign;
import me.karadayi.primalsovereign.client.animator.PrehistoricExplorerAnimator;
import me.karadayi.primalsovereign.entity.PrehistoricExplorerEntity;
import mod.azure.azurelib.render.entity.AzEntityRenderer;
import mod.azure.azurelib.render.entity.AzEntityRendererConfig;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;

/**
 * AzureLib 3.x renderer for {@link PrehistoricExplorerEntity}.
 */
public class PrehistoricExplorerRenderer extends AzEntityRenderer<PrehistoricExplorerEntity> {
    private static final ResourceLocation MODEL =
            new ResourceLocation(Primalsovereign.MODID, "geo/prehistoric_explorer.geo.json");
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(Primalsovereign.MODID, "textures/entity/prehistoric_explorer.png");

    public PrehistoricExplorerRenderer(EntityRendererProvider.Context context) {
        super(AzEntityRendererConfig.<PrehistoricExplorerEntity>builder(MODEL, TEXTURE)
                .setAnimatorProvider(PrehistoricExplorerAnimator::new)
                .setShadowRadius(0.5F)
                .build(), context);
    }
}
