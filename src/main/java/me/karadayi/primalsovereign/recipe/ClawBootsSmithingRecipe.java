package me.karadayi.primalsovereign.recipe;

import com.google.gson.JsonObject;
import me.karadayi.primalsovereign.item.ClawBootsHelper;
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
 * Custom Smithing Table recipe that fuses a Utahraptor Sickle Claw onto any boots
 * (preserving enchantments, durability, trim, and armor stats):
 * Template slot: String | Base slot: Any Boots | Addition slot: Utahraptor Sickle Claw.
 */
public class ClawBootsSmithingRecipe implements SmithingRecipe {
    private final ResourceLocation id;

    public ClawBootsSmithingRecipe(ResourceLocation id) {
        this.id = id;
    }

    @Override
    public boolean isTemplateIngredient(ItemStack stack) {
        return stack.is(Items.STRING);
    }

    @Override
    public boolean isBaseIngredient(ItemStack stack) {
        return ClawBootsHelper.canFuseOnto(stack);
    }

    @Override
    public boolean isAdditionIngredient(ItemStack stack) {
        return stack.is(ModItems.UTAHRAPTOR_CLAW.get());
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
        if (!ClawBootsHelper.canFuseOnto(base)) {
            return ItemStack.EMPTY;
        }
        ItemStack result = base.copy();
        result.setCount(1);
        result.getOrCreateTag().putBoolean(ClawBootsHelper.TAG_CLAW_BOOTS, true);
        return result;
    }

    @Override
    public ItemStack getResultItem(RegistryAccess registryAccess) {
        ItemStack preview = new ItemStack(Items.NETHERITE_BOOTS);
        preview.getOrCreateTag().putBoolean(ClawBootsHelper.TAG_CLAW_BOOTS, true);
        return preview;
    }

    @Override
    public ResourceLocation getId() {
        return this.id;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ModRecipes.CLAW_BOOTS_SMITHING.get();
    }

    @Override
    public boolean isSpecial() {
        return true;
    }

    public static class Serializer implements RecipeSerializer<ClawBootsSmithingRecipe> {
        @Override
        public ClawBootsSmithingRecipe fromJson(ResourceLocation id, JsonObject json) {
            return new ClawBootsSmithingRecipe(id);
        }

        @Override
        public @Nullable ClawBootsSmithingRecipe fromNetwork(ResourceLocation id, FriendlyByteBuf buf) {
            return new ClawBootsSmithingRecipe(id);
        }

        @Override
        public void toNetwork(FriendlyByteBuf buf, ClawBootsSmithingRecipe recipe) {
        }
    }
}
