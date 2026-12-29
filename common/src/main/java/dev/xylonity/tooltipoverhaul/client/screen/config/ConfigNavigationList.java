package dev.xylonity.tooltipoverhaul.client.screen.config;

import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;

import org.jetbrains.annotations.Nullable;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

import static dev.xylonity.tooltipoverhaul.client.screen.config.ConfigMotion.*;
import static dev.xylonity.tooltipoverhaul.client.screen.config.ConfigScreenStyle.*;
import static dev.xylonity.tooltipoverhaul.client.util.ColorUtils.mixRgb;
import static dev.xylonity.tooltipoverhaul.client.util.ColorUtils.withAlpha;

/**
 * Navigation rail used by configuration categories
 */
class ConfigNavigationList<T> extends AbstractWidget {

    // Left column of text
    static final int TEXT_INSET = 9;

    private static final int INSET = 3;
    private static final int ROW_GAP = 1;
    private static final int BAR_SPACE = 6;

    private List<T> items;
    private final Adapter<T> adapter;
    private final int accent;
    private final Consumer<Integer> onSelect;
    private final @Nullable BiConsumer<Integer, Integer> onReorder;
    private final Map<T, Float> hoverAnimations = new IdentityHashMap<>();
    private final Map<T, Float> selectAnimations = new IdentityHashMap<>();

    private int selected = -1;
    private boolean dimmed;
    private float dimAnimation;
    private float scrollbarAnimation;
    private double scroll;

    private long revealStart = -1L;

    private final Spring indicatorTop = new Spring();
    private final Spring indicatorBottom = new Spring();

    private int pressedIndex = -1;
    private double pressX;
    private double pressY;
    private double dragX;
    private double dragY;
    private boolean draggingEntry;
    private boolean draggingScrollbar;
    private double scrollbarDragOffset;
    private boolean reorderingEnabled = true;

    ConfigNavigationList(int x, int y, int width, int height, Component title, int accent, List<T> items, Adapter<T> adapter, Consumer<Integer> onSelect) {
        this(x, y, width, height, title, accent, items, adapter, onSelect, null);
    }

    ConfigNavigationList(int x, int y, int width, int height, Component title, int accent, List<T> items, Adapter<T> adapter, Consumer<Integer> onSelect, @Nullable BiConsumer<Integer, Integer> onReorder) {
        super(x, y, width, height, title);
        this.items = items;
        this.adapter = adapter;
        this.accent = accent;
        this.onSelect = onSelect;
        this.onReorder = onReorder;
    }

    void setBounds(int x, int y, int width, int height) {
        setX(x);
        setY(y);
        setWidth(width);
        this.height = height;
        clampScroll();
    }

    void setItems(List<T> items) {
        this.items = items;
        hoverAnimations.clear();
        selectAnimations.clear();
        reveal();
        selected = Mth.clamp(selected, -1, items.size() - 1);
        clampScroll();
    }

    void setSelectedIndex(int index) {
        final int next = Mth.clamp(index, -1, items.size() - 1);
        if (selected != next) {
            selected = next;
        }

    }

    int selectedIndex() {
        return selected;
    }

    void setDimmed(boolean dimmed) {
        this.dimmed = dimmed;
    }

    void setReorderingEnabled(boolean reorderingEnabled) {
        this.reorderingEnabled = reorderingEnabled;
        if (!reorderingEnabled) {
            cancelDrag();
        }

    }

    void reveal() {
        revealStart = -1L;
        resetIndicator();
    }

    void resetScroll() {
        scroll = 0;
    }

    void revealSelected() {
        if (selected < 0 || selected >= items.size()) {
            return;
        }

        final double middle = offsetOf(selected) + rowHeight(selected) / 2.0;
        scroll = Mth.clamp(middle - height / 2.0, 0, maxScroll());
    }

    void tickDrag() {
        if (!draggingEntry || pressedIndex < 0) {
            return;
        }

        if (dragX < getX() || dragX >= getX() + width || dragY < getY() || dragY >= getY() + height) {
            return;
        }

        if (dragY < getY() + topPad() + 16) {
            scroll = Math.max(0, scroll - 6);
        }

        if (dragY > getY() + height - 16) {
            scroll = Math.min(maxScroll(), scroll + 6);
        }

    }

    boolean isDraggingEntry() {
        return draggingEntry;
    }

    void cancelDrag() {
        pressedIndex = -1;
        draggingEntry = false;
        draggingScrollbar = false;
    }

