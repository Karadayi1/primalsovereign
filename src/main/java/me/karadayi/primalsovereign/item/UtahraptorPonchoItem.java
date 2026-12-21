package me.karadayi.primalsovereign.item;

import me.karadayi.primalsovereign.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Utahraptor Feather Poncho: wearable chest garment crafted from Utahraptor feathers
 * and spider string. Can be worn standalone or fused onto any chestplate in the Smithing Table.
 * Holding Space while falling spreads the feathered wings in a T-pose for slow-fall gliding.
 */
public class UtahraptorPonchoItem extends ArmorItem {
    public static final String TAG_PONCHO_GLIDER = "PrimalPonchoGlider";

    private static final String EMPTY_ARMOR_TEXTURE =
            "primalsovereign:textures/models/armor/empty_layer_1.png";

    public static final ArmorMaterial PONCHO_MATERIAL = new ArmorMaterial() {
        @Override
        public int getDurabilityForType(Type type) {
            return 320;
        }

        @Override
        public int getDefenseForType(Type type) {
            return 4;
        }

        @Override
        public int getEnchantmentValue() {
            return 15;
        }

        @Override
        public SoundEvent getEquipSound() {
            return SoundEvents.ARMOR_EQUIP_LEATHER;
        }

        @Override
        public Ingredient getRepairIngredient() {
            return Ingredient.of(ModItems.UTAHRAPTOR_FEATHER.get());
        }

        @Override
        public String getName() {
            return "primalsovereign:utahraptor_poncho";
        }

        @Override
        public float getToughness() {
            return 0.0F;
        }

        @Override
        public float getKnockbackResistance() {
            return 0.0F;
        }
    };

    public UtahraptorPonchoItem(Properties properties) {
        super(PONCHO_MATERIAL, Type.CHESTPLATE, properties);
    }

    @Override
    public String getArmorTexture(ItemStack stack, Entity entity, EquipmentSlot slot, String type) {
        return EMPTY_ARMOR_TEXTURE;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.primalsovereign.utahraptor_poncho.line1")
                .withStyle(ChatFormatting.GOLD));
        tooltip.add(Component.translatable("tooltip.primalsovereign.utahraptor_poncho.line2")
                .withStyle(ChatFormatting.GRAY));
    }

    public static boolean hasPoncho(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        return stack.getItem() instanceof UtahraptorPonchoItem
                || (stack.hasTag() && stack.getTag().getBoolean(TAG_PONCHO_GLIDER));
    }

    public static boolean isWearingPoncho(LivingEntity entity) {
        return entity != null && hasPoncho(entity.getItemBySlot(EquipmentSlot.CHEST));
    }

    public static boolean canFuseOnto(ItemStack base) {
        return !base.isEmpty()
                && base.getItem() instanceof ArmorItem armor
                && armor.getEquipmentSlot() == EquipmentSlot.CHEST
                && !hasPoncho(base);
    }
}
