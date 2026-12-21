package me.karadayi.primalsovereign.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import me.karadayi.primalsovereign.Primalsovereign;
import me.karadayi.primalsovereign.client.model.UtahraptorClawBootsModel;
import me.karadayi.primalsovereign.item.ClawBootsHelper;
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
 * Renders the 3D {@link UtahraptorClawBootsModel} over any player's boots upgraded
 * with Utahraptor Sickle Claws in the Smithing Table.
 */
public class UtahraptorClawBootsLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(Primalsovereign.MODID, "textures/models/armor/utahraptor_claw_boots.png");

    private final UtahraptorClawBootsModel model;

    public UtahraptorClawBootsLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent,
                                    EntityModelSet modelSet) {
        super(parent);
        this.model = new UtahraptorClawBootsModel(modelSet.bakeLayer(UtahraptorClawBootsModel.LAYER_LOCATION));
    }

    @Override
    public void render(PoseStack poseStack, MultiBufferSource buffer, int packedLight,
                       AbstractClientPlayer player, float limbSwing, float limbSwingAmount,
                       float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
        if (player.isInvisible() || !ClawBootsHelper.isWearingClawBoots(player)) {
            return;
        }
        this.model.setupAnim(this.getParentModel());
        VertexConsumer consumer = buffer.getBuffer(RenderType.entityCutoutNoCull(TEXTURE));
        this.model.renderToBuffer(poseStack, consumer, packedLight, OverlayTexture.NO_OVERLAY, 1.0F, 1.0F, 1.0F, 1.0F);
    }
}
