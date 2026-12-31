package dev.xylonity.tooltipoverhaul.client.screen.config;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;

import static dev.xylonity.tooltipoverhaul.client.screen.config.ConfigMotion.approach;
import static dev.xylonity.tooltipoverhaul.client.screen.config.ConfigScreenStyle.*;
import static dev.xylonity.tooltipoverhaul.client.util.ColorUtils.mixRgb;
import static dev.xylonity.tooltipoverhaul.client.util.ColorUtils.withAlpha;

/**
 * Shared scrollbar geometry and looks
 */
final class ConfigScroll {

    private static final int WIDTH = 3;
    private static final int END_INSET = 4;
    private static final int EDGE_FADE = 12;

    static Geometry fromContent(int top, int bottom, int contentHeight, double scroll) {
        final int viewport = Math.max(0, bottom - top);
        if (viewport == 0 || contentHeight <= viewport) {
            return null;
        }

        final int trackTop = top + END_INSET;
        final int trackBottom = Math.max(trackTop, bottom - END_INSET);
        final int trackHeight = trackBottom - trackTop;
        if (trackHeight == 0) {
            return null;
        }

        int thumb = Math.min(trackHeight, Math.max(16, trackHeight * viewport / contentHeight));
        final double maxScroll = contentHeight - viewport;
        final int thumbTop = trackTop + (int) ((trackHeight - thumb) * Mth.clamp(scroll / maxScroll, 0, 1));
        return new Geometry(trackTop, trackBottom, thumbTop, thumb);
    }

    static double valueFromMouse(double mouseY, Geometry geometry, double maximum) {
        if (geometry == null || geometry.span() <= 0) {
            return 0;
        }

        double progress = (mouseY - geometry.top() - geometry.thumbHeight() / 2.0) / geometry.span();
        return Mth.clamp(progress, 0, 1) * maximum;
    }

    static double valueFromDrag(double mouseY, double dragOffset, Geometry geometry, double maximum) {
        if (geometry == null || geometry.span() <= 0) {
            return 0;
        }

        final double progress = (mouseY - dragOffset - geometry.top()) / geometry.span();
        return Mth.clamp(progress, 0, 1) * maximum;
    }

    static void renderEdges(GuiGraphics graphics, int left, int top, int right, int bottom, double scroll, double maximum) {
        final float above = (float) Mth.clamp(scroll / 14.0, 0.0, 1.0);
        final float below = (float) Mth.clamp((maximum - scroll) / 14.0, 0.0, 1.0);
        if (above > 0.01f) {
            graphics.fillGradient(left, top, right, top + EDGE_FADE, withAlpha(SURFACE, (int) (0xF0 * above)), withAlpha(SURFACE, 0));
        }

        if (below > 0.01f) {
            graphics.fillGradient(left, bottom - EDGE_FADE, right, bottom, withAlpha(SURFACE, 0), withAlpha(SURFACE, (int) (0xF0 * below)));
        }

    }

    static void render(GuiGraphics graphics, int rightEdge, Geometry geometry, float engaged) {
        if (geometry == null) {
            return;
        }

        final int x = rightEdge - 4 - WIDTH;
        if (engaged > 0.01f) {
            rounded(graphics, x, geometry.top(), x + WIDTH, geometry.bottom(), withAlpha(0xFFFFFF, (int) (0x08 * engaged)), 1);
        }

        rounded(graphics, x, geometry.thumbTop(), x + WIDTH, geometry.thumbTop() + geometry.thumbHeight(), opaque(mixRgb(0x34343A, 0x7C7C84, engaged)), 1);
    }

    static boolean isHovered(int rightEdge, Geometry geometry, double mouseX, double mouseY) {
        return geometry != null && mouseX >= rightEdge - SCROLLBAR_ZONE && mouseX < rightEdge && mouseY >= geometry.top() && mouseY < geometry.bottom();
    }

    static final class Scroller {

        private double scroll;
        private double target;
        private int top;
        private int bottom;
        private int rightEdge;
        private int contentHeight;
        private boolean dragging;
        private double dragOffset;
        private float engaged;

        void layout(int top, int bottom, int rightEdge, int contentHeight) {
            this.top = top;
            this.bottom = bottom;
            this.rightEdge = rightEdge;
            this.contentHeight = contentHeight;
            target = Mth.clamp(target, 0, maximum());
            scroll = dragging || Math.abs(target - scroll) < 0.3 ? target : approach((float) scroll, (float) target, 20f);
            scroll = Mth.clamp(scroll, 0, maximum());
        }

        int offset() {
            return (int) scroll;
        }

        boolean scrollable() {
            return geometry() != null;
        }

        private double maximum() {
            return Math.max(0, contentHeight - (bottom - top));
        }

        private Geometry geometry() {
            return fromContent(top, bottom, contentHeight, scroll);
        }

        void scrollBy(double amount) {
            target += amount;
        }

        void jumpTo(double position) {
            target = scroll = position;
        }

        void reveal(int itemTop, int itemBottom) {
            target = Mth.clamp(target, Math.min(itemTop, itemBottom - (bottom - top)), itemTop);
        }

        boolean mouseClicked(double mouseX, double mouseY) {
            final Geometry bar = geometry();
            if (!isHovered(rightEdge, bar, mouseX, mouseY)) {
                return false;
            }

            final boolean onThumb = mouseY >= bar.thumbTop() && mouseY < bar.thumbTop() + bar.thumbHeight();
            dragOffset = onThumb ? mouseY - bar.thumbTop() : bar.thumbHeight() / 2.0;
            dragging = true;
            mouseDragged(mouseY);

            return true;
        }

        boolean mouseDragged(double mouseY) {
            if (dragging) {
                jumpTo(valueFromDrag(mouseY, dragOffset, geometry(), maximum()));
            }

            return dragging;
        }

        void mouseReleased() {
            dragging = false;
        }

        void render(GuiGraphics graphics, int left, int right, int mouseX, int mouseY) {
            final Geometry bar = geometry();
            if (bar == null) {
                dragging = false;
                return;
            }

            final boolean active = dragging || isHovered(rightEdge, bar, mouseX, mouseY);
            engaged = approach(engaged, active ? 1f : 0f, active ? 18f : 8f);
            renderEdges(graphics, left, top, right, bottom, scroll, maximum());
            ConfigScroll.render(graphics, rightEdge, bar, engaged);
        }

    }

    record Geometry(
            int top,
            int bottom,
            int thumbTop,
            int thumbHeight
    ) {

        int span() {
            return bottom - top - thumbHeight;
        }

    }

}
