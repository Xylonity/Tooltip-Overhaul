package dev.xylonity.tooltipoverhaul.mixin;

import dev.xylonity.tooltipoverhaul.util.ITooltipOverhaulItemAware;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(
    value = {GuiGraphicsExtractor.class},
    priority = 1
)
public class GuiGraphicsItemMixin implements ITooltipOverhaulItemAware {
    @Unique
    private ItemStack tooltipsOverhaul$currentItemStack = ItemStack.EMPTY;

    @Override
    public ItemStack tooltipsOverhaul$hoveredItem() {
        return this.tooltipsOverhaul$currentItemStack;
    }

    @Override
    public void tooltipsOverhaul$setHoveredItem(ItemStack stack) {
        this.tooltipsOverhaul$currentItemStack = stack == null ? ItemStack.EMPTY : stack;
    }
}
