package me.karadayi.primalsovereign.client.cinematic;

import com.mojang.blaze3d.vertex.PoseStack;
import me.karadayi.primalsovereign.Primalsovereign;
import me.karadayi.primalsovereign.entity.AcrocanthosaurusEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.MovementInputUpdateEvent;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Client-side Souls-like / Bosses' Rise cinematic camera, screen shake, and HUD
 * controller
 * for the Acrocanthosaurus cave-exit intro sequence:
 *
 * <ul>
 * <li>Shot 1 (0..55 ticks, wake_up): Slow low-angle dolly approaching the cave
 * as the boss rises.</li>
 * <li>Shot 2 (55..102 ticks, walk_scan): Side camera at back/spine height
 * tracking the boss walking
 * out of its cave with camera shake on each heavy footstep.</li>
 * <li>Shot 3 (102..164 ticks, end of walk_scan + roar2): Smooth glide back over
 * the player's shoulder
 * watching the boss scan around, spot the player, and unleash its roar + title
 * card.</li>
 * </ul>
 */
@Mod.EventBusSubscriber(modid = Primalsovereign.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class BossIntroClientController {
    private static final int WAKE_END = 55;
    private static final int SIDE_END = 102;
    private static final int ROAR_START = 119;
    private static final int ROAR_PEAK = 129;
    private static final int RETURN_BLEND_START = 152;

    // Phase 2 transition cutscene timeline (75 ticks = 3.75s)
    private static final int P2_EYE_END = 25;
    private static final int P2_ROAR_PEAK = 33;
    private static final int P2_RETURN_START = 65;

    private static int bossEntityId = -1;
    private static int elapsedTicks = 0;
    private static int totalTicks = 0;
    private static boolean active = false;
    private static boolean phase2Mode = false;
    private static float shakeIntensity = 0.0F;
    private static float sideSign = 1.0F;

    // Ambient combat camera tremor (footsteps, stomps, roars, impacts)
    private static float combatShakeIntensity = 0.0F;
    private static int combatShakeTicks = 0;
    private static int combatShakePhaseTicks = 0;

    private BossIntroClientController() {
    }

    public static void addCombatShake(float intensity, int durationTicks) {
        combatShakeIntensity = Math.min(2.0F, Math.max(combatShakeIntensity, intensity));
        combatShakeTicks = Math.max(combatShakeTicks, Math.max(1, durationTicks));
    }

    public static boolean hasCombatShake() {
        return combatShakeIntensity > 0.01F && combatShakeTicks > 0;
    }

    public static float getCombatYawShake(float partialTick) {
        if (!hasCombatShake()) {
            return 0.0F;
        }
        double phase = (combatShakePhaseTicks + partialTick) * 2.75D;
        return (float) (Math.sin(phase * 1.9D) * combatShakeIntensity * 1.85D);
    }

    public static float getCombatPitchShake(float partialTick) {
        if (!hasCombatShake()) {
            return 0.0F;
        }
        double phase = (combatShakePhaseTicks + partialTick) * 2.75D;
        return (float) (Math.cos(phase * 2.4D) * combatShakeIntensity * 1.50D);
    }

    public static double getCombatVerticalShake(float partialTick) {
        if (!hasCombatShake()) {
            return 0.0D;
        }
        double phase = (combatShakePhaseTicks + partialTick) * 2.75D;
        return Math.sin(phase * 3.1D) * combatShakeIntensity * 0.082D;
    }

    public static void startIntro(int entityId, int durationTicks) {
        bossEntityId = entityId;
        elapsedTicks = 0;
        totalTicks = Math.max(100, durationTicks);
        active = true;
        phase2Mode = false;
        shakeIntensity = 0.0F;
        sideSign = (entityId % 2 == 0) ? 1.0F : -1.0F;
    }

    public static void startPhase2(int entityId, int durationTicks) {
        bossEntityId = entityId;
        elapsedTicks = 0;
        totalTicks = Math.max(60, durationTicks);
        active = true;
        phase2Mode = true;
        shakeIntensity = 0.0F;
        sideSign = 1.0F;
    }

    public static void stopIntro() {
        active = false;
        phase2Mode = false;
        bossEntityId = -1;
        elapsedTicks = 0;
        totalTicks = 0;
        shakeIntensity = 0.0F;
    }

    public static boolean isActive() {
        return active;
    }

    public record CameraPose(Vec3 position, float yaw, float pitch) {
    }

    /**
     * Computes the interpolated cinematic camera position and angles for
     * {@code CameraMixin}.
     */
    public static CameraPose computeCameraPose(BlockGetter level, Entity cameraEntity, float partialTick) {
        if (!active) {
            return null;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || !(cameraEntity instanceof Player player)) {
            stopIntro();
            return null;
        }
        Entity entity = mc.level.getEntity(bossEntityId);
        if (!(entity instanceof AcrocanthosaurusEntity boss) || !boss.isAlive()) {
            stopIntro();
            return null;
        }

        float t = elapsedTicks + partialTick;
        if (t >= totalTicks) {
            stopIntro();
            return null;
        }

        Vec3 bossPos = new Vec3(
                Mth.lerp(partialTick, boss.xo, boss.getX()),
                Mth.lerp(partialTick, boss.yo, boss.getY()),
                Mth.lerp(partialTick, boss.zo, boss.getZ()));
        float bossYaw = Mth.rotLerp(partialTick, boss.yBodyRotO, boss.yBodyRot);
        Vec3 bossForward = Vec3.directionFromRotation(0.0F, bossYaw);
        Vec3 bossRight = new Vec3(-bossForward.z, 0.0D, bossForward.x);

        Vec3 playerEye = player.getEyePosition(partialTick);
        Vec3 toBossFromPlayer = bossPos.add(0.0D, 3.6D, 0.0D).subtract(playerEye);
        Vec3 playerHorizDir = new Vec3(toBossFromPlayer.x, 0.0D, toBossFromPlayer.z);
        if (playerHorizDir.lengthSqr() < 1.0E-4D) {
            playerHorizDir = bossForward.scale(-1.0D);
        } else {
            playerHorizDir = playerHorizDir.normalize();
        }
        Vec3 playerRight = new Vec3(-playerHorizDir.z, 0.0D, playerHorizDir.x);

        Vec3 camPos;
        Vec3 lookTarget;

        if (phase2Mode) {
            // Phase 2 Transition: Shot 1 = Hard-cut extreme close-up on the eyes as they turn crimson/rose
            // Shot 2 = Rapid whip zoom-out to low-angle wide shot of the skyward roar
            Vec3 eyeLook = bossPos.add(bossForward.scale(3.6D)).add(0.0D, 3.05D, 0.0D);
            Vec3 closeStart = bossPos.add(bossForward.scale(6.2D)).add(0.0D, 3.25D, 0.0D);
            Vec3 closeEnd = bossPos.add(bossForward.scale(5.5D)).add(0.0D, 3.15D, 0.0D);
            Vec3 wideRoarPos = bossPos.add(bossForward.scale(11.8D)).add(0.0D, 1.9D, 0.0D);
            Vec3 roarLook = bossPos.add(bossForward.scale(1.8D)).add(0.0D, 4.9D, 0.0D);

            if (t < P2_EYE_END) {
                float p = smoothstep(t / (float) P2_EYE_END);
                camPos = lerpVec(closeStart, closeEnd, p);
                lookTarget = eyeLook;
            } else if (t < P2_RETURN_START) {
                // Rapid whip zoom-out in the first 10 ticks, then hold dramatic low-angle roar shot
                float zoomP = smoothstep(Mth.clamp((t - P2_EYE_END) / 10.0F, 0.0F, 1.0F));
                camPos = lerpVec(closeEnd, wideRoarPos, zoomP);
                lookTarget = lerpVec(eyeLook, roarLook, zoomP);
            } else {
                float p = smoothstep((t - P2_RETURN_START) / (float) Math.max(1, totalTicks - P2_RETURN_START));
                camPos = lerpVec(wideRoarPos, playerEye, p);
                Vec3 playerLookDir = Vec3.directionFromRotation(player.getViewXRot(partialTick), player.getViewYRot(partialTick));
                lookTarget = lerpVec(roarLook, playerEye.add(playerLookDir.scale(10.0D)), p);
            }
        } else if (t < WAKE_END) {
            // Shot 1: Low-angle slow dolly approaching the sleeping/waking boss inside the
            // cave
            float p = smoothstep(t / (float) WAKE_END);
            double dist = Mth.lerp(p, 15.0D, 9.8D);
            double height = Mth.lerp(p, 2.3D, 3.3D);
            double lateral = Mth.lerp(p, sideSign * 2.2D, sideSign * 1.1D);
            camPos = bossPos.add(bossForward.scale(dist)).add(bossRight.scale(lateral)).add(0.0D, height, 0.0D);
            lookTarget = bossPos.add(bossForward.scale(1.6D)).add(0.0D, Mth.lerp(p, 1.8D, 3.8D), 0.0D);
        } else if (t < SIDE_END) {
            // Shot 2: Dramatic side camera at spine/back height tracking the boss walking
            // out of its cave
            float p = smoothstep((t - WAKE_END) / (float) (SIDE_END - WAKE_END));
            double sideDist = Mth.lerp(p, 5.4D, 6.2D) * sideSign;
            double fwdOffset = Mth.lerp(p, 2.2D, 3.6D);
            double height = Mth.lerp(p, 4.4D, 4.7D);
            camPos = bossPos.add(bossRight.scale(sideDist)).add(bossForward.scale(fwdOffset)).add(0.0D, height, 0.0D);
            lookTarget = bossPos.add(bossForward.scale(2.8D)).add(0.0D, 3.9D, 0.0D);
        } else {
            // Shot 3: Smooth glide from side-of-boss back to player's shoulder/face,
            // watching scan -> spot -> roar
            Vec3 sideEndPos = bossPos.add(bossRight.scale(6.2D * sideSign)).add(bossForward.scale(3.6D)).add(0.0D, 4.7D,
                    0.0D);
            Vec3 shoulderPos = playerEye
                    .subtract(playerHorizDir.scale(2.8D))
                    .add(playerRight.scale(sideSign * 0.95D))
                    .add(0.0D, 0.55D, 0.0D);

            Vec3 bossHeadTarget = bossPos.add(bossForward.scale(2.4D)).add(0.0D, 4.1D, 0.0D);

            if (t < ROAR_START) {
                float p = smoothstep((t - SIDE_END) / (float) (ROAR_START - SIDE_END));
                camPos = lerpVec(sideEndPos, shoulderPos, p);
                lookTarget = bossHeadTarget;
            } else if (t < RETURN_BLEND_START) {
                // Subtle push-in from player's shoulder during the roar
                float p = smoothstep((t - ROAR_START) / (float) (RETURN_BLEND_START - ROAR_START));
                camPos = lerpVec(shoulderPos, shoulderPos.add(playerHorizDir.scale(0.55D)), p);
                lookTarget = bossHeadTarget.add(0.0D, Mth.lerp(p, 0.0D, 0.35D), 0.0D);
            } else {
                // Smooth final blend into the player's actual eye position
                float p = smoothstep((t - RETURN_BLEND_START) / (float) (totalTicks - RETURN_BLEND_START));
                Vec3 roarEndPos = shoulderPos.add(playerHorizDir.scale(0.55D));
                camPos = lerpVec(roarEndPos, playerEye, p);
                Vec3 playerLookDir = Vec3.directionFromRotation(player.getViewXRot(partialTick),
                        player.getViewYRot(partialTick));
                lookTarget = lerpVec(bossHeadTarget.add(0.0D, 0.35D, 0.0D), playerEye.add(playerLookDir.scale(10.0D)),
                        p);
            }
        }

        // Prevent camera from clipping inside cave rock walls
        camPos = clipCameraPosition(level, lookTarget, camPos, cameraEntity);

        // Apply seismic screen shake (footsteps during walk_scan + massive roar shake)
        float currentShake = shakeIntensity;
        float yawShake = 0.0F;
        float pitchShake = 0.0F;
        if (currentShake > 0.01F) {
            double phase = (elapsedTicks + partialTick) * 2.4D;
            yawShake = (float) (Math.sin(phase * 1.7D) * currentShake * 2.4D);
            pitchShake = (float) (Math.cos(phase * 2.3D) * currentShake * 1.8D);
            camPos = camPos.add(0.0D, Math.sin(phase * 2.9D) * currentShake * 0.14D, 0.0D);
        }

        Vec3 delta = lookTarget.subtract(camPos);
        double horiz = Math.sqrt(delta.x * delta.x + delta.z * delta.z);
        float yaw = (float) (Mth.atan2(delta.z, delta.x) * Mth.RAD_TO_DEG) - 90.0F + yawShake;
        float pitch = (float) (-(Mth.atan2(delta.y, horiz) * Mth.RAD_TO_DEG)) + pitchShake;

        return new CameraPose(camPos, yaw, Mth.clamp(pitch, -80.0F, 80.0F));
    }

    private static Vec3 clipCameraPosition(BlockGetter level, Vec3 from, Vec3 desired, Entity entity) {
        HitResult hit = level
                .clip(new ClipContext(from, desired, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, entity));
        if (hit.getType() != HitResult.Type.MISS) {
            Vec3 hitPos = hit.getLocation();
            Vec3 dir = desired.subtract(from);
            double len = dir.length();
            if (len > 0.5D) {
                return hitPos.subtract(dir.normalize().scale(0.35D));
            }
            return hitPos;
        }
        return desired;
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.isPaused()) {
            return;
        }
        if (combatShakeTicks > 0) {
            combatShakePhaseTicks++;
            combatShakeTicks--;
            combatShakeIntensity *= 0.82F;
            if (combatShakeTicks <= 0 || combatShakeIntensity < 0.01F) {
                combatShakeIntensity = 0.0F;
                combatShakeTicks = 0;
            }
        }
        if (!active) {
            return;
        }
        if (mc.level == null || mc.player == null) {
            stopIntro();
            return;
        }

        elapsedTicks++;

        // Keep the player's gaze locked up toward the Acrocanthosaurus so mouse
        // movement never bends their head down
        Entity bossEnt = mc.level.getEntity(bossEntityId);
        if (bossEnt instanceof AcrocanthosaurusEntity boss && boss.isAlive()) {
            Vec3 eye = mc.player.getEyePosition();
            Vec3 target = boss.position().add(0.0D, 3.8D, 0.0D);
            Vec3 diff = target.subtract(eye);
            double horiz = Math.sqrt(diff.x * diff.x + diff.z * diff.z);
            float desiredYaw = (float) (Mth.atan2(diff.z, diff.x) * Mth.RAD_TO_DEG) - 90.0F;
            float desiredPitch = Mth.clamp((float) (-(Mth.atan2(diff.y, horiz) * Mth.RAD_TO_DEG)), -35.0F, 15.0F);
            mc.player.setYRot(desiredYaw);
            mc.player.yRotO = desiredYaw;
            mc.player.yHeadRot = desiredYaw;
            mc.player.yHeadRotO = desiredYaw;
            mc.player.yBodyRot = desiredYaw;
            mc.player.yBodyRotO = desiredYaw;
            mc.player.setXRot(desiredPitch);
            mc.player.xRotO = desiredPitch;
        }

        if (phase2Mode) {
            if (elapsedTicks == 10) {
                shakeIntensity = Math.max(shakeIntensity, 0.45F);
            }
            if (elapsedTicks == P2_ROAR_PEAK) {
                shakeIntensity = 1.65F;
            } else if (elapsedTicks > P2_ROAR_PEAK && elapsedTicks < P2_ROAR_PEAK + 24) {
                shakeIntensity = Math.max(shakeIntensity, 0.85F);
            }
        } else {
            // Trigger step shake synced to walk_scan footfalls (ticks 4, 20, 36, 52 of
            // walk_scan)
            if (elapsedTicks == WAKE_END + 4
                    || elapsedTicks == WAKE_END + 20
                    || elapsedTicks == WAKE_END + 36
                    || elapsedTicks == WAKE_END + 52) {
                shakeIntensity = Math.max(shakeIntensity, 0.72F);
            }
            // Massive roar shake at peak of roar2
            if (elapsedTicks == ROAR_PEAK) {
                shakeIntensity = 1.45F;
            } else if (elapsedTicks > ROAR_PEAK && elapsedTicks < ROAR_PEAK + 18) {
                shakeIntensity = Math.max(shakeIntensity, 0.65F);
            }
        }

        shakeIntensity *= 0.84F;
        if (shakeIntensity < 0.01F) {
            shakeIntensity = 0.0F;
        }

        // Allow player to skip the cutscene with Space after a short grace period
        if (elapsedTicks > 15 && mc.options.keyJump.isDown()) {
            stopIntro();
            return;
        }

        if (elapsedTicks >= totalTicks) {
            stopIntro();
        }
    }

    @SubscribeEvent
    public static void onMovementInput(MovementInputUpdateEvent event) {
        if (!active) {
            return;
        }
        event.getInput().forwardImpulse = 0.0F;
        event.getInput().leftImpulse = 0.0F;
        event.getInput().up = false;
        event.getInput().down = false;
        event.getInput().left = false;
        event.getInput().right = false;
        event.getInput().jumping = false;
        event.getInput().shiftKeyDown = false;
    }

    @SubscribeEvent
    public static void onRenderHand(RenderHandEvent event) {
        if (active) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onRenderOverlayPre(RenderGuiOverlayEvent.Pre event) {
        if (!active) {
            return;
        }
        if (event.getOverlay() == VanillaGuiOverlay.HOTBAR.type()
                || event.getOverlay() == VanillaGuiOverlay.PLAYER_HEALTH.type()
                || event.getOverlay() == VanillaGuiOverlay.ARMOR_LEVEL.type()
                || event.getOverlay() == VanillaGuiOverlay.FOOD_LEVEL.type()
                || event.getOverlay() == VanillaGuiOverlay.EXPERIENCE_BAR.type()
                || event.getOverlay() == VanillaGuiOverlay.CROSSHAIR.type()
                || event.getOverlay() == VanillaGuiOverlay.BOSS_EVENT_PROGRESS.type()) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onRenderOverlayPost(RenderGuiOverlayEvent.Post event) {
        if (!active || event.getOverlay() != VanillaGuiOverlay.VIGNETTE.type()) {
            return;
        }

        Minecraft mc = Minecraft.getInstance();
        GuiGraphics gui = event.getGuiGraphics();
        int screenW = event.getWindow().getGuiScaledWidth();
        int screenH = event.getWindow().getGuiScaledHeight();
        float t = elapsedTicks + event.getPartialTick();

        // Smooth cinematic black letterbox bars (top & bottom)
        float barIn = Mth.clamp(t / 14.0F, 0.0F, 1.0F);
        float barOut = Mth.clamp((totalTicks - t) / 14.0F, 0.0F, 1.0F);
        float barProgress = smoothstep(Math.min(barIn, barOut));
        int barHeight = Math.round(screenH * 0.125F * barProgress);

        if (barHeight > 0) {
            gui.fill(0, 0, screenW, barHeight, 0xFF000000);
            gui.fill(0, screenH - barHeight, screenW, screenH, 0xFF000000);
        }

        // Souls-like / Bosses' Rise title card during intro roar2 only
        float titleStart = ROAR_START + 4.0F;
        float titleEnd = totalTicks - 6.0F;
        if (!phase2Mode && t >= titleStart && t <= titleEnd) {
            float fadeIn = Mth.clamp((t - titleStart) / 10.0F, 0.0F, 1.0F);
            float fadeOut = Mth.clamp((titleEnd - t) / 12.0F, 0.0F, 1.0F);
            float alpha = smoothstep(Math.min(fadeIn, fadeOut));
            int alphaInt = Mth.clamp((int) (alpha * 255.0F), 4, 255);

            Font font = mc.font;
            Component mainTitle = Component.translatable("cinematic.primalsovereign.acro_intro.title");
            Component subtitle = Component.translatable("cinematic.primalsovereign.acro_intro.subtitle");

            int centerX = screenW / 2;
            int titleY = (int) (screenH * 0.72F);

            // Decorative divider line that expands outward
            int lineHalfW = (int) (96.0F * smoothstep(fadeIn));
            int lineColor = (alphaInt << 24) | 0xD4B475;
            gui.fill(centerX - lineHalfW, titleY + 18, centerX + lineHalfW, titleY + 19, lineColor);

            // Main boss name (scaled up cleanly)
            PoseStack pose = gui.pose();
            pose.pushPose();
            float scale = 1.85F;
            pose.translate(centerX, titleY, 0.0F);
            pose.scale(scale, scale, 1.0F);
            int mainW = font.width(mainTitle);
            int mainColor = (alphaInt << 24) | 0xF5EFE0;
            gui.drawString(font, mainTitle, -mainW / 2, 0, mainColor, true);
            pose.popPose();

            // Subtitle underneath
            int subW = font.width(subtitle);
            int subColor = (alphaInt << 24) | 0xC9B99A;
            gui.drawString(font, subtitle, centerX - subW / 2, titleY + 23, subColor, true);
        }

        // Subtle skip hint in bottom corner
        if (t > 20.0F && t < totalTicks - 15.0F) {
            Component hint = Component.translatable("cinematic.primalsovereign.skip_hint");
            int hintW = mc.font.width(hint);
            gui.drawString(mc.font, hint, screenW - hintW - 10, screenH - 12, 0x88CCCCCC, false);
        }
    }

    private static float smoothstep(float x) {
        float c = Mth.clamp(x, 0.0F, 1.0F);
        return c * c * (3.0F - 2.0F * c);
    }

    private static Vec3 lerpVec(Vec3 a, Vec3 b, float t) {
        return new Vec3(
                Mth.lerp(t, a.x, b.x),
                Mth.lerp(t, a.y, b.y),
                Mth.lerp(t, a.z, b.z));
    }
}
