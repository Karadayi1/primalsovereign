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
import net.minecraft.util.Mth;

/**
 * Faithful 3-root arm-coupled 3D model for the Utahraptor Feather Poncho (128x128, strict 1:1 UV scale).
 * <ul>
 *     <li>{@code torso_poncho}: Olive-leather collar/shoulder yoke, 3D-extruded hemp X-lacing with dangling
 *     tails, 3 cascaded zero-thickness alpha-cutout feather shingle tiers in front &amp; back ending in
 *     pronounced V-points, plus 45° corner feather gussets bridging seamlessly to the shoulders.</li>
 *     <li>{@code right_arm_poncho} &amp; {@code left_arm_poncho}: Bound directly to {@code PlayerModel.rightArm}
 *     and {@code leftArm} (with Alex slim y-pivot normalization so Netherite pauldrons never clip).
 *     Encapsulates the shoulder dome cleanly, wraps the upper arm in outward-flaring crimson/ochre coverts,
 *     and unfolds an underarm secondary web + primary flight-feather fan during T-pose gliding.</li>
 * </ul>
 */
public class UtahraptorPonchoModel extends Model {
    public static final ModelLayerLocation LAYER_LOCATION =
            new ModelLayerLocation(new ResourceLocation(Primalsovereign.MODID, "utahraptor_poncho"), "main");

    private final ModelPart root;
    private final ModelPart torsoPoncho;
    private final ModelPart frontTier1;
    private final ModelPart frontTier2;
    private final ModelPart frontTier3;
    private final ModelPart backTier1;
    private final ModelPart backTier2;
    private final ModelPart backTier3;
    private final ModelPart rightArmPoncho;
    private final ModelPart rightUnderarmWeb;
    private final ModelPart rightPrimaryOuter;
    private final ModelPart rightPrimaryTip;
    private final ModelPart leftArmPoncho;
    private final ModelPart leftUnderarmWeb;
    private final ModelPart leftPrimaryOuter;
    private final ModelPart leftPrimaryTip;

