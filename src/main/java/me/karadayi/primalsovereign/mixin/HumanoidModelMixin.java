package me.karadayi.primalsovereign.mixin;

import me.karadayi.primalsovereign.client.cinematic.MinionLatchTracker;
import me.karadayi.primalsovereign.client.cinematic.PinPlayerTracker;
import me.karadayi.primalsovereign.client.cinematic.PonchoGlideTracker;
import me.karadayi.primalsovereign.client.cinematic.ShieldSlamAnimTracker;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Animates both arms and torso of a player planting the Acrocanthosaurus Dorsal Shield
 * into the ground with both hands during the seismic slam ability.
 */
@Mixin(HumanoidModel.class)
public abstract class HumanoidModelMixin<T extends LivingEntity> {
    @Shadow @Final public ModelPart rightArm;
    @Shadow @Final public ModelPart leftArm;
    @Shadow @Final public ModelPart rightLeg;
    @Shadow @Final public ModelPart leftLeg;
    @Shadow @Final public ModelPart body;
    @Shadow @Final public ModelPart head;
    @Shadow @Final public ModelPart hat;

    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
    private void primalsovereign$applyShieldSlamPose(T entity, float limbSwing, float limbSwingAmount,
                                                     float ageInTicks, float netHeadYaw, float headPitch,
                                                     CallbackInfo ci) {
        if (PinPlayerTracker.isPinned(entity.getId())) {
            float thrash = Mth.sin(ageInTicks * 0.95F) * 0.18F;
            this.rightArm.xRot = -1.75F + thrash;
            this.leftArm.xRot = -1.65F - thrash;
            this.rightArm.zRot = 0.25F;
            this.leftArm.zRot = -0.25F;
            this.rightLeg.xRot = -0.15F + thrash * 0.6F;
            this.leftLeg.xRot = -0.08F - thrash * 0.6F;
            this.rightLeg.zRot = 0.14F;
            this.leftLeg.zRot = -0.14F;
            this.body.xRot = 0.0F;
            return;
        }
        int latchMask = MinionLatchTracker.getMask(entity.getId());
        if (latchMask != 0) {
            float thrash = Mth.sin(ageInTicks * 1.15F) * 0.14F;
            if ((latchMask & MinionLatchTracker.BIT_RIGHT_ARM) != 0) {
                this.rightArm.xRot = -1.15F + thrash;
                this.rightArm.zRot = 0.72F + thrash * 0.35F;
            }
            if ((latchMask & MinionLatchTracker.BIT_LEFT_ARM) != 0) {
                this.leftArm.xRot = -1.15F - thrash;
                this.leftArm.zRot = -0.72F - thrash * 0.35F;
            }
            if ((latchMask & MinionLatchTracker.BIT_LEG) != 0) {
                this.rightLeg.xRot = -0.45F + thrash * 0.7F;
                this.rightLeg.zRot = 0.25F;
            }
        }
        float partialTick = ageInTicks - Mth.floor(ageInTicks);
        float glide = PonchoGlideTracker.getSmoothedGlide(entity.getId(), partialTick);
        if (glide > 0.01F) {
            float g = glide * glide * (3.0F - 2.0F * glide);
            float bankRad = PonchoGlideTracker.getSmoothedBank(entity.getId(), partialTick) * Mth.DEG_TO_RAD;
            float sway = Mth.sin(ageInTicks * 0.28F) * 0.045F * g;
            float legSway = Mth.sin(ageInTicks * 0.22F) * 0.035F * g;

            this.rightArm.zRot = Mth.lerp(g, this.rightArm.zRot, 1.46F + bankRad * 0.22F) + sway;
            this.leftArm.zRot = Mth.lerp(g, this.leftArm.zRot, -1.46F + bankRad * 0.22F) - sway;
            this.rightArm.xRot = Mth.lerp(g, this.rightArm.xRot, 0.22F);
            this.leftArm.xRot = Mth.lerp(g, this.leftArm.xRot, 0.22F);
            this.rightArm.yRot = Mth.lerp(g, this.rightArm.yRot, 0.14F);
            this.leftArm.yRot = Mth.lerp(g, this.leftArm.yRot, -0.14F);

            this.rightLeg.xRot = Mth.lerp(g, this.rightLeg.xRot, 0.30F + legSway);
            this.leftLeg.xRot = Mth.lerp(g, this.leftLeg.xRot, 0.18F - legSway);
            this.rightLeg.zRot = Mth.lerp(g, this.rightLeg.zRot, 0.07F);
            this.leftLeg.zRot = Mth.lerp(g, this.leftLeg.zRot, -0.07F);

            this.head.xRot = Mth.clamp(this.head.xRot - 0.26F * g, -1.2F, 1.0F);
            this.hat.copyFrom(this.head);
            return;
        }
        float p = ShieldSlamAnimTracker.getProgress(entity.getId());
        if (p < 0.0F) {
            return;
        }

        // Phase A (0..0.28): raise both arms gripping shield overhead
        // Phase B (0.28..0.62): plant shield forcefully downward into the ground
        // Phase C (0.62..1.0): smoothly return to neutral pose
        float armPitch;
        float armInward;
        float torsoLean;
        if (p < 0.28F) {
            float t = p / 0.28F;
            armPitch = Mth.lerp(t, -0.6F, -2.15F);
            armInward = Mth.lerp(t, 0.2F, 0.52F);
            torsoLean = Mth.lerp(t, 0.0F, -0.14F);
        } else if (p < 0.62F) {
            float t = (p - 0.28F) / 0.34F;
            float snap = t * t;
            armPitch = Mth.lerp(snap, -2.15F, -0.45F);
            armInward = 0.55F;
            torsoLean = Mth.lerp(snap, -0.14F, 0.36F);
        } else {
            float t = (p - 0.62F) / 0.38F;
            armPitch = Mth.lerp(t, -0.45F, 0.0F);
            armInward = Mth.lerp(t, 0.55F, 0.0F);
            torsoLean = Mth.lerp(t, 0.36F, 0.0F);
        }

        this.rightArm.xRot = armPitch;
        this.leftArm.xRot = armPitch;
        this.rightArm.yRot = -armInward;
        this.leftArm.yRot = armInward;
        this.body.xRot = torsoLean;
    }
}
