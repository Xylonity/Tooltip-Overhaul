package dev.xylonity.tooltipoverhaul.client.render;

import dev.xylonity.tooltipoverhaul.TooltipOverhaul;
import dev.xylonity.tooltipoverhaul.client.util.EquippedContextCalculator;
import dev.xylonity.tooltipoverhaul.client.util.TextUtils;
import dev.xylonity.tooltipoverhaul.client.util.TooltipLinesContext;
import dev.xylonity.tooltipoverhaul.client.util.TooltipScrollState;
import dev.xylonity.tooltipoverhaul.config.TooltipsConfig;
import dev.xylonity.tooltipoverhaul.mixin.AbstractContainerScreenMixin;
import dev.xylonity.tooltipoverhaul.util.ITooltipOverhaulItemAware;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipPositioner;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

public final class TooltipRenderHook {
    private static int depth = 0;

    private TooltipRenderHook() {
    }

    public static void onTooltip(
        GuiGraphicsExtractor graphics,
        Font font,
        List<ClientTooltipComponent> components,
        int mouseX,
        int mouseY,
        ClientTooltipPositioner tooltipPositioner,
        ItemStack loaderStack,
        CallbackInfo ci
    ) {
        ITooltipOverhaulItemAware hovered = (ITooltipOverhaulItemAware)graphics;
        ItemStack linesStack = TooltipLinesContext.consume();
        ItemStack previousHovered = hovered.tooltipsOverhaul$hoveredItem();
        hovered.tooltipsOverhaul$setHoveredItem(
            !linesStack.isEmpty()
                ? linesStack
                : (!loaderStack.isEmpty() ? loaderStack : TooltipOverhaul.PLATFORM.getHoveredItem(graphics, components, mouseX, mouseY))
        );
        boolean isNested = depth > 0;
        float previousCounter = TooltipRenderer.COUNTER;
        float previousIconCounter = TooltipRenderer.ICON_COUNTER;
        TooltipScrollState.Snapshot previousScroll = TooltipScrollState.snapshot();
        depth++;

        try {
            render(graphics, font, components, mouseX, mouseY, tooltipPositioner, ci);
        } finally {
            depth--;
            if (isNested) {
                TooltipRenderer.COUNTER = previousCounter;
                TooltipRenderer.ICON_COUNTER = previousIconCounter;
                TooltipScrollState.restore(previousScroll);
            }

            if (ci.isCancelled()) {
                hovered.tooltipsOverhaul$setHoveredItem(isNested ? previousHovered : ItemStack.EMPTY);
            }
        }
    }

    public static void onTooltipEnd(GuiGraphicsExtractor graphics) {
        ((ITooltipOverhaulItemAware)graphics).tooltipsOverhaul$setHoveredItem(ItemStack.EMPTY);
    }

    private static void render(
        GuiGraphicsExtractor graphics,
        Font font,
        List<ClientTooltipComponent> components,
        int mouseX,
        int mouseY,
        ClientTooltipPositioner tooltipPositioner,
        CallbackInfo ci
    ) {
        int screenWidth = Minecraft.getInstance().getWindow().getGuiScaledWidth();
        int screenHeight = Minecraft.getInstance().getWindow().getGuiScaledHeight();
        ItemStack stack = ((ITooltipOverhaulItemAware)graphics).tooltipsOverhaul$hoveredItem();
        calculateCounterValue(stack);
        TooltipContext equippedStackContext = EquippedContextCalculator.from(
            graphics, font, mouseX, mouseY, tooltipPositioner, stack, screenWidth, screenHeight
        );
        TooltipRenderer equippedStackRenderer = new TooltipRenderer(equippedStackContext);
        List<ClientTooltipComponent> componentList;
        if (equippedStackContext != null) {
            componentList = TextUtils.getTooltipComponentsFrom(stack, font, screenWidth, 2.2F);
        } else {
            componentList = TooltipOverhaul.PLATFORM
                .gatherTooltipComponents(graphics, stack, components, font, mouseX, mouseY, screenWidth, screenHeight, tooltipPositioner);
        }

        TooltipContext context = new TooltipContext(graphics, font, componentList, mouseX, mouseY, screenWidth, screenHeight, tooltipPositioner, stack, true);
        TooltipRenderer renderer = new TooltipRenderer(context);
        if (equippedStackContext != null) {
            context.setOtherTooltipContext(equippedStackContext);
            equippedStackContext.setOtherTooltipContext(context);
        }

        equippedStackRenderer.init();
        renderer.init();
        if (equippedStackContext != null) {
            equippedStackRenderer.adjustLayout();
            renderer.adjustLayout();
        }

        if (renderer.canRender()
            && TooltipOverhaul.PLATFORM
                .fireRenderTooltipPre(graphics, stack, componentList, font, mouseX, mouseY, screenWidth, screenHeight, tooltipPositioner)) {
            ci.cancel();
        } else {
            if (renderer.render()) {
                if (equippedStackContext != null) {
                    equippedStackRenderer.render();
                }

                ci.cancel();
            }
        }
    }

    private static void calculateCounterValue(ItemStack stack) {
        float delay = Math.max(0.0F, TooltipsConfig.TOOLTIP_APPEAR_DELAY);
        TooltipHoverTracker.Timing timing = TooltipHoverTracker.timing(stack, hoveredSlot(), delay, !TooltipsConfig.TOOLTIP_ANIMATE_ON_SWITCH);
        TooltipRenderer.COUNTER = timing.tooltipSeconds();
        TooltipRenderer.ICON_COUNTER = timing.iconSeconds();
    }

    @Nullable
    private static Slot hoveredSlot() {
        if (Minecraft.getInstance().gui.screen() instanceof AbstractContainerScreen<?> container) {
            try {
                return ((AbstractContainerScreenMixin)container).tooltipoverhaul$getHoveredSlot();
            } catch (Throwable var2) {
            }
        }

        return null;
    }
}
