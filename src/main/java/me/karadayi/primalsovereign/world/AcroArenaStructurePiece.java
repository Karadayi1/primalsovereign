package me.karadayi.primalsovereign.world;

import me.karadayi.primalsovereign.registry.ModStructures;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

/**
 * Native chunk-level worldgen piece for {@link AcroArenaStructure}.
 * Spans the full 76x76 arena + protruding back cave bounding box and generates each chunk
 * directly during Minecraft's chunk generation pass so the entire arena is already in place
 * the instant a player explores or teleports to it (zero pop-in).
 */
public class AcroArenaStructurePiece extends StructurePiece {
    private static final int FULL_FOOTPRINT_RADIUS = 54;

    private final BlockPos center;
    private final Direction entranceDir;

    public AcroArenaStructurePiece(BlockPos center, Direction entranceDir) {
        super(ModStructures.ACRO_ARENA_PIECE.get(), 0, new BoundingBox(
                center.getX() - FULL_FOOTPRINT_RADIUS, center.getY() - 16, center.getZ() - FULL_FOOTPRINT_RADIUS,
                center.getX() + FULL_FOOTPRINT_RADIUS, Math.min(319, center.getY() + 80), center.getZ() + FULL_FOOTPRINT_RADIUS
        ));
        this.center = center.immutable();
        this.entranceDir = entranceDir.getAxis().isHorizontal() ? entranceDir : Direction.SOUTH;
        this.setOrientation(this.entranceDir);
    }

    public AcroArenaStructurePiece(CompoundTag tag) {
        super(ModStructures.ACRO_ARENA_PIECE.get(), tag);
        this.center = new BlockPos(tag.getInt("CX"), tag.getInt("CY"), tag.getInt("CZ"));
        Direction dir = Direction.from2DDataValue(tag.getInt("Dir"));
        this.entranceDir = dir.getAxis().isHorizontal() ? dir : Direction.SOUTH;
        this.setOrientation(this.entranceDir);
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext ctx, CompoundTag tag) {
        tag.putInt("CX", this.center.getX());
        tag.putInt("CY", this.center.getY());
        tag.putInt("CZ", this.center.getZ());
        tag.putInt("Dir", this.entranceDir.get2DDataValue());
    }

    @Override
    public void postProcess(WorldGenLevel level, StructureManager structureManager, ChunkGenerator generator,
                            RandomSource random, BoundingBox box, ChunkPos chunkPos, BlockPos pos) {
        AcroArenaBuilder.buildArenaInChunk(level, this.center, this.entranceDir, box, true);
    }
}
