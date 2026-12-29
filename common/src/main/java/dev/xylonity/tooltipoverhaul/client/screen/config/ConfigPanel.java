package dev.xylonity.tooltipoverhaul.client.screen.config;

import dev.xylonity.tooltipoverhaul.config.wrapper.ConfigEntry;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import org.lwjgl.glfw.GLFW;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static dev.xylonity.tooltipoverhaul.client.screen.config.ConfigMotion.*;
import static dev.xylonity.tooltipoverhaul.client.screen.config.ConfigScreenStyle.*;

/**
 * Scrollable configuration form
 */
final class ConfigPanel extends AbstractWidget {

    private final List<ConfigEntryRow> allRows = new ArrayList<>();
    private final List<ConfigEntryRow> visibleRows = new ArrayList<>();

    private final Map<String, Float> headerY = new HashMap<>();
    private final Map<String, Long> headerAppear = new HashMap<>();

    private double scroll = 0;
    private double targetScroll = 0;
    private boolean draggingScrollbar = false;
    private int dragOffset = 0;
    private ConfigEntryRow focused = null;
    final int accent;

    private String query = "";
    private String category = null;

    private boolean firstReveal = true;
    private long emptySince = Util.getMillis();
    private float scrollbarAnim;

    private List<ConfigTooltipRenderer.Line> pendingTooltip = null;
    private ConfigEntryRow pendingTooltipRow = null;
    private ConfigEntryRow tooltipRow = null;
    private long tooltipSince = 0;
    private int tooltipX;
    private int tooltipY;

    interface SwatchClickListener {
        void onSwatchClicked(ConfigEntryRow row, int partIndex, ConfigPopup.Anchor anchor);
    }

    private SwatchClickListener swatchClickListener = null;
    private final ConfigModalHost modals;

    void setSwatchClickListener(SwatchClickListener listener) {
        this.swatchClickListener = listener;
    }

    ConfigPanel(int x, int y, int width, int height, int accent, ConfigModalHost modals) {
        super(x, y, width, height, Component.empty());
        this.accent = accent;
        this.modals = modals;
    }

    void tickPanel() {
        for (ConfigEntryRow entryRow : visibleRows) {
            if (entryRow.widget instanceof EditBox editBox) {
                editBox.tick();
            }

        }

    }

    void addEntry(Field field, ConfigEntry configEntry, Object snapshotValue) {
        allRows.add(new ConfigEntryRow(field, configEntry, snapshotValue, accent, modals, this::applyToFields));
        visibleRows.add(allRows.get(allRows.size() - 1));

        recalcLayout();
    }

    void setQuery(String query) {
        this.query = query == null ? "" : query;
        applyFilter(false);
    }

    void setCategory(String category) {
        this.category = category;
        applyFilter(true);
    }

    private void applyFilter(boolean cascade) {
        final Set<ConfigEntryRow> before = new HashSet<>(visibleRows);

        visibleRows.clear();

        final boolean searching = !query.isBlank();
        final String content = query.toLowerCase().replace('_', ' ');

        for (ConfigEntryRow entryRow : allRows) {
            if (searching) {
                if (entryRow.matchesSearch(content)) {
                    visibleRows.add(entryRow);
                }

            }
            else if (category == null || entryRow.categoryKey().equals(category)) {
                visibleRows.add(entryRow);
            }

        }

        recalcLayout();

        targetScroll = 0;
        if (cascade) {
            scroll = 0;
            headerY.clear();
            headerAppear.clear();
            before.clear();
        }

        for (final ConfigEntryRow row : allRows) {
            if (!before.contains(row) || !visibleRows.contains(row)) {
                row.layoutY = Float.NaN;
            }

        }

        final long start = Util.getMillis() + (firstReveal ? 90L : 0L);
        int fresh = 0;
        for (final ConfigEntryRow row : visibleRows) {
            if (!before.contains(row)) {
                row.appearAt = start + (cascade ? Math.min(fresh, 14) * 26L : Math.min(fresh, 10) * 18L);
                fresh++;
            }

        }

        if (visibleRows.isEmpty() && (cascade || !before.isEmpty())) {
            emptySince = start;
        }

        firstReveal = false;
    }

