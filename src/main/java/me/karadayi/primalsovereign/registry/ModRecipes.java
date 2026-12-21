package me.karadayi.primalsovereign.registry;

import me.karadayi.primalsovereign.Primalsovereign;
import me.karadayi.primalsovereign.recipe.ClawBootsSmithingRecipe;
import me.karadayi.primalsovereign.recipe.PonchoSmithingRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/**
 * Custom recipe serializer registrations for Primal Sovereign.
 */
public final class ModRecipes {
    public static final DeferredRegister<RecipeSerializer<?>> RECIPE_SERIALIZERS =
            DeferredRegister.create(ForgeRegistries.RECIPE_SERIALIZERS, Primalsovereign.MODID);

    public static final RegistryObject<RecipeSerializer<PonchoSmithingRecipe>> PONCHO_SMITHING =
            RECIPE_SERIALIZERS.register("poncho_smithing", PonchoSmithingRecipe.Serializer::new);
    public static final RegistryObject<RecipeSerializer<ClawBootsSmithingRecipe>> CLAW_BOOTS_SMITHING =
            RECIPE_SERIALIZERS.register("claw_boots_smithing", ClawBootsSmithingRecipe.Serializer::new);

    public static void register(IEventBus eventBus) {
        RECIPE_SERIALIZERS.register(eventBus);
    }

    private ModRecipes() {
    }
}
