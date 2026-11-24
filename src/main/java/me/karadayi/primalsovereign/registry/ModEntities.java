package me.karadayi.primalsovereign.registry;

import me.karadayi.primalsovereign.Primalsovereign;
import me.karadayi.primalsovereign.entity.AcrocanthosaurusEntity;
import me.karadayi.primalsovereign.entity.BoulderProjectileEntity;
import me.karadayi.primalsovereign.entity.ShockwaveBlockEntity;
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

    public static void register(IEventBus eventBus) {
        ENTITIES.register(eventBus);
    }

    private ModEntities() {
    }
}