    private boolean showHeaders() {
        if (!query.isBlank() || category == null) {
            final Set<String> keys = new HashSet<>();
            for (final ConfigEntryRow entryRow : visibleRows) {
                keys.add(entryRow.categoryKey());
            }

            return keys.size() > 1;
        }

        return false;
    }

    void applyToFields() {
        for (final ConfigEntryRow entryRow : allRows) {
            entryRow.writeToField();
        }

    }

    void resetAllToDefault() {
        final long now = Util.getMillis();
        int changed = 0;
        for (final ConfigEntryRow entryRow : visibleRows) {
            if (entryRow.resetToDefault()) {
                entryRow.flashAt = now + Math.min(changed++, 16) * 22L;
            }

        }

        for (final ConfigEntryRow entryRow : allRows) {
            entryRow.resetToDefault();
        }

    }

    int visibleCount() {
        return visibleRows.size();
    }

    int countResettable() {
        int count = 0;
        for (final ConfigEntryRow entryRow : allRows) {
            if (entryRow.canReset()) {
                count++;
            }

        }

        return count;
    }

    int countModified() {
        int count = 0;
        for (final ConfigEntryRow entryRow : allRows) {
            if (entryRow.isModified()) {
                count++;
            }

        }

        return count;
    }

    private int contentWidth() {
        return width - FORM_PADDING - SCROLLBAR_ZONE;
    }

    private int rowLeft() {
        return getX() + FORM_PADDING;
    }

    private int topPad() {
        return showHeaders() ? 2 : FORM_PADDING;
    }

    private void recalcLayout() {
        final int width = contentWidth();
        for (final ConfigEntryRow entryRow : visibleRows) {
            entryRow.recalcHeight(width);
        }

        clampScroll();
    }

    private int totalContentHeight() {
        final boolean headers = showHeaders();
        int height = topPad();
        String lastCategory = null;
        for (int i = 0; i < visibleRows.size(); i++) {
            if (i > 0) {
                height += ConfigFormEntry.ROW_GAP;
            }

            final String category = visibleRows.get(i).categoryKey();
            if (headers && !category.equals(lastCategory)) {
                height += SECTION_HEIGHT;
            }

            lastCategory = category;
            height += visibleRows.get(i).fullHeight();
        }

        // Bottom margin
        return height + FORM_PADDING;
    }

    private boolean scrollable() {
        return totalContentHeight() > height;
    }

    private void clampScroll() {
        final double max = Math.max(0, totalContentHeight() - height);
        targetScroll = Math.max(0, Math.min(max, targetScroll));
        scroll = Math.max(0, Math.min(max, scroll));
    }

