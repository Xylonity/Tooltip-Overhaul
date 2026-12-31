package dev.xylonity.tooltipoverhaul.client.screen.config;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.xylonity.tooltipoverhaul.client.frame.CustomFrameLoader;
import dev.xylonity.tooltipoverhaul.client.style.vignette.parser.VignetteEntry;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import dev.xylonity.tooltipoverhaul.config.parser.ConfigColorParser;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;

import static dev.xylonity.tooltipoverhaul.client.screen.config.ConfigScreenStyle.*;
import static dev.xylonity.tooltipoverhaul.client.util.ColorUtils.formatHex;
import static dev.xylonity.tooltipoverhaul.client.util.ColorUtils.withAlpha;

/**
 * Ordered vignette composition screen
 */
public final class VignetteEditorScreen extends AbstractFrameSubEditorScreen {

    private static final VignetteEntry DEFAULT_ENTRY = new VignetteEntry("circular", "top_left", 0x803B82F6, 0.75f, 0, 0, true);

    private final List<VignetteEntry> entries = new ArrayList<>();
    private final ConfigSlider[] sliders = new ConfigSlider[3];
    private final float[] previous = new float[3];
    private int selected = -1;
    private boolean combined = true;

    public VignetteEditorScreen(Screen parent, JsonObject root, JsonObject entry, ItemStack sample, int accent, Consumer<JsonObject> apply) {
        super(text("vignette_title"), parent, root, entry, sample, accent, apply);
        readEntries();
    }

    private void readEntries() {
        entries.clear();
        for (String raw : CustomFrameLoader.parseFrame(root, draft).vignettes()) {
            final List<VignetteEntry> parsed = VignetteEntry.Parser.from(raw);
            if (!raw.isBlank() && parsed.isEmpty()) {
                throw new IllegalArgumentException("Invalid vignette: " + raw);
            }

            entries.addAll(parsed);
        }

        selected = entries.isEmpty() ? -1 : Mth.clamp(selected, 0, entries.size() - 1);
    }

    @Override
    protected int entryCount() {
        return entries.size();
    }

    @Override
    protected Component subtitle() {
        return text("vignette_subtitle");
    }

    @Override
    protected int toolbarHeight() {
        return 22;
    }

    @Override
    protected void addToolbarWidgets() {
        final int buttonWidth = (listWidth() - 8) / 3;
        final int buttonY = listBottom() + 4;
        addRenderableWidget(new ConfigIconButton(listLeft(), buttonY, buttonWidth, ConfigIconButton.Icon.ADD, text("vignette_add"), button -> {
            commitControls();
            entries.add(DEFAULT_ENTRY);
            selected = entries.size() - 1;
            saveEntries();
            buildControls();
            refreshNavigation();
        }));
        addRenderableWidget(new ConfigIconButton(listLeft() + buttonWidth + 4, buttonY, buttonWidth, ConfigIconButton.Icon.COPY, text("vignette_copy"), button -> {
            if (selected < 0) {
                return;
            }

            commitControls();
            entries.add(selected + 1, entries.get(selected));
            selected++;
            saveEntries();
            buildControls();
            refreshNavigation();
        }));
        addRenderableWidget(new ConfigIconButton(listLeft() + (buttonWidth + 4) * 2, buttonY, buttonWidth, ConfigIconButton.Icon.TRASH, text("vignette_delete"), button -> {
            if (selected < 0) {
                return;
            }

            entries.remove(selected);
            selected = Math.min(selected, entries.size() - 1);
            saveEntries();
            buildControls();
            refreshNavigation();
        }));
        addRenderableWidget(new FlatButton(previewLeft(), formTop(), previewWidth(), 18, text(combined ? "vignette_combined" : "vignette_solo"), button -> {
            commitControls();
            combined = !combined;
            button.setMessage(text(combined ? "vignette_combined" : "vignette_solo"));
        }, accent));

    }

    private ConfigOptionButton<String> choiceButton(int x, int width, List<String> options, String current, Consumer<String> change) {
        return new ConfigOptionButton<>(x, 0, width, 18, options, current, accent, value -> value, value -> text("option." + value).getString(), change, this::commitControls, modals);
    }

