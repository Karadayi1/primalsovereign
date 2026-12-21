package me.karadayi.primalsovereign.world;

import me.karadayi.primalsovereign.Primalsovereign;
import me.karadayi.primalsovereign.entity.CyclopsUtahraptorEntity;
import me.karadayi.primalsovereign.entity.UtahraptorMinionEntity;
import me.karadayi.primalsovereign.item.ClawBootsHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Wall-slide and wall-jump parkour physics for boots upgraded with Utahraptor Sickle Claws.
 * Allows up to 4 wall-jumps per airtime (including consecutively on the same wall),
 * followed by a 4-second (80-tick) cooldown once all 4 charges are exhausted.
 */
@Mod.EventBusSubscriber(modid = Primalsovereign.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class ClawBootsHandler {
    public static final int MAX_WALL_JUMPS = 4;
    public static final int EXHAUST_COOLDOWN_TICKS = 80;
    public static final double MAX_WALL_SLIDE_SPEED = -0.14D;

    private static final Map<UUID, ChainState> SERVER_CHAINS = new ConcurrentHashMap<>();

    private static final class ChainState {
        int jumpCount;
        int cooldownTicks;
    }

    private ClawBootsHandler() {
    }

    public static boolean canUseWallClaws(Player player) {
        if (player == null || !player.isAlive() || player.isSpectator()) {
            return false;
        }
        if (!ClawBootsHelper.isWearingClawBoots(player)) {
            return false;
        }
        if (player.onGround() || player.isInWater() || player.isInLava()
                || player.isFallFlying() || player.getAbilities().flying
                || player.isPassenger() || player.onClimbable()) {
            return false;
        }
        UUID uuid = player.getUUID();
        return !CyclopsUtahraptorEntity.isPlayerPinned(uuid)
                && UtahraptorMinionEntity.getLatchedMask(uuid) == 0;
    }

    public static Direction findAdjacentWall(Player player, double probeDist) {
        AABB box = player.getBoundingBox().deflate(0.02D, 0.25D, 0.02D);
        Direction facing = player.getDirection();
        // Prefer the wall the player is facing if standing inside a corner
        if (facing.getAxis().isHorizontal() && hasWallAt(player, box, facing, probeDist)) {
            return facing;
        }
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            if (dir != facing && hasWallAt(player, box, dir, probeDist)) {
                return dir;
            }
        }
        return null;
    }

    private static boolean hasWallAt(Player player, AABB baseBox, Direction dir, double probeDist) {
        AABB probe = baseBox.move(dir.getStepX() * probeDist, 0.0D, dir.getStepZ() * probeDist);
        return !player.level().noCollision(player, probe);
    }

    public static void applyWallJumpImpulse(Player player, Direction wallDir) {
        Vec3 look = player.getLookAngle();
        Vec3 lookHoriz = new Vec3(look.x, 0.0D, look.z);
        if (lookHoriz.lengthSqr() > 1.0E-4D) {
            lookHoriz = lookHoriz.normalize();
        } else {
            lookHoriz = Vec3.ZERO;
        }
        double vx = -wallDir.getStepX() * 0.26D + lookHoriz.x * 0.18D;
        double vz = -wallDir.getStepZ() * 0.26D + lookHoriz.z * 0.18D;
        player.setDeltaMovement(vx, 0.56D, vz);
        player.fallDistance = 0.0F;
        player.hasImpulse = true;
    }

    public static void handleServerWallJump(ServerPlayer player, Direction wallDir) {
        if (!canUseWallClaws(player) || wallDir == null || !wallDir.getAxis().isHorizontal()) {
            return;
        }
        AABB box = player.getBoundingBox().deflate(0.02D, 0.25D, 0.02D);
        if (!hasWallAt(player, box, wallDir, 0.35D)) {
            return;
        }
        ChainState state = SERVER_CHAINS.computeIfAbsent(player.getUUID(), k -> new ChainState());
        if (state.cooldownTicks > 0 || state.jumpCount >= MAX_WALL_JUMPS) {
            return;
        }
        state.jumpCount++;
        if (state.jumpCount >= MAX_WALL_JUMPS) {
            state.cooldownTicks = EXHAUST_COOLDOWN_TICKS;
        }

        applyWallJumpImpulse(player, wallDir);
        player.hurtMarked = true;

        ServerLevel level = player.serverLevel();
        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.TRIDENT_HIT, SoundSource.PLAYERS, 0.55F, 1.55F);
        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 0.45F, 1.25F);

        BlockPos wallPos = player.blockPosition().relative(wallDir);
        BlockState wallState = level.getBlockState(wallPos);
        if (wallState.isAir()) {
            wallState = level.getBlockState(wallPos.above());
        }
        if (!wallState.isAir()) {
            double px = player.getX() + wallDir.getStepX() * 0.38D;
            double py = player.getY() + 0.55D;
            double pz = player.getZ() + wallDir.getStepZ() * 0.38D;
            level.sendParticles(
                    new BlockParticleOption(ParticleTypes.BLOCK, wallState),
                    px, py, pz, 8, 0.16D, 0.22D, 0.16D, 0.12D
            );
        }
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.player.level().isClientSide) {
            return;
        }
        Player player = event.player;
        UUID uuid = player.getUUID();
        ChainState state = SERVER_CHAINS.get(uuid);
        if (state != null) {
            if (state.cooldownTicks > 0) {
                state.cooldownTicks--;
                if (state.cooldownTicks == 0 && state.jumpCount >= MAX_WALL_JUMPS) {
                    state.jumpCount = 0;
                }
            }
            if (player.onGround() && state.cooldownTicks <= 0) {
                state.jumpCount = 0;
            }
            if (state.cooldownTicks <= 0 && state.jumpCount == 0 && player.onGround()) {
                SERVER_CHAINS.remove(uuid);
            }
        }
        if (player.onGround()) {
            return;
        }
        if (canUseWallClaws(player) && !player.isShiftKeyDown()) {
            Vec3 vel = player.getDeltaMovement();
            if (vel.y < MAX_WALL_SLIDE_SPEED && findAdjacentWall(player, 0.18D) != null) {
                player.setDeltaMovement(vel.x, MAX_WALL_SLIDE_SPEED, vel.z);
                player.fallDistance = Math.min(player.fallDistance, 2.0F);
            }
        }
    }

    @SubscribeEvent
    public static void onPlayerLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        SERVER_CHAINS.remove(event.getEntity().getUUID());
    }
}
