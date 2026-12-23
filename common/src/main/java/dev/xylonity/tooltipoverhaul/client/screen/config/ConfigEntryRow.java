package dev.xylonity.tooltipoverhaul.client.screen.config;

import dev.xylonity.tooltipoverhaul.client.screen.config.ConfigTooltipRenderer.Line;
import dev.xylonity.tooltipoverhaul.config.TooltipsConfig;
import dev.xylonity.tooltipoverhaul.config.parser.ConfigColorParser;
import dev.xylonity.tooltipoverhaul.config.wrapper.ConfigEntry;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static dev.xylonity.tooltipoverhaul.client.screen.config.ConfigScreenStyle.*;
import static dev.xylonity.tooltipoverhaul.client.util.ColorUtils.colorEntries;

final class ConfigEntryRow extends ConfigFormEntry {

    final Field field;
    final ConfigEntry meta;
    final String searchIndex;
    final Object defaultValue;
    final List<int[]> swatchHits = new ArrayList<>();

    static final int CATALOG_HIT = -3;

    boolean swatchHovered;

    float layoutY = Float.NaN;
    long appearAt;

    private final ConfigFieldBinding binding;
    private final int preferredWidth;
    private List<Line> cachedTooltip;

    ConfigEntryRow(Field field, ConfigEntry meta, Object snapshotValue, int accent, ConfigModalHost modals, Runnable beforeSubEditor) {
        this(field, meta, accent, new ConfigFieldBinding(field, meta, snapshotValue, accent, modals, beforeSubEditor));
    }

    private ConfigEntryRow(Field field, ConfigEntry meta, int accent, ConfigFieldBinding binding) {
        super(label(field), description(field, meta), binding.widget(), field.getName(), accent);
        this.field = field;
        this.meta = meta;
        this.binding = binding;
        this.defaultValue = binding.defaultValue();
        this.preferredWidth = binding.widget().getWidth();
        final String fallback = prettify(field.getName());
        this.searchIndex = (field.getName() + " " + fallback + " " + label.getString() + " " + meta.category() + " " + ConfigScreenStyle.categoryLabel(meta.category()) + " "
                + meta.comment() + " " + description).toLowerCase(Locale.ROOT).replace('_', ' ');
    }

    private static Component label(Field field) {
        final String key = entryTranslationKey(field);
        return I18n.exists(key) ? Component.translatable(key) : Component.literal(prettify(field.getName()));
    }

    private static String description(Field field, ConfigEntry meta) {
        return translatedOrFallback(entryTranslationKey(field) + ".description", meta.comment().trim());
    }

    String categoryKey() {
        return meta.category().trim();
    }

    boolean isFrameOverlay() {
        return field.getDeclaringClass() == TooltipsConfig.class && field.getName().equals("GLOBAL_FRAME_OVERLAY_LOCATION");
    }

    boolean matchesSearch(String query) {
        for (String chunk : query.split("\\s+")) {
            if (!chunk.isEmpty() && !searchIndex.contains(chunk)) {
                return false;
            }

        }

        return true;
    }

    @Override
    boolean isModified() {
        return binding.isModified();
    }

    @Override
    boolean requiresRestart() {
        return meta.requiresRestart();
    }

    List<Line> tooltipLines() {
        if (cachedTooltip != null) {
            return cachedTooltip;
        }

        final List<Line> lines = new ArrayList<>();
        final String note = translatedOrFallback(entryTranslationKey(field) + ".note", meta.note().trim());
        if (!note.isEmpty()) {
            lines.add(Line.of(Component.literal(note)));
        }

        if (defaultValue != null) {
            lines.add(Line.of(Component.translatable("tooltipoverhaul.config.tooltip.default", formatValue(defaultValue)), TEXT_DIM));
        }

        if (Double.isFinite(meta.min()) && Double.isFinite(meta.max())) {
            final boolean integral = field.getType() == int.class || field.getType() == long.class;
            final String minimum = integral ? String.valueOf((long) meta.min()) : trimDouble(meta.min());
            final String maximum = integral ? String.valueOf((long) meta.max()) : trimDouble(meta.max());
            lines.add(Line.of(Component.translatable("tooltipoverhaul.config.tooltip.range", minimum, maximum), TEXT_DIM));
        }

        if (widget instanceof ConfigSlider) {
            lines.add(Line.of(Component.translatable("tooltipoverhaul.config.tooltip.slider_hint"), TEXT_MUTED));
        }

        if (meta.requiresRestart()) {
            lines.add(new Line(Component.translatable("tooltipoverhaul.config.tooltip.requires_restart").withStyle(style -> style.withColor(WARNING)), ConfigIconButton.Icon.RESTART, WARNING));
        }

        cachedTooltip = lines;

        return lines;
    }

