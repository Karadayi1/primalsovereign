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
 * Official Minecraft Structure for the Cyclops Utahraptor abandoned military helipad arena
 * ("primalsovereign:cyclops_arena").
 */
public class CyclopsArenaStructure extends Structure {
    public static final Codec<CyclopsArenaStructure> CODEC = simpleCodec(CyclopsArenaStructure::new);
    private static final double MIN_SPAWN_DIST_SQ = 450.0D * 450.0D;

    public CyclopsArenaStructure(StructureSettings settings) {
        super(settings);
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        ChunkPos chunkPos = context.chunkPos();
        int centerX = chunkPos.getMiddleBlockX();
        int centerZ = chunkPos.getMiddleBlockZ();

        if ((double) centerX * centerX + (double) centerZ * centerZ < MIN_SPAWN_DIST_SQ) {
            return Optional.empty();
        }

        int[][] offsets = {
                {0, 0},
                {0, -22},  // NORTH
                {0, 22},   // SOUTH
                {-22, 0},  // WEST
                {22, 0},   // EAST
                {-18, -18},
                {18, -18},
                {-18, 18},
                {18, 18}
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
            // Reject rivers, lakes, oceans, and extreme mountain peaks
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

        // Reject steep slopes so the helipad compound never sits on a cliff or pedestal
        if (maxY - minY > 8) {
            return Optional.empty();
        }

        // Anchor low into the natural ground rather than perching on the highest bump
        int baseY = Math.min(centerY, minY + 2);
        BlockPos center = new BlockPos(centerX, baseY, centerZ);

        // Point the gatehouse toward whichever cardinal side best matches baseY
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
                builder.addPiece(new CyclopsArenaStructurePiece(center, chosenFacing))));
    }

    @Override
    public StructureType<?> type() {
        return ModStructures.CYCLOPS_ARENA.get();
    }

    @Override
    public GenerationStep.Decoration step() {
        return GenerationStep.Decoration.TOP_LAYER_MODIFICATION;
    }
}
