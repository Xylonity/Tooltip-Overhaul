package dev.xylonity.tooltipoverhaul.client.screen.config;

import com.mojang.blaze3d.platform.InputConstants;
import dev.xylonity.tooltipoverhaul.client.util.AnimationUtils;
import dev.xylonity.tooltipoverhaul.config.wrapper.ConfigEntry;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;

final class ConfigPanel extends AbstractWidget {
    private final List<ConfigEntryRow> allRows = new ArrayList<>();
    private final List<ConfigEntryRow> visibleRows = new ArrayList<>();
    private double scroll = 0.0;
    private double targetScroll = 0.0;
    private boolean draggingScrollbar = false;
    private int dragOffset = 0;
    private ConfigEntryRow focused = null;
    final int accent;
    private String query = "";
    private String category = null;
    private long revealStart = -1L;
    private List<Component> pendingTooltip = null;
    private ConfigEntryRow pendingTooltipRow = null;
    private ConfigEntryRow tooltipRow = null;
    private long tooltipSince = 0L;
    private int tooltipX;
    private int tooltipY;
    private static final int PADDING = 8;
    private static final int CATEGORY_HEIGHT = 18;
    private ConfigPanel.SwatchClickListener swatchClickListener = null;
    private final ConfigModalHost modals;
    private final int screenWidth;
    private final int screenHeight;

    void setSwatchClickListener(ConfigPanel.SwatchClickListener listener) {
        this.swatchClickListener = listener;
    }

    ConfigPanel(int x, int y, int width, int height, int accent, ConfigModalHost modals, int screenWidth, int screenHeight) {
        super(x, y, width, height, Component.empty());
        this.accent = accent;
        this.modals = modals;
        this.screenWidth = screenWidth;
        this.screenHeight = screenHeight;
    }

    void tickPanel() {
    }

    void addEntry(Field field, ConfigEntry configEntry, Object snapshotValue) {
        this.allRows
            .add(new ConfigEntryRow(field, configEntry, snapshotValue, this.accent, this.modals, this.screenWidth, this.screenHeight, this::applyToFields));
        this.visibleRows.add(this.allRows.get(this.allRows.size() - 1));
        this.recalcLayout();
    }

    void setQuery(String query) {
        this.query = query == null ? "" : query;
        this.applyFilter();
    }

    void setCategory(String category) {
        this.category = category;
        this.applyFilter();
    }

    private void applyFilter() {
        this.visibleRows.clear();
        boolean searching = !this.query.isBlank();
        String content = this.query.toLowerCase().replace('_', ' ');

        for (ConfigEntryRow entryRow : this.allRows) {
            if (searching) {
                if (entryRow.matchesSearch(content)) {
                    this.visibleRows.add(entryRow);
                }
            } else if (this.category == null || entryRow.categoryKey().equals(this.category)) {
                this.visibleRows.add(entryRow);
            }
        }

        this.recalcLayout();
        this.revealStart = -1L;
        this.targetScroll = 0.0;
        this.scroll = 0.0;
    }

    private boolean showHeaders() {
        if (this.query.isBlank() && this.category != null) {
            return false;
        } else {
            Set<String> keys = new HashSet<>();

            for (ConfigEntryRow entryRow : this.visibleRows) {
                keys.add(entryRow.categoryKey());
            }

            return keys.size() > 1;
        }
    }

    void applyToFields() {
        for (ConfigEntryRow entryRow : this.allRows) {
            entryRow.writeToField();
        }
    }

    void resetAllToDefault() {
        for (ConfigEntryRow entryRow : this.allRows) {
            entryRow.resetToDefault();
        }
    }

    int visibleCount() {
        return this.visibleRows.size();
    }

    int countModified() {
        int count = 0;

        for (ConfigEntryRow entryRow : this.allRows) {
            if (entryRow.isModified()) {
                count++;
            }
        }

        return count;
    }

    private int contentWidth() {
        return this.width - 16;
    }

    private int rowLeft() {
        return this.getX() + 8;
    }

    private int topPad() {
        return this.showHeaders() ? 4 : 8;
    }

    private void recalcLayout() {
        int width = this.contentWidth();

        for (ConfigEntryRow entryRow : this.visibleRows) {
            entryRow.recalcHeight(width);
        }

        this.clampScroll();
    }

