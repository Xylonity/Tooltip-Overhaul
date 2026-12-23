package dev.xylonity.tooltipoverhaul.client.screen.config;

import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import org.lwjgl.glfw.GLFW;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;

import static dev.xylonity.tooltipoverhaul.client.screen.config.ConfigMotion.*;
import static dev.xylonity.tooltipoverhaul.client.screen.config.ConfigScreenStyle.*;
import static dev.xylonity.tooltipoverhaul.client.util.ColorUtils.mixRgb;
import static dev.xylonity.tooltipoverhaul.client.util.ColorUtils.withAlpha;

/**
 * List of options to pick one from, copy
 * https://github.com/Xylonity/Knight-Lib/blob/1.20.1/common/src/main/java/dev/xylonity/knightlib/client/screen/config/ConfigPopup.java
 */
final class ConfigDropdown extends ConfigPopup {

    private static final int ROW = 14;
    private static final int SEARCH = 16;

    private final List<Option> options;
    private final String selected;
    private final Consumer<String> choose;
    private final @Nullable SearchBox search;
    private final int widest;

    private final List<Option> filtered = new ArrayList<>();
    private final Map<Option, Float> hoverAnimations = new HashMap<>();
    private final ConfigScroll.Scroller scroller = new ConfigScroll.Scroller();

    private int cursor = -1;
    private boolean revealPending;

    private @Nullable Option cutOption;
    private long cutSince;

    private int listTop;
    private int listBottom;
    private int listRight;

    ConfigDropdown(Anchor anchor, List<Option> options, String selected, Consumer<String> choose, int accent) {
        super(anchor, accent);
        this.options = List.copyOf(options);
        this.selected = selected;
        this.choose = choose;
        this.widest = options.stream().mapToInt(option -> font.width(option.label())).max().orElse(0);

        if (options.size() > 8) {
            search = new SearchBox(font, 0, 0, 100, SEARCH, accent);
            search.setFocused(true);
            search.setResponder(query -> filter());
        }
        else {
            search = null;
        }

        filter();

        for (int i = 0; i < filtered.size(); i++) {
            if (filtered.get(i).value().equals(selected)) {
                cursor = i;
                revealPending = true;
            }

        }

    }

    static int renderFace(GuiGraphics graphics, AbstractWidget button, float lit, float open, int accent) {
        final int x1 = button.getX() + button.getWidth();
        final int y0 = button.getY();
        final int border = mixRgb(mixRgb(FIELD_BORDER, FIELD_BORDER_HOVER, lit), accent, open);
        frame(graphics, button.getX(), y0, x1, y0 + button.getHeight(), opaque(mixRgb(FIELD, FIELD_HOVER, lit)), opaque(border), 1);

        final PixelIcon chevron = open > 0.5f ? PixelIcon.CHEVRON_UP : PixelIcon.CHEVRON_DOWN;
        final int chevronX = x1 - 6 - chevron.width;
        chevron.draw(graphics, chevronX, y0 + (button.getHeight() - chevron.height) / 2, opaque(mixRgb(0x6A6A72, 0xC8C8CE, lit)));

        return chevronX - 5;
    }

    private void filter() {
        final String query = search == null ? "" : search.getValue().trim().toLowerCase(Locale.ROOT);
        filtered.clear();
        for (final Option option : options) {
            if (option.label().toLowerCase(Locale.ROOT).contains(query) || option.value().toLowerCase(Locale.ROOT).contains(query)) {
                filtered.add(option);
            }

        }

        cursor = query.isEmpty() || filtered.isEmpty() ? -1 : 0;
        scroller.jumpTo(0);
    }

    @Override
    protected int desiredWidth() {
        return Mth.clamp(widest + 30, 130, 240);
    }

    @Override
    protected int desiredHeight() {
        return PADDING * 2 + (search != null ? SEARCH + 3 : 0) + Math.min(options.size(), 9) * ROW;
    }

    @Override
    protected void renderContent(GuiGraphics graphics, int mouseX, int mouseY, int top, int bottom) {
        if (search != null) {
            search.setX(x + PADDING);
            search.setY(top + PADDING);
            search.setWidth(width - PADDING * 2);
            search.render(graphics, mouseX, mouseY, 0f);
        }

        listTop = top + PADDING + (search != null ? SEARCH + 3 : 0);
        listBottom = bottom - PADDING;

        final int viewport = Math.max(0, listBottom - listTop);
        if (revealPending) {
            scroller.jumpTo(cursor * ROW - (viewport - ROW) / 2.0);
            revealPending = false;
        }

        scroller.layout(listTop, listBottom, x + width + 2, filtered.size() * ROW);
        listRight = x + width - PADDING - (scroller.scrollable() ? 5 : 0);

        ConfigMotion.enableScissor(graphics, x + 1, listTop, x + width - 1, listBottom);

        if (filtered.isEmpty()) {
            final String text = I18n.get("tooltipoverhaul.config.frames.search_empty");
            graphics.drawString(font, text, x + (width - font.width(text)) / 2, listTop + (viewport - font.lineHeight) / 2 + 1, opaque(TEXT_MUTED), false);
        }

        final long now = Util.getMillis();
        final int first = scroller.offset() / ROW;
        final int hoveredRow = rowAt(mouseX, mouseY);
        Option cut = null;

        for (int i = first; i < Math.min(filtered.size(), first + viewport / ROW + 2); i++) {
            if (renderRow(graphics, i, i == hoveredRow, ease((now - openedAt - Math.min(i - first, 12) * 14L) / 200f)) && i == hoveredRow) {
                cut = filtered.get(i);
            }

        }

        if (cut != cutOption) {
            cutOption = cut;
            cutSince = now;
        }

        scroller.render(graphics, x + 1, listRight, mouseX, mouseY);

        graphics.disableScissor();
    }

