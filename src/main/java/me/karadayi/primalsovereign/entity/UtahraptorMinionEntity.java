package me.karadayi.primalsovereign.entity;

import me.karadayi.primalsovereign.network.ModNetwork;
import me.karadayi.primalsovereign.registry.ModSounds;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Player-height pack Utahraptor minion summoned by {@link CyclopsUtahraptorEntity} in Phase 2.
 * Supports coordinated limb latching ({@code RIGHT_ARM}, {@code LEFT_ARM}, {@code LEG})
 * using the looping {@code latch_hold} animation with fair solo break-free counterplay.
 */
public class UtahraptorMinionEntity extends Monster {
    public enum LatchSlot {
        RIGHT_ARM(1),
        LEFT_ARM(2),
        LEG(4);

        public final int bit;

        LatchSlot(int bit) {
            this.bit = bit;
        }
    }

    public enum PackOrder {
        FREE,
        ORBIT,
        HARASS,
        LATCH_HOLD,
        CINEMATIC
    }

    private static final int MAX_LATCH_TICKS = 76;
    private static final int LATCH_COOLDOWN_TICKS = 70;
    private static final float LATCH_BREAK_DAMAGE = 9.0F;

    private static final Map<UUID, Integer> PLAYER_LATCH_MASKS = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> PLAYER_SHIELD_DEFLECT_UNTIL = new ConcurrentHashMap<>();

    private static final EntityDataAccessor<String> DATA_ACTION = SynchedEntityData
            .defineId(UtahraptorMinionEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Integer> DATA_ACTION_SEQ = SynchedEntityData
            .defineId(UtahraptorMinionEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_SPRINTING = SynchedEntityData
            .defineId(UtahraptorMinionEntity.class, EntityDataSerializers.BOOLEAN);

    private UUID ownerBossUuid = null;
    private PackOrder packOrder = PackOrder.FREE;
    private int packOrderTicks = 0;
    private LatchSlot preferredOrderSlot = null;
    private int orbitDir = 1;
    private double formationAngle = 0.0D;
    private double formationRadius = 8.0D;
    private boolean hasFormationSlot = false;
    private boolean orbitFarCatchup = false;
    private int navRepathCooldown = 0;
    private boolean cinematicPerched = false;
    private Vec3 cinematicPerchPos = Vec3.ZERO;
    private Vec3 cinematicWalkTarget = null;
    private int cinematicHoldTicks = 0;
    private int cinematicTotalTicks = 0;
    private int harassStage = 0; // 0 = approach, 1 = attacking, 2 = backstepping
    private int harassStageTicks = 0;
    private int harassActionDuration = 0;
    private int harassHitTick = 0;
    private boolean harassHitDone = false;
    private String lastHarassAnim = "";
    private String currentHarassAnim = "";
    private int defenseCooldown = 0;
    private int hitsWithoutDefense = 0;
    private UUID latchedTargetUuid = null;
    private LatchSlot latchSlot = null;
    private int latchTicks = 0;
    private int latchCooldown = 30;
    private float latchDamageTaken = 0.0F;
    private int latchHitsTaken = 0;

    private double clientHorizSpeed = 0.0D;
    private int clientMoveGraceTicks = 0;

    public UtahraptorMinionEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        this.xpReward = 20;
        this.setMaxUpStep(1.1F);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 55.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.36D)
                .add(Attributes.ATTACK_DAMAGE, 9.0D)
                .add(Attributes.FOLLOW_RANGE, 40.0D)
                .add(Attributes.ARMOR, 5.0D)
                .add(Attributes.ARMOR_TOUGHNESS, 2.0D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.25D);
    }

    public static int getLatchedMask(UUID playerUuid) {
        return playerUuid == null ? 0 : PLAYER_LATCH_MASKS.getOrDefault(playerUuid, 0);
    }

    public static void clearPlayerState(UUID playerUuid) {
        if (playerUuid != null) {
            PLAYER_LATCH_MASKS.remove(playerUuid);
            PLAYER_SHIELD_DEFLECT_UNTIL.remove(playerUuid);
        }
    }

    public static boolean hasRightArmLatch(UUID playerUuid) {
        return (getLatchedMask(playerUuid) & LatchSlot.RIGHT_ARM.bit) != 0;
    }

    public static boolean hasLeftArmLatch(UUID playerUuid) {
        return (getLatchedMask(playerUuid) & LatchSlot.LEFT_ARM.bit) != 0;
    }

    public static boolean hasLegLatch(UUID playerUuid) {
        return (getLatchedMask(playerUuid) & LatchSlot.LEG.bit) != 0;
    }

    public static LatchSlot pickFreeSlot(UUID playerUuid) {
        int mask = getLatchedMask(playerUuid);
        for (LatchSlot slot : LatchSlot.values()) {
            if ((mask & slot.bit) == 0) {
                return slot;
            }
        }
        return null;
    }

