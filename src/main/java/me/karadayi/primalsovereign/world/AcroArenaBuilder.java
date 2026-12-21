package me.karadayi.primalsovereign.world;

import me.karadayi.primalsovereign.block.BonePropBlock;
import me.karadayi.primalsovereign.entity.AcrocanthosaurusEntity;
import me.karadayi.primalsovereign.registry.ModBlocks;
import me.karadayi.primalsovereign.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

/**
 * Procedural builder for the Acrocanthosaurus boss arena ("Cráter del Soberano"):
 * a 52x52 prehistoric bone-graveyard amphitheater with organic terrain, rocky perimeter cliffs,
 * 4 tactical pillars for cover/charge-stun, bone props, campfires, and a sleeping boss in the center.
 */
public final class AcroArenaBuilder {
    public static final int ARENA_RADIUS = 38;
    private static final int OUTER_WALL_RADIUS = 40;
    private static final int CLEAR_HEIGHT = 28;

    private AcroArenaBuilder() {
    }

    /**
     * Generates the boss arena centered at {@code center} with the entrance facing {@code entranceDir}.
     *
     * @param level       target server level
     * @param center      floor-level center position (the boss stands on center, floor blocks at center.y - 1)
     * @param entranceDir horizontal direction from center toward the open entrance
     * @param spawnBoss   whether to spawn a sleeping {@link AcrocanthosaurusEntity} in the center
     */
    public static void buildArena(ServerLevel level, BlockPos center, Direction entranceDir, boolean spawnBoss) {
        buildArenaInternal(level, center, entranceDir, null, spawnBoss);
    }

    /**
     * Native chunk-level worldgen builder called from {@link AcroArenaStructurePiece#postProcess}.
     * Places only blocks (and the sleeping boss) that fall inside {@code clipBox} so the entire 76x76
     * arena exists seamlessly from the moment chunks generate with zero pop-in.
     */
    public static void buildArenaInChunk(WorldGenLevel level, BlockPos center, Direction entranceDir,
                                         BoundingBox clipBox, boolean spawnBoss) {
        buildArenaInternal(level, center, entranceDir, clipBox, spawnBoss);
    }

    private static void setBlockSafe(WorldGenLevel level, BlockPos pos, BlockState state, int flags,
                                     @Nullable BoundingBox clipBox) {
        if (clipBox == null || clipBox.isInside(pos)) {
            level.setBlock(pos, state, flags);
        }
    }

    private static boolean isAirSafe(WorldGenLevel level, BlockPos pos, @Nullable BoundingBox clipBox) {
        return (clipBox == null || clipBox.isInside(pos)) && level.getBlockState(pos).isAir();
    }

