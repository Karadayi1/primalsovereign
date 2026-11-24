package me.karadayi.primalsovereign.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import me.karadayi.primalsovereign.Primalsovereign;
import me.karadayi.primalsovereign.client.model.AcrocanthosaurusModel;
import me.karadayi.primalsovereign.entity.AcrocanthosaurusEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;

/**
 * GeckoLib renderer for the Acrocanthosaurus boss, including Phase 2 emissive crimson/rose eyes.
 */
public class AcrocanthosaurusRenderer extends GeoEntityRenderer<AcrocanthosaurusEntity> {
    private static final ResourceLocation PHASE2_EYES_TEXTURE =
            new ResourceLocation(Primalsovereign.MODID, "textures/entity/acrocanthosaurus_eyes_p2.png");

    public AcrocanthosaurusRenderer(EntityRendererProvider.Context context) {
        super(context, new AcrocanthosaurusModel());
        this.shadowRadius = 2.0F;
        this.addRenderLayer(new GeoRenderLayer<>(this) {
            @Override
            public void render(PoseStack poseStack, AcrocanthosaurusEntity animatable, BakedGeoModel bakedModel,
                               RenderType renderType, MultiBufferSource bufferSource, VertexConsumer buffer,
                               float partialTick, int packedLight, int packedOverlay) {
                if (!animatable.hasPhase2Eyes() || animatable.areEyesClosed()) {
                    return;
                }
                RenderType glowType = RenderType.entityTranslucentEmissive(PHASE2_EYES_TEXTURE);
                this.getRenderer().reRender(
                        bakedModel, poseStack, bufferSource, animatable, glowType,
                        bufferSource.getBuffer(glowType), partialTick,
                        15728640, OverlayTexture.NO_OVERLAY, 1.0F, 1.0F, 1.0F, 1.0F
                );
            }
        });
    }

    @Override
    protected float getDeathMaxRotation(AcrocanthosaurusEntity entityLivingBaseIn) {
        return 0.0F;
    }
}
