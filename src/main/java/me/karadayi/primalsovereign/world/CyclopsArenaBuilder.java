package me.karadayi.primalsovereign.world;

import me.karadayi.primalsovereign.block.BonePropBlock;
import me.karadayi.primalsovereign.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Procedural builder for the Cyclops Utahraptor abandoned military helipad arena
 * ("Helipuerto Militar Abandonado"):
 * chamfered fortified compound, weathered copper coping & connected iron-bar fencing,
 * two flanking wall breaches, front deepslate gatehouse, two rear watchtowers with hanging lanterns,
 * central raised circular helipad with weathered white "H", yellow ring & water puddles,
 * and the two custom military props (comms outpost left, overturned vehicle right).
 *
 * <p>Intentionally contains NO rear nest and spawns NO dinosaur or mob.</p>
 */
public final class CyclopsArenaBuilder {
    public static final int ARENA_RADIUS = 28;

    private static final int HALF_W = 24;
    private static final int HALF_D = 22;
    private static final int CHAMFER_INNER = 38;
    private static final int WALL_THICKNESS = 2;
    private static final int CLEAR_HEIGHT = 34;

    private static final int[][] WATCHTOWER_CENTERS = {
            {-16, -25},
            {16, -25}
    };

    private CyclopsArenaBuilder() {
    }

    /**
     * Generates the empty abandoned military helipad arena centered at {@code center}
     * with the gatehouse facing {@code entranceDir}.
     */
    public static void buildArena(ServerLevel level, BlockPos center, Direction entranceDir) {
        buildArenaInternal(level, center, entranceDir, null);
    }

    /**
     * Native chunk-level worldgen builder called from {@link CyclopsArenaStructurePiece#postProcess}.
     * Places only blocks falling inside {@code clipBox} for seamless zero-pop-in generation.
     */
    public static void buildArenaInChunk(WorldGenLevel level, BlockPos center, Direction entranceDir,
                                         BoundingBox clipBox) {
        buildArenaInternal(level, center, entranceDir, clipBox);
    }

    private static void setBlockSafe(WorldGenLevel level, BlockPos pos, BlockState state, int flags,
                                     @Nullable BoundingBox clipBox) {
        if (clipBox == null || clipBox.isInside(pos)) {
            level.setBlock(pos, state, flags);
        }
    }

    private static BlockPos toWorld(BlockPos center, int floorY, int u, int yOff, int v,
                                    Direction rightDir, Direction entranceDir) {
        int x = center.getX() + rightDir.getStepX() * u + entranceDir.getStepX() * v;
        int z = center.getZ() + rightDir.getStepZ() * u + entranceDir.getStepZ() * v;
        return new BlockPos(x, floorY + yOff, z);
    }

    private static boolean isInsideInterior(int u, int v) {
        return Math.abs(u) <= HALF_W && Math.abs(v) <= HALF_D && (Math.abs(u) + Math.abs(v) <= CHAMFER_INNER);
    }

    private static boolean isInWallOuter(int u, int v) {
        return Math.abs(u) <= HALF_W + WALL_THICKNESS
                && Math.abs(v) <= HALF_D + WALL_THICKNESS
                && (Math.abs(u) + Math.abs(v) <= CHAMFER_INNER + WALL_THICKNESS);
    }

    private static boolean isWall(int u, int v) {
        return !isInsideInterior(u, v) && isInWallOuter(u, v);
    }

    private static boolean isInnerWallEdge(int u, int v) {
        if (!isWall(u, v)) {
            return false;
        }
        return isInsideInterior(u + 1, v) || isInsideInterior(u - 1, v)
                || isInsideInterior(u, v + 1) || isInsideInterior(u, v - 1);
    }

    private static boolean isInGatehouseZone(int u, int v) {
        return Math.abs(u) <= 4 && v >= HALF_D && v <= HALF_D + 2;
    }

    private static boolean isInGatePassage(int u, int v) {
        return Math.abs(u) <= 2 && v >= HALF_D && v <= HALF_D + 2;
    }

    private static boolean isInLeftBreach(int u, int v) {
        return u < -HALF_W && v >= -7 && v <= -1;
    }

    private static boolean isInRightBreach(int u, int v) {
        return u > HALF_W && v >= -4 && v <= 3;
    }

    private static boolean isInBreach(int u, int v) {
        return isInLeftBreach(u, v) || isInRightBreach(u, v);
    }

    private static boolean isInCommsFootprint(int u, int v) {
        return u >= -19 && u <= -13 && v >= -2 && v <= 4;
    }

    private static boolean isInVehicleFootprint(int u, int v) {
        return u >= 13 && u <= 19 && v >= 1 && v <= 7;
    }

    private static boolean isInPropFootprint(int u, int v) {
        return isInCommsFootprint(u, v) || isInVehicleFootprint(u, v);
    }

    private static boolean isInEntryPath(int u, int v) {
        return Math.abs(u) <= 3 && v >= 9 && v <= HALF_D + 6;
    }

    private static boolean isInWatchtowerFootprint(int u, int v, int pad) {
        for (int[] tc : WATCHTOWER_CENTERS) {
            if (Math.abs(u - tc[0]) <= 2 + pad && Math.abs(v - tc[1]) <= 2 + pad) {
                return true;
            }
        }
        return false;
    }

    private static int getBreachWallHeight(int u, int v, RandomSource random) {
        if (isInLeftBreach(u, v)) {
            int distFromCenter = Math.abs(v - (-4));
            if (distFromCenter == 0) return 1;
            if (distFromCenter == 1) return 2;
            if (distFromCenter == 2) return 2 + (random.nextFloat() < 0.45F ? 1 : 0);
            return 3 + (random.nextFloat() < 0.45F ? 1 : 0);
        }
        if (isInRightBreach(u, v)) {
            int distFromCenter = Math.abs(v - 0);
            if (distFromCenter == 0) return 1;
            if (distFromCenter == 1) return 2;
            if (distFromCenter == 2) return 2 + (random.nextFloat() < 0.5F ? 1 : 0);
            return 3 + (random.nextFloat() < 0.4F ? 1 : 0);
        }
        return 5;
    }

