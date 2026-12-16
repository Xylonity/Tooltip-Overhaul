package dev.xylonity.tooltipoverhaul.mixin;

import dev.xylonity.tooltipoverhaul.client.util.TooltipLinesContext;
import dev.xylonity.tooltipoverhaul.compat.emi.EmiStackContext;
import java.util.List;
import java.util.Optional;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipPositioner;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({GuiGraphicsExtractor.class})
public class GuiGraphicsItemTooltipMixin {
    @Shadow
    @Nullable
    private Runnable deferredTooltip;
    @Unique
    @Nullable
    private Runnable tooltipoverhaul$previousTooltip;

    @Inject(
        method = {"setTooltipForNextFrame(Lnet/minecraft/client/gui/Font;Lnet/minecraft/world/item/ItemStack;II)V"},
        at = {@At("HEAD")}
    )
    private void tooltipoverhaul$captureStack(Font font, ItemStack stack, int mouseX, int mouseY, CallbackInfo ci) {
        EmiStackContext.set(stack);
    }

    @Inject(
        method = {"setTooltipForNextFrame(Lnet/minecraft/client/gui/Font;Lnet/minecraft/world/item/ItemStack;II)V"},
        at = {@At("RETURN")}
    )
    private void tooltipoverhaul$clearStack(Font font, ItemStack stack, int mouseX, int mouseY, CallbackInfo ci) {
        EmiStackContext.clear();
    }

    @Inject(
        method = {"setTooltipForNextFrame(Lnet/minecraft/client/gui/Font;Ljava/util/List;Ljava/util/Optional;IILnet/minecraft/resources/Identifier;Z)V"},
        at = {@At("HEAD")}
    )
    private void tooltipoverhaul$captureLinesStack(
        Font font, List<Component> lines, Optional<TooltipComponent> image, int mouseX, int mouseY, @Nullable Identifier style, boolean extraSpaceAfterFirstLine, CallbackInfo ci
    ) {
        TooltipLinesContext.begin(lines);
    }

    @Inject(
        method = {"setTooltipForNextFrame(Lnet/minecraft/client/gui/Font;Ljava/util/List;Ljava/util/Optional;IILnet/minecraft/resources/Identifier;Z)V"},
        at = {@At("RETURN")}
    )
    private void tooltipoverhaul$clearLinesStack(
        Font font, List<Component> lines, Optional<TooltipComponent> image, int mouseX, int mouseY, @Nullable Identifier style, boolean extraSpaceAfterFirstLine, CallbackInfo ci
    ) {
        TooltipLinesContext.clear();
    }

    @Inject(
        method = {"setTooltipForNextFrameInternal(Lnet/minecraft/client/gui/Font;Ljava/util/List;IILnet/minecraft/client/gui/screens/inventory/tooltip/ClientTooltipPositioner;Lnet/minecraft/resources/Identifier;ZZ)V"},
        at = {@At("HEAD")}
    )
    private void tooltipoverhaul$rememberQueued(
        Font font,
        List<ClientTooltipComponent> lines,
        int xo,
        int yo,
        ClientTooltipPositioner positioner,
        @Nullable Identifier style,
        boolean replaceExisting,
        boolean extraSpaceAfterFirstLine,
        CallbackInfo ci
    ) {
        this.tooltipoverhaul$previousTooltip = this.deferredTooltip;
    }

    @Inject(
        method = {"setTooltipForNextFrameInternal(Lnet/minecraft/client/gui/Font;Ljava/util/List;IILnet/minecraft/client/gui/screens/inventory/tooltip/ClientTooltipPositioner;Lnet/minecraft/resources/Identifier;ZZ)V"},
        at = {@At("RETURN")}
    )
    private void tooltipoverhaul$attachContext(
        Font font,
        List<ClientTooltipComponent> lines,
        int xo,
        int yo,
        ClientTooltipPositioner positioner,
        @Nullable Identifier style,
        boolean replaceExisting,
        boolean extraSpaceAfterFirstLine,
        CallbackInfo ci
    ) {
        Runnable queued = this.deferredTooltip;
        if (queued != null && queued != this.tooltipoverhaul$previousTooltip) {
            this.tooltipoverhaul$previousTooltip = null;
            ItemStack linesStack = TooltipLinesContext.peek();
            ItemStack emiStack = EmiStackContext.get();
            this.deferredTooltip = () -> {
                ItemStack previousEmi = EmiStackContext.get();
                TooltipLinesContext.set(linesStack);
                EmiStackContext.set(emiStack);

                try {
                    queued.run();
                } finally {
                    TooltipLinesContext.clear();
                    EmiStackContext.set(previousEmi);
                }
            };
        } else {
            this.tooltipoverhaul$previousTooltip = null;
        }
    }
}
