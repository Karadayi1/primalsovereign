package me.karadayi.primalsovereign.client.renderer;

import me.karadayi.primalsovereign.Primalsovereign;
import me.karadayi.primalsovereign.client.animator.CyclopsUtahraptorAnimator;
import me.karadayi.primalsovereign.entity.CyclopsUtahraptorEntity;
import mod.azure.azurelib.render.entity.AzEntityRenderer;
import mod.azure.azurelib.render.entity.AzEntityRendererConfig;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;

/**
 * AzureLib 3.x renderer for the Cyclops Utahraptor alpha boss.
 */
public class CyclopsUtahraptorRenderer extends AzEntityRenderer<CyclopsUtahraptorEntity> {
    private static final ResourceLocation MODEL =
            new ResourceLocation(Primalsovereign.MODID, "geo/cyclops_utahraptor.geo.json");
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(Primalsovereign.MODID, "textures/entity/cyclops_utahraptor.png");

    public CyclopsUtahraptorRenderer(EntityRendererProvider.Context context) {
        super(AzEntityRendererConfig.<CyclopsUtahraptorEntity>builder(
                        entity -> MODEL,
                        entity -> TEXTURE
                )
                .setAnimatorProvider(CyclopsUtahraptorAnimator::new)
                .setShadowRadius(1.35F)
                .setDeathMaxRotation(0.0F)
                .build(), context);
    }
}