    private static String formatValue(Object value) {
        if (value instanceof String text && text.isEmpty()) {
            return I18n.get("tooltipoverhaul.config.empty_value");
        }

        if (value instanceof Double number) {
            return trimDouble(number);
        }

        if (value instanceof Float number) {
            return trimDouble(number);
        }

        if (value instanceof Enum<?> enumeration) {
            return prettify(enumeration.name());
        }

        return String.valueOf(value);
    }

    private static String trimDouble(double value) {
        return value == Math.floor(value) && !Double.isInfinite(value) ? String.valueOf((long) value) : String.valueOf(value);
    }

    void writeToField() {
        binding.writeToField();
    }

    @Override
    protected boolean canReset() {
        return binding.canReset();
    }

    @Override
    protected void reset() {
        binding.resetToDefault();
    }

    boolean resetToDefault() {
        final boolean changed = canReset();
        reset();
        return changed;
    }

    boolean isEditing() {
        return widget instanceof EditBox box && box.isFocused() || widget instanceof ConfigSlider slider && slider.isEditing();
    }

    @Override
    protected void prepareWidgetWidth(int rowWidth) {
        if (widget instanceof StyledEditBox) {
            fitWidget(Math.min(preferredWidth + accessoryWidth(), rowWidth / 2));
        }

    }

    @Override
    protected int accessoryWidth() {
        if (!(widget instanceof EditBox editBox)) {
            return 0;
        }

        return isFrameOverlay() ? 22 : meta.color() ? colorEntries(editBox.getValue()).size() * 14 + 2 : 0;
    }

    @Override
    protected int renderAccessories(GuiGraphics graphics, int mouseX, int mouseY, int widgetX, int widgetY) {
        swatchHits.clear();

        swatchHovered = false;
        int leftmost = widgetX;
        if (meta.color() && widget instanceof EditBox editBox) {
            int swatchX = widgetX - 16;
            final int swatchY = currentY + (height - 12) / 2;
            final List<String> parts = colorEntries(editBox.getValue());
            for (int partIndex = parts.size() - 1; partIndex >= 0; partIndex--) {
                final String part = parts.get(partIndex);
                if (!(part.startsWith("#") || part.startsWith("0x") || part.startsWith("0X"))) {
                    continue;
                }

                final boolean hovered = mouseX >= swatchX && mouseX < swatchX + 12 && mouseY >= swatchY && mouseY < swatchY + 12;
                swatchHovered |= hovered;
                drawColorSwatch(graphics, swatchX, swatchY, 12, ConfigColorParser.parseColor(part), hovered);

                swatchHits.add(new int[]{swatchX, swatchY, partIndex, 12});

                leftmost = swatchX;
                swatchX -= 14;
            }

        }

        if (isFrameOverlay() && widget instanceof EditBox) {
            final int catalogX = widgetX - 22;
            final boolean hovered = mouseX >= catalogX && mouseX < catalogX + 18 && mouseY >= widgetY && mouseY < widgetY + 18;
            ConfigIconButton.drawFace(graphics, ConfigIconButton.Icon.MENU, catalogX, widgetY, 18, 18, hovered ? 1f : 0f, 0xFF);
            swatchHits.add(new int[]{catalogX, widgetY, CATALOG_HIT, 18});
            leftmost = catalogX;
        }

        return leftmost;
    }

}