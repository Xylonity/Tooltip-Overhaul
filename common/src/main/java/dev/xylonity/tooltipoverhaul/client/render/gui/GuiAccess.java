package dev.xylonity.tooltipoverhaul.client.render.gui;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import org.jetbrains.annotations.Nullable;

public interface GuiAccess {
    GuiRenderState tooltipoverhaul$renderState();

    @Nullable
    ScreenRectangle tooltipoverhaul$scissor();

    static GuiAccess of(GuiGraphicsExtractor graphics) {
        return (GuiAccess)graphics;
    }

    static GuiRenderState renderState(GuiGraphicsExtractor graphics) {
        return of(graphics).tooltipoverhaul$renderState();
    }

    @Nullable
    static ScreenRectangle scissor(GuiGraphicsExtractor graphics) {
        return of(graphics).tooltipoverhaul$scissor();
    }

    @Nullable
    static ScreenRectangle scissor(GuiGraphicsExtractor graphics, @Nullable ScreenRectangle extra) {
        ScreenRectangle current = scissor(graphics);
        if (extra == null) {
            return current;
        } else if (current == null) {
            return extra;
        } else {
            ScreenRectangle intersection = current.intersection(extra);
            return intersection == null ? ScreenRectangle.empty() : intersection;
        }
    }
}