    private static void buildArenaInternal(WorldGenLevel level, BlockPos center, Direction entranceDir,
                                           @Nullable BoundingBox clipBox, boolean spawnBoss) {
        RandomSource random = RandomSource.create(center.asLong() ^ 0x5A17E3B9L);
        double entranceAngle = Math.atan2(entranceDir.getStepZ(), entranceDir.getStepX());

        int floorY = center.getY() - 1;

        // 1. Clear air, lay solid foundation, paint organic floor, and raise perimeter cliffs
        for (int dx = -OUTER_WALL_RADIUS; dx <= OUTER_WALL_RADIUS; dx++) {
            for (int dz = -OUTER_WALL_RADIUS; dz <= OUTER_WALL_RADIUS; dz++) {
                double dist = Math.sqrt(dx * dx + dz * dz);
                if (dist > OUTER_WALL_RADIUS + 0.5D) {
                    continue;
                }

                double angle = Math.atan2(dz, dx);
                double angleFromEntrance = Math.abs(wrapRadians(angle - entranceAngle));
                double angleFromBack = Math.abs(wrapRadians(angle - (entranceAngle + Math.PI)));
                boolean inEntranceGap = angleFromEntrance < 0.20D && dist > 28.0D;
                boolean inCaveMouth = angleFromBack < 0.28D && dist > 28.0D;

                int x = center.getX() + dx;
                int z = center.getZ() + dz;

                // Smooth organic radial noise so the crater isn't a rigid circle
                double rimNoise = Math.sin(angle * 5.0D + 0.6D) * 1.2D + Math.cos(angle * 9.0D - 0.4D) * 0.7D;
                double effectiveWallStart = 33.8D + rimNoise;

                // Clear all air/trees/canopies above floor (up to +76 so tall jungle/taiga trees never float!)
                int clearTopY = floorY + CLEAR_HEIGHT;
                if (clipBox == null || (x >= clipBox.minX() && x <= clipBox.maxX() && z >= clipBox.minZ() && z <= clipBox.maxZ())) {
                    int surfaceTop = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
                    clearTopY = Math.min(floorY + 76, Math.max(clearTopY, surfaceTop + 2));
                }
                for (int y = floorY + 1; y <= clearTopY; y++) {
                    setBlockSafe(level, new BlockPos(x, y, z), Blocks.AIR.defaultBlockState(), 2, clipBox);
                }

                // Adaptive deep sub-floor foundation so crater walls never float on slopes
                for (int d = 1; d <= 14; d++) {
                    BlockPos subPos = new BlockPos(x, floorY - d, z);
                    if (d > 3) {
                        if (clipBox != null && !clipBox.isInside(subPos)) {
                            continue;
                        }
                        BlockState existing = level.getBlockState(subPos);
                        if (!existing.isAir() && existing.getFluidState().isEmpty() && existing.isSolidRender(level, subPos)) {
                            break;
                        }
                    }
                    BlockState sub = (d == 1 && dist < effectiveWallStart)
                            ? Blocks.DIRT.defaultBlockState()
                            : (d <= 3 ? Blocks.COBBLED_DEEPSLATE.defaultBlockState() : Blocks.DEEPSLATE.defaultBlockState());
                    setBlockSafe(level, subPos, sub, 2, clipBox);
                }

                // Main floor surface
                BlockPos floorPos = new BlockPos(x, floorY, z);
                if (inEntranceGap) {
                    setBlockSafe(level, floorPos, pickEntranceFloor(random), 2, clipBox);
                } else if (inCaveMouth || dist < effectiveWallStart) {
                    setBlockSafe(level, floorPos, pickArenaFloor(dist, random), 2, clipBox);
                    // Light edge foliage near cliffs (keep central combat zone uncluttered)
                    if (!inCaveMouth && dist > 28.5D && dist < effectiveWallStart - 1.0D && random.nextFloat() < 0.16F) {
                        BlockState deco = random.nextBoolean() ? Blocks.FERN.defaultBlockState() : Blocks.MOSS_CARPET.defaultBlockState();
                        setBlockSafe(level, floorPos.above(), deco, 2, clipBox);
                    }
                } else {
                    // Stepped perimeter rim: flat outer walkway ledge at dist < effectiveWallStart + 2.2,
                    // then towering dark deepslate crater cliffs (8..13 blocks high) like the concept art
                    double backBoost = Math.max(0.0D, -Math.cos(angle - entranceAngle)) * 3.0D;
                    double wallProgress = Mth.clamp((dist - effectiveWallStart) / (OUTER_WALL_RADIUS - effectiveWallStart), 0.0D, 1.0D);
                    int wallHeight;
                    if (wallProgress < 0.34D) {
                        wallHeight = 2;
                    } else {
                        double cliffP = (wallProgress - 0.34D) / 0.66D;
                        double arch = Math.sin(cliffP * Math.PI * 0.85D);
                        wallHeight = Mth.clamp(
                                (int) Math.round(5.0D + arch * (5.5D + backBoost) + (random.nextFloat() * 1.4D)),
                                5, 13
                        );
                    }

                    // Entrance flanking cliffs stay prominent right beside the gap
                    if (angleFromEntrance >= 0.20D && angleFromEntrance < 0.36D) {
                        wallHeight = Math.max(wallHeight, 7 + random.nextInt(3));
                    }

                    setBlockSafe(level, floorPos, Blocks.COBBLED_DEEPSLATE.defaultBlockState(), 2, clipBox);
                    BlockState capState = null;
                    for (int h = 1; h <= wallHeight; h++) {
                        BlockPos wallPos = new BlockPos(x, floorY + h, z);
                        BlockState rock;
                        if (h == wallHeight) {
                            rock = wallHeight == 2
                                    ? (random.nextFloat() < 0.55F ? Blocks.COARSE_DIRT.defaultBlockState() : Blocks.DEEPSLATE_BRICKS.defaultBlockState())
                                    : pickWallCap(random);
                            capState = rock;
                        } else if (h <= 4) {
                            rock = random.nextFloat() < 0.65F
                                    ? Blocks.COBBLED_DEEPSLATE.defaultBlockState()
                                    : Blocks.DEEPSLATE.defaultBlockState();
                        } else {
                            rock = pickMidWallRock(random);
                        }
                        setBlockSafe(level, wallPos, rock, 2, clipBox);
                    }
                    // Occasional fern/dead bush on cliff tops
                    if (random.nextFloat() < 0.14F && capState != null
                            && (capState.is(Blocks.MOSS_BLOCK) || capState.is(Blocks.GRASS_BLOCK))) {
                        setBlockSafe(level, new BlockPos(x, floorY + wallHeight + 1, z), Blocks.FERN.defaultBlockState(), 2, clipBox);
                    }
                }
            }
        }

        // 2. Build 4 weathered basalt/wood ruin pillars at r = 23.5 (wide open center for charges & Boss vs Boss)
        for (int i = 0; i < 4; i++) {
            double pillarAngle = entranceAngle + (Math.PI * 0.25D) + (i * Math.PI * 0.5D);
            int px = center.getX() + (int) Math.round(Math.cos(pillarAngle) * 23.5D);
            int pz = center.getZ() + (int) Math.round(Math.sin(pillarAngle) * 23.5D);
            buildRockPillar(level, new BlockPos(px, floorY + 1, pz), random, clipBox);
        }

        // 2b. Build monumental curving fossil ribcage arches out of BONE_BLOCK on the outer perimeter
        buildGiantFossilArch(level, center, floorY, entranceAngle + Math.PI * 0.78D, 28.0D, clipBox);
        buildGiantFossilArch(level, center, floorY, entranceAngle - Math.PI * 0.72D, 28.0D, clipBox);
        buildGiantFossilArch(level, center, floorY, entranceAngle + Math.PI * 0.36D, 28.5D, clipBox);

        // 3. Place visible iron-barred brazier cages safely along the outer perimeter ledge
        for (int i = 0; i < 8; i++) {
            double fireAngle = entranceAngle + 0.36D + (i * ((Math.PI * 2.0D - 0.72D) / 7.0D));
            int fx = center.getX() + (int) Math.round(Math.cos(fireAngle) * 32.5D);
            int fz = center.getZ() + (int) Math.round(Math.sin(fireAngle) * 32.5D);
            placeCampfireAlcove(level, new BlockPos(fx, floorY + 1, fz), clipBox);
        }
        for (int side : new int[]{-1, 1}) {
            double bAngle = entranceAngle + side * 0.19D;
            int bx = center.getX() + (int) Math.round(Math.cos(bAngle) * 33.5D);
            int bz = center.getZ() + (int) Math.round(Math.sin(bAngle) * 33.5D);
            placeCampfireAlcove(level, new BlockPos(bx, floorY + 1, bz), clipBox);
        }

        // 4. Add fallen ancient logs along outer edges
        for (int side : new int[]{-1, 1}) {
            double logAngle = entranceAngle + Math.PI + side * 0.55D;
            int lx = center.getX() + (int) Math.round(Math.cos(logAngle) * 28.5D);
            int lz = center.getZ() + (int) Math.round(Math.sin(logAngle) * 28.5D);
            Direction.Axis axis = Math.abs(Math.cos(logAngle)) > 0.5D ? Direction.Axis.Z : Direction.Axis.X;
            for (int k = -1; k <= 2; k++) {
                BlockPos logPos = axis == Direction.Axis.X
                        ? new BlockPos(lx + k, floorY + 1, lz)
                        : new BlockPos(lx, floorY + 1, lz + k);
                if (isAirSafe(level, logPos, clipBox)) {
                    setBlockSafe(level, logPos, Blocks.DARK_OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, axis), 2, clipBox);
                }
            }
        }

