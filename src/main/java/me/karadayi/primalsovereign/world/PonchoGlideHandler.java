package me.karadayi.primalsovereign.world;

import me.karadayi.primalsovereign.Primalsovereign;
import me.karadayi.primalsovereign.entity.CyclopsUtahraptorEntity;
import me.karadayi.primalsovereign.entity.UtahraptorMinionEntity;
import me.karadayi.primalsovereign.item.UtahraptorPonchoItem;
import me.karadayi.primalsovereign.network.ModNetwork;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Vector3f;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Server-side gliding physics, state sync, and wingtip trail particles for the Utahraptor Feather Poncho.
 */
@Mod.EventBusSubscriber(modid = Primalsovereign.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class PonchoGlideHandler {
    private static final DustParticleOptions CRIMSON_FLECK =
            new DustParticleOptions(new Vector3f(0.49F, 0.22F, 0.19F), 0.65F);
    private static final DustParticleOptions OCHRE_FLECK =
            new DustParticleOptions(new Vector3f(0.70F, 0.60F, 0.41F), 0.60F);

    private static final Map<UUID, Byte> SERVER_GLIDE_THROTTLE = new ConcurrentHashMap<>();

    private PonchoGlideHandler() {
    }

    public static boolean canGlide(Player player, boolean alreadyGliding) {
        if (player == null || !player.isAlive() || player.isSpectator()) {
            return false;
        }
        if (!UtahraptorPonchoItem.isWearingPoncho(player)) {
            return false;
        }
        if (player.onGround() || player.isInWater() || player.isInLava()
                || player.isFallFlying() || player.getAbilities().flying
                || player.isPassenger() || player.onClimbable()) {
            return false;
        }
        UUID uuid = player.getUUID();
        if (CyclopsUtahraptorEntity.isPlayerPinned(uuid) || UtahraptorMinionEntity.getLatchedMask(uuid) != 0) {
            return false;
        }
        if (alreadyGliding) {
            return player.getDeltaMovement().y < 0.05D;
        }
        return player.fallDistance > 0.15F || player.getDeltaMovement().y < -0.04D;
    }

    public static void setServerGliding(ServerPlayer player, boolean gliding, byte throttle) {
        UUID uuid = player.getUUID();
        boolean wasGliding = SERVER_GLIDE_THROTTLE.containsKey(uuid);
        boolean allowed = gliding && canGlide(player, wasGliding);
        if (allowed) {
            SERVER_GLIDE_THROTTLE.put(uuid, (byte) Mth.clamp(throttle, -1, 1));
            if (!wasGliding) {
                ModNetwork.broadcastPonchoGlide(player.serverLevel(), player, true);
                spawnDeployBurst(player.serverLevel(), player);
            }
        } else if (wasGliding) {
            SERVER_GLIDE_THROTTLE.remove(uuid);
            ModNetwork.broadcastPonchoGlide(player.serverLevel(), player, false);
        }
    }

    public static void applyGlideVelocity(Player player, int throttle) {
        Vec3 vel = player.getDeltaMovement();
        Vec3 look = player.getLookAngle();
        Vec3 lookHoriz = new Vec3(look.x, 0.0D, look.z);
        if (lookHoriz.lengthSqr() > 1.0E-4D) {
            lookHoriz = lookHoriz.normalize();
        } else {
            lookHoriz = Vec3.ZERO;
        }

        // Natural forward cruise trim even without W; boost on W, air-brake on S
        double targetSpeed = (throttle > 0) ? 0.40D : ((throttle < 0) ? 0.14D : 0.26D);
        Vec3 curHoriz = new Vec3(vel.x, 0.0D, vel.z);
        double curSpeed = curHoriz.length();
        Vec3 newHoriz;
        if (lookHoriz.lengthSqr() > 1.0E-4D) {
            Vec3 curDir = curSpeed > 0.02D ? curHoriz.scale(1.0D / curSpeed) : lookHoriz;
            // Carved aerodynamic turn inertia
            Vec3 steered = curDir.lerp(lookHoriz, 0.18D);
            if (steered.lengthSqr() > 1.0E-4D) {
                steered = steered.normalize();
            } else {
                steered = lookHoriz;
            }
            double nextSpeed = Mth.lerp(0.16D, curSpeed, targetSpeed);
            newHoriz = steered.scale(nextSpeed);
        } else {
            newHoriz = curHoriz.scale(0.92D);
        }

        double speedRatio = Mth.clamp(newHoriz.length() / 0.40D, 0.0F, 1.0F);
        double sinkSpeed = Mth.lerp(speedRatio, -0.125D, -0.095D);
        // Cushioned vertical catch over ~4 ticks instead of hard clamping
        double vy = vel.y < sinkSpeed ? Mth.lerp(0.32D, vel.y, sinkSpeed) : vel.y;

        player.setDeltaMovement(newHoriz.x, vy, newHoriz.z);
        player.fallDistance = 0.0F;
    }

    private static void spawnDeployBurst(ServerLevel level, ServerPlayer player) {
        float yawRad = player.yBodyRot * Mth.DEG_TO_RAD;
        double rx = Math.cos(yawRad);
        double rz = Math.sin(yawRad);
        for (int i = -1; i <= 1; i += 2) {
            double wx = player.getX() + rx * (0.85D * i);
            double wy = player.getY() + 1.15D;
            double wz = player.getZ() + rz * (0.85D * i);
            level.sendParticles(i > 0 ? OCHRE_FLECK : CRIMSON_FLECK, wx, wy, wz, 2, 0.15D, 0.10D, 0.15D, 0.02D);
            level.sendParticles(ParticleTypes.WHITE_ASH, wx, wy, wz, 1, 0.10D, 0.08D, 0.10D, 0.01D);
        }
    }

    private static void spawnWingtipTrail(ServerLevel level, ServerPlayer player) {
        float yawRad = player.yBodyRot * Mth.DEG_TO_RAD;
        double sideX = Math.cos(yawRad);
        double sideZ = Math.sin(yawRad);
        double backX = Math.sin(yawRad);
        double backZ = -Math.cos(yawRad);
        double sign = ((player.tickCount / 3) % 2 == 0) ? 1.0D : -1.0D;
        double wx = player.getX() + sideX * (1.15D * sign) + backX * 0.25D;
        double wy = player.getY() + 1.15D;
        double wz = player.getZ() + sideZ * (1.15D * sign) + backZ * 0.25D;
        level.sendParticles(sign > 0 ? OCHRE_FLECK : CRIMSON_FLECK, wx, wy, wz, 1, 0.05D, 0.04D, 0.05D, 0.005D);
        level.sendParticles(ParticleTypes.WHITE_ASH, wx, wy, wz, 1, 0.06D, 0.04D, 0.06D, 0.005D);
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.player.level().isClientSide) {
            return;
        }
        if (!(event.player instanceof ServerPlayer player)) {
            return;
        }
        UUID uuid = player.getUUID();
        Byte throttleObj = SERVER_GLIDE_THROTTLE.get(uuid);
        if (throttleObj == null) {
            return;
        }
        if (!canGlide(player, true)) {
            SERVER_GLIDE_THROTTLE.remove(uuid);
            ModNetwork.broadcastPonchoGlide(player.serverLevel(), player, false);
            return;
        }
        applyGlideVelocity(player, throttleObj);
        if (player.tickCount % 3 == 0) {
            spawnWingtipTrail(player.serverLevel(), player);
        }
    }

    @SubscribeEvent
    public static void onPlayerLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        SERVER_GLIDE_THROTTLE.remove(event.getEntity().getUUID());
    }
}
