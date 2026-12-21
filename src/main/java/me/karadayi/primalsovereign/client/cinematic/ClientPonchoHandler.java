package me.karadayi.primalsovereign.client.cinematic;

import me.karadayi.primalsovereign.Primalsovereign;
import me.karadayi.primalsovereign.item.UtahraptorPonchoItem;
import me.karadayi.primalsovereign.network.ModNetwork;
import me.karadayi.primalsovereign.world.PonchoGlideHandler;
import net.minecraft.ChatFormatting;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ComputeFovModifierEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Client-side input detection with hysteresis, instant aerodynamic slow-fall gliding,
 * deploy/landing audio feedback, subtle FOV lift, turn camera roll, and fused tooltip.
 */
@Mod.EventBusSubscriber(modid = Primalsovereign.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class ClientPonchoHandler {
    private static boolean lastSentGlide = false;
    private static byte lastSentThrottle = 0;
    private static boolean wasJumpDown = false;
    private static int airTicks = 0;
    private static int heartbeatTicks = 0;

    private ClientPonchoHandler() {
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            lastSentGlide = false;
            lastSentThrottle = 0;
            wasJumpDown = false;
            airTicks = 0;
            heartbeatTicks = 0;
            PonchoGlideTracker.clear();
            return;
        }
        if (mc.isPaused()) {
            return;
        }

        boolean jumpDown = mc.options.keyJump.isDown();
        boolean freshJumpPress = jumpDown && !wasJumpDown;
        wasJumpDown = jumpDown;

        if (mc.player.onGround()) {
            if (lastSentGlide) {
                mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.PHANTOM_FLAP, 1.65F, 0.18F));
            }
            airTicks = 0;
        } else {
            airTicks++;
        }

        boolean wantGlide = false;
        if (jumpDown && PonchoGlideHandler.canGlide(mc.player, lastSentGlide)) {
            double vy = mc.player.getDeltaMovement().y;
            if (lastSentGlide) {
                wantGlide = vy < 0.05D;
            } else {
                // Hysteresis: prevents accidental T-pose flicker on normal 1-block jumps
                wantGlide = (airTicks >= 5 && vy < -0.11D) || (freshJumpPress && vy < -0.04D);
            }
        }

        byte throttle = 0;
        if (mc.options.keyUp.isDown()) {
            throttle = 1;
        } else if (mc.options.keyDown.isDown()) {
            throttle = -1;
        }

        if (wantGlide) {
            PonchoGlideHandler.applyGlideVelocity(mc.player, throttle);
        }

        PonchoGlideTracker.setGliding(mc.player.getId(), wantGlide);
        PonchoGlideTracker.tickSmoothing(mc.level);

        if (wantGlide && !lastSentGlide) {
            mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.PHANTOM_FLAP, 1.35F, 0.45F));
            mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.ARMOR_EQUIP_LEATHER, 1.25F, 0.35F));
        }

        if (wantGlide != lastSentGlide || (wantGlide && throttle != lastSentThrottle)) {
            lastSentGlide = wantGlide;
            lastSentThrottle = throttle;
            heartbeatTicks = 0;
            ModNetwork.sendPonchoGlideToServer(wantGlide, throttle);
        } else if (wantGlide && ++heartbeatTicks >= 16) {
            heartbeatTicks = 0;
            ModNetwork.sendPonchoGlideToServer(true, throttle);
        }
    }

    @SubscribeEvent
    public static void onComputeFov(ComputeFovModifierEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || event.getPlayer() != mc.player) {
            return;
        }
        float glide = PonchoGlideTracker.getSmoothedGlide(mc.player.getId(), mc.getFrameTime());
        if (glide <= 0.01F) {
            return;
        }
        float g = glide * glide * (3.0F - 2.0F * glide);
        Vec3 vel = mc.player.getDeltaMovement();
        float speedRatio = Mth.clamp((float) Math.sqrt(vel.x * vel.x + vel.z * vel.z) / 0.40F, 0.0F, 1.0F);
        event.setNewFovModifier(event.getNewFovModifier() * (1.0F + g * (0.05F + 0.04F * speedRatio)));
    }

    @SubscribeEvent
    public static void onComputeCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || BossIntroClientController.isActive()) {
            return;
        }
        float partialTick = (float) event.getPartialTick();
        float glide = PonchoGlideTracker.getSmoothedGlide(mc.player.getId(), partialTick);
        if (glide <= 0.01F) {
            return;
        }
        float g = glide * glide * (3.0F - 2.0F * glide);
        float bankDeg = PonchoGlideTracker.getSmoothedBank(mc.player.getId(), partialTick) * g;
        boolean firstPerson = mc.options.getCameraType() == CameraType.FIRST_PERSON;
        event.setRoll(event.getRoll() + bankDeg * (firstPerson ? 0.22F : 0.08F));
    }

    @SubscribeEvent
    public static void onItemTooltip(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        if (!(stack.getItem() instanceof UtahraptorPonchoItem)
                && stack.hasTag()
                && stack.getTag().getBoolean(UtahraptorPonchoItem.TAG_PONCHO_GLIDER)) {
            event.getToolTip().add(Component.translatable("tooltip.primalsovereign.poncho_fused")
                    .withStyle(ChatFormatting.GOLD));
        }
    }
}