        // 5. Place Primal Sovereign bone props (prey graveyard narrative around outer ring)
        Direction backDir = entranceDir.getOpposite();
        Direction sideDir = backDir.getClockWise();
        for (int s : new int[]{-1, 1}) {
            BlockPos skullPos = center.relative(backDir, 27).relative(sideDir, s * 11);
            placeBoneProp(level, skullPos, ModBlocks.CRANEO_TRICERATOPS.get(), directionToward(skullPos.getX(), skullPos.getZ(), center.getX(), center.getZ()), clipBox);
        }
        double sideSkullAngle = entranceAngle + Math.PI * 0.55D;
        int sx = center.getX() + (int) Math.round(Math.cos(sideSkullAngle) * 27.5D);
        int sz = center.getZ() + (int) Math.round(Math.sin(sideSkullAngle) * 27.5D);
        placeBoneProp(level, new BlockPos(sx, floorY + 1, sz), ModBlocks.CRANEO_TRICERATOPS.get(), directionToward(sx, sz, center.getX(), center.getZ()), clipBox);

        double[] ribOffsets = {0.58D, -0.58D, Math.PI * 0.72D, -Math.PI * 0.72D};
        for (double off : ribOffsets) {
            double a = entranceAngle + off;
            int rx = center.getX() + (int) Math.round(Math.cos(a) * 29.0D);
            int rz = center.getZ() + (int) Math.round(Math.sin(a) * 29.0D);
            placeBoneProp(level, new BlockPos(rx, floorY + 1, rz), ModBlocks.COSTILLAR_GIGANTE.get(), directionToward(rx, rz, center.getX(), center.getZ()), clipBox);
        }

