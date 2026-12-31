package dev.xylonity.tooltipoverhaul.client.screen.config;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

import static dev.xylonity.tooltipoverhaul.client.screen.config.ConfigMotion.approach;
import static dev.xylonity.tooltipoverhaul.client.screen.config.ConfigScreenStyle.*;
import static dev.xylonity.tooltipoverhaul.client.util.ColorUtils.mixRgb;

final class ToggleButton extends AbstractWidget {

    private static final int KNOB_WIDTH = 10;
    private static final int PADDING = 3;

    private boolean toggled;
    private float hoverAnimation;
    private final ConfigMotion.Spring knob = new ConfigMotion.Spring();
    private final int accent;
    private final Runnable onChange;

    ToggleButton(boolean initial, int accent) {
        this(initial, accent, () -> { });
    }

    ToggleButton(boolean initial, int accent, Runnable onChange) {
        super(0, 0, 30, 16, Component.empty());
        toggled = initial;
        knob.snap(initial ? 1f : 0f);
        this.accent = accent;
        this.onChange = onChange;
    }

    boolean isToggled() {
        return toggled;
    }

    void setToggled(boolean toggled) {
        this.toggled = toggled;
    }

    @Override
    public void onClick(double mouseX, double mouseY) {
        toggled = !toggled;
        onChange.run();
    }

    @Override
    protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        hoverAnimation = approach(hoverAnimation, isHovered() ? 1f : 0f, isHovered() ? 16f : 8f);

        final float position = knob.update(toggled ? 1f : 0f, 260f, 0.55f);
        final float on = Mth.clamp(position, 0f, 1f);
        final int x0 = getX();
        final int y0 = getY();
        final int y1 = y0 + getHeight();

        final int offTrack = mixRgb(FIELD, FIELD_HOVER, hoverAnimation);
        final int offBorder = mixRgb(FIELD_BORDER, FIELD_BORDER_HOVER, hoverAnimation);
        final int onTrack = mixRgb(mixRgb(ROW, accent, 0.55f), accent, 0.12f * hoverAnimation);
        final int onBorder = mixRgb(onTrack, accent, 0.55f);
        frame(graphics, x0, y0, x0 + getWidth(), y1, opaque(mixRgb(offTrack, onTrack, on)), opaque(mixRgb(offBorder, onBorder, on)), 1);

        //bounce at the end
        final int travel = getWidth() - PADDING * 2 - KNOB_WIDTH;
        final float pressed = Math.abs(position - on) * travel;
        final float stretch = pressed > 0f ? 0f : Math.min(3f, Math.abs(knob.velocity) * 0.3f);
        final int knobWidth = Math.round(KNOB_WIDTH + stretch - Math.min(3f, pressed * 1.5f));
        final boolean anchoredRight = position > 1f || position >= 0f && knob.velocity > 0f;
        final float exactX = x0 + PADDING + on * travel + (anchoredRight ? KNOB_WIDTH - knobWidth : 0f);
        final int knobX = Mth.floor(exactX);

        graphics.pose().pushPose();
        graphics.pose().translate(exactX - knobX, 0f, 0f);
        rounded(graphics, knobX, y0 + PADDING, knobX + knobWidth, y1 - PADDING, opaque(mixRgb(0x8E8E96, 0xFFFFFF, on)), 1);
        graphics.pose().popPose();
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
        ;;
    }

}
