package me.karadayi.primalsovereign.world;

import me.karadayi.primalsovereign.Config;
import me.karadayi.primalsovereign.Primalsovereign;
import me.karadayi.primalsovereign.entity.CyclopsUtahraptorEntity;
import me.karadayi.primalsovereign.network.ModNetwork;
import me.karadayi.primalsovereign.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.List;

/**
 * Persists untriggered Cyclops Utahraptor helipad arenas and fires the ambush
 * intro cutscene once a player walks onto the center of the helipad.
 */
@Mod.EventBusSubscriber(modid = Primalsovereign.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public class CyclopsArenaManager extends SavedData {
    private static final String DATA_NAME = "primalsovereign_cyclops_arenas";
    private static final double TRIGGER_RADIUS_SQ = 7.5D * 7.5D;
    private static final double TRIGGER_MAX_DY = 4.5D;
    private static final int CHECK_INTERVAL_TICKS = 5;

    private final List<ArenaRecord> arenas = new ArrayList<>();

    public static final class ArenaRecord {
        public final BlockPos center;
        public final Direction entranceDir;
        public boolean triggered;

        public ArenaRecord(BlockPos center, Direction entranceDir, boolean triggered) {
            this.center = center.immutable();
            this.entranceDir = entranceDir.getAxis().isHorizontal() ? entranceDir : Direction.SOUTH;
            this.triggered = triggered;
        }
    }

    public static CyclopsArenaManager get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(
                CyclopsArenaManager::load,
                CyclopsArenaManager::new,
                DATA_NAME
        );
    }

    public static void registerArena(ServerLevel level, BlockPos center, Direction entranceDir) {
        CyclopsArenaManager mgr = get(level);
        for (ArenaRecord existing : mgr.arenas) {
            if (existing.center.distSqr(center) < 16.0D) {
                return;
            }
        }
        mgr.arenas.add(new ArenaRecord(center, entranceDir, false));
        mgr.setDirty();
    }

    private static CyclopsArenaManager load(CompoundTag tag) {
        CyclopsArenaManager mgr = new CyclopsArenaManager();
        ListTag list = tag.getList("Arenas", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag e = list.getCompound(i);
            BlockPos c = new BlockPos(e.getInt("X"), e.getInt("Y"), e.getInt("Z"));
            Direction dir = Direction.from2DDataValue(e.getInt("Dir"));
            boolean triggered = e.getBoolean("Triggered");
            mgr.arenas.add(new ArenaRecord(c, dir, triggered));
        }
        return mgr;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag list = new ListTag();
        for (ArenaRecord r : this.arenas) {
            CompoundTag e = new CompoundTag();
            e.putInt("X", r.center.getX());
            e.putInt("Y", r.center.getY());
            e.putInt("Z", r.center.getZ());
            e.putInt("Dir", r.entranceDir.get2DDataValue());
            e.putBoolean("Triggered", r.triggered);
            list.add(e);
        }
        tag.put("Arenas", list);
        return tag;
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        for (ServerLevel level : event.getServer().getAllLevels()) {
            if (level.getGameTime() % CHECK_INTERVAL_TICKS != 0L) {
                continue;
            }
            if (level.players().isEmpty()) {
                continue;
            }
            CyclopsArenaManager mgr = get(level);
            if (mgr.arenas.isEmpty()) {
                continue;
            }
            for (ArenaRecord arena : mgr.arenas) {
                if (arena.triggered) {
                    continue;
                }
                for (ServerPlayer player : level.players()) {
                    if (player.isSpectator() || player.isCreative()) {
                        continue;
                    }
                    double dx = player.getX() - (arena.center.getX() + 0.5D);
                    double dz = player.getZ() - (arena.center.getZ() + 0.5D);
                    double dy = Math.abs(player.getY() - (arena.center.getY() + 1.0D));
                    if (dy <= TRIGGER_MAX_DY && (dx * dx + dz * dz) <= TRIGGER_RADIUS_SQ) {
                        triggerArenaCutscene(level, mgr, arena);
                        break;
                    }
                }
            }
        }
    }

    public static ArenaRecord findNearestArena(ServerLevel level, Vec3 pos, double maxRadius) {
        CyclopsArenaManager mgr = get(level);
        ArenaRecord best = null;
        double bestDistSq = maxRadius * maxRadius;
        for (ArenaRecord r : mgr.arenas) {
            double dx = pos.x - (r.center.getX() + 0.5D);
            double dz = pos.z - (r.center.getZ() + 0.5D);
            double dSq = dx * dx + dz * dz;
            if (dSq <= bestDistSq) {
                bestDistSq = dSq;
                best = r;
            }
        }
        return best;
    }

    public static Vec3 toWorldVec(BlockPos center, int floorY, double u, double yOff, double v,
                                  Direction rightDir, Direction entranceDir) {
        return new Vec3(
                center.getX() + 0.5D + rightDir.getStepX() * u + entranceDir.getStepX() * v,
                floorY + yOff,
                center.getZ() + 0.5D + rightDir.getStepZ() * u + entranceDir.getStepZ() * v
        );
    }

    private static void triggerArenaCutscene(ServerLevel level, CyclopsArenaManager mgr, ArenaRecord arena) {
        arena.triggered = true;
        mgr.setDirty();

        Direction entranceDir = arena.entranceDir;
        Direction backDir = entranceDir.getOpposite();
        Direction rightDir = backDir.getClockWise();
        int floorY = arena.center.getY() - 1;

        // Right overturned vehicle fake-out point
        Vec3 carPos = toWorldVec(arena.center, floorY, 16.0D, 2.0D, 4.0D, rightDir, entranceDir);
        // High perch centered on top of the rear wall (above the iron-bar rim)
        Vec3 perchPos = toWorldVec(arena.center, floorY, 0.0D, 7.0D, -23.0D, rightDir, entranceDir);
        // Landing point on the helipad right in front of the player
        Vec3 landPos = toWorldVec(arena.center, floorY, 0.0D, 2.0D, -6.0D, rightDir, entranceDir);

        CyclopsUtahraptorEntity boss = ModEntities.CYCLOPS_UTAHRAPTOR.get().create(level);
        if (boss == null) {
            return;
        }
        boss.setPersistenceRequired();
        if (Config.enableBossCinematics) {
            boss.startArenaIntro(carPos, perchPos, landPos, entranceDir);
            level.addFreshEntity(boss);

            AABB notifyBox = new AABB(
                    arena.center.getX() - 48.0D, floorY - 12.0D, arena.center.getZ() - 48.0D,
                    arena.center.getX() + 48.0D, floorY + 32.0D, arena.center.getZ() + 48.0D
            );
            for (ServerPlayer sp : level.getEntitiesOfClass(ServerPlayer.class, notifyBox, p -> !p.isSpectator())) {
                ModNetwork.sendCyclopsIntro(sp, boss.getId(), carPos, perchPos, landPos, CyclopsUtahraptorEntity.ARENA_INTRO_TICKS);
            }
        } else {
            float yaw = entranceDir.toYRot();
            boss.moveTo(landPos.x, landPos.y, landPos.z, yaw, 0.0F);
            level.addFreshEntity(boss);
        }
    }
}
