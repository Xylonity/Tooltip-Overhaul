package dev.xylonity.tooltipoverhaul.client.screen.config;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import static dev.xylonity.tooltipoverhaul.client.screen.config.ConfigMotion.approach;
import static dev.xylonity.tooltipoverhaul.client.screen.config.ConfigScreenStyle.*;
import static dev.xylonity.tooltipoverhaul.client.util.ColorUtils.mixRgb;
import static dev.xylonity.tooltipoverhaul.client.util.ColorUtils.withAlpha;

/**
 * Section navigation wrapoped inside the main panel from the custom frames screens
 */
final class ConfigSectionTabs {

    private static final int CHIP_HEIGHT = 14;
    private static final int CHIP_PADDING = 6;
    private static final int GAP = 1;

    private final int accent;
    private final List<Tab> tabs = new ArrayList<>();
    private @Nullable String selected = null;
    private boolean hidden;
    private int height;

    ConfigSectionTabs(int accent) {
        this.accent = accent;
    }

    void setTabs(List<Tab> updated) {
        for (Tab tab : updated) {
            for (Tab previous : tabs) {
                if (Objects.equals(previous.key, tab.key)) {
                    tab.hover = previous.hover;
                    tab.select = previous.select;
                }

            }

        }

        tabs.clear();
        tabs.addAll(updated);

        if (selected != null && tabs.stream().noneMatch(tab -> selected.equals(tab.key))) {
            selected = null;
        }

    }

    @Nullable
    String selected() {
        return selected;
    }

    void select(@Nullable String key) {
        selected = key != null && tabs.stream().anyMatch(tab -> key.equals(tab.key)) ? key : null;
    }

    void setHidden(boolean hidden) {
        this.hidden = hidden;
    }

    boolean visible() {
        return !hidden && !tabs.isEmpty();
    }

    boolean cycle(int direction) {
        if (!visible() || tabs.isEmpty()) {
            return false;
        }

        int index = 0;
        for (int i = 0; i < tabs.size(); i++) {
            if (Objects.equals(tabs.get(i).key, selected)) {
                index = i;
                break;
            }

        }

        selected = tabs.get(Math.floorMod(index + direction, tabs.size())).key;

        return true;
    }

    int height() {
        return height;
    }

    void layout(int left, int top, int width) {
        if (!visible() || width <= 0) {
            height = 0;
            return;
        }

        final Font font = Minecraft.getInstance().font;
        int x = left;
        int y = top;
        for (Tab tab : tabs) {
            final int chipWidth = font.width(tab.label) + CHIP_PADDING * 2;
            if (x > left && x + chipWidth > left + width) {
                x = left;
                y += CHIP_HEIGHT + GAP;
            }

            tab.x = x;
            tab.y = y;
            tab.width = chipWidth;
            x += chipWidth + GAP;
        }

        height = y + CHIP_HEIGHT - top;
    }

    void render(GuiGraphics graphics, int mouseX, int mouseY, int alpha) {
        if (!visible() || alpha < 0x10) {
            return;
        }

        final Font font = Minecraft.getInstance().font;
        for (final Tab tab : tabs) {
            final boolean active = Objects.equals(tab.key, selected);
            final boolean hovered = tab.contains(mouseX, mouseY);
            tab.hover = approach(tab.hover, hovered ? 1f : 0f, hovered ? 18f : 8f);
            tab.select = Float.isNaN(tab.select) ? (active ? 1f : 0f) : approach(tab.select, active ? 1f : 0f, 12f);

            rounded(graphics, tab.x, tab.y, tab.x + tab.width, tab.y + CHIP_HEIGHT, withAlpha(0xFFFFFF, (int) (0x09 * tab.hover * (1f - tab.select) * alpha / 255f)), 1);
            rounded(graphics, tab.x, tab.y, tab.x + tab.width, tab.y + CHIP_HEIGHT, withAlpha(mixRgb(SURFACE, accent, 0.2f), (int) (alpha * tab.select)), 1);

            final int textColor = mixRgb(mixRgb(TEXT_DIM, TEXT_SOFT, tab.hover), TEXT, tab.select);
            graphics.drawString(font, tab.label, tab.x + CHIP_PADDING, tab.y + (CHIP_HEIGHT - font.lineHeight) / 2 + 1, withAlpha(textColor, alpha), false);
        }

    }

    boolean mouseClicked(double mouseX, double mouseY) {
        if (!visible()) {
            return false;
        }

        for (Tab tab : tabs) {
            if (tab.contains(mouseX, mouseY)) {
                selected = tab.key;
                return true;
            }

        }

        return false;
    }

    static final class Tab {

        final @Nullable String key;
        final String label;
        int x;
        int y;
        int width;
        float hover;
        float select = Float.NaN;

        Tab(@Nullable String key, String label) {
            this.key = key;
            this.label = label;
        }

        boolean contains(double mouseX, double mouseY) {
            return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + CHIP_HEIGHT;
        }

    }

}