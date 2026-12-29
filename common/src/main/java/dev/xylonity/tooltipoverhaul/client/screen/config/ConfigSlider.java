package dev.xylonity.tooltipoverhaul.client.screen.config;

import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import org.lwjgl.glfw.GLFW;

import java.util.Locale;

import static dev.xylonity.tooltipoverhaul.client.screen.config.ConfigMotion.approach;
import static dev.xylonity.tooltipoverhaul.client.screen.config.ConfigScreenStyle.*;
import static dev.xylonity.tooltipoverhaul.client.util.ColorUtils.mixRgb;

final class ConfigSlider extends AbstractWidget {

    private static final int TRACK_LENGTH = 104;
    private static final int TRACK_GAP = 7;
    private static final int KNOB_WIDTH = 8;
    private static final int KNOB_HEIGHT = 12;

    private static final int[] VALUE_WIDTHS = { 31, 37, 49, 64 };

    private final double min;
    private final double max;
    private final int valueWidth;
    private double value;
    private final boolean integerMode;
    private final int accent;
    private boolean dragging;
    private float activeAnimation;
    private float valueAnimation;
    private float grabAnimation;
    private float shownFraction = Float.NaN;
    private boolean editing;
    private String editBuffer = "";

    ConfigSlider(int x, int y, int width, int height, double min, double max, double value, boolean integerMode, int accent) {
        super(x, y, width, height, Component.empty());
        this.min = min;
        this.max = max;
        this.value = Math.max(min, Math.min(max, value));
        this.integerMode = integerMode;
        this.accent = accent;
        this.valueWidth = valueWidth(min, max, integerMode);
    }

    static int preferredWidth(double min, double max, boolean integerMode) {
        return TRACK_LENGTH + TRACK_GAP + valueWidth(min, max, integerMode);
    }

    private static int valueWidth(double min, double max, boolean integerMode) {
        final Font font = Minecraft.getInstance().font;
        final int widest = Math.max(font.width(formatWidest(min, integerMode)), font.width(formatWidest(max, integerMode)));
        for (final int size : VALUE_WIDTHS) {
            if (widest + 10 <= size) {
                return size;
            }

        }

        return VALUE_WIDTHS[VALUE_WIDTHS.length - 1];
    }

    private static String formatWidest(double value, boolean integerMode) {
        return integerMode ? String.valueOf(Math.round(value)) : String.format(Locale.ROOT, "%.3f", value);
    }

    private int trackLeft() {
        return getX() + KNOB_WIDTH / 2;
    }

    private int trackRight() {
        return Math.max(trackLeft() + 1, valueLeft() - TRACK_GAP - KNOB_WIDTH / 2);
    }

    private int valueLeft() {
        return getX() + width - valueWidth;
    }

