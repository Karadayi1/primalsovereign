package me.karadayi.primalsovereign.item;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * BlockItem for AzureLib bone props so they render in 3D inside inventories and hands.
 */
public class BonePropBlockItem extends BlockItem {
    public BonePropBlockItem(Block block, Properties properties) {
        super(block, properties);
    }

    public String getPropId() {
        ResourceLocation key = ForgeRegistries.BLOCKS.getKey(this.getBlock());
        return key != null ? key.getPath() : "craneo_triceratops";
    }
}
