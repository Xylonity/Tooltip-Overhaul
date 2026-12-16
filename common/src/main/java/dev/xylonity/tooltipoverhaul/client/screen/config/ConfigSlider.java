package dev.xylonity.tooltipoverhaul.client.screen.config;

import com.mojang.blaze3d.platform.InputConstants;
import dev.xylonity.tooltipoverhaul.client.util.ColorUtils;
import dev.xylonity.tooltipoverhaul.client.util.GuiInput;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;

final class ConfigSlider extends AbstractWidget {
    private final double min;
    private final double max;
    private double value;
    private final boolean integerMode;
    private final int accent;
    private boolean dragging;
    private float activeAnimation;
    private boolean editing;
    private String editBuffer = "";

    ConfigSlider(int x, int y, int width, int height, double min, double max, double value, boolean integerMode, int accent) {
        super(x, y, width, height, Component.empty());
        this.min = min;
        this.max = max;
        this.value = Math.max(min, Math.min(max, value));
        this.integerMode = integerMode;
        this.accent = accent;
        this.setTooltip(Tooltip.create(Component.translatable("tooltipoverhaul.config.slider_hint")));
    }

    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mouseX = event.x();
        double mouseY = event.y();
        int button = event.button();
        if (button == InputConstants.MOUSE_BUTTON_RIGHT && this.active && this.visible && this.isMouseOver(mouseX, mouseY)) {
            if (!this.editing) {
                this.editing = true;
                this.editBuffer = this.formatCurrent();
            }

            return true;
        } else {
            return super.mouseClicked(event, doubleClick);
        }
    }

    double getValueRaw() {
        return this.integerMode ? Math.round(this.value) : this.value;
    }

    void setValueRaw(double value) {
        this.value = Math.max(this.min, Math.min(this.max, value));
    }

    private double fraction() {
        return this.max <= this.min ? 0.0 : (this.value - this.min) / (this.max - this.min);
    }

    private void updateFromMouse(double mouseX) {
        double progress = Math.max(0.0, Math.min(1.0, (mouseX - this.getX()) / this.getWidth()));
        this.value = this.min + progress * (this.max - this.min);
        if (this.integerMode) {
            this.value = Math.round(this.value);
        }
    }

    public void onClick(MouseButtonEvent event, boolean doubleClick) {
        double mouseX = event.x();
        double mouseY = event.y();
        if (this.editing) {
            this.commitEdit();
        } else if (GuiInput.hasControlDown() && GuiInput.hasShiftDown()) {
            this.editing = true;
            this.editBuffer = this.formatCurrent();
        } else {
            this.dragging = true;
            this.updateFromMouse(mouseX);
        }
    }

    protected void onDrag(MouseButtonEvent event, double deltaX, double deltaY) {
        double mouseX = event.x();
        double mouseY = event.y();
        if (this.dragging) {
            this.updateFromMouse(mouseX);
        }
    }

    public void onRelease(MouseButtonEvent event) {
        double mouseX = event.x();
        double mouseY = event.y();
        this.dragging = false;
    }

    public void setFocused(boolean focused) {
        super.setFocused(focused);
        if (!focused && this.editing) {
            this.commitEdit();
        }
    }

    public boolean keyPressed(KeyEvent event) {
        int key = event.key();
        int scanCode = event.keycode();
        int modifiers = event.modifiers();
        if (!this.editing) {
            return false;
        } else {
            if (key == InputConstants.KEY_RETURN || key == InputConstants.KEY_NUMPADENTER) {
                this.commitEdit();
            } else if (key == InputConstants.KEY_ESCAPE) {
                this.editing = false;
            } else {
                if (key != InputConstants.KEY_BACKSPACE) {
                    return false;
                }

                if (!this.editBuffer.isEmpty()) {
                    this.editBuffer = this.editBuffer.substring(0, this.editBuffer.length() - 1);
                }
            }

            return true;
        }
    }

    public boolean charTyped(CharacterEvent event) {
        char character = (char)event.codepoint();
        int modifiers = 0;
        if (!this.editing) {
            return false;
        } else {
            if (Character.isDigit(character) || character == '-' || !this.integerMode && (character == '.' || character == ',')) {
                this.editBuffer = this.editBuffer + (character == ',' ? '.' : character);
            }

            return true;
        }
    }

    private void commitEdit() {
        this.editing = false;

        try {
            this.setValueRaw(Double.parseDouble(this.editBuffer.trim()));
            if (this.integerMode) {
                this.value = Math.round(this.value);
            }
        } catch (NumberFormatException var2) {
        }
    }

    private String formatCurrent() {
        if (this.integerMode) {
            return String.valueOf((long)this.getValueRaw());
        } else {
            double raw = this.getValueRaw();
            return raw == Math.floor(raw) && !Double.isInfinite(raw)
                ? String.valueOf((long)raw)
                : String.format(Locale.ROOT, "%.6f", raw).replaceAll("0+$", "").replaceAll("\\.$", "");
        }
    }

    protected void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        int x0 = this.getX();
        int y0 = this.getY();
        int width = this.getWidth();
        int height = this.getHeight();
        int[] channels = ColorUtils.rgb(this.accent);
        boolean hovered = mouseX >= x0 && mouseX < x0 + width && mouseY >= y0 && mouseY < y0 + height;
        this.activeAnimation = !hovered && !this.dragging ? Math.max(0.0F, this.activeAnimation - 0.1F) : Math.min(1.0F, this.activeAnimation + 0.15F);
        Minecraft client = Minecraft.getInstance();
        if (this.editing) {
            ConfigScreenStyle.drawCard(graphics, x0, y0, x0 + width, y0 + height, -15329768, this.accent);
            String text = this.editBuffer + (Util.getMillis() / 400L % 2L == 0L ? "_" : "");
            graphics.text(client.font, text, x0 + (width - client.font.width(text)) / 2, y0 + (height - 9) / 2 + 1, -1513240, false);
        } else {
            int border = ColorUtils.mixRgb(3815998, ColorUtils.dimAccent(this.accent), this.activeAnimation);
            ConfigScreenStyle.drawCard(graphics, x0, y0, x0 + width, y0 + height, -15066596, 0xFF000000 | border);
            int fillWidth = (int)(width * this.fraction());
            if (fillWidth > 1) {
                float boost = 1.0F + this.activeAnimation * 0.4F;
                int red = Math.min(255, (int)(channels[0] / 3.0F * boost));
                int green = Math.min(255, (int)(channels[1] / 3.0F * boost));
                int blue = Math.min(255, (int)(channels[2] / 3.0F * boost));
                graphics.fill(x0 + 1, y0 + 1, Math.min(x0 + fillWidth, x0 + width - 1), y0 + height - 1, 0xFF000000 | red << 16 | green << 8 | blue);
            }

            int thumbX = x0 + Math.max(0, Math.min(width - 3, fillWidth - 1));
            graphics.fill(thumbX, y0, thumbX + 3, y0 + height, this.accent);
            if (this.activeAnimation > 0.05F) {
                int glowAlpha = (int)(80.0F * this.activeAnimation);
                int glow = glowAlpha << 24 | channels[0] << 16 | channels[1] << 8 | channels[2];
                graphics.fill(thumbX - 1, y0 + 1, thumbX, y0 + height - 1, glow);
                graphics.fill(thumbX + 3, y0 + 1, thumbX + 4, y0 + height - 1, glow);
            }

            String text = this.integerMode ? String.valueOf((long)this.getValueRaw()) : String.format("%.3f", this.getValueRaw());
            graphics.text(client.font, text, x0 + (width - client.font.width(text)) / 2, y0 + (height - 9) / 2 + 1, -3092272, false);
        }
    }

    protected void updateWidgetNarration(NarrationElementOutput output) {
    }
}