    @Override
    protected void renderWidget(GuiGraphics graphics, int mx, int my, float partialTick) {
        if (!visible) {
            return;
        }

        pendingTooltip = null;
        pendingTooltipRow = null;

        for (final ConfigEntryRow row : allRows) {
            row.tickExpand();
        }

        if (!draggingScrollbar && scroll != targetScroll) {
            scroll = Math.abs(targetScroll - scroll) < 0.3 ? targetScroll : approach((float) scroll, (float) targetScroll, 20f);

            clampScroll();
        }

        final int x = getX();
        final int y = getY();
        final int addX = x + width;
        final int addY = y + height;
        renderPanel(graphics, x, y, addX, addY);

        graphics.enableScissor(x + 1, y + 1, addX - 1, addY - 1);

        final long now = Util.getMillis();
        if (visibleRows.isEmpty()) {
            renderEmptyState(graphics, x, y, addY, now);
        }

        final boolean headers = showHeaders();
        final boolean inPanel = isIn(mx, my);
        final int rowLeft = rowLeft();
        final int rowWidth = contentWidth();
        final Set<String> seenHeaders = new HashSet<>();

        float contentY = topPad();
        String lastCategory = null;

        // Height added by open text fields above
        int extra = 0;

        for (int i = 0; i < visibleRows.size(); i++) {
            final ConfigEntryRow row = visibleRows.get(i);
            if (i > 0) {
                contentY += ConfigFormEntry.ROW_GAP;
            }

            final String category = row.categoryKey();
            if (headers && !category.equals(lastCategory)) {
                int repeat = 0;
                while (!seenHeaders.add(category + '#' + repeat)) {
                    repeat++;
                }

                final String header = category + '#' + repeat;
                headerAppear.putIfAbsent(header, Math.max(row.appearAt, now));
                final float shown = approach(headerY.getOrDefault(header, contentY), contentY, 18f);
                headerY.put(header, shown);

                final float headerTop = y + shown + extra - (float) scroll;
                if (headerTop + SECTION_HEIGHT >= y && headerTop <= addY) {
                    renderSectionHeader(graphics, Minecraft.getInstance().font, categoryLabel(category), rowLeft, headerTop, ease((now - headerAppear.get(header)) / 300f));
                }

                contentY += SECTION_HEIGHT;
            }

            lastCategory = category;

            row.layoutY = Float.isNaN(row.layoutY) ? contentY : approach(row.layoutY, contentY, 18f);
            final float rowTop = y + row.layoutY + extra - (float) scroll;

            final int rowH = row.fullHeight();
            if (rowTop + rowH >= y && rowTop <= addY) {
                final int drawnTop = Mth.floor(rowTop);
                final boolean hovered = inPanel && mx >= rowLeft && mx <= rowLeft + rowWidth && my >= drawnTop && my <= drawnTop + rowH;

                row.render(graphics, rowTop, rowLeft, rowWidth, mx, my, hovered, ease((now - row.appearAt) / 300f), partialTick);

                if (hovered) {
                    captureTooltip(row, mx, my, rowLeft, rowWidth);
                }

                final int overflow = row.overflowBelow(addY);
                if (overflow > 0) {
                    targetScroll = Math.max(targetScroll, scroll + overflow);
                }

            }
            else {
                row.hide();
            }

            extra += row.extraHeight();
            contentY += row.height;
        }

        clampScroll();

        headerY.keySet().retainAll(seenHeaders);
        headerAppear.keySet().retainAll(seenHeaders);

        graphics.disableScissor();

        if (pendingTooltipRow != tooltipRow) {
            tooltipRow = pendingTooltipRow;
            tooltipSince = Util.getMillis();
        }

        ConfigScroll.renderEdges(graphics, x + 2, y + 1, addX - 2, addY - 1, scroll, Math.max(0, totalContentHeight() - height));

        renderScrollbar(graphics, mx, my);
    }

    private void renderEmptyState(GuiGraphics graphics, int x, int y, int addY, long now) {
        final Font font = Minecraft.getInstance().font;
        final String text = query.isBlank() ? I18n.get("tooltipoverhaul.config.empty") : I18n.get("tooltipoverhaul.config.empty_search", query);

        drawRising(graphics, font, text, x + (width - font.width(text)) / 2, y + (addY - y - font.lineHeight) / 2, TEXT_MUTED, ease((now - emptySince) / 300f));
    }

    private void captureTooltip(ConfigEntryRow row, int mx, int my, int rowLeft, int rowWidth) {
        if (row.swatchHovered) {
            pendingTooltip = List.of(ConfigTooltipRenderer.Line.of(Component.translatable("tooltipoverhaul.config.swatch_hint")));
            pendingTooltipRow = row;
            tooltipX = mx;
            tooltipY = my;
            return;
        }

        if (mx > rowLeft + rowWidth - row.widget.getWidth() - 30) {
            if (row.hoverStart == 0) {
                row.hoverStart = Util.getMillis();
            }

            return;
        }

        if (row.hoverStart == 0) {
            row.hoverStart = Util.getMillis();
        }

        if (Util.getMillis() - row.hoverStart < 450) {
            return;
        }

        final List<ConfigTooltipRenderer.Line> lines = row.hiddenTexts();
        lines.addAll(row.tooltipLines());
        if (!lines.isEmpty()) {
            pendingTooltip = lines;
            pendingTooltipRow = row;
            tooltipX = mx;
            tooltipY = my;
        }

    }

    void renderPendingTooltip(GuiGraphics graphics, Font font, int screenWidth, int screenHeight) {
        if (pendingTooltip == null || pendingTooltip.isEmpty()) {
            return;
        }

        ConfigTooltipRenderer.render(graphics, font, pendingTooltip, tooltipX, tooltipY, screenWidth, screenHeight, ease((Util.getMillis() - tooltipSince) / 160f));
    }

