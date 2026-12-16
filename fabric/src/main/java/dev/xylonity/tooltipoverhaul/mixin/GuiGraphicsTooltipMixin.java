package dev.xylonity.tooltipoverhaul.mixin;

import dev.xylonity.tooltipoverhaul.client.render.TooltipRenderHook;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipPositioner;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(
    value = {GuiGraphicsExtractor.class},
    priority = 1500
)
public class GuiGraphicsTooltipMixin {
    private static final String TOOLTIP = "tooltip(Lnet/minecraft/client/gui/Font;Ljava/util/List;IILnet/minecraft/client/gui/screens/inventory/tooltip/ClientTooltipPositioner;Lnet/minecraft/resources/Identifier;Z)V";

    @Inject(
        method = {"tooltip(Lnet/minecraft/client/gui/Font;Ljava/util/List;IILnet/minecraft/client/gui/screens/inventory/tooltip/ClientTooltipPositioner;Lnet/minecraft/resources/Identifier;Z)V"},
        at = {@At("HEAD")},
        cancellable = true
    )
    private void tooltipoverhaul$coreRenderCall(
        Font font,
        List<ClientTooltipComponent> components,
        int mouseX,
        int mouseY,
        ClientTooltipPositioner positioner,
        @Nullable Identifier style,
        boolean extraSpaceAfterFirstLine,
        CallbackInfo ci
    ) {
        TooltipRenderHook.onTooltip((GuiGraphicsExtractor)(Object)this, font, components, mouseX, mouseY, positioner, ItemStack.EMPTY, ci);
    }

    @Inject(
        method = {"tooltip(Lnet/minecraft/client/gui/Font;Ljava/util/List;IILnet/minecraft/client/gui/screens/inventory/tooltip/ClientTooltipPositioner;Lnet/minecraft/resources/Identifier;Z)V"},
        at = {@At("RETURN")}
    )
    private void tooltipoverhaul$clearHovered(
        Font font,
        List<ClientTooltipComponent> components,
        int mouseX,
        int mouseY,
        ClientTooltipPositioner positioner,
        @Nullable Identifier style,
        boolean extraSpaceAfterFirstLine,
        CallbackInfo ci
    ) {
        TooltipRenderHook.onTooltipEnd((GuiGraphicsExtractor)(Object)this);
    }
}