    private static void buildArenaInternal(WorldGenLevel level, BlockPos center, Direction entranceDir,
                                           @Nullable BoundingBox clipBox) {
        Direction horizontalEntrance = entranceDir.getAxis().isHorizontal() ? entranceDir : Direction.SOUTH;
        Direction backDir = horizontalEntrance.getOpposite();
        Direction rightDir = backDir.getClockWise();
        int floorY = center.getY() - 1;

        RandomSource random = RandomSource.create(center.asLong() ^ 0x3C71A9D5L);
        List<int[]> pendingFenceCoords = new ArrayList<>();
        List<BlockPos> pendingGateBars = new ArrayList<>();

        // 1. Clear air, lay solid foundation/skirts, paint courtyard floor, and build outer perimeter walls
        for (int u = -(HALF_W + 4); u <= HALF_W + 4; u++) {
            for (int v = -(HALF_D + 8); v <= HALF_D + 7; v++) {
                boolean interior = isInsideInterior(u, v);
                boolean wall = isWall(u, v);
                boolean entryRoad = Math.abs(u) <= 4 && v > HALF_D && v <= HALF_D + 3;
                boolean towerClear = isInWatchtowerFootprint(u, v, 2);

                if (!interior && !wall && !entryRoad && !towerClear) {
                    continue;
                }

                BlockPos baseCol = toWorld(center, floorY, u, 0, v, rightDir, horizontalEntrance);
                int wx = baseCol.getX();
                int wz = baseCol.getZ();

                // Clear trees/terrain overhead so nothing clips into the helipad compound
                int clearTopY = floorY + CLEAR_HEIGHT;
                if (clipBox == null || (wx >= clipBox.minX() && wx <= clipBox.maxX() && wz >= clipBox.minZ() && wz <= clipBox.maxZ())) {
                    int surfaceTop = level.getHeight(Heightmap.Types.MOTION_BLOCKING, wx, wz);
                    clearTopY = Math.min(floorY + 76, Math.max(clearTopY, surfaceTop + 4));
                }
                for (int y = floorY + 1; y <= clearTopY; y++) {
                    setBlockSafe(level, new BlockPos(wx, y, wz), Blocks.AIR.defaultBlockState(), 2, clipBox);
                }

                // Deep natural/masonry foundation so walls & courtyard never float on uneven terrain
                boolean isStructuralWall = wall || isInWatchtowerFootprint(u, v, 1);
                int foundationDepth = isStructuralWall ? 16 : 12;
                for (int d = 1; d <= foundationDepth; d++) {
                    BlockPos subPos = new BlockPos(wx, floorY - d, wz);
                    if (d > 3) {
                        if (clipBox != null && !clipBox.isInside(subPos)) {
                            continue;
                        }
                        BlockState existing = level.getBlockState(subPos);
                        if (!existing.isAir() && existing.getFluidState().isEmpty() && existing.isSolidRender(level, subPos)) {
                            break;
                        }
                    }
                    BlockState sub;
                    if (isStructuralWall) {
                        sub = pickRetainingMasonry(random);
                    } else {
                        sub = (d == 1)
                                ? Blocks.DIRT.defaultBlockState()
                                : (d <= 3 ? Blocks.STONE.defaultBlockState() : Blocks.DEEPSLATE.defaultBlockState());
                    }
                    setBlockSafe(level, subPos, sub, 2, clipBox);
                }

                // Courtyard floor & entry road
                if (interior || entryRoad) {
                    BlockState floorState = pickCourtyardFloor(u, v, random);
                    setBlockSafe(level, baseCol, floorState, 2, clipBox);
                }

                // Perimeter walls (skipping gatehouse center opening which is built in step 3)
                if (wall && !isInGatehouseZone(u, v)) {
                    setBlockSafe(level, baseCol, Blocks.DEEPSLATE_BRICKS.defaultBlockState(), 2, clipBox);
                    boolean breach = isInBreach(u, v);
                    int wallH = breach ? getBreachWallHeight(u, v, random) : 5;

                    for (int h = 1; h <= wallH; h++) {
                        BlockPos wp = new BlockPos(wx, floorY + h, wz);
                        BlockState state;
                        if (!breach && h == 5) {
                            state = pickWaxedCopperCoping(u, v, random);
                        } else if (h == 1) {
                            state = pickWallBase(random);
                        } else if (breach && h == wallH) {
                            state = pickBreachCap(random);
                        } else {
                            state = pickWallStone(u, v, h, random);
                        }
                        setBlockSafe(level, wp, state, 2, clipBox);
                    }

                    // Mark iron-bar perimeter fence along intact inner rim at h = 6
                    if (!breach && isInnerWallEdge(u, v)) {
                        pendingFenceCoords.add(new int[]{u, 6, v});
                    }
                }
            }
        }

        // 1b. Adaptive sloped entry ramp & natural earthen embankment skirt around outer perimeter
        buildOuterTerrainBlendAndEntryRamp(level, center, floorY, rightDir, horizontalEntrance, random, clipBox);

        // 2. Interior vertical stone-brick pilasters every 3 blocks along the straight back/side walls
        buildWallPilasters(level, center, floorY, rightDir, horizontalEntrance, random, clipBox);

        // 3. Front fortified gatehouse archway + open iron-bar gates (at v = HALF_D .. HALF_D + 2, u in [-4, +4])
        buildGatehouse(level, center, floorY, rightDir, horizontalEntrance, random, clipBox, pendingGateBars);

        // 4. First place placeholder iron bars along the perimeter rim so neighbor checks see the full fence,
        //    then explicitly compute and set connection properties (setBlock flags=2 skips shape updates)
        List<BlockPos> fencePositions = new ArrayList<>(pendingFenceCoords.size());
        for (int[] c : pendingFenceCoords) {
            BlockPos bp = toWorld(center, floorY, c[0], c[1], c[2], rightDir, horizontalEntrance);
            setBlockSafe(level, bp, Blocks.IRON_BARS.defaultBlockState(), 2, clipBox);
            fencePositions.add(bp);
        }
        for (BlockPos bp : fencePositions) {
            BlockState barState = computeConnectedIronBars(level, bp, clipBox);
            setBlockSafe(level, bp, barState, 2, clipBox);
        }
        for (BlockPos bp : pendingGateBars) {
            BlockState barState = computeConnectedIronBars(level, bp, clipBox);
            setBlockSafe(level, bp, barState, 2, clipBox);
        }

        // 5. Wall breach rubble spilling inward + overhanging foliage/vines on intact walls
        buildBreachRubble(level, center, floorY, rightDir, horizontalEntrance, random, clipBox);
        buildWallOvergrowth(level, center, floorY, rightDir, horizontalEntrance, random, clipBox);

        // 6. Central raised circular helipad (y = floorY + 1) with weathered white "H", yellow ring & water puddles
        buildHelipad(level, center, floorY, rightDir, horizontalEntrance, random, clipBox);

        // 7. Two rear corner guard watchtowers behind the NW & NE chamfered corners
        for (int[] tc : WATCHTOWER_CENTERS) {
            buildWatchtower(level, center, floorY, tc[0], tc[1], rightDir, horizontalEntrance, random, clipBox);
        }

        // 8. Scattered grass/ferns/moss carpets in the open courtyard (strictly avoiding helipad, path, prop pads & breaches)
        scatterCourtyardVegetation(level, center, floorY, rightDir, horizontalEntrance, random, clipBox);

        // 9. Four subtle interior corner lantern posts for moody night illumination
        int[][] lightPosts = {
                {-19, -15}, {19, -15},
                {-19, 15}, {19, 15}
        };
        for (int[] lp : lightPosts) {
            buildCornerLanternPost(level, center, floorY, lp[0], lp[1], rightDir, horizontalEntrance, clipBox);
        }

        // 10. Place the two custom military props cleanly on leveled pads (NO nest in the back!)
        placeMilitaryProp(level, center, floorY, -16, 1, ModBlocks.PUESTO_COMUNICACIONES_CAIDO.get(), rightDir, rightDir, horizontalEntrance, clipBox);
        placeMilitaryProp(level, center, floorY, 16, 4, ModBlocks.VEHICULO_MILITAR_VOLCADO.get(), horizontalEntrance, rightDir, horizontalEntrance, clipBox);

        // Register arena center for the one-shot helipad ambush cutscene (NO boss spawned yet!)
        if ((clipBox == null || clipBox.isInside(center)) && level.getLevel() != null) {
            CyclopsArenaManager.registerArena(level.getLevel(), center, horizontalEntrance);
        }

        // Clear stray vanilla mobs when invoked via live command (players untouched; NO boss/dinosaur spawned)
        if (clipBox == null && level instanceof ServerLevel serverLevel) {
            AABB clearBox = new AABB(
                    center.getX() - 36.0D, floorY - 4.0D, center.getZ() - 36.0D,
                    center.getX() + 36.0D, floorY + 26.0D, center.getZ() + 36.0D
            );
            for (Mob mob : serverLevel.getEntitiesOfClass(Mob.class, clearBox)) {
                mob.discard();
            }
        }
    }

