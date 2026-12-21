package me.karadayi.primalsovereign.entity;

import me.karadayi.primalsovereign.Config;
import me.karadayi.primalsovereign.Primalsovereign;
import me.karadayi.primalsovereign.network.ModNetwork;
import me.karadayi.primalsovereign.registry.ModEffects;
import me.karadayi.primalsovereign.registry.ModEntities;
import me.karadayi.primalsovereign.registry.ModSounds;
import mod.azure.azurelib.hitbox.AzHitboxHolder;
import mod.azure.azurelib.hitbox.AzHitboxSet;
import net.minecraft.advancements.Advancement;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.BodyRotationControl;
import net.minecraft.world.entity.ai.control.MoveControl;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Cyclops Utahraptor alpha boss — Phase 1 intelligent tactical combat AI
 * featuring exact MC 1.20.1 ballistic physics ({@code high_pounce} strictly 3–12 blocks,
 * {@code backstep} strictly 1–4 blocks, crisp {@code sidestep} hops), continuous safe-radius
 * walking orbit (never idle-stalls in combat), shoulder-aware steering, flexible
 * {@code Deque<QueuedStep>} action chains for multi-step dodge weaves and counters,
 * sword-hit reactions, right-eye blind spot, adaptive claw-combo cancels, alpha bark
 * frenzy ({@code pack_command}), guard-break hit-confirm, and anti-crit-jump spacing.
 */
public class CyclopsUtahraptorEntity extends Monster implements AzHitboxHolder {
    // Exact Minecraft 1.20.1 float-promoted travel() physics constants
    private static final double MC_AIR_DRAG = (double) 0.91F;
    private static final double MC_GND_DRAG = (double) (0.6F * 0.91F);
    private static final double MC_Y_DRAG = (double) 0.98F;
    private static final double MC_GRAVITY = 0.08D;
    private static final double MC_Y_TERM = MC_GRAVITY * MC_Y_DRAG / (1.0D - MC_Y_DRAG);

    private static final double POUNCE_MIN_BLOCKS = 3.0D;
    private static final double POUNCE_MAX_BLOCKS = 12.0D;
    private static final double BACKSTEP_MIN_BLOCKS = 1.0D;
    private static final double BACKSTEP_MAX_BLOCKS = 4.0D;
    private static final double SIDESTEP_MIN_BLOCKS = 1.8D;
    private static final double SIDESTEP_MAX_BLOCKS = 3.2D;

    private static final double ORBIT_MIN_RADIUS = 5.5D;
    private static final double ORBIT_MAX_RADIUS = 8.5D;

