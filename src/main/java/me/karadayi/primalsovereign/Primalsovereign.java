package me.karadayi.primalsovereign;

import com.mojang.logging.LogUtils;
import me.karadayi.primalsovereign.client.model.UtahraptorClawBootsModel;
import me.karadayi.primalsovereign.client.model.UtahraptorPonchoModel;
import me.karadayi.primalsovereign.client.renderer.AcrocanthosaurusRenderer;
import me.karadayi.primalsovereign.client.renderer.BonePropItemRenderer;
import me.karadayi.primalsovereign.client.renderer.BonePropRenderer;
import me.karadayi.primalsovereign.client.renderer.BoulderRenderer;
import me.karadayi.primalsovereign.client.renderer.CyclopsUtahraptorRenderer;
import me.karadayi.primalsovereign.client.renderer.PrehistoricExplorerRenderer;
import me.karadayi.primalsovereign.client.renderer.ShockwaveBlockRenderer;
import me.karadayi.primalsovereign.client.renderer.UtahraptorClawBootsLayer;
import me.karadayi.primalsovereign.client.renderer.UtahraptorMinionRenderer;
import me.karadayi.primalsovereign.client.renderer.UtahraptorPonchoLayer;
import me.karadayi.primalsovereign.entity.AcrocanthosaurusEntity;
import me.karadayi.primalsovereign.entity.CyclopsUtahraptorEntity;
import me.karadayi.primalsovereign.entity.PrehistoricExplorerEntity;
import me.karadayi.primalsovereign.entity.UtahraptorMinionEntity;
import me.karadayi.primalsovereign.network.ModNetwork;
import me.karadayi.primalsovereign.registry.ModBlockEntities;
import me.karadayi.primalsovereign.registry.ModBlocks;
import me.karadayi.primalsovereign.registry.ModCreativeTabs;
import me.karadayi.primalsovereign.registry.ModEffects;
import me.karadayi.primalsovereign.registry.ModEntities;
import me.karadayi.primalsovereign.registry.ModItems;
import me.karadayi.primalsovereign.registry.ModRecipes;
import me.karadayi.primalsovereign.registry.ModSounds;
import me.karadayi.primalsovereign.registry.ModStructures;
import mod.azure.azurelib.render.item.AzItemRendererRegistry;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;

@Mod(Primalsovereign.MODID)
public class Primalsovereign {
    public static final String MODID = "primalsovereign";
    private static final Logger LOGGER = LogUtils.getLogger();

    public Primalsovereign() {
        IEventBus modEventBus = FMLJavaModLoadingContext.get().getModEventBus();
        ModBlocks.register(modEventBus);
        ModBlockEntities.register(modEventBus);
        ModEntities.register(modEventBus);
        ModEffects.register(modEventBus);
        ModSounds.register(modEventBus);
        ModStructures.register(modEventBus);
        ModItems.register(modEventBus);
        ModRecipes.register(modEventBus);
        ModCreativeTabs.register(modEventBus);
        ModNetwork.register();

        modEventBus.addListener(this::registerAttributes);
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, Config.SPEC);
        LOGGER.info("Primal Sovereign initialized.");
    }

    private void registerAttributes(EntityAttributeCreationEvent event) {
        event.put(ModEntities.ACROCANTHOSAURUS.get(), AcrocanthosaurusEntity.createAttributes().build());
        event.put(ModEntities.CYCLOPS_UTAHRAPTOR.get(), CyclopsUtahraptorEntity.createAttributes().build());
        event.put(ModEntities.UTAHRAPTOR_MINION.get(), UtahraptorMinionEntity.createAttributes().build());
        event.put(ModEntities.PREHISTORIC_EXPLORER.get(), PrehistoricExplorerEntity.createAttributes().build());
    }

    @Mod.EventBusSubscriber(modid = MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static class ClientModEvents {
        @SubscribeEvent
        public static void onClientSetup(FMLClientSetupEvent event) {
            event.enqueueWork(() -> {
                ItemProperties.register(
                        ModItems.ACRO_SHIELD.get(),
                        new ResourceLocation("blocking"),
                        (stack, level, entity, seed) ->
                                (entity != null && entity.isUsingItem() && entity.getUseItem() == stack) ? 1.0F : 0.0F
                );
                AzItemRendererRegistry.register(
                        BonePropItemRenderer::new,
                        ModItems.CRANEO_TRICERATOPS.get(),
                        ModItems.COSTILLAR_GIGANTE.get(),
                        ModItems.HUESOS_SUELTOS.get(),
                        ModItems.VEHICULO_MILITAR_VOLCADO.get(),
                        ModItems.PUESTO_COMUNICACIONES_CAIDO.get()
                );
            });
        }

        @SubscribeEvent
        public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
            event.registerBlockEntityRenderer(ModBlockEntities.BONE_PROP.get(), BonePropRenderer::new);
            event.registerEntityRenderer(ModEntities.ACROCANTHOSAURUS.get(), AcrocanthosaurusRenderer::new);
            event.registerEntityRenderer(ModEntities.CYCLOPS_UTAHRAPTOR.get(), CyclopsUtahraptorRenderer::new);
            event.registerEntityRenderer(ModEntities.UTAHRAPTOR_MINION.get(), UtahraptorMinionRenderer::new);
            event.registerEntityRenderer(ModEntities.BOULDER.get(), BoulderRenderer::new);
            event.registerEntityRenderer(ModEntities.SHOCKWAVE_BLOCK.get(), ShockwaveBlockRenderer::new);
            event.registerEntityRenderer(ModEntities.PREHISTORIC_EXPLORER.get(), PrehistoricExplorerRenderer::new);
        }

        @SubscribeEvent
        public static void registerLayerDefinitions(EntityRenderersEvent.RegisterLayerDefinitions event) {
            event.registerLayerDefinition(UtahraptorPonchoModel.LAYER_LOCATION, UtahraptorPonchoModel::createBodyLayer);
            event.registerLayerDefinition(UtahraptorClawBootsModel.LAYER_LOCATION, UtahraptorClawBootsModel::createBodyLayer);
        }

        @SubscribeEvent
        public static void addPlayerLayers(EntityRenderersEvent.AddLayers event) {
            for (String skin : event.getSkins()) {
                PlayerRenderer renderer = event.getSkin(skin);
                if (renderer != null) {
                    renderer.addLayer(new UtahraptorPonchoLayer(renderer, event.getEntityModels()));
                    renderer.addLayer(new UtahraptorClawBootsLayer(renderer, event.getEntityModels()));
                }
            }
        }
    }
}
