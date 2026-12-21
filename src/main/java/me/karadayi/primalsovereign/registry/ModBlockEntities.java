package me.karadayi.primalsovereign.registry;

import me.karadayi.primalsovereign.Primalsovereign;
import me.karadayi.primalsovereign.block.entity.BonePropBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/**
 * BlockEntity registrations for Primal Sovereign.
 */
public final class ModBlockEntities {
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, Primalsovereign.MODID);

    public static final RegistryObject<BlockEntityType<BonePropBlockEntity>> BONE_PROP =
            BLOCK_ENTITIES.register("bone_prop", () -> BlockEntityType.Builder.of(
                    BonePropBlockEntity::new,
                    ModBlocks.CRANEO_TRICERATOPS.get(),
                    ModBlocks.COSTILLAR_GIGANTE.get(),
                    ModBlocks.HUESOS_SUELTOS.get(),
                    ModBlocks.VEHICULO_MILITAR_VOLCADO.get(),
                    ModBlocks.PUESTO_COMUNICACIONES_CAIDO.get()
            ).build(null));

    public static void register(IEventBus eventBus) {
        BLOCK_ENTITIES.register(eventBus);
    }

    private ModBlockEntities() {
    }
}
