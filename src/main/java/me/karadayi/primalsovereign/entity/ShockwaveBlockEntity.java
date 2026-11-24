package me.karadayi.primalsovereign.entity;

import me.karadayi.primalsovereign.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.network.NetworkHooks;

/**
 * Temporary non-colliding terrain block that rises smoothly out of the ground and settles back down
 * during heavy Acrocanthosaurus impacts (stomp, bite crack, ground slam).
 */
public class ShockwaveBlockEntity extends Entity {
    private static final EntityDataAccessor<BlockState> DATA_BLOCK_STATE =
            SynchedEntityData.defineId(ShockwaveBlockEntity.class, EntityDataSerializers.BLOCK_STATE);
    private static final EntityDataAccessor<Integer> DATA_MAX_LIFE =
            SynchedEntityData.defineId(ShockwaveBlockEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_DELAY =
            SynchedEntityData.defineId(ShockwaveBlockEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> DATA_MAX_RISE =
            SynchedEntityData.defineId(ShockwaveBlockEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_TILT_X =
            SynchedEntityData.defineId(ShockwaveBlockEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_TILT_Z =
            SynchedEntityData.defineId(ShockwaveBlockEntity.class, EntityDataSerializers.FLOAT);

    public ShockwaveBlockEntity(EntityType<? extends ShockwaveBlockEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public static void spawn(ServerLevel level, BlockPos groundPos, BlockState state,
                             int delay, int maxLife, float maxRise, float tiltX, float tiltZ) {
        ShockwaveBlockEntity entity = new ShockwaveBlockEntity(ModEntities.SHOCKWAVE_BLOCK.get(), level);
        entity.setPos(groundPos.getX() + 0.5D, groundPos.getY(), groundPos.getZ() + 0.5D);
        entity.entityData.set(DATA_BLOCK_STATE, state);
        entity.entityData.set(DATA_DELAY, Math.max(0, delay));
        entity.entityData.set(DATA_MAX_LIFE, Math.max(6, maxLife));
        entity.entityData.set(DATA_MAX_RISE, maxRise);
        entity.entityData.set(DATA_TILT_X, tiltX);
        entity.entityData.set(DATA_TILT_Z, tiltZ);
        level.addFreshEntity(entity);
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(DATA_BLOCK_STATE, Blocks.DIRT.defaultBlockState());
        this.entityData.define(DATA_MAX_LIFE, 18);
        this.entityData.define(DATA_DELAY, 0);
        this.entityData.define(DATA_MAX_RISE, 0.45F);
        this.entityData.define(DATA_TILT_X, 0.0F);
        this.entityData.define(DATA_TILT_Z, 0.0F);
    }

    public BlockState getBlockState() {
        return this.entityData.get(DATA_BLOCK_STATE);
    }

    public int getMaxLife() {
        return this.entityData.get(DATA_MAX_LIFE);
    }

    public int getDelay() {
        return this.entityData.get(DATA_DELAY);
    }

    public float getMaxRise() {
        return this.entityData.get(DATA_MAX_RISE);
    }

    public float getTiltX() {
        return this.entityData.get(DATA_TILT_X);
    }

    public float getTiltZ() {
        return this.entityData.get(DATA_TILT_Z);
    }

    /**
     * Returns normalized [0..1] rise curve at the current render frame, or -1 if outside active window.
     */
    public float getRiseCurve(float partialTick) {
        float age = this.tickCount + partialTick;
        int delay = this.getDelay();
        int maxLife = this.getMaxLife();
        if (age < delay || age > delay + maxLife) {
            return -1.0F;
        }
        float progress = Mth.clamp((age - delay) / (float) maxLife, 0.0F, 1.0F);
        return (float) Math.pow(Math.sin(progress * Math.PI), 0.72D);
    }

    @Override
    public void tick() {
        super.tick();
        if (!this.level().isClientSide && this.tickCount >= this.getDelay() + this.getMaxLife()) {
            this.discard();
        }
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
