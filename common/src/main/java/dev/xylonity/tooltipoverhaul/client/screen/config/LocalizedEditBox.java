package dev.xylonity.tooltipoverhaul.client.screen.config;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;

import static dev.xylonity.tooltipoverhaul.client.screen.config.ConfigScreenStyle.*;

final class LocalizedEditBox extends StyledEditBox {

    private final Font font;

    LocalizedEditBox(Font font, int width, int accent) {
        super(font, 0, 0, width, 18, Component.empty(), accent);
        this.font = font;
    }

    private boolean showsTranslation() {
        final String key = getValue();
        return !isFocused() && !key.isBlank() && I18n.exists(key);
    }

    @Override
    protected int fieldBackgroundColor() {
        return showsTranslation() ? FIELD : super.fieldBackgroundColor();
    }

    @Override
    protected void renderFieldText(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        if (showsTranslation()) {
            graphics.drawString(font, font.plainSubstrByWidth(I18n.get(getValue()), getInnerWidth()), getX(), getY(), opaque(TEXT_LABEL), false);
        }
        else {
            super.renderFieldText(graphics, mouseX, mouseY, partialTick);
        }

    }

}