        for (int i = 0; i < 6; i++) {
            double a = entranceAngle + (i * Math.PI / 3.0D) + 0.3D;
            double r = 16.0D + random.nextDouble() * 5.0D;
            int bx = center.getX() + (int) Math.round(Math.cos(a) * r);
            int bz = center.getZ() + (int) Math.round(Math.sin(a) * r);
            Direction dir = Direction.Plane.HORIZONTAL.getRandomDirection(random);
            placeBoneProp(level, new BlockPos(bx, floorY + 1, bz), ModBlocks.HUESOS_SUELTOS.get(), dir, clipBox);
        }
        for (int side : new int[]{-1, 1}) {
            double a = entranceAngle + side * 0.16D;
            int bx = center.getX() + (int) Math.round(Math.cos(a) * 30.0D);
            int bz = center.getZ() + (int) Math.round(Math.sin(a) * 30.0D);
            placeBoneProp(level, new BlockPos(bx, floorY + 1, bz), ModBlocks.HUESOS_SUELTOS.get(), entranceDir, clipBox);
        }

        // 6. Build the protruding sleeping cave / den centered on the far back wall
        BlockPos bossLairPos = buildBossCave(level, center, floorY, backDir, sideDir, entranceDir, random, clipBox);

        // Clear stray mobs when invoked via live /acroarena command
        if (clipBox == null && level instanceof ServerLevel serverLevel) {
            AABB clearBox = new AABB(
                    center.getX() - 56.0D, floorY - 4.0D, center.getZ() - 56.0D,
                    center.getX() + 56.0D, floorY + 22.0D, center.getZ() + 56.0D
            );
            for (Mob mob : serverLevel.getEntitiesOfClass(Mob.class, clearBox, e -> !(e instanceof AcrocanthosaurusEntity))) {
                mob.discard();
            }
        }

