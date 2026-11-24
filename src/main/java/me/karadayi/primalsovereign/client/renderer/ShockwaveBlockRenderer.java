package me.karadayi.primalsovereign.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import me.karadayi.primalsovereign.entity.ShockwaveBlockEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.client.RenderTypeHelper;
import net.minecraftforge.client.model.data.ModelData;

/**
 * Renders {@link ShockwaveBlockEntity} using Minecraft's biome-tinted block model renderer
 * so grass, stone, sand, and modded terrain blocks match the ground seamlessly.
 */
public class ShockwaveBlockRenderer extends EntityRenderer<ShockwaveBlockEntity> {
    private final BlockRenderDispatcher dispatcher;

    public ShockwaveBlockRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.dispatcher = context.getBlockRenderDispatcher();
        this.shadowRadius = 0.0F;
    }

    @Override
    public void render(ShockwaveBlockEntity entity, float entityYaw, float partialTick,
                       PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
        float curve = entity.getRiseCurve(partialTick);
        if (curve <= 0.001F) {
            return;
        }

        BlockState state = entity.getBlockState();
        if (state.getRenderShape() != RenderShape.MODEL) {
            return;
        }

        Level level = entity.level();
        BlockPos pos = entity.blockPosition();
        float rise = curve * entity.getMaxRise();

        poseStack.pushPose();
        // Start slightly recessed into the floor and pop smoothly above the surface
        poseStack.translate(0.0D, rise - 0.12D, 0.0D);
        poseStack.translate(0.0D, 0.5D, 0.0D);
        poseStack.mulPose(Axis.XP.rotationDegrees(entity.getTiltX() * curve));
        poseStack.mulPose(Axis.ZP.rotationDegrees(entity.getTiltZ() * curve));
        poseStack.translate(-0.5D, -0.5D, -0.5D);

        BakedModel model = this.dispatcher.getBlockModel(state);
        long seed = state.getSeed(pos);
        for (RenderType renderType : model.getRenderTypes(state, RandomSource.create(seed), ModelData.EMPTY)) {
            RenderType movingType = RenderTypeHelper.getMovingBlockRenderType(renderType);
            this.dispatcher.getModelRenderer().tesselateBlock(
                    level,
                    model,
                    state,
                    pos.above(),
                    poseStack,
                    buffer.getBuffer(movingType),
                    false,
                    RandomSource.create(),
                    seed,
                    OverlayTexture.NO_OVERLAY,
                    ModelData.EMPTY,
                    movingType
            );
        }

        poseStack.popPose();
        super.render(entity, entityYaw, partialTick, poseStack, buffer, packedLight);
    }

    @Override
    public ResourceLocation getTextureLocation(ShockwaveBlockEntity entity) {
        return TextureAtlas.LOCATION_BLOCKS;
    }
}
