package me.karadayi.primalsovereign.mixin;

import me.karadayi.primalsovereign.client.cinematic.BossIntroClientController;
import me.karadayi.primalsovereign.client.cinematic.PinPlayerTracker;
import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Overrides the camera position and orientation during the Acrocanthosaurus boss intro cutscene
 * without teleporting the player entity.
 */
@Mixin(Camera.class)
public abstract class CameraMixin {
    @Shadow
    private boolean detached;

    @Shadow
    public abstract Vec3 getPosition();

    @Shadow
    public abstract float getYRot();

    @Shadow
    public abstract float getXRot();

    @Shadow
    protected abstract void setPosition(Vec3 pos);

    @Shadow
    protected abstract void setRotation(float yRot, float xRot);

    @Inject(method = "setup", at = @At("TAIL"))
    private void primalsovereign$applyBossIntroCamera(BlockGetter level, Entity entity, boolean detached,
                                                      boolean thirdPersonReverse, float partialTick, CallbackInfo ci) {
        if (BossIntroClientController.isActive()) {
            BossIntroClientController.CameraPose pose = BossIntroClientController.computeCameraPose(level, entity, partialTick);
            if (pose != null) {
                this.detached = true;
                this.setPosition(pose.position());
                this.setRotation(pose.yaw(), pose.pitch());
            }
            return;
        }
        if (PinPlayerTracker.isLocalPlayerPinned()) {
            BossIntroClientController.CameraPose pose = PinPlayerTracker.computePinnedCameraPose(entity, partialTick);
            if (pose != null) {
                this.detached = true;
                this.setPosition(pose.position());
                this.setRotation(pose.yaw(), pose.pitch());
            }
            return;
        }
        if (BossIntroClientController.hasCombatShake()) {
            Vec3 pos = this.getPosition();
            this.setPosition(pos.add(0.0D, BossIntroClientController.getCombatVerticalShake(partialTick), 0.0D));
            this.setRotation(
                    this.getYRot() + BossIntroClientController.getCombatYawShake(partialTick),
                    this.getXRot() + BossIntroClientController.getCombatPitchShake(partialTick)
            );
        }
    }
}