    private int topPad() {
        return getMessage().getString().isEmpty() ? INSET : 19;
    }

    private int rowHeight(int index) {
        return adapter.rowHeight(items.get(index), index, Math.max(1, width - INSET * 2 - BAR_SPACE));
    }

    private int rowsWidth() {
        return width - INSET * 2 - (scrollbarGeometry() != null ? BAR_SPACE : 0);
    }

    private int offsetOf(int index) {
        int offset = topPad();
        for (int i = 0; i < Math.min(index, items.size()); i++) {
            offset += rowHeight(i);
        }

        return offset;
    }

    private int contentHeight() {
        return offsetOf(items.size()) + INSET - ROW_GAP;
    }

    private double maxScroll() {
        return Math.max(0, contentHeight() - height);
    }

    private void clampScroll() {
        scroll = Mth.clamp(scroll, 0, maxScroll());
    }

    private @Nullable ConfigScroll.Geometry scrollbarGeometry() {
        return ConfigScroll.fromContent(getY(), getY() + height, contentHeight(), scroll);
    }

    private int indexAt(double screenY) {
        final double contentY = screenY - getY() + scroll;
        int rowY = topPad();
        for (int i = 0; i < items.size(); i++) {
            int rowHeight = rowHeight(i);
            if (contentY >= rowY && contentY < rowY + rowHeight) {
                return i;
            }

            rowY += rowHeight;
        }

        return -1;
    }

    private int dropIndex(double x, double y) {
        if (pressedIndex < 0 || x < getX() || x >= getX() + width - 8 || y < getY() + topPad() - 2 || y >= getY() + height - 2) {
            return -1;
        }

        return ConfigReorderLayout.destinationIndex(rowHeights(), pressedIndex, y - getY() + scroll, topPad());
    }

    private int visualY(int itemIndex, int gapIndex) {
        if (!draggingEntry) {
            return getY() + offsetOf(itemIndex) - (int) scroll;
        }

        return getY() + ConfigReorderLayout.itemOffset(rowHeights(), itemIndex, pressedIndex, gapIndex, topPad()) - (int) scroll;
    }

    private List<Integer> rowHeights() {
        final List<Integer> heights = new ArrayList<>(items.size());
        for (int i = 0; i < items.size(); i++) {
            heights.add(rowHeight(i));
        }

        return heights;
    }

    @Override
    protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        if (!visible) {
            return;
        }

        final long now = Util.getMillis();
        if (revealStart < 0L) {
            revealStart = now;
        }

        clampScroll();
        final int x0 = getX();
        final int y0 = getY();
        final int x1 = x0 + width;
        final int y1 = y0 + height;

        renderPanel(graphics, x0, y0, x1, y1);

        dimAnimation = approach(dimAnimation, dimmed ? 1f : 0f, 10f);
        final float dim = 1f - 0.6f * dimAnimation;
        final Font font = Minecraft.getInstance().font;
        graphics.drawString(font, ellipsize(font, getMessage().getString(), width - TEXT_INSET * 2), x0 + TEXT_INSET, y0 + 7, withAlpha(TEXT_MUTED, (int) (0xFF * dim)), false);

        final int gapIndex = draggingEntry ? dropIndex(mouseX, mouseY) : -1;
        final int draggedHeight = pressedIndex >= 0 && pressedIndex < items.size() ? rowHeight(pressedIndex) : 0;

        final int rowsTop = topPad() == INSET ? y0 + 1 : y0 + topPad();
        graphics.enableScissor(x0 + 1, rowsTop, x1 - 1, y1 - 1);
        renderIndicator(graphics, gapIndex, dim, now);

        int position = 0;
        for (int i = 0; i < items.size(); i++) {
            if (draggingEntry && i == pressedIndex) {
                continue;
            }

            if (draggingEntry && position == gapIndex) {
                final int gapY = getY() + ConfigReorderLayout.gapOffset(rowHeights(), pressedIndex, gapIndex, topPad()) - (int) scroll;
                renderDropGap(graphics, gapY, draggedHeight);
            }

            final int rowY = visualY(i, gapIndex);
            renderRow(graphics, i, rowY, mouseX, mouseY, dim, false);
            position++;
        }

        if (draggingEntry && gapIndex == items.size() - 1) {
            final int gapY = getY() + ConfigReorderLayout.gapOffset(rowHeights(), pressedIndex, gapIndex, topPad()) - (int) scroll;
            renderDropGap(graphics, gapY, draggedHeight);
        }

