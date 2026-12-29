package dev.xylonity.tooltipoverhaul.client.screen.config;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.xylonity.tooltipoverhaul.client.frame.FrameTemplates;
import dev.xylonity.tooltipoverhaul.client.style.effect.internal.EffectCatalog;
import dev.xylonity.tooltipoverhaul.client.style.effect.internal.EffectParameter;
import dev.xylonity.tooltipoverhaul.client.style.effect.internal.EffectSettings;
import dev.xylonity.tooltipoverhaul.config.TooltipsConfig;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import dev.xylonity.tooltipoverhaul.config.parser.ConfigColorParser;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;

import static dev.xylonity.tooltipoverhaul.client.screen.config.ConfigScreenStyle.*;
import static dev.xylonity.tooltipoverhaul.client.util.ColorUtils.*;

/**
 * Effect composition screen
 */
public final class EffectEditorScreen extends AbstractFrameSubEditorScreen {

    private static final String[] SETTINGS = { "speed", "intensity", "density" };
    private static final EffectParameter[] PARAMETERS = EffectParameter.values();

    private final List<String> active = new ArrayList<>();
    private final ConfigSlider[] sliders = new ConfigSlider[SETTINGS.length + PARAMETERS.length];
    private final float[] previous = new float[sliders.length];

    /// Values the effect has when the entry sets nothing for it
    private final float[] inherited = new float[sliders.length];
    private int[] inheritedPalette;

    private String selected = EffectCatalog.IDS.get(0);
    private boolean combined;
    private int[] palette;
    private final boolean settings;

    public EffectEditorScreen(Screen parent, JsonObject root, JsonObject entry, ItemStack sample, int accent, Consumer<JsonObject> apply) {
        this(parent, root, entry, sample, accent, apply, true);
    }

    public EffectEditorScreen(Screen parent, JsonObject entry, int accent, Consumer<JsonObject> apply) {
        this(parent, new JsonObject(), entry, ItemStack.EMPTY, accent, apply, false);
    }

    private EffectEditorScreen(Screen parent, JsonObject root, JsonObject entry, ItemStack sample, int accent, Consumer<JsonObject> apply, boolean settings) {
        super(text("effect_title"), parent, root, entry, sample, accent, apply);
        this.settings = settings;
        final JsonObject resolved = FrameTemplates.resolve(this.root, this.draft);
        String effects = resolved.has("specialEffect") ? resolved.get("specialEffect").getAsString() : TooltipsConfig.EFFECTS;
        for (String id : effects.split("[;,]")) {
            String key = EffectCatalog.canonical(id);
            if (!key.isEmpty() && !key.equals("none") && !active.contains(key)) {
                active.add(key);
            }

        }

        for (String id : active) {
            if (EffectCatalog.IDS.contains(id)) {
                selected = id;
                break;
            }

        }

    }

    @Override
    protected int entryCount() {
        return EffectCatalog.IDS.size();
    }

    @Override
    protected Component subtitle() {
        return text("effect_subtitle");
    }

    @Override
    protected void addToolbarWidgets() {
        addRenderableWidget(new FlatButton(previewLeft(), formTop(), previewWidth(), 18, text(combined ? "effect_combined" : "effect_solo"),
                button -> {
                        syncControls();
                        combined = !combined;
                        rebuildScreen();
        }, accent));

    }

