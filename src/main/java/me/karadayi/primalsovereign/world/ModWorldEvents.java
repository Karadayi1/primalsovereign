package me.karadayi.primalsovereign.world;

import me.karadayi.primalsovereign.Config;
import me.karadayi.primalsovereign.Primalsovereign;
import me.karadayi.primalsovereign.entity.AcrocanthosaurusEntity;
import me.karadayi.primalsovereign.entity.CyclopsUtahraptorEntity;
import me.karadayi.primalsovereign.entity.PrehistoricExplorerEntity;
import me.karadayi.primalsovereign.entity.UtahraptorMinionEntity;
import me.karadayi.primalsovereign.network.ModNetwork;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import me.karadayi.primalsovereign.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.MobSpawnEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * World event handlers:
 * 1) Apex predator territory: prevents natural mobs from spawning around the Acrocanthosaurus arena.
 * 2) Village-exclusive Prehistoric Explorer spawning: ensures populated villages host one Explorer NPC.
 */
@Mod.EventBusSubscriber(modid = Primalsovereign.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class ModWorldEvents {
    private static final double TERRITORY_RADIUS = 92.0D;
    private static final int VILLAGE_CHECK_INTERVAL_TICKS = 100;
    private static final int VILLAGE_SEARCH_RADIUS = 48;
    private static final double VILLAGE_EXPLORER_DEDUP_RADIUS = 72.0D;

    private ModWorldEvents() {
    }

    @SubscribeEvent
    public static void onPinnedPlayerAttack(AttackEntityEvent event) {
        var uuid = event.getEntity().getUUID();
        if (CyclopsUtahraptorEntity.isPlayerPinned(uuid) || UtahraptorMinionEntity.hasRightArmLatch(uuid)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onPinnedPlayerRightClickItem(PlayerInteractEvent.RightClickItem event) {
        var uuid = event.getEntity().getUUID();
        if (CyclopsUtahraptorEntity.isPlayerPinned(uuid)) {
            event.setCanceled(true);
            return;
        }
        InteractionHand hand = event.getHand();
        if ((hand == InteractionHand.MAIN_HAND && UtahraptorMinionEntity.hasRightArmLatch(uuid))
                || (hand == InteractionHand.OFF_HAND && UtahraptorMinionEntity.hasLeftArmLatch(uuid))) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onPinnedPlayerRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        var uuid = event.getEntity().getUUID();
        if (CyclopsUtahraptorEntity.isPlayerPinned(uuid)) {
            event.setCanceled(true);
            return;
        }
        InteractionHand hand = event.getHand();
        if ((hand == InteractionHand.MAIN_HAND && UtahraptorMinionEntity.hasRightArmLatch(uuid))
                || (hand == InteractionHand.OFF_HAND && UtahraptorMinionEntity.hasLeftArmLatch(uuid))) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onPinnedPlayerLeftClickBlock(PlayerInteractEvent.LeftClickBlock event) {
        var uuid = event.getEntity().getUUID();
        if (CyclopsUtahraptorEntity.isPlayerPinned(uuid) || UtahraptorMinionEntity.hasRightArmLatch(uuid)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onPinnedPlayerEntityInteract(PlayerInteractEvent.EntityInteract event) {
        if (CyclopsUtahraptorEntity.isPlayerPinned(event.getEntity().getUUID())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        clearPlayerGrabStates(event.getEntity());
    }

    @SubscribeEvent
    public static void onPlayerDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof Player player) {
            clearPlayerGrabStates(player);
        }
    }

    private static void clearPlayerGrabStates(Player player) {
        var uuid = player.getUUID();
        CyclopsUtahraptorEntity.clearPlayerPin(uuid);
        UtahraptorMinionEntity.clearPlayerState(uuid);
        if (player instanceof ServerPlayer sp && sp.level() instanceof ServerLevel sl) {
            ModNetwork.sendPinPlayer(sl, sp.position(), sp.getId(), -1, false);
            ModNetwork.sendMinionLatchMask(sl, sp.position(), sp.getId(), 0);
        }
    }

    @SubscribeEvent
    public static void onMobPositionCheck(MobSpawnEvent.PositionCheck event) {
        if (!Config.enableTerritoryMobSuppression) {
            return;
        }
        MobSpawnType type = event.getSpawnType();
        if (type != MobSpawnType.NATURAL && type != MobSpawnType.CHUNK_GENERATION
                && type != MobSpawnType.REINFORCEMENT && type != MobSpawnType.PATROL) {
            return;
        }
        Mob mob = event.getEntity();
        if (mob instanceof AcrocanthosaurusEntity
                || mob instanceof CyclopsUtahraptorEntity
                || mob instanceof UtahraptorMinionEntity) {
            return;
        }

        AABB area = new AABB(
                event.getX() - TERRITORY_RADIUS, event.getY() - 28.0D, event.getZ() - TERRITORY_RADIUS,
                event.getX() + TERRITORY_RADIUS, event.getY() + 28.0D, event.getZ() + TERRITORY_RADIUS
        );
        boolean nearBoss = !event.getLevel().getEntitiesOfClass(
                AcrocanthosaurusEntity.class,
                area,
                AcrocanthosaurusEntity::isAlive
        ).isEmpty() || !event.getLevel().getEntitiesOfClass(
                CyclopsUtahraptorEntity.class,
                area,
                CyclopsUtahraptorEntity::isAlive
        ).isEmpty();

        if (nearBoss) {
            event.setResult(Event.Result.DENY);
        }
    }

    @SubscribeEvent
    public static void onLevelTick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel serverLevel)) {
            return;
        }
        if (serverLevel.dimension() != Level.OVERWORLD) {
            return;
        }
        if (serverLevel.getGameTime() % VILLAGE_CHECK_INTERVAL_TICKS != 0L) {
            return;
        }

        for (ServerPlayer player : serverLevel.players()) {
            if (player.isSpectator()) {
                continue;
            }
            serverLevel.getPoiManager()
                    .findAll(
                            poi -> poi.is(PoiTypes.MEETING),
                            serverLevel::isLoaded,
                            player.blockPosition(),
                            VILLAGE_SEARCH_RADIUS,
                            PoiManager.Occupancy.ANY
                    )
                    .forEach(bellPos -> trySpawnExplorerAtVillage(serverLevel, bellPos));
        }
    }

    private static void trySpawnExplorerAtVillage(ServerLevel serverLevel, BlockPos bellPos) {
        AABB villageBox = new AABB(
                bellPos.getX() - VILLAGE_EXPLORER_DEDUP_RADIUS, bellPos.getY() - 32.0D, bellPos.getZ() - VILLAGE_EXPLORER_DEDUP_RADIUS,
                bellPos.getX() + VILLAGE_EXPLORER_DEDUP_RADIUS, bellPos.getY() + 32.0D, bellPos.getZ() + VILLAGE_EXPLORER_DEDUP_RADIUS
        );
        boolean explorerExists = !serverLevel.getEntitiesOfClass(
                PrehistoricExplorerEntity.class, villageBox, PrehistoricExplorerEntity::isAlive).isEmpty();
        if (explorerExists) {
            return;
        }

        // Only spawn in populated villages (at least 1 villager near the meeting point)
        AABB villagerBox = new AABB(
                bellPos.getX() - 48.0D, bellPos.getY() - 24.0D, bellPos.getZ() - 48.0D,
                bellPos.getX() + 48.0D, bellPos.getY() + 24.0D, bellPos.getZ() + 48.0D
        );
        boolean hasVillagers = !serverLevel.getEntitiesOfClass(
                Villager.class, villagerBox, Villager::isAlive).isEmpty();
        if (!hasVillagers) {
            return;
        }

        BlockPos spawnPos = findSafeSpawnNearBell(serverLevel, bellPos);
        if (spawnPos == null) {
            return;
        }

        PrehistoricExplorerEntity explorer = ModEntities.PREHISTORIC_EXPLORER.get().create(serverLevel);
        if (explorer == null) {
            return;
        }
        explorer.moveTo(
                spawnPos.getX() + 0.5D,
                spawnPos.getY(),
                spawnPos.getZ() + 0.5D,
                serverLevel.random.nextFloat() * 360.0F,
                0.0F
        );
        explorer.restrictTo(bellPos, 32);
        explorer.setPersistenceRequired();
        serverLevel.addFreshEntity(explorer);
    }

    private static BlockPos findSafeSpawnNearBell(ServerLevel level, BlockPos bellPos) {
        for (int attempt = 0; attempt < 12; attempt++) {
            int dx = level.random.nextInt(13) - 6;
            int dz = level.random.nextInt(13) - 6;
            if (Math.abs(dx) < 2 && Math.abs(dz) < 2) {
                continue;
            }
            int x = bellPos.getX() + dx;
            int z = bellPos.getZ() + dz;
            if (!level.isLoaded(new BlockPos(x, bellPos.getY(), z))) {
                continue;
            }
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            if (Math.abs(y - bellPos.getY()) > 10) {
                continue;
            }
            BlockPos pos = new BlockPos(x, y, z);
            BlockState below = level.getBlockState(pos.below());
            BlockState at = level.getBlockState(pos);
            BlockState above = level.getBlockState(pos.above());
            if (below.isSolid() && below.getFluidState().isEmpty()
                    && at.getCollisionShape(level, pos).isEmpty() && at.getFluidState().isEmpty()
                    && above.getCollisionShape(level, pos.above()).isEmpty()) {
                return pos;
            }
        }
        return null;
    }
}
