package me.karadayi.primalsovereign.world;

import com.mojang.serialization.Codec;
import me.karadayi.primalsovereign.registry.ModStructures;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

import java.util.Optional;

/**
 * Official Minecraft Structure for the Acrocanthosaurus boss arena ("primalsovereign:acro_arena").
 * Places an {@link AcroArenaStructurePiece} on dry solid surface terrain far from world spawn
 * so {@code /locate structure primalsovereign:acro_arena} finds it natively.
 */
public class AcroArenaStructure extends Structure {
    public static final Codec<AcroArenaStructure> CODEC = simpleCodec(AcroArenaStructure::new);
    private static final double MIN_SPAWN_DIST_SQ = 550.0D * 550.0D;

    public AcroArenaStructure(StructureSettings settings) {
        super(settings);
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        ChunkPos chunkPos = context.chunkPos();
        int centerX = chunkPos.getMiddleBlockX();
        int centerZ = chunkPos.getMiddleBlockZ();

        // Keep away from world spawn (0, 0)
        if ((double) centerX * centerX + (double) centerZ * centerZ < MIN_SPAWN_DIST_SQ) {
            return Optional.empty();
        }

        int surfaceY = context.chunkGenerator().getFirstOccupiedHeight(
                centerX, centerZ, Heightmap.Types.WORLD_SURFACE_WG, context.heightAccessor(), context.randomState());
        if (surfaceY < 62 || surfaceY > 118) {
            return Optional.empty();
        }

        BlockPos center = new BlockPos(centerX, surfaceY, centerZ);
        Direction facing = Direction.Plane.HORIZONTAL.getRandomDirection(context.random());

        return Optional.of(new GenerationStub(center, builder ->
                builder.addPiece(new AcroArenaStructurePiece(center, facing))));
    }

    @Override
    public StructureType<?> type() {
        return ModStructures.ACRO_ARENA.get();
    }

    @Override
    public GenerationStep.Decoration step() {
        return GenerationStep.Decoration.TOP_LAYER_MODIFICATION;
    }
}
