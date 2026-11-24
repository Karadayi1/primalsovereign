package me.karadayi.primalsovereign.client.renderer;

import me.karadayi.primalsovereign.client.model.BonePropItemModel;
import me.karadayi.primalsovereign.item.BonePropBlockItem;
import software.bernie.geckolib.renderer.GeoItemRenderer;

/**
 * Item renderer for GeckoLib bone prop BlockItems.
 */
public class BonePropItemRenderer extends GeoItemRenderer<BonePropBlockItem> {
    public BonePropItemRenderer() {
        super(new BonePropItemModel());
    }
}