    private static LatchSlot pickFreeNonSwordSlot(UUID playerUuid) {
        int mask = getLatchedMask(playerUuid);
        LatchSlot[] order = {LatchSlot.LEFT_ARM, LatchSlot.LEG, LatchSlot.RIGHT_ARM};
        for (LatchSlot slot : order) {
            if ((mask & slot.bit) == 0) {
                return slot;
            }
        }
        return null;
    }

    private boolean isPlayerBlockingFacingMe(Player player) {
        if (!player.isBlocking()) {
            return false;
        }
        Vec3 look = player.getViewVector(1.0F);
        Vec3 lookFlat = new Vec3(look.x, 0.0D, look.z);
        Vec3 toMe = this.position().subtract(player.position());
        Vec3 toMeFlat = new Vec3(toMe.x, 0.0D, toMe.z);
        if (lookFlat.lengthSqr() < 1.0E-4D || toMeFlat.lengthSqr() < 1.0E-4D) {
            return false;
        }
        return lookFlat.normalize().dot(toMeFlat.normalize()) > 0.15D;
    }

    private int countOtherIncomingGrabbers(Player player) {
        return this.level().getEntitiesOfClass(
                UtahraptorMinionEntity.class,
                player.getBoundingBox().inflate(16.0D, 6.0D, 16.0D),
                m -> m != this && m.isAlive() && !m.isLatching() && m.packOrder == PackOrder.LATCH_HOLD
        ).size();
    }

    private void triggerShieldRebound(Player player, boolean multiGrabWave) {
        this.latchCooldown = LATCH_COOLDOWN_TICKS + 20;
        this.preferredOrderSlot = null;
        this.packOrder = PackOrder.HARASS;
        this.packOrderTicks = 45;
        this.harassStage = 2;
        this.harassStageTicks = 0;
        this.getNavigation().stop();
        this.setSprintingAnim(false);
        this.playAction("backstep");

        Vec3 away = this.position().subtract(player.position());
        Vec3 flat = new Vec3(away.x, 0.0D, away.z);
        if (flat.lengthSqr() < 1.0E-4D) {
            Vec3 look = player.getViewVector(1.0F);
            flat = new Vec3(look.x, 0.0D, look.z);
        }
        if (flat.lengthSqr() > 1.0E-4D) {
            flat = flat.normalize();
            this.setDeltaMovement(flat.x * 0.70D, 0.32D, flat.z * 0.70D);
            this.hasImpulse = true;
        }

        this.playSound(SoundEvents.SHIELD_BLOCK, 1.25F, 1.05F);
        this.playSound(ModSounds.CYCLOPS_HURT.get(), 0.60F, 1.42F);
        if (this.level() instanceof ServerLevel sl) {
            double midX = (player.getX() + this.getX()) * 0.5D;
            double midZ = (player.getZ() + this.getZ()) * 0.5D;
            sl.sendParticles(ParticleTypes.CRIT, midX, player.getY() + 1.05D, midZ, 10, 0.25D, 0.2D, 0.25D, 0.14D);
        }
        if (!player.getUseItem().isEmpty()) {
            player.getUseItem().hurtAndBreak(1, player, p -> p.broadcastBreakEvent(p.getUsedItemHand()));
        }

        PLAYER_SHIELD_DEFLECT_UNTIL.put(player.getUUID(), this.level().getGameTime() + 45L);
        if (multiGrabWave) {
            player.stopUsingItem();
            player.getCooldowns().addCooldown(Items.SHIELD, 20);
        }
    }

    public boolean isLatching() {
        return this.latchedTargetUuid != null && this.latchSlot != null;
    }

    public LatchSlot getLatchSlot() {
        return this.latchSlot;
    }

    public boolean tryStartLatch(LivingEntity target, LatchSlot preferredSlot) {
        if (!(target instanceof Player player) || !player.isAlive() || player.isCreative() || player.isSpectator()) {
            return false;
        }
        if (this.isLatching() || this.latchCooldown > 0 || this.isDeadOrDying()) {
            return false;
        }
        long now = this.level().getGameTime();
        long deflectUntil = PLAYER_SHIELD_DEFLECT_UNTIL.getOrDefault(player.getUUID(), 0L);
        if (this.isPlayerBlockingFacingMe(player) && now >= deflectUntil) {
            boolean multiWave = this.countOtherIncomingGrabbers(player) >= 1;
            this.triggerShieldRebound(player, multiWave);
            return false;
        }
        int mask = getLatchedMask(player.getUUID());
        LatchSlot slot;
        if (now < deflectUntil) {
            // Keep sword arm free after deflecting one raptor in a 2/3-raptor grab wave
            slot = pickFreeNonSwordSlot(player.getUUID());
        } else {
            slot = (preferredSlot != null && (mask & preferredSlot.bit) == 0)
                    ? preferredSlot
                    : pickFreeSlot(player.getUUID());
        }
        if (slot == null) {
            return false;
        }
        this.latchedTargetUuid = player.getUUID();
        this.latchSlot = slot;
        this.latchTicks = 0;
        this.latchDamageTaken = 0.0F;
        this.latchHitsTaken = 0;
        this.getNavigation().stop();
        this.playAction("latch_hold");
        this.playSound(ModSounds.CYCLOPS_BITE.get(), 1.0F, 1.28F);

        int newMask = mask | slot.bit;
        PLAYER_LATCH_MASKS.put(player.getUUID(), newMask);
        if (this.level() instanceof ServerLevel sl) {
            ModNetwork.sendMinionLatchMask(sl, this.position(), player.getId(), newMask);
        }
        return true;
    }