        if (items.isEmpty()) {
            final String empty = I18n.get("tooltipoverhaul.config.empty");
            graphics.drawString(font, empty, x0 + (width - font.width(empty)) / 2, (y0 + y1) / 2 - 4, opaque(TEXT_MUTED), false);
        }

        graphics.pose().pushPose();

        graphics.pose().translate(0, 0, 250);
        ConfigScroll.renderEdges(graphics, x0 + 1, rowsTop, x1 - 1, y1 - 1, scroll, maxScroll());

        graphics.disableScissor();

        final ConfigScroll.Geometry bar = scrollbarGeometry();
        final boolean engaged = draggingScrollbar || ConfigScroll.isHovered(x1, bar, mouseX, mouseY);
        scrollbarAnimation = approach(scrollbarAnimation, engaged ? 1f : 0f, engaged ? 16f : 3f);
        ConfigScroll.render(graphics, x1, bar, scrollbarAnimation);

        graphics.pose().popPose();

        if (draggingEntry && pressedIndex >= 0 && pressedIndex < items.size()) {
            final int floatingX = Mth.clamp(mouseX + 10, 2, Math.max(2, Minecraft.getInstance().getWindow().getGuiScaledWidth() - width - 2));
            int floatingY = Mth.clamp(mouseY - draggedHeight / 2, 2, Minecraft.getInstance().getWindow().getGuiScaledHeight() - draggedHeight - 2);

            graphics.pose().pushPose();

            graphics.pose().translate(0, 0, 600);
            renderRow(graphics, pressedIndex, floatingY, floatingX, floatingY, 1f, true, floatingX);

            graphics.pose().popPose();
        }

    }

    private void renderIndicator(GuiGraphics graphics, int gapIndex, float dim, long now) {
        if (selected < 0 || selected >= items.size() || (draggingEntry && selected == pressedIndex)) {
            resetIndicator();
            return;
        }

        final float targetTop = visualY(selected, gapIndex) - getY() + (int) scroll;
        final boolean goingDown = targetTop > indicatorTop.value + 0.01f;
        indicatorTop.update(targetTop, goingDown ? 150f : 420f, goingDown ? 1f : 0.8f);
        indicatorBottom.update(targetTop + rowHeight(selected) - ROW_GAP, goingDown ? 420f : 150f, goingDown ? 0.8f : 1f);

        final float exactTop = getY() + indicatorTop.value - (int) scroll;
        final int top = Mth.floor(exactTop);
        final int size = Math.max(2, Math.round(indicatorBottom.value - indicatorTop.value));

        graphics.pose().pushPose();
        graphics.pose().translate(0f, exactTop - top, 0f);
        rounded(graphics, getX() + INSET, top, getX() + INSET + rowsWidth(), top + size, withAlpha(mixRgb(SURFACE, accent, 0.2f), (int) (0xFF * dim * entranceProgress(selected, now))), 1);
        graphics.pose().popPose();
    }

    private void resetIndicator() {
        indicatorTop.reset();
        indicatorBottom.reset();
    }

    private void renderDropGap(GuiGraphics graphics, int y, int gapHeight) {
        final int left = getX() + INSET;
        frame(graphics, left, y, left + rowsWidth(), y + gapHeight - ROW_GAP, withAlpha(accent, 0x14), withAlpha(accent, 0x70), 1);
    }

    private void renderRow(GuiGraphics graphics, int index, int rowY, int mouseX, int mouseY, float dim, boolean floating) {
        renderRow(graphics, index, rowY, mouseX, mouseY, dim, floating, getX());
    }

    private void renderRow(GuiGraphics graphics, int index, int rowY, int mouseX, int mouseY, float dim, boolean floating, int originX) {
        final T item = items.get(index);
        final int size = rowHeight(index) - ROW_GAP;
        if (!floating && (rowY + size < getY() + topPad() || rowY > getY() + height)) {
            return;
        }

        final float entrance = floating ? 1f : entranceProgress(index, Util.getMillis());
        final int left = originX + INSET;
        final int right = left + rowsWidth();
        final boolean isSelected = index == selected;
        final boolean hovered = !dimmed && mouseX >= left && mouseX < right && mouseY >= rowY && mouseY < rowY + size;
        final float hover = approach(hoverAnimations.getOrDefault(item, 0f), hovered && !isSelected ? 1f : 0f, hovered ? 18f : 8f);
        hoverAnimations.put(item, hover);
        final float select = approach(selectAnimations.getOrDefault(item, isSelected ? 1f : 0f), isSelected ? 1f : 0f, 12f);
        selectAnimations.put(item, select);
        final float lit = smooth(hover);
        final int alpha = (int) (0xFF * entrance * dim);

        if (floating) {
            frame(graphics, left, rowY, right, rowY + size, withAlpha(ROW_HOVER, 0xF4), opaque(dropIndex(dragX, dragY) >= 0 ? accent : FIELD_BORDER_HOVER), 1);
        }
        else {
            rounded(graphics, left, rowY, right, rowY + size, withAlpha(0xFFFFFF, (int) (0x09 * lit * entrance * dim)), 1);
        }

        if (alpha < 0x08) {
            return;
        }

        final int top = rowY + Math.round((1f - entrance) * 4f);
        final int leading = adapter.leadingWidth(item, index);
        final int trailing = adapter.trailingWidth(item, index);

        final int contentAlpha = adapter.faded(item, index) ? (int) (alpha * 0.45f) : alpha;

        adapter.renderLeading(graphics, item, index, left + 6, top, size, contentAlpha, isSelected, hovered);
        adapter.renderTrailing(graphics, item, index, right - 5, top, size, alpha, isSelected, hovered);

        final Font font = Minecraft.getInstance().font;
        final int labelX = left + 6 + leading;
        final int labelRight = right - (trailing > 0 ? 8 + trailing : 6);
        final int labelWidth = Math.max(4, labelRight - labelX);
        final int labelColor = withAlpha(mixRgb(mixRgb(TEXT_DIM, TEXT_SOFT, lit), TEXT, select), contentAlpha);
        final Component label = adapter.label(item, index);
        final String description = adapter.description(item, index).getString();
        if (!description.isEmpty()) {
            final int labelY = top + (size - font.lineHeight * 2 - 2) / 2 + 1;
            graphics.drawString(font, ellipsize(font, label.getString(), labelWidth), labelX, labelY, labelColor, false);
            graphics.drawString(font, ellipsize(font, description, labelWidth), labelX, labelY + font.lineHeight + 2, withAlpha(mixRgb(0x66666D, TEXT_DIM, select), alpha), false);
        }
        else if (adapter.wrapLabel(item, index)) {
            final List<FormattedCharSequence> lines = font.split(label, labelWidth);
            int labelY = top + (size - lines.size() * (font.lineHeight + 1) + 1) / 2 + 1;
            for (final FormattedCharSequence line : lines) {
                graphics.drawString(font, line, labelX, labelY, labelColor, false);
                labelY += font.lineHeight + 1;
            }

        }
        else if (font.width(label) <= labelWidth) {
            graphics.drawString(font, label, labelX, top + (size - font.lineHeight) / 2 + 1, labelColor, false);
        }
        else {
            renderScrollingString(graphics, font, label, labelX, top, labelRight, top + size, labelColor);
        }

    }

    private float entranceProgress(int index, long now) {
        return ease((now - revealStart - 40L - Math.min(index, 14) * 30L) / 320f);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (!visible || !active || dimmed || mouseX < getX() || mouseX >= getX() + width || mouseY < getY() || mouseY >= getY() + height) {
            return false;
        }

        final ConfigScroll.Geometry bar = scrollbarGeometry();
        if (button == 0 && bar != null && mouseX >= getX() + width - SCROLLBAR_ZONE) {
            if (mouseY >= bar.thumbTop() && mouseY < bar.thumbTop() + bar.thumbHeight()) {
                draggingScrollbar = true;
                scrollbarDragOffset = mouseY - bar.thumbTop();
            }
            else {
                scroll = ConfigScroll.valueFromMouse(mouseY, bar, maxScroll());
            }

            return true;
        }

        final int index = indexAt(mouseY);
        if (button == 0 && index >= 0) {
            selected = index;
            onSelect.accept(index);

            playDownSound(Minecraft.getInstance().getSoundManager());

            if (onReorder != null && reorderingEnabled) {
                pressedIndex = index;
                pressX = dragX = mouseX;
                pressY = dragY = mouseY;
                draggingEntry = false;
            }

            return true;
        }

        return true;
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double deltaX, double deltaY) {
        if (draggingScrollbar && button == 0) {
            final ConfigScroll.Geometry bar = scrollbarGeometry();
            if (bar != null) {
                scroll = ConfigScroll.valueFromDrag(mouseY, scrollbarDragOffset, bar, maxScroll());
            }

            return true;
        }

        if (pressedIndex >= 0 && button == 0) {
            dragX = mouseX;
            dragY = mouseY;
            draggingEntry |= Math.hypot(mouseX - pressX, mouseY - pressY) > 3;
            return true;
        }

        return false;
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (draggingScrollbar && button == 0) {
            draggingScrollbar = false;
            return true;
        }

        if (pressedIndex >= 0 && button == 0) {
            final int from = pressedIndex;
            final int target = dropIndex(mouseX, mouseY);
            final boolean wasDragging = draggingEntry;
            pressedIndex = -1;
            draggingEntry = false;
            if (wasDragging && target >= 0 && target != from && onReorder != null) {
                onReorder.accept(from, target);
                selected = Mth.clamp(target, -1, items.size() - 1);
            }

            return true;
        }

        return false;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double deltaX, double delta) {
        if (!visible || mouseX < getX() || mouseX >= getX() + width || mouseY < getY() || mouseY >= getY() + height || maxScroll() <= 0) {
            return false;
        }

        scroll = Mth.clamp(scroll - delta * 18, 0, maxScroll());
        return true;
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput narrationElementOutput) {
        ;;
    }

    /**
     * What each row shows
     */
    interface Adapter<T> {

        Component label(T item, int index);

        default Component description(T item, int index) {
            return Component.empty();
        }

        default int rowHeight(T item, int index, int contentWidth) {
            return description(item, index).getString().isEmpty() ? 20 : 30;
        }

        default int leadingWidth(T item, int index) {
            return 0;
        }

        default int trailingWidth(T item, int index) {
            return 0;
        }

        default boolean wrapLabel(T item, int index) {
            return false;
        }

        /// Turned off entries
        default boolean faded(T item, int index) {
            return false;
        }

        default void renderLeading(GuiGraphics graphics, T item, int index, int x, int y, int rowHeight, int alpha, boolean selected, boolean hovered) {
            ;;
        }

        default void renderTrailing(GuiGraphics graphics, T item, int index, int right, int y, int rowHeight, int alpha, boolean selected, boolean hovered) {
            ;;
        }

    }

    /// Entries of the frame, effect and vignette editors
    interface EntryAdapter<T> extends Adapter<T> {

        int ICON_SIZE = 16;

        /// Dim text on the right side
        default String detail(T item, int index) {
            return "";
        }

        default boolean draggable() {
            return false;
        }

        void renderIcon(GuiGraphics graphics, T item, int index, int x, int y, int alpha);

        @Override
        default int rowHeight(T item, int index, int contentWidth) {
            final Font font = Minecraft.getInstance().font;
            final int textWidth = Math.max(4, contentWidth - 14 - leadingWidth(item, index) - trailingWidth(item, index));
            final int lines = Math.max(1, font.split(label(item, index), textWidth).size());
            return Math.max(22, lines * (font.lineHeight + 1) + 8);
        }

        @Override
        default int leadingWidth(T item, int index) {
            return ICON_SIZE + 4;
        }

        @Override
        default int trailingWidth(T item, int index) {
            final String detail = detail(item, index);
            final int handle = draggable() ? ConfigIconButton.Icon.ALIGN.width : 0;
            final int gap = handle > 0 && !detail.isEmpty() ? 5 : 0;
            return handle + gap + Minecraft.getInstance().font.width(detail);
        }

        @Override
        default boolean wrapLabel(T item, int index) {
            return true;
        }

        @Override
        default void renderLeading(GuiGraphics graphics, T item, int index, int x, int y, int rowHeight, int alpha, boolean selected, boolean hovered) {
            renderIcon(graphics, item, index, x, y + (rowHeight - ICON_SIZE) / 2, alpha);
        }

        @Override
        default void renderTrailing(GuiGraphics graphics, T item, int index, int right, int y, int rowHeight, int alpha, boolean selected, boolean hovered) {
            final Font font = Minecraft.getInstance().font;
            final ConfigIconButton.Icon handle = ConfigIconButton.Icon.ALIGN;
            if (draggable()) {
                ConfigIconButton.drawIcon(graphics, handle, right - handle.width, y + (rowHeight - handle.height) / 2, withAlpha(selected || hovered ? TEXT_DIM : TEXT_FAINT, alpha));
            }

            graphics.drawString(font, detail(item, index), right - trailingWidth(item, index), y + (rowHeight - font.lineHeight) / 2 + 1, withAlpha(selected ? TEXT_DIM : TEXT_FAINT, alpha), false);
        }

    }

}