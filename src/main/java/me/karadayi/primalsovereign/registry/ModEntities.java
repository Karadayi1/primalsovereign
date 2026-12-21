package me.karadayi.primalsovereign.registry;

import me.karadayi.primalsovereign.Primalsovereign;
import me.karadayi.primalsovereign.entity.AcrocanthosaurusEntity;
import me.karadayi.primalsovereign.entity.BoulderProjectileEntity;
import me.karadayi.primalsovereign.entity.CyclopsUtahraptorEntity;
import me.karadayi.primalsovereign.entity.PrehistoricExplorerEntity;
import me.karadayi.primalsovereign.entity.ShockwaveBlockEntity;
import me.karadayi.primalsovereign.entity.UtahraptorMinionEntity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/**
 * Entity registrations for Primal Sovereign.
 */
public final class ModEntities {
    public static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, Primalsovereign.MODID);

    public static final RegistryObject<EntityType<AcrocanthosaurusEntity>> ACROCANTHOSAURUS =
            ENTITIES.register("acrocanthosaurus", () -> EntityType.Builder.of(AcrocanthosaurusEntity::new, MobCategory.MONSTER)
                    .sized(3.2F, 4.6F)
                    .clientTrackingRange(12)
                    .build("acrocanthosaurus"));

    public static final RegistryObject<EntityType<BoulderProjectileEntity>> BOULDER =
            ENTITIES.register("boulder", () -> EntityType.Builder.<BoulderProjectileEntity>of(BoulderProjectileEntity::new, MobCategory.MISC)
                    .sized(1.0F, 1.0F)
                    .clientTrackingRange(8)
                    .updateInterval(2)
                    .build("boulder"));

    public static final RegistryObject<EntityType<ShockwaveBlockEntity>> SHOCKWAVE_BLOCK =
            ENTITIES.register("shockwave_block", () -> EntityType.Builder.of(ShockwaveBlockEntity::new, MobCategory.MISC)
                    .sized(0.98F, 0.98F)
                    .clientTrackingRange(10)
                    .updateInterval(20)
                    .noSave()
                    .fireImmune()
                    .build("shockwave_block"));

    public static final RegistryObject<EntityType<PrehistoricExplorerEntity>> PREHISTORIC_EXPLORER =
            ENTITIES.register("prehistoric_explorer", () -> EntityType.Builder.of(PrehistoricExplorerEntity::new, MobCategory.CREATURE)
                    .sized(0.6F, 1.95F)
                    .clientTrackingRange(10)
                    .build("prehistoric_explorer"));

    public static final RegistryObject<EntityType<CyclopsUtahraptorEntity>> CYCLOPS_UTAHRAPTOR =
            ENTITIES.register("cyclops_utahraptor", () -> EntityType.Builder.of(CyclopsUtahraptorEntity::new, MobCategory.MONSTER)
                    .sized(1.8F, 2.5F)
                    .clientTrackingRange(12)
                    .updateInterval(2)
                    .build("cyclops_utahraptor"));

    public static final RegistryObject<EntityType<UtahraptorMinionEntity>> UTAHRAPTOR_MINION =
            ENTITIES.register("utahraptor_minion", () -> EntityType.Builder.of(UtahraptorMinionEntity::new, MobCategory.MONSTER)
                    .sized(1.15F, 1.85F)
                    .clientTrackingRange(10)
                    .updateInterval(2)
                    .build("utahraptor_minion"));

    public static void register(IEventBus eventBus) {
        ENTITIES.register(eventBus);
    }

    private ModEntities() {
    }
}