    public void releaseLatch(boolean knockBack) {
        if (this.latchedTargetUuid == null || this.latchSlot == null) {
            return;
        }
        UUID uuid = this.latchedTargetUuid;
        LatchSlot released = this.latchSlot;
        this.latchedTargetUuid = null;
        this.latchSlot = null;
        this.latchTicks = 0;
        this.latchCooldown = LATCH_COOLDOWN_TICKS;
        this.latchDamageTaken = 0.0F;
        this.latchHitsTaken = 0;
        this.clearAction();

        int prevMask = getLatchedMask(uuid);
        int newMask = prevMask & ~released.bit;
        if (newMask == 0) {
            PLAYER_LATCH_MASKS.remove(uuid);
        } else {
            PLAYER_LATCH_MASKS.put(uuid, newMask);
        }

        if (this.level() instanceof ServerLevel sl) {
            Player player = sl.getPlayerByUUID(uuid);
            if (player != null) {
                ModNetwork.sendMinionLatchMask(sl, this.position(), player.getId(), newMask);
                if (knockBack) {
                    Vec3 away = this.position().subtract(player.position());
                    Vec3 flat = new Vec3(away.x, 0.0D, away.z);
                    if (flat.lengthSqr() > 1.0E-4D) {
                        flat = flat.normalize();
                        this.setDeltaMovement(flat.x * 0.45D, 0.25D, flat.z * 0.45D);
                        this.hasImpulse = true;
                    }
                }
            }
        }
    }

