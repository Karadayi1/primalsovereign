package me.karadayi.primalsovereign.entity;

import me.karadayi.primalsovereign.Config;
import me.karadayi.primalsovereign.network.ModNetwork;
import me.karadayi.primalsovereign.registry.ModEntities;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;

/**
 * Rock projectile hurled by {@link AcrocanthosaurusEntity} during its boulder_throw attack.
 */
public class BoulderProjectileEntity extends ThrowableItemProjectile {
    public BoulderProjectileEntity(EntityType<? extends BoulderProjectileEntity> type, Level level) {
        super(type, level);
    }

    public BoulderProjectileEntity(Level level, LivingEntity shooter) {
        super(ModEntities.BOULDER.get(), shooter, level);
    }

    @Override
    protected Item getDefaultItem() {
        return Items.COBBLESTONE;
    }

    @Override
    protected float getGravity() {
        return 0.045F;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide) {
            this.level().addParticle(
                    new BlockParticleOption(ParticleTypes.BLOCK, Blocks.COBBLESTONE.defaultBlockState()),
                    this.getX(), this.getY(), this.getZ(),
                    0.0D, 0.02D, 0.0D
            );
            this.level().addParticle(
                    ParticleTypes.SMOKE,
                    this.getX(), this.getY(), this.getZ(),
                    0.0D, 0.01D, 0.0D
            );
        }
    }

    @Override
    protected void onHit(HitResult result) {
        super.onHit(result);
        if (!this.level().isClientSide) {
            ServerLevel serverLevel = (ServerLevel) this.level();
            serverLevel.sendParticles(
                    new BlockParticleOption(ParticleTypes.BLOCK, Blocks.COBBLESTONE.defaultBlockState()),
                    this.getX(), this.getY(), this.getZ(),
                    28, 0.7, 0.4, 0.7, 0.15
            );
            serverLevel.playSound(null, this.blockPosition(), SoundEvents.STONE_BREAK, SoundSource.HOSTILE, 1.8F, 0.7F);
            ModNetwork.sendCameraShake(serverLevel, this.position(), 18.0D, 0.95F, 12);

            Entity owner = this.getOwner();
            AABB aoe = this.getBoundingBox().inflate(2.4D);
            for (LivingEntity target : serverLevel.getEntitiesOfClass(LivingEntity.class, aoe)) {
                if (target != owner && target.isAlive()) {
                    boolean hurt = target.hurt(
                            this.damageSources().mobProjectile(this, owner instanceof LivingEntity living ? living : null),
                            Math.max(1.0F, 16.0F * (float) Config.acroDamageMultiplier)
                    );
                    if (hurt) {
                        target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30, 1));
                        double cappedY = Mth.clamp(Math.max(target.getDeltaMovement().y, 0.30D), 0.0D, 0.35D);
                        target.setDeltaMovement(
                                this.getDeltaMovement().x * 0.45D,
                                cappedY,
                                this.getDeltaMovement().z * 0.45D
                        );
                        target.hurtMarked = true;
                    }
                }
            }
            this.discard();
        }
    }
}
