package me.karadayi.primalsovereign.client.renderer;

import me.karadayi.primalsovereign.block.entity.BonePropBlockEntity;
import me.karadayi.primalsovereign.client.model.BonePropModel;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import software.bernie.geckolib.renderer.GeoBlockRenderer;

/**
 * Renderer for placed GeckoLib bone prop blocks.
 */
public class BonePropRenderer extends GeoBlockRenderer<BonePropBlockEntity> {
    public BonePropRenderer(BlockEntityRendererProvider.Context context) {
        super(new BonePropModel());
    }
}
