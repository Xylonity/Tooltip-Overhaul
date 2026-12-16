package dev.xylonity.tooltipoverhaul.client.screen.config;

import net.minecraft.locale.Language;
import dev.xylonity.tooltipoverhaul.client.util.AnimationUtils;
import dev.xylonity.tooltipoverhaul.client.util.ColorUtils;
import dev.xylonity.tooltipoverhaul.config.wrapper.AutoConfig;
import java.lang.reflect.Field;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;

final class ConfigScreenStyle {
    static final int HEADER_HEIGHT = 46;
    static final int DEFAULT_ACCENT = -11886849;

    static void renderBackground(GuiGraphicsExtractor graphics, int width, int height, int headerHeight, int accent) {
        graphics.fill(0, 0, width, height, -15856114);
        float pulse = 0.5F + 0.5F * (float)Math.sin(Util.getMillis() / 900.0);
        float breath = 0.45F + 0.55F * pulse;
        int[] channels = ColorUtils.rgb(accent);
        int glowWidth = Math.min(220, width / 2);

        for (int x = 0; x < glowWidth; x += 2) {
            float progress = (float)x / glowWidth;
            int alpha = (int)(42.0F * (1.0F - progress * progress) * breath);
            if (alpha > 0) {
                graphics.fill(x, 0, x + 2, headerHeight, alpha << 24 | channels[0] << 16 | channels[1] << 8 | channels[2]);
            }
        }

        for (int i = 0; i < 24; i++) {
            int alpha = (int)(26.0F * (i / 24.0F) * (i / 24.0F));
            if (alpha > 0) {
                graphics.fill(0, height - 24 + i, width, height - 23 + i, alpha << 24);
            }
        }
    }

    static void renderBrandedHeader(GuiGraphicsExtractor graphics, Font font, int width, String title, String description, long openedAt) {
        for (int i = 0; i < 46; i++) {
            int alpha = Math.max(0, 60 - i * 2);
            if (alpha > 0) {
                graphics.fill(0, i, width, i + 1, alpha << 24);
            }
        }

        String heading = title.toUpperCase(Locale.ROOT);
        boolean hasDescription = !description.isEmpty();
        int titleY = hasDescription ? 12 : 19;
        long now = Util.getMillis();
        float titleProgress = AnimationUtils.easeOutCubic(Mth.clamp((float)(now - openedAt) / 240.0F, 0.0F, 1.0F));
        float descriptionProgress = AnimationUtils.easeOutCubic(Mth.clamp((float)(now - openedAt - 80L) / 240.0F, 0.0F, 1.0F));
        int titleAlpha = (int)(255.0F * titleProgress);
        if (titleAlpha >= 16) {
            graphics.text(font, heading, 16 - (int)((1.0F - titleProgress) * 6.0F), titleY, ColorUtils.withAlpha(16777215, titleAlpha), false);
        }

        int descriptionAlpha = (int)(255.0F * descriptionProgress);
        if (hasDescription && descriptionAlpha >= 16) {
            graphics.text(
                font, description, 16 - (int)((1.0F - descriptionProgress) * 6.0F), titleY + 9 + 4, ColorUtils.withAlpha(8947848, descriptionAlpha), false
            );
        }
    }

    static void renderSectionHeader(GuiGraphicsExtractor graphics, Font font, String section, int x, int y, int width, int accent) {
        renderSectionHeader(graphics, font, section, x, y, width, accent, 255);
    }

    static void renderSectionHeader(GuiGraphicsExtractor graphics, Font font, String section, int x, int y, int width, int accent, int alpha) {
        if (alpha >= 16) {
            String label = section.toUpperCase(Locale.ROOT);
            int textX = x + 12;
            int lineY = y + 8;
            graphics.fill(x + 3, lineY, x + 8, lineY + 1, ColorUtils.withAlpha(accent, Math.round(176 * alpha / 255.0F)));
            graphics.text(font, label, textX, y + 4, ColorUtils.withAlpha(5789784, alpha), false);
            int lineStart = textX + font.width(label) + 6;
            if (lineStart < x + width) {
                graphics.fill(lineStart, lineY, x + width, lineY + 1, Math.round(32 * alpha / 255.0F) << 24 | 16777215);
            }
        }
    }

    static void drawNotchedBorder(GuiGraphicsExtractor graphics, int x0, int y0, int x1, int y1, int color) {
        graphics.fill(x0 + 2, y0, x1 - 2, y0 + 1, color);
        graphics.fill(x0 + 2, y1 - 1, x1 - 2, y1, color);
        graphics.fill(x0, y0 + 2, x0 + 1, y1 - 2, color);
        graphics.fill(x1 - 1, y0 + 2, x1, y1 - 2, color);
        graphics.fill(x0 + 1, y0 + 1, x0 + 2, y0 + 2, color);
        graphics.fill(x1 - 2, y0 + 1, x1 - 1, y0 + 2, color);
        graphics.fill(x0 + 1, y1 - 2, x0 + 2, y1 - 1, color);
        graphics.fill(x1 - 2, y1 - 2, x1 - 1, y1 - 1, color);
    }

    static void drawCard(GuiGraphicsExtractor graphics, int x0, int y0, int x1, int y1, int background, int border) {
        graphics.fill(x0 + 1, y0 + 1, x1 - 1, y1 - 1, background);
        drawNotchedBorder(graphics, x0, y0, x1, y1, border);
    }