    private int totalContentHeight() {
        boolean headers = this.showHeaders();
        int height = this.topPad();
        String lastCategory = null;

        for (int i = 0; i < this.visibleRows.size(); i++) {
            if (i > 0) {
                height += 4;
            }

            String category = this.visibleRows.get(i).categoryKey();
            if (headers && !category.equals(lastCategory)) {
                height += 18;
            }

            lastCategory = category;
            height += this.visibleRows.get(i).height;
        }

        return height + 8;
    }

    private boolean scrollable() {
        return this.totalContentHeight() > this.height;
    }

    private void clampScroll() {
        double max = Math.max(0, this.totalContentHeight() - this.height);
        this.targetScroll = Math.max(0.0, Math.min(max, this.targetScroll));
        this.scroll = Math.max(0.0, Math.min(max, this.scroll));
    }

    protected void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mx, int my, float partialTick) {
        if (this.visible) {
            this.pendingTooltip = null;
            this.pendingTooltipRow = null;
            if (!this.draggingScrollbar && this.scroll != this.targetScroll) {
                double dragging = this.targetScroll - this.scroll;
                this.scroll = Math.abs(dragging) < 0.5 ? this.targetScroll : this.scroll + dragging * 0.25;
                this.clampScroll();
            }

            int x = this.getX();
            int y = this.getY();
            int addX = x + this.width;
            int addY = y + this.height;
            graphics.fill(x, y, addX, addY, -15658735);

            for (int i = 0; i < 4; i++) {
                graphics.fill(x, y + i, addX, y + i + 1, Math.max(0, 30 - i * 8) << 24);
            }

            graphics.enableScissor(x, y, addX, addY);
            if (this.visibleRows.isEmpty()) {
                this.renderEmptyState(graphics, x, y, addY);
            }

            boolean headers = this.showHeaders();
            long now = Util.getMillis();
            if (this.revealStart < 0L) {
                this.revealStart = now;
            }

            int rowLength = this.rowLeft();
            int rowWidth = this.contentWidth();
            int categoryY = y + this.topPad() - (int)this.scroll;
            String lastCategory = null;

            for (int i = 0; i < this.visibleRows.size(); i++) {
                ConfigEntryRow row = this.visibleRows.get(i);
                if (i > 0) {
                    categoryY += 4;
                }

                String category = row.categoryKey();
                float entrance = AnimationUtils.easeOutCubic(Mth.clamp((float)(now - this.revealStart - Math.min(i, 12) * 35L) / 170.0F, 0.0F, 1.0F));
                if (headers && !category.equals(lastCategory)) {
                    if (categoryY + 18 >= y && categoryY <= addY) {
                        this.renderCategoryHeader(graphics, ConfigScreenStyle.categoryLabel(category), rowLength, categoryY, rowWidth, entrance);
                    }

                    categoryY += 18;
                }

                lastCategory = category;
                int rowH = row.height;
                if (categoryY + rowH >= y && categoryY <= addY) {
                    boolean inPanel = mx >= x && mx <= addX && my >= y && my <= addY;
                    boolean hovered = inPanel && mx >= rowLength && mx <= rowLength + rowWidth && my >= categoryY && my <= categoryY + rowH;
                    row.render(graphics, i, categoryY, rowLength, rowWidth, mx, my, hovered, entrance, partialTick);
                    if (hovered) {
                        this.captureTooltip(row, mx, my, rowLength, rowWidth);
                    }
                } else {
                    row.hoverStart = 0L;
                }

                categoryY += rowH;
            }

            graphics.disableScissor();
            if (this.pendingTooltipRow != this.tooltipRow) {
                this.tooltipRow = this.pendingTooltipRow;
                this.tooltipSince = Util.getMillis();
            }

            this.renderEdgeFades(graphics, x, y, addX, addY);
            ConfigScreenStyle.drawNotchedBorder(graphics, x, y, addX, addY, -14803422);
            this.renderScrollbar(graphics, mx, my);
        }
    }

    private void renderEdgeFades(GuiGraphicsExtractor graphics, int x, int y, int addX, int addY) {
        double maxScroll = Math.max(0, this.totalContentHeight() - this.height);
        if (this.scroll > 1.0) {
            for (int i = 0; i < 10; i++) {
                float fade = 1.0F - i / 10.0F;
                graphics.fill(x, y + i, addX - 4, y + i + 1, (int)(208.0F * fade * fade) << 24 | 1118481);
            }
        }

        if (this.scroll < maxScroll - 1.0) {
            for (int i = 0; i < 10; i++) {
                float fade = 1.0F - i / 10.0F;
                graphics.fill(x, addY - 1 - i, addX - 4, addY - i, (int)(208.0F * fade * fade) << 24 | 1118481);
            }
        }
    }

    private void renderEmptyState(GuiGraphicsExtractor graphics, int x, int y, int addY) {
        Minecraft minecraft = Minecraft.getInstance();
        String text = this.query.isBlank()
            ? I18n.get("tooltipoverhaul.config.empty", new Object[0])
            : I18n.get("tooltipoverhaul.config.empty_search", new Object[]{this.query});
        int textY = y + (addY - y - 9) / 2;
        graphics.text(minecraft.font, text, x + (this.width - minecraft.font.width(text)) / 2, textY, -11908534, false);
    }

    private void captureTooltip(ConfigEntryRow row, int mx, int my, int rowLeft, int rowWidth) {
        if (row.swatchHovered) {
            this.pendingTooltip = List.of(Component.translatable("tooltipoverhaul.config.swatch_hint"));
            this.pendingTooltipRow = row;
            this.tooltipX = mx;
            this.tooltipY = my;
        } else if (mx > rowLeft + rowWidth - row.widget.getWidth() - 30) {
            if (row.hoverStart == 0L) {
                row.hoverStart = Util.getMillis();
            }
        } else {
            if (row.hoverStart == 0L) {
                row.hoverStart = Util.getMillis();
            }

            if (Util.getMillis() - row.hoverStart >= 450L) {
                List<Component> lines = row.tooltipLines();
                if (!lines.isEmpty()) {
                    this.pendingTooltip = lines;
                    this.pendingTooltipRow = row;
                    this.tooltipX = mx;
                    this.tooltipY = my;
                }
            }
        }
    }

    void renderPendingTooltip(GuiGraphicsExtractor graphics, Font font, int screenWidth, int screenHeight) {
        if (this.pendingTooltip != null && !this.pendingTooltip.isEmpty()) {
            float fade = AnimationUtils.easeOutQuad(Mth.clamp((float)(Util.getMillis() - this.tooltipSince) / 120.0F, 0.0F, 1.0F));
            int maxTextWidth = 200;
            List<FormattedCharSequence> wrapped = new ArrayList<>();

            for (Component line : this.pendingTooltip) {
                wrapped.addAll(font.split(line, 200));
            }

            ConfigTooltipRenderer.render(
                graphics,
                font,
                List.of(new ConfigTooltipRenderer.Section(wrapped, 14540253)),
                this.tooltipX,
                this.tooltipY,
                screenWidth,
                screenHeight,
                4,
                this.accent,
                fade
            );
        }
    }

    private void renderCategoryHeader(GuiGraphicsExtractor graphics, String category, int x, int y, int width, float entrance) {
        int slide = Math.round((1.0F - entrance) * 16.0F);
        ConfigScreenStyle.renderSectionHeader(graphics, Minecraft.getInstance().font, category, x + slide, y, width, this.accent, Math.round(255.0F * entrance));
    }

    private void renderScrollbar(GuiGraphicsExtractor graphics, int mx, int my) {
        if (this.scrollable()) {
            ConfigScroll.render(graphics, this.getX() + this.width, this.scrollbarGeometry(), this.accent, mx, my, this.draggingScrollbar);
        }
    }

    private ConfigScroll.Geometry scrollbarGeometry() {
        return ConfigScroll.fromContent(this.getY(), this.getY() + this.height, this.totalContentHeight(), this.scroll);
    }

    public boolean mouseScrolled(double mx, double my, double deltaX, double delta) {
        if (this.visible && this.isIn(mx, my) && this.scrollable()) {
            this.draggingScrollbar = false;
            this.targetScroll -= delta * 24.0;
            this.clampScroll();
            return true;
        } else {
            return false;
        }
    }

    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mx = event.x();
        double my = event.y();
        int button = event.button();
        if (this.visible && this.active && this.isIn(mx, my)) {
            if (this.scrollable()) {
                int tx = this.getX() + this.width - 6;
                if (mx >= tx) {
                    ConfigScroll.Geometry bar = this.scrollbarGeometry();
                    double maximum = Math.max(1, this.totalContentHeight() - this.height);
                    if (my >= bar.thumbTop() && my <= bar.thumbTop() + bar.thumbHeight()) {
                        this.draggingScrollbar = true;
                        this.dragOffset = (int)my - bar.thumbTop();
                    } else {
                        this.targetScroll = ConfigScroll.valueFromMouse(my, bar, maximum);
                        this.scroll = this.targetScroll;
                        this.clampScroll();
                    }

                    return true;
                }
            }

            boolean headers = this.showHeaders();
            int contentY = this.getY() + this.topPad() - (int)this.scroll;
            String lastCategory = null;

            for (int i = 0; i < this.visibleRows.size(); i++) {
                ConfigEntryRow row = this.visibleRows.get(i);
                if (i > 0) {
                    contentY += 4;
                }

                String category = row.categoryKey();
                if (headers && !category.equals(lastCategory)) {
                    contentY += 18;
                }

                lastCategory = category;
                if (my >= contentY && my <= contentY + row.height && mx >= this.rowLeft() && mx <= this.rowLeft() + this.contentWidth()) {
                    for (int[] hit : row.swatchHits) {
                        if (button == InputConstants.MOUSE_BUTTON_LEFT && mx >= hit[0] && mx < hit[0] + hit[3] && my >= hit[1] && my < hit[1] + hit[3]) {
                            this.clearFocused();
                            if (this.swatchClickListener != null) {
                                this.swatchClickListener.onSwatchClicked(row, hit[2], (int)mx, (int)my);
                            }

                            return true;
                        }
                    }

                    if (row.clickedReset(mx, my, button, this.rowLeft(), contentY, this.contentWidth())) {
                        this.clearFocused();
                        return true;
                    }

                    if (row.mouseClicked(event, doubleClick)) {
                        this.setFocusedRow(row);
                        return true;
                    }

                    this.clearFocused();
                    return true;
                }

                contentY += row.height;
            }

            this.clearFocused();
            return false;
        } else {
            return false;
        }
    }

    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        double mx = event.x();
        double my = event.y();
        int button = event.button();
        if (this.draggingScrollbar && this.scrollable()) {
            ConfigScroll.Geometry bar = this.scrollbarGeometry();
            if (bar != null && bar.span() > 0) {
                this.targetScroll = ConfigScroll.valueFromDrag(my, this.dragOffset, bar, Math.max(1, this.totalContentHeight() - this.height));
                this.scroll = this.targetScroll;
                this.clampScroll();
                return true;
            } else {
                return true;
            }
        } else {
            return this.focused != null && this.focused.mouseDragged(event, dx, dy);
        }
    }

    public boolean mouseReleased(MouseButtonEvent event) {
        double mx = event.x();
        double my = event.y();
        int button = event.button();
        if (this.draggingScrollbar) {
            this.draggingScrollbar = false;
            return true;
        } else {
            return this.focused != null && this.focused.mouseReleased(event);
        }
    }

    public boolean keyPressed(KeyEvent event) {
        int key = event.key();
        int scanCode = event.keycode();
        int modifiers = event.modifiers();
        return this.focused != null && this.focused.keyPressed(event) || super.keyPressed(event);
    }

    public boolean charTyped(CharacterEvent event) {
        char character = (char)event.codepoint();
        int modifiers = 0;
        return this.focused != null && this.focused.charTyped(event) || super.charTyped(event);
    }

    private boolean isIn(double mx, double my) {
        return mx >= this.getX() && mx <= this.getX() + this.width && my >= this.getY() && my <= this.getY() + this.height;
    }

    private void clearFocused() {
        if (this.focused != null) {
            this.focused.setFocused(false);
            this.focused = null;
        }
    }

    private void setFocusedRow(ConfigEntryRow entryRow) {
        if (this.focused != entryRow) {
            if (this.focused != null) {
                this.focused.setFocused(false);
            }

            this.focused = entryRow;
            if (entryRow != null) {
                entryRow.setFocused(true);
            }
        }
    }

    protected void updateWidgetNarration(NarrationElementOutput narrationElementOutput) {
    }

    interface SwatchClickListener {
        void onSwatchClicked(ConfigEntryRow var1, int var2, int var3, int var4);
    }
}