    @Override
    protected void buildControls() {
        clearControls();
        Arrays.fill(sliders, null);

        final JsonObject bare = draft.deepCopy();
        removeSettings(bare);

        final EffectSettings values = resolveSettings(draft);
        final EffectSettings base = resolveSettings(bare);
        palette = paletteOf(values);
        inheritedPalette = paletteOf(base);

        final int x = formLeft() + 8;
        final int width = formWidth() - 22;
        addOrderedControl(new ToggleButton(active.contains(selected), accent, this::toggleSelected),
                new OrderStepper(() -> active.indexOf(selected), active::size, text("effect_earlier"), text("effect_later"), this::reorder),
                Component.literal(effectName(selected)), "specialEffect");

        if (!settings) {
            return;
        }

        final float[] initial = {values.speed(), values.intensity(), values.density()};
        final float[] baseInitial = {base.speed(), base.intensity(), base.density()};
        final float[] maximum = {EffectSettings.MAX_SPEED, 1, EffectSettings.MAX_DENSITY};
        for (int i = 0; i < sliders.length; i++) {
            final EffectParameter parameter = i < SETTINGS.length ? null : PARAMETERS[i - SETTINGS.length];
            if (parameter != null && !parameter.supports(selected)) {
                continue;
            }

            previous[i] = parameter == null ? initial[i] : values.value(parameter);
            inherited[i] = parameter == null ? baseInitial[i] : base.value(parameter);
            sliders[i] = new ConfigSlider(x + width / 2, 0, width / 2, 18, parameter == null ? 0 : parameter.minimum(),
                    parameter == null ? maximum[i] : parameter.maximum(), previous[i], parameter != null && parameter.integer(), accent);

            final String key = settingKey(i);
            sliders[i].setMessage(text("effect_" + key));
            final String descriptionKey = "tooltipoverhaul.config.frames.effect_" + key + ".desc";

            final int slot = i;
            addControl(sliders[i], text("effect_" + key),
                    I18n.exists(descriptionKey) ? I18n.get(descriptionKey) : "",
                    "effectSettings." + selected + "." + key, () -> sliders[slot].differsFrom(inherited[slot]), () -> {sliders[slot].setValueRaw(inherited[slot]);syncControls();
            });

        }

        for (int i = 0; i < 3; i++) {
            final int channel = i;
            final StyledEditBox colorBox = new StyledEditBox(font, x + width / 2, 0, width / 2, 18, Component.empty(), accent);
            colorBox.setValue(formatHex(0xFF000000 | palette[i], false));
            colorBox.setResponder(value -> {
                if (!isHexColor(value)) {
                    return;
                }

                syncControls();

                palette[channel] = 0xFF000000 | ConfigColorParser.parseColor(value) & 0xFFFFFF;
                writePalette();
            });
            final Component label = Component.translatable("tooltipoverhaul.config.frames.effect_color", i + 1);
            addColorControl(colorBox, label, "", "effectSettings." + selected + ".colors[" + i + "]", () -> 0xFF000000 | palette[channel], anchor -> {
                syncControls();
                modals.open(new ColorLevelPicker(anchor, accent, palette[channel], false, false, argb -> {
                    palette[channel] = 0xFF000000 | argb & 0xFFFFFF;
                    writePalette();
                    colorBox.setValue(formatHex(0xFF000000 | palette[channel], false));
                }));

            }, () -> palette[channel] != inheritedPalette[channel], () -> {

                syncControls();
                palette[channel] = inheritedPalette[channel];
                writePalette();
                colorBox.setValue(formatHex(0xFF000000 | palette[channel], false));
            });

        }

        addControl(new FlatButton(x, 0, width, 18, text("effect_inherit"), button -> {
            removeSettings(draft);
            refreshControls();
        }, accent), text("effect_inherit"), text("effect_inherit.desc").getString(), "effectSettings." + selected);

    }

    private static String settingKey(int index) {
        return index < SETTINGS.length ? SETTINGS[index] : PARAMETERS[index - SETTINGS.length].key();
    }

    private void writePalette() {
        if (Arrays.equals(palette, inheritedPalette)) {
            removeSetting("colors");
            return;
        }

        final JsonArray colors = new JsonArray();
        for (int color : palette) {
            colors.add(formatHex(0xFF000000 | color, false));
        }

        effectValues().add("colors", colors);
    }

    private JsonObject effectValues() {
        if (!draft.has("effectSettings")) {
            draft.add("effectSettings", new JsonObject());
        }

        final JsonObject settings = draft.getAsJsonObject("effectSettings");
        final String key = settingsKey(draft);
        if (!settings.has(key)) {
            settings.add(key, new JsonObject());
        }

        return settings.getAsJsonObject(key);
    }

