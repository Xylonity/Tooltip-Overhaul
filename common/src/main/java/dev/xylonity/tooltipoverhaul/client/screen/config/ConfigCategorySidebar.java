package dev.xylonity.tooltipoverhaul.client.screen.config;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;

import static dev.xylonity.tooltipoverhaul.client.screen.config.ConfigScreenStyle.*;
import static dev.xylonity.tooltipoverhaul.client.util.ColorUtils.withAlpha;

/**
 * Configuration navigation rail
 */
final class ConfigCategorySidebar extends ConfigNavigationList<ConfigCategorySidebar.Item> {

    private final List<Item> categories;

    ConfigCategorySidebar(int x, int y, int width, int height, int accent, Map<String, Integer> categoryCounts, int total, Consumer<String> onSelect) {
        this(x, y, width, height, accent, buildItems(categoryCounts, total), onSelect);
    }

    private ConfigCategorySidebar(int x, int y, int width, int height, int accent, List<Item> categories, Consumer<String> onSelect) {
        super(x, y, width, height, Component.empty(), accent, categories, new Adapter<>() {
                    @Override
                    public Component label(Item item, int index) {
                        return Component.literal(item.label());
                    }

                    @Override
                    public int trailingWidth(Item item, int index) {
                        return Minecraft.getInstance().font.width(Integer.toString(item.count()));
                    }

                    @Override
                    public void renderTrailing(GuiGraphics graphics, Item item, int index, int right, int y, int rowHeight, int alpha, boolean selected, boolean hovered) {
                        final Font font = Minecraft.getInstance().font;
                        final String count = Integer.toString(item.count());
                        graphics.drawString(font, count, right - font.width(count), y + (rowHeight - font.lineHeight) / 2 + 1, withAlpha(selected ? TEXT_SOFT : TEXT_FAINT, alpha), false);
                    }

                }, index -> onSelect.accept(categories.get(index).key()));

        this.categories = categories;

        setSelectedIndex(0);
    }

    /**
     * As wide as the longest category
     */
    static int preferredWidth(Map<String, Integer> categoryCounts, int total, int limit) {
        final Font font = Minecraft.getInstance().font;
        final int widest = buildItems(categoryCounts, total).stream().mapToInt(item -> font.width(item.label()) + font.width(Integer.toString(item.count()))).max().orElse(0);
        return Mth.clamp(widest + TEXT_INSET * 2 + 12, 80, Math.max(80, limit));
    }

    void setSelectedKey(String key) {
        for (int i = 0; i < categories.size(); i++) {
            if (Objects.equals(categories.get(i).key(), key)) {
                setSelectedIndex(i);
                return;
            }

        }

        setSelectedIndex(0);
    }

    private static List<Item> buildItems(Map<String, Integer> categoryCounts, int total) {
        final List<Item> items = new ArrayList<>();

        items.add(new Item(null, I18n.get("tooltipoverhaul.config.category.all"), total));

        for (final Map.Entry<String, Integer> entry : categoryCounts.entrySet()) {
            items.add(new Item(entry.getKey(), categoryLabel(entry.getKey()), entry.getValue()));
        }

        return items;
    }

    record Item(
            String key,
            String label,
            int count
    ) {
        ;;
    }

}