    private boolean renderRow(GuiGraphics graphics, int index, boolean hovered, float entrance) {
        final Option option = filtered.get(index);
        final int left = x + PADDING;
        final int y = listTop + index * ROW - scroller.offset();
        final boolean isSelected = option.value().equals(selected);
        final boolean lit = hovered || index == cursor;
        final float hover = approach(hoverAnimations.getOrDefault(option, 0f), lit ? 1f : 0f, lit ? 20f : 10f);
        hoverAnimations.put(option, hover);

        if (hover > 0.01f) {
            rounded(graphics, left, y, listRight, y + ROW, withAlpha(0xFFFFFF, (int) (0x0C * hover)), 1);
        }

        final int alpha = (int) (0xFF * entrance);
        if (alpha < 0x08) {
            return false;
        }

        final int labelX = left + 5 + Math.round((1f - entrance) * 4f);
        int labelRight = listRight - 4;
        if (isSelected) {
            PixelIcon.CHECK.draw(graphics, listRight - 5 - PixelIcon.CHECK.width, y + (ROW - PixelIcon.CHECK.height) / 2, withAlpha(accent, alpha));
            labelRight -= PixelIcon.CHECK.width + 4;
        }

        final int color = isSelected ? 0xFFFFFF : mixRgb(TEXT_SOFT, TEXT, hover);
        graphics.drawString(font, ellipsize(font, option.label(), labelRight - labelX), labelX, y + (ROW - font.lineHeight) / 2 + 1, withAlpha(color, alpha), false);

        return font.width(option.label()) > labelRight - labelX;
    }

    @Override
    protected void renderOverlay(GuiGraphics graphics, int mouseX, int mouseY, int screenWidth, int screenHeight) {
        if (cutOption != null) {
            final float fade = ease((Util.getMillis() - cutSince - 300) / 160f);
            ConfigTooltipRenderer.render(graphics, font, List.of(ConfigTooltipRenderer.Line.of(Component.literal(cutOption.label()))), mouseX, mouseY, screenWidth, screenHeight, fade);
        }

    }

    private int rowAt(double mouseX, double mouseY) {
        if (mouseX < x + PADDING || mouseX >= listRight || mouseY < listTop || mouseY >= listBottom) {
            return -1;
        }

        final int index = ((int) mouseY - listTop + scroller.offset()) / ROW;
        return index < filtered.size() ? index : -1;
    }

    private void choose(int index) {
        if (index >= 0 && index < filtered.size()) {
            playClickSound();

            close();
            choose.accept(filtered.get(index).value());
        }

    }

    @Override
    protected void contentClicked(double mouseX, double mouseY, int button) {
        if (button != 0 || scroller.mouseClicked(mouseX, mouseY)) {
            return;
        }

        if (search != null && search.isMouseOver(mouseX, mouseY)) {
            search.mouseClicked(mouseX, mouseY, button);
            search.setFocused(true);
            return;
        }

        choose(rowAt(mouseX, mouseY));
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double deltaX, double deltaY) {
        return scroller.mouseDragged(mouseY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        scroller.mouseReleased();
        return true;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        scroller.scrollBy(-delta * ROW * 2);
        return true;
    }

    @Override
    protected void contentKeyPressed(int key, int scanCode, int modifiers) {
        if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
            choose(cursor);
        }
        else if (key == GLFW.GLFW_KEY_UP || key == GLFW.GLFW_KEY_DOWN) {
            if (!filtered.isEmpty()) {
                final int step = key == GLFW.GLFW_KEY_DOWN ? 1 : -1;
                cursor = cursor < 0 ? (step > 0 ? 0 : filtered.size() - 1) : Mth.clamp(cursor + step, 0, filtered.size() - 1);
                scroller.reveal(cursor * ROW, (cursor + 1) * ROW);
            }

        }
        else if (search != null) {
            search.keyPressed(key, scanCode, modifiers);
        }

    }

    @Override
    public boolean charTyped(char character, int modifiers) {
        return search != null && search.charTyped(character, modifiers);
    }

    @Override
    public void tick() {
        if (search != null) {
            search.tick();
        }

    }

    record Option(
            String value,
            String label
    ) {
        ;;
    }

}