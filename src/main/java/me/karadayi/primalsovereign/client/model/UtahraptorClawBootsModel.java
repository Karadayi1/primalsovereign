package me.karadayi.primalsovereign.client.model;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import me.karadayi.primalsovereign.Primalsovereign;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;

/**
 * 3D sculpted Utahraptor Sickle-Claw attachment model (64x64, 1:1 Box-UV) designed to sit cleanly
 * over any vanilla/modded boots (including Netherite {@code CubeDeformation(1.0F)}) with zero clipping.
 * Each boot has: two olive cordage straps, a front toe guard, two curved front sickle claws with
 * pale bone clasps, and two outer ankle climbing spurs.
 */
public class UtahraptorClawBootsModel extends Model {
    public static final ModelLayerLocation LAYER_LOCATION =
            new ModelLayerLocation(new ResourceLocation(Primalsovereign.MODID, "utahraptor_claw_boots"), "main");

    private final ModelPart root;
    private final ModelPart rightBoot;
    private final ModelPart leftBoot;

    public UtahraptorClawBootsModel(ModelPart root) {
        super(RenderType::entityCutoutNoCull);
        this.root = root;
        this.rightBoot = root.getChild("right_boot_claws");
        this.leftBoot = root.getChild("left_boot_claws");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition partRoot = mesh.getRoot();

        buildBoot(partRoot, "right_boot_claws", -1.9F, true);
        buildBoot(partRoot, "left_boot_claws", 1.9F, false);

        return LayerDefinition.create(mesh, 64, 64);
    }

    private static void buildBoot(PartDefinition partRoot, String name, float legX, boolean isRight) {
        float outSign = isRight ? -1.0F : 1.0F;
        PartDefinition boot = partRoot.addOrReplaceChild(name, CubeListBuilder.create(), PartPose.offset(legX, 12.0F, 0.0F));

        // Upper & lower olive hemp cord straps (clear Netherite boots [-3..+3] by +0.32..+0.36px)
        boot.addOrReplaceChild(
                "strap_upper",
                CubeListBuilder.create().texOffs(0, 0).addBox(-3.0F, 6.4F, -3.0F, 6.0F, 1.0F, 6.0F, new CubeDeformation(0.32F)),
                PartPose.ZERO
        );
        boot.addOrReplaceChild(
                "strap_lower",
                CubeListBuilder.create().texOffs(26, 0).addBox(-3.0F, 8.6F, -3.0F, 6.0F, 1.0F, 6.0F, new CubeDeformation(0.36F)),
                PartPose.rotation(0.06F, 0.0F, 0.0F)
        );
        // Front toe-guard plate anchoring both front sickle claws
        boot.addOrReplaceChild(
                "toe_guard",
                CubeListBuilder.create().texOffs(0, 20).addBox(-3.0F, 10.1F, -3.55F, 6.0F, 2.0F, 1.0F, new CubeDeformation(0.15F)),
                PartPose.ZERO
        );

        // Two front sickle claws (outer toe slightly wider than inner toe)
        addFrontClaw(boot, "front_claw_outer", outSign * 1.75F, 10.65F, -3.55F, outSign * 0.10F);
        addFrontClaw(boot, "front_claw_inner", -outSign * 0.95F, 10.65F, -3.55F, -outSign * 0.06F);

        // Two outer ankle climbing spurs matching the concept art
        addAnkleSpur(boot, "ankle_spur_upper", outSign * 3.35F, 7.35F, 0.55F, outSign);
        addAnkleSpur(boot, "ankle_spur_lower", outSign * 3.35F, 9.55F, 0.85F, outSign);
    }

    private static void addFrontClaw(PartDefinition parent, String name, float x, float y, float z, float yaw) {
        PartDefinition claw = parent.addOrReplaceChild(name, CubeListBuilder.create(), PartPose.offsetAndRotation(x, y, z, 0.0F, yaw, 0.0F));
        claw.addOrReplaceChild(
                name + "_knuckle",
                CubeListBuilder.create().texOffs(0, 12).addBox(-0.5F, -0.5F, -1.6F, 1.0F, 1.0F, 2.0F, new CubeDeformation(0.12F)),
                PartPose.ZERO
        );
        claw.addOrReplaceChild(
                name + "_arch",
                CubeListBuilder.create().texOffs(8, 12).addBox(-0.5F, -0.5F, -1.8F, 1.0F, 1.0F, 2.0F, new CubeDeformation(-0.08F)),
                PartPose.offsetAndRotation(0.0F, 0.18F, -1.35F, 0.42F, 0.0F, 0.0F)
        );
        claw.addOrReplaceChild(
                name + "_tip",
                CubeListBuilder.create().texOffs(16, 12).addBox(-0.5F, 0.0F, -0.5F, 1.0F, 2.0F, 1.0F, new CubeDeformation(-0.14F)),
                PartPose.offsetAndRotation(0.0F, 0.55F, -2.55F, -0.35F, 0.0F, 0.0F)
        );
    }

    private static void addAnkleSpur(PartDefinition parent, String name, float x, float y, float z, float outSign) {
        PartDefinition spur = parent.addOrReplaceChild(name, CubeListBuilder.create(), PartPose.offset(x, y, z));
        spur.addOrReplaceChild(
                name + "_knuckle",
                CubeListBuilder.create().texOffs(24, 12).addBox(-0.5F, -1.0F, -0.5F, 1.0F, 2.0F, 1.0F, new CubeDeformation(0.05F)),
                PartPose.ZERO
        );
        spur.addOrReplaceChild(
                name + "_base",
                CubeListBuilder.create().texOffs(32, 12).addBox(-0.5F, -0.5F, 0.0F, 1.0F, 1.0F, 2.0F, new CubeDeformation(-0.08F)),
                PartPose.offsetAndRotation(outSign * 0.25F, -0.15F, 0.1F, 0.35F, outSign * 0.35F, 0.0F)
        );
        spur.addOrReplaceChild(
                name + "_tip",
                CubeListBuilder.create().texOffs(40, 12).addBox(-0.5F, -1.8F, -0.5F, 1.0F, 2.0F, 1.0F, new CubeDeformation(-0.15F)),
                PartPose.offsetAndRotation(outSign * 0.72F, -0.58F, 1.65F, 0.55F, outSign * 0.25F, 0.0F)
        );
    }

    public void setupAnim(PlayerModel<?> parent) {
        this.rightBoot.copyFrom(parent.rightLeg);
        this.leftBoot.copyFrom(parent.leftLeg);
    }

    @Override
    public void renderToBuffer(PoseStack poseStack, VertexConsumer buffer, int packedLight, int packedOverlay,
                               float red, float green, float blue, float alpha) {
        this.root.render(poseStack, buffer, packedLight, packedOverlay, red, green, blue, alpha);
    }
}
