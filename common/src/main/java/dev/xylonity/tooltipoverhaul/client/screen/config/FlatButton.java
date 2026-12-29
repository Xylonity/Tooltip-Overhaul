package dev.xylonity.tooltipoverhaul.client.screen.config;

import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

import static dev.xylonity.tooltipoverhaul.client.screen.config.ConfigMotion.*;
import static dev.xylonity.tooltipoverhaul.client.screen.config.ConfigScreenStyle.*;
import static dev.xylonity.tooltipoverhaul.client.util.ColorUtils.mixRgb;

class FlatButton extends Button {

    private float hoverAnimation;
    private float pressAnimation;
    private final int accent;
    private final boolean primary;
    private long entranceAt = Util.getMillis();

    FlatButton(int x, int y, int width, int height, Component message, OnPress onPress, int accent) {
        this(x, y, width, height, message, onPress, accent, false);
    }

    FlatButton(int x, int y, int width, int height, Component message, OnPress onPress, int accent, boolean primary) {
        super(x, y, width, height, message, onPress, DEFAULT_NARRATION);
        this.accent = accent;
        this.primary = primary;
    }

    FlatButton withEntranceAt(long entranceAt) {
        this.entranceAt = entranceAt;
        return this;
    }

    @Override
    public void onClick(double mouseX, double mouseY) {
        pressAnimation = 1f;
        super.onClick(mouseX, mouseY);
    }

    @Override
    public void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        final float entrance = ease((Util.getMillis() - entranceAt) / 340f);
        if (entrance < 0.02f) {
            return;
        }

        final boolean hovering = isHovered() && active;
        hoverAnimation = approach(hoverAnimation, hovering ? 1f : 0f, hovering ? 18f : 8f);
        pressAnimation = approach(pressAnimation, 0f, 9f);

        final int x0 = getX();
        final int y0 = getY();
        final int x1 = x0 + getWidth();
        final int y1 = y0 + getHeight();

        final float fade = pushFade(graphics, entrance);

        graphics.pose().pushPose();

        graphics.pose().translate(0f, (1f - entrance) * 5f + pressAnimation, 0f);

        final int face;
        final int border;
        if (primary) {
            face = mixRgb(mixRgb(mixRgb(SURFACE, accent, 0.5f), accent, 0.2f * hoverAnimation), BACKGROUND, 0.25f * pressAnimation);
            border = mixRgb(face, accent, 0.35f);
        }
        else {
            face = mixRgb(mixRgb(FIELD, FIELD_HOVER, hoverAnimation), BACKGROUND, 0.25f * pressAnimation);
            border = mixRgb(FIELD_BORDER, FIELD_BORDER_HOVER, hoverAnimation);
        }

        frame(graphics, x0, y0, x1, y1, opaque(face), opaque(border), 1);

        final Font font = Minecraft.getInstance().font;
        final int textColor = !active ? 0x5A5A60 : primary ? 0xFFFFFF : mixRgb(0xBCBCC2, 0xFFFFFF, hoverAnimation);
        final String text = ellipsize(font, getMessage().getString(), width - 6);
        graphics.drawString(font, text, x0 + (width - font.width(text)) / 2, y0 + (height - font.lineHeight) / 2 + 1, opaque(textColor), false);

        graphics.pose().popPose();

        popFade(graphics, fade);
    }

}