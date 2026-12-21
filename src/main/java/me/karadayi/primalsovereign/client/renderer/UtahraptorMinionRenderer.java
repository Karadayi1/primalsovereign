package me.karadayi.primalsovereign.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import me.karadayi.primalsovereign.Primalsovereign;
import me.karadayi.primalsovereign.client.animator.UtahraptorMinionAnimator;
import me.karadayi.primalsovereign.entity.UtahraptorMinionEntity;
import mod.azure.azurelib.render.entity.AzEntityRenderer;
import mod.azure.azurelib.render.entity.AzEntityRendererConfig;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;

/**
 * AzureLib 3.x renderer for the player-height Phase 2 pack Utahraptor minion.
 * Uses the shared Utahraptor geometry (with {@code eye_sword} hidden by its animator)
 * and the warm ash-cream {@code utahraptor_minion.png} texture.
 */
public class UtahraptorMinionRenderer extends AzEntityRenderer<UtahraptorMinionEntity> {
    private static final float MINION_SCALE = 0.70F;
    private static final ResourceLocation MODEL =
            new ResourceLocation(Primalsovereign.MODID, "geo/cyclops_utahraptor.geo.json");
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(Primalsovereign.MODID, "textures/entity/utahraptor_minion.png");

    public UtahraptorMinionRenderer(EntityRendererProvider.Context context) {
        super(AzEntityRendererConfig.<UtahraptorMinionEntity>builder(
                        entity -> MODEL,
                        entity -> TEXTURE
                )
                .setAnimatorProvider(UtahraptorMinionAnimator::new)
                .setShadowRadius(0.95F)
                .setDeathMaxRotation(0.0F)
                .build(), context);
    }

    @Override
    public void render(UtahraptorMinionEntity entity, float entityYaw, float partialTick,
                       PoseStack poseStack, MultiBufferSource bufferSource, int packedLight) {
        poseStack.pushPose();
        poseStack.scale(MINION_SCALE, MINION_SCALE, MINION_SCALE);
        super.render(entity, entityYaw, partialTick, poseStack, bufferSource, packedLight);
        poseStack.popPose();
    }
}
