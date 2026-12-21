package me.karadayi.primalsovereign.registry;

import me.karadayi.primalsovereign.Primalsovereign;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

/**
 * Creative mode tab registrations for Primal Sovereign.
 */
public final class ModCreativeTabs {
    public static final DeferredRegister<CreativeModeTab> CREATIVE_MODE_TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, Primalsovereign.MODID);

    public static final RegistryObject<CreativeModeTab> PRIMAL_SOVEREIGN_TAB =
            CREATIVE_MODE_TABS.register("primal_sovereign_tab", () -> CreativeModeTab.builder()
                    .title(Component.translatable("creativetab.primalsovereign"))
                    .icon(() -> new ItemStack(ModItems.CRANEO_TRICERATOPS.get()))
                    .displayItems((parameters, output) -> {
                        output.accept(ModItems.ACRO_SHIELD.get());
                        output.accept(ModItems.ACRO_AXE.get());
                        output.accept(ModItems.UTAHRAPTOR_PONCHO.get());
                        output.accept(ModItems.ACRO_DORSAL_SCALE.get());
                        output.accept(ModItems.ACRO_FANG.get());
                        output.accept(ModItems.UTAHRAPTOR_FEATHER.get());
                        output.accept(ModItems.UTAHRAPTOR_CLAW.get());
                        output.accept(ModItems.CRANEO_TRICERATOPS.get());
                        output.accept(ModItems.COSTILLAR_GIGANTE.get());
                        output.accept(ModItems.HUESOS_SUELTOS.get());
                        output.accept(ModItems.VEHICULO_MILITAR_VOLCADO.get());
                        output.accept(ModItems.PUESTO_COMUNICACIONES_CAIDO.get());
                        output.accept(ModItems.ACROCANTHOSAURUS_SPAWN_EGG.get());
                        output.accept(ModItems.CYCLOPS_UTAHRAPTOR_SPAWN_EGG.get());
                        output.accept(ModItems.UTAHRAPTOR_MINION_SPAWN_EGG.get());
                        output.accept(ModItems.PREHISTORIC_EXPLORER_SPAWN_EGG.get());
                    })
                    .build());

    public static void register(IEventBus eventBus) {
        CREATIVE_MODE_TABS.register(eventBus);
    }

    private ModCreativeTabs() {
    }
}