        // 7. Spawn the sleeping Acrocanthosaurus inside its cave (only once, in the chunk containing bossLairPos!)
        if (spawnBoss && (clipBox == null || clipBox.isInside(bossLairPos))) {
            AcrocanthosaurusEntity boss = ModEntities.ACROCANTHOSAURUS.get().create(level.getLevel());
            if (boss != null) {
                float yaw = entranceDir.toYRot();
                boss.moveTo(bossLairPos.getX() + 0.5D, bossLairPos.getY(), bossLairPos.getZ() + 0.5D, yaw, 0.0F);
                boss.setYRot(yaw);
                boss.yRotO = yaw;
                boss.yBodyRot = yaw;
                boss.yBodyRotO = yaw;
                boss.yHeadRot = yaw;
                boss.yHeadRotO = yaw;
                boss.setSleeping(true);
                boss.setPersistenceRequired();
                level.addFreshEntityWithPassengers(boss);
            }
        }
    }

    private static BlockPos buildBossCave(WorldGenLevel level, BlockPos center, int floorY,
                                          Direction backDir, Direction sideDir, Direction entranceDir,
                                          RandomSource random, @Nullable BoundingBox clipBox) {
        final int mouthStart = 31;
        final int innerBackEnd = 47;
        final int outerBackEnd = 51;
        final int maxAcross = 12;

        for (int along = mouthStart; along <= outerBackEnd; along++) {
            for (int across = -maxAcross; across <= maxAcross; across++) {
                double noise = Math.sin(along * 0.45D + across * 0.35D) * 0.85D
                        + Math.cos(along * 0.28D - across * 0.52D) * 0.55D;

                double backTaper = along <= 38 ? 0.0D : (along - 38.0D) / (double) (innerBackEnd - 38);
                double innerHalfW = backTaper >= 1.0D ? 0.0D : 7.4D * Math.sqrt(Math.max(0.0D, 1.0D - backTaper * backTaper));

                double outerTaper = along <= 38 ? 0.0D : (along - 38.0D) / (double) (outerBackEnd - 38);
                if (outerTaper >= 1.0D) {
                    continue;
                }
                double outerHalfW = (innerHalfW > 0.0D ? innerHalfW + 3.8D : 6.5D * Math.sqrt(Math.max(0.0D, 1.0D - outerTaper * outerTaper))) + noise * 0.7D;
                if (Math.abs(across) > outerHalfW) {
                    continue;
                }

                double innerNormX = innerHalfW > 0.1D ? Math.abs(across) / innerHalfW : 2.0D;
                double innerCeiling = innerNormX < 1.0D
                        ? (9.5D * Math.sqrt(Math.max(0.0D, 1.0D - innerNormX * innerNormX))
                        * (1.0D - Math.max(0.0D, backTaper - 0.35D) * 0.55D) + noise * 0.5D)
                        : 0.0D;

                double outerNormX = Math.abs(across) / Math.max(1.0D, outerHalfW);
                double outerDome = 13.5D * Math.sqrt(Math.max(0.0D, 1.0D - outerNormX * outerNormX))
                        * Math.sqrt(Math.max(0.0D, 1.0D - outerTaper * outerTaper * 0.85D))
                        + noise * 0.9D;
                int outerTop = Mth.clamp((int) Math.round(outerDome), 2, 15);
                int innerTop = Math.max(0, (int) Math.floor(innerCeiling));

                BlockPos colBase = center.relative(backDir, along).relative(sideDir, across);
                int x = colBase.getX();
                int z = colBase.getZ();

                for (int y = floorY - 3; y < floorY; y++) {
                    BlockState sub = (y == floorY - 1) ? Blocks.DIRT.defaultBlockState() : Blocks.DEEPSLATE.defaultBlockState();
                    setBlockSafe(level, new BlockPos(x, y, z), sub, 2, clipBox);
                }

                BlockPos fPos = new BlockPos(x, floorY, z);
                if (innerTop > 0) {
                    setBlockSafe(level, fPos, pickArenaFloor(3.0D, random), 2, clipBox);
                } else {
                    setBlockSafe(level, fPos, Blocks.COBBLED_DEEPSLATE.defaultBlockState(), 2, clipBox);
                }

                BlockState capState = null;
                int caveClearTop = Math.max(outerTop, CLEAR_HEIGHT);
                if (clipBox == null || (x >= clipBox.minX() && x <= clipBox.maxX() && z >= clipBox.minZ() && z <= clipBox.maxZ())) {
                    int surfaceTop = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
                    caveClearTop = Math.min(76, Math.max(caveClearTop, (surfaceTop - floorY) + 2));
                }
                for (int h = 1; h <= caveClearTop; h++) {
                    BlockPos p = new BlockPos(x, floorY + h, z);
                    if (h <= innerTop) {
                        setBlockSafe(level, p, Blocks.AIR.defaultBlockState(), 2, clipBox);
                    } else if (h <= outerTop) {
                        BlockState rock;
                        if (h == outerTop) {
                            rock = pickWallCap(random);
                            capState = rock;
                        } else if (h <= 3 || (innerTop > 0 && h == innerTop + 1)) {
                            rock = random.nextFloat() < 0.65F
                                    ? Blocks.COBBLED_DEEPSLATE.defaultBlockState()
                                    : Blocks.DEEPSLATE.defaultBlockState();
                        } else {
                            rock = pickMidWallRock(random);
                        }
                        setBlockSafe(level, p, rock, 2, clipBox);
                    } else {
                        setBlockSafe(level, p, Blocks.AIR.defaultBlockState(), 2, clipBox);
                    }
                }

                if (outerTop >= 4 && random.nextFloat() < 0.16F && capState != null
                        && (capState.is(Blocks.MOSS_BLOCK) || capState.is(Blocks.GRASS_BLOCK))) {
                    setBlockSafe(level, new BlockPos(x, floorY + outerTop + 1, z),
                            random.nextBoolean() ? Blocks.FERN.defaultBlockState() : Blocks.MOSS_CARPET.defaultBlockState(), 2, clipBox);
                }

                if (innerTop >= 8 && Math.abs(across) <= 5 && along <= mouthStart + 3 && random.nextFloat() < 0.30F) {
                    setBlockSafe(level, new BlockPos(x, floorY + innerTop, z), Blocks.MOSS_BLOCK.defaultBlockState(), 2, clipBox);
                }
            }
        }

        for (int s : new int[]{-1, 1}) {
            BlockPos bonePos = center.relative(backDir, 35).relative(sideDir, s * 5);
            if (isAirSafe(level, bonePos, clipBox)) {
                placeBoneProp(level, bonePos, ModBlocks.HUESOS_SUELTOS.get(), entranceDir, clipBox);
            }
            BlockPos innerFire = center.relative(backDir, 33).relative(sideDir, s * 6);
            if (isAirSafe(level, innerFire, clipBox)) {
                placeCampfireAlcove(level, innerFire, clipBox);
            }
        }

        return center.relative(backDir, 38);
    }

    private static void buildRockPillar(WorldGenLevel level, BlockPos base, RandomSource random, @Nullable BoundingBox clipBox) {
        int height = 4 + random.nextInt(2);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                boolean corner = Math.abs(dx) == 1 && Math.abs(dz) == 1;
                int colHeight = corner ? Math.max(1, height - 2 - random.nextInt(2)) : height - (dx == 0 && dz == 0 ? 0 : 1);
                for (int y = 0; y < colHeight; y++) {
                    BlockPos p = base.offset(dx, y, dz);
                    BlockState rock;
                    if (y == colHeight - 1) {
                        rock = random.nextFloat() < 0.5F ? Blocks.MOSSY_COBBLESTONE.defaultBlockState() : Blocks.MOSS_BLOCK.defaultBlockState();
                    } else if (y == 0) {
                        rock = Blocks.COBBLED_DEEPSLATE.defaultBlockState();
                    } else {
                        rock = pickMidWallRock(random);
                    }
                    setBlockSafe(level, p, rock, 2, clipBox);
                }
            }
        }
    }

    private static void buildGiantFossilArch(WorldGenLevel level, BlockPos center, int floorY, double angle, double radius,
                                             @Nullable BoundingBox clipBox) {
        double cos = Math.cos(angle);
        double sin = Math.sin(angle);
        double tangX = -sin;
        double tangZ = cos;
        int baseX = center.getX() + (int) Math.round(cos * radius);
        int baseZ = center.getZ() + (int) Math.round(sin * radius);
        BlockState bone = Blocks.BONE_BLOCK.defaultBlockState();

        for (int s = -4; s <= 4; s++) {
            int sx = baseX + (int) Math.round(tangX * s);
            int sz = baseZ + (int) Math.round(tangZ * s);
            setBlockSafe(level, new BlockPos(sx, floorY + 1, sz), bone, 2, clipBox);
        }

        for (int rib = -1; rib <= 1; rib++) {
            int ox = baseX + (int) Math.round(tangX * rib * 3.0D);
            int oz = baseZ + (int) Math.round(tangZ * rib * 3.0D);
            int prevX = Integer.MIN_VALUE;
            int prevY = Integer.MIN_VALUE;
            int prevZ = Integer.MIN_VALUE;
            for (int step = 0; step <= 28; step++) {
                double t = step / 28.0D;
                double arcAngle = t * Math.PI;
                int rx = ox + (int) Math.round(cos * Math.cos(arcAngle) * 3.0D);
                int rz = oz + (int) Math.round(sin * Math.cos(arcAngle) * 3.0D);
                int ry = floorY + (int) Math.round(Math.sin(arcAngle) * 5.8D);
                if (rx != prevX || ry != prevY || rz != prevZ) {
                    if (prevX != Integer.MIN_VALUE && Math.abs(rx - prevX) + Math.abs(ry - prevY) + Math.abs(rz - prevZ) > 1) {
                        setBlockSafe(level, new BlockPos(rx, prevY, rz), bone, 2, clipBox);
                    }
                    setBlockSafe(level, new BlockPos(rx, ry, rz), bone, 2, clipBox);
                    prevX = rx;
                    prevY = ry;
                    prevZ = rz;
                }
            }
        }
    }

    private static void placeCampfireAlcove(WorldGenLevel level, BlockPos pos, @Nullable BoundingBox clipBox) {
        setBlockSafe(level, pos.below(), Blocks.COBBLED_DEEPSLATE.defaultBlockState(), 2, clipBox);
        setBlockSafe(level, pos, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, true), 2, clipBox);
        setBlockSafe(level, pos.above(2), Blocks.COBBLED_DEEPSLATE_SLAB.defaultBlockState(), 2, clipBox);
        for (Direction d : Direction.Plane.HORIZONTAL) {
            BlockPos side = pos.relative(d);
            setBlockSafe(level, side, Blocks.IRON_BARS.defaultBlockState(), 2, clipBox);
            setBlockSafe(level, side.above(), Blocks.IRON_BARS.defaultBlockState(), 2, clipBox);
        }
    }

    private static void placeBoneProp(WorldGenLevel level, BlockPos pos, Block block, Direction facing,
                                      @Nullable BoundingBox clipBox) {
        setBlockSafe(level, pos, block.defaultBlockState().setValue(BonePropBlock.FACING, facing), clipBox == null ? 3 : 2, clipBox);
    }

    private static BlockState pickArenaFloor(double dist, RandomSource random) {
        float r = random.nextFloat();
        if (dist <= 6.5D) {
            // Central sleeping nest
            if (r < 0.45F) return Blocks.COARSE_DIRT.defaultBlockState();
            if (r < 0.72F) return Blocks.PODZOL.defaultBlockState();
            if (r < 0.90F) return Blocks.ROOTED_DIRT.defaultBlockState();
            return Blocks.MOSS_BLOCK.defaultBlockState();
        }
        if (dist <= 18.5D) {
            // Main combat floor (rich mix of grass, moss, dirt & stone for ShockwaveBlockEntity)
            if (r < 0.46F) return Blocks.GRASS_BLOCK.defaultBlockState();
            if (r < 0.68F) return Blocks.COARSE_DIRT.defaultBlockState();
            if (r < 0.82F) return Blocks.MOSS_BLOCK.defaultBlockState();
            if (r < 0.92F) return Blocks.PODZOL.defaultBlockState();
            return Blocks.TUFF.defaultBlockState();
        }
        // Outer rocky floor near cliffs
        if (r < 0.35F) return Blocks.MOSSY_COBBLESTONE.defaultBlockState();
        if (r < 0.65F) return Blocks.COARSE_DIRT.defaultBlockState();
        if (r < 0.85F) return Blocks.TUFF.defaultBlockState();
        return Blocks.MOSS_BLOCK.defaultBlockState();
    }

    private static BlockState pickEntranceFloor(RandomSource random) {
        float r = random.nextFloat();
        if (r < 0.45F) return Blocks.DIRT_PATH.defaultBlockState();
        if (r < 0.75F) return Blocks.COARSE_DIRT.defaultBlockState();
        return Blocks.COBBLESTONE.defaultBlockState();
    }

    private static BlockState pickMidWallRock(RandomSource random) {
        float r = random.nextFloat();
        if (r < 0.35F) return Blocks.STONE.defaultBlockState();
        if (r < 0.62F) return Blocks.TUFF.defaultBlockState();
        if (r < 0.82F) return Blocks.COBBLESTONE.defaultBlockState();
        return Blocks.MOSSY_COBBLESTONE.defaultBlockState();
    }

    private static BlockState pickWallCap(RandomSource random) {
        float r = random.nextFloat();
        if (r < 0.48F) return Blocks.MOSS_BLOCK.defaultBlockState();
        if (r < 0.78F) return Blocks.GRASS_BLOCK.defaultBlockState();
        return Blocks.MOSSY_COBBLESTONE.defaultBlockState();
    }

    private static Direction directionToward(int fromX, int fromZ, int toX, int toZ) {
        int dx = toX - fromX;
        int dz = toZ - fromZ;
        if (Math.abs(dx) >= Math.abs(dz)) {
            return dx >= 0 ? Direction.EAST : Direction.WEST;
        }
        return dz >= 0 ? Direction.SOUTH : Direction.NORTH;
    }

    private static double wrapRadians(double rad) {
        while (rad > Math.PI) rad -= Math.PI * 2.0D;
        while (rad < -Math.PI) rad += Math.PI * 2.0D;
        return rad;
    }
}