    private static BlockState pickRetainingMasonry(RandomSource random) {
        float r = random.nextFloat();
        if (r < 0.35F) return Blocks.COBBLED_DEEPSLATE.defaultBlockState();
        if (r < 0.65F) return Blocks.DEEPSLATE_BRICKS.defaultBlockState();
        if (r < 0.85F) return Blocks.MOSSY_COBBLESTONE.defaultBlockState();
        return Blocks.CRACKED_DEEPSLATE_BRICKS.defaultBlockState();
    }

    private static int findNaturalSurfaceY(WorldGenLevel level, int wx, int wz, int floorY, @Nullable BoundingBox clipBox) {
        if (clipBox != null) {
            int wgY = level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, wx, wz) - 1;
            return Mth.clamp(wgY, floorY - 14, floorY + 12);
        }
        for (int y = floorY + 12; y >= floorY - 14; y--) {
            BlockPos p = new BlockPos(wx, y, wz);
            BlockState st = level.getBlockState(p);
            if (!st.isAir() && st.getFluidState().isEmpty()
                    && !(st.getBlock() instanceof LeavesBlock)
                    && st.isSolidRender(level, p)) {
                return y;
            }
        }
        return floorY - 1;
    }

    private static void buildOuterTerrainBlendAndEntryRamp(WorldGenLevel level, BlockPos center, int floorY,
                                                          Direction rightDir, Direction entranceDir,
                                                          RandomSource random, @Nullable BoundingBox clipBox) {
        // A) Adaptive sloped entry ramp directly in front of the gatehouse (v = HALF_D + 4 .. HALF_D + 11)
        for (int u = -4; u <= 4; u++) {
            boolean isCurb = Math.abs(u) == 4;
            for (int v = HALF_D + 4; v <= HALF_D + 11; v++) {
                BlockPos col = toWorld(center, floorY, u, 0, v, rightDir, entranceDir);
                int wx = col.getX();
                int wz = col.getZ();
                if (clipBox != null && (wx < clipBox.minX() || wx > clipBox.maxX() || wz < clipBox.minZ() || wz > clipBox.maxZ())) {
                    continue;
                }
                int natY = findNaturalSurfaceY(level, wx, wz, floorY, clipBox);
                int stepDown = v - (HALF_D + 3);
                int rampY;
                if (natY < floorY) {
                    int targetY = floorY - stepDown;
                    if (targetY < natY) {
                        continue; // Ramp already met natural ground
                    }
                    rampY = targetY;
                } else if (v <= HALF_D + 6) {
                    rampY = floorY;
                } else {
                    int targetY = floorY + (v - (HALF_D + 6));
                    if (targetY > natY) {
                        continue;
                    }
                    rampY = targetY;
                }

                // Clear air overhead above ramp
                for (int y = rampY + 1; y <= floorY + 10; y++) {
                    setBlockSafe(level, new BlockPos(wx, y, wz), Blocks.AIR.defaultBlockState(), 2, clipBox);
                }

                if (isCurb) {
                    if (rampY <= natY) {
                        continue;
                    }
                    BlockState curbTop = random.nextBoolean()
                            ? Blocks.MOSSY_STONE_BRICKS.defaultBlockState()
                            : Blocks.COBBLED_DEEPSLATE.defaultBlockState();
                    setBlockSafe(level, new BlockPos(wx, rampY, wz), curbTop, 2, clipBox);
                    for (int y = rampY - 1; y >= Math.max(natY, rampY - 14); y--) {
                        setBlockSafe(level, new BlockPos(wx, y, wz), pickRetainingMasonry(random), 2, clipBox);
                    }
                } else {
                    float r = random.nextFloat();
                    BlockState roadTop = r < 0.35F
                            ? Blocks.COBBLESTONE.defaultBlockState()
                            : (r < 0.60F ? Blocks.MOSSY_COBBLESTONE.defaultBlockState()
                            : (r < 0.80F ? Blocks.GRAVEL.defaultBlockState() : Blocks.STONE_BRICKS.defaultBlockState()));
                    setBlockSafe(level, new BlockPos(wx, rampY, wz), roadTop, 2, clipBox);
                    for (int y = rampY - 1; y >= Math.max(natY, rampY - 14); y--) {
                        BlockState fill = (y >= rampY - 2) ? Blocks.DIRT.defaultBlockState() : Blocks.STONE.defaultBlockState();
                        setBlockSafe(level, new BlockPos(wx, y, wz), fill, 2, clipBox);
                    }
                }
            }
        }

        // B) Natural earthen embankment skirt (1..4 blocks outside the outer chamfered wall perimeter)
        for (int u = -(HALF_W + 7); u <= HALF_W + 7; u++) {
            for (int v = -(HALF_D + 10); v <= HALF_D + 7; v++) {
                if (isInsideInterior(u, v) || isWall(u, v) || isInWatchtowerFootprint(u, v, 1)) {
                    continue;
                }
                if (Math.abs(u) <= 4 && v > HALF_D) {
                    continue; // Leave entry ramp corridor clear
                }
                int dxOut = Math.max(0, Math.abs(u) - (HALF_W + WALL_THICKNESS));
                int dzOut = Math.max(0, Math.abs(v) - (HALF_D + WALL_THICKNESS));
                int dcOut = Math.max(0, (Math.abs(u) + Math.abs(v)) - (CHAMFER_INNER + WALL_THICKNESS));
                int distOut = Math.max(dxOut, Math.max(dzOut, dcOut));
                if (distOut < 1 || distOut > 4) {
                    continue;
                }

                BlockPos col = toWorld(center, floorY, u, 0, v, rightDir, entranceDir);
                int wx = col.getX();
                int wz = col.getZ();
                if (clipBox != null && (wx < clipBox.minX() || wx > clipBox.maxX() || wz < clipBox.minZ() || wz > clipBox.maxZ())) {
                    continue;
                }

                int natY = findNaturalSurfaceY(level, wx, wz, floorY, clipBox);
                int jitter = (distOut >= 2 && random.nextFloat() < 0.35F) ? -1 : 0;
                int skirtY = floorY - distOut + jitter;

                if (natY < skirtY) {
                    float r = random.nextFloat();
                    BlockState cap = r < 0.70F
                            ? Blocks.GRASS_BLOCK.defaultBlockState()
                            : (r < 0.85F ? Blocks.COARSE_DIRT.defaultBlockState() : Blocks.MOSS_BLOCK.defaultBlockState());
                    setBlockSafe(level, new BlockPos(wx, skirtY, wz), cap, 2, clipBox);
                    int depthLimit = Math.max(natY, skirtY - 14);
                    for (int y = skirtY - 1; y >= depthLimit; y--) {
                        BlockState fill = (y >= skirtY - 2)
                                ? Blocks.DIRT.defaultBlockState()
                                : (random.nextFloat() < 0.55F ? Blocks.STONE.defaultBlockState() : Blocks.COBBLESTONE.defaultBlockState());
                        setBlockSafe(level, new BlockPos(wx, y, wz), fill, 2, clipBox);
                    }
                } else if (natY > floorY + 5) {
                    int terraceY = floorY + 3 + distOut * 2;
                    if (natY > terraceY) {
                        for (int y = terraceY + 1; y <= natY + 6; y++) {
                            setBlockSafe(level, new BlockPos(wx, y, wz), Blocks.AIR.defaultBlockState(), 2, clipBox);
                        }
                        setBlockSafe(level, new BlockPos(wx, terraceY, wz), Blocks.GRASS_BLOCK.defaultBlockState(), 2, clipBox);
                    }
                }
            }
        }
    }

    private static void buildWallPilasters(WorldGenLevel level, BlockPos center, int floorY,
                                           Direction rightDir, Direction entranceDir,
                                           RandomSource random, @Nullable BoundingBox clipBox) {
        // Back wall inner pilasters (v = -(HALF_D + 1) facing inward at v = -HALF_D)
        for (int u = -12; u <= 12; u += 3) {
            if (u == 0) continue;
            for (int h = 1; h <= 4; h++) {
                BlockPos p = toWorld(center, floorY, u, h, -HALF_D, rightDir, entranceDir);
                setBlockSafe(level, p, h == 1 ? Blocks.DEEPSLATE_BRICKS.defaultBlockState() : pickWallStone(u, -HALF_D, h, random), 2, clipBox);
            }
        }
        // Left & right straight walls (skipping breaches)
        for (int v = -12; v <= 12; v += 3) {
            if (!(v >= -7 && v <= -1)) {
                for (int h = 1; h <= 4; h++) {
                    BlockPos p = toWorld(center, floorY, -HALF_W, h, v, rightDir, entranceDir);
                    setBlockSafe(level, p, h == 1 ? Blocks.DEEPSLATE_BRICKS.defaultBlockState() : pickWallStone(-HALF_W, v, h, random), 2, clipBox);
                }
            }
            if (!(v >= -4 && v <= 3)) {
                for (int h = 1; h <= 4; h++) {
                    BlockPos p = toWorld(center, floorY, HALF_W, h, v, rightDir, entranceDir);
                    setBlockSafe(level, p, h == 1 ? Blocks.DEEPSLATE_BRICKS.defaultBlockState() : pickWallStone(HALF_W, v, h, random), 2, clipBox);
                }
            }
        }
    }

    private static void buildGatehouse(WorldGenLevel level, BlockPos center, int floorY,
                                       Direction rightDir, Direction entranceDir,
                                       RandomSource random, @Nullable BoundingBox clipBox,
                                       List<BlockPos> pendingGateBars) {
        for (int v = HALF_D; v <= HALF_D + 2; v++) {
            for (int u = -4; u <= 4; u++) {
                // Ground beneath gatehouse
                BlockPos floorPos = toWorld(center, floorY, u, 0, v, rightDir, entranceDir);
                setBlockSafe(level, floorPos, pickCourtyardFloor(u, v, random), 2, clipBox);

                if (isInGatePassage(u, v)) {
                    // Open walkable archway (h = 1..3 air)
                    for (int h = 1; h <= 3; h++) {
                        setBlockSafe(level, toWorld(center, floorY, u, h, v, rightDir, entranceDir), Blocks.AIR.defaultBlockState(), 2, clipBox);
                    }
                    // Hanging iron-bar portcullis teeth at h = 4 on the middle row
                    if (v == HALF_D + 1) {
                        BlockPos barPos = toWorld(center, floorY, u, 4, v, rightDir, entranceDir);
                        setBlockSafe(level, barPos, Blocks.IRON_BARS.defaultBlockState(), 2, clipBox);
                        pendingGateBars.add(barPos);
                    } else {
                        setBlockSafe(level, toWorld(center, floorY, u, 4, v, rightDir, entranceDir), Blocks.AIR.defaultBlockState(), 2, clipBox);
                    }
                    // Heavy deepslate lintel at h = 5..6
                    BlockState h5 = (u == 0)
                            ? Blocks.CHISELED_STONE_BRICKS.defaultBlockState()
                            : (Math.abs(u) == 1 ? Blocks.DEEPSLATE_BRICKS.defaultBlockState() : Blocks.POLISHED_DEEPSLATE.defaultBlockState());
                    BlockState h6;
                    if (u == 0) {
                        h6 = Blocks.WAXED_OXIDIZED_CUT_COPPER.defaultBlockState();
                    } else if (Math.abs(u) == 1) {
                        h6 = Blocks.WAXED_EXPOSED_CUT_COPPER.defaultBlockState();
                    } else {
                        h6 = Blocks.POLISHED_DEEPSLATE.defaultBlockState();
                    }
                    setBlockSafe(level, toWorld(center, floorY, u, 5, v, rightDir, entranceDir), h5, 2, clipBox);
                    setBlockSafe(level, toWorld(center, floorY, u, 6, v, rightDir, entranceDir), h6, 2, clipBox);
                } else {
                    // Heavy piers (|u| == 3 or 4)
                    for (int h = 1; h <= 6; h++) {
                        BlockState pier;
                        if (Math.abs(u) == 3 && h <= 4 && v == HALF_D + 2) {
                            pier = (h == 1 || h == 4)
                                    ? Blocks.CHISELED_STONE_BRICKS.defaultBlockState()
                                    : Blocks.DEEPSLATE_BRICKS.defaultBlockState();
                        } else if (h == 6) {
                            pier = (Math.abs(u) == 4 && v == HALF_D + 1)
                                    ? Blocks.WAXED_EXPOSED_CUT_COPPER.defaultBlockState()
                                    : Blocks.POLISHED_DEEPSLATE.defaultBlockState();
                        } else if (h == 5) {
                            pier = Blocks.POLISHED_DEEPSLATE.defaultBlockState();
                        } else {
                            pier = random.nextFloat() < 0.72F
                                    ? Blocks.DEEPSLATE_BRICKS.defaultBlockState()
                                    : Blocks.CRACKED_DEEPSLATE_BRICKS.defaultBlockState();
                        }
                        setBlockSafe(level, toWorld(center, floorY, u, h, v, rightDir, entranceDir), pier, 2, clipBox);
                    }
                }
            }
        }

        // Open ajar iron-bar gate leaves swung inward at u = ±2, v = HALF_D - 1
        for (int side : new int[]{-1, 1}) {
            for (int h = 1; h <= 3; h++) {
                BlockPos gatePos = toWorld(center, floorY, side * 2, h, HALF_D - 1, rightDir, entranceDir);
                setBlockSafe(level, gatePos, Blocks.IRON_BARS.defaultBlockState(), 2, clipBox);
                pendingGateBars.add(gatePos);
            }
        }
    }

    private static void buildHelipad(WorldGenLevel level, BlockPos center, int floorY,
                                     Direction rightDir, Direction entranceDir,
                                     RandomSource random, @Nullable BoundingBox clipBox) {
        for (int u = -12; u <= 12; u++) {
            for (int v = -12; v <= 12; v++) {
                double r = Math.sqrt(u * u + v * v);
                if (r > 10.9D) {
                    continue;
                }

                BlockPos basePos = toWorld(center, floorY, u, 0, v, rightDir, entranceDir);
                BlockPos padPos = toWorld(center, floorY, u, 1, v, rightDir, entranceDir);

                if (r <= 9.6D) {
                    // Solid mossy stone base under the pad so puddles are contained cleanly
                    setBlockSafe(level, basePos, Blocks.MOSSY_STONE_BRICKS.defaultBlockState(), 2, clipBox);

                    // 2 recessed corner water puddles matching reference image
                    boolean isLeftPuddle = (u == -5 || u == -4) && (v == 4 || v == 5);
                    boolean isRightPuddle = (u == 4 || u == 5) && (v == 4 || v == 5);
                    if (isLeftPuddle || isRightPuddle) {
                        setBlockSafe(level, padPos, Blocks.WATER.defaultBlockState(), 2, clipBox);
                        continue;
                    }

                    BlockState padBlock = pickHelipadSurface(u, v, r, random);
                    setBlockSafe(level, padPos, padBlock, 2, clipBox);
                } else {
                    // Outer stepped lip: stairs facing toward the center on cardinal fronts, slabs elsewhere
                    setBlockSafe(level, basePos, pickWallBase(random), 2, clipBox);
                    BlockState rimState;
                    if (Math.abs(u) <= 4 && Math.abs(v) >= 9) {
                        Direction stairFacing = (v > 0) ? entranceDir.getOpposite() : entranceDir;
                        rimState = (random.nextFloat() < 0.25F ? Blocks.MOSSY_STONE_BRICK_STAIRS : Blocks.STONE_BRICK_STAIRS)
                                .defaultBlockState().setValue(StairBlock.FACING, stairFacing);
                    } else if (Math.abs(v) <= 4 && Math.abs(u) >= 9) {
                        Direction stairFacing = (u > 0) ? rightDir.getOpposite() : rightDir;
                        rimState = (random.nextFloat() < 0.25F ? Blocks.MOSSY_STONE_BRICK_STAIRS : Blocks.STONE_BRICK_STAIRS)
                                .defaultBlockState().setValue(StairBlock.FACING, stairFacing);
                    } else {
                        rimState = (random.nextFloat() < 0.30F ? Blocks.MOSSY_STONE_BRICK_SLAB : Blocks.STONE_BRICK_SLAB)
                                .defaultBlockState();
                    }
                    setBlockSafe(level, padPos, rimState, 2, clipBox);
                }
            }
        }
    }

    private static BlockState pickHelipadSurface(int u, int v, double r, RandomSource random) {
        // Bold weathered white "H" centered on the helipad
        boolean inLeftLeg = (u == -3 || u == -2) && v >= -4 && v <= 4;
        boolean inRightLeg = (u == 2 || u == 3) && v >= -4 && v <= 4;
        boolean inCrossbar = u >= -1 && u <= 1 && (v == -1 || v == 0);
        if (inLeftLeg || inRightLeg || inCrossbar) {
            float wear = random.nextFloat();
            if ((u == -3 && v == -4) || (u == 3 && v == 4)) {
                return Blocks.LIGHT_GRAY_CONCRETE.defaultBlockState();
            }
            if (wear < 0.78F) return Blocks.WHITE_CONCRETE.defaultBlockState();
            if (wear < 0.92F) return Blocks.LIGHT_GRAY_CONCRETE.defaultBlockState();
            return Blocks.ANDESITE.defaultBlockState();
        }

        // Broken yellow perimeter markings ring
        if (r >= 6.2D && r <= 7.4D) {
            double angle = Math.atan2(v, u);
            double wave = Math.sin(angle * 8.0D);
            if (wave > -0.25D) {
                float wear = random.nextFloat();
                if (wear < 0.68F) return Blocks.YELLOW_CONCRETE.defaultBlockState();
                if (wear < 0.88F) return Blocks.YELLOW_TERRACOTTA.defaultBlockState();
                return Blocks.CRACKED_STONE_BRICKS.defaultBlockState();
            }
        }

        // Weathered stone-brick / andesite concrete pad
        float f = random.nextFloat();
        if (f < 0.34F) return Blocks.STONE_BRICKS.defaultBlockState();
        if (f < 0.56F) return Blocks.ANDESITE.defaultBlockState();
        if (f < 0.74F) return Blocks.POLISHED_ANDESITE.defaultBlockState();
        if (f < 0.88F) return Blocks.CRACKED_STONE_BRICKS.defaultBlockState();
        return Blocks.MOSSY_STONE_BRICKS.defaultBlockState();
    }

    private static void buildBreachRubble(WorldGenLevel level, BlockPos center, int floorY,
                                          Direction rightDir, Direction entranceDir,
                                          RandomSource random, @Nullable BoundingBox clipBox) {
        // Left breach rubble spilling inward (+u from -HALF_W)
        for (int v = -7; v <= -1; v++) {
            for (int depth = 0; depth <= 3; depth++) {
                int u = -HALF_W + depth;
                float chance = 0.85F - depth * 0.24F;
                if (random.nextFloat() < chance) {
                    BlockPos p = toWorld(center, floorY, u, 1, v, rightDir, entranceDir);
                    setBlockSafe(level, p, pickRubbleBlock(random), 2, clipBox);
                    if (depth == 0 && random.nextFloat() < 0.55F) {
                        setBlockSafe(level, p.above(), pickRubbleBlock(random), 2, clipBox);
                    }
                }
            }
        }
        // Right breach rubble spilling inward (-u from HALF_W)
        for (int v = -4; v <= 3; v++) {
            for (int depth = 0; depth <= 3; depth++) {
                int u = HALF_W - depth;
                if (isInVehicleFootprint(u, v)) continue;
                float chance = 0.82F - depth * 0.24F;
                if (random.nextFloat() < chance) {
                    BlockPos p = toWorld(center, floorY, u, 1, v, rightDir, entranceDir);
                    setBlockSafe(level, p, pickRubbleBlock(random), 2, clipBox);
                    if (depth == 0 && random.nextFloat() < 0.5F) {
                        setBlockSafe(level, p.above(), pickRubbleBlock(random), 2, clipBox);
                    }
                }
            }
        }
    }

    private static BlockState pickRubbleBlock(RandomSource random) {
        float r = random.nextFloat();
        if (r < 0.28F) return Blocks.COBBLESTONE.defaultBlockState();
        if (r < 0.52F) return Blocks.MOSSY_COBBLESTONE.defaultBlockState();
        if (r < 0.72F) return Blocks.STONE_BRICK_SLAB.defaultBlockState();
        if (r < 0.86F) return Blocks.MOSSY_STONE_BRICK_SLAB.defaultBlockState();
        return persistentJungleLeaves();
    }

    private static void buildWallOvergrowth(WorldGenLevel level, BlockPos center, int floorY,
                                            Direction rightDir, Direction entranceDir,
                                            RandomSource random, @Nullable BoundingBox clipBox) {
        for (int u = -HALF_W; u <= HALF_W; u++) {
            for (int v = -HALF_D; v <= HALF_D; v++) {
                if (!isInsideInterior(u, v) || isInGatehouseZone(u, v) || isInPropFootprint(u, v)) {
                    continue;
                }
                Direction dirToWall = findAdjacentIntactWall(u, v);
                if (dirToWall == null) {
                    continue;
                }

                // Occasional persistent jungle leaf drape overhanging the top of the wall
                if (random.nextFloat() < 0.14F) {
                    int drapeLen = 1 + random.nextInt(3);
                    for (int h = 5; h >= Math.max(2, 6 - drapeLen); h--) {
                        BlockPos lp = toWorld(center, floorY, u, h, v, rightDir, entranceDir);
                        setBlockSafe(level, lp, persistentJungleLeaves(), 2, clipBox);
                    }
                } else if (random.nextFloat() < 0.26F) {
                    // Hanging vines properly attached to the adjacent solid wall face
                    Direction worldWallDir = localToWorldDir(dirToWall, rightDir, entranceDir);
                    BooleanProperty vineProp = VineBlock.getPropertyForFace(worldWallDir);
                    BlockState vineState = Blocks.VINE.defaultBlockState().setValue(vineProp, true);
                    int startH = 4 + (random.nextBoolean() ? 0 : -1);
                    int endH = 1 + random.nextInt(2);
                    for (int h = startH; h >= endH; h--) {
                        BlockPos vp = toWorld(center, floorY, u, h, v, rightDir, entranceDir);
                        if (clipBox == null || clipBox.isInside(vp)) {
                            if (level.getBlockState(vp).isAir()) {
                                setBlockSafe(level, vp, vineState, 2, clipBox);
                            }
                        }
                    }
                }
            }
        }
    }

    @Nullable
    private static Direction findAdjacentIntactWall(int u, int v) {
        if (isWall(u + 1, v) && !isInBreach(u + 1, v)) return Direction.EAST;
        if (isWall(u - 1, v) && !isInBreach(u - 1, v)) return Direction.WEST;
        if (isWall(u, v + 1) && !isInBreach(u, v + 1) && !isInGatehouseZone(u, v + 1)) return Direction.SOUTH;
        if (isWall(u, v - 1) && !isInBreach(u, v - 1)) return Direction.NORTH;
        return null;
    }

    private static Direction localToWorldDir(Direction local, Direction rightDir, Direction entranceDir) {
        return switch (local) {
            case EAST -> rightDir;
            case WEST -> rightDir.getOpposite();
            case SOUTH -> entranceDir;
            case NORTH -> entranceDir.getOpposite();
            default -> local;
        };
    }

    private static void buildWatchtower(WorldGenLevel level, BlockPos center, int floorY,
                                        int cu, int cv, Direction rightDir, Direction entranceDir,
                                        RandomSource random, @Nullable BoundingBox clipBox) {
        // 5x5 mossy stone-brick shaft (h = 0..10)
        for (int du = -2; du <= 2; du++) {
            for (int dv = -2; dv <= 2; dv++) {
                boolean outer = Math.abs(du) == 2 || Math.abs(dv) == 2;
                boolean corner = Math.abs(du) == 2 && Math.abs(dv) == 2;
                setBlockSafe(level, toWorld(center, floorY, cu + du, 0, cv + dv, rightDir, entranceDir),
                        Blocks.DEEPSLATE_BRICKS.defaultBlockState(), 2, clipBox);

                for (int h = 1; h <= 10; h++) {
                    BlockPos p = toWorld(center, floorY, cu + du, h, cv + dv, rightDir, entranceDir);
                    if (!outer) {
                        setBlockSafe(level, p, Blocks.AIR.defaultBlockState(), 2, clipBox);
                        continue;
                    }
                    // Small arrow-slit iron bar windows on mid shaft facing the arena
                    if ((h == 7 || h == 8) && !corner && (du == 0 || dv == 0)) {
                        setBlockSafe(level, p, Blocks.IRON_BARS.defaultBlockState(), 2, clipBox);
                    } else if (h == 1) {
                        setBlockSafe(level, p, pickWallBase(random), 2, clipBox);
                    } else {
                        setBlockSafe(level, p, pickWallStone(cu + du, cv + dv, h, random), 2, clipBox);
                    }
                }
            }
        }

        // Overhanging 7x7 observation deck (h = 11), railing (h = 12), support walls (h = 12..14), weathered roof (h = 15)
        for (int du = -3; du <= 3; du++) {
            for (int dv = -3; dv <= 3; dv++) {
                boolean deckEdge = Math.abs(du) == 3 || Math.abs(dv) == 3;
                boolean deckCorner = Math.abs(du) == 3 && Math.abs(dv) == 3;

                // Deck floor
                BlockState deckBlock = deckEdge
                        ? (random.nextFloat() < 0.35F ? Blocks.MOSSY_STONE_BRICKS.defaultBlockState() : Blocks.STONE_BRICKS.defaultBlockState())
                        : (random.nextFloat() < 0.5F ? Blocks.SPRUCE_PLANKS.defaultBlockState() : Blocks.STONE_BRICKS.defaultBlockState());
                setBlockSafe(level, toWorld(center, floorY, cu + du, 11, cv + dv, rightDir, entranceDir), deckBlock, 2, clipBox);

                // Support posts at corners & railings along edges
                if (deckCorner) {
                    for (int h = 12; h <= 14; h++) {
                        setBlockSafe(level, toWorld(center, floorY, cu + du, h, cv + dv, rightDir, entranceDir),
                                Blocks.STONE_BRICK_WALL.defaultBlockState(), 2, clipBox);
                    }
                } else if (deckEdge) {
                    setBlockSafe(level, toWorld(center, floorY, cu + du, 12, cv + dv, rightDir, entranceDir),
                            Blocks.OAK_FENCE.defaultBlockState(), 2, clipBox);
                }

                // Weathered mossy roof overhang
                BlockState roofBlock;
                if (random.nextFloat() < 0.22F) {
                    roofBlock = Blocks.MOSS_BLOCK.defaultBlockState();
                } else if (deckEdge) {
                    roofBlock = random.nextFloat() < 0.35F
                            ? Blocks.MOSSY_STONE_BRICK_SLAB.defaultBlockState()
                            : Blocks.STONE_BRICK_SLAB.defaultBlockState();
                } else {
                    roofBlock = random.nextFloat() < 0.4F
                            ? Blocks.MOSSY_STONE_BRICKS.defaultBlockState()
                            : Blocks.STONE_BRICKS.defaultBlockState();
                }
                setBlockSafe(level, toWorld(center, floorY, cu + du, 15, cv + dv, rightDir, entranceDir), roofBlock, 2, clipBox);

                // Occasional persistent jungle leaves draping off the roof edge
                if (deckEdge && random.nextFloat() < 0.25F) {
                    setBlockSafe(level, toWorld(center, floorY, cu + du, 14, cv + dv, rightDir, entranceDir),
                            persistentJungleLeaves(), 2, clipBox);
                }
            }
        }

        // Warm hanging lanterns beneath the front-facing deck corners (facing into the arena)
        for (int s : new int[]{-3, 3}) {
            BlockPos lanternPos = toWorld(center, floorY, cu + s, 10, cv + 3, rightDir, entranceDir);
            setBlockSafe(level, lanternPos, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true), 2, clipBox);
        }
        // Central roof finial lantern inside the lookout platform
        setBlockSafe(level, toWorld(center, floorY, cu, 14, cv, rightDir, entranceDir),
                Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true), 2, clipBox);
    }

    private static void buildCornerLanternPost(WorldGenLevel level, BlockPos center, int floorY,
                                               int u, int v, Direction rightDir, Direction entranceDir,
                                               @Nullable BoundingBox clipBox) {
        BlockPos p1 = toWorld(center, floorY, u, 1, v, rightDir, entranceDir);
        BlockPos p2 = toWorld(center, floorY, u, 2, v, rightDir, entranceDir);
        BlockPos p3 = toWorld(center, floorY, u, 3, v, rightDir, entranceDir);
        setBlockSafe(level, p1, Blocks.STONE_BRICK_WALL.defaultBlockState(), 2, clipBox);
        setBlockSafe(level, p2, Blocks.IRON_BARS.defaultBlockState(), 2, clipBox);
        setBlockSafe(level, p3, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, false), 2, clipBox);
    }

    private static void scatterCourtyardVegetation(WorldGenLevel level, BlockPos center, int floorY,
                                                   Direction rightDir, Direction entranceDir,
                                                   RandomSource random, @Nullable BoundingBox clipBox) {
        for (int u = -HALF_W + 1; u <= HALF_W - 1; u++) {
            for (int v = -HALF_D + 1; v <= HALF_D - 1; v++) {
                if (!isInsideInterior(u, v)) continue;
                double r = Math.sqrt(u * u + v * v);
                if (r <= 11.4D || isInEntryPath(u, v) || isInPropFootprint(u, v)) {
                    continue;
                }
                BlockPos floorPos = toWorld(center, floorY, u, 0, v, rightDir, entranceDir);
                BlockPos abovePos = floorPos.above();
                if (clipBox != null && !clipBox.isInside(abovePos)) {
                    continue;
                }
                if (!level.getBlockState(abovePos).isAir()) {
                    continue;
                }
                BlockState ground = level.getBlockState(floorPos);
                if (!ground.is(Blocks.GRASS_BLOCK) && !ground.is(Blocks.MOSS_BLOCK) && !ground.is(Blocks.COARSE_DIRT)) {
                    continue;
                }
                float roll = random.nextFloat();
                if (roll < 0.14F) {
                    setBlockSafe(level, abovePos, Blocks.GRASS.defaultBlockState(), 2, clipBox);
                } else if (roll < 0.21F) {
                    setBlockSafe(level, abovePos, Blocks.FERN.defaultBlockState(), 2, clipBox);
                } else if (roll < 0.26F && ground.is(Blocks.MOSS_BLOCK)) {
                    setBlockSafe(level, abovePos, Blocks.MOSS_CARPET.defaultBlockState(), 2, clipBox);
                }
            }
        }
    }

    private static void placeMilitaryProp(WorldGenLevel level, BlockPos center, int floorY,
                                          int u, int v, Block propBlock, Direction facing,
                                          Direction rightDir, Direction entranceDir,
                                          @Nullable BoundingBox clipBox) {
        // Level a flat dirt/grass/coarse-dirt pad and clear stray vegetation around the prop footprint
        for (int du = -2; du <= 2; du++) {
            for (int dv = -2; dv <= 2; dv++) {
                BlockPos pad = toWorld(center, floorY, u + du, 0, v + dv, rightDir, entranceDir);
                BlockState ground = (Math.abs(du) + Math.abs(dv)) % 3 == 0
                        ? Blocks.COARSE_DIRT.defaultBlockState()
                        : Blocks.GRASS_BLOCK.defaultBlockState();
                setBlockSafe(level, pad, ground, 2, clipBox);
                setBlockSafe(level, pad.above(), Blocks.AIR.defaultBlockState(), 2, clipBox);
            }
        }

        BlockPos anchor = toWorld(center, floorY, u, 1, v, rightDir, entranceDir);
        BlockState state = propBlock.defaultBlockState().setValue(BonePropBlock.FACING, facing);
        setBlockSafe(level, anchor, state, clipBox == null ? 3 : 2, clipBox);
    }

    private static BlockState computeConnectedIronBars(WorldGenLevel level, BlockPos pos, @Nullable BoundingBox clipBox) {
        BlockState state = Blocks.IRON_BARS.defaultBlockState();
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            BlockPos neighborPos = pos.relative(dir);
            if (clipBox != null && !clipBox.isInside(neighborPos)) {
                continue;
            }
            BlockState neighbor = level.getBlockState(neighborPos);
            boolean connect = neighbor.is(Blocks.IRON_BARS)
                    || neighbor.is(Blocks.DEEPSLATE_BRICKS)
                    || neighbor.is(Blocks.POLISHED_DEEPSLATE)
                    || neighbor.is(Blocks.CHISELED_STONE_BRICKS)
                    || neighbor.is(Blocks.STONE_BRICKS)
                    || neighbor.is(Blocks.MOSSY_STONE_BRICKS)
                    || neighbor.isFaceSturdy(level, neighborPos, dir.getOpposite());
            state = switch (dir) {
                case NORTH -> state.setValue(IronBarsBlock.NORTH, connect);
                case SOUTH -> state.setValue(IronBarsBlock.SOUTH, connect);
                case EAST -> state.setValue(IronBarsBlock.EAST, connect);
                case WEST -> state.setValue(IronBarsBlock.WEST, connect);
                default -> state;
            };
        }
        return state;
    }

    private static BlockState pickCourtyardFloor(int u, int v, RandomSource random) {
        if (isInEntryPath(u, v)) {
            float r = random.nextFloat();
            if (r < 0.34F) return Blocks.GRAVEL.defaultBlockState();
            if (r < 0.58F) return Blocks.COBBLESTONE.defaultBlockState();
            if (r < 0.78F) return Blocks.ANDESITE.defaultBlockState();
            if (r < 0.90F) return Blocks.COARSE_DIRT.defaultBlockState();
            return Blocks.CRACKED_STONE_BRICKS.defaultBlockState();
        }

        // Smooth deterministic wave patches for natural abandoned courtyard look
        double patchA = Math.sin(u * 0.28D + 0.7D) * Math.cos(v * 0.26D - 0.3D);
        double patchB = Math.sin((u + v) * 0.19D) * 0.6D + Math.cos((u - v) * 0.23D) * 0.4D;
        float r = random.nextFloat();

        if (patchA > 0.32D) {
            if (r < 0.45F) return Blocks.COARSE_DIRT.defaultBlockState();
            if (r < 0.75F) return Blocks.ROOTED_DIRT.defaultBlockState();
            return Blocks.GRAVEL.defaultBlockState();
        }
        if (patchB > 0.42D) {
            if (r < 0.38F) return Blocks.ANDESITE.defaultBlockState();
            if (r < 0.68F) return Blocks.CRACKED_STONE_BRICKS.defaultBlockState();
            if (r < 0.88F) return Blocks.MOSSY_COBBLESTONE.defaultBlockState();
            return Blocks.GRAVEL.defaultBlockState();
        }
        if (r < 0.54F) return Blocks.GRASS_BLOCK.defaultBlockState();
        if (r < 0.80F) return Blocks.MOSS_BLOCK.defaultBlockState();
        return Blocks.COARSE_DIRT.defaultBlockState();
    }

    private static BlockState pickWallBase(RandomSource random) {
        float r = random.nextFloat();
        if (r < 0.48F) return Blocks.DEEPSLATE_BRICKS.defaultBlockState();
        if (r < 0.78F) return Blocks.CRACKED_DEEPSLATE_BRICKS.defaultBlockState();
        return Blocks.MOSSY_STONE_BRICKS.defaultBlockState();
    }

    private static BlockState pickWallStone(int u, int v, int h, RandomSource random) {
        float r = random.nextFloat();
        float mossBias = Mth.clamp(0.32F - (h * 0.04F), 0.10F, 0.32F);
        if (r < mossBias) return Blocks.MOSSY_STONE_BRICKS.defaultBlockState();
        if (r < 0.60F) return Blocks.STONE_BRICKS.defaultBlockState();
        if (r < 0.82F) return Blocks.CRACKED_STONE_BRICKS.defaultBlockState();
        return Blocks.TUFF.defaultBlockState();
    }

    private static BlockState pickBreachCap(RandomSource random) {
        float r = random.nextFloat();
        if (r < 0.45F) return Blocks.MOSSY_COBBLESTONE.defaultBlockState();
        if (r < 0.78F) return Blocks.COBBLESTONE.defaultBlockState();
        return Blocks.CRACKED_STONE_BRICKS.defaultBlockState();
    }

    private static BlockState pickWaxedCopperCoping(int u, int v, RandomSource random) {
        double wave = Math.sin(u * 0.25D + v * 0.22D);
        float r = random.nextFloat();
        if (wave > 0.35D || r < 0.25F) return Blocks.WAXED_OXIDIZED_CUT_COPPER.defaultBlockState();
        if (wave > 0.0D || r < 0.55F) return Blocks.WAXED_WEATHERED_CUT_COPPER.defaultBlockState();
        if (r < 0.84F) return Blocks.WAXED_EXPOSED_CUT_COPPER.defaultBlockState();
        return Blocks.WAXED_CUT_COPPER.defaultBlockState();
    }

    private static BlockState persistentJungleLeaves() {
        return Blocks.JUNGLE_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
    }
}
