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

        int[][] offsets = {
                {0, 0},
                {0, -30},  // NORTH
                {0, 30},   // SOUTH
                {-30, 0},  // WEST
                {30, 0},   // EAST
                {-22, -22},
                {22, -22},
                {-22, 22},
                {22, 22}
        };

        int minY = Integer.MAX_VALUE;
        int maxY = Integer.MIN_VALUE;
        int centerY = 0;
        int[] cardinalY = new int[4]; // N, S, W, E

        for (int i = 0; i < offsets.length; i++) {
            int sx = centerX + offsets[i][0];
            int sz = centerZ + offsets[i][1];
            int wsY = context.chunkGenerator().getFirstOccupiedHeight(
                    sx, sz, Heightmap.Types.WORLD_SURFACE_WG, context.heightAccessor(), context.randomState());
            int ofY = context.chunkGenerator().getFirstOccupiedHeight(
                    sx, sz, Heightmap.Types.OCEAN_FLOOR_WG, context.heightAccessor(), context.randomState());
            if (ofY < wsY || ofY < 62 || ofY > 112) {
                return Optional.empty();
            }
            if (i == 0) {
                centerY = ofY;
            } else if (i <= 4) {
                cardinalY[i - 1] = ofY;
            }
            minY = Math.min(minY, ofY);
            maxY = Math.max(maxY, ofY);
        }

        if (maxY - minY > 10) {
            return Optional.empty();
        }

        int baseY = Math.min(centerY, minY + 2);
        BlockPos center = new BlockPos(centerX, baseY, centerZ);

        Direction[] cardinals = {Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST};
        Direction facing = cardinals[0];
        int bestDiff = Math.abs(cardinalY[0] - baseY);
        for (int i = 1; i < 4; i++) {
            int diff = Math.abs(cardinalY[i] - baseY);
            if (diff < bestDiff) {
                bestDiff = diff;
                facing = cardinals[i];
            }
        }

        final Direction chosenFacing = facing;
        return Optional.of(new GenerationStub(center, builder ->
                builder.addPiece(new AcroArenaStructurePiece(center, chosenFacing))));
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
