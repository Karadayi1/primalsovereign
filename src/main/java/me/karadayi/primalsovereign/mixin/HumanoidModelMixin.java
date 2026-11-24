package me.karadayi.primalsovereign.mixin;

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
    @Shadow @Final public ModelPart body;

    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
    private void primalsovereign$applyShieldSlamPose(T entity, float limbSwing, float limbSwingAmount,
                                                     float ageInTicks, float netHeadYaw, float headPitch,
                                                     CallbackInfo ci) {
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
