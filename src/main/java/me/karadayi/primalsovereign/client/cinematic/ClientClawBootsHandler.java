package me.karadayi.primalsovereign.client.cinematic;

import me.karadayi.primalsovereign.Primalsovereign;
import me.karadayi.primalsovereign.item.ClawBootsHelper;
import me.karadayi.primalsovereign.network.ModNetwork;
import me.karadayi.primalsovereign.registry.ModItems;
import me.karadayi.primalsovereign.world.ClawBootsHandler;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Client-side input detection, instant wall-slide/wall-jump prediction,
 * and tooltips for boots upgraded with Utahraptor Sickle Claws.
 */
@Mod.EventBusSubscriber(modid = Primalsovereign.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class ClientClawBootsHandler {
    private static boolean wasJumpDown = false;
    private static int airTicks = 0;
    private static int wallJumpCount = 0;
    private static int wallJumpCooldown = 0;
    private static int exhaustCooldownTicks = 0;

    private ClientClawBootsHandler() {
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            wasJumpDown = false;
            airTicks = 0;
            wallJumpCount = 0;
            wallJumpCooldown = 0;
            exhaustCooldownTicks = 0;
            return;
        }
        if (mc.isPaused()) {
            return;
        }

        boolean jumpDown = mc.options.keyJump.isDown();
        boolean freshJumpPress = jumpDown && !wasJumpDown;
        wasJumpDown = jumpDown;

        if (wallJumpCooldown > 0) {
            wallJumpCooldown--;
        }
        if (exhaustCooldownTicks > 0) {
            exhaustCooldownTicks--;
            if (exhaustCooldownTicks == 0) {
                wallJumpCount = 0;
                mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.EXPERIENCE_ORB_PICKUP, 1.45F, 0.25F));
            }
        }

        if (mc.player.onGround()) {
            airTicks = 0;
            if (exhaustCooldownTicks <= 0) {
                wallJumpCount = 0;
            }
            return;
        }
        airTicks++;

        if (!ClawBootsHandler.canUseWallClaws(mc.player)) {
            return;
        }

        Direction wall = ClawBootsHandler.findAdjacentWall(mc.player, 0.16D);
        if (wall == null) {
            return;
        }

        Vec3 vel = mc.player.getDeltaMovement();
        // Gentle claw wall-slide while holding against a wall (release by holding Shift)
        if (!mc.player.isShiftKeyDown() && vel.y < ClawBootsHandler.MAX_WALL_SLIDE_SPEED) {
            mc.player.setDeltaMovement(vel.x, ClawBootsHandler.MAX_WALL_SLIDE_SPEED, vel.z);
            mc.player.fallDistance = 0.0F;
        }

        // Wall-jump impulse on fresh Space press against any wall (same wall allowed up to 4 times)
        if (freshJumpPress && airTicks >= 2 && wallJumpCooldown <= 0) {
            if (exhaustCooldownTicks > 0) {
                String secs = String.format(java.util.Locale.ROOT, "%.1f", exhaustCooldownTicks / 20.0F);
                mc.player.displayClientMessage(
                        Component.translatable("tooltip.primalsovereign.claw_boots_cooldown", secs)
                                .withStyle(ChatFormatting.RED),
                        true
                );
                return;
            }
            if (wallJumpCount < ClawBootsHandler.MAX_WALL_JUMPS) {
                ClawBootsHandler.applyWallJumpImpulse(mc.player, wall);
                wallJumpCount++;
                wallJumpCooldown = 6;
                if (wallJumpCount >= ClawBootsHandler.MAX_WALL_JUMPS) {
                    exhaustCooldownTicks = ClawBootsHandler.EXHAUST_COOLDOWN_TICKS;
                }
                ModNetwork.sendWallJumpToServer(wall);
            }
        }
    }

    @SubscribeEvent
    public static void onItemTooltip(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        if (ClawBootsHelper.hasClawBoots(stack)) {
            event.getToolTip().add(Component.translatable("tooltip.primalsovereign.claw_boots_fused")
                    .withStyle(ChatFormatting.GOLD));
        } else if (stack.is(ModItems.UTAHRAPTOR_CLAW.get())) {
            event.getToolTip().add(Component.translatable("tooltip.primalsovereign.utahraptor_claw.hint")
                    .withStyle(ChatFormatting.GRAY));
        }
    }
}
