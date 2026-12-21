package me.karadayi.primalsovereign.client.cinematic;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;

import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Client-side tracker for players actively gliding with the Utahraptor Feather Poncho.
 * Maintains smooth {@code 0..1} glide blend (asymmetric crisp unfurl / gentle settle)
 * and smoothed turn-rate banking angle for aerodynamic T-pose flight.
 */
public final class PonchoGlideTracker {
    private static final Map<Integer, Boolean> GLIDING_STATES = new ConcurrentHashMap<>();
    private static final Map<Integer, Float> SMOOTH_AMOUNTS = new ConcurrentHashMap<>();
    private static final Map<Integer, Float> PREV_SMOOTH_AMOUNTS = new ConcurrentHashMap<>();

    private static final Map<Integer, Float> BANK_ANGLES = new ConcurrentHashMap<>();
    private static final Map<Integer, Float> PREV_BANK_ANGLES = new ConcurrentHashMap<>();
    private static final Map<Integer, Float> LAST_BODY_YAW = new ConcurrentHashMap<>();

    private PonchoGlideTracker() {
    }

    public static void setGliding(int entityId, boolean gliding) {
        if (gliding) {
            GLIDING_STATES.put(entityId, Boolean.TRUE);
            SMOOTH_AMOUNTS.putIfAbsent(entityId, 0.0F);
            PREV_SMOOTH_AMOUNTS.putIfAbsent(entityId, 0.0F);
            BANK_ANGLES.putIfAbsent(entityId, 0.0F);
            PREV_BANK_ANGLES.putIfAbsent(entityId, 0.0F);
        } else {
            GLIDING_STATES.put(entityId, Boolean.FALSE);
        }
    }

    public static boolean isGliding(int entityId) {
        return Boolean.TRUE.equals(GLIDING_STATES.get(entityId));
    }

    public static float getSmoothedGlide(int entityId) {
        return SMOOTH_AMOUNTS.getOrDefault(entityId, 0.0F);
    }

    public static float getSmoothedGlide(int entityId, float partialTick) {
        float prev = PREV_SMOOTH_AMOUNTS.getOrDefault(entityId, 0.0F);
        float curr = SMOOTH_AMOUNTS.getOrDefault(entityId, 0.0F);
        return Mth.lerp(partialTick, prev, curr);
    }

    public static float getSmoothedBank(int entityId, float partialTick) {
        float prev = PREV_BANK_ANGLES.getOrDefault(entityId, 0.0F);
        float curr = BANK_ANGLES.getOrDefault(entityId, 0.0F);
        return Mth.lerp(partialTick, prev, curr);
    }

    public static void tickSmoothing(Level level) {
        Iterator<Map.Entry<Integer, Boolean>> it = GLIDING_STATES.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<Integer, Boolean> entry = it.next();
            int id = entry.getKey();
            boolean target = Boolean.TRUE.equals(entry.getValue());
            float curr = SMOOTH_AMOUNTS.getOrDefault(id, 0.0F);
            PREV_SMOOTH_AMOUNTS.put(id, curr);
            // Asymmetric easing: crisp unfurl (+0.24), gentle landing settle (-0.15)
            float next = target ? Math.min(1.0F, curr + 0.24F) : Math.max(0.0F, curr - 0.15F);

            float prevBank = BANK_ANGLES.getOrDefault(id, 0.0F);
            PREV_BANK_ANGLES.put(id, prevBank);
            float targetBank = 0.0F;
            if (target && level != null) {
                Entity entity = level.getEntity(id);
                if (entity instanceof LivingEntity living) {
                    float yaw = living.yBodyRot;
                    Float lastYaw = LAST_BODY_YAW.put(id, yaw);
                    if (lastYaw != null) {
                        float yawDelta = Mth.wrapDegrees(yaw - lastYaw);
                        targetBank = Mth.clamp(-yawDelta * 1.5F, -22.0F, 22.0F);
                    }
                }
            }
            float nextBank = Mth.lerp(0.22F, prevBank, targetBank);

            if (!target && next <= 0.001F) {
                it.remove();
                SMOOTH_AMOUNTS.remove(id);
                PREV_SMOOTH_AMOUNTS.remove(id);
                BANK_ANGLES.remove(id);
                PREV_BANK_ANGLES.remove(id);
                LAST_BODY_YAW.remove(id);
            } else {
                SMOOTH_AMOUNTS.put(id, next);
                BANK_ANGLES.put(id, nextBank);
            }
        }
    }

    public static void clear() {
        GLIDING_STATES.clear();
        SMOOTH_AMOUNTS.clear();
        PREV_SMOOTH_AMOUNTS.clear();
        BANK_ANGLES.clear();
        PREV_BANK_ANGLES.clear();
        LAST_BODY_YAW.clear();
    }
}
