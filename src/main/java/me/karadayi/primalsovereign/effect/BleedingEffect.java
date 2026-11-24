package me.karadayi.primalsovereign.effect;

import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;

/**
 * Biological bleeding debuff inflicted by deep predatory bites (Acrocanthosaurus Phase 2, Utahraptors, etc.).
 * Deals periodic damage with subtle crimson blood droplets — zero magic.
 */
public class BleedingEffect extends MobEffect {
    public BleedingEffect() {
        super(MobEffectCategory.HARMFUL, 0x9E1414);
    }

    @Override
    public void applyEffectTick(LivingEntity entity, int amplifier) {
        if (entity.level().isClientSide || !entity.isAlive()) {
            return;
        }
        float damage = 1.5F + (amplifier * 0.75F);
        entity.hurt(entity.damageSources().generic(), damage);
        if (entity.level() instanceof ServerLevel serverLevel) {
            serverLevel.sendParticles(
                    new BlockParticleOption(ParticleTypes.BLOCK, Blocks.REDSTONE_BLOCK.defaultBlockState()),
                    entity.getX(), entity.getY() + entity.getBbHeight() * 0.55D, entity.getZ(),
                    8, 0.25D, 0.30D, 0.25D, 0.08D
            );
        }
    }

    @Override
    public boolean isDurationEffectTick(int duration, int amplifier) {
        int interval = Math.max(12, 22 - amplifier * 4);
        return duration % interval == 0;
    }
}
