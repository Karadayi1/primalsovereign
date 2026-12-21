package me.karadayi.primalsovereign.client.renderer;

import com.mojang.blaze3d.vertex.VertexConsumer;
import me.karadayi.primalsovereign.Primalsovereign;
import me.karadayi.primalsovereign.client.animator.AcrocanthosaurusAnimator;
import me.karadayi.primalsovereign.entity.AcrocanthosaurusEntity;
import mod.azure.azurelib.model.AzBone;
import mod.azure.azurelib.render.AzRendererPipelineContext;
import mod.azure.azurelib.render.entity.AzEntityRenderer;
import mod.azure.azurelib.render.entity.AzEntityRendererConfig;
import mod.azure.azurelib.render.layer.AzRenderLayer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

import java.util.UUID;

/**
 * AzureLib 3.x renderer for the Acrocanthosaurus boss, including Phase 2 emissive crimson/rose eyes.
 */
public class AcrocanthosaurusRenderer extends AzEntityRenderer<AcrocanthosaurusEntity> {
    private static final ResourceLocation MODEL =
            new ResourceLocation(Primalsovereign.MODID, "geo/acrocanthosaurus.geo.json");
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(Primalsovereign.MODID, "textures/entity/acrocanthosaurus.png");
    private static final ResourceLocation TEXTURE_PHASE_2 =
            new ResourceLocation(Primalsovereign.MODID, "textures/entity/acrocanthosaurus_p2.png");
    private static final ResourceLocation TEXTURE_SLEEPING =
            new ResourceLocation(Primalsovereign.MODID, "textures/entity/acrocanthosaurus_sleeping.png");
    private static final ResourceLocation PHASE2_EYES_TEXTURE =
            new ResourceLocation(Primalsovereign.MODID, "textures/entity/acrocanthosaurus_eyes_p2.png");

    public AcrocanthosaurusRenderer(EntityRendererProvider.Context context) {
        super(AzEntityRendererConfig.<AcrocanthosaurusEntity>builder(
                        entity -> MODEL,
                        AcrocanthosaurusRenderer::resolveTexture
                )
                .setAnimatorProvider(AcrocanthosaurusAnimator::new)
                .setShadowRadius(2.0F)
                .setDeathMaxRotation(0.0F)
                .addRenderLayer(new Phase2EyesLayer())
                .build(), context);
    }

    private static ResourceLocation resolveTexture(AcrocanthosaurusEntity entity) {
        if (entity.areEyesClosed()) {
            return TEXTURE_SLEEPING;
        }
        return entity.hasPhase2Eyes() ? TEXTURE_PHASE_2 : TEXTURE;
    }

    private static class Phase2EyesLayer implements AzRenderLayer<UUID, AcrocanthosaurusEntity> {
        @Override
        public void preRender(AzRendererPipelineContext<UUID, AcrocanthosaurusEntity> context) {
        }

        @Override
        public void render(AzRendererPipelineContext<UUID, AcrocanthosaurusEntity> context) {
            AcrocanthosaurusEntity animatable = context.animatable();
            if (!animatable.hasPhase2Eyes() || animatable.areEyesClosed()) {
                return;
            }
            RenderType glowType = RenderType.entityTranslucentEmissive(PHASE2_EYES_TEXTURE);
            RenderType prevType = context.renderType();
            VertexConsumer prevConsumer = context.vertexConsumer();
            int prevLight = context.packedLight();
            int prevOverlay = context.packedOverlay();

            context.setRenderType(glowType);
            context.setVertexConsumer(context.multiBufferSource().getBuffer(glowType));
            context.setPackedLight(15728640);
            context.setPackedOverlay(OverlayTexture.NO_OVERLAY);
            reRenderWithBakedModel(context, context.bakedModel());

            context.setRenderType(prevType);
            context.setVertexConsumer(prevConsumer);
            context.setPackedLight(prevLight);
            context.setPackedOverlay(prevOverlay);
        }

        @Override
        public void renderForBone(AzRendererPipelineContext<UUID, AcrocanthosaurusEntity> context, AzBone bone) {
        }
    }
}
