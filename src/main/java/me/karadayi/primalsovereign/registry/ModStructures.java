package me.karadayi.primalsovereign.registry;

import me.karadayi.primalsovereign.Primalsovereign;
import me.karadayi.primalsovereign.world.AcroArenaStructure;
import me.karadayi.primalsovereign.world.AcroArenaStructurePiece;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

/**
 * Registers official Minecraft worldgen StructureTypes and StructurePieceTypes
 * so {@code /locate structure primalsovereign:acro_arena} works natively.
 */
public final class ModStructures {
    public static final DeferredRegister<StructureType<?>> STRUCTURE_TYPES =
            DeferredRegister.create(Registries.STRUCTURE_TYPE, Primalsovereign.MODID);
    public static final DeferredRegister<StructurePieceType> STRUCTURE_PIECE_TYPES =
            DeferredRegister.create(Registries.STRUCTURE_PIECE, Primalsovereign.MODID);

    public static final RegistryObject<StructureType<AcroArenaStructure>> ACRO_ARENA =
            STRUCTURE_TYPES.register("acro_arena", () -> () -> AcroArenaStructure.CODEC);

    public static final RegistryObject<StructurePieceType> ACRO_ARENA_PIECE =
            STRUCTURE_PIECE_TYPES.register("acro_arena_piece",
                    () -> (StructurePieceType.ContextlessType) AcroArenaStructurePiece::new);

    private ModStructures() {
    }

    public static void register(IEventBus eventBus) {
        STRUCTURE_TYPES.register(eventBus);
        STRUCTURE_PIECE_TYPES.register(eventBus);
    }
}