    private void renderScrollbar(GuiGraphics graphics, int mx, int my) {
        if (!scrollable()) {
            scrollbarAnim = 0f;
            return;
        }

        final ConfigScroll.Geometry bar = scrollbarGeometry();
        final boolean engaged = draggingScrollbar || Math.abs(targetScroll - scroll) > 0.5 || ConfigScroll.isHovered(getX() + width, bar, mx, my);
        scrollbarAnim = approach(scrollbarAnim, engaged ? 1f : 0f, engaged ? 16f : 3f);

        ConfigScroll.render(graphics, getX() + width, bar, scrollbarAnim);
    }

    private ConfigScroll.Geometry scrollbarGeometry() {
        return ConfigScroll.fromContent(getY(), getY() + height, totalContentHeight(), scroll);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double delta) {
        if (!visible || !isIn(mx, my) || !scrollable()) {
            return false;
        }

        draggingScrollbar = false;
        targetScroll -= delta * 28.0;

        clampScroll();

        return true;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (!visible || !active || !isIn(mx, my)) {
            return false;
        }

        if (scrollable()) {
            if (mx >= getX() + width - SCROLLBAR_ZONE) {
                ConfigScroll.Geometry bar = scrollbarGeometry();
                final double maximum = Math.max(1, totalContentHeight() - height);
                if (my >= bar.thumbTop() && my <= bar.thumbTop() + bar.thumbHeight()) {
                    draggingScrollbar = true;
                    dragOffset = (int) my - bar.thumbTop();
                }
                else {
                    targetScroll = ConfigScroll.valueFromMouse(my, bar, maximum);

                    clampScroll();
                }

                return true;
            }

        }

        for (final ConfigEntryRow row : visibleRows) {
            if (my >= row.currentY && my <= row.currentY + row.fullHeight() && mx >= rowLeft() && mx <= rowLeft() + contentWidth()) {
                for (int[] hit : row.swatchHits) {
                    if (button == 0 && mx >= hit[0] && mx < hit[0] + hit[3] && my >= hit[1] && my < hit[1] + hit[3]) {
                        clearFocused();
                        if (swatchClickListener != null) {
                            swatchClickListener.onSwatchClicked(row, hit[2], new ConfigPopup.Anchor(hit[0], hit[1], hit[3], hit[3]));
                        }

                        return true;
                    }

                }

                if (row.clickedReset(mx, my, button)) {
                    clearFocused();
                    return true;
                }

                if (row.mouseClicked(mx, my, button)) {
                    setFocusedRow(row);
                    return true;
                }

                clearFocused();

                return true;
            }

        }

        clearFocused();

        return false;
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (draggingScrollbar && scrollable()) {
            final ConfigScroll.Geometry bar = scrollbarGeometry();
            if (bar == null || bar.span() <= 0) {
                return true;
            }

            targetScroll = ConfigScroll.valueFromDrag(my, dragOffset, bar, Math.max(1, totalContentHeight() - height));
            scroll = targetScroll;

            clampScroll();

            return true;
        }

        return focused != null && focused.mouseDragged(mx, my, button, dx, dy);
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        if (draggingScrollbar) {
            draggingScrollbar = false;

            return true;
        }

        return focused != null && focused.mouseReleased(mx, my, button);
    }

    @Override
    public boolean keyPressed(int key, int scanCode, int modifiers) {
        if (focused != null && focused.widget instanceof EditBox && (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER)) {
            clearFocused();
            return true;
        }

        return (focused != null && focused.keyPressed(key, scanCode, modifiers)) || super.keyPressed(key, scanCode, modifiers);
    }

    @Override
    public boolean charTyped(char character, int modifiers) {
        return (focused != null && focused.charTyped(character, modifiers)) || super.charTyped(character, modifiers);
    }

    boolean releaseEditing() {
        if (focused == null || !focused.isEditing()) {
            return false;
        }

        clearFocused();
        return true;
    }

    private boolean isIn(double mx, double my) {
        return mx >= getX() && mx <= getX() + width && my >= getY() && my <= getY() + height;
    }

    private void clearFocused() {
        if (focused != null) {
            focused.setFocused(false);
            focused = null;
        }

    }

    private void setFocusedRow(ConfigEntryRow entryRow) {
        if (focused == entryRow) {
            return;
        }

        if (focused != null) {
            focused.setFocused(false);
        }

        focused = entryRow;
        if (entryRow != null) {
            entryRow.setFocused(true);
        }

    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput narrationElementOutput) {
        ;;
    }

}