    private void tickLatch() {
        if (!(this.level() instanceof ServerLevel sl)) {
            return;
        }
        Player target = sl.getPlayerByUUID(this.latchedTargetUuid);
        if (target == null || !target.isAlive() || target.isSpectator() || this.isDeadOrDying()) {
            this.releaseLatch(false);
            return;
        }

        this.latchTicks++;
        this.getNavigation().stop();
        this.setDeltaMovement(Vec3.ZERO);

        // Compute anchor relative to player's body yaw
        float yawRad = target.yBodyRot * Mth.DEG_TO_RAD;
        Vec3 fwd = new Vec3(-Mth.sin(yawRad), 0.0D, Mth.cos(yawRad));
        Vec3 right = new Vec3(-fwd.z, 0.0D, fwd.x);
        Vec3 anchor = switch (this.latchSlot) {
            case RIGHT_ARM -> target.position().add(right.scale(1.12D)).add(fwd.scale(0.45D));
            case LEFT_ARM -> target.position().add(right.scale(-1.12D)).add(fwd.scale(0.45D));
            case LEG -> target.position().add(right.scale(0.55D)).add(fwd.scale(0.95D));
        };

        this.setPos(anchor.x, target.getY(), anchor.z);
        double dx = target.getX() - this.getX();
        double dz = target.getZ() - this.getZ();
        float faceYaw = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0F;
        this.setYRot(faceYaw);
        this.yRotO = faceYaw;
        this.yBodyRot = faceYaw;
        this.yBodyRotO = faceYaw;
        this.yHeadRot = faceYaw;
        this.yHeadRotO = faceYaw;

        // Progressive movement penalty matching the exact limb-grab design
        int mask = getLatchedMask(target.getUUID());
        boolean hasLeg = (mask & LatchSlot.LEG.bit) != 0;
        boolean allThree = (mask & 7) == 7;
        int armCount = ((mask & LatchSlot.RIGHT_ARM.bit) != 0 ? 1 : 0)
                + ((mask & LatchSlot.LEFT_ARM.bit) != 0 ? 1 : 0);
        if (hasLeg || allThree) {
            target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 8, 5, false, false, false));
        } else if (armCount >= 2) {
            target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 8, 3, false, false, false));
        } else if (armCount == 1) {
            target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 8, 1, false, false, false));
        }

        // Periodic tugging bites & micro-shake
        if (this.latchTicks == 22 || this.latchTicks == 48 || this.latchTicks == 72) {
            target.hurt(this.damageSources().mobAttack(this), 1.5F);
            this.playSound(ModSounds.CYCLOPS_BITE.get(), 0.9F, 1.32F);
            ModNetwork.sendCameraShake(sl, target.position(), 12.0D, 0.35F, 6);
        }

        if (this.latchTicks >= MAX_LATCH_TICKS) {
            this.releaseLatch(true);
        }
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(DATA_ACTION, "");
        this.entityData.define(DATA_ACTION_SEQ, 0);
        this.entityData.define(DATA_SPRINTING, false);
    }

    public void startCinematicPerch(Vec3 perchPos, LivingEntity target, int holdTicks, int totalTicks, Vec3 jumpTarget) {
        this.packOrder = PackOrder.CINEMATIC;
        this.packOrderTicks = totalTicks;
        this.cinematicPerched = true;
        this.cinematicPerchPos = perchPos;
        this.cinematicHoldTicks = holdTicks;
        this.cinematicTotalTicks = totalTicks;
        this.cinematicWalkTarget = jumpTarget;
        this.setTarget(target);
        this.setNoGravity(true);
        this.getNavigation().stop();
        this.setDeltaMovement(Vec3.ZERO);
        this.setPos(perchPos.x, perchPos.y, perchPos.z);
        if (target != null) {
            float faceYaw = (float) (Mth.atan2(target.getZ() - perchPos.z, target.getX() - perchPos.x) * Mth.RAD_TO_DEG) - 90.0F;
            this.setYRot(faceYaw);
            this.yRotO = faceYaw;
            this.yBodyRot = faceYaw;
            this.yBodyRotO = faceYaw;
            this.yHeadRot = faceYaw;
            this.yHeadRotO = faceYaw;
        }
    }

    public void startCinematicWalk(Vec3 walkTarget, LivingEntity target, int delayTicks, int totalTicks) {
        this.packOrder = PackOrder.CINEMATIC;
        this.packOrderTicks = totalTicks;
        this.cinematicPerched = false;
        this.cinematicHoldTicks = delayTicks;
        this.cinematicTotalTicks = totalTicks;
        this.cinematicWalkTarget = walkTarget;
        this.setTarget(target);
        this.setNoGravity(false);
    }

    private void tickCinematic() {
        LivingEntity target = this.getTarget();
        this.cinematicTotalTicks--;
        if (this.cinematicPerched) {
            if (this.cinematicHoldTicks > 0) {
                this.cinematicHoldTicks--;
                this.setNoGravity(true);
                this.getNavigation().stop();
                this.setDeltaMovement(Vec3.ZERO);
                this.setPos(this.cinematicPerchPos.x, this.cinematicPerchPos.y, this.cinematicPerchPos.z);
                if (target != null) {
                    float faceYaw = (float) (Mth.atan2(target.getZ() - this.getZ(), target.getX() - this.getX()) * Mth.RAD_TO_DEG) - 90.0F;
                    this.setYRot(faceYaw);
                    this.yRotO = faceYaw;
                    this.yBodyRot = faceYaw;
                    this.yBodyRotO = faceYaw;
                    this.yHeadRot = faceYaw;
                    this.yHeadRotO = faceYaw;
                }
                this.setSprintingAnim(false);
                return;
            } else {
                // Leap off perch down into the arena
                this.cinematicPerched = false;
                this.setNoGravity(false);
                this.fallDistance = 0.0F;
                Vec3 dest = this.cinematicWalkTarget != null ? this.cinematicWalkTarget : (target != null ? target.position() : this.position());
                Vec3 d = dest.subtract(this.position());
                Vec3 flat = new Vec3(d.x, 0.0D, d.z);
                if (flat.lengthSqr() > 1.0E-4D) {
                    flat = flat.normalize();
                    this.setDeltaMovement(flat.x * 0.42D, 0.34D, flat.z * 0.42D);
                    this.hasImpulse = true;
                }
            }
        } else {
            if (this.cinematicHoldTicks > 0) {
                this.cinematicHoldTicks--;
                this.getNavigation().stop();
                if (target != null) {
                    this.getLookControl().setLookAt(target, 35.0F, 30.0F);
                }
                this.setSprintingAnim(false);
                return;
            }
            if (this.cinematicWalkTarget != null && (this.navRepathCooldown <= 0 || this.getNavigation().isDone())) {
                this.navRepathCooldown = 5;
                this.getNavigation().moveTo(this.cinematicWalkTarget.x, this.cinematicWalkTarget.y, this.cinematicWalkTarget.z, 0.80D);
            }
            if (target != null) {
                this.getLookControl().setLookAt(target, 35.0F, 30.0F);
            }
            this.setSprintingAnim(false);
        }

        if (this.cinematicTotalTicks <= 0) {
            this.setNoGravity(false);
            this.cinematicPerched = false;
            this.cinematicWalkTarget = null;
            this.packOrder = PackOrder.ORBIT;
            this.packOrderTicks = 160;
        }
    }

    public void setPackOrder(PackOrder order, int durationTicks, LatchSlot preferredSlot) {
        this.packOrder = order == null ? PackOrder.FREE : order;
        this.packOrderTicks = durationTicks;
        this.preferredOrderSlot = preferredSlot;
        if (this.packOrder == PackOrder.HARASS) {
            this.harassStage = 0;
            this.harassStageTicks = 0;
            this.harassActionDuration = 0;
            this.harassHitTick = 0;
            this.harassHitDone = false;
            this.currentHarassAnim = "";
        } else if (this.packOrder == PackOrder.ORBIT && this.harassStage != 0) {
            this.harassStage = 0;
            this.harassStageTicks = 0;
            this.clearAction();
        }
    }

    public PackOrder getPackOrder() {
        return this.packOrder;
    }

    public void setOrbitDir(int dir) {
        this.orbitDir = dir >= 0 ? 1 : -1;
    }

    public void setOrbitFormation(double angleRad, double radius, int dir) {
        this.formationAngle = angleRad;
        this.formationRadius = radius;
        this.orbitDir = dir >= 0 ? 1 : -1;
        this.hasFormationSlot = true;
    }

    public boolean isManagedByBoss() {
        return this.ownerBossUuid != null;
    }

    private void tickPackOrder() {
        LivingEntity target = this.getTarget();
        if (target == null || !target.isAlive()) {
            return;
        }
        double dx = this.getX() - target.getX();
        double dz = this.getZ() - target.getZ();
        double r = Math.sqrt(dx * dx + dz * dz);

        if (this.packOrder == PackOrder.ORBIT) {
            double destX;
            double destZ;
            double rTarget = this.hasFormationSlot ? this.formationRadius : 8.0D;
            if (this.hasFormationSlot) {
                destX = target.getX() + Math.cos(this.formationAngle) * rTarget;
                destZ = target.getZ() + Math.sin(this.formationAngle) * rTarget;
            } else {
                Vec3 uR = r < 0.05D ? new Vec3(1.0D, 0.0D, 0.0D) : new Vec3(dx / r, 0.0D, dz / r);
                Vec3 uT = new Vec3(-uR.z, 0.0D, uR.x).scale(this.orbitDir);
                double kr = Mth.clamp((rTarget - r) / 2.2D, -1.0D, 1.2D);
                Vec3 steer = uT.scale(0.95D).add(uR.scale(kr)).normalize();
                destX = this.getX() + steer.x * 2.8D;
                destZ = this.getZ() + steer.z * 2.8D;
            }

            // Sibling separation so orbiting minions never bunch up
            List<UtahraptorMinionEntity> siblings = this.level().getEntitiesOfClass(
                    UtahraptorMinionEntity.class,
                    this.getBoundingBox().inflate(2.6D, 1.5D, 2.6D),
                    m -> m != this && m.isAlive() && !m.isLatching());
            double sepX = 0.0D;
            double sepZ = 0.0D;
            for (UtahraptorMinionEntity sib : siblings) {
                double sdx = this.getX() - sib.getX();
                double sdz = this.getZ() - sib.getZ();
                double d = Math.sqrt(sdx * sdx + sdz * sdz);
                if (d > 1.0E-3D && d < 2.4D) {
                    double strength = ((2.4D - d) / 2.4D) * 1.5D;
                    sepX += (sdx / d) * strength;
                    sepZ += (sdz / d) * strength;
                }
            }
            destX += sepX;
            destZ += sepZ;

            double errDx = destX - this.getX();
            double errDz = destZ - this.getZ();
            double errSq = errDx * errDx + errDz * errDz;
            this.orbitFarCatchup = errSq > 36.0D;
            double moveSpeed = errSq > 30.0D ? 1.15D : (errSq > 9.0D ? 0.86D : 0.64D);

            if (this.navRepathCooldown <= 0 || this.getNavigation().isDone()) {
                this.navRepathCooldown = 4;
                boolean moved = this.getNavigation().moveTo(destX, target.getY(), destZ, moveSpeed);
                if (!moved && this.hasFormationSlot) {
                    // Fallback closer to player inside arena walls so the minion never wanders outside
                    double pullR = Math.max(3.6D, rTarget - 2.0D);
                    double fx = target.getX() + Math.cos(this.formationAngle) * pullR;
                    double fz = target.getZ() + Math.sin(this.formationAngle) * pullR;
                    this.getNavigation().moveTo(fx, target.getY(), fz, moveSpeed);
                }
            }
            this.getLookControl().setLookAt(target, 35.0F, 30.0F);
        } else if (this.packOrder == PackOrder.HARASS) {
            this.tickHarassTurn(target, r);
        } else if (this.packOrder == PackOrder.LATCH_HOLD) {
            if (this.navRepathCooldown <= 0 || this.getNavigation().isDone()) {
                this.navRepathCooldown = 4;
                this.getNavigation().moveTo(target, 1.28D);
            }
            this.getLookControl().setLookAt(target, 45.0F, 30.0F);
            if (r <= 2.35D && this.latchCooldown <= 0) {
                if (this.tryStartLatch(target, this.preferredOrderSlot)) {
                    this.packOrder = PackOrder.ORBIT;
                    this.packOrderTicks = 60;
                }
            }
        }
    }

    private void tickHarassTurn(LivingEntity target, double r) {
        if (this.harassStage == 0) {
            // Stage 0: Sprint in for the assigned turn attack
            if (this.navRepathCooldown <= 0 || this.getNavigation().isDone()) {
                this.navRepathCooldown = 3;
                this.getNavigation().moveTo(target, 1.24D);
            }
            this.getLookControl().setLookAt(target, 45.0F, 30.0F);
            this.setSprintingAnim(r > 2.8D);
            if (r <= 2.65D) {
                // Pick a varied animated attack (avoid repeating the last move)
                String[] pool = {"claw_swipe_left", "claw_swipe_right", "sickle_kick", "ground_kick_slash", "snap_bite"};
                String chosen = pool[this.random.nextInt(pool.length)];
                if (chosen.equals(this.lastHarassAnim)) {
                    chosen = pool[(this.random.nextInt(pool.length - 1) + 1) % pool.length];
                }
                this.lastHarassAnim = chosen;
                this.currentHarassAnim = chosen;
                switch (chosen) {
                    case "claw_swipe_left" -> {
                        this.harassActionDuration = 15;
                        this.harassHitTick = 7;
                    }
                    case "claw_swipe_right" -> {
                        this.harassActionDuration = 17;
                        this.harassHitTick = 8;
                    }
                    case "sickle_kick" -> {
                        this.harassActionDuration = 23;
                        this.harassHitTick = 11;
                    }
                    case "ground_kick_slash" -> {
                        this.harassActionDuration = 19;
                        this.harassHitTick = 9;
                    }
                    default -> {
                        this.harassActionDuration = 14;
                        this.harassHitTick = 6;
                    }
                }
                this.harassStage = 1;
                this.harassStageTicks = 0;
                this.harassHitDone = false;
                this.getNavigation().stop();
                this.setSprintingAnim(false);
                this.playAction(chosen);
                // Small forward lunge on kicks/swipes
                Vec3 toTarget = target.position().subtract(this.position());
                Vec3 flat = new Vec3(toTarget.x, 0.0D, toTarget.z);
                if (flat.lengthSqr() > 1.0E-4D) {
                    flat = flat.normalize();
                    double lunge = chosen.contains("kick") ? 0.34D : 0.24D;
                    this.setDeltaMovement(flat.x * lunge, Math.max(this.getDeltaMovement().y, 0.10D), flat.z * lunge);
                    this.hasImpulse = true;
                }
            }
        } else if (this.harassStage == 1) {
            // Stage 1: Execute attack animation and deal damage on impact frame
            this.harassStageTicks++;
            this.getNavigation().stop();
            this.getLookControl().setLookAt(target, 45.0F, 30.0F);
            this.setSprintingAnim(false);
            if (!this.harassHitDone && this.harassStageTicks >= this.harassHitTick) {
                this.harassHitDone = true;
                if (r <= 3.15D) {
                    boolean blocked = target instanceof Player p && this.isPlayerBlockingFacingMe(p);
                    this.doHurtTarget(target);
                    boolean isKick = this.currentHarassAnim.contains("kick");
                    boolean isTail = "tail_whip".equals(this.currentHarassAnim);
                    boolean isBite = "snap_bite".equals(this.currentHarassAnim);
                    if (blocked) {
                        this.playSound(SoundEvents.SHIELD_BLOCK, 1.0F, 1.08F);
                        this.harassStage = 2;
                        this.harassStageTicks = 0;
                        this.playAction("backstep");
                        Vec3 away = this.position().subtract(target.position());
                        Vec3 flat = new Vec3(away.x, 0.0D, away.z);
                        if (flat.lengthSqr() > 1.0E-4D) {
                            flat = flat.normalize();
                            this.setDeltaMovement(flat.x * 0.58D, 0.28D, flat.z * 0.58D);
                            this.hasImpulse = true;
                        }
                        return;
                    }
                    SoundEvent attackSound = isTail
                            ? ModSounds.CYCLOPS_TAIL_WHIP.get()
                            : (isKick ? ModSounds.CYCLOPS_KICK.get() : (isBite ? ModSounds.CYCLOPS_BITE.get() : ModSounds.CYCLOPS_CLAW_SLASH.get()));
                    this.playSound(attackSound, 1.0F, isTail ? 1.20F : (isKick ? 1.22F : (isBite ? 1.28F : 1.25F)));
                    Vec3 push = target.position().subtract(this.position());
                    Vec3 flat = new Vec3(push.x, 0.0D, push.z);
                    if (flat.lengthSqr() > 1.0E-4D) {
                        flat = flat.normalize();
                        double kb = isTail ? 0.72D : (isKick ? 0.42D : 0.28D);
                        double lift = isTail ? 0.26D : (isKick ? 0.18D : 0.08D);
                        target.setDeltaMovement(target.getDeltaMovement().add(flat.x * kb, lift, flat.z * kb));
                        target.hurtMarked = true;
                    }
                }
            }
            if (this.harassStageTicks >= this.harassActionDuration) {
                // Stage 2: Animated hit-and-run backstep leap back toward the ring!
                this.harassStage = 2;
                this.harassStageTicks = 0;
                this.playAction("backstep");
                Vec3 away = this.position().subtract(target.position());
                Vec3 flat = new Vec3(away.x, 0.0D, away.z);
                if (flat.lengthSqr() > 1.0E-4D) {
                    flat = flat.normalize();
                    this.setDeltaMovement(flat.x * 0.54D, 0.28D, flat.z * 0.54D);
                    this.hasImpulse = true;
                }
            }
        } else {
            // Stage 2: Finish backstep leap, then resume ring orbit
            this.harassStageTicks++;
            this.getLookControl().setLookAt(target, 35.0F, 30.0F);
            this.setSprintingAnim(false);
            if (this.harassStageTicks >= 17) {
                this.harassStage = 0;
                this.harassStageTicks = 0;
                this.clearAction();
                this.packOrder = PackOrder.ORBIT;
                this.packOrderTicks = 90;
            }
        }
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.15D, true) {
            @Override
            public boolean canUse() {
                if (UtahraptorMinionEntity.this.isLatching()) return false;
                if (UtahraptorMinionEntity.this.packOrder == PackOrder.ORBIT
                        || UtahraptorMinionEntity.this.packOrder == PackOrder.HARASS
                        || UtahraptorMinionEntity.this.packOrder == PackOrder.LATCH_HOLD
                        || UtahraptorMinionEntity.this.packOrder == PackOrder.CINEMATIC) {
                    return false;
                }
                return super.canUse();
            }

            @Override
            public boolean canContinueToUse() {
                if (UtahraptorMinionEntity.this.isLatching()) return false;
                if (UtahraptorMinionEntity.this.packOrder == PackOrder.ORBIT
                        || UtahraptorMinionEntity.this.packOrder == PackOrder.HARASS
                        || UtahraptorMinionEntity.this.packOrder == PackOrder.LATCH_HOLD
                        || UtahraptorMinionEntity.this.packOrder == PackOrder.CINEMATIC) {
                    return false;
                }
                return super.canContinueToUse();
            }

            @Override
            protected void checkAndPerformAttack(LivingEntity enemy, double distToEnemySqr) {
                if (UtahraptorMinionEntity.this.packOrder == PackOrder.HARASS
                        && distToEnemySqr <= this.getAttackReachSqr(enemy)) {
                    super.checkAndPerformAttack(enemy, distToEnemySqr);
                    // Hit-and-run: hop back and resume perimeter orbit
                    Vec3 away = UtahraptorMinionEntity.this.position().subtract(enemy.position());
                    Vec3 flat = new Vec3(away.x, 0.0D, away.z);
                    if (flat.lengthSqr() > 1.0E-4D) {
                        flat = flat.normalize();
                        UtahraptorMinionEntity.this.setDeltaMovement(flat.x * 0.44D, 0.24D, flat.z * 0.44D);
                        UtahraptorMinionEntity.this.hasImpulse = true;
                    }
                    UtahraptorMinionEntity.this.packOrder = PackOrder.ORBIT;
                    UtahraptorMinionEntity.this.packOrderTicks = 80;
                    return;
                }
                if (UtahraptorMinionEntity.this.latchCooldown <= 0
                        && distToEnemySqr <= this.getAttackReachSqr(enemy) + 1.2D
                        && UtahraptorMinionEntity.this.random.nextFloat() < 0.45F) {
                    if (UtahraptorMinionEntity.this.tryStartLatch(enemy, null)) {
                        return;
                    }
                }
                super.checkAndPerformAttack(enemy, distToEnemySqr);
            }
        });
        this.goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.65D) {
            @Override
            public boolean canUse() {
                return !UtahraptorMinionEntity.this.isLatching()
                        && !UtahraptorMinionEntity.this.isManagedByBoss()
                        && UtahraptorMinionEntity.this.packOrder == PackOrder.FREE
                        && super.canUse();
            }

            @Override
            public boolean canContinueToUse() {
                return !UtahraptorMinionEntity.this.isLatching()
                        && !UtahraptorMinionEntity.this.isManagedByBoss()
                        && UtahraptorMinionEntity.this.packOrder == PackOrder.FREE
                        && super.canContinueToUse();
            }
        });
        this.goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 16.0F) {
            @Override
            public boolean canUse() {
                return !UtahraptorMinionEntity.this.isLatching() && super.canUse();
            }
        });

        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    public String getCurrentAction() {
        return this.entityData.get(DATA_ACTION);
    }

    public int getActionSeq() {
        return this.entityData.get(DATA_ACTION_SEQ);
    }

    public void playAction(String action) {
        this.entityData.set(DATA_ACTION, action == null ? "" : action);
        this.entityData.set(DATA_ACTION_SEQ, this.entityData.get(DATA_ACTION_SEQ) + 1);
    }

    public void clearAction() {
        this.entityData.set(DATA_ACTION, "");
    }

    public boolean isSprintingAnim() {
        return this.entityData.get(DATA_SPRINTING);
    }

    public void setSprintingAnim(boolean sprinting) {
        this.entityData.set(DATA_SPRINTING, sprinting);
    }

    public boolean hasClientMoveGrace() {
        return this.clientMoveGraceTicks > 0;
    }

    public double getClientHorizSpeed() {
        return this.clientHorizSpeed;
    }

    public void setOwnerBossUuid(UUID ownerBossUuid) {
        this.ownerBossUuid = ownerBossUuid;
    }

    public UUID getOwnerBossUuid() {
        return this.ownerBossUuid;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean damaged = super.hurt(source, amount);
        if (damaged && !this.level().isClientSide) {
            if (this.isLatching()) {
                this.latchHitsTaken++;
                this.latchDamageTaken += amount;
                if (this.latchHitsTaken >= 2 || this.latchDamageTaken >= LATCH_BREAK_DAMAGE) {
                    this.releaseLatch(true);
                }
            } else if (this.packOrder == PackOrder.ORBIT
                    && this.defenseCooldown <= 0
                    && source.getEntity() instanceof LivingEntity attacker
                    && attacker.isAlive()
                    && this.distanceToSqr(attacker) <= 18.0D) {
                this.hitsWithoutDefense++;
                if (this.hitsWithoutDefense >= 2 || this.random.nextFloat() < 0.65F) {
                    this.triggerDefensiveCounter(attacker);
                }
            }
        }
        return damaged;
    }

    private void triggerDefensiveCounter(LivingEntity attacker) {
        this.hitsWithoutDefense = 0;
        this.defenseCooldown = 60;
        this.setTarget(attacker);
        float roll = this.random.nextFloat();
        String chosen;
        if (roll < 0.50F) {
            chosen = "tail_whip";
            this.harassActionDuration = 22;
            this.harassHitTick = 10;
        } else if (roll < 0.75F) {
            chosen = "claw_swipe_left";
            this.harassActionDuration = 15;
            this.harassHitTick = 7;
        } else {
            chosen = "claw_swipe_right";
            this.harassActionDuration = 17;
            this.harassHitTick = 8;
        }
        this.lastHarassAnim = chosen;
        this.currentHarassAnim = chosen;
        this.packOrder = PackOrder.HARASS;
        this.packOrderTicks = 70;
        this.harassStage = 1;
        this.harassStageTicks = 0;
        this.harassHitDone = false;
        this.getNavigation().stop();
        this.setSprintingAnim(false);
        this.getLookControl().setLookAt(attacker, 60.0F, 30.0F);
        this.playAction(chosen);
    }

    @Override
    public void die(DamageSource source) {
        this.releaseLatch(false);
        super.die(source);
    }

    @Override
    public void remove(Entity.RemovalReason reason) {
        this.releaseLatch(false);
        super.remove(reason);
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide) {
            double dx = this.getX() - this.xo;
            double dz = this.getZ() - this.zo;
            double moveSq = dx * dx + dz * dz;
            double instSpeed = Math.sqrt(moveSq);
            if (moveSq > 1.0E-4D) {
                this.clientMoveGraceTicks = 6;
                this.clientHorizSpeed = Mth.lerp(0.32D, this.clientHorizSpeed, instSpeed);
            } else if (this.clientMoveGraceTicks > 0) {
                this.clientMoveGraceTicks--;
                if (this.clientMoveGraceTicks <= 2) {
                    this.clientHorizSpeed *= 0.65D;
                }
            } else {
                this.clientHorizSpeed = 0.0D;
            }
            return;
        }

        if (this.latchCooldown > 0) {
            this.latchCooldown--;
        }
        if (this.defenseCooldown > 0) {
            this.defenseCooldown--;
        }
        if (this.navRepathCooldown > 0) {
            this.navRepathCooldown--;
        }
        if (this.isLatching()) {
            this.tickLatch();
            return;
        }
        if (this.packOrder == PackOrder.CINEMATIC) {
            this.fallDistance = 0.0F;
            this.tickCinematic();
            return;
        }
        if (this.packOrderTicks > 0) {
            this.packOrderTicks--;
            if (this.packOrderTicks == 0 && this.isManagedByBoss()) {
                this.packOrder = PackOrder.ORBIT;
            }
        }
        if (this.packOrder == PackOrder.ORBIT || this.packOrder == PackOrder.HARASS || this.packOrder == PackOrder.LATCH_HOLD) {
            this.tickPackOrder();
        }
        boolean sprint = this.getTarget() != null
                && (this.packOrder != PackOrder.ORBIT || this.orbitFarCatchup)
                && this.harassStage == 0
                && this.getDeltaMovement().horizontalDistanceSqr() > 0.035D;
        this.setSprintingAnim(sprint);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (this.ownerBossUuid != null) {
            tag.putUUID("OwnerBoss", this.ownerBossUuid);
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.hasUUID("OwnerBoss")) {
            this.ownerBossUuid = tag.getUUID("OwnerBoss");
        }
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return ModSounds.CYCLOPS_AMBIENT.get();
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return ModSounds.CYCLOPS_HURT.get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return ModSounds.CYCLOPS_DEATH.get();
    }

    @Override
    public float getVoicePitch() {
        return 1.32F;
    }
}
