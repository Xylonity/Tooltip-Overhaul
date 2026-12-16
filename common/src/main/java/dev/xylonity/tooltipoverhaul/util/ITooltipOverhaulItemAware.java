package dev.xylonity.tooltipoverhaul.util;

import net.minecraft.world.item.ItemStack;

public interface ITooltipOverhaulItemAware {

    ItemStack tooltipsOverhaul$hoveredItem();

    void tooltipsOverhaul$setHoveredItem(ItemStack stack);

}