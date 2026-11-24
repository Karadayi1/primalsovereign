package me.karadayi.primalsovereign.client.cinematic;

import me.karadayi.primalsovereign.Primalsovereign;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * Tracks active 2-handed Acro Shield slam animations per player entity ID on the client,
 * consumed by {@code HumanoidModelMixin} to animate both arms raising and planting the shield.
 */
@Mod.EventBusSubscriber(modid = Primalsovereign.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class ShieldSlamAnimTracker {
    public static final int DURATION_TICKS = 18;
    private static final Map<Integer, Integer> ACTIVE_SLAMS = new HashMap<>();

    private ShieldSlamAnimTracker() {
    }

    public static void trigger(int entityId) {
        ACTIVE_SLAMS.put(entityId, DURATION_TICKS);
    }

    /**
     * Returns normalized animation progress in {@code [0..1]}, or {@code -1.0F} if not slamming.
     */
    public static float getProgress(int entityId) {
        Integer rem = ACTIVE_SLAMS.get(entityId);
        if (rem == null || rem <= 0) {
            return -1.0F;
        }
        return 1.0F - (rem / (float) DURATION_TICKS);
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || ACTIVE_SLAMS.isEmpty()) {
            return;
        }
        Iterator<Map.Entry<Integer, Integer>> it = ACTIVE_SLAMS.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<Integer, Integer> entry = it.next();
            int next = entry.getValue() - 1;
            if (next <= 0) {
                it.remove();
            } else {
                entry.setValue(next);
            }
        }
    }
}
