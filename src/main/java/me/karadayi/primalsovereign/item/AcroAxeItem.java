package me.karadayi.primalsovereign.item;

import me.karadayi.primalsovereign.registry.ModEffects;
import me.karadayi.primalsovereign.registry.ModItems;
import me.karadayi.primalsovereign.registry.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Fang Axe of the Survivor ("Hacha-Colmillo").
 * Heavy primal battle-axe whose every 2nd strike tears open the target, dealing bonus laceration
 * damage and inflicting {@link ModEffects#BLEEDING} for 4.5 seconds.
 */
public class AcroAxeItem extends AxeItem {
    private static final String TAG_HITS = "AcroAxeHits";

    public AcroAxeItem(Properties properties) {
        super(Tiers.NETHERITE, 6.5F, -3.0F, properties);
    }

    @Override
    public boolean isValidRepairItem(ItemStack toRepair, ItemStack repair) {
        return repair.is(ModItems.ACRO_FANG.get()) || super.isValidRepairItem(toRepair, repair);
    }

    @Override
    public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        if (!attacker.level().isClientSide) {
            CompoundTag tag = stack.getOrCreateTag();
            int hits = tag.getInt(TAG_HITS) + 1;
            if (hits >= 2) {
                tag.putInt(TAG_HITS, 0);
                target.addEffect(new MobEffectInstance(ModEffects.BLEEDING.get(), 90, 0));
                attacker.level().playSound(null, target.getX(), target.getY(), target.getZ(),
                        ModSounds.ACRO_BITE.get(), SoundSource.PLAYERS, 1.15F, 1.18F);
                if (attacker.level() instanceof ServerLevel serverLevel) {
                    serverLevel.sendParticles(
                            new BlockParticleOption(ParticleTypes.BLOCK, Blocks.REDSTONE_BLOCK.defaultBlockState()),
                            target.getX(), target.getY() + target.getBbHeight() * 0.55D, target.getZ(),
                            18, 0.32D, 0.35D, 0.32D, 0.14D
                    );
                }
            } else {
                tag.putInt(TAG_HITS, hits);
            }
        }
        return super.hurtEnemy(stack, target, attacker);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.primalsovereign.acro_axe.line1").withStyle(ChatFormatting.RED));
        tooltip.add(Component.translatable("tooltip.primalsovereign.acro_axe.line2").withStyle(ChatFormatting.GRAY));
    }
}
