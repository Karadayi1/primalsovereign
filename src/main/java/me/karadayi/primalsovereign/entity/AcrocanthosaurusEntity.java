package me.karadayi.primalsovereign.entity;

import me.karadayi.primalsovereign.network.ModNetwork;
import me.karadayi.primalsovereign.registry.ModEffects;
import me.karadayi.primalsovereign.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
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
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.entity.PartEntity;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Acrocanthosaurus boss entity with 2-phase GeckoLib combat animations,
 * boss bar, boulder throw, charge with stun, and optional sleeping intro state.
 */
public class AcrocanthosaurusEntity extends Monster implements GeoEntity {
    private static final EntityDataAccessor<Boolean> DATA_SLEEPING = SynchedEntityData
            .defineId(AcrocanthosaurusEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_PHASE_2 = SynchedEntityData
            .defineId(AcrocanthosaurusEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<String> DATA_ACTION = SynchedEntityData
            .defineId(AcrocanthosaurusEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Boolean> DATA_SHIELDING = SynchedEntityData
            .defineId(AcrocanthosaurusEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_PHASE2_EYES = SynchedEntityData
            .defineId(AcrocanthosaurusEntity.class, EntityDataSerializers.BOOLEAN);

    private static final RawAnimation ANIM_IDLE_SLEEP = RawAnimation.begin().thenLoop("idle");
    private static final RawAnimation ANIM_IDLE_COMBAT = RawAnimation.begin().thenLoop("idle_combat");
    private static final RawAnimation ANIM_WALK = RawAnimation.begin().thenLoop("walk");
    private static final RawAnimation ANIM_RUN = RawAnimation.begin().thenLoop("animation.run");
    private static final RawAnimation ANIM_SHIELD_WALK = RawAnimation.begin().thenLoop("shield_walk");
    private static final RawAnimation ANIM_TURN_LEFT = RawAnimation.begin().thenLoop("turn_left");
    private static final RawAnimation ANIM_TURN_RIGHT = RawAnimation.begin().thenLoop("turn_right");
    private static final RawAnimation ANIM_CHARGE = RawAnimation.begin().thenLoop("charge");
    private static final RawAnimation ANIM_GRAB_DRAG = RawAnimation.begin().thenLoop("grab_drag");
    private static final RawAnimation ANIM_DEATH = RawAnimation.begin().thenPlayAndHold("death");

    private static final int COMBO_NONE = 0;
    private static final int COMBO_BACK_PUNISH = 1;
    private static final int COMBO_DEAD_WEIGHT = 2;
    private static final int COMBO_RAM_DRAG = 3;
    private static final int COMBO_P2_SEISMIC = 4;
    private static final int COMBO_P2_FRENZY = 5;
    private static final int COMBO_P2_WILD_HUNT = 6;
    private static final boolean ENABLE_COMBO_3 = true;

    private static final Map<String, RawAnimation> ACTION_ANIMS = new HashMap<>();

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private final ServerBossEvent bossEvent = new ServerBossEvent(
            this.getDisplayName(),
            BossEvent.BossBarColor.RED,
            BossEvent.BossBarOverlay.NOTCHED_10);

    private int actionTick = 0;
    private int actionDuration = 0;
    private int attackCooldown = 20;
    private int boulderCooldown = 120;
    private int chargeCooldown = 160;
    private int comboCooldown = 110;
    private int activeCombo = COMBO_NONE;
    private int lastFrontCombo = COMBO_NONE;
    private int lastPhase2Combo = COMBO_NONE;
    private int comboStage = 0;
    private float dragYaw = 0.0F;
    private final Set<Integer> ramHitEntities = new HashSet<>();
    private int shieldTicks = 0;
    private int shieldCooldown = 0;
    private int projectilePressure = 0;
    private int projectileDecayTicks = 0;
    private boolean scaledForPlayers = false;
    private final Map<UUID, Float> recentDamageByPlayer = new HashMap<>();
    private int aggroCheckTicks = 0;
    private boolean wakingQueuedRoar = false;
    private boolean introActive = false;
    private boolean introPlayed = false;
    private boolean phase2TransitionActive = false;
    private float introWalkYaw = 0.0F;
    private float chargeYaw = 0.0F;
    private String lastMeleeAction = "";
    private boolean lungeBiteWasBlocked = false;
    private final Map<BlockPos, TemporaryTerrainEdit> tempTerrainEdits = new HashMap<>();

    // Client-side animation smoothing state
    private int clientMoveGraceTicks = 0;
    private int clientWakeTicks = 0;
    private float prevClientTurnLean = 0.0F;
    private float clientTurnLean = 0.0F;
    private String lastClientAction = "";

    // Multi-part anatomical hitboxes (Ender Dragon style)
    private final AcroPartEntity partTorso;
    private final AcroPartEntity partNeck;
    private final AcroPartEntity partHead;
    private final AcroPartEntity partTail1;
    private final AcroPartEntity partTail2;
    private final AcroPartEntity partTail3;
    private final AcroPartEntity partLegRight;
    private final AcroPartEntity partLegLeft;
    private final AcroPartEntity[] subParts;

    public AcrocanthosaurusEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        this.xpReward = 250;
        this.setMaxUpStep(1.5F);
        this.setPersistenceRequired();
        this.moveControl = new AcroMoveControl(this);

        this.partTorso = new AcroPartEntity(this, "torso", 2.7F, 2.5F, 1.0F);
        this.partNeck = new AcroPartEntity(this, "neck", 1.9F, 1.8F, 1.0F);
        this.partHead = new AcroPartEntity(this, "head", 2.0F, 1.9F, 1.15F);
        this.partTail1 = new AcroPartEntity(this, "tail_1", 1.9F, 1.7F, 0.90F);
        this.partTail2 = new AcroPartEntity(this, "tail_2", 1.5F, 1.3F, 0.85F);
        this.partTail3 = new AcroPartEntity(this, "tail_3", 1.2F, 1.0F, 0.80F);
        this.partLegRight = new AcroPartEntity(this, "leg_right", 1.4F, 2.4F, 1.0F);
        this.partLegLeft = new AcroPartEntity(this, "leg_left", 1.4F, 2.4F, 1.0F);
        this.subParts = new AcroPartEntity[] {
                this.partTorso, this.partNeck, this.partHead,
                this.partTail1, this.partTail2, this.partTail3,
                this.partLegRight, this.partLegLeft
        };
        this.setId(ENTITY_COUNTER.getAndAdd(this.subParts.length + 1) + 1);
    }

    @Override
    public void setId(int id) {
        super.setId(id);
        for (int i = 0; i < this.subParts.length; i++) {
            this.subParts[i].setId(id + i + 1);
        }
    }

    @Override
    public boolean isMultipartEntity() {
        return true;
    }

    @Override
    public PartEntity<?>[] getParts() {
        return this.subParts;
    }

    public boolean hurtFromPart(AcroPartEntity part, DamageSource source, float amount) {
        if (this.invulnerableTime > 10) {
            return false;
        }
        return this.hurt(source, amount * part.damageMultiplier);
    }

    private void updatePartPositions() {
        float effectiveYaw = this.yBodyRot;
        if (this.isShielding() && this.getCurrentAction().isEmpty()) {
            effectiveYaw = Mth.wrapDegrees(this.yBodyRot + 75.0F);
        }
        Vec3 forward = Vec3.directionFromRotation(0.0F, effectiveYaw);
        Vec3 right = new Vec3(-forward.z, 0.0D, forward.x);

        String action = this.getCurrentAction();
        double headFwd = 4.2D;
        double headY = 3.55D;
        double neckFwd = 2.35D;
        double neckY = 3.20D;
        double torsoY = 2.55D;
        double tail1Y = 3.15D;
        double tail2Y = 3.45D;
        double tail3Y = 3.65D;
        double tailSide = 0.0D;

        if (this.isSleeping()) {
            headFwd = 3.8D;
            headY = 0.65D;
            neckY = 1.0D;
            torsoY = 0.85D;
            tail1Y = 0.95D;
            tail2Y = 0.85D;
            tail3Y = 0.75D;
        } else if ("ground_slam_stuck".equals(action)) {
            headFwd = 4.0D;
            headY = 0.40D;
            neckY = 1.75D;
            torsoY = 2.20D;
            tail1Y = 3.40D;
            tail2Y = 3.70D;
            tail3Y = 3.90D;
        } else if ("body_slam".equals(action) || "recover_standup".equals(action)) {
            headFwd = 4.1D;
            headY = 0.70D;
            neckY = 1.10D;
            torsoY = 0.80D;
            tail1Y = 1.00D;
            tail2Y = 0.95D;
            tail3Y = 0.90D;
        } else if ("grab_drag".equals(action)) {
            headFwd = 3.9D;
            headY = 0.50D;
            neckY = 1.75D;
            torsoY = 2.15D;
        } else if ("recover_tired".equals(action)) {
            headFwd = 3.9D;
            headY = 1.65D;
            neckY = 2.35D;
            torsoY = 2.35D;
        } else if ("rugido_2".equals(action)) {
            headFwd = 2.6D;
            headY = 5.4D;
            neckFwd = 1.7D;
            neckY = 4.2D;
            torsoY = 2.9D;
            tail1Y = 2.4D;
            tail2Y = 2.1D;
            tail3Y = 1.8D;
        } else if ("tail_whip_right".equals(action)) {
            tailSide = 1.8D;
        } else if ("tail_whip_left".equals(action)) {
            tailSide = -1.8D;
        }

        double bx = this.getX();
        double by = this.getY();
        double bz = this.getZ();

        this.partTorso.movePartTo(bx + forward.x * 0.25D, by + torsoY, bz + forward.z * 0.25D);
        this.partNeck.movePartTo(bx + forward.x * neckFwd, by + neckY, bz + forward.z * neckFwd);
        this.partHead.movePartTo(bx + forward.x * headFwd, by + headY, bz + forward.z * headFwd);

        this.partTail1.movePartTo(
                bx - forward.x * 2.3D + right.x * (tailSide * 0.35D),
                by + tail1Y,
                bz - forward.z * 2.3D + right.z * (tailSide * 0.35D));
        this.partTail2.movePartTo(
                bx - forward.x * 4.3D + right.x * (tailSide * 0.75D),
                by + tail2Y,
                bz - forward.z * 4.3D + right.z * (tailSide * 0.75D));
        this.partTail3.movePartTo(
                bx - forward.x * 6.2D + right.x * (tailSide * 1.15D),
                by + tail3Y,
                bz - forward.z * 6.2D + right.z * (tailSide * 1.15D));

        this.partLegRight.movePartTo(
                bx - forward.x * 0.1D + right.x * 1.05D,
                by,
                bz - forward.z * 0.1D + right.z * 1.05D);
        this.partLegLeft.movePartTo(
                bx - forward.x * 0.1D - right.x * 1.05D,
                by,
                bz - forward.z * 0.1D - right.z * 1.05D);
    }

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return false;
    }

    @Override
    protected BodyRotationControl createBodyControl() {
        return new BodyRotationControl(this) {
            @Override
            public void clientTick() {
                if (isSleeping()) {
                    return;
                }
                if (!getCurrentAction().isEmpty()) {
                    yBodyRot = Mth.approachDegrees(yBodyRot, getYRot(), 12.0F);
                    return;
                }
                super.clientTick();
            }
        };
    }

    @Override
    public int getMaxHeadYRot() {
        return 45;
    }

    @Override
    public int getHeadRotSpeed() {
        return 6;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 960.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.28D)
                .add(Attributes.ATTACK_DAMAGE, 18.0D)
                .add(Attributes.FOLLOW_RANGE, 64.0D)
                .add(Attributes.ARMOR, 14.0D)
                .add(Attributes.ARMOR_TOUGHNESS, 6.0D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0D);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(DATA_SLEEPING, false);
        this.entityData.define(DATA_PHASE_2, false);
        this.entityData.define(DATA_ACTION, "");
        this.entityData.define(DATA_SHIELDING, false);
        this.entityData.define(DATA_PHASE2_EYES, false);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new AcroCombatGoal(this));
        this.goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.75D) {
            @Override
            public boolean canUse() {
                return !isSleeping() && getCurrentAction().isEmpty() && super.canUse();
            }
        });
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 20.0F) {
            @Override
            public boolean canUse() {
                return !isSleeping() && getCurrentAction().isEmpty() && super.canUse();
            }
        });

        this.targetSelector.addGoal(1, new HurtByTargetGoal(this) {
            @Override
            public boolean canUse() {
                if (getTarget() instanceof Player p && p.isAlive() && !p.isCreative() && !p.isSpectator()) {
                    return false;
                }
                return super.canUse();
            }
        });
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true) {
            @Override
            public boolean canUse() {
                return !isSleeping() && super.canUse();
            }
        });
    }

    public boolean isSleeping() {
        return this.entityData.get(DATA_SLEEPING);
    }

    public boolean areEyesClosed() {
        if (this.isSleeping() || this.isDeadOrDying()) {
            return true;
        }
        return "wake_up".equals(this.getCurrentAction()) && this.clientWakeTicks < 14;
    }

    public void setSleeping(boolean sleeping) {
        this.entityData.set(DATA_SLEEPING, sleeping);
    }

    public boolean isPhase2() {
        return this.entityData.get(DATA_PHASE_2);
    }

    public boolean hasPhase2Eyes() {
        return this.entityData.get(DATA_PHASE2_EYES);
    }

    public String getCurrentAction() {
        return this.entityData.get(DATA_ACTION);
    }

    public boolean isShielding() {
        return this.entityData.get(DATA_SHIELDING);
    }

    public void setShielding(boolean shielding) {
        this.entityData.set(DATA_SHIELDING, shielding);
    }

    public float getSmoothedTurnLean(float partialTick) {
        return Mth.lerp(partialTick, this.prevClientTurnLean, this.clientTurnLean);
    }

    private void startAction(String action, int durationTicks) {
        if (this.isShielding()) {
            this.setShielding(false);
            this.shieldTicks = 0;
        }
        this.entityData.set(DATA_ACTION, action);
        this.actionTick = 0;
        this.actionDuration = durationTicks;
    }

    private void clearAction() {
        this.entityData.set(DATA_ACTION, "");
        this.actionTick = 0;
        this.actionDuration = 0;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("Sleeping", this.isSleeping());
        tag.putBoolean("Phase2", this.isPhase2());
        tag.putBoolean("IntroPlayed", this.introPlayed);
        tag.putBoolean("ScaledForPlayers", this.scaledForPlayers);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("Sleeping")) {
            this.setSleeping(tag.getBoolean("Sleeping"));
        }
        if (tag.contains("IntroPlayed")) {
            this.introPlayed = tag.getBoolean("IntroPlayed");
        }
        if (tag.contains("ScaledForPlayers")) {
            this.scaledForPlayers = tag.getBoolean("ScaledForPlayers");
        }
        if (tag.contains("Phase2")) {
            boolean phase2 = tag.getBoolean("Phase2");
            this.entityData.set(DATA_PHASE_2, phase2);
            this.entityData.set(DATA_PHASE2_EYES, phase2);
            if (phase2) {
                this.bossEvent.setColor(BossEvent.BossBarColor.PURPLE);
            }
        }
        if (this.hasCustomName()) {
            this.bossEvent.setName(this.getDisplayName());
        }
    }

    @Override
    public void setCustomName(Component name) {
        super.setCustomName(name);
        this.bossEvent.setName(this.getDisplayName());
    }

    @Override
    public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        this.bossEvent.addPlayer(player);
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        this.bossEvent.removePlayer(player);
    }

    @Override
    public void aiStep() {
        super.aiStep();
        this.updatePartPositions();
        if (this.level().isClientSide) {
            double dx = this.getX() - this.xo;
            double dz = this.getZ() - this.zo;
            if ((dx * dx + dz * dz) > 0.00025D) {
                this.clientMoveGraceTicks = 5;
            } else if (this.clientMoveGraceTicks > 0) {
                this.clientMoveGraceTicks--;
            }
            if ("wake_up".equals(this.getCurrentAction())) {
                this.clientWakeTicks++;
            } else {
                this.clientWakeTicks = 0;
            }

            this.prevClientTurnLean = this.clientTurnLean;
            float targetLean = 0.0F;
            if (!this.isDeadOrDying() && !this.isSleeping() && this.getCurrentAction().isEmpty()
                    && this.isHorizontallyMoving()) {
                float turnRate = Mth.wrapDegrees(this.yBodyRot - this.yBodyRotO);
                targetLean = Mth.clamp(turnRate / 7.5F, -1.0F, 1.0F);
            }
            this.clientTurnLean = Mth.lerp(0.22F, this.clientTurnLean, targetLean);
            return;
        }

        this.bossEvent.setVisible(!this.isSleeping() && !this.introActive);
        this.bossEvent.setProgress(this.getHealth() / this.getMaxHealth());
        this.tickTemporaryTerrain();

        if (this.isDeadOrDying()) {
            return;
        }

        if (this.attackCooldown > 0)
            this.attackCooldown--;
        if (this.boulderCooldown > 0)
            this.boulderCooldown--;
        if (this.chargeCooldown > 0)
            this.chargeCooldown--;
        if (this.comboCooldown > 0)
            this.comboCooldown--;
        if (this.shieldCooldown > 0)
            this.shieldCooldown--;

        if (this.projectilePressure > 0 && ++this.projectileDecayTicks >= 80) {
            this.projectilePressure--;
            this.projectileDecayTicks = 0;
        }

        if (this.isShielding()) {
            this.shieldTicks--;
            LivingEntity target = this.getTarget();
            if (this.shieldTicks <= 0 || target == null || !target.isAlive() || !this.getCurrentAction().isEmpty()) {
                this.exitShieldMode(false);
            }
        }

        if (this.tickCount % 20 == 0 && !this.recentDamageByPlayer.isEmpty()) {
            Iterator<Map.Entry<UUID, Float>> dmgIt = this.recentDamageByPlayer.entrySet().iterator();
            while (dmgIt.hasNext()) {
                Map.Entry<UUID, Float> entry = dmgIt.next();
                float decayed = entry.getValue() * 0.85F;
                if (decayed < 1.0F) {
                    dmgIt.remove();
                } else {
                    entry.setValue(decayed);
                }
            }
        }

        if (!this.isSleeping() && !this.introActive && this.getCurrentAction().isEmpty()) {
            if (++this.aggroCheckTicks >= 90) {
                this.aggroCheckTicks = 0;
                this.reevaluateMultiplayerTarget();
            }
        }

        // Trigger Phase 2 cinematic transition at 50% HP (without interrupting wake_up or intro)
        if (!this.isPhase2()
                && this.getHealth() <= this.getMaxHealth() * 0.5F
                && !this.isSleeping()
                && !this.introActive
                && !"wake_up".equals(this.getCurrentAction())) {
            this.entityData.set(DATA_PHASE_2, true);
            this.bossEvent.setColor(BossEvent.BossBarColor.PURPLE);
            this.activeCombo = COMBO_NONE;
            this.comboStage = 0;
            this.exitShieldMode(false);
            this.phase2TransitionActive = true;
            this.getNavigation().stop();
            this.setDeltaMovement(0.0D, this.getDeltaMovement().y, 0.0D);
            this.faceTargetSmooth(180.0F);
            this.startAction("pose_intimidante", 25);
            if (this.level() instanceof ServerLevel serverLevel) {
                AABB notifyBox = this.getBoundingBox().inflate(48.0D);
                for (ServerPlayer sp : serverLevel.getEntitiesOfClass(ServerPlayer.class, notifyBox)) {
                    ModNetwork.sendBossPhase2(sp, this.getId(), 75);
                }
            }
            return;
        }

        // Subtle heavy steam exhale in Phase 2 so rage is readable from any angle
        if (this.hasPhase2Eyes() && !this.isSleeping() && this.tickCount % 7 == 0
                && this.level() instanceof ServerLevel serverLevel) {
            Vec3 fwd = Vec3.directionFromRotation(0.0F, this.yBodyRot);
            Vec3 snout = this.position().add(fwd.scale(4.2D)).add(0.0D, 3.2D, 0.0D);
            serverLevel.sendParticles(
                    ParticleTypes.SMOKE,
                    snout.x, snout.y, snout.z,
                    2, 0.25D, 0.12D, 0.25D, 0.02D);
        }

        // Wake up from sleep when a survival/adventure player enters the arena
        if (this.isSleeping()) {
            this.getNavigation().stop();
            Player nearest = this.level().getNearestPlayer(this, 30.0D);
            if (nearest != null && !nearest.isCreative() && !nearest.isSpectator()) {
                this.wakeUpIntoCombat(nearest);
            }
            return;
        }

        if (!this.getCurrentAction().isEmpty()) {
            this.tickCurrentAction();
        } else if (!this.isHorizontallyMoving()) {
            // Smoothly rotate the giant body toward where it is looking without spinning
            float diff = Mth.wrapDegrees(this.yHeadRot - this.yBodyRot);
            if (Math.abs(diff) > 10.0F) {
                float step = Mth.clamp(diff, -5.0F, 5.0F);
                this.yBodyRot = Mth.wrapDegrees(this.yBodyRot + step);
                this.setYRot(this.yBodyRot);
            }
        }
    }

    private boolean isHorizontallyMoving() {
        if (this.level().isClientSide) {
            return this.clientMoveGraceTicks > 0;
        }
        double dx = this.getX() - this.xo;
        double dz = this.getZ() - this.zo;
        return (dx * dx + dz * dz) > 0.00025D;
    }

    private boolean isTargetInFront(LivingEntity target, double minDot) {
        Vec3 forward = Vec3.directionFromRotation(0.0F, this.yBodyRot);
        Vec3 toTarget = new Vec3(target.getX() - this.getX(), 0.0D, target.getZ() - this.getZ());
        if (toTarget.lengthSqr() < 1.0E-4D) {
            return true;
        }
        return forward.dot(toTarget.normalize()) >= minDot;
    }

    private boolean isTargetOnRightSide(LivingEntity target) {
        Vec3 forward = Vec3.directionFromRotation(0.0F, this.yBodyRot);
        Vec3 right = new Vec3(-forward.z, 0.0D, forward.x);
        Vec3 toTarget = new Vec3(target.getX() - this.getX(), 0.0D, target.getZ() - this.getZ());
        return right.dot(toTarget) >= 0.0D;
    }

    private String pickTailWhipAction(LivingEntity target) {
        return (target != null && this.isTargetOnRightSide(target)) ? "tail_whip_right" : "tail_whip_left";
    }

    private void scaleHealthForNearbyPlayers() {
        if (this.scaledForPlayers || !(this.level() instanceof ServerLevel serverLevel)) {
            return;
        }
        this.scaledForPlayers = true;
        AABB arenaBox = this.getBoundingBox().inflate(48.0D);
        int playerCount = 0;
        for (Player player : serverLevel.getEntitiesOfClass(Player.class, arenaBox)) {
            if (player.isAlive() && !player.isCreative() && !player.isSpectator()) {
                playerCount++;
            }
        }
        if (playerCount <= 1) {
            return;
        }
        double mult = 1.0D + 0.45D * (playerCount - 1);
        AttributeInstance maxHealthAttr = this.getAttribute(Attributes.MAX_HEALTH);
        if (maxHealthAttr != null) {
            double newMax = Math.round(960.0D * mult);
            double prevMax = maxHealthAttr.getBaseValue();
            maxHealthAttr.setBaseValue(newMax);
            if (this.getHealth() >= prevMax - 1.0F) {
                this.setHealth((float) newMax);
            } else {
                this.setHealth(Math.min((float) newMax, this.getHealth() * (float) (newMax / Math.max(1.0D, prevMax))));
            }
        }
    }

    private void enterShieldMode(LivingEntity shooter) {
        this.setShielding(true);
        this.shieldTicks = 130;
        this.projectilePressure = 0;
        this.projectileDecayTicks = 0;
        if (shooter instanceof Player p && p.isAlive() && !p.isCreative() && !p.isSpectator()) {
            this.setTarget(p);
        }
        this.playSound(ModSounds.ACRO_ROAR.get(), 1.6F, 0.90F);
        this.playSound(SoundEvents.ARMOR_EQUIP_NETHERITE, 1.8F, 0.60F);
    }

    private void exitShieldMode(boolean brokenByAxe) {
        if (!this.isShielding()) {
            return;
        }
        this.setShielding(false);
        this.shieldTicks = 0;
        this.shieldCooldown = 280;
        if (brokenByAxe) {
            this.playSound(SoundEvents.SHIELD_BREAK, 2.2F, 0.65F);
            if (this.level() instanceof ServerLevel serverLevel) {
                serverLevel.sendParticles(
                        ParticleTypes.CRIT,
                        this.getX(), this.getY() + 2.4D, this.getZ(),
                        24, 1.4D, 1.0D, 1.4D, 0.25D);
            }
        }
    }

    private void reevaluateMultiplayerTarget() {
        if (!(this.level() instanceof ServerLevel serverLevel)) {
            return;
        }
        AABB searchBox = this.getBoundingBox().inflate(42.0D);
        List<Player> players = serverLevel.getEntitiesOfClass(
                Player.class,
                searchBox,
                p -> p.isAlive() && !p.isCreative() && !p.isSpectator());
        if (players.size() <= 1) {
            return;
        }

        LivingEntity current = this.getTarget();
        float currentScore = -1.0F;
        if (current instanceof Player cp && cp.isAlive() && !cp.isCreative() && !cp.isSpectator()) {
            double dist = Math.sqrt(this.distanceToSqr(cp));
            currentScore = this.recentDamageByPlayer.getOrDefault(cp.getUUID(), 0.0F)
                    + (float) Math.max(0.0D, 24.0D - dist * 0.6D);
        }

        Player bestCandidate = null;
        float bestScore = currentScore;
        for (Player p : players) {
            if (p == current) {
                continue;
            }
            double dist = Math.sqrt(this.distanceToSqr(p));
            float score = this.recentDamageByPlayer.getOrDefault(p.getUUID(), 0.0F)
                    + (float) Math.max(0.0D, 24.0D - dist * 0.6D);
            if (score > bestScore) {
                bestScore = score;
                bestCandidate = p;
            }
        }

        if (bestCandidate != null && (currentScore < 0.0F || bestScore > currentScore * 1.25F + 8.0F)) {
            this.setTarget(bestCandidate);
        }
    }

    private void wakeUpIntoCombat(LivingEntity target) {
        this.setSleeping(false);
        this.wakingQueuedRoar = true;
        this.setTarget(target);
        this.introWalkYaw = this.yBodyRot;
        this.scaleHealthForNearbyPlayers();
        this.startAction("wake_up", 55);

        if (!this.introPlayed && this.level() instanceof ServerLevel serverLevel) {
            this.introPlayed = true;
            this.introActive = true;
            // Notify nearby survival/adventure/creative players to play the 164-tick (8.2s) cinematic intro
            AABB notifyBox = this.getBoundingBox().inflate(48.0D);
            for (ServerPlayer sp : serverLevel.getEntitiesOfClass(ServerPlayer.class, notifyBox)) {
                ModNetwork.sendBossIntro(sp, this.getId(), 164);
            }
        }
    }

    private void startCombo(int comboType, LivingEntity target) {
        this.activeCombo = comboType;
        this.comboStage = 1;
        this.comboCooldown = this.isPhase2() ? 125 : 175;
        this.attackCooldown = 26;
        switch (comboType) {
            case COMBO_BACK_PUNISH -> this.startAction(this.pickTailWhipAction(target), 25);
            case COMBO_DEAD_WEIGHT -> this.startAction("stomp", 24);
            case COMBO_RAM_DRAG -> this.startAction("bite", 20);
            case COMBO_P2_SEISMIC -> {
                if (target != null) {
                    double dx = target.getX() - this.getX();
                    double dz = target.getZ() - this.getZ();
                    this.chargeYaw = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0F;
                } else {
                    this.chargeYaw = this.yBodyRot;
                }
                this.chargeCooldown = 180;
                this.startAction("charge", 34);
            }
            case COMBO_P2_FRENZY -> this.startAction("frenzy_bite", 30);
            case COMBO_P2_WILD_HUNT -> {
                this.boulderCooldown = 160;
                this.startAction("boulder_throw", 45);
            }
            default -> {
                this.activeCombo = COMBO_NONE;
                this.comboStage = 0;
            }
        }
    }

    private void advanceComboOrClear() {
        if (this.activeCombo == COMBO_NONE) {
            this.clearAction();
            return;
        }
        this.comboStage++;
        switch (this.activeCombo) {
            case COMBO_BACK_PUNISH -> {
                if (this.comboStage == 2) {
                    this.lungeBiteWasBlocked = false;
                    this.startAction("lunge_bite", 34);
                } else if (this.comboStage == 3 && this.lungeBiteWasBlocked) {
                    this.lungeBiteWasBlocked = false;
                    this.startAction("recover_tired", 44);
                } else {
                    this.lungeBiteWasBlocked = false;
                    this.activeCombo = COMBO_NONE;
                    this.comboStage = 0;
                    this.clearAction();
                }
            }
            case COMBO_DEAD_WEIGHT -> {
                if (this.comboStage == 2) {
                    this.startAction("head_sweep", 25);
                } else if (this.comboStage == 3) {
                    this.startAction("combo_rush", 24);
                } else if (this.comboStage == 4) {
                    this.startAction("body_slam", 36);
                } else if (this.comboStage == 5) {
                    this.startAction("recover_standup", 76);
                } else {
                    this.activeCombo = COMBO_NONE;
                    this.comboStage = 0;
                    this.clearAction();
                }
            }
            case COMBO_RAM_DRAG -> {
                if (this.comboStage == 2) {
                    this.startAction("grab_drag", 38);
                } else {
                    this.activeCombo = COMBO_NONE;
                    this.comboStage = 0;
                    this.clearAction();
                }
            }
            case COMBO_P2_SEISMIC -> {
                if (this.comboStage == 2) {
                    this.startAction("ground_slam_stuck", 64);
                } else {
                    this.activeCombo = COMBO_NONE;
                    this.comboStage = 0;
                    this.clearAction();
                }
            }
            case COMBO_P2_FRENZY -> {
                if (this.comboStage == 2) {
                    this.startAction(this.pickTailWhipAction(this.getTarget()), 25);
                } else if (this.comboStage == 3) {
                    this.startAction("bleed_bite", 29);
                } else if (this.comboStage == 4) {
                    this.startAction("roar2", 45);
                } else {
                    this.activeCombo = COMBO_NONE;
                    this.comboStage = 0;
                    this.clearAction();
                }
            }
            case COMBO_P2_WILD_HUNT -> {
                if (this.comboStage == 2) {
                    this.startAction("wild_hunt_rush", 32);
                } else if (this.comboStage == 3) {
                    this.lungeBiteWasBlocked = false;
                    this.startAction("lunge_bite", 34);
                } else if (this.comboStage == 4 && this.lungeBiteWasBlocked) {
                    this.lungeBiteWasBlocked = false;
                    this.startAction("recover_tired", 44);
                } else {
                    this.lungeBiteWasBlocked = false;
                    this.activeCombo = COMBO_NONE;
                    this.comboStage = 0;
                    this.clearAction();
                }
            }
            default -> {
                this.activeCombo = COMBO_NONE;
                this.comboStage = 0;
                this.clearAction();
            }
        }
    }

    private double getEffectiveReachSq(LivingEntity target, double baseReach) {
        double extra = target != null ? target.getBbWidth() * 0.55D : 0.0D;
        double reach = baseReach + extra;
        return reach * reach;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (this.introActive || this.phase2TransitionActive) {
            return false;
        }
        if (!this.level().isClientSide) {
            if (!this.scaledForPlayers && !this.isSleeping()) {
                this.scaleHealthForNearbyPlayers();
            }
            if (source.getEntity() instanceof Player attacker && !attacker.isCreative() && !attacker.isSpectator()) {
                this.recentDamageByPlayer.merge(attacker.getUUID(), amount, Float::sum);
            }

            if (this.isShielding()) {
                if (source.is(DamageTypeTags.IS_PROJECTILE)) {
                    if (source.getDirectEntity() instanceof Projectile proj) {
                        Vec3 vel = proj.getDeltaMovement();
                        proj.setDeltaMovement(-vel.x * 0.45D, Math.max(0.18D, Math.abs(vel.y) * 0.35D), -vel.z * 0.45D);
                        proj.hurtMarked = true;
                    }
                    this.playSound(SoundEvents.SHIELD_BLOCK, 1.8F, 0.72F);
                    if (this.level() instanceof ServerLevel serverLevel) {
                        serverLevel.sendParticles(
                                ParticleTypes.CRIT,
                                this.getX(), this.getY() + 2.6D, this.getZ(),
                                10, 1.2D, 0.8D, 1.2D, 0.2D);
                    }
                    return false;
                }
                if (!source.isIndirect()
                        && source.getEntity() instanceof LivingEntity attacker
                        && attacker.getMainHandItem().getItem() instanceof AxeItem) {
                    this.exitShieldMode(true);
                } else {
                    amount *= 0.70F;
                    this.playSound(SoundEvents.SHIELD_BLOCK, 0.8F, 0.58F);
                }
            } else if (source.is(DamageTypeTags.IS_PROJECTILE) && !this.isSleeping()) {
                LivingEntity shooter = source.getEntity() instanceof LivingEntity living ? living : null;
                int gain = (shooter != null && this.distanceToSqr(shooter) > 121.0D) ? 2 : 1;
                this.projectilePressure += gain;
                this.projectileDecayTicks = 0;
                if (this.projectilePressure >= 3
                        && this.shieldCooldown <= 0
                        && this.getCurrentAction().isEmpty()) {
                    this.enterShieldMode(shooter);
                }
            }
        }
        boolean result = super.hurt(source, amount);
        if (result && !this.level().isClientSide && this.isSleeping()) {
            LivingEntity attacker = source.getEntity() instanceof LivingEntity living ? living : null;
            this.wakeUpIntoCombat(attacker);
        }
        return result;
    }

    private void tickCurrentAction() {
        String action = this.getCurrentAction();
        this.actionTick++;

        switch (action) {
            case "wake_up" -> {
                this.getNavigation().stop();
                if (this.actionTick >= this.actionDuration) {
                    if (this.introActive) {
                        this.startAction("walk_scan", 64);
                    } else if (this.wakingQueuedRoar) {
                        this.wakingQueuedRoar = false;
                        this.startAction("roar2", 45);
                    } else {
                        this.clearAction();
                    }
                }
            }
            case "walk_scan" -> {
                this.getNavigation().stop();
                // Stride heavily out of the cave while scanning left and right for prey
                this.setYRot(this.introWalkYaw);
                this.yBodyRot = this.introWalkYaw;
                this.yHeadRot = this.introWalkYaw;
                Vec3 dir = Vec3.directionFromRotation(0.0F, this.introWalkYaw);
                this.setDeltaMovement(dir.x * 0.15D, this.getDeltaMovement().y, dir.z * 0.15D);

                if (this.actionTick == 4 || this.actionTick == 20 || this.actionTick == 36 || this.actionTick == 52) {
                    this.playSound(ModSounds.ACRO_STEP.get(), 2.2F, 0.95F);
                    this.spawnGroundShockwaveParticles(2.2D);
                }
                if (this.actionTick >= this.actionDuration) {
                    this.setDeltaMovement(0.0D, this.getDeltaMovement().y, 0.0D);
                    if (this.introActive) {
                        this.wakingQueuedRoar = false;
                        this.startAction("roar2", 45);
                    } else {
                        this.clearAction();
                    }
                }
            }
            case "pose_intimidante" -> {
                this.getNavigation().stop();
                this.setDeltaMovement(0.0D, this.getDeltaMovement().y, 0.0D);
                if (this.actionTick == 10) {
                    this.entityData.set(DATA_PHASE2_EYES, true);
                    this.playSound(ModSounds.ACRO_AMBIENT.get(), 2.2F, 0.78F);
                    this.triggerCameraShake(28.0D, 0.52F, 8);
                }
                if (this.actionTick >= this.actionDuration) {
                    this.startAction("rugido_2", 50);
                }
            }
            case "rugido_2" -> {
                this.getNavigation().stop();
                this.setDeltaMovement(0.0D, this.getDeltaMovement().y, 0.0D);
                if (this.actionTick == 8) {
                    this.playSound(ModSounds.ACRO_ROAR_PHASE2.get(), 4.2F, 0.96F);
                    this.spawnGroundShockwaveParticles(6.5D);
                    if (this.level() instanceof ServerLevel serverLevel) {
                        this.spawnRisingTerrainRing(serverLevel, this.position(), 2.6D, 5.4D, 20, 0.58F, 0);
                    }
                    this.triggerCameraShake(34.0D, 1.55F, 20);
                    this.dealAoEDamage(6.8D, 6.0F, 1.15D, 0.25D);
                }
                if (this.actionTick >= this.actionDuration) {
                    this.phase2TransitionActive = false;
                    this.clearAction();
                }
            }
            case "roar2", "roar" -> {
                this.getNavigation().stop();
                if ("roar2".equals(action) && this.introActive && this.actionTick <= 9) {
                    this.faceTargetSmooth(9.0F);
                }
                int roarTick = "roar".equals(action) ? 18 : 10;
                if (this.actionTick == roarTick) {
                    if ("roar".equals(action)) {
                        this.playSound(ModSounds.ACRO_ROAR.get(), 3.8F, 0.92F);
                        this.spawnGroundShockwaveParticles(5.0D);
                    } else {
                        this.playSound(this.isPhase2() ? ModSounds.ACRO_ROAR_PHASE2.get() : ModSounds.ACRO_ROAR.get(), 4.0F, 1.0F);
                        if (this.introActive) {
                            this.spawnGroundShockwaveParticles(4.0D);
                        }
                    }
                    if (!this.introActive) {
                        this.dealAoEDamage(6.0D, 6.0F, 0.85D, 0.22D);
                        this.triggerCameraShake(28.0D, 0.95F, 15);
                    }
                }
                if (this.actionTick >= this.actionDuration) {
                    if (this.introActive) {
                        this.introActive = false;
                        this.clearAction();
                    } else {
                        this.advanceComboOrClear();
                    }
                }
            }
            case "bite" -> {
                this.getNavigation().stop();
                if (this.actionTick <= 6) {
                    this.faceTargetSmooth(7.0F);
                }
                if (this.actionTick == 10) {
                    this.playSound(ModSounds.ACRO_BITE.get(), 2.0F, 0.96F);
                    this.dealFrontalDamage(4.8D, 18.0F, 0.65D);
                    this.triggerBiteGroundCrack(3.0D, 26, 0.34F);
                    this.triggerCameraShake(18.0D, 0.42F, 6);
                }
                if (this.actionTick >= this.actionDuration) {
                    this.advanceComboOrClear();
                }
            }
            case "frenzy_bite" -> {
                this.getNavigation().stop();
                if (this.actionTick <= 6
                        || (this.actionTick >= 11 && this.actionTick <= 15)
                        || (this.actionTick >= 19 && this.actionTick <= 22)) {
                    this.faceTargetSmooth(6.5F);
                }
                if (this.actionTick == 8 || this.actionTick == 17) {
                    this.playSound(ModSounds.ACRO_BITE.get(), 1.9F, 1.06F);
                    this.dealFrontalDamage(5.2D, 9.0F, 0.15D, true);
                    this.triggerBiteGroundCrack(2.2D, 20, 0.25F);
                    this.triggerCameraShake(16.0D, 0.35F, 5);
                } else if (this.actionTick == 24) {
                    this.playSound(ModSounds.ACRO_LUNGE_BITE.get(), 2.1F, 1.0F);
                    this.dealFrontalDamage(5.5D, 13.0F, 0.75D, true);
                    this.triggerBiteGroundCrack(3.2D, 26, 0.38F);
                    this.triggerCameraShake(20.0D, 0.55F, 8);
                }
                if (this.actionTick >= this.actionDuration) {
                    this.advanceComboOrClear();
                }
            }
            case "tail_whip", "tail_whip_right", "tail_whip_left" -> {
                this.getNavigation().stop();
                if (this.actionTick == 14) {
                    this.playSound(ModSounds.ACRO_TAIL_WHIP.get(), 2.2F, 0.96F);
                    this.triggerCameraShake(18.0D, 0.48F, 7);
                    boolean hitRight = "tail_whip_right".equals(action);
                    this.dealTailWhipDamage(hitRight, 5.6D, 16.0F, 1.15D, 0.28D);
                }
                if (this.actionTick >= this.actionDuration) {
                    this.advanceComboOrClear();
                }
            }
            case "head_sweep" -> {
                this.getNavigation().stop();
                if (this.actionTick <= 6) {
                    this.faceTargetSmooth(6.0F);
                }
                if (this.actionTick == 13) {
                    this.playSound(ModSounds.ACRO_TAIL_WHIP.get(), 1.9F, 0.85F);
                    this.playSound(ModSounds.ACRO_BITE.get(), 1.6F, 0.92F);
                    this.triggerCameraShake(20.0D, 0.52F, 7);
                    this.dealHeadSweepDamage(5.4D, 17.0F, 1.10D);
                    this.triggerHeadSweepGroundCrack();
                }
                if (this.actionTick >= this.actionDuration) {
                    this.advanceComboOrClear();
                }
            }
            case "stomp" -> {
                this.getNavigation().stop();
                if (this.actionTick == 12) {
                    this.playSound(ModSounds.ACRO_SLAM.get(), 2.4F, 1.05F);
                    this.spawnGroundShockwaveParticles(4.5D);
                    this.triggerStompGroundImpact();
                    this.triggerCameraShake(26.0D, 0.92F, 11);
                    this.dealAoEDamage(5.2D, 17.0F, 0.90D, 0.34D);
                }
                if (this.actionTick >= this.actionDuration) {
                    this.advanceComboOrClear();
                }
            }
            case "quad_stomp" -> {
                this.getNavigation().stop();
                if (this.actionTick == 11 || this.actionTick == 23 || this.actionTick == 35 || this.actionTick == 46) {
                    boolean rightFoot = (this.actionTick == 11 || this.actionTick == 35);
                    this.playSound(ModSounds.ACRO_SLAM.get(), 2.3F, rightFoot ? 0.96F : 1.06F);
                    this.spawnGroundShockwaveParticles(5.0D);
                    this.triggerFootStompImpact(rightFoot);
                    this.triggerCameraShake(28.0D, 0.96F, 9);
                    this.dealAoEDamage(5.5D, 13.0F, 0.85D, 0.30D);
                }
                if (this.actionTick >= this.actionDuration) {
                    this.advanceComboOrClear();
                }
            }
            case "ground_slam_stuck" -> {
                this.getNavigation().stop();
                if (this.actionTick <= 9) {
                    this.faceTargetSmooth(6.0F);
                }
                if (this.actionTick == 14) {
                    this.playSound(ModSounds.ACRO_SLAM.get(), 2.6F, 0.88F);
                    this.spawnGroundShockwaveParticles(6.5D);
                    this.triggerGroundSlamImpact();
                    this.triggerCameraShake(32.0D, 1.45F, 16);
                    this.dealShieldBreakAoEDamage(6.4D, 25.0F, 1.15D, 0.38D, 100);
                } else if (this.actionTick == 28 || this.actionTick == 42) {
                    this.playSound(ModSounds.ACRO_AMBIENT.get(), 1.7F, 0.85F);
                    this.spawnGroundShockwaveParticles(2.2D);
                } else if (this.actionTick == 56) {
                    this.playSound(SoundEvents.STONE_BREAK, 1.8F, 0.65F);
                    this.spawnGroundShockwaveParticles(3.5D);
                }
                if (this.actionTick >= this.actionDuration) {
                    this.advanceComboOrClear();
                }
            }
            case "bleed_bite" -> {
                this.getNavigation().stop();
                if (this.actionTick <= 8) {
                    this.faceTargetSmooth(9.0F);
                }
                if (this.actionTick == 10) {
                    this.playSound(ModSounds.ACRO_BITE.get(), 2.0F, 1.0F);
                    this.dealBleedBiteDamage(false);
                } else if (this.actionTick == 17) {
                    this.playSound(ModSounds.ACRO_LUNGE_BITE.get(), 2.2F, 0.95F);
                    this.dealBleedBiteDamage(true);
                    this.triggerCameraShake(20.0D, 0.65F, 8);
                }
                if (this.actionTick >= this.actionDuration) {
                    this.advanceComboOrClear();
                }
            }
            case "wild_hunt_rush" -> {
                this.getNavigation().stop();
                LivingEntity target = this.getTarget();
                if (target == null || !target.isAlive()) {
                    this.activeCombo = COMBO_NONE;
                    this.comboStage = 0;
                    this.clearAction();
                    return;
                }
                this.faceTargetSmooth(10.0F);
                Vec3 dir = Vec3.directionFromRotation(0.0F, this.yBodyRot);
                this.setDeltaMovement(dir.x * 0.68D, this.getDeltaMovement().y, dir.z * 0.68D);

                if (this.actionTick % 4 == 0 && this.level() instanceof ServerLevel serverLevel) {
                    Vec3 trailPos = this.position().add(dir.scale(1.6D));
                    this.crackGroundLine(serverLevel, trailPos, dir, 1.6D, 24, 0.32F);
                    this.playSound(ModSounds.ACRO_STEP.get(), 2.2F, 1.0F);
                    this.triggerCameraShake(24.0D, 0.56F, 6);
                }

                // Knock aside any allies trying to intercept the direct hunt (low damage, massive lateral push)
                AABB clearBox = this.getBoundingBox().move(dir.scale(1.4D)).inflate(1.2D, 0.8D, 1.2D);
                for (LivingEntity bystander : this.level().getEntitiesOfClass(LivingEntity.class, clearBox,
                        e -> e != this && e != target && e.isAlive())) {
                    boolean hurt = bystander.hurt(this.damageSources().mobAttack(this), 5.0F);
                    this.applyControlledKnockback(bystander, 1.65D, 0.32D, hurt);
                }

                if (this.distanceToSqr(target) <= this.getEffectiveReachSq(target, 5.2D)
                        || this.actionTick >= this.actionDuration) {
                    this.setDeltaMovement(0.0D, this.getDeltaMovement().y, 0.0D);
                    this.advanceComboOrClear();
                }
            }
            case "combo_rush" -> {
                this.getNavigation().stop();
                LivingEntity target = this.getTarget();
                if (target == null || !target.isAlive()) {
                    this.activeCombo = COMBO_NONE;
                    this.comboStage = 0;
                    this.clearAction();
                    return;
                }
                this.faceTargetSmooth(11.0F);
                Vec3 dir = Vec3.directionFromRotation(0.0F, this.yBodyRot);
                this.setDeltaMovement(dir.x * 0.56D, this.getDeltaMovement().y, dir.z * 0.56D);
                if (this.actionTick % 7 == 0) {
                    this.playSound(ModSounds.ACRO_STEP.get(), 2.1F, 1.0F);
                    this.triggerCameraShake(22.0D, 0.48F, 6);
                }
                if (this.distanceToSqr(target) <= this.getEffectiveReachSq(target, 5.2D)
                        || this.actionTick >= this.actionDuration) {
                    this.setDeltaMovement(0.0D, this.getDeltaMovement().y, 0.0D);
                    this.advanceComboOrClear();
                }
            }
            case "lunge_bite" -> {
                this.getNavigation().stop();
                if (this.actionTick <= 11) {
                    this.faceTargetSmooth(14.0F);
                }
                if (this.actionTick == 4) {
                    this.playSound(ModSounds.ACRO_AMBIENT.get(), 2.0F, 1.05F);
                }
                if (this.actionTick >= 12 && this.actionTick <= 18) {
                    LivingEntity target = this.getTarget();
                    boolean tooClose = target != null
                            && this.distanceToSqr(target) <= this.getEffectiveReachSq(target, 4.2D);
                    if (tooClose) {
                        this.setDeltaMovement(0.0D, this.getDeltaMovement().y, 0.0D);
                    } else {
                        Vec3 dir = Vec3.directionFromRotation(0.0F, this.yBodyRot);
                        this.setDeltaMovement(dir.x * 0.52D, this.getDeltaMovement().y, dir.z * 0.52D);
                    }
                } else if (this.actionTick == 19) {
                    this.setDeltaMovement(0.0D, this.getDeltaMovement().y, 0.0D);
                }
                if (this.actionTick == 18) {
                    this.playSound(ModSounds.ACRO_LUNGE_BITE.get(), 2.3F, 0.95F);
                    this.dealShieldBreakerLungeDamage();
                    this.triggerBiteGroundCrack(3.6D, 30, 0.42F);
                    this.triggerCameraShake(24.0D, 0.78F, 9);
                }
                if (this.actionTick >= this.actionDuration) {
                    this.advanceComboOrClear();
                }
            }
            case "body_slam" -> {
                this.getNavigation().stop();
                if (this.actionTick <= 9) {
                    this.faceTargetSmooth(6.0F);
                }
                if (this.actionTick == 4) {
                    this.playSound(ModSounds.ACRO_ROAR.get(), 2.0F, 0.85F);
                }
                if (this.actionTick == 16) {
                    this.playSound(ModSounds.ACRO_SLAM.get(), 2.6F, 0.90F);
                    this.spawnGroundShockwaveParticles(6.5D);
                    this.triggerGroundSlamImpact();
                    this.triggerCameraShake(32.0D, 1.48F, 18);
                    this.dealBodySlamDamage(6.5D);
                }
                if (this.actionTick >= this.actionDuration) {
                    this.advanceComboOrClear();
                }
            }
            case "grab_drag" -> {
                // Brute-force "Ariete Terrestre" (Ground-Plow Bulldozer Ram) — works identically on players & giant bosses
                this.getNavigation().stop();
                if (this.actionTick == 1) {
                    this.ramHitEntities.clear();
                    LivingEntity target = this.getTarget();
                    if (target != null) {
                        double dx = target.getX() - this.getX();
                        double dz = target.getZ() - this.getZ();
                        this.dragYaw = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0F;
                    } else {
                        this.dragYaw = this.yBodyRot;
                    }
                    this.playSound(ModSounds.ACRO_ROAR.get(), 2.0F, 0.92F);
                }
                if (this.actionTick <= 5) {
                    LivingEntity target = this.getTarget();
                    if (target != null) {
                        double dx = target.getX() - this.getX();
                        double dz = target.getZ() - this.getZ();
                        float desiredYaw = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0F;
                        this.dragYaw = Mth.approachDegrees(this.dragYaw, desiredYaw, 4.5F);
                    }
                }
                this.setYRot(this.dragYaw);
                this.yBodyRot = this.dragYaw;
                this.yHeadRot = this.dragYaw;
                Vec3 dir = Vec3.directionFromRotation(0.0F, this.dragYaw);
                this.setDeltaMovement(dir.x * 0.72D, this.getDeltaMovement().y, dir.z * 0.72D);

                if (this.actionTick % 3 == 0 && this.level() instanceof ServerLevel serverLevel) {
                    Vec3 plowPos = this.position().add(dir.scale(3.4D));
                    this.crackGroundLine(serverLevel, plowPos, dir, 1.8D, 26, 0.34F);
                    this.playSound(ModSounds.ACRO_STEP.get(), 2.0F, 0.96F);
                    this.triggerCameraShake(24.0D, 0.54F, 6);
                }

                AABB plowBox = this.getBoundingBox().move(dir.scale(2.2D)).inflate(1.1D, 1.0D, 1.1D);
                boolean crashedIntoTitan = false;
                for (LivingEntity hit : this.level().getEntitiesOfClass(LivingEntity.class, plowBox,
                        e -> e != this && e.isAlive())) {
                    if (!this.ramHitEntities.add(hit.getId())) {
                        continue;
                    }
                    hit.invulnerableTime = 0;
                    DamageSource ramSource = this.damageSources().mobAttack(this);
                    if (hit instanceof Player player && player.isDamageSourceBlocked(ramSource)) {
                        this.disablePlayerShield(player, ramSource, 22.0F, 90, 1.25D);
                    } else {
                        boolean hurt = this.hurtWithCrushingFloor(hit, ramSource, 22.0F, 6.5F);
                        this.applyControlledKnockback(hit, 1.35D, 0.34D, hurt);
                    }
                    this.playSound(ModSounds.ACRO_LUNGE_BITE.get(), 2.2F, 0.90F);
                    this.triggerCameraShake(26.0D, 0.95F, 10);
                    // Head-on clash against another giant beast (e.g. T-Rex) stops the ram with explosive impact
                    if (hit.getBbWidth() >= 1.5F) {
                        crashedIntoTitan = true;
                    }
                }

                if (crashedIntoTitan || (this.horizontalCollision && this.actionTick > 6)) {
                    this.setDeltaMovement(0.0D, this.getDeltaMovement().y, 0.0D);
                    this.playSound(ModSounds.ACRO_SLAM.get(), 2.2F, 0.92F);
                    this.playSound(ModSounds.ACRO_HURT.get(), 2.0F, 0.86F);
                    this.spawnGroundShockwaveParticles(5.0D);
                    this.triggerCameraShake(28.0D, 1.25F, 14);
                    this.activeCombo = COMBO_NONE;
                    this.comboStage = 0;
                    this.startAction("stun", 45);
                } else if (this.actionTick >= this.actionDuration) {
                    this.setDeltaMovement(0.0D, this.getDeltaMovement().y, 0.0D);
                    this.playSound(ModSounds.ACRO_AMBIENT.get(), 1.9F, 0.82F);
                    this.spawnGroundShockwaveParticles(4.0D);
                    this.triggerCameraShake(24.0D, 0.85F, 10);
                    this.activeCombo = COMBO_NONE;
                    this.comboStage = 0;
                    this.startAction("recover_standup", 76);
                }
            }
            case "recover_tired", "recover_standup", "recover_shake" -> {
                this.getNavigation().stop();
                if ("recover_tired".equals(action) && this.actionTick >= 8 && this.actionTick <= 32) {
                    Vec3 back = Vec3.directionFromRotation(0.0F, this.yBodyRot).scale(-0.08D);
                    this.setDeltaMovement(back.x, this.getDeltaMovement().y, back.z);
                } else if ("recover_shake".equals(action) && this.actionTick >= 6 && this.actionTick <= 28) {
                    Vec3 back = Vec3.directionFromRotation(0.0F, this.yBodyRot).scale(-0.11D);
                    this.setDeltaMovement(back.x, this.getDeltaMovement().y, back.z);
                }
                if (this.actionTick == 15 || this.actionTick == 40) {
                    this.playSound(ModSounds.ACRO_AMBIENT.get(), 1.6F, 0.88F);
                }
                if (this.actionTick >= this.actionDuration) {
                    this.activeCombo = COMBO_NONE;
                    this.comboStage = 0;
                    this.clearAction();
                }
            }
            case "ground_slam" -> {
                this.getNavigation().stop();
                if (this.actionTick <= 9) {
                    this.faceTargetSmooth(5.5F);
                }
                if (this.actionTick == 14) {
                    this.playSound(ModSounds.ACRO_SLAM.get(), 2.4F, 0.95F);
                    this.spawnGroundShockwaveParticles(6.0D);
                    this.triggerGroundSlamImpact();
                    this.triggerCameraShake(30.0D, 1.30F, 15);
                    this.dealAoEDamage(6.0D, 24.0F, 1.05D, 0.38D);
                }
                if (this.actionTick >= this.actionDuration) {
                    this.clearAction();
                }
            }
            case "boulder_throw" -> {
                this.getNavigation().stop();
                if (this.actionTick <= 26) {
                    this.faceTargetSmooth(5.0F);
                }
                if (this.actionTick == 15) {
                    this.spawnGroundShockwaveParticles(2.5D);
                    this.playSound(SoundEvents.STONE_BREAK, 1.8F, 0.6F);
                }
                if (this.actionTick == 33) {
                    this.throwBoulderAtTarget();
                }
                if (this.actionTick >= this.actionDuration) {
                    this.advanceComboOrClear();
                }
            }
            case "charge" -> {
                // Slight course correction only during the opening 5 ticks; then commit straight
                if (this.actionTick <= 5) {
                    LivingEntity target = this.getTarget();
                    if (target != null) {
                        double dx = target.getX() - this.getX();
                        double dz = target.getZ() - this.getZ();
                        float desiredYaw = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0F;
                        this.chargeYaw = Mth.approachDegrees(this.chargeYaw, desiredYaw, 2.0F);
                    }
                }
                this.setYRot(this.chargeYaw);
                this.yBodyRot = this.chargeYaw;
                this.yHeadRot = this.chargeYaw;

                Vec3 dir = Vec3.directionFromRotation(0.0F, this.chargeYaw);
                this.setDeltaMovement(dir.x * 0.78D, this.getDeltaMovement().y, dir.z * 0.78D);

                // Heavy charge lifts ground blocks with every stride
                if (this.actionTick % 4 == 0 && this.level() instanceof ServerLevel serverLevel) {
                    Vec3 stepPos = this.position().add(dir.scale(1.4D));
                    this.crackGroundLine(serverLevel, stepPos, dir, 1.5D, 24, 0.34F);
                    this.playSound(ModSounds.ACRO_STEP.get(), 2.2F, 0.94F);
                    this.triggerCameraShake(24.0D, 0.58F, 6);
                }

                AABB chargeBox = this.getBoundingBox()
                        .move(dir.x * 1.4D, 0.0D, dir.z * 1.4D)
                        .inflate(0.6D, 0.5D, 0.6D);

                LivingEntity primaryHit = null;
                List<LivingEntity> hits = this.level().getEntitiesOfClass(
                        LivingEntity.class,
                        chargeBox,
                        e -> e != this && e.isAlive());
                for (LivingEntity hit : hits) {
                    boolean isPrimary = hit == this.getTarget()
                            || (hit instanceof Player p && !p.isCreative() && !p.isSpectator());
                    if (isPrimary) {
                        primaryHit = hit;
                        break;
                    } else {
                        // Brush aside slimes/animals without aborting the charge
                        boolean hurt = hit.hurt(this.damageSources().mobAttack(this), 8.0F);
                        this.applyControlledKnockback(hit, 0.9D, 0.25D, hurt);
                    }
                }

                if (primaryHit != null) {
                    DamageSource chargeSource = this.damageSources().mobAttack(this);
                    boolean blocked = primaryHit.isDamageSourceBlocked(chargeSource);
                    if (blocked) {
                        primaryHit.hurt(chargeSource, 22.0F);
                        this.applyControlledKnockback(primaryHit, 0.8D, 0.0D, false);
                        this.setDeltaMovement(0.0D, this.getDeltaMovement().y, 0.0D);
                        this.activeCombo = COMBO_NONE;
                        this.comboStage = 0;
                        this.startAction("stun", 45);
                        this.playSound(ModSounds.ACRO_HURT.get(), 2.2F, 0.85F);
                    } else {
                        this.dealAoEDamage(3.4D, 22.0F, 1.25D, 0.35D);
                        // 2-second impact stun on target + heavy tremor
                        primaryHit.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 3));
                        this.triggerCameraShake(26.0D, 1.15F, 12);
                        this.startAction("charge_impact", 15);
                        this.playSound(ModSounds.ACRO_SLAM.get(), 2.2F, 0.98F);
                    }
                } else if (this.horizontalCollision && this.actionTick > 4) {
                    this.setDeltaMovement(0.0D, this.getDeltaMovement().y, 0.0D);
                    this.spawnGroundShockwaveParticles(3.0D);
                    this.triggerCameraShake(26.0D, 1.05F, 10);
                    this.activeCombo = COMBO_NONE;
                    this.comboStage = 0;
                    this.startAction("stun", 45);
                    this.playSound(ModSounds.ACRO_SLAM.get(), 2.0F, 0.90F);
                    this.playSound(ModSounds.ACRO_HURT.get(), 2.0F, 0.85F);
                } else if (this.actionTick >= this.actionDuration) {
                    this.startAction("charge_impact", 15);
                }
            }
            case "charge_impact" -> {
                this.getNavigation().stop();
                if (this.actionTick >= this.actionDuration) {
                    this.advanceComboOrClear();
                }
            }
            case "stun" -> {
                this.getNavigation().stop();
                if (this.actionTick >= this.actionDuration) {
                    this.activeCombo = COMBO_NONE;
                    this.comboStage = 0;
                    this.clearAction();
                }
            }
            default -> this.clearAction();
        }
    }

    private void faceTargetSmooth(float maxTurnDeg) {
        LivingEntity target = this.getTarget();
        if (target != null) {
            this.getLookControl().setLookAt(target, maxTurnDeg, 30.0F);
            double dx = target.getX() - this.getX();
            double dz = target.getZ() - this.getZ();
            float desiredYaw = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0F;
            float nextYaw = Mth.approachDegrees(this.getYRot(), desiredYaw, maxTurnDeg);
            this.setYRot(nextYaw);
            this.yBodyRot = nextYaw;
            this.yHeadRot = nextYaw;
        }
    }

    private void applyControlledKnockback(LivingEntity entity, double horizForce, double maxVerticalY,
            boolean wasHurt) {
        Vec3 horiz = new Vec3(entity.getX() - this.getX(), 0.0D, entity.getZ() - this.getZ());
        if (horiz.lengthSqr() < 1.0E-4D) {
            horiz = Vec3.directionFromRotation(0.0F, this.yBodyRot);
        } else {
            horiz = horiz.normalize();
        }

        if (!wasHurt) {
            // Respect shields / invulnerability frames: light horizontal shove, zero
            // vertical launch
            Vec3 current = entity.getDeltaMovement();
            entity.setDeltaMovement(
                    current.x + horiz.x * horizForce * 0.25D,
                    current.y,
                    current.z + horiz.z * horizForce * 0.25D);
            entity.hurtMarked = true;
            return;
        }

        double cappedY = Mth.clamp(Math.max(entity.getDeltaMovement().y, maxVerticalY), 0.0D, 0.42D);
        entity.setDeltaMovement(horiz.x * horizForce, cappedY, horiz.z * horizForce);
        entity.hurtMarked = true;
    }

    /**
     * Applies normal physical damage and guarantees a fair minimum crushing floor against
     * maxed-out Protection IV armor (without ever one-shotting unenchanted players, since
     * extra crushing damage is only applied if armor+enchants mitigated the hit below the floor).
     */
    private boolean hurtWithCrushingFloor(LivingEntity target, DamageSource source, float physicalDamage,
            float minRealDamage) {
        float beforeTotal = target.getHealth() + target.getAbsorptionAmount();
        boolean hurt = target.hurt(source, physicalDamage);
        if (hurt && minRealDamage > 0.0F && target.isAlive()) {
            float afterTotal = target.getHealth() + target.getAbsorptionAmount();
            float actualLost = beforeTotal - afterTotal;
            if (actualLost < minRealDamage) {
                float extra = minRealDamage - actualLost;
                target.invulnerableTime = 0;
                target.hurt(this.damageSources().starve(), extra);
            }
        }
        return hurt;
    }

    private void dealFrontalDamage(double range, float damage, double knockback) {
        this.dealFrontalDamage(range, damage, knockback, false);
    }

    private void dealFrontalDamage(double range, float damage, double knockback, boolean resetInvulnerability) {
        Vec3 forward = Vec3.directionFromRotation(0.0F, this.yBodyRot).scale(range * 0.65D);
        AABB hitBox = this.getBoundingBox().move(forward).inflate(1.2D, 1.4D, 1.2D);
        float minReal = damage >= 16.0F ? 4.0F : 2.5F;
        for (LivingEntity entity : this.level().getEntitiesOfClass(LivingEntity.class, hitBox)) {
            if (entity != this && entity.isAlive()) {
                if (resetInvulnerability) {
                    entity.invulnerableTime = 0;
                }
                boolean hurt = this.hurtWithCrushingFloor(entity, this.damageSources().mobAttack(this), damage, minReal);
                this.applyControlledKnockback(entity, knockback, 0.20D, hurt);
            }
        }
    }

    private void dealAoEDamage(double radius, float damage, double knockback, double maxVerticalY) {
        AABB hitBox = this.getBoundingBox().inflate(radius, 1.8D, radius);
        float minReal = damage >= 20.0F ? 6.5F : (damage >= 12.0F ? 4.0F : 0.0F);
        for (LivingEntity entity : this.level().getEntitiesOfClass(LivingEntity.class, hitBox)) {
            if (entity != this && entity.isAlive()) {
                boolean hurt = this.hurtWithCrushingFloor(entity, this.damageSources().mobAttack(this), damage, minReal);
                this.applyControlledKnockback(entity, knockback, maxVerticalY, hurt);
            }
        }
    }

    private void dealTailWhipDamage(boolean hitRightSide, double radius, float damage, double knockback,
            double maxVerticalY) {
        Vec3 forward = Vec3.directionFromRotation(0.0F, this.yBodyRot);
        Vec3 right = new Vec3(-forward.z, 0.0D, forward.x);
        Vec3 whipSide = hitRightSide ? right : right.scale(-1.0D);

        AABB hitBox = this.getBoundingBox()
                .move(forward.scale(-1.2D).add(whipSide.scale(1.6D)))
                .inflate(radius, 1.8D, radius);

        for (LivingEntity entity : this.level().getEntitiesOfClass(LivingEntity.class, hitBox)) {
            if (entity == this || !entity.isAlive()) {
                continue;
            }
            Vec3 toEntity = new Vec3(entity.getX() - this.getX(), 0.0D, entity.getZ() - this.getZ());
            if (toEntity.lengthSqr() > 0.01D) {
                Vec3 dir = toEntity.normalize();
                double fwdDot = forward.dot(dir);
                double sideDot = whipSide.dot(dir);
                // Must be on the whipping side or behind the boss, and never far in front of the head
                if (fwdDot > 0.45D) {
                    continue;
                }
                if (sideDot < -0.10D && fwdDot > -0.45D) {
                    continue;
                }
            }
            boolean hurt = this.hurtWithCrushingFloor(entity, this.damageSources().mobAttack(this), damage, 4.0F);
            this.applyControlledKnockback(entity, knockback, maxVerticalY, hurt);
        }
    }

    private void dealHeadSweepDamage(double radius, float damage, double knockback) {
        Vec3 forward = Vec3.directionFromRotation(0.0F, this.yBodyRot);
        AABB hitBox = this.getBoundingBox().move(forward.scale(1.6D)).inflate(radius, 1.6D, radius);
        for (LivingEntity entity : this.level().getEntitiesOfClass(LivingEntity.class, hitBox)) {
            if (entity == this || !entity.isAlive()) {
                continue;
            }
            Vec3 toEntity = new Vec3(entity.getX() - this.getX(), 0.0D, entity.getZ() - this.getZ());
            if (toEntity.lengthSqr() > 0.01D && forward.dot(toEntity.normalize()) < -0.15D) {
                continue;
            }
            boolean hurt = this.hurtWithCrushingFloor(entity, this.damageSources().mobAttack(this), damage, 4.0F);
            this.applyControlledKnockback(entity, knockback, 0.24D, hurt);
        }
    }

    private void disablePlayerShield(Player player, DamageSource source, float damage, int cooldownTicks,
            double knockback) {
        player.hurt(source, damage);
        player.getCooldowns().addCooldown(Items.SHIELD, cooldownTicks);
        player.stopUsingItem();
        this.level().broadcastEntityEvent(player, (byte) 30);
        this.playSound(SoundEvents.SHIELD_BREAK, 2.0F, 0.70F);
        this.applyControlledKnockback(player, knockback, 0.16D, false);
    }

    private void dealShieldBreakAoEDamage(double radius, float damage, double knockback, double maxVerticalY,
            int shieldDisableTicks) {
        AABB hitBox = this.getBoundingBox().inflate(radius, 2.0D, radius);
        DamageSource source = this.damageSources().mobAttack(this);
        for (LivingEntity entity : this.level().getEntitiesOfClass(LivingEntity.class, hitBox)) {
            if (entity == this || !entity.isAlive()) {
                continue;
            }
            if (entity instanceof Player player && player.isDamageSourceBlocked(source)) {
                this.disablePlayerShield(player, source, damage, shieldDisableTicks, knockback);
            } else {
                boolean hurt = this.hurtWithCrushingFloor(entity, source, damage, 7.0F);
                this.applyControlledKnockback(entity, knockback, maxVerticalY, hurt);
            }
        }
    }

    private void dealShieldBreakerLungeDamage() {
        Vec3 forward = Vec3.directionFromRotation(0.0F, this.yBodyRot).scale(3.6D);
        AABB hitBox = this.getBoundingBox().move(forward).inflate(1.5D, 1.6D, 1.5D);
        DamageSource lungeSource = this.damageSources().mobAttack(this);
        for (LivingEntity entity : this.level().getEntitiesOfClass(LivingEntity.class, hitBox)) {
            if (entity == this || !entity.isAlive()) {
                continue;
            }
            if (entity instanceof Player player && player.isDamageSourceBlocked(lungeSource)) {
                // Blocking lunge_bite breaks the player's shield, AND earns the tired/stunned punish window!
                this.lungeBiteWasBlocked = true;
                this.disablePlayerShield(player, lungeSource, 24.0F, 135, 1.15D);
            } else {
                // Facetanking lunge_bite without a shield deals heavy crushing damage + short Bleeding
                // and does NOT tire the Acrocanthosaurus!
                boolean hurt = this.hurtWithCrushingFloor(entity, lungeSource, 24.0F, 7.0F);
                this.applyControlledKnockback(entity, 1.15D, 0.28D, hurt);
                if (hurt) {
                    int bleedTicks = this.isPhase2() ? 110 : 70;
                    entity.addEffect(new MobEffectInstance(ModEffects.BLEEDING.get(), bleedTicks, 0));
                    if (this.level() instanceof ServerLevel serverLevel) {
                        serverLevel.sendParticles(
                                new BlockParticleOption(ParticleTypes.BLOCK, Blocks.REDSTONE_BLOCK.defaultBlockState()),
                                entity.getX(), entity.getY() + entity.getBbHeight() * 0.55D, entity.getZ(),
                                14, 0.35D, 0.35D, 0.35D, 0.12D);
                    }
                }
            }
        }
    }

    private void dealBodySlamDamage(double radius) {
        AABB hitBox = this.getBoundingBox().inflate(radius, 2.0D, radius);
        DamageSource slamSource = this.damageSources().mobAttack(this);
        for (LivingEntity entity : this.level().getEntitiesOfClass(LivingEntity.class, hitBox)) {
            if (entity == this || !entity.isAlive()) {
                continue;
            }
            double dist = Math.sqrt(this.distanceToSqr(entity));
            double factor = Mth.clamp(1.0D - (dist / (radius + 1.5D)), 0.0D, 1.0D);
            float dmg = (float) (13.0D + 13.0D * factor);
            float minReal = (float) (4.5D + 3.5D * factor);
            double kb = 0.65D + 0.75D * factor;
            if (entity instanceof Player player && player.isDamageSourceBlocked(slamSource)) {
                this.disablePlayerShield(player, slamSource, dmg, 100, kb);
            } else {
                boolean hurt = this.hurtWithCrushingFloor(entity, slamSource, dmg, minReal);
                this.applyControlledKnockback(entity, kb, 0.36D, hurt);
            }
        }
    }

    private void triggerHeadSweepGroundCrack() {
        if (!(this.level() instanceof ServerLevel serverLevel)) {
            return;
        }
        Vec3 forward = Vec3.directionFromRotation(0.0F, this.yBodyRot);
        Vec3 right = new Vec3(-forward.z, 0.0D, forward.x);
        Vec3 start = this.position().add(forward.scale(3.0D)).add(right.scale(-2.0D));
        this.crackGroundLine(serverLevel, start, right, 4.0D, 26, 0.36F);
    }

    private void spawnGroundShockwaveParticles(double radius) {
        if (!(this.level() instanceof ServerLevel serverLevel)) {
            return;
        }
        BlockState ground = serverLevel.getBlockState(this.blockPosition().below());
        if (ground.isAir()) {
            ground = Blocks.COARSE_DIRT.defaultBlockState();
        }
        serverLevel.sendParticles(
                new BlockParticleOption(ParticleTypes.BLOCK, ground),
                this.getX(), this.getY() + 0.2D, this.getZ(),
                40, radius * 0.45D, 0.25D, radius * 0.45D, 0.2D);
    }

    private void dealBleedBiteDamage(boolean applyBleed) {
        Vec3 forward = Vec3.directionFromRotation(0.0F, this.yBodyRot).scale(3.4D);
        AABB hitBox = this.getBoundingBox().move(forward).inflate(1.5D, 1.6D, 1.5D);
        for (LivingEntity entity : this.level().getEntitiesOfClass(LivingEntity.class, hitBox)) {
            if (entity == this || !entity.isAlive()) {
                continue;
            }
            if (applyBleed) {
                entity.invulnerableTime = 0;
            }
            boolean hurt = entity.hurt(this.damageSources().mobAttack(this), applyBleed ? 14.0F : 10.0F);
            this.applyControlledKnockback(entity, applyBleed ? 0.85D : 0.20D, 0.22D, hurt);
            if (hurt && applyBleed) {
                entity.addEffect(new MobEffectInstance(ModEffects.BLEEDING.get(), 120, 0));
                if (this.level() instanceof ServerLevel serverLevel) {
                    serverLevel.sendParticles(
                            new BlockParticleOption(ParticleTypes.BLOCK, Blocks.REDSTONE_BLOCK.defaultBlockState()),
                            entity.getX(), entity.getY() + entity.getBbHeight() * 0.55D, entity.getZ(),
                            18, 0.35D, 0.35D, 0.35D, 0.14D
                    );
                }
            }
        }
    }

    private void triggerFootStompImpact(boolean rightFoot) {
        if (!(this.level() instanceof ServerLevel serverLevel)) {
            return;
        }
        Vec3 forward = Vec3.directionFromRotation(0.0F, this.yBodyRot);
        Vec3 right = new Vec3(-forward.z, 0.0D, forward.x);
        double sideSign = rightFoot ? 1.0D : -1.0D;
        Vec3 stompCenter = this.position().add(forward.scale(1.4D)).add(right.scale(1.1D * sideSign));
        this.sinkGroundCircle(serverLevel, stompCenter, 1.55D, 34);
        this.spawnRisingTerrainRing(serverLevel, stompCenter, 1.8D, 3.8D, 12, 0.52F, 0);
    }

    private void triggerStompGroundImpact() {
        this.triggerFootStompImpact(true);
    }

    private void triggerBiteGroundCrack(double length, int durationTicks, float maxRise) {
        if (!(this.level() instanceof ServerLevel serverLevel)) {
            return;
        }
        Vec3 forward = Vec3.directionFromRotation(0.0F, this.yBodyRot);
        Vec3 start = this.position().add(forward.scale(2.2D));
        this.crackGroundLine(serverLevel, start, forward, length, durationTicks, maxRise);
    }

    private void triggerGroundSlamImpact() {
        if (!(this.level() instanceof ServerLevel serverLevel)) {
            return;
        }
        Vec3 forward = Vec3.directionFromRotation(0.0F, this.yBodyRot);
        Vec3 slamCenter = this.position().add(forward.scale(3.4D));
        this.sinkGroundCircle(serverLevel, slamCenter, 1.85D, 46);
        this.crackGroundLine(serverLevel, slamCenter, forward, 3.5D, 44, 0.52F);
        this.spawnRisingTerrainRing(serverLevel, slamCenter, 2.0D, 4.4D, 18, 0.60F, 1);
    }

    private void sinkGroundCircle(ServerLevel level, Vec3 center, double radius, int durationTicks) {
        int r = Mth.ceil(radius);
        int cx = Mth.floor(center.x);
        int cz = Mth.floor(center.z);
        double rSq = radius * radius;

        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                double distSq = dx * dx + dz * dz;
                if (distSq > rSq) {
                    continue;
                }
                BlockPos groundPos = this.findSurfaceGroundPos(level, cx + dx, cz + dz);
                if (groundPos != null) {
                    this.crackTemporarily(level, groundPos, durationTicks);
                }
            }
        }
    }

    private void crackGroundLine(ServerLevel level, Vec3 start, Vec3 dir, double length,
                                 int durationTicks, float maxRise) {
        Vec3 side = new Vec3(-dir.z, 0.0D, dir.x);
        Set<BlockPos> lifted = new HashSet<>();
        int steps = Mth.ceil(length * 1.4D);

        for (int i = 0; i <= steps; i++) {
            double dist = (i / (double) Math.max(1, steps)) * length;
            Vec3 p = start.add(dir.scale(dist));
            BlockPos centerGround = this.findSurfaceGroundPos(level, Mth.floor(p.x), Mth.floor(p.z));
            if (centerGround != null) {
                this.crackTemporarily(level, centerGround, durationTicks);
            }

            // Raise matching ground blocks slightly tilted outward along both sides of the crack
            for (int s : new int[]{-1, 1}) {
                Vec3 edge = p.add(side.scale(s * 1.25D));
                BlockPos edgeGround = this.findSurfaceGroundPos(level, Mth.floor(edge.x), Mth.floor(edge.z));
                if (edgeGround != null && lifted.add(edgeGround)) {
                    BlockState state = level.getBlockState(edgeGround);
                    if (this.canCrackBlock(level, edgeGround, state)) {
                        float tiltX = (float) (-side.z * s * 16.0D);
                        float tiltZ = (float) (side.x * s * 16.0D);
                        int delay = i / 2;
                        ShockwaveBlockEntity.spawn(level, edgeGround, state, delay, 18, maxRise, tiltX, tiltZ);
                    }
                }
            }
        }
    }

    private void spawnRisingTerrainRing(ServerLevel level, Vec3 center, double innerRadius, double outerRadius,
                                        int samples, float maxRise, int baseDelay) {
        Set<BlockPos> spawned = new HashSet<>();
        for (int i = 0; i < samples; i++) {
            double angle = (Math.PI * 2.0D * i) / samples;
            double cos = Math.cos(angle);
            double sin = Math.sin(angle);
            for (int ring = 0; ring < 2; ring++) {
                double radius = ring == 0 ? innerRadius : outerRadius;
                int bx = Mth.floor(center.x + cos * radius);
                int bz = Mth.floor(center.z + sin * radius);
                BlockPos groundPos = this.findSurfaceGroundPos(level, bx, bz);
                if (groundPos == null || !spawned.add(groundPos)) {
                    continue;
                }
                BlockState state = level.getBlockState(groundPos);
                if (!this.canCrackBlock(level, groundPos, state)) {
                    continue;
                }
                float rise = maxRise * (ring == 0 ? 1.0F : 0.72F);
                int delay = baseDelay + (ring * 2);
                float tiltX = (float) (-sin * (16.0F - ring * 4.0F));
                float tiltZ = (float) (cos * (16.0F - ring * 4.0F));
                ShockwaveBlockEntity.spawn(level, groundPos, state, delay, 20, rise, tiltX, tiltZ);
            }
        }
    }

    private BlockPos findSurfaceGroundPos(ServerLevel level, int x, int z) {
        int baseY = Mth.floor(this.getY()) - 1;
        for (int dy = 1; dy >= -2; dy--) {
            BlockPos pos = new BlockPos(x, baseY + dy, z);
            BlockState state = level.getBlockState(pos);
            BlockState above = level.getBlockState(pos.above());
            if (state.isSolidRender(level, pos) && above.getCollisionShape(level, pos.above()).isEmpty()) {
                return pos;
            }
        }
        return null;
    }

    private boolean canCrackBlock(ServerLevel level, BlockPos pos, BlockState state) {
        if (state.isAir() || state.hasBlockEntity() || !state.getFluidState().isEmpty()) {
            return false;
        }
        if (!state.isSolidRender(level, pos)) {
            return false;
        }
        float destroySpeed = state.getDestroySpeed(level, pos);
        return destroySpeed >= 0.0F && destroySpeed <= 5.0F;
    }

    private BlockState getCrackedReplacement(BlockState original) {
        if (original.is(Blocks.GRASS_BLOCK) || original.is(Blocks.DIRT) || original.is(Blocks.PODZOL) || original.is(Blocks.MYCELIUM)) {
            return Blocks.DIRT_PATH.defaultBlockState();
        }
        if (original.is(Blocks.STONE) || original.is(Blocks.ANDESITE) || original.is(Blocks.DIORITE) || original.is(Blocks.GRANITE)) {
            return Blocks.COBBLESTONE.defaultBlockState();
        }
        if (original.is(Blocks.DEEPSLATE)) {
            return Blocks.COBBLED_DEEPSLATE.defaultBlockState();
        }
        if (original.is(Blocks.SAND)) {
            return Blocks.SANDSTONE.defaultBlockState();
        }
        if (original.is(Blocks.RED_SAND)) {
            return Blocks.RED_SANDSTONE.defaultBlockState();
        }
        return Blocks.COARSE_DIRT.defaultBlockState();
    }

    private void crackTemporarily(ServerLevel level, BlockPos pos, int durationTicks) {
        BlockPos immutable = pos.immutable();
        TemporaryTerrainEdit existing = this.tempTerrainEdits.get(immutable);
        if (existing != null) {
            existing.restoreTick = Math.max(existing.restoreTick, this.tickCount + durationTicks);
            return;
        }
        BlockState state = level.getBlockState(immutable);
        if (!this.canCrackBlock(level, immutable, state)) {
            return;
        }
        BlockState cracked = this.getCrackedReplacement(state);
        if (cracked.equals(state)) {
            level.sendParticles(
                    new BlockParticleOption(ParticleTypes.BLOCK, state),
                    immutable.getX() + 0.5D, immutable.getY() + 1.0D, immutable.getZ() + 0.5D,
                    8, 0.25D, 0.12D, 0.25D, 0.12D);
            return;
        }
        this.tempTerrainEdits.put(immutable, new TemporaryTerrainEdit(state, cracked, this.tickCount + durationTicks));
        level.setBlock(immutable, cracked, 3);
        level.sendParticles(
                new BlockParticleOption(ParticleTypes.BLOCK, state),
                immutable.getX() + 0.5D, immutable.getY() + 1.0D, immutable.getZ() + 0.5D,
                6, 0.25D, 0.15D, 0.25D, 0.12D);
    }

    private void tickTemporaryTerrain() {
        if (this.tempTerrainEdits.isEmpty() || !(this.level() instanceof ServerLevel serverLevel)) {
            return;
        }
        Iterator<Map.Entry<BlockPos, TemporaryTerrainEdit>> it = this.tempTerrainEdits.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<BlockPos, TemporaryTerrainEdit> entry = it.next();
            if (this.tickCount >= entry.getValue().restoreTick) {
                BlockPos pos = entry.getKey();
                TemporaryTerrainEdit edit = entry.getValue();
                if (serverLevel.getBlockState(pos).equals(edit.cracked)) {
                    serverLevel.setBlock(pos, edit.original, 3);
                    serverLevel.sendParticles(
                            new BlockParticleOption(ParticleTypes.BLOCK, edit.original),
                            pos.getX() + 0.5D, pos.getY() + 1.0D, pos.getZ() + 0.5D,
                            4, 0.2D, 0.1D, 0.2D, 0.06D);
                }
                it.remove();
            }
        }
    }

    private void restoreAllTemporaryTerrain() {
        if (this.tempTerrainEdits.isEmpty() || !(this.level() instanceof ServerLevel serverLevel)) {
            this.tempTerrainEdits.clear();
            return;
        }
        for (Map.Entry<BlockPos, TemporaryTerrainEdit> entry : this.tempTerrainEdits.entrySet()) {
            BlockPos pos = entry.getKey();
            TemporaryTerrainEdit edit = entry.getValue();
            if (serverLevel.getBlockState(pos).equals(edit.cracked)) {
                serverLevel.setBlock(pos, edit.original, 3);
            }
        }
        this.tempTerrainEdits.clear();
    }

    @Override
    public void remove(RemovalReason reason) {
        if (!this.level().isClientSide) {
            this.restoreAllTemporaryTerrain();
        }
        super.remove(reason);
    }

    private static final class TemporaryTerrainEdit {
        final BlockState original;
        final BlockState cracked;
        int restoreTick;

        TemporaryTerrainEdit(BlockState original, BlockState cracked, int restoreTick) {
            this.original = original;
            this.cracked = cracked;
            this.restoreTick = restoreTick;
        }
    }

    private void throwBoulderAtTarget() {
        LivingEntity target = this.getTarget();
        if (target == null) {
            return;
        }
        BoulderProjectileEntity boulder = new BoulderProjectileEntity(this.level(), this);
        Vec3 forward = Vec3.directionFromRotation(0.0F, this.yBodyRot);
        Vec3 mouthPos = this.position().add(forward.scale(4.6D)).add(0.0D, 4.0D, 0.0D);
        boulder.setPos(mouthPos);
        double dx = target.getX() - mouthPos.x;
        double dz = target.getZ() - mouthPos.z;
        double horizDist = Math.sqrt(dx * dx + dz * dz);
        double dy = (target.getY() + target.getBbHeight() * 0.5D) - mouthPos.y + horizDist * 0.11D;
        boulder.shoot(dx, dy, dz, 1.5F, 1.0F);
        this.level().addFreshEntity(boulder);
        this.playSound(SoundEvents.SNOW_GOLEM_SHOOT, 2.0F, 0.45F);
    }

    @Override
    protected void tickDeath() {
        this.deathTime++;
        if (this.deathTime >= 57 && !this.level().isClientSide() && !this.isRemoved()) {
            this.level().broadcastEntityEvent(this, (byte) 60);
            this.remove(RemovalReason.KILLED);
        }
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        this.playSound(ModSounds.ACRO_STEP.get(), 1.8F, 0.96F);
        if (!this.level().isClientSide && !this.isSleeping() && !this.introActive) {
            float stepShake = this.isAggressive() ? (this.isPhase2() ? 0.56F : 0.48F) : 0.30F;
            this.triggerCameraShake(24.0D, stepShake, 6);
        }
    }

    private void triggerCameraShake(double maxRadius, float intensity, int durationTicks) {
        if (this.level() instanceof ServerLevel serverLevel) {
            ModNetwork.sendCameraShake(serverLevel, this.position(), maxRadius, intensity, durationTicks);
        }
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return this.isSleeping() ? null : ModSounds.ACRO_AMBIENT.get();
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return ModSounds.ACRO_HURT.get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return ModSounds.ACRO_DEATH.get();
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "locomotion", 4, this::locomotionPredicate));
        controllers.add(new AnimationController<>(this, "actions", 2, this::actionPredicate));
    }

    private PlayState locomotionPredicate(AnimationState<AcrocanthosaurusEntity> state) {
        state.getController().setAnimationSpeed(1.0D);
        if (this.isDeadOrDying()) {
            return state.setAndContinue(ANIM_DEATH);
        }
        if (this.isSleeping()) {
            return state.setAndContinue(ANIM_IDLE_SLEEP);
        }
        String action = this.getCurrentAction();
        if ("charge".equals(action)) {
            state.getController().setAnimationSpeed(1.15D);
            return state.setAndContinue(ANIM_CHARGE);
        }
        if ("combo_rush".equals(action) || "wild_hunt_rush".equals(action)) {
            state.getController().setAnimationSpeed(this.isPhase2() ? 1.20D : 1.00D);
            return state.setAndContinue(ANIM_RUN);
        }
        if ("grab_drag".equals(action)) {
            return state.setAndContinue(ANIM_GRAB_DRAG);
        }
        if (!action.isEmpty()) {
            return PlayState.STOP;
        }
        if (this.isShielding()) {
            return state.setAndContinue(ANIM_SHIELD_WALK);
        }
        double dx = this.getX() - this.xo;
        double dz = this.getZ() - this.zo;
        double moveSq = dx * dx + dz * dz;
        if (this.clientMoveGraceTicks > 0 || state.isMoving()) {
            boolean running = this.isAggressive() || moveSq > 0.012D;
            if (running) {
                state.getController().setAnimationSpeed(this.isPhase2() ? 1.20D : 0.90D);
                return state.setAndContinue(ANIM_RUN);
            }
            return state.setAndContinue(ANIM_WALK);
        }
        float bodyTurnRate = Mth.wrapDegrees(this.yBodyRot - this.yBodyRotO);
        if (bodyTurnRate > 2.2F) {
            return state.setAndContinue(ANIM_TURN_RIGHT);
        }
        if (bodyTurnRate < -2.2F) {
            return state.setAndContinue(ANIM_TURN_LEFT);
        }
        return state.setAndContinue(ANIM_IDLE_COMBAT);
    }

    private PlayState actionPredicate(AnimationState<AcrocanthosaurusEntity> state) {
        if (this.isDeadOrDying()) {
            this.lastClientAction = "";
            return PlayState.STOP;
        }
        String action = this.getCurrentAction();
        if (action.isEmpty() || "charge".equals(action) || "combo_rush".equals(action)
                || "wild_hunt_rush".equals(action) || "grab_drag".equals(action)) {
            if (!this.lastClientAction.isEmpty()) {
                this.lastClientAction = "";
                state.getController().forceAnimationReset();
            }
            return PlayState.STOP;
        }
        if (!action.equals(this.lastClientAction)) {
            this.lastClientAction = action;
            state.getController().forceAnimationReset();
        }
        RawAnimation anim = ACTION_ANIMS.computeIfAbsent(action, key -> RawAnimation.begin().thenPlay(key));
        return state.setAndContinue(anim);
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.cache;
    }

    /**
     * AI goal driving Acrocanthosaurus chase distance and Phase 1 / Phase 2 attack
     * selection.
     */
    private static class AcroCombatGoal extends Goal {
        private final AcrocanthosaurusEntity boss;
        private int repathTicks = 0;
        private double lastTargetX = 0.0D;
        private double lastTargetZ = 0.0D;

        AcroCombatGoal(AcrocanthosaurusEntity boss) {
            this.boss = boss;
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            LivingEntity target = this.boss.getTarget();
            return !this.boss.isSleeping() && target != null && target.isAlive();
        }

        @Override
        public void start() {
            this.boss.setAggressive(true);
            this.boss.scaleHealthForNearbyPlayers();
            this.repathTicks = 0;
        }

        @Override
        public void stop() {
            this.boss.setAggressive(false);
            this.boss.exitShieldMode(false);
            this.boss.getNavigation().stop();
            this.repathTicks = 0;
        }

        private void triggerMeleeAction(String action, int durationTicks) {
            this.boss.lastMeleeAction = action;
            this.boss.startAction(action, durationTicks);
        }

        @Override
        public void tick() {
            LivingEntity target = this.boss.getTarget();
            if (target == null) {
                return;
            }
            if (!this.boss.getCurrentAction().isEmpty()) {
                return;
            }

            this.boss.getLookControl().setLookAt(target, 20.0F, 30.0F);
            double distSq = this.boss.distanceToSqr(target);

            // ARK Shield Stance: advance steadily through arrows, then punish immediately at melee range
            if (this.boss.isShielding()) {
                if (distSq <= this.boss.getEffectiveReachSq(target, 5.2D)) {
                    this.boss.exitShieldMode(false);
                    this.boss.getNavigation().stop();
                    this.boss.attackCooldown = this.boss.isPhase2() ? 22 : 28;
                    if (this.boss.getRandom().nextInt(100) < 60) {
                        this.triggerMeleeAction("head_sweep", 25);
                    } else {
                        this.triggerMeleeAction("bite", 20);
                    }
                    return;
                }
                double shieldSpeed = 0.95D;
                if (this.canSteerDirectly(target)) {
                    if (!this.boss.getNavigation().isDone()) {
                        this.boss.getNavigation().stop();
                    }
                    this.boss.getMoveControl().setWantedPosition(target.getX(), target.getY(), target.getZ(), shieldSpeed);
                    this.repathTicks = 4;
                    return;
                }
                if (--this.repathTicks <= 0 || this.boss.getNavigation().isDone()) {
                    this.repathTicks = 10;
                    this.boss.getNavigation().moveTo(target, shieldSpeed);
                }
                return;
            }

            // Phase 2 Combo P2-3 (Wild Hunt: boulder -> ally-clearing rush -> lunge_bite -> recover_tired)
            if (this.boss.isPhase2() && distSq > 100.0D && distSq < 900.0D && this.boss.boulderCooldown <= 0) {
                this.boss.getNavigation().stop();
                if (this.boss.comboCooldown <= 0 && this.boss.lastPhase2Combo != COMBO_P2_WILD_HUNT) {
                    this.boss.lastPhase2Combo = COMBO_P2_WILD_HUNT;
                    this.boss.startCombo(COMBO_P2_WILD_HUNT, target);
                } else {
                    this.boss.boulderCooldown = 140;
                    this.boss.attackCooldown = 30;
                    this.boss.startAction("boulder_throw", 45);
                }
                return;
            }

            // Phase 2 Combo P2-1 (Seismic Crush: ground-lifting charge -> 2s stun impact -> ground_slam_stuck)
            if (this.boss.isPhase2() && distSq > 49.0D && distSq < 289.0D && this.boss.chargeCooldown <= 0) {
                this.boss.getNavigation().stop();
                if (this.boss.comboCooldown <= 0 && this.boss.lastPhase2Combo != COMBO_P2_SEISMIC) {
                    this.boss.lastPhase2Combo = COMBO_P2_SEISMIC;
                    this.boss.startCombo(COMBO_P2_SEISMIC, target);
                } else {
                    this.boss.chargeCooldown = 180;
                    this.boss.attackCooldown = 35;
                    double dx = target.getX() - this.boss.getX();
                    double dz = target.getZ() - this.boss.getZ();
                    this.boss.chargeYaw = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0F;
                    this.boss.startAction("charge", 34);
                }
                return;
            }

            // Inside melee reach (edge-to-edge so it fights both players and giant bosses cleanly)
            if (distSq <= this.boss.getEffectiveReachSq(target, 5.1D)) {
                this.boss.getNavigation().stop();
                double dx = target.getX() - this.boss.getX();
                double dz = target.getZ() - this.boss.getZ();
                float desiredYaw = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0F;
                float nextYaw = Mth.approachDegrees(this.boss.yBodyRot, desiredYaw, 2.8F);
                this.boss.yBodyRot = nextYaw;
                this.boss.setYRot(nextYaw);

                if (this.boss.attackCooldown <= 0) {
                    this.boss.attackCooldown = this.boss.isPhase2() ? 18 : 20;
                    boolean inFront = this.boss.isTargetInFront(target, 0.60D);
                    boolean underFeet = distSq < 4.5D;
                    int roll = this.boss.getRandom().nextInt(100);
                    String prev = this.boss.lastMeleeAction;
                    String tailAction = this.boss.pickTailWhipAction(target);
                    boolean prevTail = prev.startsWith("tail_whip");

                    // Intercalated Souls-like combos (Phase 1 vs Phase 2 evolved combos)
                    double hpRatio = this.boss.getHealth() / Math.max(1.0F, this.boss.getMaxHealth());
                    int comboChance = hpRatio <= 0.75D ? 45 : 28;
                    if (this.boss.comboCooldown <= 0) {
                        if (this.boss.isPhase2()) {
                            if (inFront && roll < 50 && this.boss.lastPhase2Combo != COMBO_P2_FRENZY) {
                                this.boss.lastPhase2Combo = COMBO_P2_FRENZY;
                                this.boss.startCombo(COMBO_P2_FRENZY, target);
                                return;
                            }
                            if (!inFront && roll < 55) {
                                this.boss.startCombo(COMBO_BACK_PUNISH, target);
                                return;
                            }
                        } else {
                            if (!inFront && roll < comboChance + 25) {
                                this.boss.startCombo(COMBO_BACK_PUNISH, target);
                                return;
                            }
                            if (inFront && roll < comboChance) {
                                if (ENABLE_COMBO_3) {
                                    int chosen = (this.boss.lastFrontCombo == COMBO_RAM_DRAG)
                                            ? COMBO_DEAD_WEIGHT
                                            : COMBO_RAM_DRAG;
                                    this.boss.lastFrontCombo = chosen;
                                    this.boss.startCombo(chosen, target);
                                } else {
                                    this.boss.startCombo(COMBO_DEAD_WEIGHT, target);
                                }
                                return;
                            }
                        }
                    }

                    if (!inFront) {
                        if (roll < 72 && !prevTail) {
                            this.triggerMeleeAction(tailAction, 25);
                        } else if (roll < 88 && !"head_sweep".equals(prev)) {
                            this.triggerMeleeAction("head_sweep", 25);
                        } else if (this.boss.isPhase2()) {
                            this.triggerMeleeAction("quad_stomp", 52);
                        } else {
                            this.triggerMeleeAction("stomp", 24);
                        }
                    } else if (underFeet) {
                        if (roll < 42 && !"stomp".equals(prev) && !"quad_stomp".equals(prev)) {
                            if (this.boss.isPhase2()) {
                                this.triggerMeleeAction("quad_stomp", 52);
                            } else {
                                this.triggerMeleeAction("stomp", 24);
                            }
                        } else if (roll < 66 && !prevTail) {
                            this.triggerMeleeAction(tailAction, 25);
                        } else if (roll < 82 && !"head_sweep".equals(prev)) {
                            this.triggerMeleeAction("head_sweep", 25);
                        } else if (this.boss.isPhase2()) {
                            this.triggerMeleeAction("bleed_bite", 29);
                        } else {
                            this.triggerMeleeAction("bite", 20);
                        }
                    } else if (this.boss.isPhase2()) {
                        if (roll < 26 && !"frenzy_bite".equals(prev)) {
                            this.triggerMeleeAction("frenzy_bite", 30);
                        } else if (roll < 48 && !"quad_stomp".equals(prev)) {
                            this.triggerMeleeAction("quad_stomp", 52);
                        } else if (roll < 68 && !"ground_slam_stuck".equals(prev)) {
                            this.triggerMeleeAction("ground_slam_stuck", 64);
                        } else if (roll < 84 && !"bleed_bite".equals(prev)) {
                            this.triggerMeleeAction("bleed_bite", 29);
                        } else if (!"head_sweep".equals(prev)) {
                            this.triggerMeleeAction("head_sweep", 25);
                        } else {
                            this.triggerMeleeAction(tailAction, 25);
                        }
                    } else {
                        if (roll < 34 && !"bite".equals(prev)) {
                            this.triggerMeleeAction("bite", 20);
                        } else if (roll < 62 && !"head_sweep".equals(prev)) {
                            this.triggerMeleeAction("head_sweep", 25);
                        } else if (roll < 84 && !"stomp".equals(prev)) {
                            this.triggerMeleeAction("stomp", 24);
                        } else if (!prevTail) {
                            this.triggerMeleeAction(tailAction, 25);
                        } else {
                            this.triggerMeleeAction("head_sweep", 25);
                        }
                    }
                }
                return;
            }

            double chaseSpeed = this.boss.isPhase2() ? 1.32D : 1.08D;

            // Direct steering on open ground avoids vanilla A* 90-degree staircase snapping
            if (this.canSteerDirectly(target)) {
                if (!this.boss.getNavigation().isDone()) {
                    this.boss.getNavigation().stop();
                }
                this.boss.getMoveControl().setWantedPosition(target.getX(), target.getY(), target.getZ(), chaseSpeed);
                this.repathTicks = 4;
                return;
            }

            double movedDx = target.getX() - this.lastTargetX;
            double movedDz = target.getZ() - this.lastTargetZ;
            boolean targetMovedEnough = (movedDx * movedDx + movedDz * movedDz) > 6.25D;

            if (--this.repathTicks <= 0 || targetMovedEnough || this.boss.getNavigation().isDone()) {
                this.repathTicks = 12;
                this.lastTargetX = target.getX();
                this.lastTargetZ = target.getZ();
                this.boss.getNavigation().moveTo(target, chaseSpeed);
            }
        }

        private boolean canSteerDirectly(LivingEntity target) {
            if (this.boss.horizontalCollision || !this.boss.hasLineOfSight(target)) {
                return false;
            }
            if (Math.abs(target.getY() - this.boss.getY()) > 2.5D) {
                return false;
            }

            double dx = target.getX() - this.boss.getX();
            double dz = target.getZ() - this.boss.getZ();
            double dist = Math.sqrt(dx * dx + dz * dz);
            if (dist < 1.0E-3D) {
                return true;
            }
            double nx = dx / dist;
            double nz = dz / dist;
            Level level = this.boss.level();
            int baseY = Mth.floor(this.boss.getY());

            // Probe 1.8, 3.2, and 4.6 blocks ahead (up to target distance) for walls, pits, or fluids
            double[] probes = {1.8D, 3.2D, 4.6D};
            for (double step : probes) {
                if (step >= dist) {
                    break;
                }
                int px = Mth.floor(this.boss.getX() + nx * step);
                int pz = Mth.floor(this.boss.getZ() + nz * step);
                BlockPos feetPos = new BlockPos(px, baseY, pz);
                BlockPos headPos = feetPos.above(2);
                BlockPos midPos = feetPos.above();

                if (!level.getFluidState(feetPos).isEmpty() || !level.getFluidState(feetPos.below()).isEmpty()) {
                    return false;
                }
                if (!level.getBlockState(midPos).getCollisionShape(level, midPos).isEmpty()
                        || !level.getBlockState(headPos).getCollisionShape(level, headPos).isEmpty()) {
                    return false;
                }
                // Ensure there is solid ground within 2 blocks below (no cliff/pit)
                boolean hasFloor = !level.getBlockState(feetPos.below()).getCollisionShape(level, feetPos.below()).isEmpty()
                        || !level.getBlockState(feetPos.below(2)).getCollisionShape(level, feetPos.below(2)).isEmpty();
                if (!hasFloor) {
                    return false;
                }
            }
            return true;
        }
    }

    /**
     * Custom MoveControl that caps turning speed to 9 deg/tick instead of vanilla's 90 deg/tick,
     * giving the giant Acrocanthosaurus smooth, weighty turns even when following A* paths.
     */
    private static class AcroMoveControl extends MoveControl {
        private static final float MAX_TURN_PER_TICK = 9.0F;

        AcroMoveControl(Mob mob) {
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

            float targetYaw = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0F;
            float angleDiff = Math.abs(Mth.wrapDegrees(targetYaw - this.mob.getYRot()));
            this.mob.setYRot(this.rotlerp(this.mob.getYRot(), targetYaw, MAX_TURN_PER_TICK));

            float baseSpeed = (float) (this.speedModifier * this.mob.getAttributeValue(Attributes.MOVEMENT_SPEED));
            if (angleDiff > 65.0F) {
                baseSpeed *= 0.65F;
            }
            this.mob.setSpeed(baseSpeed);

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
