package dev.xylonity.tooltipoverhaul.client.screen.config;

import dev.xylonity.tooltipoverhaul.config.parser.ConfigColorParser;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

import org.jetbrains.annotations.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static dev.xylonity.tooltipoverhaul.client.screen.config.ConfigMotion.approach;
import static dev.xylonity.tooltipoverhaul.client.screen.config.ConfigMotion.smooth;
import static dev.xylonity.tooltipoverhaul.client.screen.config.ConfigScreenStyle.*;
import static dev.xylonity.tooltipoverhaul.client.util.ColorUtils.formatHex;
import static dev.xylonity.tooltipoverhaul.client.util.ColorUtils.mixRgb;

final class PresetColorButton extends AbstractWidget {

    private static final String CUSTOM = "custom";

    private final List<String> presets;
    private final int accent;
    private final ConfigModalHost modals;
    private String value;
    private float hoverAnimation;
    private float openAnimation;
    private @Nullable ConfigPopup popup;

    /**
     * Wide enough for its longest preset
     */
    static int preferredWidth(List<String> presets) {
        final Font font = Minecraft.getInstance().font;
        final int widest = presets.stream().mapToInt(preset -> font.width(presetLabel(preset))).max().orElse(0);
        return Mth.clamp(widest + 32, 120, 180);
    }

    PresetColorButton(int x, int y, int width, int height, List<String> presets, String current, int accent, ConfigModalHost modals) {
        super(x, y, width, height, Component.empty());
        this.presets = List.copyOf(presets);
        this.accent = accent;
        this.modals = modals;
        this.value = current;
    }

    String getValue() {
        return value;
    }

    void setValue(String value) {
        this.value = value;
    }

    private boolean isPreset() {
        return presets.contains(value.trim().toLowerCase(Locale.ROOT));
    }

    private int currentArgb() {
        return isPreset() ? 0xFFFFFFFF : ConfigColorParser.parseColor(value.trim());
    }

    private static String presetLabel(String preset) {
        final String key = "tooltipoverhaul.config.frames.option." + preset;
        return I18n.exists(key) ? I18n.get(key) : prettify(preset);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (!active || !visible || button != 0 || !clicked(mouseX, mouseY)) {
            return false;
        }

        final List<ConfigDropdown.Option> choices = new ArrayList<>();
        for (final String preset : presets) {
            choices.add(new ConfigDropdown.Option(preset, presetLabel(preset)));
        }

        choices.add(new ConfigDropdown.Option(CUSTOM, I18n.get("tooltipoverhaul.config.custom_color")));

        popup = new ConfigDropdown(ConfigPopup.Anchor.of(this), choices, isPreset() ? value.trim().toLowerCase(Locale.ROOT) : CUSTOM, this::select, accent);
        modals.open(popup);

        playDownSound(Minecraft.getInstance().getSoundManager());

        return true;
    }

    private void select(String selected) {
        if (!selected.equals(CUSTOM)) {
            value = selected;
            return;
        }

        popup = new ColorLevelPicker(ConfigPopup.Anchor.of(this), accent, currentArgb(), false, argb -> value = formatHex(argb, false));
        modals.open(popup);
    }

    @Override
    protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        hoverAnimation = approach(hoverAnimation, isHovered() ? 1f : 0f, isHovered() ? 16f : 8f);
        openAnimation = approach(openAnimation, modals.isShowing(popup) ? 1f : 0f, 14f);

        final Font font = Minecraft.getInstance().font;
        final float lit = Math.max(smooth(hoverAnimation), openAnimation);
        final int textRight = ConfigDropdown.renderFace(graphics, this, lit, openAnimation, accent);
        final boolean preset = isPreset();
        int textX = getX() + 6;
        if (!preset) {
            frame(graphics, getX() + 4, getY() + 4, getX() + height - 4, getY() + height - 4, opaque(currentArgb()), opaque(FIELD_BORDER_HOVER), 1);
            textX = getX() + height;
        }

        final String text = preset ? presetLabel(value.trim().toLowerCase(Locale.ROOT)) : value.trim().toUpperCase(Locale.ROOT);
        graphics.drawString(font, ellipsize(font, text, textRight - textX), textX, getY() + (height - font.lineHeight) / 2 + 1, opaque(mixRgb(TEXT_LABEL, 0xFFFFFF, lit)), false);
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
        ;;
    }

}
