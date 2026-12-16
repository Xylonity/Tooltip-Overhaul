package dev.xylonity.tooltipoverhaul.client.screen.config;

import com.mojang.blaze3d.platform.InputConstants;
import dev.xylonity.tooltipoverhaul.client.util.AnimationUtils;
import dev.xylonity.tooltipoverhaul.client.util.ColorUtils;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import org.jetbrains.annotations.Nullable;

class ConfigNavigationList<T> extends AbstractWidget {
    private static final int TOP_PAD = 18;
    private static final long INDICATOR_MOVE_DURATION = 360L;
    private static final long INDICATOR_EXPAND_DURATION = 280L;
    private List<T> items;
    private final ConfigNavigationList.Adapter<T> adapter;
    private final int accent;
    private final Consumer<Integer> onSelect;
    @Nullable
    private final BiConsumer<Integer, Integer> onReorder;
    private final Map<T, Float> hoverAnimations = new IdentityHashMap<>();
    private int selected = -1;
    private boolean dimmed;
    private double scroll;
    private long revealStart = -1L;
    private float indicatorY = Float.NaN;
    private float indicatorStartY = Float.NaN;
    private float indicatorTargetY = Float.NaN;
    private long indicatorMoveStart;
    private long indicatorExpandStart;
    private int pressedIndex = -1;
    private double pressX;
    private double pressY;
    private double dragX;
    private double dragY;
    private boolean draggingEntry;
    private boolean draggingScrollbar;
    private double scrollbarDragOffset;
    private boolean reorderingEnabled = true;

    ConfigNavigationList(
        int x, int y, int width, int height, Component title, int accent, List<T> items, ConfigNavigationList.Adapter<T> adapter, Consumer<Integer> onSelect
    ) {
        this(x, y, width, height, title, accent, items, adapter, onSelect, null);
    }

    ConfigNavigationList(
        int x,
        int y,
        int width,
        int height,
        Component title,
        int accent,
        List<T> items,
        ConfigNavigationList.Adapter<T> adapter,
        Consumer<Integer> onSelect,
        @Nullable BiConsumer<Integer, Integer> onReorder
    ) {
        super(x, y, width, height, title);
        this.items = items;
        this.adapter = adapter;
        this.accent = accent;
        this.onSelect = onSelect;
        this.onReorder = onReorder;
    }

    void setBounds(int x, int y, int width, int height) {
        this.setX(x);
        this.setY(y);
        this.setWidth(width);
        this.height = height;
        this.clampScroll();
    }

    void setItems(List<T> items) {
        this.items = items;
        this.hoverAnimations.clear();
        this.reveal();
        this.selected = Mth.clamp(this.selected, -1, items.size() - 1);
        this.clampScroll();
    }

    void setSelectedIndex(int index) {
        int next = Mth.clamp(index, -1, this.items.size() - 1);
        if (this.selected != next) {
            this.selected = next;
        }
    }

    int selectedIndex() {
        return this.selected;
    }

    void setDimmed(boolean dimmed) {
        this.dimmed = dimmed;
    }

    void setReorderingEnabled(boolean reorderingEnabled) {
        this.reorderingEnabled = reorderingEnabled;
        if (!reorderingEnabled) {
            this.cancelDrag();
        }
    }

    void reveal() {
        this.revealStart = -1L;
        this.resetIndicator();
    }

    void resetScroll() {
        this.scroll = 0.0;
    }

    void revealSelected() {
        if (this.selected >= 0 && this.selected < this.items.size()) {
            double middle = this.offsetOf(this.selected) + this.rowHeight(this.selected) / 2.0;
            this.scroll = Mth.clamp(middle - this.height / 2.0, 0.0, this.maxScroll());
        }
    }

