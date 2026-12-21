package me.karadayi.primalsovereign.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import me.karadayi.primalsovereign.client.cinematic.PonchoGlideTracker;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Adds aerodynamic forward pitch and smooth turn banking to players gliding
 * with the Utahraptor Feather Poncho.
 */
@Mixin(PlayerRenderer.class)
public abstract class PlayerRendererMixin {
    @Inject(method = "setupRotations(Lnet/minecraft/client/player/AbstractClientPlayer;Lcom/mojang/blaze3d/vertex/PoseStack;FFF)V",
            at = @At("TAIL"))
    private void primalsovereign$applyPonchoGlideTilt(AbstractClientPlayer player, PoseStack poseStack,
                                                      float ageInTicks, float rotationYaw, float partialTick,
                                                      CallbackInfo ci) {
        float glide = PonchoGlideTracker.getSmoothedGlide(player.getId(), partialTick);
        if (glide <= 0.01F) {
            return;
        }
        float g = glide * glide * (3.0F - 2.0F * glide);
        Vec3 vel = player.getDeltaMovement();
        float horizSpeed = (float) Math.sqrt(vel.x * vel.x + vel.z * vel.z);
        float speedRatio = Mth.clamp(horizSpeed / 0.36F, 0.0F, 1.0F);
        float pitchDeg = Mth.lerp(speedRatio, 22.0F, 34.0F) * g;
        float bankDeg = PonchoGlideTracker.getSmoothedBank(player.getId(), partialTick) * g;

        poseStack.translate(0.0F, 0.95F, 0.0F);
        poseStack.mulPose(Axis.XP.rotationDegrees(-pitchDeg));
        poseStack.mulPose(Axis.ZP.rotationDegrees(bankDeg));
        poseStack.translate(0.0F, -0.95F, 0.0F);
    }
}
