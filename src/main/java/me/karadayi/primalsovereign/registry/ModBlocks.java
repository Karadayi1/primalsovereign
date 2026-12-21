package me.karadayi.primalsovereign.registry;

import me.karadayi.primalsovereign.Primalsovereign;
import me.karadayi.primalsovereign.block.BonePropBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/**
 * Block registrations for Primal Sovereign.
 */
public final class ModBlocks {
    private static final VoxelShape FULL_PROP_SHAPE = Block.box(0.0D, 0.0D, 0.0D, 16.0D, 16.0D, 16.0D);
    private static final VoxelShape LOOSE_BONES_SHAPE = Block.box(1.0D, 0.0D, 1.0D, 15.0D, 8.0D, 15.0D);

    public static final DeferredRegister<Block> BLOCKS =
            DeferredRegister.create(ForgeRegistries.BLOCKS, Primalsovereign.MODID);

    public static final RegistryObject<Block> CRANEO_TRICERATOPS = registerBoneProp("craneo_triceratops", FULL_PROP_SHAPE);
    public static final RegistryObject<Block> COSTILLAR_GIGANTE = registerBoneProp("costillar_gigante", FULL_PROP_SHAPE);
    public static final RegistryObject<Block> HUESOS_SUELTOS = registerBoneProp("huesos_sueltos", LOOSE_BONES_SHAPE);

    public static final RegistryObject<Block> VEHICULO_MILITAR_VOLCADO = registerMilitaryProp("vehiculo_militar_volcado", FULL_PROP_SHAPE);
    public static final RegistryObject<Block> PUESTO_COMUNICACIONES_CAIDO = registerMilitaryProp("puesto_comunicaciones_caido", FULL_PROP_SHAPE);

    private static RegistryObject<Block> registerBoneProp(String name, VoxelShape shape) {
        return BLOCKS.register(name, () -> new BonePropBlock(
                BlockBehaviour.Properties.of()
                        .mapColor(MapColor.SAND)
                        .sound(SoundType.BONE_BLOCK)
                        .strength(1.5F, 6.0F)
                        .noOcclusion(),
                shape
        ));
    }

    private static RegistryObject<Block> registerMilitaryProp(String name, VoxelShape shape) {
        return BLOCKS.register(name, () -> new BonePropBlock(
                BlockBehaviour.Properties.of()
                        .mapColor(MapColor.METAL)
                        .sound(SoundType.METAL)
                        .strength(4.0F, 12.0F)
                        .noOcclusion(),
                shape
        ));
    }

    public static void register(IEventBus eventBus) {
        BLOCKS.register(eventBus);
    }

    private ModBlocks() {
    }
}