    /**
     * Right click types a value too, the same as clicking its box
     */
    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 1 && active && visible && clicked(mouseX, mouseY)) {
            if (!editing) {
                editing = true;
                editBuffer = formatCurrent();
            }

            return true;
        }

        return super.mouseClicked(mouseX, mouseY, button);
    }

    boolean isEditing() {
        return editing;
    }

    double getValueRaw() {
        return integerMode ? Math.round(value) : value;
    }

    boolean differsFrom(double other) {
        return Math.abs(value - other) >= 0.0001;
    }

    void setValueRaw(double value) {
        this.value = Math.max(min, Math.min(max, value));
    }

    private double fraction() {
        return max <= min ? 0 : (value - min) / (max - min);
    }

    private void updateFromMouse(double mouseX) {
        final double progress = Math.max(0, Math.min(1, (mouseX - trackLeft()) / (trackRight() - trackLeft())));
        value = min + progress * (max - min);
        if (integerMode) {
            value = Math.round(value);
        }

    }

    @Override
    public void onClick(double mouseX, double mouseY) {
        if (editing) {
            commitEdit();
        }
        else if (mouseX >= valueLeft() || Screen.hasControlDown() && Screen.hasShiftDown()) {
            editing = true;
            editBuffer = formatCurrent();
        }
        else {
            dragging = true;
            updateFromMouse(mouseX);
        }

    }

    @Override
    protected void onDrag(double mouseX, double mouseY, double deltaX, double deltaY) {
        if (dragging) {
            updateFromMouse(mouseX);
        }

    }

    @Override
    public void onRelease(double mouseX, double mouseY) {
        dragging = false;
    }

    @Override
    public void setFocused(boolean focused) {
        super.setFocused(focused);
        if (!focused && editing) {
            commitEdit();
        }

    }

    @Override
    public boolean keyPressed(int key, int scanCode, int modifiers) {
        if (!editing) {
            return false;
        }

        if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
            commitEdit();
        }
        else if (key == GLFW.GLFW_KEY_ESCAPE) {
            editing = false;
        }
        else if (key == GLFW.GLFW_KEY_BACKSPACE) {
            if (!editBuffer.isEmpty()) {
                editBuffer = editBuffer.substring(0, editBuffer.length() - 1);
            }

        }
        else {
            return false;
        }

        return true;
    }

    @Override
    public boolean charTyped(char character, int modifiers) {
        if (!editing) {
            return false;
        }

        if (Character.isDigit(character) || character == '-' || !integerMode && (character == '.' || character == ',')) {
            editBuffer += character == ',' ? '.' : character;
        }

        return true;
    }

    private void commitEdit() {
        editing = false;
        try {
            setValueRaw(Double.parseDouble(editBuffer.trim()));
            if (integerMode) {
                value = Math.round(value);
            }

        }
        catch (NumberFormatException ignored) {
            ;;
        }

    }

    private String formatCurrent() {
        if (integerMode) {
            return String.valueOf((long) getValueRaw());
        }

        final double raw = getValueRaw();
        if (raw == Math.floor(raw) && !Double.isInfinite(raw)) {
            return String.valueOf((long) raw);
        }

        return String.format(Locale.ROOT, "%.6f", raw).replaceAll("0+$", "").replaceAll("\\.$", "");
    }

    private String formatShown() {
        if (integerMode) {
            return String.valueOf((long) getValueRaw());
        }

        return String.format(Locale.ROOT, "%.3f", getValueRaw()).replaceAll("0+$", "").replaceAll("\\.$", "");
    }

    @Override
    protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        final boolean onTrack = isHovered() && mouseX < valueLeft() - TRACK_GAP / 2;
        final boolean onValue = isHovered() && mouseX >= valueLeft();
        activeAnimation = approach(activeAnimation, onTrack || dragging ? 1f : 0f, onTrack || dragging ? 16f : 8f);
        valueAnimation = approach(valueAnimation, onValue || editing ? 1f : 0f, 16f);
        grabAnimation = approach(grabAnimation, dragging ? 1f : onTrack ? 0.5f : 0f, 18f);

        final float target = (float) fraction();
        shownFraction = Float.isNaN(shownFraction) ? target : approach(shownFraction, target, dragging ? 45f : 14f);

        renderValueBox(graphics);
        renderTrack(graphics);
    }

    private void renderValueBox(GuiGraphics graphics) {
        final Font font = Minecraft.getInstance().font;
        final int x0 = valueLeft();
        final int y0 = getY();
        final int x1 = getX() + width;
        final int y1 = y0 + height;
        final int border = editing ? accent : mixRgb(INPUT_BORDER, FIELD_BORDER_HOVER, valueAnimation);
        frame(graphics, x0, y0, x1, y1, opaque(mixRgb(INPUT, INPUT_HOVER, valueAnimation)), opaque(border), 1);

        final String text = editing ? editBuffer + "_" : formatShown();
        final String drawn = editing && (Util.getMillis() / 400L) % 2 != 0 ? editBuffer : text;
        final int textColor = editing ? 0xFFFFFF : mixRgb(0xC8C8CE, 0xFFFFFF, Math.max(activeAnimation, valueAnimation));
        ConfigMotion.enableScissor(graphics, x0 + 1, y0 + 1, x1 - 1, y1 - 1);
        graphics.drawString(font, drawn, x0 + (valueWidth - font.width(text) + 1) / 2, y0 + (height - font.lineHeight) / 2 + 1, opaque(textColor), false);
        graphics.disableScissor();
    }

    private void renderTrack(GuiGraphics graphics) {
        final int x0 = getX();
        final int left = trackLeft();
        final int right = trackRight();
        final int middle = getY() + height / 2;
        final int groove = mixRgb(INPUT_BORDER, FIELD_BORDER_HOVER, activeAnimation);
        frame(graphics, x0, middle - 2, right + KNOB_WIDTH / 2, middle + 2, opaque(INPUT), opaque(groove), 1);

        final float knobCenter = left + shownFraction * (right - left);
        final int fillRight = Math.round(knobCenter);
        final int fillColor = mixRgb(ROW, accent, 0.72f + 0.28f * activeAnimation);
        rounded(graphics, x0, middle - 2, fillRight, middle + 2, opaque(fillColor), 1);

        final long steps = integerMode ? Math.round(max - min) : 0L;
        if (steps >= 2 && steps <= 12) {
            for (int i = 1; i < steps; i++) {
                final int tickX = Math.round(left + (float) i / steps * (right - left));
                graphics.fill(tickX, middle - 1, tickX + 1, middle + 1, opaque(tickX < fillRight ? mixRgb(fillColor, BACKGROUND, 0.35f) : groove));
            }

        }

        final float held = Math.max(0f, grabAnimation * 2f - 1f);
        final int knobWidth = KNOB_WIDTH + Math.round(2f * Math.min(1f, grabAnimation * 2f));
        final int knobHeight = KNOB_HEIGHT + Math.round(2f * held);
        final float exactX = knobCenter - knobWidth / 2f;
        final int knobX = Mth.floor(exactX);
        final int knobY = getY() + (height - knobHeight) / 2;

        graphics.pose().pushPose();

        graphics.pose().translate(exactX - knobX, 0f, 0f);
        frame(graphics, knobX, knobY, knobX + knobWidth, knobY + knobHeight, opaque(mixRgb(0xB0B0B7, 0xFFFFFF, Math.max(activeAnimation * 0.6f, held))), opaque(mixRgb(mixRgb(0x3E3E46, 0x56565F, activeAnimation), accent, held)), 1);

        graphics.pose().popPose();
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
        ;;
    }

}