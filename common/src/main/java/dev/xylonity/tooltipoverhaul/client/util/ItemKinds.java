package dev.xylonity.tooltipoverhaul.client.util;

import net.minecraft.core.component.DataComponents;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlot.Type;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.equipment.Equippable;
import org.jetbrains.annotations.Nullable;

public final class ItemKinds {
    private ItemKinds() {
    }

    @Nullable
    public static EquipmentSlot equipmentSlot(ItemStack stack) {
        Equippable equippable = (Equippable)stack.get(DataComponents.EQUIPPABLE);
        return equippable == null ? null : equippable.slot();
    }

    public static boolean isArmor(ItemStack stack) {
        EquipmentSlot slot = equipmentSlot(stack);
        return slot != null && slot.getType() == Type.HUMANOID_ARMOR;
    }

    public static boolean isTiered(ItemStack stack) {
        return stack.is(ItemTags.SWORDS) || stack.is(ItemTags.AXES) || stack.is(ItemTags.PICKAXES) || stack.is(ItemTags.SHOVELS) || stack.is(ItemTags.HOES);
    }
}
