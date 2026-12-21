package me.karadayi.primalsovereign.registry;

import me.karadayi.primalsovereign.Primalsovereign;
import me.karadayi.primalsovereign.item.AcroAxeItem;
import me.karadayi.primalsovereign.item.AcroShieldItem;
import me.karadayi.primalsovereign.item.BonePropBlockItem;
import me.karadayi.primalsovereign.item.UtahraptorPonchoItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/**
 * Item registrations for Primal Sovereign.
 */
public final class ModItems {
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, Primalsovereign.MODID);

    public static final RegistryObject<Item> CRANEO_TRICERATOPS =
            registerPropItem("craneo_triceratops", ModBlocks.CRANEO_TRICERATOPS);
    public static final RegistryObject<Item> COSTILLAR_GIGANTE =
            registerPropItem("costillar_gigante", ModBlocks.COSTILLAR_GIGANTE);
    public static final RegistryObject<Item> HUESOS_SUELTOS =
            registerPropItem("huesos_sueltos", ModBlocks.HUESOS_SUELTOS);
    public static final RegistryObject<Item> VEHICULO_MILITAR_VOLCADO =
            registerPropItem("vehiculo_militar_volcado", ModBlocks.VEHICULO_MILITAR_VOLCADO);
    public static final RegistryObject<Item> PUESTO_COMUNICACIONES_CAIDO =
            registerPropItem("puesto_comunicaciones_caido", ModBlocks.PUESTO_COMUNICACIONES_CAIDO);

    public static final RegistryObject<Item> ACROCANTHOSAURUS_SPAWN_EGG = ITEMS.register(
            "acrocanthosaurus_spawn_egg",
            () -> new ForgeSpawnEggItem(ModEntities.ACROCANTHOSAURUS, 0x3E4632, 0x9E2B25, new Item.Properties())
    );
    public static final RegistryObject<Item> PREHISTORIC_EXPLORER_SPAWN_EGG = ITEMS.register(
            "prehistoric_explorer_spawn_egg",
            () -> new ForgeSpawnEggItem(ModEntities.PREHISTORIC_EXPLORER, 0x5A6642, 0xD8CCB0, new Item.Properties())
    );
    public static final RegistryObject<Item> CYCLOPS_UTAHRAPTOR_SPAWN_EGG = ITEMS.register(
            "cyclops_utahraptor_spawn_egg",
            () -> new ForgeSpawnEggItem(ModEntities.CYCLOPS_UTAHRAPTOR, 0x6E241E, 0x465239, new Item.Properties())
    );
    public static final RegistryObject<Item> UTAHRAPTOR_MINION_SPAWN_EGG = ITEMS.register(
            "utahraptor_minion_spawn_egg",
            () -> new ForgeSpawnEggItem(ModEntities.UTAHRAPTOR_MINION, 0xB5A486, 0x4D5446, new Item.Properties())
    );

    public static final RegistryObject<Item> ACRO_DORSAL_SCALE = ITEMS.register(
            "acro_dorsal_scale",
            () -> new Item(new Item.Properties().rarity(Rarity.UNCOMMON))
    );
    public static final RegistryObject<Item> ACRO_FANG = ITEMS.register(
            "acro_fang",
            () -> new Item(new Item.Properties().rarity(Rarity.UNCOMMON))
    );
    public static final RegistryObject<Item> ACRO_SHIELD = ITEMS.register(
            "acro_shield",
            () -> new AcroShieldItem(new Item.Properties().durability(950).rarity(Rarity.RARE))
    );
    public static final RegistryObject<Item> ACRO_AXE = ITEMS.register(
            "acro_axe",
            () -> new AcroAxeItem(new Item.Properties().durability(2200).rarity(Rarity.RARE))
    );
    public static final RegistryObject<Item> UTAHRAPTOR_FEATHER = ITEMS.register(
            "utahraptor_feather",
            () -> new Item(new Item.Properties().rarity(Rarity.UNCOMMON))
    );
    public static final RegistryObject<Item> UTAHRAPTOR_CLAW = ITEMS.register(
            "utahraptor_claw",
            () -> new Item(new Item.Properties().rarity(Rarity.UNCOMMON))
    );
    public static final RegistryObject<Item> UTAHRAPTOR_PONCHO = ITEMS.register(
            "utahraptor_poncho",
            () -> new UtahraptorPonchoItem(new Item.Properties().rarity(Rarity.RARE))
    );

    private static RegistryObject<Item> registerPropItem(String name, RegistryObject<Block> block) {
        return ITEMS.register(name, () -> new BonePropBlockItem(block.get(), new Item.Properties()));
    }

    public static void register(IEventBus eventBus) {
        ITEMS.register(eventBus);
    }

    private ModItems() {
    }
}
