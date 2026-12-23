package dev.xylonity.tooltipoverhaul.client.screen.config;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.xylonity.tooltipoverhaul.config.wrapper.AutoConfig;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;

import java.lang.reflect.Field;
import java.util.Locale;

import static dev.xylonity.tooltipoverhaul.client.screen.config.ConfigMotion.*;
import static dev.xylonity.tooltipoverhaul.client.util.ColorUtils.*;

/**
 * shared palette, shapes and texts
 */
final class ConfigScreenStyle {

    static final int HEADER_HEIGHT = 46;
    static final int MARGIN = 12;

    static final int FOOTER_HEIGHT = 40;
    static final int FOOTER_BUTTONS = 30;

    static final int FORM_PADDING = 5;
    static final int SCROLLBAR_ZONE = 10;

    static final int SECTION_HEIGHT = 20;

    static final int DEFAULT_ACCENT = 0xFF4A9EFF;

    static final int BACKGROUND = 0x0E0E10;
    static final int SURFACE = 0x131316;
    static final int SURFACE_BORDER = 0x1F1F24;
    static final int ROW = 0x18181C;
    static final int ROW_HOVER = 0x1E1E23;
    static final int FIELD = 0x222228;
    static final int FIELD_HOVER = 0x2A2A31;
    static final int FIELD_BORDER = 0x2E2E35;
    static final int FIELD_BORDER_HOVER = 0x3C3C44;
    static final int INPUT = 0x0D0D10;
    static final int INPUT_HOVER = 0x111114;
    static final int INPUT_BORDER = 0x2A2A31;
    static final int TEXT = 0xECECEE;
    static final int TEXT_LABEL = 0xD2D2D6;
    static final int TEXT_SOFT = 0xA8A8AE;
    static final int TEXT_DIM = 0x8C8C93;
    static final int TEXT_MUTED = 0x6E6E75;
    static final int TEXT_FAINT = 0x4A4A50;
    static final int WARNING = 0xE89A52;
    static final int ERROR = 0xD65050;

    static void renderBackground(GuiGraphics graphics, int width, int height) {
        graphics.fill(0, 0, width, height, opaque(BACKGROUND));
    }

    static void renderBrandedHeader(GuiGraphics graphics, Font font, int x, int maxWidth, String title, String description, long openedAt) {
        final boolean hasDescription = !description.isEmpty();
        final int titleY = hasDescription ? 13 : (HEADER_HEIGHT - font.lineHeight) / 2;
        final long elapsed = Util.getMillis() - openedAt;
        drawRising(graphics, font, ellipsize(font, title, Style.EMPTY.withBold(true), maxWidth), x, titleY, 0xFFFFFF, ease(elapsed / 380f));
        if (hasDescription) {
            drawRising(graphics, font, Component.literal(ellipsize(font, description, maxWidth)), x, titleY + font.lineHeight + 3, TEXT_MUTED, ease((elapsed - 70) / 380f));
        }

    }

    static void renderSectionHeader(GuiGraphics graphics, Font font, String section, int x, float y, float entrance) {
        if (entrance <= 0f) {
            return;
        }

        final int top = Mth.floor(y);
        final float fade = pushFade(graphics, entrance);
        graphics.pose().pushPose();
        graphics.pose().translate(0f, (y - top) + (1f - entrance) * 3f, 0f);
        graphics.drawString(font, section, x + ConfigFormEntry.TEXT_INSET, top + SECTION_HEIGHT - font.lineHeight - 4, opaque(TEXT_MUTED), false);
        graphics.pose().popPose();
        popFade(graphics, fade);
    }

    static int opaque(int rgb) {
        return 0xFF000000 | rgb;
    }

    /**
     * Color for anything drawn on top of the accent
     */
    static int onAccent(int accent) {
        return red(accent) * 299 + green(accent) * 587 + blue(accent) * 114 > 150 * 1000 ? 0x141417 : 0xFFFFFF;
    }

    static void rounded(GuiGraphics graphics, int x0, int y0, int x1, int y1, int color, int radius) {
        if (radius <= 0 || x1 - x0 <= radius * 2 || y1 - y0 <= radius * 2) {
            graphics.fill(x0, y0, x1, y1, color);
            return;
        }

        graphics.fill(x0 + radius, y0, x1 - radius, y1, color);
        for (int i = 0; i < radius; i++) {
            final int inset = radius - i;
            graphics.fill(x0 + i, y0 + inset, x0 + i + 1, y1 - inset, color);
            graphics.fill(x1 - i - 1, y0 + inset, x1 - i, y1 - inset, color);
        }

    }

