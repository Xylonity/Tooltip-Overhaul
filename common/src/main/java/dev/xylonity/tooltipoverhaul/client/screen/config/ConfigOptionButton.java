package dev.xylonity.tooltipoverhaul.client.screen.config;

import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;

import org.jetbrains.annotations.Nullable;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Function;

import static dev.xylonity.tooltipoverhaul.client.screen.config.ConfigMotion.*;
import static dev.xylonity.tooltipoverhaul.client.screen.config.ConfigScreenStyle.*;
import static dev.xylonity.tooltipoverhaul.client.util.ColorUtils.mixRgb;
import static dev.xylonity.tooltipoverhaul.client.util.ColorUtils.withAlpha;

final class ConfigOptionButton<T> extends AbstractWidget {

    private static final int CYCLE_SLIDE = 12;

    private final List<T> options;
    private final int accent;
    private final Function<T, String> id;
    private final Function<T, String> label;
    private final Consumer<T> onChange;
    private final Runnable beforeChange;
    private final ConfigModalHost modals;
    private boolean cycles;
    private int index;
    private float hoverAnimation;
    private float openAnimation;
    private @Nullable ConfigDropdown dropdown;

    private String previousLabel = "";
    private int slideDirection = 1;
    private long changedAt;

    ConfigOptionButton(int x, int y, int width, int height, List<T> options, T current, int accent, Function<T, String> id, Function<T, String> label, Consumer<T> onChange, Runnable beforeChange, ConfigModalHost modals) {
        super(x, y, width, height, Component.empty());
        if (options.isEmpty()) {
            throw new IllegalArgumentException("A configuration option button needs at least one option");
        }

        this.options = List.copyOf(options);
        this.accent = accent;
        this.id = id;
        this.label = label;
        this.onChange = onChange;
        this.beforeChange = beforeChange;
        this.modals = modals;
        this.cycles = options.size() <= 3;
        this.index = Math.max(0, this.options.indexOf(current));
    }

    ConfigOptionButton<T> withDropdown() {
        cycles = false;
        return this;
    }

    T getCurrent() {
        return options.get(index);
    }

    void setCurrent(Object value) {
        for (int i = 0; i < options.size(); i++) {
            if (Objects.equals(options.get(i), value)) {
                moveTo(i, i > index ? 1 : -1);
                return;
            }

        }

    }

    private void moveTo(int next, int direction) {
        if (next == index) {
            return;
        }

        previousLabel = label.apply(getCurrent());
        slideDirection = direction;
        changedAt = Util.getMillis();
        index = next;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (!active || !visible || button != 0 && !(cycles && button == 1) || !clicked(mouseX, mouseY)) {
            return false;
        }

        beforeChange.run();

        if (cycles) {
            final int step = button == 1 ? -1 : 1;
            moveTo(Math.floorMod(index + step, options.size()), step);
            onChange.accept(getCurrent());
        }
        else {
            dropdown = new ConfigDropdown(ConfigPopup.Anchor.of(this), options.stream().map(value -> new ConfigDropdown.Option(id.apply(value), label.apply(value))).toList(),
                    id.apply(getCurrent()), this::select, accent);
            modals.open(dropdown);
        }

        playDownSound(Minecraft.getInstance().getSoundManager());

        return true;
    }

    private void select(String selectedId) {
        for (int i = 0; i < options.size(); i++) {
            if (id.apply(options.get(i)).equals(selectedId)) {
                index = i;
                onChange.accept(getCurrent());
                return;
            }

        }

    }

    @Override
    protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        hoverAnimation = approach(hoverAnimation, isHovered() ? 1f : 0f, isHovered() ? 16f : 8f);
        openAnimation = approach(openAnimation, modals.isShowing(dropdown) ? 1f : 0f, 14f);

        if (cycles) {
            renderCycle(graphics);
            return;
        }

        final Font font = Minecraft.getInstance().font;
        final float lit = Math.max(smooth(hoverAnimation), openAnimation);
        final int textX = getX() + 6;
        final int textRight = ConfigDropdown.renderFace(graphics, this, lit, openAnimation, accent);
        graphics.drawString(font, ellipsize(font, label.apply(getCurrent()), textRight - textX), textX, textY(font), opaque(labelColor(lit)), false);
    }

    private int textY(Font font) {
        return getY() + (height - font.lineHeight) / 2 + 1;
    }

    private int labelColor(float lit) {
        return "inherit".equals(id.apply(getCurrent())) ? mixRgb(TEXT_MUTED, TEXT_SOFT, lit) : mixRgb(TEXT_LABEL, 0xFFFFFF, lit);
    }

    private void renderCycle(GuiGraphics graphics) {
        final Font font = Minecraft.getInstance().font;
        final int x0 = getX();
        final int y0 = getY();
        final int x1 = x0 + width;
        final float lit = smooth(hoverAnimation);
        frame(graphics, x0, y0, x1, y0 + height, opaque(mixRgb(FIELD, FIELD_HOVER, lit)), opaque(mixRgb(FIELD_BORDER, FIELD_BORDER_HOVER, lit)), 1);

        final int chevronColor = opaque(mixRgb(0x56565D, 0xB0B0B7, lit));
        final int chevronY = y0 + (height - PixelIcon.CHEVRON_LEFT.height) / 2;
        PixelIcon.CHEVRON_LEFT.draw(graphics, x0 + 5 - Math.round(lit), chevronY, chevronColor);
        PixelIcon.CHEVRON_RIGHT.draw(graphics, x1 - 5 - PixelIcon.CHEVRON_RIGHT.width + Math.round(lit), chevronY, chevronColor);

        final int color = labelColor(lit);
        final String current = label.apply(getCurrent());
        final float progress = ease((Util.getMillis() - changedAt) / 240f);

        ConfigMotion.enableScissor(graphics, x0 + 10, y0, x1 - 10, y0 + height);

        drawSliding(graphics, font, previousLabel, -slideDirection * progress * CYCLE_SLIDE, 1f - progress, color);
        drawSliding(graphics, font, current, slideDirection * (1f - progress) * CYCLE_SLIDE, progress, color);

        graphics.disableScissor();
    }

    private void drawSliding(GuiGraphics graphics, Font font, String text, float offset, float visibility, int color) {
        final int alpha = (int) (0xFF * visibility);
        if (alpha < 0x08) {
            return;
        }

        final String shown = ellipsize(font, text, width - 22);
        graphics.pose().pushPose();

        graphics.pose().translate(offset, 0f, 0f);
        graphics.drawString(font, shown, getX() + (width - font.width(shown) + 1) / 2, textY(font), withAlpha(color, alpha), false);

        graphics.pose().popPose();
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
        ;;
    }

}