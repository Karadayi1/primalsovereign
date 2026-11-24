package me.karadayi.primalsovereign.client.renderer;

import me.karadayi.primalsovereign.client.model.PrehistoricExplorerModel;
import me.karadayi.primalsovereign.entity.PrehistoricExplorerEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

/**
 * GeckoLib renderer for {@link PrehistoricExplorerEntity}.
 */
public class PrehistoricExplorerRenderer extends GeoEntityRenderer<PrehistoricExplorerEntity> {
    public PrehistoricExplorerRenderer(EntityRendererProvider.Context context) {
        super(context, new PrehistoricExplorerModel());
        this.shadowRadius = 0.5F;
    }
}
