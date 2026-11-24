package me.karadayi.primalsovereign.item;

import me.karadayi.primalsovereign.entity.ShockwaveBlockEntity;
import me.karadayi.primalsovereign.network.ModNetwork;
import me.karadayi.primalsovereign.registry.ModItems;
import me.karadayi.primalsovereign.registry.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Dorsal Shield of the Survivor ("Escudo Dorsal del Superviviente").
 * <ul>
 *     <li>Right-click: high-durability heavy shield.</li>
 *     <li>Sneak + Right-click: two-handed ground slam unleashing 3 expanding seismic shockwave rings
 *     of lifted terrain ({@link ShockwaveBlockEntity}) with a 12-second cooldown.</li>
 * </ul>
 */
public class AcroShieldItem extends ShieldItem {
    private static final int SLAM_COOLDOWN_TICKS = 240; // 12 seconds
    private static final double SLAM_RADIUS = 6.5D;

    public AcroShieldItem(Properties properties) {
        super(properties);
    }

    @Override
    public boolean isValidRepairItem(ItemStack toRepair, ItemStack repair) {
        return repair.is(ModItems.ACRO_DORSAL_SCALE.get()) || super.isValidRepairItem(toRepair, repair);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.isShiftKeyDown() && !player.getCooldowns().isOnCooldown(this)) {
            if (!level.isClientSide && level instanceof ServerLevel serverLevel) {
                this.triggerSeismicSlam(serverLevel, player, stack, hand);
            }
            player.getCooldowns().addCooldown(this, SLAM_COOLDOWN_TICKS);
            player.swing(hand, true);
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }
        return super.use(level, player, hand);
    }

    private void triggerSeismicSlam(ServerLevel level, Player player, ItemStack stack, InteractionHand hand) {
        Vec3 center = player.position();

        // Broadcast 2-handed slam animation to nearby clients + heavy camera shake + seismic sound
        ModNetwork.sendShieldSlam(level, player.getId(), center);
        ModNetwork.sendCameraShake(level, center, 22.0D, 1.05F, 14);
        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                ModSounds.ACRO_SLAM.get(), SoundSource.PLAYERS, 2.2F, 1.02F);

        BlockState ground = level.getBlockState(player.blockPosition().below());
        if (ground.isAir()) {
            ground = Blocks.COARSE_DIRT.defaultBlockState();
        }
        level.sendParticles(
                new BlockParticleOption(ParticleTypes.BLOCK, ground),
                center.x, center.y + 0.25D, center.z,
                48, 2.2D, 0.25D, 2.2D, 0.22D
        );

        // Spawn 3 consecutive expanding shockwave rings of lifted ground blocks (like Acro's stomp)
        Set<BlockPos> spawned = new HashSet<>();
        double[] radii = {2.1D, 4.0D, 5.9D};
        int[] samples = {10, 16, 22};
        float[] rises = {0.58F, 0.46F, 0.34F};
        int[] delays = {0, 4, 8};

        for (int ring = 0; ring < radii.length; ring++) {
            double r = radii[ring];
            int count = samples[ring];
            for (int i = 0; i < count; i++) {
                double angle = (Math.PI * 2.0D * i) / count;
                double cos = Math.cos(angle);
                double sin = Math.sin(angle);
                int bx = Mth.floor(center.x + cos * r);
                int bz = Mth.floor(center.z + sin * r);
                BlockPos groundPos = findSurfacePos(level, bx, Mth.floor(center.y) - 1, bz);
                if (groundPos == null || !spawned.add(groundPos)) {
                    continue;
                }
                BlockState state = level.getBlockState(groundPos);
                if (state.isAir() || state.hasBlockEntity() || !state.getFluidState().isEmpty()
                        || !state.isSolidRender(level, groundPos)) {
                    continue;
                }
                float tiltX = (float) (-sin * (16.0F - ring * 3.5F));
                float tiltZ = (float) (cos * (16.0F - ring * 3.5F));
                ShockwaveBlockEntity.spawn(level, groundPos, state, delays[ring], 18, rises[ring], tiltX, tiltZ);
            }
        }

        // Damage & launch enemies outward in the seismic wave
        AABB box = player.getBoundingBox().inflate(SLAM_RADIUS, 2.5D, SLAM_RADIUS);
        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, box,
                e -> e != player && e.isAlive() && !e.isAlliedTo(player))) {
            double dist = Math.sqrt(player.distanceToSqr(target));
            if (dist > SLAM_RADIUS + 0.5D) {
                continue;
            }
            double falloff = Mth.clamp(1.0D - (dist / (SLAM_RADIUS + 1.5D)), 0.35D, 1.0D);
            float dmg = (float) (6.0D + 6.0D * falloff);
            target.hurt(level.damageSources().playerAttack(player), dmg);

            Vec3 push = target.position().subtract(center);
            Vec3 horiz = new Vec3(push.x, 0.0D, push.z);
            if (horiz.lengthSqr() > 1.0E-4D) {
                horiz = horiz.normalize();
                target.setDeltaMovement(horiz.x * (0.95D * falloff), 0.38D * falloff, horiz.z * (0.95D * falloff));
                target.hurtMarked = true;
            }
        }

        stack.hurtAndBreak(4, player, p -> p.broadcastBreakEvent(hand));
    }

    @Nullable
    private static BlockPos findSurfacePos(ServerLevel level, int x, int baseY, int z) {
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

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.primalsovereign.acro_shield.line1").withStyle(ChatFormatting.GOLD));
        tooltip.add(Component.translatable("tooltip.primalsovereign.acro_shield.line2").withStyle(ChatFormatting.GRAY));
    }
}
