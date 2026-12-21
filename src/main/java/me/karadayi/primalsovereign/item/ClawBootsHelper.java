package me.karadayi.primalsovereign.item;

import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;

/**
 * Helper utilities for boots upgraded with Utahraptor Sickle Claws in the Smithing Table.
 */
public final class ClawBootsHelper {
    public static final String TAG_CLAW_BOOTS = "PrimalClawBoots";

    private ClawBootsHelper() {
    }

    public static boolean hasClawBoots(ItemStack stack) {
        return !stack.isEmpty() && stack.hasTag() && stack.getTag().getBoolean(TAG_CLAW_BOOTS);
    }

    public static boolean isWearingClawBoots(LivingEntity entity) {
        return entity != null && hasClawBoots(entity.getItemBySlot(EquipmentSlot.FEET));
    }

    public static boolean canFuseOnto(ItemStack base) {
        return !base.isEmpty()
                && base.getItem() instanceof ArmorItem armor
                && armor.getEquipmentSlot() == EquipmentSlot.FEET
                && !hasClawBoots(base);
    }
}
