package me.karadayi.primalsovereign.recipe;

import com.google.gson.JsonObject;
import me.karadayi.primalsovereign.item.UtahraptorPonchoItem;
import me.karadayi.primalsovereign.registry.ModItems;
import me.karadayi.primalsovereign.registry.ModRecipes;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.SmithingRecipe;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 * Custom Smithing Table recipe that fuses a {@link UtahraptorPonchoItem} onto any
 * chestplate (preserving enchantments, durability, trim, and armor stats):
 * Template slot: String | Base slot: Any Chestplate | Addition slot: Utahraptor Feather Poncho.
 */
public class PonchoSmithingRecipe implements SmithingRecipe {
    private final ResourceLocation id;

    public PonchoSmithingRecipe(ResourceLocation id) {
        this.id = id;
    }

    @Override
    public boolean isTemplateIngredient(ItemStack stack) {
        return stack.is(Items.STRING);
    }

    @Override
    public boolean isBaseIngredient(ItemStack stack) {
        return UtahraptorPonchoItem.canFuseOnto(stack);
    }

    @Override
    public boolean isAdditionIngredient(ItemStack stack) {
        return stack.is(ModItems.UTAHRAPTOR_PONCHO.get());
    }

    @Override
    public boolean matches(Container container, Level level) {
        return isTemplateIngredient(container.getItem(0))
                && isBaseIngredient(container.getItem(1))
                && isAdditionIngredient(container.getItem(2));
    }

    @Override
    public ItemStack assemble(Container container, RegistryAccess registryAccess) {
        ItemStack base = container.getItem(1);
        if (!UtahraptorPonchoItem.canFuseOnto(base)) {
            return ItemStack.EMPTY;
        }
        ItemStack result = base.copy();
        result.setCount(1);
        result.getOrCreateTag().putBoolean(UtahraptorPonchoItem.TAG_PONCHO_GLIDER, true);
        return result;
    }

    @Override
    public ItemStack getResultItem(RegistryAccess registryAccess) {
        ItemStack preview = new ItemStack(Items.NETHERITE_CHESTPLATE);
        preview.getOrCreateTag().putBoolean(UtahraptorPonchoItem.TAG_PONCHO_GLIDER, true);
        return preview;
    }

    @Override
    public ResourceLocation getId() {
        return this.id;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ModRecipes.PONCHO_SMITHING.get();
    }

    @Override
    public boolean isSpecial() {
        return true;
    }

    public static class Serializer implements RecipeSerializer<PonchoSmithingRecipe> {
        @Override
        public PonchoSmithingRecipe fromJson(ResourceLocation id, JsonObject json) {
            return new PonchoSmithingRecipe(id);
        }

        @Override
        public @Nullable PonchoSmithingRecipe fromNetwork(ResourceLocation id, FriendlyByteBuf buf) {
            return new PonchoSmithingRecipe(id);
        }

        @Override
        public void toNetwork(FriendlyByteBuf buf, PonchoSmithingRecipe recipe) {
        }
    }
}
