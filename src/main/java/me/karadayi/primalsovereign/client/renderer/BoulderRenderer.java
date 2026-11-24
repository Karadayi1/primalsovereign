package me.karadayi.primalsovereign.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import me.karadayi.primalsovereign.entity.BoulderProjectileEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;

/**
 * 3D tumbling cobblestone boulder renderer for {@link BoulderProjectileEntity}.
 */
public class BoulderRenderer extends EntityRenderer<BoulderProjectileEntity> {
    private final BlockRenderDispatcher blockRenderer;

    public BoulderRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.blockRenderer = context.getBlockRenderDispatcher();
        this.shadowRadius = 0.65F;
    }

    @Override
    public void render(BoulderProjectileEntity entity, float entityYaw, float partialTick,
                       PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
        poseStack.pushPose();
        poseStack.translate(0.0D, 0.5D, 0.0D);

        float spin = (entity.tickCount + partialTick) * 18.0F;
        poseStack.mulPose(Axis.YP.rotationDegrees(Mth.lerp(partialTick, entity.yRotO, entity.getYRot())));
        poseStack.mulPose(Axis.XP.rotationDegrees(spin));
        poseStack.mulPose(Axis.ZP.rotationDegrees(spin * 0.6F));

        poseStack.scale(1.2F, 1.2F, 1.2F);
        poseStack.translate(-0.5D, -0.5D, -0.5D);

        this.blockRenderer.renderSingleBlock(
                Blocks.COBBLESTONE.defaultBlockState(),
                poseStack,
                buffer,
                packedLight,
                OverlayTexture.NO_OVERLAY
        );

        poseStack.popPose();
        super.render(entity, entityYaw, partialTick, poseStack, buffer, packedLight);
    }

    @Override
    public ResourceLocation getTextureLocation(BoulderProjectileEntity entity) {
        return TextureAtlas.LOCATION_BLOCKS;
    }
}