    static void outline(GuiGraphics graphics, int x0, int y0, int x1, int y1, int color) {
        graphics.fill(x0 + 1, y0, x1 - 1, y0 + 1, color);
        graphics.fill(x0 + 1, y1 - 1, x1 - 1, y1, color);
        graphics.fill(x0, y0 + 1, x0 + 1, y1 - 1, color);
        graphics.fill(x1 - 1, y0 + 1, x1, y1 - 1, color);
    }

    /**
     * Bordered box
     */
    static void frame(GuiGraphics graphics, int x0, int y0, int x1, int y1, int fill, int border, int radius) {
        if (radius < 2) {
            graphics.fill(x0 + 1, y0 + 1, x1 - 1, y1 - 1, fill);
            outline(graphics, x0, y0, x1, y1, border);
            return;
        }

        rounded(graphics, x0 + 1, y0 + 1, x1 - 1, y1 - 1, fill, 1);

        graphics.fill(x0 + 2, y0, x1 - 2, y0 + 1, border);
        graphics.fill(x0 + 2, y1 - 1, x1 - 2, y1, border);
        graphics.fill(x0, y0 + 2, x0 + 1, y1 - 2, border);
        graphics.fill(x1 - 1, y0 + 2, x1, y1 - 2, border);

        graphics.fill(x0 + 1, y0 + 1, x0 + 2, y0 + 2, border);
        graphics.fill(x1 - 2, y0 + 1, x1 - 1, y0 + 2, border);
        graphics.fill(x0 + 1, y1 - 2, x0 + 2, y1 - 1, border);
        graphics.fill(x1 - 2, y1 - 2, x1 - 1, y1 - 1, border);
    }

    static void renderPanel(GuiGraphics graphics, int x0, int y0, int x1, int y1) {
        frame(graphics, x0, y0, x1, y1, opaque(SURFACE), opaque(SURFACE_BORDER), 2);
    }

    static String ellipsize(Font font, String text, int maxWidth) {
        if (font.width(text) <= maxWidth) {
            return text;
        }

        return font.plainSubstrByWidth(text, Math.max(0, maxWidth - font.width("..."))).stripTrailing() + "...";
    }

    static Component ellipsize(Font font, String text, Style style, int maxWidth) {
        final Component full = Component.literal(text).withStyle(style);
        if (font.width(full) <= maxWidth) {
            return full;
        }

        String cut = text;
        while (!cut.isEmpty() && font.width(Component.literal(cut + "...").withStyle(style)) > maxWidth) {
            cut = cut.substring(0, cut.length() - 1);
        }

        return Component.literal(cut.stripTrailing() + "...").withStyle(style);
    }

    static void drawColorSwatch(GuiGraphics graphics, int x, int y, int size, int argb, boolean hovered) {
        frame(graphics, x, y, x + size, y + size, opaque(argb), opaque(hovered ? TEXT_SOFT : FIELD_BORDER_HOVER), 1);

        final int arrow = withAlpha(onAccent(argb), hovered ? 0xFF : 0xCC);
        final int ax = x + size - 5;
        final int ay = y + size - 5;
        graphics.fill(ax, ay, ax + 3, ay + 1, arrow);
        graphics.fill(ax + 1, ay + 1, ax + 2, ay + 2, arrow);
    }

    static void restoreGuiRenderState(GuiGraphics graphics) {
        graphics.flush();

        RenderSystem.setShaderColor(1f, 1f, 1f, 1f);

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.depthMask(true);

        RenderSystem.enableDepthTest();
    }

    static String resolveTitle(Class<?> type) {
        final AutoConfig config = type.getAnnotation(AutoConfig.class);
        if (config != null && !config.title().isEmpty()) {
            return config.title();
        }

        return config != null ? prettify(config.file()) : type.getSimpleName();
    }

    static String prettify(String name) {
        final String[] parts = name.replace('_', ' ').replace('-', ' ').split("\\s+");
        final StringBuilder result = new StringBuilder();
        for (String part : parts) {
            if (part.isEmpty()) {
                continue;
            }

            if (!result.isEmpty()) {
                result.append(' ');
            }

            result.append(Character.toUpperCase(part.charAt(0)));
            if (part.length() > 1) {
                result.append(part.substring(1).toLowerCase(Locale.ROOT));
            }

        }

        return result.toString();
    }

    static String entryTranslationKey(Field field) {
        return "tooltipoverhaul.config.entry." + field.getName().toLowerCase(Locale.ROOT);
    }

    static String categoryLabel(String category) {
        final String normalized = category.trim().toLowerCase(Locale.ROOT);
        final String name = normalized.isEmpty() ? "general" : normalized;
        final String key = "tooltipoverhaul.config.category." + name;
        return I18n.exists(key) ? I18n.get(key) : prettify(name);
    }

    static String translatedOrFallback(String key, String fallback) {
        return I18n.exists(key) ? I18n.get(key) : fallback;
    }

    static void playClickSound() {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), 1.0F));
    }

}