    static void drawColorSwatch(GuiGraphicsExtractor graphics, int x, int y, int size, int argb, int accent, boolean hovered, int alpha) {
        int border = buttonBorder(accent, hovered ? 1.0F : 0.0F);
        graphics.fill(x + 1, y + 1, x + size - 1, y + size - 1, alpha << 24 | argb & 16777215);
        drawNotchedBorder(graphics, x, y, x + size, y + size, alpha << 24 | border & 16777215);
        int red = argb >>> 16 & 0xFF;
        int green = argb >>> 8 & 0xFF;
        int blue = argb & 0xFF;
        boolean bright = red * 299 + green * 587 + blue * 114 > 128000;
        int arrow = Math.round(alpha * (hovered ? 1.0F : 0.8F)) << 24 | (bright ? 0 : 16777215);
        int ax = x + size - 5;
        int ay = y + size - 5;
        graphics.fill(ax, ay, ax + 3, ay + 1, arrow);
        graphics.fill(ax + 1, ay + 1, ax + 2, ay + 2, arrow);
    }

    static int buttonBorder(int accent, float hover) {
        return 0xFF000000 | ColorUtils.mixRgb(3815998, accent, AnimationUtils.smoothstep(0.0F, 1.0F, hover));
    }

    static void restoreGuiRenderState(GuiGraphicsExtractor graphics) {
    }

    static void drawRoundedCard(GuiGraphicsExtractor graphics, int x0, int y0, int x1, int y1, int background, int border) {
        graphics.fill(x0 + 2, y0, x1 - 2, y0 + 1, border);
        graphics.fill(x0 + 1, y0 + 1, x1 - 1, y0 + 2, border);
        graphics.fill(x0, y0 + 2, x0 + 1, y1 - 2, border);
        graphics.fill(x1 - 1, y0 + 2, x1, y1 - 2, border);
        graphics.fill(x0 + 1, y1 - 2, x1 - 1, y1 - 1, border);
        graphics.fill(x0 + 2, y1 - 1, x1 - 2, y1, border);
        graphics.fill(x0 + 2, y0 + 1, x1 - 2, y1 - 1, background);
        graphics.fill(x0 + 1, y0 + 2, x1 - 1, y1 - 2, background);
    }

    static void drawCardHoverFx(GuiGraphicsExtractor graphics, int left, int top, int width, int height, float animation, int accent, int seed) {
        if (!(animation <= 0.1F) && height >= 12) {
            int[] channels = ColorUtils.rgb(accent);
            long time = Util.getMillis();

            for (int i = 0; i < 7; i++) {
                long period = 1700L + Math.floorMod(seed * 31L + i * 197L, 900L);
                long offset = Math.floorMod(seed * 137L + i * 311L, period);
                float phase = (float)Math.floorMod(time + offset, period) / (float)period;
                float horizontal = (float)Math.floorMod(seed * 53L + i * 419L, 1000L) / 1000.0F;
                float sway = (float)Math.sin(phase * Math.PI * 2.0 + i * 1.3) * 2.0F;
                int x = (int)(left + 5 + horizontal * (width - 10) + sway);
                int y = (int)(top + height - 4 - phase * (height - 8));
                int alpha = (int)(Math.sin(phase * Math.PI) * animation * 102.0);
                if (alpha >= 6) {
                    int size = i % 3 == 0 ? 2 : 1;
                    graphics.fill(x, y, x + size, y + size, alpha << 24 | channels[0] << 16 | channels[1] << 8 | channels[2]);
                }
            }
        }
    }

    static String resolveTitle(Class<?> type) {
        AutoConfig config = type.getAnnotation(AutoConfig.class);
        if (config != null && !config.title().isEmpty()) {
            return config.title();
        } else {
            return config != null ? prettify(config.file()) : type.getSimpleName();
        }
    }

    static String prettify(String name) {
        String[] parts = name.replace('_', ' ').replace('-', ' ').split("\\s+");
        StringBuilder result = new StringBuilder();

        for (String part : parts) {
            if (!part.isEmpty()) {
                if (!result.isEmpty()) {
                    result.append(' ');
                }

                result.append(Character.toUpperCase(part.charAt(0)));
                if (part.length() > 1) {
                    result.append(part.substring(1).toLowerCase(Locale.ROOT));
                }
            }
        }

        return result.toString();
    }

    static String entryTranslationKey(Field field) {
        return "tooltipoverhaul.config.entry." + field.getName().toLowerCase(Locale.ROOT);
    }

    static String categoryLabel(String category) {
        String normalized = category.trim().toLowerCase(Locale.ROOT);
        String name = normalized.isEmpty() ? "general" : normalized;
        String key = "tooltipoverhaul.config.category." + name;
        return Language.getInstance().has(key) ? I18n.get(key, new Object[0]) : prettify(name);
    }

    static String translatedOrFallback(String key, String fallback) {
        return Language.getInstance().has(key) ? I18n.get(key, new Object[0]) : fallback;
    }

    static void playClickSound() {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI((SoundEvent)SoundEvents.UI_BUTTON_CLICK.value(), 1.0F));
    }
}