    void tickDrag() {
        if (this.draggingEntry && this.pressedIndex >= 0) {
            if (!(this.dragX < this.getX())
                && !(this.dragX >= this.getX() + this.width)
                && !(this.dragY < this.getY())
                && !(this.dragY >= this.getY() + this.height)) {
                if (this.dragY < this.getY() + 18 + 16) {
                    this.scroll = Math.max(0.0, this.scroll - 6.0);
                }

                if (this.dragY > this.getY() + this.height - 16) {
                    this.scroll = Math.min(this.maxScroll(), this.scroll + 6.0);
                }
            }
        }
    }

    boolean isDraggingEntry() {
        return this.draggingEntry;
    }

    void cancelDrag() {
        this.pressedIndex = -1;
        this.draggingEntry = false;
        this.draggingScrollbar = false;
    }

    private int rowHeight(int index) {
        return this.adapter.rowHeight(this.items.get(index), index, Math.max(1, this.width - 12));
    }

    private int offsetOf(int index) {
        int offset = 18;

        for (int i = 0; i < Math.min(index, this.items.size()); i++) {
            offset += this.rowHeight(i);
        }

        return offset;
    }

    private int contentHeight() {
        return this.offsetOf(this.items.size()) + 4;
    }

    private double maxScroll() {
        return Math.max(0, this.contentHeight() - this.height);
    }

    private void clampScroll() {
        this.scroll = Mth.clamp(this.scroll, 0.0, this.maxScroll());
    }

    @Nullable
    private ConfigScroll.Geometry scrollbarGeometry() {
        return ConfigScroll.fromContent(this.getY(), this.getY() + this.height, this.contentHeight(), this.scroll);
    }

    private int indexAt(double screenY) {
        double contentY = screenY - this.getY() + this.scroll;
        int rowY = 18;

        for (int i = 0; i < this.items.size(); i++) {
            int rowHeight = this.rowHeight(i);
            if (contentY >= rowY && contentY < rowY + rowHeight) {
                return i;
            }

            rowY += rowHeight;
        }

        return -1;
    }

    private int dropIndex(double x, double y) {
        return this.pressedIndex >= 0
                && !(x < this.getX())
                && !(x >= this.getX() + this.width - 8)
                && !(y < this.getY() + 18 - 2)
                && !(y >= this.getY() + this.height - 2)
            ? ConfigReorderLayout.destinationIndex(this.rowHeights(), this.pressedIndex, y - this.getY() + this.scroll, 18)
            : -1;
    }

    private int visualY(int itemIndex, int gapIndex) {
        return !this.draggingEntry
            ? this.getY() + this.offsetOf(itemIndex) - (int)this.scroll
            : this.getY() + ConfigReorderLayout.itemOffset(this.rowHeights(), itemIndex, this.pressedIndex, gapIndex, 18) - (int)this.scroll;
    }

    private List<Integer> rowHeights() {
        List<Integer> heights = new ArrayList<>(this.items.size());

        for (int i = 0; i < this.items.size(); i++) {
            heights.add(this.rowHeight(i));
        }

        return heights;
    }