    private String settingsKey(JsonObject entry) {
        //the entry may still use an old name of the effect
        if (entry.has("effectSettings")) {
            for (final String key : entry.getAsJsonObject("effectSettings").keySet()) {
                if (EffectCatalog.canonical(key).equals(selected)) {
                    return key;
                }

            }

        }

        return selected;
    }

    private void removeSettings(JsonObject entry) {
        if (!entry.has("effectSettings")) {
            return;
        }

        final JsonObject settings = entry.getAsJsonObject("effectSettings");
        settings.remove(settingsKey(entry));
        if (settings.size() == 0) {
            entry.remove("effectSettings");
        }

    }

    private void removeSetting(String key) {
        if (!draft.has("effectSettings") || !draft.getAsJsonObject("effectSettings").has(settingsKey(draft))) {
            return;
        }

        effectValues().remove(key);
        if (effectValues().size() == 0) {
            removeSettings(draft);
        }

    }

    private EffectSettings resolveSettings(JsonObject entry) {
        return EffectSettings.parse(FrameTemplates.resolve(root, entry)).forEffect(selected, false);
    }

    private int[] paletteOf(EffectSettings values) {
        return values.colors().isEmpty() ? EffectCatalog.palette(selected) : values.colors().stream().mapToInt(Integer::intValue).toArray();
    }

    private void saveActive() {
        draft.addProperty("specialEffect", active.isEmpty() ? "none" : String.join(", ", active));
    }

    private void toggleSelected() {
        syncControls();
        if (!active.remove(selected)) {
            active.add(selected);
        }

        saveActive();
    }

    private void reorder(int delta) {
        syncControls();
        final int from = active.indexOf(selected);
        final int to = from + delta;
        if (from < 0 || to < 0 || to >= active.size()) {
            return;
        }

        active.remove(from);
        active.add(to, selected);
        saveActive();
    }

    @Override
    protected void syncControls() {
        for (int i = 0; i < sliders.length; i++) {
            if (sliders[i] == null) {
                continue;
            }

            final float value = (float) sliders[i].getValueRaw();
            if (Math.abs(value - previous[i]) < 0.0001f) {
                continue;
            }

            previous[i] = value;
            if (sliders[i].differsFrom(inherited[i])) {
                effectValues().addProperty(settingKey(i), value);
            }
            else {
                removeSetting(settingKey(i));
            }

        }

    }

    private String effectName(String id) {
        final String translation = "tooltipoverhaul.effect." + id;
        if (I18n.exists(translation)) {
            return Component.translatable(translation).getString();
        }

        return prettify(id);
    }

    @Override
    protected Component navigationTitle() {
        return Component.translatable("tooltipoverhaul.config.frames.effects_active", active.size());
    }

    @Override
    protected int selectedEntryIndex() {
        return EffectCatalog.IDS.indexOf(selected);
    }

    @Override
    protected Component entryLabel(int index) {
        return Component.literal(effectName(EffectCatalog.IDS.get(index)));
    }

    @Override
    protected String entryDetail(int index) {
        final int order = active.indexOf(EffectCatalog.IDS.get(index));
        return order < 0 ? "" : Integer.toString(order + 1);
    }

    @Override
    protected void renderEntryIcon(GuiGraphics graphics, int index, int x, int y, int alpha) {
        if (active.contains(EffectCatalog.IDS.get(index))) {
            PixelIcon.CHECK.draw(graphics, x + 5, y + 6, withAlpha(accent, alpha));
        }
        else {
            graphics.fill(x + 6, y + 6, x + 9, y + 9, withAlpha(FIELD_BORDER_HOVER, alpha));
        }

    }

    @Override
    protected void selectEntry(int index) {
        syncControls();
        selected = EffectCatalog.IDS.get(index);
        buildControls();
    }

    @Override
    protected void configurePreview(JsonObject previewEntry) {
        previewEntry.addProperty("specialEffect", combined ? active.isEmpty() ? "none" : String.join(", ", active) : selected);
    }

}
