package me.karadayi.primalsovereign.client.cinematic;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import me.karadayi.primalsovereign.Primalsovereign;
import me.karadayi.primalsovereign.entity.CyclopsUtahraptorEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.MovementInputUpdateEvent;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * Client-side tracker for players pinned under a Cyclops Utahraptor's {@code pounce_pin}.
 * Lays the player flat on their back on the ground in 3rd person, drops the 1st-person
 * camera near floor level looking up into the jaws, and blocks movement & attack inputs.
 */
@Mod.EventBusSubscriber(modid = Primalsovereign.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class PinPlayerTracker {
    private static final int MAX_PIN_TICKS = 45;

    private static final class PinEntry {
        final int bossEntityId;
        int ticksAlive;
        int remainingTicks;

        PinEntry(int bossEntityId) {
            this.bossEntityId = bossEntityId;
            this.ticksAlive = 0;
            this.remainingTicks = MAX_PIN_TICKS;
        }
    }

    private static final Map<Integer, PinEntry> PINNED = new HashMap<>();

    private PinPlayerTracker() {
    }

    public static void setPinned(int playerEntityId, int bossEntityId, boolean pinned) {
        if (pinned) {
            PINNED.put(playerEntityId, new PinEntry(bossEntityId));
        } else {
            PINNED.remove(playerEntityId);
        }
    }

    public static boolean isPinned(int playerEntityId) {
        return PINNED.containsKey(playerEntityId);
    }

    public static boolean isLocalPlayerPinned() {
        Minecraft mc = Minecraft.getInstance();
        return mc.player != null && PINNED.containsKey(mc.player.getId());
    }

    public static int getPinAgeTicks(int playerEntityId) {
        PinEntry e = PINNED.get(playerEntityId);
        return e != null ? e.ticksAlive : 0;
    }

    public static BossIntroClientController.CameraPose computePinnedCameraPose(Entity cameraEntity, float partialTick) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || !(cameraEntity instanceof Player player)) {
            return null;
        }
        PinEntry entry = PINNED.get(player.getId());
        if (entry == null) {
            return null;
        }
        Entity bossEnt = mc.level.getEntity(entry.bossEntityId);
        if (!(bossEnt instanceof CyclopsUtahraptorEntity boss) || !boss.isAlive()) {
            PINNED.remove(player.getId());
            return null;
        }

        Vec3 bossPos = new Vec3(
                Mth.lerp(partialTick, boss.xo, boss.getX()),
                Mth.lerp(partialTick, boss.yo, boss.getY()),
                Mth.lerp(partialTick, boss.zo, boss.getZ())
        );
        Vec3 playerPos = new Vec3(
                Mth.lerp(partialTick, player.xo, player.getX()),
                Mth.lerp(partialTick, player.yo, player.getY()),
                Mth.lerp(partialTick, player.zo, player.getZ())
        );

        float blend = Mth.clamp((entry.ticksAlive + partialTick) / 4.0F, 0.0F, 1.0F);
        Vec3 normalEye = player.getEyePosition(partialTick);
        Vec3 pinnedEye = playerPos.add(0.0D, 0.42D, 0.0D);
        Vec3 camPos = new Vec3(
                Mth.lerp(blend, normalEye.x, pinnedEye.x),
                Mth.lerp(blend, normalEye.y, pinnedEye.y),
                Mth.lerp(blend, normalEye.z, pinnedEye.z)
        );

        Vec3 jawTarget = bossPos.add(0.0D, 1.95D, 0.0D);
        Vec3 delta = jawTarget.subtract(camPos);
        double horiz = Math.sqrt(delta.x * delta.x + delta.z * delta.z);
        float yaw = (float) (Mth.atan2(delta.z, delta.x) * Mth.RAD_TO_DEG) - 90.0F;
        float pitch = (float) (-(Mth.atan2(delta.y, horiz) * Mth.RAD_TO_DEG));

        if (BossIntroClientController.hasCombatShake()) {
            camPos = camPos.add(0.0D, BossIntroClientController.getCombatVerticalShake(partialTick), 0.0D);
            yaw += BossIntroClientController.getCombatYawShake(partialTick);
            pitch += BossIntroClientController.getCombatPitchShake(partialTick);
        }

        return new BossIntroClientController.CameraPose(camPos, yaw, Mth.clamp(pitch, -80.0F, 80.0F));
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || PINNED.isEmpty()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.isPaused()) {
            return;
        }
        if (mc.level == null) {
            PINNED.clear();
            return;
        }
        Iterator<Map.Entry<Integer, PinEntry>> it = PINNED.entrySet().iterator();
        while (it.hasNext()) {
            PinEntry e = it.next().getValue();
            e.ticksAlive++;
            e.remainingTicks--;
            Entity boss = mc.level.getEntity(e.bossEntityId);
            if (e.remainingTicks <= 0 || boss == null || !boss.isAlive()) {
                it.remove();
            }
        }
    }

    @SubscribeEvent
    public static void onMovementInput(MovementInputUpdateEvent event) {
        if (!isLocalPlayerPinned()) {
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
    public static void onInteractionInput(InputEvent.InteractionKeyMappingTriggered event) {
        if (isLocalPlayerPinned()) {
            event.setSwingHand(false);
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onRenderPlayerPre(RenderPlayerEvent.Pre event) {
        Player player = event.getEntity();
        PinEntry entry = PINNED.get(player.getId());
        if (entry == null) {
            return;
        }
        PoseStack pose = event.getPoseStack();
        pose.pushPose();
        // Rotate player flat onto their back on the ground facing the raptor
        float bodyYaw = Mth.rotLerp(event.getPartialTick(), player.yBodyRotO, player.yBodyRot);
        pose.translate(0.0D, 0.28D, 0.0D);
        pose.mulPose(Axis.YP.rotationDegrees(-bodyYaw));
        pose.mulPose(Axis.XP.rotationDegrees(-90.0F));
        pose.mulPose(Axis.YP.rotationDegrees(bodyYaw));
        pose.translate(0.0D, -0.85D, 0.0D);
    }

    @SubscribeEvent
    public static void onRenderPlayerPost(RenderPlayerEvent.Post event) {
        if (PINNED.containsKey(event.getEntity().getId())) {
            event.getPoseStack().popPose();
        }
    }
}
