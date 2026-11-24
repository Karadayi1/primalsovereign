package me.karadayi.primalsovereign.world;

import me.karadayi.primalsovereign.Primalsovereign;
import me.karadayi.primalsovereign.entity.AcrocanthosaurusEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.entity.living.MobSpawnEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Apex predator territory: prevents ANY natural mob (hostile, slime, or passive animal)
 * from spawning inside or around the expanded 76x76 Acrocanthosaurus boss arena and cave.
 */
@Mod.EventBusSubscriber(modid = Primalsovereign.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class ModWorldEvents {
    private static final double TERRITORY_RADIUS = 92.0D;

    private ModWorldEvents() {
    }

    @SubscribeEvent
    public static void onMobPositionCheck(MobSpawnEvent.PositionCheck event) {
        MobSpawnType type = event.getSpawnType();
        if (type != MobSpawnType.NATURAL && type != MobSpawnType.CHUNK_GENERATION
                && type != MobSpawnType.REINFORCEMENT && type != MobSpawnType.PATROL) {
            return;
        }
        Mob mob = event.getEntity();
        if (mob instanceof AcrocanthosaurusEntity) {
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
        ).isEmpty();

        if (nearBoss) {
            event.setResult(Event.Result.DENY);
        }
    }
}
