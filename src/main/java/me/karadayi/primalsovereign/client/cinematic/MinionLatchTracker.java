package me.karadayi.primalsovereign.client.cinematic;

import me.karadayi.primalsovereign.Primalsovereign;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.MovementInputUpdateEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * Client-side tracker for limb latches performed by {@code UtahraptorMinionEntity}.
 * Bitmask: {@code 1 = RIGHT_ARM} (sword hand), {@code 2 = LEFT_ARM} (shield/offhand), {@code 4 = LEG}.
 */
@Mod.EventBusSubscriber(modid = Primalsovereign.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class MinionLatchTracker {
    public static final int BIT_RIGHT_ARM = 1;
    public static final int BIT_LEFT_ARM = 2;
    public static final int BIT_LEG = 4;

    private static final int SAFETY_EXPIRE_TICKS = 95;

    private static final class Entry {
        int mask;
        int remainingTicks;

        Entry(int mask) {
            this.mask = mask;
            this.remainingTicks = SAFETY_EXPIRE_TICKS;
        }
    }

    private static final Map<Integer, Entry> LATCHED = new HashMap<>();

    private MinionLatchTracker() {
    }

    public static void setMask(int playerEntityId, int mask) {
        if (mask <= 0) {
            LATCHED.remove(playerEntityId);
        } else {
            LATCHED.put(playerEntityId, new Entry(mask));
        }
    }

    public static int getMask(int playerEntityId) {
        Entry e = LATCHED.get(playerEntityId);
        return e != null ? e.mask : 0;
    }

    public static int getLocalMask() {
        Minecraft mc = Minecraft.getInstance();
        return mc.player != null ? getMask(mc.player.getId()) : 0;
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || LATCHED.isEmpty()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.isPaused()) {
            return;
        }
        if (mc.level == null) {
            LATCHED.clear();
            return;
        }
        Iterator<Map.Entry<Integer, Entry>> it = LATCHED.entrySet().iterator();
        while (it.hasNext()) {
            Entry e = it.next().getValue();
            e.remainingTicks--;
            if (e.remainingTicks <= 0) {
                it.remove();
            }
        }
    }

    @SubscribeEvent
    public static void onMovementInput(MovementInputUpdateEvent event) {
        int mask = getLocalMask();
        if ((mask & BIT_LEG) != 0 || (mask & 7) == 7) {
            event.getInput().forwardImpulse = 0.0F;
            event.getInput().leftImpulse = 0.0F;
            event.getInput().up = false;
            event.getInput().down = false;
            event.getInput().left = false;
            event.getInput().right = false;
            event.getInput().jumping = false;
            event.getInput().shiftKeyDown = false;
        }
    }

    @SubscribeEvent
    public static void onInteractionInput(InputEvent.InteractionKeyMappingTriggered event) {
        int mask = getLocalMask();
        if (mask == 0) {
            return;
        }
        boolean blockRight = (mask & BIT_RIGHT_ARM) != 0;
        boolean blockLeft = (mask & BIT_LEFT_ARM) != 0;

        if (blockRight && event.isAttack()) {
            event.setSwingHand(false);
            event.setCanceled(true);
            return;
        }
        if (event.isUseItem()) {
            InteractionHand hand = event.getHand();
            if ((blockRight && hand == InteractionHand.MAIN_HAND)
                    || (blockLeft && hand == InteractionHand.OFF_HAND)) {
                event.setSwingHand(false);
                event.setCanceled(true);
            }
        }
    }
}