    protected void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        if (this.visible) {
            long now = Util.getMillis();
            if (this.revealStart < 0L) {
                this.revealStart = now;
            }

            this.clampScroll();
            int x0 = this.getX();
            int y0 = this.getY();
            int x1 = x0 + this.width;
            int y1 = y0 + this.height;
            graphics.fill(x0, y0, x1, y1, -15724528);

            for (int i = 0; i < 4; i++) {
                graphics.fill(x0, y0 + i, x1, y0 + i + 1, Math.max(0, 30 - i * 8) << 24);
            }

            ConfigScreenStyle.drawNotchedBorder(graphics, x0, y0, x1, y1, -14935008);
            float dim = this.dimmed ? 0.35F : 1.0F;
            graphics.text(Minecraft.getInstance().font, this.getMessage(), x0 + 8, y0 + 6, ColorUtils.withAlpha(5789784, (int)(255.0F * dim)), false);
            int gapIndex = this.draggingEntry ? this.dropIndex(mouseX, mouseY) : -1;
            int draggedHeight = this.pressedIndex >= 0 && this.pressedIndex < this.items.size() ? this.rowHeight(this.pressedIndex) : 0;
            graphics.enableScissor(x0, y0 + 18, x1, y1 - 2);
            this.renderIndicator(graphics, gapIndex, dim, now);
            int position = 0;

            for (int i = 0; i < this.items.size(); i++) {
                if (!this.draggingEntry || i != this.pressedIndex) {
                    if (this.draggingEntry && position == gapIndex) {
                        int gapY = this.getY() + ConfigReorderLayout.gapOffset(this.rowHeights(), this.pressedIndex, gapIndex, 18) - (int)this.scroll;
                        this.renderDropGap(graphics, gapY, draggedHeight);
                    }

                    int rowY = this.visualY(i, gapIndex);
                    this.renderRow(graphics, i, rowY, mouseX, mouseY, dim, false);
                    position++;
                }
            }

            if (this.draggingEntry && gapIndex == this.items.size() - 1) {
                int gapY = this.getY() + ConfigReorderLayout.gapOffset(this.rowHeights(), this.pressedIndex, gapIndex, 18) - (int)this.scroll;
                this.renderDropGap(graphics, gapY, draggedHeight);
            }

            if (this.items.isEmpty()) {
                String empty = I18n.get("tooltipoverhaul.config.empty", new Object[0]);
                graphics.text(
                    Minecraft.getInstance().font, empty, x0 + (this.width - Minecraft.getInstance().font.width(empty)) / 2, (y0 + y1) / 2 - 4, -11184811, false
                );
            }

            graphics.disableScissor();
            ConfigScroll.render(graphics, x1, this.scrollbarGeometry(), this.accent, mouseX, mouseY, this.draggingScrollbar);
            if (this.draggingEntry && this.pressedIndex >= 0 && this.pressedIndex < this.items.size()) {
                int floatingX = Mth.clamp(mouseX + 10, 2, Math.max(2, Minecraft.getInstance().getWindow().getGuiScaledWidth() - this.width - 2));
                int floatingY = Mth.clamp(mouseY - draggedHeight / 2, 2, Minecraft.getInstance().getWindow().getGuiScaledHeight() - draggedHeight - 2);
                graphics.pose().pushMatrix();
                this.renderRow(graphics, this.pressedIndex, floatingY, floatingX, floatingY, 1.0F, true, floatingX);
                graphics.pose().popMatrix();
            }
        }
    }

    private void renderIndicator(GuiGraphicsExtractor graphics, int gapIndex, float dim, long now) {
        if (this.selected >= 0 && this.selected < this.items.size() && (!this.draggingEntry || this.selected != this.pressedIndex)) {
            int selectedY = this.visualY(this.selected, gapIndex) - this.getY() + (int)this.scroll;
            if (Float.isNaN(this.indicatorY)) {
                this.indicatorY = this.indicatorStartY = this.indicatorTargetY = selectedY;
                this.indicatorMoveStart = this.indicatorExpandStart = now;
            } else if (Math.abs(selectedY - this.indicatorTargetY) > 0.01F) {
                this.indicatorStartY = this.indicatorY;
                this.indicatorTargetY = selectedY;
                this.indicatorMoveStart = now;
                this.indicatorExpandStart = now + 360L;
            }

            float move = Mth.clamp((float)(now - this.indicatorMoveStart) / 360.0F, 0.0F, 1.0F);
            this.indicatorY = AnimationUtils.lerp(this.indicatorStartY, this.indicatorTargetY, AnimationUtils.easeInOutCubic(move));
            float expand = AnimationUtils.easeOutCubic(Mth.clamp((float)(now - this.indicatorExpandStart) / 280.0F, 0.0F, 1.0F));
            int indicatorWidth = 2 + Math.round((this.width - 8) * expand);
            int y = this.getY() + Math.round(this.indicatorY) - (int)this.scroll;
            float entrance = this.entranceProgress(this.selected, now);
            graphics.fill(
                this.getX() + 3,
                y,
                Math.min(this.getX() + this.width - 3, this.getX() + 3 + indicatorWidth),
                y + this.rowHeight(this.selected) - 2,
                ColorUtils.withAlpha(2368552, (int)(255.0F * dim * entrance))
            );
        } else {
            this.resetIndicator();
        }
    }

    private void resetIndicator() {
        this.indicatorY = this.indicatorStartY = this.indicatorTargetY = Float.NaN;
        this.indicatorMoveStart = this.indicatorExpandStart = 0L;
    }

    private void renderDropGap(GuiGraphicsExtractor graphics, int y, int gapHeight) {
        int top = y + 2;
        int bottom = y + gapHeight - 4;
        if (bottom > top) {
            graphics.fill(this.getX() + 6, top, this.getX() + this.width - 8, bottom, ColorUtils.withAlpha(ColorUtils.dimAccent(this.accent), 24));
            ConfigScreenStyle.drawNotchedBorder(
                graphics, this.getX() + 6, top, this.getX() + this.width - 8, bottom, ColorUtils.withAlpha(ColorUtils.dimAccent(this.accent), 128)
            );
        }
    }

    private void renderRow(GuiGraphicsExtractor graphics, int index, int rowY, int mouseX, int mouseY, float dim, boolean floating) {
        this.renderRow(graphics, index, rowY, mouseX, mouseY, dim, floating, this.getX());
    }

    private void renderRow(GuiGraphicsExtractor graphics, int index, int rowY, int mouseX, int mouseY, float dim, boolean floating, int originX) {
        T item = this.items.get(index);
        int rowHeight = this.rowHeight(index);
        if (floating || rowY + rowHeight >= this.getY() + 18 && rowY <= this.getY() + this.height) {
            long now = Util.getMillis();
            float entrance = floating ? 1.0F : this.entranceProgress(index, now);
            int slide = floating ? 0 : (int)((1.0F - entrance) * -12.0F);
            int left = originX + 3 + slide;
            int right = originX + this.width - 3 + slide;
            boolean isSelected = index == this.selected;
            boolean hovered = !this.dimmed && mouseX >= left && mouseX < right && mouseY >= rowY && mouseY < rowY + rowHeight - 2;
            float hover = this.hoverAnimations.getOrDefault(item, 0.0F);
            float nextHover = hover + ((hovered ? 1.0F : 0.0F) - hover) * 0.15F;
            this.hoverAnimations.put(item, nextHover);
            float hoverEase = AnimationUtils.smoothstep(0.0F, 1.0F, nextHover);
            int alpha = (int)(255.0F * entrance * dim);
            if (floating) {
                ConfigScreenStyle.drawCard(
                    graphics, left, rowY, right, rowY + rowHeight - 2, -266198486, this.dropIndex(this.dragX, this.dragY) >= 0 ? this.accent : -8947837
                );
            } else if (!isSelected) {
                int bgAlpha = (int)((18.0F + 24.0F * hoverEase) * entrance * dim);
                graphics.fill(left, rowY, right, rowY + rowHeight - 2, bgAlpha << 24 | 1710618);
            }

            if (alpha >= 16) {
                int leading = this.adapter.leadingWidth(item, index);
                int trailing = this.adapter.trailingWidth(item, index);
                this.adapter.renderLeading(graphics, item, index, left + 5, rowY, rowHeight, alpha, isSelected, hovered);
                this.adapter.renderTrailing(graphics, item, index, right - 5, rowY, rowHeight, alpha, isSelected, hovered);
                Minecraft minecraft = Minecraft.getInstance();
                int labelX = left + 7 + leading;
                int labelRight = right - 7 - trailing;
                Component description = this.adapter.description(item, index);
                int labelColor = isSelected ? 15263976 : (hovered ? 13158600 : 8421504);
                if (!description.getString().isEmpty()) {
                    graphics.text(
                        minecraft.font,
                        minecraft.font.plainSubstrByWidth(this.adapter.label(item, index).getString(), Math.max(4, labelRight - labelX)),
                        labelX,
                        rowY + 5,
                        ColorUtils.withAlpha(labelColor, alpha),
                        false
                    );
                    graphics.text(
                        minecraft.font,
                        minecraft.font.plainSubstrByWidth(description.getString(), Math.max(4, labelRight - labelX)),
                        labelX,
                        rowY + 16,
                        ColorUtils.withAlpha(7829376, alpha),
                        false
                    );
                } else {
                    Component label = this.adapter.label(item, index);
                    if (this.adapter.wrapLabel(item, index)) {
                        List<FormattedCharSequence> lines = new ArrayList<>(minecraft.font.split(label, Math.max(4, labelRight - labelX)));
                        int blockHeight = Math.max(9, lines.size() * 9 + Math.max(0, lines.size() - 1));
                        int labelY = rowY + (rowHeight - 2 - blockHeight) / 2;

                        for (FormattedCharSequence line : lines) {
                            graphics.text(minecraft.font, line, labelX, labelY, ColorUtils.withAlpha(labelColor, alpha), false);
                            labelY += 9 + 1;
                        }
                    } else {
                        int labelY = rowY + (rowHeight - 2 - 9) / 2 + 1;
                        if (minecraft.font.width(label) <= labelRight - labelX) {
                            graphics.text(minecraft.font, label, labelX, labelY, ColorUtils.withAlpha(labelColor, alpha), false);
                        } else {
                            drawScrollingString(
                                graphics, minecraft.font, label, labelX, rowY, labelRight, rowY + rowHeight - 2, ColorUtils.withAlpha(labelColor, alpha)
                            );
                        }
                    }
                }
            }
        }
    }

    private float entranceProgress(int index, long now) {
        return AnimationUtils.easeOutCubic(Mth.clamp((float)(now - this.revealStart - index * 40L) / 180.0F, 0.0F, 1.0F));
    }

    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mouseX = event.x();
        double mouseY = event.y();
        int button = event.button();
        if (this.visible
            && this.active
            && !this.dimmed
            && !(mouseX < this.getX())
            && !(mouseX >= this.getX() + this.width)
            && !(mouseY < this.getY())
            && !(mouseY >= this.getY() + this.height)) {
            ConfigScroll.Geometry bar = this.scrollbarGeometry();
            if (button == InputConstants.MOUSE_BUTTON_LEFT && bar != null && mouseX >= this.getX() + this.width - 8) {
                if (mouseY >= bar.thumbTop() && mouseY < bar.thumbTop() + bar.thumbHeight()) {
                    this.draggingScrollbar = true;
                    this.scrollbarDragOffset = mouseY - bar.thumbTop();
                } else {
                    this.scroll = ConfigScroll.valueFromMouse(mouseY, bar, this.maxScroll());
                }

                return true;
            } else {
                int index = this.indexAt(mouseY);
                if (button == InputConstants.MOUSE_BUTTON_LEFT && index >= 0) {
                    this.selected = index;
                    this.onSelect.accept(index);
                    this.playDownSound(Minecraft.getInstance().getSoundManager());
                    if (this.onReorder != null && this.reorderingEnabled) {
                        this.pressedIndex = index;
                        this.pressX = this.dragX = mouseX;
                        this.pressY = this.dragY = mouseY;
                        this.draggingEntry = false;
                    }

                    return true;
                } else {
                    return true;
                }
            }
        } else {
            return false;
        }
    }

    public boolean mouseDragged(MouseButtonEvent event, double deltaX, double deltaY) {
        double mouseX = event.x();
        double mouseY = event.y();
        int button = event.button();
        if (this.draggingScrollbar && button == InputConstants.MOUSE_BUTTON_LEFT) {
            ConfigScroll.Geometry bar = this.scrollbarGeometry();
            if (bar != null) {
                this.scroll = ConfigScroll.valueFromDrag(mouseY, this.scrollbarDragOffset, bar, this.maxScroll());
            }

            return true;
        } else if (this.pressedIndex >= 0 && button == InputConstants.MOUSE_BUTTON_LEFT) {
            this.dragX = mouseX;
            this.dragY = mouseY;
            this.draggingEntry = this.draggingEntry | Math.hypot(mouseX - this.pressX, mouseY - this.pressY) > 3.0;
            return true;
        } else {
            return false;
        }
    }

    public boolean mouseReleased(MouseButtonEvent event) {
        double mouseX = event.x();
        double mouseY = event.y();
        int button = event.button();
        if (this.draggingScrollbar && button == InputConstants.MOUSE_BUTTON_LEFT) {
            this.draggingScrollbar = false;
            return true;
        } else if (this.pressedIndex >= 0 && button == InputConstants.MOUSE_BUTTON_LEFT) {
            int from = this.pressedIndex;
            int target = this.dropIndex(mouseX, mouseY);
            boolean wasDragging = this.draggingEntry;
            this.pressedIndex = -1;
            this.draggingEntry = false;
            if (wasDragging && target >= 0 && target != from && this.onReorder != null) {
                this.onReorder.accept(from, target);
                this.selected = Mth.clamp(target, -1, this.items.size() - 1);
            }

            return true;
        } else {
            return false;
        }
    }

    public boolean mouseScrolled(double mouseX, double mouseY, double deltaX, double delta) {
        if (this.visible
            && !(mouseX < this.getX())
            && !(mouseX >= this.getX() + this.width)
            && !(mouseY < this.getY())
            && !(mouseY >= this.getY() + this.height)
            && !(this.maxScroll() <= 0.0)) {
            this.scroll = Mth.clamp(this.scroll - delta * 18.0, 0.0, this.maxScroll());
            return true;
        } else {
            return false;
        }
    }

    protected void updateWidgetNarration(NarrationElementOutput narrationElementOutput) {
    }

    private static void drawScrollingString(GuiGraphicsExtractor graphics, Font font, Component text, int minX, int minY, int maxX, int maxY, int color) {
        int textWidth = font.width(text);
        int y = (minY + maxY - 9) / 2 + 1;
        int available = maxX - minX;
        if (textWidth > available) {
            int overflow = textWidth - available;
            double seconds = Util.getMillis() / 1000.0;
            double period = Math.max(overflow * 0.5, 3.0);
            double progress = Math.sin((Math.PI / 2) * Math.cos((Math.PI * 2) * seconds / period)) / 2.0 + 0.5;
            double offset = Mth.lerp(progress, 0.0, overflow);
            graphics.enableScissor(minX, minY, maxX, maxY);
            graphics.text(font, text, minX - (int)offset, y, color);
            graphics.disableScissor();
        } else {
            int centerX = Mth.clamp((minX + maxX) / 2, minX + textWidth / 2, maxX - textWidth / 2);
            graphics.centeredText(font, text, centerX, y, color);
        }
    }

    interface Adapter<T> {
        Component label(T var1, int var2);

        default Component description(T item, int index) {
            return Component.empty();
        }

        default int rowHeight(T item, int index, int contentWidth) {
            return this.description(item, index).getString().isEmpty() ? 22 : 28;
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

        default void renderLeading(GuiGraphicsExtractor graphics, T item, int index, int x, int y, int rowHeight, int alpha, boolean selected, boolean hovered) {
        }

        default void renderTrailing(
            GuiGraphicsExtractor graphics, T item, int index, int right, int y, int rowHeight, int alpha, boolean selected, boolean hovered
        ) {
        }
    }
}
