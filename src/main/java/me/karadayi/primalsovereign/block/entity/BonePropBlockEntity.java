package me.karadayi.primalsovereign.block.entity;

import me.karadayi.primalsovereign.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * Shared BlockEntity for all AzureLib bone and arena prop blocks.
 * Resolves its prop ID from the owning block's registry path.
 */
public class BonePropBlockEntity extends BlockEntity {
    public BonePropBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.BONE_PROP.get(), pos, state);
    }

    public String getPropId() {
        ResourceLocation key = ForgeRegistries.BLOCKS.getKey(this.getBlockState().getBlock());
        return key != null ? key.getPath() : "craneo_triceratops";
    }

    @Override
    public AABB getRenderBoundingBox() {
        return new AABB(this.worldPosition).inflate(5.0D, 4.0D, 5.0D);
    }
}