    public UtahraptorPonchoModel(ModelPart root) {
        super(RenderType::entityCutoutNoCull);
        this.root = root;
        this.torsoPoncho = root.getChild("torso_poncho");
        ModelPart front = this.torsoPoncho.getChild("front_feather_tiers");
        this.frontTier1 = front.getChild("front_tier_1");
        this.frontTier2 = front.getChild("front_tier_2");
        this.frontTier3 = front.getChild("front_tier_3");
        ModelPart back = this.torsoPoncho.getChild("back_feather_tiers");
        this.backTier1 = back.getChild("back_tier_1");
        this.backTier2 = back.getChild("back_tier_2");
        this.backTier3 = back.getChild("back_tier_3");

        this.rightArmPoncho = root.getChild("right_arm_poncho");
        this.rightUnderarmWeb = this.rightArmPoncho.getChild("right_underarm_web");
        ModelPart rFan = this.rightArmPoncho.getChild("right_primary_fan");
        this.rightPrimaryOuter = rFan.getChild("right_primary_outer");
        this.rightPrimaryTip = rFan.getChild("right_primary_tip");

        this.leftArmPoncho = root.getChild("left_arm_poncho");
        this.leftUnderarmWeb = this.leftArmPoncho.getChild("left_underarm_web");
        ModelPart lFan = this.leftArmPoncho.getChild("left_primary_fan");
        this.leftPrimaryOuter = lFan.getChild("left_primary_outer");
        this.leftPrimaryTip = lFan.getChild("left_primary_tip");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition partRoot = mesh.getRoot();

        // ============================================================
        // 1. TORSO PONCHO (pivot 0,0,0 -> tracks PlayerModel.body)
        // Clears vanilla +1.0 chestplate (X[-5,5], Y[-1,13], Z[-3,3]) by >= 0.35px
        // ============================================================
        PartDefinition torso = partRoot.addOrReplaceChild("torso_poncho", CubeListBuilder.create(), PartPose.ZERO);

        PartDefinition yoke = torso.addOrReplaceChild("collar_yoke", CubeListBuilder.create(), PartPose.ZERO);
        // Back leather panel (Z = +2.3..+3.55 -> clears back armor Z=+3.0 by 0.55px)
        yoke.addOrReplaceChild(
                "yoke_back",
                CubeListBuilder.create().texOffs(0, 0).addBox(-5.0F, -1.35F, 1.55F, 10.0F, 5.0F, 2.0F),
                PartPose.ZERO
        );
        // Open-neck shoulder bridges (leave 4px U-neck open so player chin & helmet look clean)
        yoke.addOrReplaceChild(
                "yoke_bridge_r",
                CubeListBuilder.create().texOffs(52, 0).addBox(-5.45F, -1.45F, -3.45F, 4.0F, 2.0F, 7.0F),
                PartPose.ZERO
        );
        yoke.addOrReplaceChild(
                "yoke_bridge_l",
                CubeListBuilder.create().texOffs(52, 0).mirror().addBox(1.45F, -1.45F, -3.45F, 4.0F, 2.0F, 7.0F),
                PartPose.ZERO
        );
        // Front left & right leather chest panels flanking a 2.6px V-lacing slit
        yoke.addOrReplaceChild(
                "yoke_chest_r",
                CubeListBuilder.create().texOffs(26, 0).addBox(-5.30F, -0.55F, -3.55F, 4.0F, 5.0F, 2.0F),
                PartPose.ZERO
        );
        yoke.addOrReplaceChild(
                "yoke_chest_l",
                CubeListBuilder.create().texOffs(26, 0).mirror().addBox(1.30F, -0.55F, -3.55F, 4.0F, 5.0F, 2.0F),
                PartPose.ZERO
        );
        // Recessed central dark-leather V-backing (clears chestplate Z=-3.0 by 0.35px)
        yoke.addOrReplaceChild(
                "yoke_gusset",
                CubeListBuilder.create().texOffs(40, 0).addBox(-2.0F, 0.2F, -3.35F, 4.0F, 6.0F, 1.0F),
                PartPose.ZERO
        );
        // Side rib seals closing armpits when gliding
        yoke.addOrReplaceChild(
                "yoke_rib_r",
                CubeListBuilder.create().texOffs(76, 0).addBox(-5.35F, 0.0F, -3.0F, 1.0F, 4.0F, 6.0F),
                PartPose.ZERO
        );
        yoke.addOrReplaceChild(
                "yoke_rib_l",
                CubeListBuilder.create().texOffs(76, 0).mirror().addBox(4.35F, 0.0F, -3.0F, 1.0F, 4.0F, 6.0F),
                PartPose.ZERO
        );

        // 3D-extruded hemp / spider-string X-lacing (staggered in Z to eliminate z-fighting)
        PartDefinition lacing = torso.addOrReplaceChild("chest_lacing", CubeListBuilder.create(), PartPose.ZERO);
        lacing.addOrReplaceChild(
                "lace_x1_a",
                CubeListBuilder.create().texOffs(92, 0).addBox(-1.5F, -0.5F, -0.5F, 3.0F, 1.0F, 1.0F, new CubeDeformation(-0.22F)),
                PartPose.offsetAndRotation(0.0F, 1.3F, -3.72F, 0.0F, 0.0F, 0.48F)
        );
        lacing.addOrReplaceChild(
                "lace_x1_b",
                CubeListBuilder.create().texOffs(92, 0).addBox(-1.5F, -0.5F, -0.5F, 3.0F, 1.0F, 1.0F, new CubeDeformation(-0.22F)),
                PartPose.offsetAndRotation(0.0F, 1.3F, -3.86F, 0.0F, 0.0F, -0.48F)
        );
        lacing.addOrReplaceChild(
                "lace_x2_a",
                CubeListBuilder.create().texOffs(92, 0).addBox(-1.5F, -0.5F, -0.5F, 3.0F, 1.0F, 1.0F, new CubeDeformation(-0.24F)),
                PartPose.offsetAndRotation(0.0F, 2.7F, -3.76F, 0.0F, 0.0F, 0.52F)
        );
        lacing.addOrReplaceChild(
                "lace_x2_b",
                CubeListBuilder.create().texOffs(92, 0).addBox(-1.5F, -0.5F, -0.5F, 3.0F, 1.0F, 1.0F, new CubeDeformation(-0.24F)),
                PartPose.offsetAndRotation(0.0F, 2.7F, -3.90F, 0.0F, 0.0F, -0.52F)
        );
        // Two dangling vertical cord tails
        lacing.addOrReplaceChild(
                "lace_tail_r",
                CubeListBuilder.create().texOffs(102, 0).addBox(-0.5F, 0.0F, -0.5F, 1.0F, 3.0F, 1.0F, new CubeDeformation(-0.26F)),
                PartPose.offsetAndRotation(-1.05F, 3.1F, -3.85F, -0.14F, 0.0F, 0.12F)
        );
        lacing.addOrReplaceChild(
                "lace_tail_l",
                CubeListBuilder.create().texOffs(102, 0).addBox(-0.5F, 0.0F, -0.5F, 1.0F, 3.0F, 1.0F, new CubeDeformation(-0.26F)),
                PartPose.offsetAndRotation(1.05F, 3.1F, -3.85F, -0.14F, 0.0F, -0.12F)
        );

        // Front 3 cascading zero-thickness cutout feather shingle tiers + dark under-plumage + 45° corner gussets
        PartDefinition front = torso.addOrReplaceChild("front_feather_tiers", CubeListBuilder.create(), PartPose.ZERO);
        front.addOrReplaceChild(
                "front_under",
                CubeListBuilder.create().texOffs(66, 26).addBox(-3.5F, 0.0F, 0.0F, 7.0F, 6.0F, 0.0F),
                PartPose.offsetAndRotation(0.0F, 4.0F, -3.38F, -0.14F, 0.0F, 0.0F)
        );
        front.addOrReplaceChild(
                "front_tier_1",
                CubeListBuilder.create().texOffs(0, 26).addBox(-5.0F, 0.0F, 0.0F, 10.0F, 4.0F, 0.0F),
                PartPose.offsetAndRotation(0.0F, 3.15F, -3.62F, -0.18F, 0.0F, 0.0F)
        );
        front.addOrReplaceChild(
                "front_tier_2",
                CubeListBuilder.create().texOffs(24, 26).addBox(-4.5F, 0.0F, 0.0F, 9.0F, 5.0F, 0.0F),
                PartPose.offsetAndRotation(0.0F, 5.15F, -3.95F, -0.24F, 0.0F, 0.0F)
        );
        front.addOrReplaceChild(
                "front_tier_3",
                CubeListBuilder.create().texOffs(46, 26).addBox(-4.0F, 0.0F, 0.0F, 8.0F, 6.0F, 0.0F),
                PartPose.offsetAndRotation(0.0F, 7.10F, -4.30F, -0.30F, 0.0F, 0.0F)
        );
        // Angled 45° front corner feather gussets closing chest <-> shoulder gap
        front.addOrReplaceChild(
                "front_corner_r",
                CubeListBuilder.create().texOffs(90, 44).addBox(-2.0F, 0.0F, 0.0F, 4.0F, 6.0F, 0.0F),
                PartPose.offsetAndRotation(-5.15F, 3.3F, -2.42F, -0.16F, 0.72F, 0.10F)
        );
        front.addOrReplaceChild(
                "front_corner_l",
                CubeListBuilder.create().texOffs(90, 44).mirror().addBox(-2.0F, 0.0F, 0.0F, 4.0F, 6.0F, 0.0F),
                PartPose.offsetAndRotation(5.15F, 3.3F, -2.42F, -0.16F, -0.72F, -0.10F)
        );

        // Back 3 cascading zero-thickness cutout feather shingle tiers + under-plumage + 45° back corner gussets
        PartDefinition back = torso.addOrReplaceChild("back_feather_tiers", CubeListBuilder.create(), PartPose.ZERO);
        back.addOrReplaceChild(
                "back_under",
                CubeListBuilder.create().texOffs(70, 44).addBox(-4.0F, 0.0F, 0.0F, 8.0F, 8.0F, 0.0F),
                PartPose.offsetAndRotation(0.0F, 3.6F, 3.38F, 0.18F, 0.0F, 0.0F)
        );
        back.addOrReplaceChild(
                "back_tier_1",
                CubeListBuilder.create().texOffs(0, 44).addBox(-5.0F, 0.0F, 0.0F, 10.0F, 5.0F, 0.0F),
                PartPose.offsetAndRotation(0.0F, 2.75F, 3.62F, 0.22F, 0.0F, 0.0F)
        );
        back.addOrReplaceChild(
                "back_tier_2",
                CubeListBuilder.create().texOffs(24, 44).addBox(-5.0F, 0.0F, 0.0F, 10.0F, 5.0F, 0.0F),
                PartPose.offsetAndRotation(0.0F, 5.25F, 4.02F, 0.28F, 0.0F, 0.0F)
        );
        back.addOrReplaceChild(
                "back_tier_3",
                CubeListBuilder.create().texOffs(48, 44).addBox(-4.5F, 0.0F, 0.0F, 9.0F, 7.0F, 0.0F),
                PartPose.offsetAndRotation(0.0F, 7.80F, 4.45F, 0.34F, 0.0F, 0.0F)
        );
        back.addOrReplaceChild(
                "back_corner_r",
                CubeListBuilder.create().texOffs(90, 44).addBox(-2.0F, 0.0F, 0.0F, 4.0F, 6.0F, 0.0F),
                PartPose.offsetAndRotation(-5.15F, 3.1F, 2.52F, 0.18F, -0.72F, 0.10F)
        );
        back.addOrReplaceChild(
                "back_corner_l",
                CubeListBuilder.create().texOffs(90, 44).mirror().addBox(-2.0F, 0.0F, 0.0F, 4.0F, 6.0F, 0.0F),
                PartPose.offsetAndRotation(5.15F, 3.1F, 2.52F, 0.18F, 0.72F, -0.10F)
        );

        // ============================================================
        // 2. RIGHT ARM PONCHO (pivot -5,2,0 -> tracks PlayerModel.rightArm)
        // Outer chestplate arm local space: X[-4,2], Y[-3,11], Z[-3,3]
        // ============================================================
        PartDefinition rArm = partRoot.addOrReplaceChild("right_arm_poncho", CubeListBuilder.create(), PartPose.offset(-5.0F, 2.0F, 0.0F));
        // Wide rounded leather shoulder cap (clears Netherite pauldron by +0.45px everywhere!)
        rArm.addOrReplaceChild(
                "r_shoulder_cap",
                CubeListBuilder.create().texOffs(0, 12).addBox(-4.45F, -3.50F, -3.45F, 7.0F, 4.0F, 7.0F),
                PartPose.ZERO
        );
        rArm.addOrReplaceChild(
                "r_cap_top",
                CubeListBuilder.create().texOffs(28, 12).addBox(-3.6F, -4.05F, -2.95F, 5.0F, 1.0F, 6.0F),
                PartPose.ZERO
        );
        // Outward-flaring 2-tier upper feather coverts wrapping outer/front/back of shoulder
        rArm.addOrReplaceChild(
                "r_coverts_outer_1",
                CubeListBuilder.create().texOffs(0, 64).addBox(0.0F, 0.0F, -3.5F, 0.0F, 5.0F, 7.0F),
                PartPose.offsetAndRotation(-4.55F, -1.0F, 0.0F, 0.0F, 0.0F, 0.24F)
        );
        rArm.addOrReplaceChild(
                "r_coverts_outer_2",
                CubeListBuilder.create().texOffs(18, 64).addBox(0.0F, 0.0F, -3.5F, 0.0F, 6.0F, 7.0F),
                PartPose.offsetAndRotation(-4.95F, 2.0F, 0.0F, 0.0F, 0.0F, 0.16F)
        );
        rArm.addOrReplaceChild(
                "r_coverts_front",
                CubeListBuilder.create().texOffs(36, 64).addBox(-3.0F, 0.0F, 0.0F, 6.0F, 5.0F, 0.0F),
                PartPose.offsetAndRotation(-1.4F, 0.2F, -3.70F, -0.18F, 0.0F, 0.0F)
        );
        rArm.addOrReplaceChild(
                "r_coverts_back",
                CubeListBuilder.create().texOffs(36, 64).addBox(-3.0F, 0.0F, 0.0F, 6.0F, 5.0F, 0.0F),
                PartPose.offsetAndRotation(-1.4F, 0.2F, 3.70F, 0.18F, 0.0F, 0.0F)
        );
        // Underarm secondary feather web (patagium): folded behind arm at rest -> bridges armpit to elbow when gliding
        rArm.addOrReplaceChild(
                "right_underarm_web",
                CubeListBuilder.create().texOffs(52, 64).addBox(0.0F, 0.0F, 0.0F, 6.0F, 7.0F, 0.0F),
                PartPose.offsetAndRotation(1.15F, 0.2F, 2.2F, 0.65F, 0.25F, 0.0F)
        );
        // Forearm primary flight-feather fan: tucked at rest -> extends past fingertips when gliding
        PartDefinition rFan = rArm.addOrReplaceChild("right_primary_fan", CubeListBuilder.create(), PartPose.ZERO);
        rFan.addOrReplaceChild(
                "right_primary_outer",
                CubeListBuilder.create().texOffs(68, 64).addBox(0.0F, 0.0F, 0.0F, 7.0F, 8.0F, 0.0F),
                PartPose.offsetAndRotation(-3.6F, 4.2F, 2.3F, 0.72F, 0.10F, 0.0F)
        );
        rFan.addOrReplaceChild(
                "right_primary_tip",
                CubeListBuilder.create().texOffs(86, 64).addBox(0.0F, 0.0F, 0.0F, 6.0F, 8.0F, 0.0F),
                PartPose.offsetAndRotation(-4.2F, 7.4F, 2.5F, 0.80F, 0.16F, 0.0F)
        );

        // ============================================================
        // 3. LEFT ARM PONCHO (exact X-mirror, pivot +5,2,0 -> tracks PlayerModel.leftArm)
        // ============================================================
        PartDefinition lArm = partRoot.addOrReplaceChild("left_arm_poncho", CubeListBuilder.create(), PartPose.offset(5.0F, 2.0F, 0.0F));
        lArm.addOrReplaceChild(
                "l_shoulder_cap",
                CubeListBuilder.create().texOffs(0, 12).mirror().addBox(-2.55F, -3.50F, -3.45F, 7.0F, 4.0F, 7.0F),
                PartPose.ZERO
        );
        lArm.addOrReplaceChild(
                "l_cap_top",
                CubeListBuilder.create().texOffs(28, 12).mirror().addBox(-1.4F, -4.05F, -2.95F, 5.0F, 1.0F, 6.0F),
                PartPose.ZERO
        );
        lArm.addOrReplaceChild(
                "l_coverts_outer_1",
                CubeListBuilder.create().texOffs(0, 64).mirror().addBox(0.0F, 0.0F, -3.5F, 0.0F, 5.0F, 7.0F),
                PartPose.offsetAndRotation(4.55F, -1.0F, 0.0F, 0.0F, 0.0F, -0.24F)
        );
        lArm.addOrReplaceChild(
                "l_coverts_outer_2",
                CubeListBuilder.create().texOffs(18, 64).mirror().addBox(0.0F, 0.0F, -3.5F, 0.0F, 6.0F, 7.0F),
                PartPose.offsetAndRotation(4.95F, 2.0F, 0.0F, 0.0F, 0.0F, -0.16F)
        );
        lArm.addOrReplaceChild(
                "l_coverts_front",
                CubeListBuilder.create().texOffs(36, 64).mirror().addBox(-3.0F, 0.0F, 0.0F, 6.0F, 5.0F, 0.0F),
                PartPose.offsetAndRotation(1.4F, 0.2F, -3.70F, -0.18F, 0.0F, 0.0F)
        );
        lArm.addOrReplaceChild(
                "l_coverts_back",
                CubeListBuilder.create().texOffs(36, 64).mirror().addBox(-3.0F, 0.0F, 0.0F, 6.0F, 5.0F, 0.0F),
                PartPose.offsetAndRotation(1.4F, 0.2F, 3.70F, 0.18F, 0.0F, 0.0F)
        );
        lArm.addOrReplaceChild(
                "left_underarm_web",
                CubeListBuilder.create().texOffs(52, 64).mirror().addBox(-6.0F, 0.0F, 0.0F, 6.0F, 7.0F, 0.0F),
                PartPose.offsetAndRotation(-1.15F, 0.2F, 2.2F, 0.65F, -0.25F, 0.0F)
        );
        PartDefinition lFan = lArm.addOrReplaceChild("left_primary_fan", CubeListBuilder.create(), PartPose.ZERO);
        lFan.addOrReplaceChild(
                "left_primary_outer",
                CubeListBuilder.create().texOffs(68, 64).mirror().addBox(-7.0F, 0.0F, 0.0F, 7.0F, 8.0F, 0.0F),
                PartPose.offsetAndRotation(3.6F, 4.2F, 2.3F, 0.72F, -0.10F, 0.0F)
        );
        lFan.addOrReplaceChild(
                "left_primary_tip",
                CubeListBuilder.create().texOffs(86, 64).mirror().addBox(-6.0F, 0.0F, 0.0F, 6.0F, 8.0F, 0.0F),
                PartPose.offsetAndRotation(4.2F, 7.4F, 2.5F, 0.80F, -0.16F, 0.0F)
        );

        return LayerDefinition.create(mesh, 128, 128);
    }