    @Override
    protected void buildControls() {
        clearControls();
        Arrays.fill(sliders, null);

        int x = formLeft() + 8;
        final int width = formWidth() - 22;
        final int fieldX = x + width / 2;
        if (selected >= 0) {
            VignetteEntry entry = entries.get(selected);
            addControl(new ToggleButton(entry.enabled(), accent, this::toggleSelected), text("vignette_enabled"), description("enabled"), "vignettes[" + selected + "].enabled");

            final ConfigOptionButton<String> typeButton = choiceButton(fieldX, width / 2, VignetteEntry.TYPES, entry.type(), value -> {
                commitControls();
                replace(entries.get(selected).withType(value));
            });
            addControl(typeButton, text("vignette_type"), description("type"), "vignettes[" + selected + "].type", () -> !entries.get(selected).type().equals(DEFAULT_ENTRY.type()), () -> {
                commitControls();
                replace(entries.get(selected).withType(DEFAULT_ENTRY.type()));
                typeButton.setCurrent(DEFAULT_ENTRY.type());
            });

            final ConfigOptionButton<String> positionButton = choiceButton(fieldX, width / 2, VignetteEntry.POSITIONS, entry.position(), value -> {
                commitControls();
                replace(entries.get(selected).withPosition(value));
            });
            addControl(positionButton, text("vignette_position"), description("position"), "vignettes[" + selected + "].position", () -> !entries.get(selected).position().equals(DEFAULT_ENTRY.position()), () -> {
                commitControls();
                replace(entries.get(selected).withPosition(DEFAULT_ENTRY.position()));
                positionButton.setCurrent(DEFAULT_ENTRY.position());
            });

            final StyledEditBox colorBox = new StyledEditBox(font, fieldX, 0, width / 2, 18, Component.empty(), accent);
            colorBox.setValue(formatHex(entry.color(), true));
            colorBox.setResponder(value -> {
                if (!isHexColor(value)) {
                    return;
                }

                replace(entries.get(selected).withColor(ConfigColorParser.parseColor(value)));
            });
            addColorControl(colorBox, text("vignette_color"), description("color"), "vignettes[" + selected + "].color", () -> entries.get(selected).color(), anchor -> {
                commitControls();
                modals.open(new ColorLevelPicker(anchor, accent, entries.get(selected).color(), true, true, color -> {
                    replace(entries.get(selected).withColor(color));
                    colorBox.setValue(formatHex(color, true));
                }));
            }, () -> entries.get(selected).color() != DEFAULT_ENTRY.color(), () -> {
                commitControls();
                colorBox.setValue(formatHex(DEFAULT_ENTRY.color(), true));
            });

            final float[] values = {entry.radius(), entry.extraPositionX(), entry.extraPositionY()};
            final float[] fallback = {DEFAULT_ENTRY.radius(), DEFAULT_ENTRY.extraPositionX(), DEFAULT_ENTRY.extraPositionY()};
            final float[] minimum = {0, -200, -200};
            final float[] maximum = {3, 200, 200};
            for (int i = 0; i < sliders.length; i++) {
                previous[i] = values[i];
                sliders[i] = new ConfigSlider(fieldX, 0, width / 2, 18, Math.min(minimum[i], values[i]), Math.max(maximum[i], values[i]), values[i], i > 0, accent);
                final String[] labels = {"radius", "offset_x", "offset_y"};
                final String[] keys = {"radius", "extraPositionX", "extraPositionY"};
                final int slot = i;
                addControl(sliders[i], text("vignette_" + labels[i]), description(labels[i]), "vignettes[" + selected + "]." + keys[i], () -> sliders[slot].differsFrom(fallback[slot]), () -> {
                    commitControls();
                    sliders[slot].setValueRaw(fallback[slot]);
                    syncControls();
                });
            }

        }

        addControl(new FlatButton(x, 0, width, 18, text("vignette_inherit"), button -> {
            draft.remove("vignettes");
            readEntries();
            buildControls();
            refreshNavigation();
        }, accent), text("vignette_inherit"), description("inherit"), "vignettes");

    }

    private static String description(String key) {
        return text("vignette_" + key + ".desc").getString();
    }

    private void toggleSelected() {
        commitControls();
        replace(entries.get(selected).withEnabled(!entries.get(selected).enabled()));
    }

    private void saveEntries() {
        JsonArray array = new JsonArray();
        for (VignetteEntry entry : entries) {
            array.add(entry.serialize());
        }

        draft.add("vignettes", array);
    }

    private void replace(VignetteEntry entry) {
        entries.set(selected, entry);
        saveEntries();
    }

    @Override
    protected void syncControls() {
        if (selected < 0 || sliders[0] == null) {
            return;
        }

        final float radius = (float) sliders[0].getValueRaw();
        final float x = (float) sliders[1].getValueRaw();
        final float y = (float) sliders[2].getValueRaw();
        if (radius == previous[0] && x == previous[1] && y == previous[2]) {
            return;
        }

        previous[0] = radius;
        previous[1] = x;
        previous[2] = y;
        replace(entries.get(selected).withSize(radius, Math.round(x), Math.round(y)));
    }

    @Override
    protected int selectedEntryIndex() {
        return selected;
    }

    @Override
    protected Component navigationTitle() {
        final long enabled = entries.stream().filter(VignetteEntry::enabled).count();
        return Component.translatable("tooltipoverhaul.config.frames.vignettes_active", enabled == entries.size() ? enabled : enabled + " / " + entries.size());
    }

    @Override
    protected Component entryLabel(int index) {
        return text("option." + entries.get(index).type());
    }

    @Override
    protected String entryDetail(int index) {
        if (listWidth() < 120 || !entries.get(index).enabled()) {
            return "";
        }

        return Long.toString(entries.subList(0, index + 1).stream().filter(VignetteEntry::enabled).count());
    }

    @Override
    protected boolean canReorder() {
        return true;
    }

    @Override
    protected boolean entryFaded(int index) {
        return !entries.get(index).enabled();
    }

    @Override
    protected void moveEntry(int from, int target) {
        entries.add(target, entries.remove(from));
        selected = target;
        saveEntries();
        refreshControls();
    }

    @Override
    protected void renderEntryIcon(GuiGraphics graphics, int index, int x, int y, int alpha) {
        final VignetteEntry entry = entries.get(index);
        frame(graphics, x + 1, y + 1, x + 15, y + 15, withAlpha(FIELD, alpha), withAlpha(FIELD_BORDER_HOVER, alpha), 1);

        final int anchor = VignetteEntry.POSITIONS.indexOf(entry.position());
        if (anchor >= 0) {
            final int cellX = x + 2 + anchor % 3 * 4;
            final int cellY = y + 2 + anchor / 3 * 4;
            graphics.fill(cellX, cellY, cellX + 4, cellY + 4, withAlpha(entry.color(), alpha));
        }

    }

    @Override
    protected void selectEntry(int index) {
        commitControls();
        selected = index;
        buildControls();
    }

    @Override
    protected void configurePreview(JsonObject previewEntry) {
        if (!combined && selected >= 0) {
            final JsonArray array = new JsonArray();
            array.add(entries.get(selected).withEnabled(true).serialize());
            previewEntry.add("vignettes", array);
        }

    }

}