    private static final EntityDataAccessor<String> DATA_ACTION = SynchedEntityData
            .defineId(CyclopsUtahraptorEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Integer> DATA_ACTION_SEQ = SynchedEntityData
            .defineId(CyclopsUtahraptorEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_THREATENING = SynchedEntityData
            .defineId(CyclopsUtahraptorEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_SPRINTING = SynchedEntityData
            .defineId(CyclopsUtahraptorEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_PHASE2 = SynchedEntityData
            .defineId(CyclopsUtahraptorEntity.class, EntityDataSerializers.BOOLEAN);

    private static final AzHitboxSet HITBOXES = AzHitboxSet.builder()
            .add("body")
            .add("torso")
            .add("head", h -> h.damageMultiplier(1.25F).tag("head"))
            .add("tail_1", h -> h.damageMultiplier(0.90F).tag("tail"))
            .add("tail_2", h -> h.damageMultiplier(0.85F).tag("tail"))
            .add("tail_3", h -> h.damageMultiplier(0.80F).tag("tail"))
            .add("thigh_right")
            .add("thigh_left")
            .keepEntityBox(false)
            .build();

    private enum MoveMode {
        STALK_WALK,
        FLANK_RUN,
        CHASE_RUN
    }

    private record QueuedStep(
            String action,
            int durationTicks,
            int cancelTick,
            double minDist,
            double maxDist,
            double stepBlocks,
            boolean requireGround,
            boolean requireInFront
    ) {
        static QueuedStep sidestep(boolean left, double blocks) {
            return new QueuedStep(left ? "sidestep_left" : "sidestep_right", 13, 11, 0.0D, 24.0D, blocks, true, false);
        }

        static QueuedStep backstep(double blocks) {
            return new QueuedStep("backstep", 17, 14, 0.0D, 24.0D, blocks, true, false);
        }

        static QueuedStep clawCombo() {
            return new QueuedStep("claw_combo", 51, 51, 0.0D, 5.4D, 0.0D, false, true);
        }

        static QueuedStep biteLunge() {
            return new QueuedStep("bite_lunge", 29, 24, 0.0D, 6.4D, 0.0D, false, true);
        }

        static QueuedStep sickleKick() {
            return new QueuedStep("sickle_kick", 23, 20, 0.0D, 5.2D, 0.0D, false, true);
        }

        static QueuedStep tailWhip() {
            return new QueuedStep("tail_whip", 23, 19, 0.0D, 4.8D, 0.0D, false, false);
        }

        static QueuedStep pounceCharge() {
            return new QueuedStep("pounce_charge", 15, 15, 3.2D, 12.2D, 0.0D, true, false);
        }

        static QueuedStep packCommand() {
            return new QueuedStep("pack_command", 24, 24, 7.2D, 14.0D, 0.0D, true, false);
        }

        static QueuedStep clawSwipeLeft() {
            return new QueuedStep("claw_swipe_left", 15, 12, 0.0D, 5.2D, 0.0D, false, true);
        }

        static QueuedStep clawSwipeRight() {
            return new QueuedStep("claw_swipe_right", 17, 14, 0.0D, 5.4D, 0.0D, false, false);
        }

        static QueuedStep snapBite() {
            return new QueuedStep("snap_bite", 14, 11, 0.0D, 4.8D, 0.0D, false, true);
        }

        static QueuedStep groundKickSlash() {
            return new QueuedStep("ground_kick_slash", 19, 16, 0.0D, 5.5D, 0.0D, false, true);
        }

        static QueuedStep predatorCombo() {
            return new QueuedStep("predator_combo", 47, 47, 0.0D, 5.5D, 0.0D, false, true);
        }

        static QueuedStep crossRendCombo() {
            return new QueuedStep("cross_rend_combo", 40, 40, 0.0D, 6.2D, 0.0D, false, true);
        }
    }

    private final ServerBossEvent bossEvent = new ServerBossEvent(
            this.getDisplayName(),
            BossEvent.BossBarColor.RED,
            BossEvent.BossBarOverlay.NOTCHED_10);

    private enum Phase2State {
        PACK_HARASS,
        DUEL_1V1
    }

    private static final int PACK_SIZE = 6;
    private final ServerBossEvent packBossEvent = new ServerBossEvent(
            Component.translatable("bossbar.primalsovereign.cyclops_pack"),
            BossEvent.BossBarColor.YELLOW,
            BossEvent.BossBarOverlay.NOTCHED_6);
    private boolean phase2Started = false;
    private double packOrbitAngle = 0.0D;
    private double packArcPhase = 0.0D;
    private int packArcDir = 1;
    private boolean lastPackOrderWasGrab = false;
    private boolean packCleared = false;
    private Phase2State phase2State = Phase2State.PACK_HARASS;
    private int phase2StateTimer = 240;
    private int packOrderCooldown = 55;
    private int phase2RoarTicks = 0;
    private final java.util.List<UUID> packMinionUuids = new java.util.ArrayList<>();
    private float packInitialMaxHp = PACK_SIZE * 55.0F;
    private boolean hpScaledForCombat = false;

    private int actionTick = 0;
    private int actionDuration = 0;
    private int currentCancelTick = 0;
    private int attackCooldown = 14;
    private int pounceCooldown = 50;
    private int dodgeCooldown = 16;
    private int counterCooldown = 0;
    private int barkCooldown = 140;
    private int alphaFrenzyTicks = 0;
    private int explosionCooldown = 0;
    public static final int ARENA_INTRO_TICKS = 175;
    public static final int PHASE2_INTRO_TICKS = 176;
    private boolean introPlayed = false;
    private boolean inArenaIntro = false;
    private int arenaIntroTick = 0;
    private Vec3 arenaCarPos = Vec3.ZERO;
    private Vec3 arenaPerchPos = Vec3.ZERO;
    private Vec3 arenaLandPos = Vec3.ZERO;
    private Direction arenaEntranceDir = Direction.SOUTH;
    private boolean pounceLaunched = false;
    private boolean pounceResolved = false;
    private static final java.util.Map<UUID, Integer> PINNED_PLAYER_IDS = new java.util.concurrent.ConcurrentHashMap<>();

    public static boolean isPlayerPinned(UUID playerUuid) {
        return playerUuid != null && PINNED_PLAYER_IDS.containsKey(playerUuid);
    }

    public static void clearPlayerPin(UUID playerUuid) {
        if (playerUuid != null) {
            PINNED_PLAYER_IDS.remove(playerUuid);
        }
    }

    private void applyConfiguredMaxHealth(boolean scaleForMultiplayer) {
        double baseHp = Math.max(100.0D, Config.cyclopsMaxHealth);
        double mult = 1.0D;
        if (scaleForMultiplayer && Config.enableMultiplayerScaling && this.level() instanceof ServerLevel serverLevel) {
            AABB arenaBox = this.getBoundingBox().inflate(48.0D);
            int playerCount = 0;
            for (Player player : serverLevel.getEntitiesOfClass(Player.class, arenaBox)) {
                if (player.isAlive() && !player.isCreative() && !player.isSpectator()) {
                    playerCount++;
                }
            }
            if (playerCount > 1) {
                mult = 1.0D + Config.multiplayerHealthBonusPerPlayer * (playerCount - 1);
            }
        }
        AttributeInstance maxHealthAttr = this.getAttribute(Attributes.MAX_HEALTH);
        if (maxHealthAttr != null) {
            double newMax = Math.round(baseHp * mult);
            double prevMax = maxHealthAttr.getBaseValue();
            if (Math.abs(newMax - prevMax) < 0.5D) {
                return;
            }
            maxHealthAttr.setBaseValue(newMax);
            if (this.getHealth() >= prevMax - 1.0F) {
                this.setHealth((float) newMax);
            } else {
                this.setHealth(Math.min((float) newMax, this.getHealth() * (float) (newMax / Math.max(1.0D, prevMax))));
            }
        }
    }

    private void setPinnedTarget(LivingEntity target) {
        if (this.pinnedTargetUuid != null && !this.pinnedTargetUuid.equals(target.getUUID())) {
            this.releasePinnedTarget();
        }
        this.pinnedTargetUuid = target.getUUID();
        if (target instanceof Player player) {
            PINNED_PLAYER_IDS.put(player.getUUID(), player.getId());
            if (this.level() instanceof ServerLevel sl) {
                ModNetwork.sendPinPlayer(sl, this.position(), player.getId(), this.getId(), true);
            }
        }
    }

    private void releasePinnedTarget() {
        if (this.pinnedTargetUuid == null) {
            return;
        }
        Integer playerId = PINNED_PLAYER_IDS.remove(this.pinnedTargetUuid);
        if (playerId != null && this.level() instanceof ServerLevel sl) {
            ModNetwork.sendPinPlayer(sl, this.position(), playerId, this.getId(), false);
        }
        this.pinnedTargetUuid = null;
    }

    private UUID pinnedTargetUuid = null;
    private float pinDamageTaken = 0.0F;
    private Vec3 pounceDir = Vec3.ZERO;
    private Vec3 pendingImpulse = null;
    private final Set<Integer> hitTargetsThisSwing = new HashSet<>();
    private final Deque<QueuedStep> actionQueue = new ArrayDeque<>(4);

    // Tactical locomotion & observation state
    private MoveMode moveMode = MoveMode.STALK_WALK;
    private int moveModeTimer = 36;
    private int strafeDir = 1; // 1 = left, -1 = right
    private int strafeFlipCooldown = 0;
    private int stuckTicks = 0;
    private int repathTicks = 0;
    private double lastNavTargetX = 0.0D;
    private double lastNavTargetZ = 0.0D;
    private final Deque<String> recentPatterns = new ArrayDeque<>(5);
    private int playerShieldHoldTicks = 0;
    private int playerHealWatchTicks = 0;
    private int playerBowWatchTicks = 0;
    private int playerAirJumpTicks = 0;
    private int recentHitsTaken = 0;
    private int recentHitDecayTimer = 0;
    private int punishRecoveryTicks = 0;

    // Client-side smoothing state
    private float smoothedTurnLean = 0.0F;
    private float prevSmoothedTurnLean = 0.0F;
    private double clientHorizSpeed = 0.0D;
    private int clientMoveGraceTicks = 0;
    private String prevClientAction = "";
    private int deathTicksCustom = 0;

    public CyclopsUtahraptorEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        this.xpReward = 250;
        this.setMaxUpStep(1.25F);
        this.moveControl = new CyclopsMoveControl(this);
        this.packBossEvent.setVisible(false);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 620.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.35D)
                .add(Attributes.ATTACK_DAMAGE, 16.0D)
                .add(Attributes.FOLLOW_RANGE, 48.0D)
                .add(Attributes.ARMOR, 12.0D)
                .add(Attributes.ARMOR_TOUGHNESS, 6.0D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.85D);
    }

    // --- Exact MC 1.20.1 closed-form ballistic solvers ---

    private static double solveExactVy(int airTicks, double deltaY) {
        double sy = (1.0D - Math.pow(MC_Y_DRAG, airTicks)) / (1.0D - MC_Y_DRAG);
        return (deltaY - 0.02D + MC_Y_TERM * airTicks) / sy - MC_Y_TERM;
    }

    private static int simulateAirTicks(double vy0, double deltaY, int maxTicks) {
        double y = 0.0D;
        double vy = vy0;
        for (int k = 1; k <= maxTicks; k++) {
            if (Math.abs(vy) < 0.003D) vy = 0.0D;
            y += vy;
            if (y <= deltaY && vy < 0.0D) {
                return k;
            }
            vy = (vy - MC_GRAVITY) * MC_Y_DRAG;
        }
        return maxTicks;
    }

    private static double solveExactVh(double desiredBlocks, int airTicks, double landBrake) {
        double airSum = (1.0D - Math.pow(MC_AIR_DRAG, airTicks)) / (1.0D - MC_AIR_DRAG);
        double slideSum = landBrake * Math.pow(MC_AIR_DRAG, airTicks) / (1.0D - MC_GND_DRAG);
        return desiredBlocks / (airSum + slideSum);
    }

    private void applyJumpVelocity(Vec3 impulse) {
        this.setOnGround(false);
        this.setDeltaMovement(impulse);
        this.hasImpulse = true;
    }

    private static Vec3 getLateralDir(Vec3 flatForward, boolean left) {
        Vec3 f = new Vec3(flatForward.x, 0.0D, flatForward.z);
        if (f.lengthSqr() < 1.0E-4D) {
            f = new Vec3(0.0D, 0.0D, 1.0D);
        } else {
            f = f.normalize();
        }
        // In Minecraft coordinates (facing +Z at yaw=0): LEFT is +X (+z, 0, -x), RIGHT is -X (-z, 0, +x)
        return left ? new Vec3(f.z, 0.0D, -f.x) : new Vec3(-f.z, 0.0D, f.x);
    }

    private static double horizontalDist(Entity a, Entity b) {
        double dx = b.getX() - a.getX();
        double dz = b.getZ() - a.getZ();
        return Math.sqrt(dx * dx + dz * dz);
    }

    private Vec3 computeBackstepImpulse(Vec3 awayDir, double desiredBlocks) {
        double dist = Mth.clamp(desiredBlocks, BACKSTEP_MIN_BLOCKS, BACKSTEP_MAX_BLOCKS);
        int airTicks = Mth.clamp((int) Math.round(5.4D + dist * 0.65D), 6, 8);
        double vy = solveExactVy(airTicks, 0.0D);
        double vh = solveExactVh(dist, airTicks, 1.0D);
        Vec3 flat = new Vec3(awayDir.x, 0.0D, awayDir.z).normalize();
        return new Vec3(flat.x * vh, vy, flat.z * vh);
    }

    private Vec3 computeSidestepImpulse(Vec3 sideDir, double desiredBlocks) {
        double dist = Mth.clamp(desiredBlocks, SIDESTEP_MIN_BLOCKS, SIDESTEP_MAX_BLOCKS);
        int airTicks = (dist <= 2.5D) ? 5 : 6;
        double vy = solveExactVy(airTicks, 0.0D);
        double vh = solveExactVh(dist, airTicks, 1.0D);
        Vec3 flat = new Vec3(sideDir.x, 0.0D, sideDir.z).normalize();
        return new Vec3(flat.x * vh, vy, flat.z * vh);
    }

    private double resolveBackstepDistance(Vec3 awayDir, double desiredBlocks) {
        double clamped = Mth.clamp(desiredBlocks, BACKSTEP_MIN_BLOCKS, BACKSTEP_MAX_BLOCKS);
        double[] candidates = {clamped, 3.2D, 2.4D, 1.6D, 1.0D};
        for (double d : candidates) {
            if (d > clamped + 0.05D) continue;
            if (isDirectionClear(awayDir, d)) {
                return d;
            }
        }
        return 0.0D;
    }

    @Override
    protected BodyRotationControl createBodyControl() {
        return new BodyRotationControl(this) {
            @Override
            public void clientTick() {
                if (!getCurrentAction().isEmpty()) {
                    yBodyRot = Mth.approachDegrees(yBodyRot, getYRot(), 22.0F);
                    return;
                }
                super.clientTick();
            }
        };
    }

    @Override
    public int getMaxHeadYRot() {
        return 55;
    }

    @Override
    public int getHeadRotSpeed() {
        return 10;
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(DATA_ACTION, "");
        this.entityData.define(DATA_ACTION_SEQ, 0);
        this.entityData.define(DATA_THREATENING, false);
        this.entityData.define(DATA_SPRINTING, false);
        this.entityData.define(DATA_PHASE2, false);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new CyclopsPhase1CombatGoal(this));
        this.goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.30D) {
            @Override
            public boolean canUse() {
                return getCurrentAction().isEmpty() && super.canUse();
            }
        });
        this.goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 24.0F) {
            @Override
            public boolean canUse() {
                return getCurrentAction().isEmpty() && super.canUse();
            }
        });

        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override
    public AzHitboxSet getHitboxSet() {
        return HITBOXES;
    }

    public String getCurrentAction() {
        return this.entityData.get(DATA_ACTION);
    }

    public int getActionSeq() {
        return this.entityData.get(DATA_ACTION_SEQ);
    }

    private void setCurrentAction(String action) {
        this.entityData.set(DATA_ACTION, action == null ? "" : action);
    }

    public boolean isThreatening() {
        return this.entityData.get(DATA_THREATENING);
    }

    private void setThreatening(boolean value) {
        this.entityData.set(DATA_THREATENING, value);
    }

    public boolean isSprintingAnim() {
        return this.entityData.get(DATA_SPRINTING);
    }

    private void setSprintingAnim(boolean value) {
        this.entityData.set(DATA_SPRINTING, value);
    }

    public boolean isPhase2() {
        return this.entityData.get(DATA_PHASE2);
    }

    public boolean hasClientMoveGrace() {
        return this.clientMoveGraceTicks > 0;
    }

    public double getClientHorizSpeed() {
        return this.clientHorizSpeed;
    }

    public float getSmoothedTurnLean(float partialTick) {
        return Mth.lerp(partialTick, this.prevSmoothedTurnLean, this.smoothedTurnLean);
    }

    public void startAction(String action, int durationTicks) {
        startAction(action, durationTicks, durationTicks);
    }

    public void startAction(String action, int durationTicks, int cancelTick) {
        this.setCurrentAction(action);
        this.entityData.set(DATA_ACTION_SEQ, this.entityData.get(DATA_ACTION_SEQ) + 1);
        this.setSprintingAnim(false);
        this.actionTick = 0;
        this.actionDuration = durationTicks;
        this.currentCancelTick = cancelTick;
        this.pounceLaunched = false;
        this.pounceResolved = false;
        this.pendingImpulse = null;
        this.hitTargetsThisSwing.clear();
        this.pinDamageTaken = 0.0F;
    }

    public void clearAction() {
        this.setCurrentAction("");
        this.actionTick = 0;
        this.actionDuration = 0;
        this.currentCancelTick = 0;
        this.pounceLaunched = false;
        this.pounceResolved = false;
        this.pendingImpulse = null;
        this.releasePinnedTarget();
        this.hitTargetsThisSwing.clear();
        this.pinDamageTaken = 0.0F;
    }

    private void beginChain(LivingEntity target, QueuedStep... steps) {
        this.actionQueue.clear();
        for (QueuedStep s : steps) {
            this.actionQueue.addLast(s);
        }
        double hDist = target != null ? horizontalDist(this, target) : 0.0D;
        advanceQueueOrFinish(target, hDist, 4, 0, MoveMode.FLANK_RUN);
    }

    private void advanceQueueOrFinish(LivingEntity target, double hDist,
                                      int endAttackCd, int endPunishTicks, MoveMode endMode) {
        while (!this.actionQueue.isEmpty()) {
            QueuedStep step = this.actionQueue.pollFirst();
            if (step.requireGround() && !this.onGround()) {
                continue;
            }
            if (hDist < step.minDist() || hDist > step.maxDist()) {
                continue;
            }
            if (step.requireInFront() && target != null) {
                double fDot = this.forwardDotTo(target.position());
                if (fDot < -0.35D) {
                    continue;
                }
                if (fDot < 0.35D) {
                    this.faceTarget(target, 75.0F);
                }
            }

            if ("sidestep_left".equals(step.action()) || "sidestep_right".equals(step.action())) {
                boolean left = "sidestep_left".equals(step.action());
                Vec3 toTarget = target != null
                        ? target.position().subtract(this.position())
                        : this.getFlatForward();
                Vec3 flatFwd = new Vec3(toTarget.x, 0.0D, toTarget.z);
                if (flatFwd.lengthSqr() < 1.0E-4D) flatFwd = this.getFlatForward();
                flatFwd = flatFwd.normalize();
                if (target != null) this.faceTarget(target, 45.0F);
                Vec3 side = getLateralDir(flatFwd, left);
                if (!isDirectionClear(side, step.stepBlocks())) {
                    // Try opposite side if walled
                    left = !left;
                    side = side.scale(-1.0D);
                    if (!isDirectionClear(side, step.stepBlocks())) {
                        continue;
                    }
                }
                this.startAction(left ? "sidestep_left" : "sidestep_right", step.durationTicks(), step.cancelTick());
                this.pendingImpulse = computeSidestepImpulse(side, step.stepBlocks());
                this.dodgeCooldown = Math.max(this.dodgeCooldown, 14);
                this.playSound(ModSounds.CYCLOPS_STEP.get(), 0.72F, 1.12F);
                return;
            }

            if ("backstep".equals(step.action())) {
                Vec3 away = target != null
                        ? this.position().subtract(target.position())
                        : this.getFlatForward().scale(-1.0D);
                away = new Vec3(away.x, 0.0D, away.z);
                if (away.lengthSqr() < 1.0E-4D) away = this.getFlatForward().scale(-1.0D);
                away = away.normalize();
                double clearDist = resolveBackstepDistance(away, step.stepBlocks());
                if (clearDist < BACKSTEP_MIN_BLOCKS) {
                    // Rear is walled: swap queued pounce_charge at point-blank for sickle_kick
                    if (!this.actionQueue.isEmpty() && "pounce_charge".equals(this.actionQueue.peekFirst().action()) && hDist < 5.2D) {
                        this.actionQueue.pollFirst();
                        this.actionQueue.addFirst(QueuedStep.sickleKick());
                    }
                    continue;
                }
                if (target != null) this.faceTarget(target, 40.0F);
                this.startAction("backstep", step.durationTicks(), step.cancelTick());
                this.pendingImpulse = computeBackstepImpulse(away, clearDist);
                this.playSound(ModSounds.CYCLOPS_STEP.get(), 0.85F, 1.04F);
                return;
            }

            if (target != null && !"tail_whip".equals(step.action())) {
                this.faceTarget(target, 45.0F);
            }
            this.startAction(step.action(), step.durationTicks(), step.cancelTick());
            playStepStartSound(step.action());
            return;
        }

        // Queue empty -> immediately return to active locomotion
        this.clearAction();
        this.attackCooldown = endAttackCd;
        this.punishRecoveryTicks = endPunishTicks;
        this.moveMode = (hDist > 9.5D) ? MoveMode.CHASE_RUN : endMode;
        this.moveModeTimer = (this.moveMode == MoveMode.STALK_WALK)
                ? 22 + this.random.nextInt(16)
                : 26 + this.random.nextInt(14);
    }

    private void playStepStartSound(String action) {
        switch (action) {
            case "claw_combo" -> this.playSound(ModSounds.CYCLOPS_CLAW_SLASH.get(), 0.85F, 0.98F);
            case "bite_lunge" -> this.playSound(ModSounds.CYCLOPS_BITE.get(), 0.85F, 0.95F);
            case "sickle_kick" -> this.playSound(ModSounds.CYCLOPS_KICK.get(), 0.85F, 1.02F);
            case "tail_whip" -> this.playSound(ModSounds.CYCLOPS_TAIL_WHIP.get(), 0.90F, 0.95F);
            case "pounce_charge" -> this.playSound(ModSounds.CYCLOPS_AMBIENT.get(), 1.15F, 1.18F);
            case "pack_command" -> this.playSound(ModSounds.CYCLOPS_PACK_CALL.get(), 1.55F, 1.0F);
            case "claw_swipe_left" -> this.playSound(ModSounds.CYCLOPS_CLAW_SLASH.get(), 0.80F, 1.10F);
            case "claw_swipe_right" -> this.playSound(ModSounds.CYCLOPS_CLAW_SLASH.get(), 0.85F, 0.96F);
            case "snap_bite" -> this.playSound(ModSounds.CYCLOPS_BITE.get(), 0.85F, 1.12F);
            case "ground_kick_slash" -> this.playSound(ModSounds.CYCLOPS_KICK.get(), 0.85F, 1.08F);
            case "predator_combo" -> this.playSound(ModSounds.CYCLOPS_CLAW_SLASH.get(), 0.90F, 1.02F);
            case "cross_rend_combo" -> this.playSound(ModSounds.CYCLOPS_CLAW_SLASH.get(), 0.95F, 1.12F);
            default -> {}
        }
    }

    private void recordPattern(String pattern) {
        this.recentPatterns.addLast(pattern);
        while (this.recentPatterns.size() > 4) {
            this.recentPatterns.removeFirst();
        }
    }

    private boolean wasRecentlyUsed(String pattern) {
        return this.recentPatterns.contains(pattern);
    }

    private Vec3 getFlatForward() {
        float rad = this.yBodyRot * Mth.DEG_TO_RAD;
        return new Vec3(-Mth.sin(rad), 0.0D, Mth.cos(rad));
    }

    private double forwardDotTo(Vec3 worldPos) {
        Vec3 to = worldPos.subtract(this.position());
        Vec3 flat = new Vec3(to.x, 0.0D, to.z);
        if (flat.lengthSqr() < 1.0E-4D) {
            return 1.0D;
        }
        return this.getFlatForward().dot(flat.normalize());
    }

    /**
     * Returns true if a world position lies inside Cyclops's blind right side
     * (the right eye has the diamond sword lodged in it).
     */
    private boolean isInRightEyeBlindSpot(Vec3 worldPos) {
        Vec3 forward = this.getFlatForward();
        Vec3 right = getLateralDir(forward, false);
        Vec3 toPos = worldPos.subtract(this.position());
        toPos = new Vec3(toPos.x, 0.0D, toPos.z);
        if (toPos.lengthSqr() < 1.0E-4D) {
            return false;
        }
        toPos = toPos.normalize();
        double rightDot = toPos.dot(right);
        double frontDot = toPos.dot(forward);
        return rightDot > 0.55D && frontDot < 0.65D;
    }

    /**
     * Shoulder-aware (1.8 wide x 2.5 tall) clearance probe that allows 1-block step-ups
     * matching {@code maxUpStep = 1.25F} and rejects fluids, walls, and cliffs.
     */
    private boolean isDirectionClear(Vec3 flatDir, double dist) {
        Vec3 flat = new Vec3(flatDir.x, 0.0D, flatDir.z);
        if (flat.lengthSqr() < 1.0E-4D) {
            return false;
        }
        flat = flat.normalize();
        Vec3 perp = new Vec3(-flat.z, 0.0D, flat.x);
        Level level = this.level();
        int baseY = Mth.floor(this.getY());
        double[] steps = {1.5D, 2.8D, Math.min(4.0D, dist)};
        double[] shoulders = {-0.75D, 0.0D, 0.75D};

        for (double step : steps) {
            if (step > dist + 0.05D) continue;
            for (double lat : shoulders) {
                int px = Mth.floor(this.getX() + flat.x * step + perp.x * lat);
                int pz = Mth.floor(this.getZ() + flat.z * step + perp.z * lat);
                BlockPos feet = new BlockPos(px, baseY, pz);
                if (!level.getFluidState(feet).isEmpty() || !level.getFluidState(feet.below()).isEmpty()) {
                    return false;
                }
                boolean feetBlocked = !level.getBlockState(feet).getCollisionShape(level, feet).isEmpty();
                if (feetBlocked) {
                    // Allow 1-block step-up iff 3 blocks above feet are clear (for 2.5 tall body)
                    if (!level.getBlockState(feet.above()).getCollisionShape(level, feet.above()).isEmpty()
                            || !level.getBlockState(feet.above(2)).getCollisionShape(level, feet.above(2)).isEmpty()
                            || !level.getBlockState(feet.above(3)).getCollisionShape(level, feet.above(3)).isEmpty()) {
                        return false;
                    }
                } else {
                    if (!level.getBlockState(feet.above()).getCollisionShape(level, feet.above()).isEmpty()
                            || !level.getBlockState(feet.above(2)).getCollisionShape(level, feet.above(2)).isEmpty()) {
                        return false;
                    }
                    // Require solid floor within 2 blocks below (no cliff/pit)
                    if (lat == 0.0D) {
                        boolean hasFloor = !level.getBlockState(feet.below()).getCollisionShape(level, feet.below()).isEmpty()
                                || !level.getBlockState(feet.below(2)).getCollisionShape(level, feet.below(2)).isEmpty();
                        if (!hasFloor) {
                            return false;
                        }
                    }
                }
            }
        }
        return true;
    }

    public void startArenaIntro(Vec3 carPos, Vec3 perchPos, Vec3 landPos, Direction entranceDir) {
        this.arenaCarPos = carPos;
        this.arenaPerchPos = perchPos;
        this.arenaLandPos = landPos;
        this.arenaEntranceDir = entranceDir.getAxis().isHorizontal() ? entranceDir : Direction.SOUTH;
        this.inArenaIntro = true;
        this.introPlayed = true;
        this.arenaIntroTick = 0;
        this.clearAction();
        this.setAggressive(false);
        this.setTarget(null);
        this.setNoGravity(true);
        this.setInvulnerable(true);
        this.bossEvent.setVisible(false);
        float yaw = this.arenaEntranceDir.toYRot();
        this.moveTo(perchPos.x, perchPos.y, perchPos.z, yaw, 0.0F);
        this.setYRot(yaw);
        this.yRotO = yaw;
        this.yBodyRot = yaw;
        this.yBodyRotO = yaw;
        this.yHeadRot = yaw;
        this.yHeadRotO = yaw;
        this.applyConfiguredMaxHealth(true);
        this.hpScaledForCombat = true;
    }

    private void tickArenaIntro() {
        this.arenaIntroTick++;
        int t = this.arenaIntroTick;
        float yaw = this.arenaEntranceDir.toYRot();
        this.setYRot(yaw);
        this.yBodyRot = yaw;
        this.yHeadRot = yaw;
        this.setDeltaMovement(Vec3.ZERO);
        this.getNavigation().stop();

        if (!(this.level() instanceof ServerLevel serverLevel)) {
            return;
        }

        // Shot 1 (0..38): Fake-out rustling leaves & dust near the empty overturned car on the right
        if (t == 2) {
            serverLevel.playSound(null, this.arenaCarPos.x, this.arenaCarPos.y, this.arenaCarPos.z,
                    SoundEvents.AZALEA_LEAVES_STEP, this.getSoundSource(), 1.6F, 0.78F);
            serverLevel.playSound(null, this.arenaCarPos.x, this.arenaCarPos.y, this.arenaCarPos.z,
                    SoundEvents.GRASS_BREAK, this.getSoundSource(), 1.4F, 0.72F);
        }
        if (t >= 3 && t <= 12) {
            serverLevel.sendParticles(
                    new BlockParticleOption(ParticleTypes.BLOCK, Blocks.JUNGLE_LEAVES.defaultBlockState()),
                    this.arenaCarPos.x, this.arenaCarPos.y + 0.6D, this.arenaCarPos.z,
                    4, 1.4D, 0.9D, 1.4D, 0.08D
            );
        }

        // Shot 2 (38..86): Perched high on the rear wall, intro_perch_roar
        if (t < 101) {
            this.setPos(this.arenaPerchPos.x, this.arenaPerchPos.y, this.arenaPerchPos.z);
        }
        if (t == 38) {
            this.startAction("intro_perch_roar", 48, 48);
        }
        if (t == 44) {
            this.playSound(ModSounds.CYCLOPS_ROAR_PERCH.get(), 1.9F, 1.0F);
        }
        if (t == 54) {
            ModNetwork.sendCameraShake(serverLevel, this.position(), 44.0D, 0.72F, 18);
        }

        // Shot 3 (86..101): Coil into pounce_charge before jumping
        if (t == 86) {
            this.startAction("pounce_charge", 15, 15);
            this.playSound(ModSounds.CYCLOPS_AMBIENT.get(), 1.2F, 1.16F);
        }

        // Shot 4 (101..120): Smooth high parabolic jump arc over the iron bars to the helipad
        if (t == 101) {
            this.startAction("high_pounce", 19, 19);
            this.playSound(ModSounds.CYCLOPS_STEP.get(), 1.25F, 1.05F);
        }
        if (t >= 101 && t < 120) {
            double p = (t - 101) / 19.0D;
            double x = Mth.lerp(p, this.arenaPerchPos.x, this.arenaLandPos.x);
            double z = Mth.lerp(p, this.arenaPerchPos.z, this.arenaLandPos.z);
            double baseY = Mth.lerp(p, this.arenaPerchPos.y, this.arenaLandPos.y);
            double arcY = Math.sin(p * Math.PI) * 4.2D;
            this.setPos(x, baseY + arcY, z);
        }

        // Shot 5 (120..145): Heavy touchdown on the helipad (intro_land)
        if (t == 120) {
            this.setPos(this.arenaLandPos.x, this.arenaLandPos.y, this.arenaLandPos.z);
            this.setNoGravity(false);
            this.setOnGround(true);
            this.startAction("intro_land", 25, 25);
            this.playSound(ModSounds.CYCLOPS_STEP.get(), 1.6F, 0.78F);
            this.playSound(SoundEvents.STONE_BREAK, 1.5F, 0.72F);
            ModNetwork.sendCameraShake(serverLevel, this.arenaLandPos, 38.0D, 1.35F, 18);
            serverLevel.sendParticles(ParticleTypes.POOF,
                    this.arenaLandPos.x, this.arenaLandPos.y + 0.3D, this.arenaLandPos.z,
                    22, 1.6D, 0.25D, 1.6D, 0.08D);
            serverLevel.sendParticles(
                    new BlockParticleOption(ParticleTypes.BLOCK, Blocks.STONE_BRICKS.defaultBlockState()),
                    this.arenaLandPos.x, this.arenaLandPos.y + 0.2D, this.arenaLandPos.z,
                    28, 1.4D, 0.35D, 1.4D, 0.16D);
        }

        // Shot 6 (145..175): Hold threat_pose glaring at the player while title card shows
        if (t == 145) {
            this.clearAction();
            this.setThreatening(true);
            this.playSound(ModSounds.CYCLOPS_ROAR_CHALLENGE.get(), 1.65F, 1.0F);
        }

        // End cutscene -> release into Phase 1 combat!
        if (t >= ARENA_INTRO_TICKS) {
            this.inArenaIntro = false;
            this.setNoGravity(false);
            this.setInvulnerable(false);
            this.bossEvent.setVisible(true);
            this.clearAction();
            Player nearest = serverLevel.getNearestPlayer(this, 42.0D);
            if (nearest != null && !nearest.isCreative() && !nearest.isSpectator()) {
                this.setTarget(nearest);
                this.setAggressive(true);
            }
        }
    }

    @Override
    public void tick() {
        super.tick();

        if (this.level().isClientSide) {
            double dx = this.getX() - this.xo;
            double dz = this.getZ() - this.zo;
            double moveSq = dx * dx + dz * dz;
            double instSpeed = Math.sqrt(moveSq);
            String curAction = this.getCurrentAction();

            // Bridge post-action exit so client doesn't flash threat_pose/idle between action and walk/Run
            if (!this.prevClientAction.isEmpty() && curAction.isEmpty() && this.isAggressive()) {
                this.clientMoveGraceTicks = Math.max(this.clientMoveGraceTicks, 6);
                if (this.clientHorizSpeed < 0.16D) {
                    this.clientHorizSpeed = 0.22D;
                }
            }
            this.prevClientAction = curAction;

            if (moveSq > 1.0E-4D) {
                this.clientMoveGraceTicks = 8;
                this.clientHorizSpeed = Mth.lerp(0.32D, this.clientHorizSpeed, instSpeed);
            } else if (this.clientMoveGraceTicks > 0) {
                this.clientMoveGraceTicks--;
                if (this.clientMoveGraceTicks <= 2) {
                    this.clientHorizSpeed *= 0.65D;
                }
            } else {
                this.clientHorizSpeed = 0.0D;
            }

            this.prevSmoothedTurnLean = this.smoothedTurnLean;
            float turnRate = Mth.wrapDegrees(this.yBodyRot - this.yBodyRotO);
            float targetLean = (this.clientMoveGraceTicks > 0)
                    ? Mth.clamp(turnRate / 10.0F, -1.0F, 1.0F)
                    : 0.0F;
            this.smoothedTurnLean = Mth.lerp(0.24F, this.smoothedTurnLean, targetLean);
            return;
        }

        if (this.attackCooldown > 0) this.attackCooldown--;
        if (this.pounceCooldown > 0) this.pounceCooldown--;
        if (this.dodgeCooldown > 0) this.dodgeCooldown--;
        if (this.counterCooldown > 0) this.counterCooldown--;
        if (this.barkCooldown > 0) this.barkCooldown--;
        if (this.alphaFrenzyTicks > 0) this.alphaFrenzyTicks--;
        if (this.explosionCooldown > 0) this.explosionCooldown--;
        if (this.punishRecoveryTicks > 0) this.punishRecoveryTicks--;
        if (this.strafeFlipCooldown > 0) this.strafeFlipCooldown--;
        if (this.recentHitDecayTimer > 0) {
            this.recentHitDecayTimer--;
            if (this.recentHitDecayTimer == 0) {
                this.recentHitsTaken = 0;
            }
        }

        if (this.inArenaIntro) {
            this.tickArenaIntro();
            return;
        }

        this.bossEvent.setProgress(Mth.clamp(this.getHealth() / this.getMaxHealth(), 0.0F, 1.0F));
        LivingEntity target = this.getTarget();
        if (!this.hpScaledForCombat && !this.inArenaIntro && target != null) {
            this.applyConfiguredMaxHealth(true);
            this.hpScaledForCombat = true;
        }

        if (!this.isDeadOrDying() && this.level() instanceof ServerLevel sl) {
            if (!this.phase2Started && !this.inArenaIntro && this.getHealth() <= this.getMaxHealth() * 0.5F && target != null) {
                this.triggerPhase2(sl, target);
            }
            if (this.phase2Started && !this.packCleared) {
                this.tickPhase2Director(sl, target);
            }
        }

        this.setThreatening(target != null && this.getCurrentAction().isEmpty() && horizontalDist(this, target) < 11.0D);

        if (!this.isDeadOrDying() && this.getCurrentAction().isEmpty()) {
            if (this.explosionCooldown <= 0 && checkExplosionDanger()) {
                return;
            }
            if (this.dodgeCooldown <= 0 && this.punishRecoveryTicks <= 0) {
                checkIncomingProjectiles();
            }
        }
    }

    private boolean checkExplosionDanger() {
        AABB box = this.getBoundingBox().inflate(7.5D, 3.0D, 7.5D);
        Vec3 dangerPos = null;

        List<PrimedTnt> tnts = this.level().getEntitiesOfClass(PrimedTnt.class, box, Entity::isAlive);
        if (!tnts.isEmpty()) {
            dangerPos = tnts.get(0).position();
        } else {
            List<Creeper> creepers = this.level().getEntitiesOfClass(Creeper.class, box,
                    c -> c.isAlive() && c.getSwellDir() > 0);
            if (!creepers.isEmpty()) {
                dangerPos = creepers.get(0).position();
            }
        }

        if (dangerPos == null) {
            return false;
        }

        Vec3 away = this.position().subtract(dangerPos);
        away = new Vec3(away.x, 0.0D, away.z);
        if (away.lengthSqr() < 1.0E-4D) {
            away = this.getFlatForward().scale(-1.0D);
        } else {
            away = away.normalize();
        }

        double clearBack = resolveBackstepDistance(away, 3.9D);
        if (clearBack >= 2.0D) {
            this.actionQueue.clear();
            this.startAction("backstep", 17, 14);
            this.pendingImpulse = computeBackstepImpulse(away, clearBack);
            this.playSound(ModSounds.CYCLOPS_STEP.get(), 0.90F, 1.10F);
            this.explosionCooldown = 40;
            this.dodgeCooldown = 26;
            return true;
        }

        Vec3 leftDir = getLateralDir(away.scale(-1.0D), true);
        Vec3 rightDir = leftDir.scale(-1.0D);
        if (isDirectionClear(leftDir, 2.8D)) {
            this.actionQueue.clear();
            this.startAction("sidestep_left", 13, 11);
            this.pendingImpulse = computeSidestepImpulse(leftDir, 2.8D);
            this.explosionCooldown = 40;
            this.dodgeCooldown = 28;
            return true;
        }
        if (isDirectionClear(rightDir, 2.8D)) {
            this.actionQueue.clear();
            this.startAction("sidestep_right", 13, 11);
            this.pendingImpulse = computeSidestepImpulse(rightDir, 2.8D);
            this.explosionCooldown = 40;
            this.dodgeCooldown = 28;
            return true;
        }
        return false;
    }

    private void checkIncomingProjectiles() {
        AABB searchBox = this.getBoundingBox().inflate(22.0D, 6.0D, 22.0D);
        List<Projectile> projectiles = this.level().getEntitiesOfClass(Projectile.class, searchBox,
                p -> p.isAlive() && !p.onGround() && p.getDeltaMovement().lengthSqr() > 0.25D && p.getOwner() != this);

        Vec3 bodyCenter = this.position().add(0.0D, this.getBbHeight() * 0.52D, 0.0D);
        for (Projectile proj : projectiles) {
            if (this.isInRightEyeBlindSpot(proj.position())) {
                continue;
            }
            Vec3 vel = proj.getDeltaMovement();
            double speed = vel.length();
            if (speed < 0.45D) {
                continue;
            }
            Vec3 dir = vel.scale(1.0D / speed);
            Vec3 toBoss = bodyCenter.subtract(proj.position());
            double along = toBoss.dot(dir);
            if (along < 0.5D || along > speed * 14.0D) {
                continue;
            }
            Vec3 closestPoint = proj.position().add(dir.scale(along));
            if (closestPoint.distanceTo(bodyCenter) > 2.2D) {
                continue;
            }

            LivingEntity shooter = (proj.getOwner() instanceof LivingEntity s && s.isAlive()) ? s : null;
            if (this.getTarget() == null && shooter != null) {
                this.setTarget(shooter);
            }

            // Fair ~74% reactive dodge rate
            if (this.random.nextFloat() >= 0.74F) {
                this.dodgeCooldown = 28;
                return;
            }

            // Orient toward shooter so sidestep_left/right matches real leap direction
            if (shooter != null) {
                this.faceTarget(shooter, 65.0F);
            }

            Vec3 flatDir = new Vec3(dir.x, 0.0D, dir.z);
            if (flatDir.lengthSqr() < 1.0E-4D) {
                flatDir = this.getFlatForward();
            } else {
                flatDir = flatDir.normalize();
            }
            Vec3 bossToProj = flatDir.scale(-1.0D);
            Vec3 bossLeft = getLateralDir(bossToProj, true);
            Vec3 lateralOffset = bodyCenter.subtract(closestPoint);
            lateralOffset = new Vec3(lateralOffset.x, 0.0D, lateralOffset.z);

            double sideSign = lateralOffset.dot(bossLeft);
            boolean dodgeLeft = Math.abs(sideSign) > 0.12D ? (sideSign > 0.0D) : this.random.nextBoolean();
            Vec3 primaryDir = dodgeLeft ? bossLeft : bossLeft.scale(-1.0D);
            Vec3 fallbackDir = primaryDir.scale(-1.0D);

            boolean chosenLeft = dodgeLeft;
            Vec3 chosenDir = primaryDir;
            if (!isDirectionClear(primaryDir, 2.7D)) {
                if (isDirectionClear(fallbackDir, 2.7D)) {
                    chosenLeft = !dodgeLeft;
                    chosenDir = fallbackDir;
                } else {
                    this.dodgeCooldown = 20;
                    return;
                }
            }

            // Start urgent sidestep immediately and optionally chain a weave or counter-pounce!
            this.actionQueue.clear();
            this.startAction(chosenLeft ? "sidestep_left" : "sidestep_right", 13, 11);
            this.pendingImpulse = computeSidestepImpulse(chosenDir, 2.8D);
            this.dodgeCooldown = 30;
            this.playSound(ModSounds.CYCLOPS_STEP.get(), 0.78F, 1.15F);

            float followRoll = this.random.nextFloat();
            LivingEntity activeTarget = this.getTarget();
            double distToTarget = activeTarget != null ? horizontalDist(this, activeTarget) : 99.0D;
            if (followRoll < 0.25F) {
                this.actionQueue.addLast(QueuedStep.sidestep(!chosenLeft, 2.3D));
            } else if (followRoll < 0.45F && this.pounceCooldown <= 0 && distToTarget >= 3.5D && distToTarget <= 12.2D) {
                this.actionQueue.addLast(QueuedStep.pounceCharge());
            }
            return;
        }
    }

    @Override
    protected void tickDeath() {
        this.deathTicksCustom++;
        if (this.deathTicksCustom == 52 && !this.level().isClientSide) {
            this.level().broadcastEntityEvent(this, (byte) 60);
            this.remove(RemovalReason.KILLED);
        }
    }

    private java.util.List<UtahraptorMinionEntity> getAlivePackMinions(ServerLevel sl) {
        java.util.List<UtahraptorMinionEntity> alive = new java.util.ArrayList<>();
        java.util.Iterator<UUID> it = this.packMinionUuids.iterator();
        while (it.hasNext()) {
            UUID id = it.next();
            Entity e = sl.getEntity(id);
            if (e instanceof UtahraptorMinionEntity m && m.isAlive()) {
                alive.add(m);
            } else if (this.tickCount > 20) {
                it.remove();
            }
        }
        return alive;
    }

    private void triggerPhase2(ServerLevel sl, LivingEntity target) {
        this.phase2Started = true;
        this.entityData.set(DATA_PHASE2, true);
        this.packCleared = false;
        this.phase2State = Phase2State.PACK_HARASS;
        this.phase2StateTimer = 240;
        this.packOrderCooldown = 60;
        this.phase2RoarTicks = Config.enableBossCinematics ? PHASE2_INTRO_TICKS : 30;
        this.packMinionUuids.clear();

        this.actionQueue.clear();
        this.startAction("phase2_roar", 56, 56);
        this.playSound(ModSounds.CYCLOPS_PACK_CALL.get(), 1.9F, 1.0F);
        ModNetwork.sendCameraShake(sl, this.position(), 44.0D, 1.25F, 24);

        this.packOrbitAngle = this.random.nextDouble() * Math.PI * 2.0D;

        me.karadayi.primalsovereign.world.CyclopsArenaManager.ArenaRecord arena =
                me.karadayi.primalsovereign.world.CyclopsArenaManager.findNearestArena(sl, this.position(), 44.0D);

        Vec3 carFocus;
        Vec3 commsFocus;
        Vec3 centerPos;

        if (arena != null) {
            net.minecraft.core.Direction entranceDir = arena.entranceDir;
            net.minecraft.core.Direction rightDir = entranceDir.getOpposite().getClockWise();
            int floorY = arena.center.getY() - 1;
            centerPos = me.karadayi.primalsovereign.world.CyclopsArenaManager.toWorldVec(arena.center, floorY, 0.0D, 1.0D, 0.0D, rightDir, entranceDir);
            carFocus = me.karadayi.primalsovereign.world.CyclopsArenaManager.toWorldVec(arena.center, floorY, 20.5D, 1.0D, 1.5D, rightDir, entranceDir);
            commsFocus = me.karadayi.primalsovereign.world.CyclopsArenaManager.toWorldVec(arena.center, floorY, -20.5D, 1.0D, -2.5D, rightDir, entranceDir);

            // Group 1 (3 minions at the right breach & overturned military vehicle)
            // #0 Perched EXACTLY on top of the rotated vehicle (+2.534 blocks above floorY+1 = floorY+3.534)
            Vec3 carTop = me.karadayi.primalsovereign.world.CyclopsArenaManager.toWorldVec(arena.center, floorY, 16.0D, 3.534D, 4.0D, rightDir, entranceDir);
            Vec3 carJumpDest = me.karadayi.primalsovereign.world.CyclopsArenaManager.toWorldVec(arena.center, floorY, 9.5D, 1.0D, 2.5D, rightDir, entranceDir);
            spawnCinematicMinion(sl, target, carTop, true, 92, PHASE2_INTRO_TICKS, carJumpDest);

            // #1 Already walking through the breach beside the vehicle
            Vec3 carMid = me.karadayi.primalsovereign.world.CyclopsArenaManager.toWorldVec(arena.center, floorY, 20.5D, 1.0D, -0.5D, rightDir, entranceDir);
            Vec3 carWalkDest1 = me.karadayi.primalsovereign.world.CyclopsArenaManager.toWorldVec(arena.center, floorY, 10.0D, 1.0D, -1.0D, rightDir, entranceDir);
            spawnCinematicMinion(sl, target, carMid, false, 46, PHASE2_INTRO_TICKS, carWalkDest1);

            // #2 Emerging slightly behind the rubble
            Vec3 carBack = me.karadayi.primalsovereign.world.CyclopsArenaManager.toWorldVec(arena.center, floorY, 24.5D, 1.0D, 0.8D, rightDir, entranceDir);
            Vec3 carWalkDest2 = me.karadayi.primalsovereign.world.CyclopsArenaManager.toWorldVec(arena.center, floorY, 12.0D, 1.0D, 0.5D, rightDir, entranceDir);
            spawnCinematicMinion(sl, target, carBack, false, 58, PHASE2_INTRO_TICKS, carWalkDest2);

            // Group 2 (3 minions at the left breach & fallen comms outpost)
            // #3 Already inside approaching the helipad
            Vec3 commsIn = me.karadayi.primalsovereign.world.CyclopsArenaManager.toWorldVec(arena.center, floorY, -13.0D, 1.0D, -2.5D, rightDir, entranceDir);
            Vec3 commsDest3 = me.karadayi.primalsovereign.world.CyclopsArenaManager.toWorldVec(arena.center, floorY, -6.5D, 1.0D, -1.5D, rightDir, entranceDir);
            spawnCinematicMinion(sl, target, commsIn, false, 102, PHASE2_INTRO_TICKS, commsDest3);

            // #4 Perched on the broken wall blocks next to the comms breach
            Vec3 wallPerch = me.karadayi.primalsovereign.world.CyclopsArenaManager.toWorldVec(arena.center, floorY, -23.5D, 4.0D, -7.2D, rightDir, entranceDir);
            Vec3 wallJumpDest = me.karadayi.primalsovereign.world.CyclopsArenaManager.toWorldVec(arena.center, floorY, -12.0D, 1.0D, -5.0D, rightDir, entranceDir);
            spawnCinematicMinion(sl, target, wallPerch, true, 148, PHASE2_INTRO_TICKS, wallJumpDest);

            // #5 Stepping past the fallen comms outpost
            Vec3 commsBack = me.karadayi.primalsovereign.world.CyclopsArenaManager.toWorldVec(arena.center, floorY, -22.0D, 1.0D, -1.8D, rightDir, entranceDir);
            Vec3 commsDest5 = me.karadayi.primalsovereign.world.CyclopsArenaManager.toWorldVec(arena.center, floorY, -10.5D, 1.0D, -1.2D, rightDir, entranceDir);
            spawnCinematicMinion(sl, target, commsBack, false, 112, PHASE2_INTRO_TICKS, commsDest5);
        } else {
            // Flat-world fallback when spawned outside an arena
            centerPos = target.position();
            carFocus = centerPos.add(11.0D, 0.0D, 0.0D);
            commsFocus = centerPos.add(-11.0D, 0.0D, 0.0D);
            for (int i = 0; i < 3; i++) {
                Vec3 s = carFocus.add(i * 1.6D, 0.0D, (i - 1) * 2.2D);
                spawnCinematicMinion(sl, target, s, false, 46 + i * 10, PHASE2_INTRO_TICKS, centerPos.add(5.5D, 0.0D, (i - 1) * 1.8D));
            }
            for (int i = 0; i < 3; i++) {
                Vec3 s = commsFocus.add(-i * 1.6D, 0.0D, (i - 1) * 2.2D);
                spawnCinematicMinion(sl, target, s, false, 102 + i * 10, PHASE2_INTRO_TICKS, centerPos.add(-5.5D, 0.0D, (i - 1) * 1.8D));
            }
        }

        // Trigger the 3-shot Phase 2 pack summon cutscene for nearby players if cinematics are enabled
        if (Config.enableBossCinematics) {
            AABB notifyBox = this.getBoundingBox().inflate(48.0D, 24.0D, 48.0D);
            for (ServerPlayer sp : sl.getEntitiesOfClass(ServerPlayer.class, notifyBox, p -> !p.isSpectator())) {
                ModNetwork.sendCyclopsPhase2(sp, this.getId(), carFocus, commsFocus, centerPos, PHASE2_INTRO_TICKS);
            }
        }

        this.packInitialMaxHp = Math.max(1.0F, this.packMinionUuids.size() * 55.0F);
        this.packBossEvent.setProgress(1.0F);
        this.packBossEvent.setVisible(true);
    }

    private void spawnCinematicMinion(ServerLevel sl, LivingEntity target, Vec3 spawnPos,
                                      boolean perched, int holdOrDelayTicks, int totalTicks, Vec3 destPos) {
        UtahraptorMinionEntity minion = ModEntities.UTAHRAPTOR_MINION.get().create(sl);
        if (minion == null) return;
        float yaw = (float) (Mth.atan2(target.getZ() - spawnPos.z, target.getX() - spawnPos.x) * Mth.RAD_TO_DEG) - 90.0F;
        minion.moveTo(spawnPos.x, spawnPos.y, spawnPos.z, yaw, 0.0F);
        minion.setOwnerBossUuid(this.getUUID());
        minion.setPersistenceRequired();
        minion.setTarget(target);
        if (perched) {
            minion.startCinematicPerch(spawnPos, target, holdOrDelayTicks, totalTicks, destPos);
        } else {
            minion.startCinematicWalk(destPos, target, holdOrDelayTicks, totalTicks);
        }
        sl.addFreshEntity(minion);
        this.packMinionUuids.add(minion.getUUID());
        sl.sendParticles(ParticleTypes.POOF, spawnPos.x, spawnPos.y + 0.3D, spawnPos.z, 8, 0.4D, 0.25D, 0.4D, 0.04D);
    }

    private void redirectDamageToPack(ServerLevel sl, float amount, DamageSource source) {
        java.util.List<UtahraptorMinionEntity> alive = getAlivePackMinions(sl);
        if (alive.isEmpty()) {
            return;
        }
        float remaining = amount;
        for (UtahraptorMinionEntity m : alive) {
            if (remaining <= 0.0F) break;
            float take = Math.min(m.getHealth(), remaining);
            m.hurt(source, take);
            remaining -= take;
        }
        updatePackBossBar(sl);
    }

    private void updatePackBossBar(ServerLevel sl) {
        java.util.List<UtahraptorMinionEntity> alive = getAlivePackMinions(sl);
        if (alive.isEmpty()) {
            if (this.tickCount <= 20 && !this.packMinionUuids.isEmpty()) {
                return;
            }
            this.packCleared = true;
            this.packBossEvent.setVisible(false);
            this.playSound(ModSounds.CYCLOPS_ROAR_CHALLENGE.get(), 1.8F, 1.0F);
            ModNetwork.sendCameraShake(sl, this.position(), 40.0D, 1.15F, 20);
            return;
        }
        float sumHp = 0.0F;
        for (UtahraptorMinionEntity m : alive) {
            sumHp += m.getHealth();
        }
        this.packBossEvent.setProgress(Mth.clamp(sumHp / this.packInitialMaxHp, 0.0F, 1.0F));
    }

    public double probeClearRadius(Vec3 center, double angleRad, double maxRadius) {
        Level level = this.level();
        int baseY = Mth.floor(center.y + 0.25D);
        double cos = Math.cos(angleRad);
        double sin = Math.sin(angleRad);
        double lastClearR = 0.0D;
        for (double r = 1.5D; r <= maxRadius; r += 0.75D) {
            int bx = Mth.floor(center.x + cos * r);
            int bz = Mth.floor(center.z + sin * r);
            boolean walkable = false;
            for (int dy = 2; dy >= -2; dy--) {
                BlockPos floorPos = new BlockPos(bx, baseY + dy - 1, bz);
                BlockPos bodyPos = new BlockPos(bx, baseY + dy, bz);
                BlockPos headPos = new BlockPos(bx, baseY + dy + 1, bz);
                if (!level.getBlockState(floorPos).getCollisionShape(level, floorPos).isEmpty()
                        && level.getBlockState(bodyPos).getCollisionShape(level, bodyPos).isEmpty()
                        && level.getBlockState(headPos).getCollisionShape(level, headPos).isEmpty()) {
                    walkable = true;
                    break;
                }
            }
            if (!walkable) {
                break;
            }
            lastClearR = r;
        }
        return lastClearR <= 0.0D ? 0.0D : Mth.clamp(lastClearR - 1.1D, 0.0D, maxRadius);
    }

    private static double wrapAngleTwoPi(double angle) {
        double twoPi = Math.PI * 2.0D;
        double a = angle % twoPi;
        return a < 0.0D ? a + twoPi : a;
    }

    private void tickPhase2Director(ServerLevel sl, LivingEntity target) {
        if (this.phase2RoarTicks > 0) {
            this.phase2RoarTicks--;
            return;
        }
        java.util.List<UtahraptorMinionEntity> alive = getAlivePackMinions(sl);
        updatePackBossBar(sl);
        if (this.packCleared || target == null || !target.isAlive()) {
            return;
        }

        // Dynamic wall-aware circular / arc-clamped pack formation
        final double twoPi = Math.PI * 2.0D;
        this.packOrbitAngle = wrapAngleTwoPi(this.packOrbitAngle + 0.022D);
        double ringRadius = (this.phase2State == Phase2State.DUEL_1V1) ? 11.0D : 8.0D;
        Vec3 center = target.position();

        java.util.List<UtahraptorMinionEntity> orbiting = new java.util.ArrayList<>();
        for (UtahraptorMinionEntity m : alive) {
            if (m.getTarget() != target && !m.isLatching()) {
                m.setTarget(target);
            }
            if (!m.isLatching() && m.getPackOrder() == UtahraptorMinionEntity.PackOrder.ORBIT) {
                orbiting.add(m);
            }
        }

        if (!orbiting.isEmpty()) {
            final int samples = 24;
            final double step = twoPi / samples;
            double[] clearRadii = new double[samples];
            boolean[] usable = new boolean[samples];
            int usableCount = 0;
            for (int k = 0; k < samples; k++) {
                double a = k * step;
                clearRadii[k] = probeClearRadius(center, a, ringRadius);
                if (clearRadii[k] >= 3.2D) {
                    usable[k] = true;
                    usableCount++;
                }
            }

            int orbitCount = orbiting.size();
            if (usableCount >= 22) {
                final double anchor = this.packOrbitAngle;
                orbiting.sort(java.util.Comparator.comparingDouble(m ->
                        wrapAngleTwoPi(Math.atan2(m.getZ() - center.z, m.getX() - center.x) - anchor)));
                for (int i = 0; i < orbitCount; i++) {
                    double slotAngle = anchor + i * (twoPi / orbitCount);
                    double slotRadius = Math.max(3.4D, probeClearRadius(center, slotAngle, ringRadius));
                    orbiting.get(i).setOrbitFormation(slotAngle, slotRadius, 1);
                }
            } else if (usableCount >= 1) {
                int bestStart = 0;
                int bestLen = 0;
                int curStart = 0;
                int curLen = 0;
                for (int i = 0; i < samples * 2; i++) {
                    int idx = i % samples;
                    if (usable[idx]) {
                        if (curLen == 0) curStart = idx;
                        curLen++;
                        if (curLen > bestLen && curLen <= samples) {
                            bestLen = curLen;
                            bestStart = curStart;
                        }
                    } else {
                        curLen = 0;
                    }
                }
                double arcStart = bestStart * step;
                double arcSpan = bestLen * step;
                double edgeMargin = Math.min(0.22D, arcSpan * 0.12D);

                this.packArcPhase += this.packArcDir * 0.012D;
                if (this.packArcPhase >= 1.0D) {
                    this.packArcPhase = 1.0D;
                    this.packArcDir = -1;
                } else if (this.packArcPhase <= -1.0D) {
                    this.packArcPhase = -1.0D;
                    this.packArcDir = 1;
                }
                double sway = this.packArcPhase * Math.min(0.18D, arcSpan * 0.08D);

                orbiting.sort(java.util.Comparator.comparingDouble(m ->
                        wrapAngleTwoPi(Math.atan2(m.getZ() - center.z, m.getX() - center.x) - arcStart)));
                double usableStart = arcStart + edgeMargin;
                double usableEnd = arcStart + arcSpan - edgeMargin;
                double clampMin = arcStart + edgeMargin * 0.5D;
                double clampMax = arcStart + arcSpan - edgeMargin * 0.5D;
                for (int i = 0; i < orbitCount; i++) {
                    double frac = orbitCount == 1 ? 0.5D : (double) i / (orbitCount - 1);
                    double rawAngle = Mth.lerp(frac, usableStart, usableEnd) + sway;
                    double slotAngle = Mth.clamp(rawAngle, clampMin, clampMax);
                    double slotRadius = Math.max(3.2D, probeClearRadius(center, slotAngle, ringRadius));
                    orbiting.get(i).setOrbitFormation(slotAngle, slotRadius, this.packArcDir);
                }
            } else {
                // Completely boxed in: tight fallback circle
                for (int i = 0; i < orbitCount; i++) {
                    double slotAngle = this.packOrbitAngle + i * (twoPi / orbitCount);
                    orbiting.get(i).setOrbitFormation(slotAngle, 3.5D, 1);
                }
            }
        }

        this.phase2StateTimer--;
        if (this.phase2StateTimer <= 0) {
            if (this.phase2State == Phase2State.PACK_HARASS) {
                // Switch to 1v1 Alpha Duel: minions open the ring and watch from outside
                this.phase2State = Phase2State.DUEL_1V1;
                this.phase2StateTimer = 180;
                for (UtahraptorMinionEntity m : alive) {
                    if (!m.isLatching()) {
                        m.setPackOrder(UtahraptorMinionEntity.PackOrder.ORBIT, 200, null);
                    }
                }
                this.playSound(ModSounds.CYCLOPS_ROAR_CHALLENGE.get(), 1.4F, 1.08F);
            } else {
                // Tactical Relevo: Cyclops retreats outward, pack closes back in
                this.phase2State = Phase2State.PACK_HARASS;
                this.phase2StateTimer = 240;
                this.packOrderCooldown = 30;
                this.actionQueue.clear();
                this.beginChain(target, QueuedStep.backstep(3.2D));
                this.playSound(ModSounds.CYCLOPS_PACK_CALL.get(), 1.35F, 1.08F);
            }
        }

        if (this.phase2State == Phase2State.DUEL_1V1) {
            return;
        }

        // PACK_HARASS: issue alternating turn-based harass & coordinated 1/2/3-limb grab orders
        if (this.packOrderCooldown > 0) {
            this.packOrderCooldown--;
            return;
        }

        java.util.List<UtahraptorMinionEntity> free = new java.util.ArrayList<>();
        for (UtahraptorMinionEntity m : alive) {
            if (!m.isLatching() && m.getPackOrder() == UtahraptorMinionEntity.PackOrder.ORBIT) {
                free.add(m);
            }
        }
        if (free.isEmpty()) {
            this.packOrderCooldown = 35;
            return;
        }

        java.util.Collections.shuffle(free, new java.util.Random(this.random.nextLong()));
        float roll = this.random.nextFloat();
        // ~30% chance for coordinated limb grabs (never twice in a row), ~70% turn-based claws/kicks/bites + backstep
        boolean doGrab = !this.lastPackOrderWasGrab && roll < 0.30F;
        if (doGrab) {
            this.lastPackOrderWasGrab = true;
            int grabCount = Math.min(free.size(), roll < 0.10F ? 3 : (roll < 0.20F ? 2 : 1));
            java.util.List<UtahraptorMinionEntity.LatchSlot> slotOrder =
                    new java.util.ArrayList<>(java.util.Arrays.asList(UtahraptorMinionEntity.LatchSlot.values()));
            java.util.Collections.shuffle(slotOrder, new java.util.Random(this.random.nextLong()));
            for (int i = 0; i < grabCount; i++) {
                free.get(i).setPackOrder(UtahraptorMinionEntity.PackOrder.LATCH_HOLD, 95, slotOrder.get(i % slotOrder.size()));
            }
            if (this.getCurrentAction().isEmpty()) {
                this.startAction("pack_command", 24, 24);
                this.playSound(ModSounds.CYCLOPS_PACK_CALL.get(), 1.35F, 1.12F);
            }
            this.packOrderCooldown = 90 + this.random.nextInt(30);
        } else {
            this.lastPackOrderWasGrab = false;
            // Turn-based hit-and-run: 1 or 2 minions dart in with claws, sickle kicks, or snap bites, then backstep
            int harassCount = Math.min(free.size(), this.random.nextFloat() < 0.45F ? 2 : 1);
            for (int i = 0; i < harassCount; i++) {
                free.get(i).setPackOrder(UtahraptorMinionEntity.PackOrder.HARASS, 110, null);
            }
            this.packOrderCooldown = 48 + this.random.nextInt(22);
        }
    }

    @Override
    public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        this.bossEvent.addPlayer(player);
        this.packBossEvent.addPlayer(player);
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        this.bossEvent.removePlayer(player);
        this.packBossEvent.removePlayer(player);
    }

    @Override
    public void setCustomName(Component name) {
        super.setCustomName(name);
        this.bossEvent.setName(this.getDisplayName());
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (this.inArenaIntro && !source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return false;
        }
        // Phase 2 mandatory kill order & shared Pack HP:
        if (this.phase2Started && !this.packCleared
                && !source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)
                && this.level() instanceof ServerLevel sl) {
            java.util.List<UtahraptorMinionEntity> alive = getAlivePackMinions(sl);
            if (!alive.isEmpty()) {
                if (this.phase2State == Phase2State.DUEL_1V1) {
                    // Damage in 1v1 drains the Pack's shared HP (Cyclops cannot die before minions fall)
                    this.redirectDamageToPack(sl, amount, source);
                    this.playSound(ModSounds.CYCLOPS_HURT.get(), 0.95F, 1.05F);
                    return true;
                } else {
                    // Hit outside 1v1: reduced damage routed to pack + minions rush to HOLD player + Cyclops retreats
                    this.redirectDamageToPack(sl, amount * 0.25F, source);
                    if (source.getEntity() instanceof LivingEntity attacker && attacker.isAlive()) {
                        int intercept = 0;
                        for (UtahraptorMinionEntity m : alive) {
                            if (!m.isLatching() && intercept < 2) {
                                m.setTarget(attacker);
                                m.setPackOrder(UtahraptorMinionEntity.PackOrder.LATCH_HOLD, 85, null);
                                intercept++;
                            }
                        }
                        if (this.getCurrentAction().isEmpty() && this.onGround()) {
                            this.beginChain(attacker, QueuedStep.backstep(3.2D));
                        }
                    }
                    this.playSound(SoundEvents.SHIELD_BLOCK, 1.0F, 1.25F);
                    return true;
                }
            }
        }
        if ("pounce_rebound".equals(this.getCurrentAction())) {
            amount *= 1.35F;
        }
        boolean damaged = super.hurt(source, amount);
        if (!damaged || this.level().isClientSide || this.isDeadOrDying()) {
            return damaged;
        }

        // Break-out interrupt while pinning a player (ally or victim)
        if ("pounce_pin".equals(this.getCurrentAction())) {
            this.pinDamageTaken += amount;
            if (this.pinDamageTaken >= 18.0F) {
                this.actionQueue.clear();
                this.clearAction();
                this.punishRecoveryTicks = 26;
                this.attackCooldown = 18;
                this.pounceCooldown = 150;
                Vec3 back = this.getFlatForward().scale(-1.0D);
                this.applyJumpVelocity(new Vec3(back.x * 0.42D, 0.24D, back.z * 0.42D));
                this.playSound(ModSounds.CYCLOPS_HURT.get(), 1.2F, 0.96F);
                return true;
            }
        }

        this.recentHitsTaken++;
        this.recentHitDecayTimer = 50;

        Entity attackerEntity = source.getEntity();
        // NEVER interrupt active animations (protects pounce_rebound, pounce_getup, pounce_pin, punish windows)
        if (!this.getCurrentAction().isEmpty() || this.punishRecoveryTicks > 0
                || !(attackerEntity instanceof LivingEntity attacker) || !attacker.isAlive()) {
            return true;
        }

        double hDist = horizontalDist(this, attacker);
        double fDot = this.forwardDotTo(attacker.position());
        boolean blindOrBehind = fDot < -0.10D || this.isInRightEyeBlindSpot(attacker.position());

        if (source.isIndirect()) {
            this.setTarget(attacker);
            this.faceTarget(attacker, 48.0F);
            this.moveMode = MoveMode.CHASE_RUN;
            this.moveModeTimer = 36;
            return true;
        }

        // Close melee hit from behind or blind right eye
        if (blindOrBehind && hDist <= 4.6D && this.counterCooldown <= 0 && this.random.nextFloat() < 0.65F) {
            this.recentHitsTaken = 0;
            this.counterCooldown = 38 + this.random.nextInt(13);
            if (this.isInRightEyeBlindSpot(attacker.position()) && fDot >= -0.10D && this.random.nextFloat() < 0.55F) {
                if (this.random.nextFloat() < 0.45F) {
                    this.beginChain(attacker, QueuedStep.clawSwipeRight(), QueuedStep.sidestep(false, 2.2D));
                } else {
                    this.beginChain(attacker, QueuedStep.clawSwipeRight());
                }
            } else if (this.pounceCooldown <= 0 && this.random.nextFloat() < 0.45F) {
                this.beginChain(attacker, QueuedStep.tailWhip(), QueuedStep.backstep(3.4D), QueuedStep.pounceCharge());
            } else {
                this.beginChain(attacker, QueuedStep.tailWhip(), QueuedStep.backstep(2.8D));
            }
            return true;
        }

        // Frontal / flank intelligent sword-hit counter (38% hit 1, 50% hit 2, 100% hit 3)
        if (hDist <= 5.2D && this.counterCooldown <= 0) {
            float chance = (this.recentHitsTaken >= 3) ? 1.0F : (this.recentHitsTaken == 2 ? 0.50F : 0.38F);
            if (this.random.nextFloat() < chance) {
                this.recentHitsTaken = 0;
                this.counterCooldown = 38 + this.random.nextInt(13);
                triggerMeleeCounter(attacker, hDist, fDot);
                return true;
            }
        }

        // Otherwise take the hit normally and keep orbiting/flanking aggressively
        this.moveMode = MoveMode.FLANK_RUN;
        this.moveModeTimer = 24;
        return true;
    }

    private void triggerMeleeCounter(LivingEntity attacker, double hDist, double fDot) {
        Vec3 away = this.position().subtract(attacker.position());
        away = new Vec3(away.x, 0.0D, away.z);
        away = away.lengthSqr() > 1.0E-4D ? away.normalize() : this.getFlatForward().scale(-1.0D);
        double clearBack = resolveBackstepDistance(away, BACKSTEP_MAX_BLOCKS);

        float roll = this.random.nextFloat();
        // 35%: Push-away counter (sickle_kick / snap_bite front, tail_whip flank)
        if (roll < 0.35F && hDist <= 4.5D) {
            if (fDot >= 0.15D) {
                float frontRoll = this.random.nextFloat();
                if (frontRoll < 0.35F && clearBack >= 1.6D) {
                    this.beginChain(attacker, QueuedStep.snapBite(), QueuedStep.backstep(2.0D));
                } else if (frontRoll < 0.65F && clearBack >= 1.6D) {
                    this.beginChain(attacker, QueuedStep.sickleKick(), QueuedStep.backstep(1.9D));
                } else {
                    this.beginChain(attacker, QueuedStep.sickleKick());
                }
            } else {
                boolean left = this.random.nextBoolean();
                this.beginChain(attacker, QueuedStep.tailWhip(), QueuedStep.sidestep(left, 2.3D));
            }
            return;
        }

        // 35%: Tactical backstep (strictly 1.0–4.0 blocks)
        if (roll < 0.70F && clearBack >= 1.5D) {
            if (clearBack >= 3.3D && this.pounceCooldown <= 0 && this.random.nextFloat() < 0.50F) {
                this.beginChain(attacker, QueuedStep.backstep(Math.min(clearBack, 3.8D)), QueuedStep.pounceCharge());
            } else if (clearBack >= 2.3D && this.random.nextFloat() < 0.45F) {
                boolean left = this.random.nextBoolean();
                this.beginChain(attacker, QueuedStep.backstep(Math.min(clearBack, 2.8D)), QueuedStep.sidestep(left, 2.3D));
            } else {
                this.beginChain(attacker, QueuedStep.backstep(Math.min(clearBack, 1.9D)), QueuedStep.biteLunge());
            }
            return;
        }

        // 30%: Multi-step evasive weave (R->L, L->R, sidestep->backstep, sidestep->swipe/bite)
        boolean firstLeft = this.random.nextBoolean();
        float weaveRoll = this.random.nextFloat();
        if (weaveRoll < 0.35F) {
            this.beginChain(attacker, QueuedStep.sidestep(firstLeft, 2.2D), QueuedStep.sidestep(!firstLeft, 2.4D));
        } else if (weaveRoll < 0.62F && clearBack >= 1.8D) {
            this.beginChain(attacker, QueuedStep.sidestep(firstLeft, 2.2D), QueuedStep.backstep(Math.min(clearBack, 3.0D)));
        } else if (weaveRoll < 0.82F) {
            this.beginChain(attacker, QueuedStep.sidestep(firstLeft, 2.2D), QueuedStep.clawSwipeLeft());
        } else {
            this.beginChain(attacker, QueuedStep.sidestep(firstLeft, 2.2D), QueuedStep.biteLunge());
        }
    }

    @Override
    public boolean causeFallDamage(float fallDistance, float damageMultiplier, DamageSource source) {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return false;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return ModSounds.CYCLOPS_AMBIENT.get();
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource damageSource) {
        return ModSounds.CYCLOPS_HURT.get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return ModSounds.CYCLOPS_DEATH.get();
    }

    @Override
    public void die(DamageSource cause) {
        this.releasePinnedTarget();
        this.packBossEvent.setVisible(false);
        super.die(cause);
        if (this.level() instanceof ServerLevel serverLevel) {
            Advancement adv = serverLevel.getServer().getAdvancements()
                    .getAdvancement(new ResourceLocation(Primalsovereign.MODID, "kill_cyclops_utahraptor"));
            if (adv != null) {
                AABB rewardBox = this.getBoundingBox().inflate(56.0D);
                for (ServerPlayer sp : serverLevel.getEntitiesOfClass(ServerPlayer.class, rewardBox)) {
                    if (!sp.isSpectator()) {
                        var progress = sp.getAdvancements().getOrStartProgress(adv);
                        if (!progress.isDone()) {
                            for (String criterion : progress.getRemainingCriteria()) {
                                sp.getAdvancements().award(adv, criterion);
                            }
                        }
                    }
                }
            }
        }
    }

    @Override
    public void remove(Entity.RemovalReason reason) {
        this.releasePinnedTarget();
        super.remove(reason);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("IntroPlayed", this.introPlayed);
        tag.putBoolean("Phase2Started", this.phase2Started);
        tag.putBoolean("PackCleared", this.packCleared);
        tag.putFloat("PackInitialMaxHp", this.packInitialMaxHp);
        tag.putBoolean("HpScaled", this.hpScaledForCombat);
        ListTag minionsTag = new ListTag();
        for (UUID uuid : this.packMinionUuids) {
            minionsTag.add(NbtUtils.createUUID(uuid));
        }
        tag.put("PackMinions", minionsTag);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.introPlayed = tag.getBoolean("IntroPlayed");
        this.phase2Started = tag.getBoolean("Phase2Started");
        this.packCleared = tag.getBoolean("PackCleared");
        if (tag.contains("PackInitialMaxHp")) {
            this.packInitialMaxHp = Math.max(1.0F, tag.getFloat("PackInitialMaxHp"));
        }
        this.hpScaledForCombat = tag.getBoolean("HpScaled");
        this.packMinionUuids.clear();
        if (tag.contains("PackMinions", Tag.TAG_LIST)) {
            ListTag minionsTag = tag.getList("PackMinions", Tag.TAG_INT_ARRAY);
            for (Tag entry : minionsTag) {
                this.packMinionUuids.add(NbtUtils.loadUUID(entry));
            }
        }
        this.entityData.set(DATA_PHASE2, this.phase2Started);
        this.packBossEvent.setVisible(this.phase2Started && !this.packCleared);
        if (this.hasCustomName()) {
            this.bossEvent.setName(this.getDisplayName());
        }
    }

    private void faceTarget(LivingEntity target, float maxTurn) {
        double dx = target.getX() - this.getX();
        double dz = target.getZ() - this.getZ();
        float targetYaw = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0F;
        this.setYRot(Mth.approachDegrees(this.getYRot(), targetYaw, maxTurn));
        this.yBodyRot = Mth.approachDegrees(this.yBodyRot, this.getYRot(), maxTurn + 6.0F);
        this.yHeadRot = this.getYRot();
    }

    private void applyHit(LivingEntity target, float damage, double knockback, boolean applyBleed) {
        if (target == null || !target.isAlive()) return;
        float scaledDamage = damage * 1.65F * (float) Config.cyclopsDamageMultiplier;
        boolean hit = target.hurt(this.damageSources().mobAttack(this), scaledDamage);
        if (hit) {
            Vec3 push = target.position().subtract(this.position());
            push = new Vec3(push.x, 0.0D, push.z);
            if (push.lengthSqr() > 1.0E-4D) {
                push = push.normalize().scale(knockback);
                target.push(push.x, Math.min(0.35D, knockback * 0.25D), push.z);
            }
            if (applyBleed) {
                target.addEffect(new MobEffectInstance(ModEffects.BLEEDING.get(), 80, 0));
            }
        }
    }

    private boolean tryDirectionalHit(LivingEntity target, double maxDist, double minForwardDot,
                                      float damage, double knockback, boolean applyBleed, boolean guardBreak) {
        if (target == null || !target.isAlive() || this.hitTargetsThisSwing.contains(target.getId())) {
            return false;
        }
        double hDist = horizontalDist(this, target);
        if (hDist > maxDist || Math.abs(target.getY() - this.getY()) > 2.6D) {
            return false;
        }
        if (this.forwardDotTo(target.position()) < minForwardDot) {
            return false;
        }
        this.hitTargetsThisSwing.add(target.getId());
        boolean brokeShield = false;
        if (guardBreak && this.isPlayerBlockingFacingMe(target) && target instanceof Player player) {
            player.getCooldowns().addCooldown(Items.SHIELD, 35);
            player.disableShield(true);
            brokeShield = true;
            this.playSound(SoundEvents.SHIELD_BREAK, 1.0F, 0.9F);
            if (this.level() instanceof ServerLevel sl) {
                sl.sendParticles(ParticleTypes.CRIT, target.getX(), target.getY() + 1.0D, target.getZ(), 10, 0.3D, 0.3D, 0.3D, 0.1D);
            }
        }
        this.applyHit(target, damage, knockback, applyBleed);
        return brokeShield;
    }

    private boolean isPlayerBlockingFacingMe(LivingEntity target) {
        if (!(target instanceof Player player) || !player.isBlocking()) {
            return false;
        }
        Vec3 look = player.getViewVector(1.0F).normalize();
        Vec3 toBoss = this.position().subtract(player.position());
        toBoss = new Vec3(toBoss.x, 0.0D, toBoss.z);
        if (toBoss.lengthSqr() < 1.0E-4D) return false;
        return look.dot(toBoss.normalize()) > 0.25D;
    }

    private boolean isPlayerDrawingRangedWeapon(LivingEntity target) {
        if (!(target instanceof Player player) || !player.isUsingItem()) return false;
        ItemStack using = player.getUseItem();
        return using.getItem() instanceof BowItem || using.getItem() instanceof CrossbowItem;
    }

    private boolean isPlayerHealingOrEating(LivingEntity target) {
        if (!(target instanceof Player player) || !player.isUsingItem()) return false;
        ItemStack using = player.getUseItem();
        return using.isEdible() || using.is(Items.POTION);
    }

    private boolean canSteerDirectly(Vec3 dest) {
        if (this.horizontalCollision || Math.abs(dest.y - this.getY()) > 2.0D) {
            return false;
        }
        Vec3 diff = new Vec3(dest.x - this.getX(), 0.0D, dest.z - this.getZ());
        double dist = diff.length();
        if (dist < 0.2D) {
            return true;
        }
        return isDirectionClear(diff.scale(1.0D / dist), Math.min(4.0D, dist));
    }

    private static class CyclopsPhase1CombatGoal extends Goal {
        private final CyclopsUtahraptorEntity boss;

        public CyclopsPhase1CombatGoal(CyclopsUtahraptorEntity boss) {
            this.boss = boss;
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            if (boss.inArenaIntro) {
                return false;
            }
            LivingEntity target = boss.getTarget();
            return target != null && target.isAlive() && !boss.isDeadOrDying();
        }

        @Override
        public boolean canContinueToUse() {
            return canUse();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void start() {
            boss.setAggressive(true);
            boss.moveMode = MoveMode.STALK_WALK;
            boss.moveModeTimer = 32;
            boss.repathTicks = 0;
            boss.stuckTicks = 0;
        }

        @Override
        public void stop() {
            boss.setAggressive(false);
            boss.getNavigation().stop();
            boss.setSprintingAnim(false);
            boss.actionQueue.clear();
            if (!boss.isDeadOrDying()) {
                boss.clearAction();
            }
        }

        @Override
        public void tick() {
            LivingEntity target = boss.getTarget();
            if (target == null) return;

            double hDist = horizontalDist(boss, target);
            String action = boss.getCurrentAction();

            updatePlayerObservations(target, hDist);

            if (!action.isEmpty()) {
                boss.getNavigation().stop();
                boss.setSprintingAnim(false);
                boss.stuckTicks = 0;
                tickActiveAction(action, target, hDist);
                // Immediately resume movement on the exact tick an action clears (zero dead-stop frame!)
                if (boss.getCurrentAction().isEmpty()) {
                    tickTacticalMovement(target, hDist);
                }
                return;
            }

            if (!boss.introPlayed && hDist < 24.0D) {
                boss.introPlayed = true;
                boss.startAction("intro", 68);
                boss.playSound(ModSounds.CYCLOPS_ROAR_CHALLENGE.get(), 1.6F, 1.0F);
                return;
            }

            // Track if boss got stuck trying to move
            double mdx = boss.getX() - boss.xo;
            double mdz = boss.getZ() - boss.zo;
            if (mdx * mdx + mdz * mdz < 0.0015D) {
                boss.stuckTicks++;
                if (boss.stuckTicks >= 6) {
                    boss.stuckTicks = 0;
                    if (boss.strafeFlipCooldown <= 0) {
                        boss.strafeDir = -boss.strafeDir;
                        boss.strafeFlipCooldown = 18;
                    }
                    if (boss.moveMode == MoveMode.STALK_WALK) {
                        boss.moveMode = MoveMode.FLANK_RUN;
                        boss.moveModeTimer = 24;
                    }
                    boss.repathTicks = 0;
                    boss.getNavigation().moveTo(target, boss.moveMode == MoveMode.STALK_WALK ? 0.36D : 1.10D);
                }
            } else {
                boss.stuckTicks = 0;
            }

            // During Phase 2 PACK_HARASS, Cyclops commands from a dedicated outer perimeter ring
            if (boss.phase2Started && !boss.packCleared && boss.phase2State == Phase2State.PACK_HARASS) {
                tickPackHarassPerimeter(target, hDist);
                return;
            }

            tickTacticalMovement(target, hDist);

            if (boss.attackCooldown > 0 || boss.punishRecoveryTicks > 0) return;

            // 1. Heal/eat punish at mid-range (~0.35s fair reaction delay)
            if (boss.playerHealWatchTicks >= 7 && hDist >= 3.2D && hDist <= 12.2D
                    && !boss.isInRightEyeBlindSpot(target.position())) {
                boss.playerHealWatchTicks = 0;
                if (hDist >= 5.2D && boss.onGround()) {
                    boss.recordPattern("pounce");
                    boss.beginChain(target, QueuedStep.pounceCharge());
                } else {
                    boss.recordPattern("bite_chain");
                    boss.beginChain(target, QueuedStep.biteLunge(), QueuedStep.sickleKick());
                }
                return;
            }

            // 2. Anti-crit-jump spacing: punish players spamming sprint-jump falling crits
            if (boss.playerAirJumpTicks >= 6 && hDist <= 5.2D && boss.counterCooldown <= 0
                    && boss.onGround() && !boss.isInRightEyeBlindSpot(target.position())) {
                boss.playerAirJumpTicks = 0;
                boss.counterCooldown = 42;
                Vec3 away = boss.position().subtract(target.position());
                away = new Vec3(away.x, 0.0D, away.z).normalize();
                float jumpRoll = boss.random.nextFloat();
                if (jumpRoll < 0.42F && boss.resolveBackstepDistance(away, 1.9D) >= 1.2D) {
                    boss.beginChain(target, QueuedStep.backstep(1.9D), QueuedStep.biteLunge());
                } else if (jumpRoll < 0.74F) {
                    boolean left = boss.random.nextBoolean();
                    boss.beginChain(target, QueuedStep.sidestep(left, 2.3D), QueuedStep.sickleKick());
                } else {
                    boss.beginChain(target, QueuedStep.groundKickSlash());
                }
                return;
            }

            // 3. Bow anticipation weave when player holds draw in healthy FOV
            if (boss.playerBowWatchTicks >= 11 && hDist >= 5.0D && boss.dodgeCooldown <= 0
                    && !boss.isInRightEyeBlindSpot(target.position()) && boss.random.nextFloat() < 0.68F) {
                boss.playerBowWatchTicks = 0;
                boolean left = boss.random.nextBoolean();
                if (boss.random.nextFloat() < 0.45F) {
                    boss.beginChain(target, QueuedStep.sidestep(left, 2.3D), QueuedStep.sidestep(!left, 2.4D));
                } else {
                    boss.beginChain(target, QueuedStep.sidestep(left, 2.5D));
                }
                return;
            }

            // 4. Alpha intimidation bark (pack_command) safely at mid-range
            if (boss.barkCooldown <= 0 && hDist >= 7.5D && hDist <= 12.0D
                    && boss.playerBowWatchTicks == 0 && boss.onGround()
                    && !boss.isInRightEyeBlindSpot(target.position())
                    && boss.random.nextFloat() < 0.015F) {
                boss.barkCooldown = 190 + boss.random.nextInt(60);
                boss.beginChain(target, QueuedStep.packCommand());
                return;
            }

            // 5. Ballistic high pounce strictly [3.0, 12.0] blocks
            boolean turtleShield = boss.playerShieldHoldTicks >= 20;
            float pounceChance = turtleShield ? 0.16F : 0.68F;
            if (hDist >= 3.6D && hDist <= 12.2D && boss.pounceCooldown <= 0 && boss.onGround()
                    && !boss.wasRecentlyUsed("pounce") && boss.random.nextFloat() < pounceChance) {
                // Only launch short pounces (3.6–5.5) occasionally as a snap ambush
                if (hDist >= 5.5D || boss.random.nextFloat() < 0.30F) {
                    boss.recordPattern("pounce");
                    boss.beginChain(target, QueuedStep.pounceCharge());
                    return;
                }
            }

            if (hDist > 5.2D) return;

            // 6. Rear punish -> tail_whip chained into backstep (+ optional pounce)
            if (boss.forwardDotTo(target.position()) < -0.15D) {
                boss.recordPattern("tail_whip");
                if (boss.pounceCooldown <= 0 && boss.random.nextFloat() < 0.45F) {
                    boss.beginChain(target, QueuedStep.tailWhip(), QueuedStep.backstep(3.4D), QueuedStep.pounceCharge());
                } else {
                    boss.beginChain(target, QueuedStep.tailWhip(), QueuedStep.backstep(2.6D));
                }
                return;
            }

            chooseMeleePattern(target, turtleShield);
        }

        private void updatePlayerObservations(LivingEntity target, double hDist) {
            if (boss.isPlayerBlockingFacingMe(target)) {
                boss.playerShieldHoldTicks = Math.min(80, boss.playerShieldHoldTicks + 1);
            } else {
                boss.playerShieldHoldTicks = Math.max(0, boss.playerShieldHoldTicks - 2);
            }

            if (boss.isPlayerHealingOrEating(target)) {
                boss.playerHealWatchTicks++;
            } else {
                boss.playerHealWatchTicks = 0;
            }

            if (boss.isPlayerDrawingRangedWeapon(target)) {
                boss.playerBowWatchTicks++;
            } else {
                boss.playerBowWatchTicks = 0;
            }

            if (hDist <= 6.5D && !target.onGround() && target.getDeltaMovement().y < 0.08D) {
                boss.playerAirJumpTicks = Math.min(30, boss.playerAirJumpTicks + 1);
            } else {
                boss.playerAirJumpTicks = Math.max(0, boss.playerAirJumpTicks - 1);
            }
        }

        private void tickPackHarassPerimeter(LivingEntity target, double hDist) {
            boss.getLookControl().setLookAt(target, 32.0F, 30.0F);
            if (hDist < 7.8D && boss.dodgeCooldown <= 0 && boss.onGround() && boss.getCurrentAction().isEmpty()) {
                Vec3 away = boss.position().subtract(target.position());
                away = new Vec3(away.x, 0.0D, away.z);
                if (away.lengthSqr() < 1.0E-4D) {
                    away = boss.getFlatForward().scale(-1.0D);
                } else {
                    away = away.normalize();
                }
                if (boss.resolveBackstepDistance(away, 3.4D) >= 1.8D) {
                    boss.beginChain(target, QueuedStep.backstep(3.4D));
                } else {
                    Vec3 leftDir = getLateralDir(away.scale(-1.0D), true);
                    Vec3 rightDir = leftDir.scale(-1.0D);
                    if (boss.isDirectionClear(leftDir, 2.6D)) {
                        boss.beginChain(target, QueuedStep.sidestep(true, 2.6D));
                    } else if (boss.isDirectionClear(rightDir, 2.6D)) {
                        boss.beginChain(target, QueuedStep.sidestep(false, 2.6D));
                    }
                }
                boss.dodgeCooldown = 34;
                return;
            }

            final double desiredOuterR = 12.0D;
            double curAngle = Math.atan2(boss.getZ() - target.getZ(), boss.getX() - target.getX());
            double nextAngle = curAngle + boss.strafeDir * 0.28D;
            double clearR = boss.probeClearRadius(target.position(), nextAngle, desiredOuterR);
            if (clearR < 8.0D && boss.strafeFlipCooldown <= 0) {
                double altAngle = curAngle - boss.strafeDir * 0.28D;
                double altClearR = boss.probeClearRadius(target.position(), altAngle, desiredOuterR);
                if (altClearR > clearR + 0.8D) {
                    boss.strafeDir = -boss.strafeDir;
                    boss.strafeFlipCooldown = 28;
                    nextAngle = altAngle;
                    clearR = altClearR;
                }
            }

            double clampedR = clearR >= 8.2D ? Mth.clamp(clearR, 8.2D, desiredOuterR) : Math.max(5.5D, clearR);
            Vec3 dest = new Vec3(
                    target.getX() + Math.cos(nextAngle) * clampedR,
                    target.getY(),
                    target.getZ() + Math.sin(nextAngle) * clampedR);

            double speed;
            if (hDist > 16.5D) {
                boss.setSprintingAnim(true);
                speed = 0.95D;
            } else if (hDist < 9.2D) {
                boss.setSprintingAnim(false);
                speed = 0.52D;
            } else {
                boss.setSprintingAnim(false);
                speed = 0.38D;
            }

            if (boss.canSteerDirectly(dest)) {
                if (!boss.getNavigation().isDone()) {
                    boss.getNavigation().stop();
                }
                boss.getMoveControl().setWantedPosition(dest.x, dest.y, dest.z, speed);
                boss.repathTicks = 4;
            } else {
                double mdx = dest.x - boss.lastNavTargetX;
                double mdz = dest.z - boss.lastNavTargetZ;
                if (--boss.repathTicks <= 0 || (mdx * mdx + mdz * mdz) > 2.25D || boss.getNavigation().isDone()) {
                    boss.repathTicks = 5;
                    boss.lastNavTargetX = dest.x;
                    boss.lastNavTargetZ = dest.z;
                    if (!boss.getNavigation().moveTo(dest.x, dest.y, dest.z, speed)) {
                        boss.getMoveControl().setWantedPosition(dest.x, dest.y, dest.z, speed);
                    }
                }
            }
        }

        private void moveSmoothly(Vec3 dest, double speedMod, LivingEntity fallbackTarget) {
            if (boss.canSteerDirectly(dest)) {
                if (!boss.getNavigation().isDone()) {
                    boss.getNavigation().stop();
                }
                boss.getMoveControl().setWantedPosition(dest.x, dest.y, dest.z, speedMod);
                boss.repathTicks = 4;
                return;
            }
            double mdx = dest.x - boss.lastNavTargetX;
            double mdz = dest.z - boss.lastNavTargetZ;
            if (--boss.repathTicks <= 0 || (mdx * mdx + mdz * mdz) > 2.25D || boss.getNavigation().isDone()) {
                boss.repathTicks = 5;
                boss.lastNavTargetX = dest.x;
                boss.lastNavTargetZ = dest.z;
                if (!boss.getNavigation().moveTo(dest.x, dest.y, dest.z, speedMod)) {
                    if (!boss.getNavigation().moveTo(fallbackTarget, speedMod)) {
                        boss.repathTicks = 3;
                        boss.getMoveControl().setWantedPosition(fallbackTarget.getX(), fallbackTarget.getY(), fallbackTarget.getZ(), speedMod);
                    }
                }
            }
        }

        private void tickTacticalMovement(LivingEntity target, double hDist) {
            boss.getLookControl().setLookAt(target, 32.0F, 30.0F);
            boss.moveModeTimer--;

            boolean shouldPeelOut = (boss.attackCooldown > 8 || boss.punishRecoveryTicks > 0) && hDist <= 10.8D;
            if (hDist > 10.8D || boss.playerBowWatchTicks > 4) {
                boss.moveMode = MoveMode.CHASE_RUN;
            } else if (shouldPeelOut) {
                boss.moveMode = MoveMode.STALK_WALK;
            } else if (boss.moveMode == MoveMode.CHASE_RUN && hDist < 8.6D && boss.playerBowWatchTicks == 0) {
                boss.moveMode = MoveMode.FLANK_RUN;
                boss.moveModeTimer = 26 + boss.random.nextInt(18);
            } else if (boss.moveModeTimer <= 0) {
                if (boss.moveMode == MoveMode.STALK_WALK) {
                    boss.moveMode = MoveMode.FLANK_RUN;
                    boss.moveModeTimer = 28 + boss.random.nextInt(16);
                } else {
                    boss.moveMode = MoveMode.STALK_WALK;
                    boss.moveModeTimer = 22 + boss.random.nextInt(16);
                    if (boss.random.nextFloat() < 0.35F) {
                        boss.strafeDir = -boss.strafeDir;
                    }
                }
            }
            if (boss.moveMode == MoveMode.STALK_WALK && !shouldPeelOut
                    && boss.attackCooldown <= 0 && boss.punishRecoveryTicks <= 0
                    && boss.pounceCooldown > 25 && boss.moveModeTimer <= 10) {
                boss.moveMode = MoveMode.FLANK_RUN;
                boss.moveModeTimer = 26 + boss.random.nextInt(14);
            }

            // Outward radial unit vector (target -> boss) on XZ plane
            double rx = boss.getX() - target.getX();
            double rz = boss.getZ() - target.getZ();
            double r = Math.sqrt(rx * rx + rz * rz);
            Vec3 uR = (r < 0.05D) ? boss.getFlatForward().scale(-1.0D) : new Vec3(rx / r, 0.0D, rz / r);
            Vec3 uT = new Vec3(-uR.z, 0.0D, uR.x).scale(boss.strafeDir);

            switch (boss.moveMode) {
                case CHASE_RUN -> {
                    boss.setSprintingAnim(true);
                    double weave = boss.playerBowWatchTicks > 0 ? 3.5D : 1.2D;
                    double chaseSpeed = boss.alphaFrenzyTicks > 0 ? 1.38D : 1.24D;
                    Vec3 goalPos = target.position().add(uT.scale(weave));
                    moveSmoothly(goalPos, chaseSpeed, target);
                }
                case FLANK_RUN -> {
                    boss.setSprintingAnim(true);
                    double inward = (boss.playerShieldHoldTicks >= 20)
                            ? (r < 3.8D ? 0.12D : 0.72D)
                            : (r < 3.6D ? 0.15D : 0.85D);
                    Vec3 sFlank = uR.scale(-inward).add(uT.scale(0.65D)).normalize();
                    if (!boss.isDirectionClear(sFlank, 3.0D) && boss.strafeFlipCooldown <= 0) {
                        Vec3 alt = uR.scale(-inward).add(uT.scale(-0.65D)).normalize();
                        if (boss.isDirectionClear(alt, 2.8D)) {
                            boss.strafeDir = -boss.strafeDir;
                            boss.strafeFlipCooldown = 18;
                            sFlank = alt;
                        }
                    }
                    Vec3 dest = boss.position().add(sFlank.scale(4.0D));
                    moveSmoothly(dest, 1.05D, target);
                }
                case STALK_WALK -> {
                    boss.setSprintingAnim(false);
                    double rTarget = (boss.attackCooldown > 0 || boss.punishRecoveryTicks > 0) ? 7.2D : 6.0D;
                    Vec3 tVel = target.getDeltaMovement();
                    double vClose = tVel.x * uR.x + tVel.z * uR.z;
                    double rushBoost = Mth.clamp(vClose * 2.4D, 0.0D, 0.75D);

                    double kr;
                    double wt;
                    if (r < ORBIT_MIN_RADIUS) {
                        kr = Mth.clamp((rTarget - r) / 2.1D + rushBoost, 0.25D, 1.45D);
                        wt = (r < 3.4D) ? 0.65D : 0.90D;
                    } else if (r <= ORBIT_MAX_RADIUS) {
                        kr = Mth.clamp((rTarget - r) / 3.2D + rushBoost, -0.45D, 0.80D);
                        wt = 1.0D;
                    } else {
                        kr = Mth.clamp((rTarget - r) / 2.8D, -0.95D, 0.0D);
                        wt = 0.85D;
                    }

                    Vec3 steer = uT.scale(wt).add(uR.scale(kr)).normalize();
                    if (!boss.isDirectionClear(steer, 3.2D) || boss.horizontalCollision) {
                        Vec3 flipped = uT.scale(-wt).add(uR.scale(kr)).normalize();
                        if (boss.strafeFlipCooldown <= 0 && boss.isDirectionClear(flipped, 3.0D)) {
                            boss.strafeDir = -boss.strafeDir;
                            boss.strafeFlipCooldown = 18;
                            steer = flipped;
                        } else if (r < 6.5D && boss.isDirectionClear(uR, 2.8D)) {
                            steer = uR;
                        } else {
                            moveSmoothly(target.position(), 0.34D, target);
                            return;
                        }
                    }

                    double stalkSpeed = (r < 4.8D)
                            ? Mth.lerp(Mth.clamp((4.8D - r) / 2.2D, 0.0D, 1.0D), 0.32D, 0.40D)
                            : 0.32D;
                    Vec3 dest = new Vec3(boss.getX() + steer.x * 3.6D, boss.getY(), boss.getZ() + steer.z * 3.6D);
                    moveSmoothly(dest, stalkSpeed, target);
                }
            }
        }

        private void chooseMeleePattern(LivingEntity target, boolean turtleShield) {
            boolean inBlindSpot = boss.isInRightEyeBlindSpot(target.position());
            String[] pool = {
                    "claw_combo",
                    "predator_combo",
                    "cross_rend_combo",
                    "bite_chain",
                    "sickle_kick",
                    "snap_bite_chain",
                    "double_swipe",
                    "blind_sweep",
                    "kick_slash",
                    "sidestep_swipe",
                    "sidestep_claw",
                    "weave_bite",
                    "weave_escape",
                    "micro_backstep_bait",
                    "weave_pounce"
            };
            float[] weights = {
                    turtleShield ? 1.25F : 1.0F,
                    turtleShield ? 1.75F : 1.15F,
                    turtleShield ? 1.65F : 1.15F,
                    0.95F,
                    turtleShield ? 1.85F : 0.90F,
                    1.05F,
                    1.0F,
                    inBlindSpot ? 2.4F : 0.85F,
                    1.0F,
                    0.95F,
                    turtleShield ? 1.2F : 0.85F,
                    turtleShield ? 1.3F : 0.90F,
                    0.65F,
                    0.90F,
                    (boss.pounceCooldown <= 0 && !turtleShield) ? 0.95F : 0.12F
            };

            float total = 0.0F;
            for (int i = 0; i < pool.length; i++) {
                if (boss.wasRecentlyUsed(pool[i])) {
                    weights[i] *= 0.22F;
                }
                total += weights[i];
            }

            float pick = boss.random.nextFloat() * total;
            String chosen = pool[0];
            float acc = 0.0F;
            for (int i = 0; i < pool.length; i++) {
                acc += weights[i];
                if (pick <= acc) {
                    chosen = pool[i];
                    break;
                }
            }

            boss.recordPattern(chosen);
            boolean firstLeft = boss.random.nextBoolean();
            switch (chosen) {
                case "claw_combo" -> boss.beginChain(target, QueuedStep.clawCombo());
                case "predator_combo" -> boss.beginChain(target, QueuedStep.predatorCombo());
                case "cross_rend_combo" -> boss.beginChain(target, QueuedStep.crossRendCombo());
                case "bite_chain" -> boss.beginChain(target, QueuedStep.biteLunge(), QueuedStep.sickleKick());
                case "sickle_kick" -> boss.beginChain(target, QueuedStep.sickleKick());
                case "snap_bite_chain" -> {
                    if (boss.random.nextFloat() < 0.60F) {
                        boss.beginChain(target, QueuedStep.snapBite(), QueuedStep.clawSwipeLeft());
                    } else {
                        boss.beginChain(target, QueuedStep.snapBite(), QueuedStep.sidestep(firstLeft, 2.2D));
                    }
                }
                case "double_swipe" -> boss.beginChain(target, QueuedStep.clawSwipeLeft(), QueuedStep.clawSwipeRight());
                case "blind_sweep" -> boss.beginChain(target, QueuedStep.clawSwipeRight());
                case "kick_slash" -> {
                    float follow = boss.random.nextFloat();
                    if (follow < 0.40F) {
                        boss.beginChain(target, QueuedStep.groundKickSlash(), QueuedStep.snapBite());
                    } else if (follow < 0.72F) {
                        boss.beginChain(target, QueuedStep.groundKickSlash(), QueuedStep.backstep(1.9D));
                    } else {
                        boss.beginChain(target, QueuedStep.groundKickSlash());
                    }
                }
                case "sidestep_swipe" -> boss.beginChain(
                        target,
                        QueuedStep.sidestep(firstLeft, 2.2D),
                        QueuedStep.clawSwipeLeft(),
                        QueuedStep.groundKickSlash()
                );
                case "sidestep_claw" -> boss.beginChain(target, QueuedStep.sidestep(firstLeft, 2.3D), QueuedStep.clawCombo());
                case "weave_bite" -> boss.beginChain(
                        target,
                        QueuedStep.sidestep(firstLeft, 2.1D),
                        QueuedStep.sidestep(!firstLeft, 2.3D),
                        QueuedStep.biteLunge()
                );
                case "weave_escape" -> boss.beginChain(
                        target,
                        QueuedStep.sidestep(firstLeft, 2.3D),
                        QueuedStep.backstep(3.0D)
                );
                case "micro_backstep_bait" -> boss.beginChain(
                        target,
                        QueuedStep.backstep(1.8D),
                        boss.random.nextFloat() < 0.45F ? QueuedStep.crossRendCombo() : QueuedStep.biteLunge()
                );
                case "weave_pounce" -> boss.beginChain(
                        target,
                        QueuedStep.sidestep(firstLeft, 2.2D),
                        QueuedStep.backstep(3.8D),
                        QueuedStep.pounceCharge()
                );
            }
        }

        private void launchBallisticPounce(LivingEntity target) {
            Vec3 currentDiff = target.position().subtract(boss.position());
            Vec3 flatDiff = new Vec3(currentDiff.x, 0.0D, currentDiff.z);
            double rawDist = Math.max(0.1D, flatDiff.length());

            double estDist = Mth.clamp(rawDist, POUNCE_MIN_BLOCKS, POUNCE_MAX_BLOCKS);
            double estTicks = 8.0D + (estDist - POUNCE_MIN_BLOCKS) * (8.0D / 9.0D);

            Vec3 targetVel = target.getDeltaMovement();
            Vec3 predictedPos = target.position().add(
                    targetVel.x * estTicks * 0.55D,
                    0.0D,
                    targetVel.z * estTicks * 0.55D
            );

            Vec3 toPred = predictedPos.subtract(boss.position());
            Vec3 flatPred = new Vec3(toPred.x, 0.0D, toPred.z);
            boss.pounceDir = flatPred.lengthSqr() > 1.0E-4D ? flatPred.normalize() : boss.getFlatForward();

            // Strictly clamp jump travel to [3.0, 12.0] blocks
            double desiredDist = Mth.clamp(flatPred.length(), POUNCE_MIN_BLOCKS, POUNCE_MAX_BLOCKS);
            double dy = Mth.clamp(target.getY() - boss.getY(), -3.0D, 3.5D);

            int targetAirTicks = Mth.clamp(
                    (int) Math.round(8.0D + (desiredDist - POUNCE_MIN_BLOCKS) * (8.0D / 9.0D) + Math.max(0.0D, dy) * 1.5D),
                    8, 20
            );
            double vertSpeed = Mth.clamp(solveExactVy(targetAirTicks, dy), 0.26D, 0.98D);
            int actualAirTicks = simulateAirTicks(vertSpeed, dy, 28);
            double horizSpeed = solveExactVh(desiredDist, actualAirTicks, 0.20D);

            int airDuration = Mth.clamp(actualAirTicks + 4, 12, 28);
            boss.startAction("high_pounce", airDuration);
            boss.applyJumpVelocity(new Vec3(boss.pounceDir.x * horizSpeed, vertSpeed, boss.pounceDir.z * horizSpeed));
            boss.pounceLaunched = true;
            boss.playSound(ModSounds.CYCLOPS_ROAR_CHALLENGE.get(), 1.15F, 1.12F);
        }

        private void tickActiveAction(String action, LivingEntity target, double hDist) {
            boss.actionTick++;
            int t = boss.actionTick;

            switch (action) {
                case "intro" -> {
                    boss.faceTarget(target, 14.0F);
                    if (t == 22) {
                        boss.playSound(ModSounds.CYCLOPS_AMBIENT.get(), 1.15F, 1.05F);
                    } else if (t == 42) {
                        boss.playSound(ModSounds.CYCLOPS_ROAR_CHALLENGE.get(), 1.45F, 1.0F);
                        if (boss.level() instanceof ServerLevel sl) {
                            sl.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE,
                                    boss.getX(), boss.getY() + 1.2D, boss.getZ(), 10, 0.8D, 0.3D, 0.8D, 0.04D);
                        }
                    }
                    if (t >= boss.actionDuration) {
                        boss.advanceQueueOrFinish(target, hDist, 10, 0, MoveMode.STALK_WALK);
                    }
                }
                case "pack_command" -> {
                    boss.faceTarget(target, 16.0F);
                    if (t == 8) {
                        boss.playSound(ModSounds.CYCLOPS_AMBIENT.get(), 1.2F, 1.15F);
                    } else if (t == 15) {
                        boss.alphaFrenzyTicks = 70;
                        boss.pounceCooldown = Math.max(0, boss.pounceCooldown - 20);
                        boss.playSound(ModSounds.CYCLOPS_PACK_CALL.get(), 1.4F, 1.05F);
                        if (boss.level() instanceof ServerLevel sl) {
                            sl.sendParticles(ParticleTypes.ANGRY_VILLAGER,
                                    boss.getX(), boss.getY() + 2.2D, boss.getZ(), 6, 0.6D, 0.3D, 0.6D, 0.02D);
                        }
                    }
                    if (t >= boss.actionDuration) {
                        boss.advanceQueueOrFinish(target, hDist, 8, 0, MoveMode.FLANK_RUN);
                    }
                }
                case "claw_combo" -> {
                    if (t <= 8 || (t >= 15 && t <= 21) || (t >= 28 && t <= 38)) {
                        boss.faceTarget(target, 18.0F);
                    }
                    // Adaptive mid-combo cancel: don't slash thin air if player escaped or circled behind!
                    if (t == 15 || t == 28) {
                        if (hDist > 5.5D) {
                            if (hDist <= 12.2D && boss.pounceCooldown <= 0 && boss.onGround()) {
                                boss.recordPattern("pounce");
                                boss.beginChain(target, QueuedStep.pounceCharge());
                            } else if (hDist <= 6.8D) {
                                boss.beginChain(target, QueuedStep.biteLunge());
                            } else {
                                boss.actionQueue.clear();
                                boss.advanceQueueOrFinish(target, hDist, 6, 0, MoveMode.CHASE_RUN);
                            }
                            return;
                        }
                        if (t == 28 && boss.forwardDotTo(target.position()) < -0.15D && hDist <= 4.8D && boss.random.nextFloat() < 0.55F) {
                            boss.beginChain(target, QueuedStep.tailWhip());
                            return;
                        }
                    }
                    if (t == 9 || t == 22 || t == 39) {
                        boss.hitTargetsThisSwing.clear();
                        Vec3 fwd = boss.getFlatForward();
                        double lunge = (t == 39) ? 0.42D : 0.24D;
                        boss.setDeltaMovement(fwd.x * lunge, boss.getDeltaMovement().y, fwd.z * lunge);
                    }
                    if (t >= 11 && t <= 13) {
                        if (t == 11) boss.playSound(ModSounds.CYCLOPS_CLAW_SLASH.get(), 1.0F, 1.08F);
                        boss.tryDirectionalHit(target, 4.6D, 0.30D, 7.0F, 0.45D, false, false);
                    } else if (t >= 24 && t <= 26) {
                        if (t == 24) boss.playSound(ModSounds.CYCLOPS_CLAW_SLASH.get(), 1.05F, 0.96F);
                        boss.tryDirectionalHit(target, 4.6D, 0.30D, 7.5F, 0.50D, false, false);
                    } else if (t >= 41 && t <= 43) {
                        if (t == 41) {
                            boss.playSound(ModSounds.CYCLOPS_KICK.get(), 1.25F, 0.88F);
                            if (boss.level() instanceof ServerLevel sl) {
                                Vec3 fx = boss.position().add(boss.getFlatForward().scale(1.8D));
                                sl.sendParticles(ParticleTypes.CRIT, fx.x, boss.getY() + 1.0D, fx.z, 10, 0.5D, 0.3D, 0.5D, 0.12D);
                            }
                        }
                        boss.tryDirectionalHit(target, 5.0D, 0.20D, 12.0F, 1.10D, true, false);
                    }
                    if (t >= boss.currentCancelTick && !boss.actionQueue.isEmpty()) {
                        boss.advanceQueueOrFinish(target, hDist, 16, 14, MoveMode.STALK_WALK);
                    } else if (t >= boss.actionDuration) {
                        boss.advanceQueueOrFinish(target, hDist, 16, 14, MoveMode.STALK_WALK);
                    }
                }
                case "bite_lunge" -> {
                    if (t <= 10) {
                        boss.faceTarget(target, 22.0F);
                    }
                    if (t == 9) {
                        Vec3 dir = target.position().subtract(boss.position());
                        dir = new Vec3(dir.x, 0.0D, dir.z);
                        if (dir.lengthSqr() > 1.0E-4D) {
                            dir = dir.normalize();
                            boss.setDeltaMovement(dir.x * 0.86D, 0.18D, dir.z * 0.86D);
                        }
                    }
                    if (t >= 13 && t <= 15) {
                        if (t == 13) boss.playSound(ModSounds.CYCLOPS_BITE.get(), 1.25F, 0.90F);
                        boss.tryDirectionalHit(target, 4.8D, 0.38D, 10.0F, 0.50D, true, false);
                    }
                    if (t >= boss.currentCancelTick && !boss.actionQueue.isEmpty()) {
                        boss.advanceQueueOrFinish(target, hDist, 11, 5, MoveMode.STALK_WALK);
                    } else if (t >= boss.actionDuration) {
                        boss.advanceQueueOrFinish(target, hDist, 11, 5, MoveMode.STALK_WALK);
                    }
                }
                case "tail_whip" -> {
                    if (t >= 10 && t <= 12) {
                        if (t == 10) boss.playSound(ModSounds.CYCLOPS_TAIL_WHIP.get(), 1.25F, 0.92F);
                        List<LivingEntity> hitList = boss.level().getEntitiesOfClass(LivingEntity.class,
                                boss.getBoundingBox().inflate(3.5D, 1.2D, 3.5D),
                                e -> e != boss && e.isAlive() && !boss.hitTargetsThisSwing.contains(e.getId()));
                        for (LivingEntity e : hitList) {
                            if (horizontalDist(boss, e) <= 4.3D && boss.forwardDotTo(e.position()) < 0.38D) {
                                boss.hitTargetsThisSwing.add(e.getId());
                                boss.applyHit(e, 9.0F, 1.25D, false);
                            }
                        }
                    }
                    if (t >= boss.currentCancelTick && !boss.actionQueue.isEmpty()) {
                        boss.advanceQueueOrFinish(target, hDist, 11, 4, MoveMode.STALK_WALK);
                    } else if (t >= boss.actionDuration) {
                        boss.advanceQueueOrFinish(target, hDist, 11, 4, MoveMode.STALK_WALK);
                    }
                }
                case "sickle_kick" -> {
                    if (t <= 8) {
                        boss.faceTarget(target, 20.0F);
                    }
                    if (t == 8) {
                        Vec3 fwd = boss.getFlatForward();
                        boss.setDeltaMovement(fwd.x * 0.38D, boss.getDeltaMovement().y, fwd.z * 0.38D);
                    }
                    if (t >= 10 && t <= 12) {
                        if (t == 10) boss.playSound(ModSounds.CYCLOPS_KICK.get(), 1.25F, 0.95F);
                        boolean brokeShield = boss.tryDirectionalHit(target, 4.8D, 0.35D, 11.5F, 1.15D, true, true);
                        // Dynamic guard-break hit-confirm!
                        if (brokeShield && boss.actionQueue.isEmpty()) {
                            if (hDist <= 4.0D) {
                                boss.actionQueue.addFirst(boss.random.nextBoolean() ? QueuedStep.clawCombo() : QueuedStep.crossRendCombo());
                            } else {
                                boss.actionQueue.addFirst(boss.random.nextFloat() < 0.45F ? QueuedStep.crossRendCombo() : QueuedStep.biteLunge());
                            }
                        }
                    }
                    if (t >= boss.currentCancelTick && !boss.actionQueue.isEmpty()) {
                        boss.advanceQueueOrFinish(target, hDist, 12, 6, MoveMode.STALK_WALK);
                    } else if (t >= boss.actionDuration) {
                        boss.advanceQueueOrFinish(target, hDist, 12, 6, MoveMode.STALK_WALK);
                    }
                }
                case "claw_swipe_left" -> {
                    if (t <= 5) {
                        boss.faceTarget(target, 26.0F);
                    }
                    if (t == 6) {
                        Vec3 fwd = boss.getFlatForward();
                        boss.setDeltaMovement(fwd.x * 0.28D, boss.getDeltaMovement().y, fwd.z * 0.28D);
                    }
                    if (t >= 7 && t <= 9) {
                        if (t == 7) boss.playSound(ModSounds.CYCLOPS_CLAW_SLASH.get(), 1.0F, 1.10F);
                        boss.tryDirectionalHit(target, 4.6D, 0.25D, 7.5F, 0.45D, false, false);
                    }
                    if (t >= boss.currentCancelTick && !boss.actionQueue.isEmpty()) {
                        boss.advanceQueueOrFinish(target, hDist, 8, 3, MoveMode.STALK_WALK);
                    } else if (t >= boss.actionDuration) {
                        boss.advanceQueueOrFinish(target, hDist, 8, 3, MoveMode.STALK_WALK);
                    }
                }
                case "claw_swipe_right" -> {
                    if (t <= 6) {
                        boss.faceTarget(target, 24.0F);
                    }
                    if (t == 7) {
                        Vec3 fwd = boss.getFlatForward();
                        boss.setDeltaMovement(fwd.x * 0.30D, boss.getDeltaMovement().y, fwd.z * 0.30D);
                    }
                    if (t >= 8 && t <= 10) {
                        if (t == 8) boss.playSound(ModSounds.CYCLOPS_CLAW_SLASH.get(), 1.1F, 0.94F);
                        boss.tryDirectionalHit(target, 4.9D, -0.15D, 8.5F, 0.65D, true, false);
                    }
                    if (t >= boss.currentCancelTick && !boss.actionQueue.isEmpty()) {
                        boss.advanceQueueOrFinish(target, hDist, 10, 5, MoveMode.STALK_WALK);
                    } else if (t >= boss.actionDuration) {
                        boss.advanceQueueOrFinish(target, hDist, 10, 5, MoveMode.STALK_WALK);
                    }
                }
                case "snap_bite" -> {
                    if (t <= 4) {
                        boss.faceTarget(target, 28.0F);
                    }
                    if (t == 5) {
                        Vec3 fwd = boss.getFlatForward();
                        boss.setDeltaMovement(fwd.x * 0.24D, boss.getDeltaMovement().y, fwd.z * 0.24D);
                    }
                    if (t >= 6 && t <= 8) {
                        if (t == 6) boss.playSound(ModSounds.CYCLOPS_BITE.get(), 1.1F, 1.08F);
                        boss.tryDirectionalHit(target, 4.4D, 0.40D, 8.0F, 0.35D, true, false);
                    }
                    if (t >= boss.currentCancelTick && !boss.actionQueue.isEmpty()) {
                        boss.advanceQueueOrFinish(target, hDist, 8, 3, MoveMode.STALK_WALK);
                    } else if (t >= boss.actionDuration) {
                        boss.advanceQueueOrFinish(target, hDist, 8, 3, MoveMode.STALK_WALK);
                    }
                }
                case "ground_kick_slash" -> {
                    if (t <= 6) {
                        boss.faceTarget(target, 22.0F);
                    }
                    if (t == 7) {
                        Vec3 fwd = boss.getFlatForward();
                        boss.setDeltaMovement(fwd.x * 0.46D, boss.getDeltaMovement().y, fwd.z * 0.46D);
                    }
                    if (t >= 8 && t <= 11) {
                        if (t == 8) boss.playSound(ModSounds.CYCLOPS_KICK.get(), 1.15F, 1.04F);
                        boss.tryDirectionalHit(target, 5.0D, 0.30D, 9.5F, 0.75D, true, false);
                    }
                    if (t >= boss.currentCancelTick && !boss.actionQueue.isEmpty()) {
                        boss.advanceQueueOrFinish(target, hDist, 10, 5, MoveMode.STALK_WALK);
                    } else if (t >= boss.actionDuration) {
                        boss.advanceQueueOrFinish(target, hDist, 10, 5, MoveMode.STALK_WALK);
                    }
                }
                case "predator_combo" -> {
                    if (t <= 6 || (t >= 12 && t <= 17) || (t >= 25 && t <= 33)) {
                        boss.faceTarget(target, 20.0F);
                    }
                    // Adaptive mid-combo cancels mirroring claw_combo
                    if (t == 12 || t == 25) {
                        if (hDist > 5.8D) {
                            if (hDist <= 12.2D && boss.pounceCooldown <= 0 && boss.onGround()) {
                                boss.recordPattern("pounce");
                                boss.beginChain(target, QueuedStep.pounceCharge());
                            } else if (hDist <= 6.8D) {
                                boss.beginChain(target, QueuedStep.biteLunge());
                            } else {
                                boss.actionQueue.clear();
                                boss.advanceQueueOrFinish(target, hDist, 6, 0, MoveMode.CHASE_RUN);
                            }
                            return;
                        }
                        if (t == 25 && boss.forwardDotTo(target.position()) < -0.15D && hDist <= 4.8D && boss.random.nextFloat() < 0.55F) {
                            boss.beginChain(target, QueuedStep.tailWhip());
                            return;
                        }
                    }
                    if (t == 6 || t == 17 || t == 33) {
                        boss.hitTargetsThisSwing.clear();
                        Vec3 fwd = boss.getFlatForward();
                        double lunge = (t == 17) ? 0.48D : (t == 33 ? 0.38D : 0.24D);
                        boss.setDeltaMovement(fwd.x * lunge, boss.getDeltaMovement().y, fwd.z * lunge);
                    }
                    if (t >= 7 && t <= 9) {
                        if (t == 7) boss.playSound(ModSounds.CYCLOPS_CLAW_SLASH.get(), 1.0F, 1.06F);
                        boss.tryDirectionalHit(target, 4.6D, 0.25D, 7.0F, 0.40D, false, false);
                    } else if (t >= 19 && t <= 21) {
                        if (t == 19) boss.playSound(ModSounds.CYCLOPS_BITE.get(), 1.2F, 0.92F);
                        boss.tryDirectionalHit(target, 4.8D, 0.35D, 9.0F, 0.45D, true, false);
                    } else if (t >= 34 && t <= 36) {
                        if (t == 34) {
                            boss.playSound(ModSounds.CYCLOPS_KICK.get(), 1.25F, 0.88F);
                            if (boss.level() instanceof ServerLevel sl) {
                                Vec3 fx = boss.position().add(boss.getFlatForward().scale(1.9D));
                                sl.sendParticles(ParticleTypes.CRIT, fx.x, boss.getY() + 1.0D, fx.z, 12, 0.5D, 0.3D, 0.5D, 0.14D);
                            }
                        }
                        boss.tryDirectionalHit(target, 5.0D, 0.25D, 12.5F, 1.20D, true, true);
                    }
                    if (t >= boss.currentCancelTick && !boss.actionQueue.isEmpty()) {
                        boss.advanceQueueOrFinish(target, hDist, 16, 13, MoveMode.STALK_WALK);
                    } else if (t >= boss.actionDuration) {
                        boss.advanceQueueOrFinish(target, hDist, 16, 13, MoveMode.STALK_WALK);
                    }
                }
                case "cross_rend_combo" -> {
                    if (t <= 13 || (t >= 20 && t <= 24)) {
                        boss.faceTarget(target, 22.0F);
                    }
                    if (t == 13 && hDist > 7.5D) {
                        if (hDist <= 12.2D && boss.pounceCooldown <= 0 && boss.onGround()) {
                            boss.recordPattern("pounce");
                            boss.beginChain(target, QueuedStep.pounceCharge());
                        } else {
                            boss.actionQueue.clear();
                            boss.advanceQueueOrFinish(target, hDist, 6, 0, MoveMode.CHASE_RUN);
                        }
                        return;
                    }
                    if (t == 14 || t == 24) {
                        boss.hitTargetsThisSwing.clear();
                        Vec3 fwd = boss.getFlatForward();
                        double lunge = (t == 14) ? 0.68D : 0.36D;
                        boss.setDeltaMovement(fwd.x * lunge, boss.getDeltaMovement().y, fwd.z * lunge);
                    }
                    if (t >= 16 && t <= 18) {
                        if (t == 16) boss.playSound(ModSounds.CYCLOPS_CLAW_SLASH.get(), 1.2F, 0.95F);
                        boss.tryDirectionalHit(target, 4.9D, 0.25D, 8.5F, 0.40D, true, false);
                    } else if (t >= 26 && t <= 28) {
                        if (t == 26) {
                            boss.playSound(ModSounds.CYCLOPS_KICK.get(), 1.25F, 0.86F);
                            if (boss.level() instanceof ServerLevel sl) {
                                Vec3 fx = boss.position().add(boss.getFlatForward().scale(1.8D));
                                sl.sendParticles(ParticleTypes.CRIT, fx.x, boss.getY() + 1.1D, fx.z, 12, 0.6D, 0.3D, 0.6D, 0.14D);
                            }
                        }
                        boss.tryDirectionalHit(target, 5.1D, 0.15D, 11.5F, 1.05D, true, false);
                    }
                    if (t >= boss.currentCancelTick && !boss.actionQueue.isEmpty()) {
                        boss.advanceQueueOrFinish(target, hDist, 14, 11, MoveMode.STALK_WALK);
                    } else if (t >= boss.actionDuration) {
                        boss.advanceQueueOrFinish(target, hDist, 14, 11, MoveMode.STALK_WALK);
                    }
                }
                case "sidestep_left", "sidestep_right" -> {
                    boss.faceTarget(target, 28.0F);
                    if (t == 2 && boss.pendingImpulse != null) {
                        boss.applyJumpVelocity(boss.pendingImpulse);
                        boss.pendingImpulse = null;
                    }
                    if (t >= boss.currentCancelTick && !boss.actionQueue.isEmpty()) {
                        boss.advanceQueueOrFinish(target, hDist, 5, 0, MoveMode.FLANK_RUN);
                    } else if (t >= boss.actionDuration) {
                        boss.advanceQueueOrFinish(target, hDist, 5, 0, MoveMode.FLANK_RUN);
                    }
                }
                case "backstep" -> {
                    boss.faceTarget(target, 24.0F);
                    if (t == 3 && boss.pendingImpulse != null) {
                        boss.applyJumpVelocity(boss.pendingImpulse);
                        boss.pendingImpulse = null;
                    }
                    if (t >= boss.currentCancelTick && !boss.actionQueue.isEmpty()) {
                        boss.advanceQueueOrFinish(target, hDist, 6, 0, MoveMode.STALK_WALK);
                    } else if (t >= boss.actionDuration) {
                        boss.advanceQueueOrFinish(target, hDist, 6, 0, MoveMode.STALK_WALK);
                    }
                }
                case "pounce_charge" -> {
                    boss.faceTarget(target, 28.0F);
                    if (t >= boss.actionDuration) {
                        launchBallisticPounce(target);
                    }
                }
                case "high_pounce" -> {
                    double vDiff = Math.abs(target.getY() - boss.getY());
                    boolean directHit = hDist <= 1.75D && vDiff <= 1.75D;
                    boolean descendingSlam = boss.getDeltaMovement().y <= 0.05D && hDist <= 2.35D && vDiff <= 2.1D;
                    if (!boss.pounceResolved && t >= 3 && (directHit || descendingSlam)) {
                        boss.pounceResolved = true;
                        boss.actionQueue.clear();
                        if (boss.isPlayerBlockingFacingMe(target)) {
                            if (target instanceof Player player) {
                                player.getCooldowns().addCooldown(Items.SHIELD, 60);
                                player.disableShield(true);
                            }
                            Vec3 back = boss.pounceDir.scale(-0.48D);
                            boss.applyJumpVelocity(new Vec3(back.x, 0.26D, back.z));
                            boss.startAction("pounce_rebound", 39);
                            boss.punishRecoveryTicks = 58;
                            boss.playSound(SoundEvents.SHIELD_BLOCK, 1.4F, 0.75F);
                            if (boss.level() instanceof ServerLevel sl) {
                                sl.sendParticles(ParticleTypes.CRIT, target.getX(), target.getY() + 1.0D, target.getZ(), 14, 0.4D, 0.3D, 0.4D, 0.15D);
                            }
                        } else {
                            boss.setDeltaMovement(0.0D, Math.min(0.0D, boss.getDeltaMovement().y), 0.0D);
                            boss.setPinnedTarget(target);
                            boss.startAction("pounce_pin", 33);
                            boss.applyHit(target, 2.0F, 0.02D, false);
                            boss.playSound(ModSounds.CYCLOPS_BITE.get(), 1.2F, 0.92F);
                        }
                        return;
                    }
                    if (t >= boss.actionDuration || (boss.pounceLaunched && t >= 4 && boss.onGround())) {
                        Vec3 dm = boss.getDeltaMovement();
                        boss.setDeltaMovement(dm.x * 0.20D, dm.y, dm.z * 0.20D); // Claw-dig brake matching solver
                        boss.actionQueue.clear();
                        boss.startAction("pounce_miss", 16);
                        boss.pounceCooldown = 85;
                        boss.punishRecoveryTicks = 18;
                    }
                }
                case "pounce_pin" -> {
                    if (boss.pinnedTargetUuid != null && target.getUUID().equals(boss.pinnedTargetUuid) && target.isAlive()) {
                        Vec3 fwd = boss.getFlatForward();
                        double px = boss.getX() + fwd.x * 1.45D;
                        double pz = boss.getZ() + fwd.z * 1.45D;
                        target.setDeltaMovement(Vec3.ZERO);
                        target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 10, 5, false, false, false));
                        BlockPos pinPos = BlockPos.containing(px, boss.getY(), pz);
                        if (boss.level().getBlockState(pinPos).getCollisionShape(boss.level(), pinPos).isEmpty()
                                && boss.level().getBlockState(pinPos.above()).getCollisionShape(boss.level(), pinPos.above()).isEmpty()) {
                            target.setPos(px, boss.getY(), pz);
                            target.hurtMarked = true;
                        }
                        if (t == 8 || t == 18 || t == 28) {
                            boss.applyHit(target, 2.0F, 0.02D, t == 28);
                            boss.playSound(ModSounds.CYCLOPS_BITE.get(), 1.15F, 0.88F);
                            if (boss.level() instanceof ServerLevel sl) {
                                ModNetwork.sendCameraShake(sl, target.position(), 18.0D, 0.58F, 8);
                                sl.sendParticles(ParticleTypes.DAMAGE_INDICATOR,
                                        target.getX(), target.getY() + 0.9D, target.getZ(), 4, 0.2D, 0.2D, 0.2D, 0.05D);
                            }
                        }
                    }
                    if (t >= boss.actionDuration) {
                        boss.actionQueue.clear();
                        boss.advanceQueueOrFinish(target, hDist, 18, 8, MoveMode.STALK_WALK);
                        boss.pounceCooldown = 105;
                    }
                }
                case "pounce_rebound" -> {
                    if (t >= boss.actionDuration) {
                        boss.startAction("pounce_getup", 24);
                    }
                }
                case "pounce_getup" -> {
                    if (t >= boss.actionDuration) {
                        boss.actionQueue.clear();
                        boss.advanceQueueOrFinish(target, hDist, 16, 14, MoveMode.STALK_WALK);
                        boss.pounceCooldown = 95;
                    }
                }
                case "pounce_miss" -> {
                    if (t >= boss.actionDuration) {
                        boss.actionQueue.clear();
                        boss.advanceQueueOrFinish(target, hDist, 16, 18, MoveMode.STALK_WALK);
                        boss.pounceCooldown = 85;
                    }
                }
                case "phase2_roar" -> {
                    boss.getNavigation().stop();
                    boss.setDeltaMovement(0.0D, boss.getDeltaMovement().y, 0.0D);
                    if (target != null) {
                        boss.getLookControl().setLookAt(target, 30.0F, 30.0F);
                    }
                    if (t >= boss.actionDuration) {
                        boss.clearAction();
                    }
                }
                default -> boss.clearAction();
            }
        }
    }

    /**
     * Smooth custom MoveControl with adaptive turn cap (18 deg/tick sprinting, 13 deg/tick walking)
     * and linear angle-based speed damping between 40 and 120 degrees.
     */
    private static class CyclopsMoveControl extends MoveControl {
        CyclopsMoveControl(Mob mob) {
            super(mob);
        }

        @Override
        public void tick() {
            if (this.operation != Operation.MOVE_TO) {
                super.tick();
                return;
            }

            this.operation = Operation.WAIT;
            double dx = this.wantedX - this.mob.getX();
            double dz = this.wantedZ - this.mob.getZ();
            double dy = this.wantedY - this.mob.getY();
            double distSq = dx * dx + dy * dy + dz * dz;
            if (distSq < 2.5000003E-7D) {
                this.mob.setZza(0.0F);
                return;
            }

            float maxTurn = (this.mob instanceof CyclopsUtahraptorEntity c && c.isSprintingAnim()) ? 18.0F : 13.0F;
            float targetYaw = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0F;
            float angleDiff = Math.abs(Mth.wrapDegrees(targetYaw - this.mob.getYRot()));
            this.mob.setYRot(this.rotlerp(this.mob.getYRot(), targetYaw, maxTurn));

            float baseSpeed = (float) (this.speedModifier * this.mob.getAttributeValue(Attributes.MOVEMENT_SPEED));
            float damp = Mth.lerp(Mth.clamp((angleDiff - 40.0F) / 80.0F, 0.0F, 1.0F), 1.0F, 0.60F);
            this.mob.setSpeed(baseSpeed * damp);

            BlockPos blockPos = this.mob.blockPosition();
            BlockState blockState = this.mob.level().getBlockState(blockPos);
            VoxelShape shape = blockState.getCollisionShape(this.mob.level(), blockPos);
            if (dy > (double) this.mob.getStepHeight() && dx * dx + dz * dz < (double) Math.max(1.0F, this.mob.getBbWidth())
                    || !shape.isEmpty()
                    && this.mob.getY() < shape.max(Direction.Axis.Y) + (double) blockPos.getY()
                    && !blockState.is(BlockTags.DOORS)
                    && !blockState.is(BlockTags.FENCES)) {
                this.mob.getJumpControl().jump();
                this.operation = Operation.JUMPING;
            }
        }
    }
}