    public void setupAnim(PlayerModel<?> parent, float glide, float bankDeg,
                          float limbSwing, float limbSwingAmount, float ageInTicks) {
        // Smoothstep easing for organic wing unfurl
        float g = glide * glide * (3.0F - 2.0F * glide);
        float bankRad = bankDeg * Mth.DEG_TO_RAD;

        // Bind torso & both arms directly to PlayerModel so 0% clipping occurs in any pose
        this.torsoPoncho.copyFrom(parent.body);
        this.rightArmPoncho.copyFrom(parent.rightArm);
        this.leftArmPoncho.copyFrom(parent.leftArm);
        // Normalize y-pivot for Alex slim skins (naked arm sits at +2.5 while armor pauldrons render at +2.0)
        float armorArmY = parent.body.y + 2.0F;
        this.rightArmPoncho.y = armorArmY;
        this.leftArmPoncho.y = armorArmY;

        float walkSway = Mth.sin(limbSwing * 0.6662F) * 0.06F * limbSwingAmount * (1.0F - g);
        float idleBreath = Mth.sin(ageInTicks * 0.08F) * 0.018F;
        // Phase-locked flutter synced to arm sway frequency in HumanoidModelMixin
        float flutter = Mth.sin(ageInTicks * 0.28F - 0.65F) * 0.055F * g;

        // Cascading front feather tiers
        this.frontTier1.xRot = -0.18F + idleBreath + walkSway * 0.5F;
        this.frontTier2.xRot = -0.24F + idleBreath + walkSway * 0.8F;
        this.frontTier3.xRot = -0.30F + idleBreath + walkSway * 1.1F;

        // Cascading back cape tiers billow progressively in slipstream + lateral bank sway
        this.backTier1.xRot = Mth.lerp(g, 0.22F + idleBreath, 0.52F) + Math.abs(walkSway) * 0.7F + flutter * 0.5F;
        this.backTier2.xRot = Mth.lerp(g, 0.28F + idleBreath, 0.74F) + Math.abs(walkSway) * 0.9F + flutter * 0.8F;
        this.backTier3.xRot = Mth.lerp(g, 0.34F + idleBreath, 0.96F) + Math.abs(walkSway) * 1.1F + flutter * 1.1F;
        this.backTier2.zRot = -bankRad * 0.32F * g;
        this.backTier3.zRot = -bankRad * 0.50F * g;

        // Underarm secondary web (folded behind arm at rest -> bridges armpit to elbow when gliding!)
        this.rightUnderarmWeb.xScale = Mth.lerp(g, 0.20F, 1.0F);
        this.rightUnderarmWeb.yScale = Mth.lerp(g, 0.55F, 1.0F);
        this.rightUnderarmWeb.xRot = Mth.lerp(g, 0.10F, 1.12F) + flutter * 0.7F;
        this.rightUnderarmWeb.yRot = Mth.lerp(g, -1.25F, 0.12F);

        this.leftUnderarmWeb.xScale = Mth.lerp(g, 0.20F, 1.0F);
        this.leftUnderarmWeb.yScale = Mth.lerp(g, 0.55F, 1.0F);
        this.leftUnderarmWeb.xRot = Mth.lerp(g, 0.10F, 1.12F) + flutter * 0.7F;
        this.leftUnderarmWeb.yRot = Mth.lerp(g, 1.25F, -0.12F);

        // Primary flight-feather fan (nested behind sleeve at rest -> sweeps outward past fingertips when gliding!)
        float fanScale = Mth.lerp(g, 0.25F, 1.0F);
        this.rightPrimaryOuter.xScale = fanScale;
        this.rightPrimaryOuter.yScale = Mth.lerp(g, 0.30F, 1.0F);
        this.rightPrimaryOuter.xRot = Mth.lerp(g, 0.08F, 1.18F) + flutter * 0.9F;
        this.rightPrimaryOuter.yRot = Mth.lerp(g, -1.30F, 0.06F);

        this.rightPrimaryTip.xScale = Mth.lerp(g, 0.10F, 1.0F);
        this.rightPrimaryTip.yScale = Mth.lerp(g, 0.20F, 1.0F);
        this.rightPrimaryTip.xRot = Mth.lerp(g, 0.08F, 1.28F) + flutter * 1.2F;
        this.rightPrimaryTip.yRot = Mth.lerp(g, -1.30F, 0.14F);

        this.leftPrimaryOuter.xScale = fanScale;
        this.leftPrimaryOuter.yScale = Mth.lerp(g, 0.30F, 1.0F);
        this.leftPrimaryOuter.xRot = Mth.lerp(g, 0.08F, 1.18F) + flutter * 0.9F;
        this.leftPrimaryOuter.yRot = Mth.lerp(g, 1.30F, -0.06F);

        this.leftPrimaryTip.xScale = Mth.lerp(g, 0.10F, 1.0F);
        this.leftPrimaryTip.yScale = Mth.lerp(g, 0.20F, 1.0F);
        this.leftPrimaryTip.xRot = Mth.lerp(g, 0.08F, 1.28F) + flutter * 1.2F;
        this.leftPrimaryTip.yRot = Mth.lerp(g, 1.30F, -0.14F);
    }

    @Override
    public void renderToBuffer(PoseStack poseStack, VertexConsumer buffer, int packedLight, int packedOverlay,
                               float red, float green, float blue, float alpha) {
        this.root.render(poseStack, buffer, packedLight, packedOverlay, red, green, blue, alpha);
    }
}
