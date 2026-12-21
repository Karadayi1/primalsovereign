package me.karadayi.primalsovereign.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import me.karadayi.primalsovereign.Primalsovereign;
import me.karadayi.primalsovereign.client.cinematic.PonchoGlideTracker;
import me.karadayi.primalsovereign.client.model.UtahraptorPonchoModel;
import me.karadayi.primalsovereign.item.UtahraptorPonchoItem;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

/**
 * Renders the arm-coupled 3D {@link UtahraptorPonchoModel} on any player wearing either the standalone
 * Utahraptor Feather Poncho or a chestplate fused with it in the Smithing Table.
 */
public class UtahraptorPonchoLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(Primalsovereign.MODID, "textures/models/poncho/utahraptor_poncho.png");

    private final UtahraptorPonchoModel model;

    public UtahraptorPonchoLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent,
                                 EntityModelSet modelSet) {
        super(parent);
        this.model = new UtahraptorPonchoModel(modelSet.bakeLayer(UtahraptorPonchoModel.LAYER_LOCATION));
    }

    @Override
    public void render(PoseStack poseStack, MultiBufferSource buffer, int packedLight,
                       AbstractClientPlayer player, float limbSwing, float limbSwingAmount,
                       float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
        if (player.isInvisible() || !UtahraptorPonchoItem.isWearingPoncho(player)) {
            return;
        }
        float glide = PonchoGlideTracker.getSmoothedGlide(player.getId(), partialTick);
        float bankDeg = PonchoGlideTracker.getSmoothedBank(player.getId(), partialTick);
        this.model.setupAnim(this.getParentModel(), glide, bankDeg, limbSwing, limbSwingAmount, ageInTicks);
        VertexConsumer consumer = buffer.getBuffer(RenderType.entityCutoutNoCull(TEXTURE));
        this.model.renderToBuffer(poseStack, consumer, packedLight, OverlayTexture.NO_OVERLAY, 1.0F, 1.0F, 1.0F, 1.0F);
    }
}
