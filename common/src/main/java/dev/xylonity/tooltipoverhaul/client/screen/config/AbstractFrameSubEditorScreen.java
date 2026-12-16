package dev.xylonity.tooltipoverhaul.client.screen.config;

import com.mojang.blaze3d.platform.InputConstants;
import com.google.gson.JsonObject;
import dev.xylonity.tooltipoverhaul.client.util.AnimationUtils;
import dev.xylonity.tooltipoverhaul.client.util.ColorUtils;
import dev.xylonity.tooltipoverhaul.client.util.GuiInput;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.IntSupplier;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jetbrains.annotations.Nullable;

abstract class AbstractFrameSubEditorScreen extends AbstractConfigScreen {
    protected final JsonObject root;
    protected final JsonObject draft;
    protected final ItemStack sample;
    protected final Consumer<JsonObject> apply;
    protected final List<AbstractWidget> controls = new ArrayList<>();
    protected AbstractWidget focusedControl;
    private final List<ConfigFormEntry> controlRows = new ArrayList<>();
    private final List<Integer> navigationItems = new ArrayList<>();
    private final ConfigThreePaneLayout panelLayout = new ConfigThreePaneLayout(10, 8, 52, 36, 36, 130, 112, 220, 140);
    private ConfigNavigationList<Integer> navigationList;
    private double controlScroll;
    private boolean draggingControlBar;
    private double controlBarOffset;
    private String previewError = "";
    private final FramePreviewPanel previewPanel;
    private JsonObject previousPreview;
    private ConfigFormEntry hoveredControlRow;
    private long hoveredControlSince;
    private int hoverMouseX;
    private int hoverMouseY;
    private long controlRevealAt = -1L;

    protected AbstractFrameSubEditorScreen(
        Component title, Screen parent, JsonObject root, JsonObject entry, ItemStack sample, int accent, Consumer<JsonObject> apply
    ) {
        super(title, parent, accent);
        this.root = root.deepCopy();
        this.draft = entry.deepCopy();
        this.sample = sample.isEmpty() ? new ItemStack(Items.DIAMOND_SWORD) : sample.copy();
        this.previewPanel = new FramePreviewPanel(accent);
        this.apply = apply;
    }

    protected static Component text(String key) {
        return Component.translatable("tooltipoverhaul.config.frames." + key);
    }

    protected final int listLeft() {
        return this.panelLayout.left();
    }

    protected final int listWidth() {
        return this.panelLayout.leftWidth();
    }

    protected final int listTop() {
        return this.panelLayout.top();
    }

    protected final int listBottom() {
        return this.panelLayout.leftBottom();
    }

    protected final int formLeft() {
        return this.panelLayout.centerLeft();
    }

    protected final int formWidth() {
        return this.panelLayout.centerRight() - this.panelLayout.centerLeft();
    }

    protected final int formTop() {
        return this.panelLayout.top();
    }

    protected final int formBottom() {
        return this.panelLayout.contentBottom();
    }

    protected final int previewLeft() {
        return this.panelLayout.rightLeft();
    }

    protected final int previewWidth() {
        return this.panelLayout.rightWidth();
    }

    protected final int previewBottom() {
        return this.panelLayout.contentBottom();
    }

    protected abstract int entryCount();

    protected abstract int selectedEntryIndex();

    protected abstract Component entryLabel(int var1);

    protected abstract void addToolbarWidgets();

    protected abstract void buildControls();

    protected abstract void syncControls();

    protected abstract void selectEntry(int var1);

    protected abstract void configurePreview(JsonObject var1);

    protected Component entryDescription(int index) {
        return Component.empty();
    }

    protected int entryRowHeight(int index, int contentWidth) {
        return this.entryDescription(index).getString().isEmpty() ? 22 : 30;
    }

    protected int entryLeadingWidth(int index) {
        return 0;
    }

    protected int entryTrailingWidth(int index) {
        return 0;
    }

    protected void renderEntryLeading(GuiGraphicsExtractor graphics, int index, int x, int y, int rowHeight, int alpha, boolean selected, boolean hovered) {
    }

    protected void renderEntryTrailing(GuiGraphicsExtractor graphics, int index, int right, int y, int rowHeight, int alpha, boolean selected, boolean hovered) {
    }

    protected Component navigationTitle() {
        return Component.literal(this.title.getString().toUpperCase(Locale.ROOT));
    }

    protected Component subtitle() {
        return Component.empty();
    }

    protected void renderEmptyList(GuiGraphicsExtractor graphics) {
    }

    @Override
    protected final void initScreen() {
        this.panelLayout.resize(this.width, this.height);
        this.rebuildNavigation();
        this.addToolbarWidgets();
        this.addCenteredFooterButtons(100, 8, new AbstractConfigScreen.FooterAction[]{new AbstractConfigScreen.FooterAction(text("effect_apply"), () -> {
            this.commitControls();
            this.apply.accept(this.draft);
            this.onClose();
        }, true), new AbstractConfigScreen.FooterAction(Component.translatable("gui.cancel"), this::onClose, false)});
        this.buildControls();
        this.clampControlScroll();
    }

    private void rebuildNavigation() {
        this.navigationItems.clear();

        for (int i = 0; i < this.entryCount(); i++) {
            this.navigationItems.add(i);
        }

        ConfigNavigationList.Adapter<Integer> adapter = new ConfigNavigationList.Adapter<Integer>() {
            {
                Objects.requireNonNull(AbstractFrameSubEditorScreen.this);
            }

            public Component label(Integer item, int index) {
                return AbstractFrameSubEditorScreen.this.entryLabel(index);
            }

            public Component description(Integer item, int index) {
                return AbstractFrameSubEditorScreen.this.entryDescription(index);
            }

            public int rowHeight(Integer item, int index, int contentWidth) {
                return AbstractFrameSubEditorScreen.this.entryRowHeight(index, contentWidth);
            }

            public int leadingWidth(Integer item, int index) {
                return AbstractFrameSubEditorScreen.this.entryLeadingWidth(index);
            }

            public int trailingWidth(Integer item, int index) {
                return AbstractFrameSubEditorScreen.this.entryTrailingWidth(index);
            }

            public void renderLeading(
                GuiGraphicsExtractor graphics, Integer item, int index, int x, int y, int rowHeight, int alpha, boolean selected, boolean hovered
            ) {
                AbstractFrameSubEditorScreen.this.renderEntryLeading(graphics, index, x, y, rowHeight, alpha, selected, hovered);
            }

            public void renderTrailing(
                GuiGraphicsExtractor graphics, Integer item, int index, int right, int y, int rowHeight, int alpha, boolean selected, boolean hovered
            ) {
                AbstractFrameSubEditorScreen.this.renderEntryTrailing(graphics, index, right, y, rowHeight, alpha, selected, hovered);
            }
        };
        this.navigationList = new ConfigNavigationList<>(
            this.listLeft(),
            this.listTop(),
            this.listWidth(),
            this.listBottom() - this.listTop(),
            this.navigationTitle(),
            this.accent,
            this.navigationItems,
            adapter,
            this::selectNavigationEntry
        );
        this.navigationList.setSelectedIndex(this.selectedEntryIndex());
    }

    private void selectNavigationEntry(int index) {
        this.commitControls();
        this.selectEntry(index);
        this.navigationList.setSelectedIndex(this.selectedEntryIndex());
    }

    protected final void refreshNavigation() {
        if (this.navigationItems.size() != this.entryCount()) {
            this.rebuildNavigation();
        } else if (this.navigationList != null) {
            this.navigationList.setSelectedIndex(this.selectedEntryIndex());
        }

        if (this.navigationList != null) {
            this.navigationList.setMessage(this.navigationTitle());
        }
    }

    protected final void addControl(AbstractWidget widget, Component label, String description, String key) {
        this.addControl(widget, label, description, key, null);
    }

    protected final void addControl(AbstractWidget widget, Component label, String description, String key, @Nullable Runnable reset) {
        this.controls.add(widget);
        this.controlRows.add(new AbstractFrameSubEditorScreen.SubEditorFormEntry(label, description, widget, key, reset));
    }

    protected final void addControl(AbstractWidget widget, Component label, String key) {
        this.addControl(widget, label, "", key, null);
    }

    protected final void addControl(AbstractWidget widget, Component label, String key, @Nullable Runnable reset) {
        this.addControl(widget, label, "", key, reset);
    }

    protected final void addColorControl(
        StyledEditBox box, Component label, String key, IntSupplier color, BiConsumer<Integer, Integer> openPicker, @Nullable Runnable reset
    ) {
        this.controls.add(box);
        AbstractFrameSubEditorScreen.SubEditorFormEntry entry = new AbstractFrameSubEditorScreen.SubEditorFormEntry(label, "", box, key, reset);
        entry.swatchColor = color;
        entry.swatchOpen = openPicker;
        this.controlRows.add(entry);
    }

    protected static boolean isHexColor(String raw) {
        return raw != null && raw.trim().matches("(?i)(#|0x)[0-9a-f]{6}([0-9a-f]{2})?");
    }

    protected final void clearControls() {
        this.controls.clear();
        this.controlRows.clear();
        this.focusedControl = null;
        this.controlRevealAt = -1L;
    }

    protected final void commitControls() {
        if (this.focusedControl != null) {
            this.focusedControl.setFocused(false);
        }

        this.syncControls();
    }

    protected final void rebuildScreen() {
        this.clearWidgets();
        this.init();
    }

    private int controlsContentHeight() {
        int total = 12;
        int rowWidth = Math.max(1, this.formWidth() - 14);

        for (ConfigFormEntry row : this.controlRows) {
            row.recalcHeight(rowWidth);
            total += row.height;
        }

        return total + Math.max(0, this.controlRows.size() - 1) * 4;
    }

    private double maxControlScroll() {
        return Math.max(0, this.controlsContentHeight() - (this.formBottom() - this.formTop()));
    }

    private void clampControlScroll() {
        this.controlScroll = Mth.clamp(this.controlScroll, 0.0, this.maxControlScroll());
    }

    private ConfigScroll.Geometry controlScrollbar() {
        return ConfigScroll.fromContent(this.formTop(), this.formBottom(), this.controlsContentHeight(), this.controlScroll);
    }

    public final void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        ConfigScreenStyle.restoreGuiRenderState(graphics);
        this.syncControls();
        this.panelLayout.resize(this.width, this.height);
        this.refreshNavigation();
        this.clampControlScroll();
        this.renderScreenShell(graphics, this.subtitle().getString());
        this.navigationList.setBounds(this.listLeft(), this.listTop(), this.listWidth(), this.listBottom() - this.listTop());
        this.navigationList.extractRenderState(graphics, this.modals.isOpen() ? -1 : mouseX, this.modals.isOpen() ? -1 : mouseY, partialTick);
        if (this.entryCount() == 0) {
            this.renderEmptyList(graphics);
        }

        this.renderForm(graphics, mouseX, mouseY, partialTick);
        ConfigScreenStyle.restoreGuiRenderState(graphics);
        this.renderPreviewPanel(graphics, this.modals.isOpen() ? -1 : mouseX, this.modals.isOpen() ? -1 : mouseY);
        ConfigScreenStyle.restoreGuiRenderState(graphics);
        super.extractRenderState(graphics, this.modals.isOpen() ? -1 : mouseX, this.modals.isOpen() ? -1 : mouseY, partialTick);
        this.renderControlTooltip(graphics);
        this.renderModalLayer(graphics, mouseX, mouseY, partialTick);
    }

    private void renderForm(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        int left = this.formLeft();
        int right = left + this.formWidth();
        ConfigScreenStyle.drawCard(graphics, left, this.formTop(), right, this.formBottom(), -435089133, -14474457);
        graphics.enableScissor(left, this.formTop() + 2, right, this.formBottom() - 2);
        int y = this.formTop() + 6 - (int)this.controlScroll;
        long now = Util.getMillis();
        if (this.controlRevealAt < 0L) {
            this.controlRevealAt = now;
        }

        ConfigFormEntry hoverCandidate = null;

        for (int i = 0; i < this.controlRows.size(); i++) {
            if (i > 0) {
                y += 4;
            }

            ConfigFormEntry row = this.controlRows.get(i);
            int rowLeft = left + 6;
            int rowWidth = this.formWidth() - 14;
            row.recalcHeight(rowWidth);
            boolean hovered = !this.modals.isOpen()
                && mouseX >= rowLeft
                && mouseX < rowLeft + rowWidth
                && mouseY >= y
                && mouseY < y + row.height
                && mouseY >= this.formTop()
                && mouseY < this.formBottom();
            if (y + row.height >= this.formTop() && y <= this.formBottom()) {
                float entrance = AnimationUtils.easeOutCubic(Mth.clamp((float)(now - this.controlRevealAt - Math.min(i, 12) * 35L) / 170.0F, 0.0F, 1.0F));
                row.render(graphics, i, y, rowLeft, rowWidth, mouseX, mouseY, hovered, entrance, partialTick);
                if (hovered && row.widget != null && mouseX < row.widget.getX() - 10) {
                    hoverCandidate = row;
                }
            } else if (row.widget != null) {
                row.widget.setY(-1000);
            }

            y += row.height;
        }

        graphics.disableScissor();
        if (this.hoveredControlRow != hoverCandidate) {
            this.hoveredControlRow = hoverCandidate;
            this.hoveredControlSince = Util.getMillis();
        }

        if (this.hoveredControlRow != null || mouseX >= left && mouseX < right) {
            this.hoverMouseX = mouseX;
            this.hoverMouseY = mouseY;
        }

        ConfigScroll.render(graphics, right, this.controlScrollbar(), this.accent, mouseX, mouseY, this.draggingControlBar);
    }

    private void renderControlTooltip(GuiGraphicsExtractor graphics) {
        if (!this.modals.isOpen()) {
            for (ConfigFormEntry row : this.controlRows) {
                if (row instanceof AbstractFrameSubEditorScreen.SubEditorFormEntry entry && entry.swatchHovered) {
                    ConfigTooltipRenderer.render(
                        graphics,
                        this.font,
                        List.of(new ConfigTooltipRenderer.Section(this.font.split(Component.translatable("tooltipoverhaul.config.swatch_hint"), 200), 16777215)),
                        this.hoverMouseX,
                        this.hoverMouseY,
                        this.width,
                        this.height,
                        50,
                        this.accent,
                        1.0F
                    );
                    return;
                }
            }

            if (this.hoveredControlRow != null && Util.getMillis() - this.hoveredControlSince >= 400L) {
                List<FormattedCharSequence> lines = this.font
                    .split(
                        Component.translatable("tooltipoverhaul.config.frames.tooltip.key", new Object[]{this.hoveredControlRow.stableKey})
                            .withStyle(style -> style.withColor(7368826)),
                        200
                    );
                float fade = AnimationUtils.easeOutQuad(Mth.clamp((float)(Util.getMillis() - this.hoveredControlSince - 400L) / 120.0F, 0.0F, 1.0F));
                ConfigTooltipRenderer.render(
                    graphics,
                    this.font,
                    List.of(new ConfigTooltipRenderer.Section(lines, 16777215)),
                    this.hoverMouseX,
                    this.hoverMouseY,
                    this.width,
                    this.height,
                    50,
                    this.accent,
                    fade
                );
            }
        }
    }

    private void renderPreviewPanel(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        JsonObject entry = this.draft.deepCopy();
        this.configurePreview(entry);
        entry.addProperty("tooltipAppearAnimation", "none");
        entry.addProperty("tooltipDisappearAnimation", "none");
        entry.addProperty("iconAppearAnimation", "none");
        entry.addProperty("showSecondPanel", false);
        if (!entry.equals(this.previousPreview)) {
            this.previewError = this.previewPanel.refresh(this.root, entry);
            if (this.previousPreview == null) {
                this.previewPanel.selectStack(this.sample);
            }

            this.previousPreview = entry;
        }

        int top = this.panelLayout.top() + 26;
        this.previewPanel.setBounds(this.previewLeft(), top, this.previewWidth(), this.previewBottom() - top);
        this.previewPanel.render(graphics, this.font, this.width, this.height, mouseX, mouseY, this.previewError);
    }

    @Override
    protected final boolean handleMouseClicked(double mouseX, double mouseY, int button) {
        if (this.focusedControl != null && !this.focusedControl.isMouseOver(mouseX, mouseY)) {
            this.focusedControl.setFocused(false);
            this.focusedControl = null;
            this.syncControls();
        }

        if (this.previewPanel.mouseClicked(GuiInput.click(mouseX, mouseY, button), false)) {
            return true;
        } else if (this.navigationList != null && this.navigationList.mouseClicked(GuiInput.click(mouseX, mouseY, button), false)) {
            return true;
        } else {
            ConfigScroll.Geometry scrollbar = this.controlScrollbar();
            if (button == InputConstants.MOUSE_BUTTON_LEFT
                && scrollbar != null
                && mouseX >= this.formLeft() + this.formWidth() - 8
                && mouseX < this.formLeft() + this.formWidth()
                && mouseY >= scrollbar.top()
                && mouseY < scrollbar.bottom()) {
                if (mouseY >= scrollbar.thumbTop() && mouseY < scrollbar.thumbTop() + scrollbar.thumbHeight()) {
                    this.draggingControlBar = true;
                    this.controlBarOffset = mouseY - scrollbar.thumbTop();
                } else {
                    this.controlScroll = ConfigScroll.valueFromMouse(mouseY, scrollbar, this.maxControlScroll());
                }

                return true;
            } else if (mouseX >= this.formLeft() && mouseX < this.formLeft() + this.formWidth() && mouseY >= this.formTop() && mouseY < this.formBottom()) {
                if (button == InputConstants.MOUSE_BUTTON_LEFT) {
                    for (ConfigFormEntry row : new ArrayList<>(this.controlRows)) {
                        if (row instanceof AbstractFrameSubEditorScreen.SubEditorFormEntry entry
                            && (entry.clickedSwatch(mouseX, mouseY) || entry.clickedReset(mouseX, mouseY))) {
                            return true;
                        }
                    }
                }

                for (AbstractWidget widget : this.controls) {
                    if (widget.mouseClicked(GuiInput.click(mouseX, mouseY, button), false)) {
                        if (this.focusedControl != null && this.focusedControl != widget) {
                            this.focusedControl.setFocused(false);
                        }

                        if (this.controls.contains(widget)) {
                            this.focusedControl = widget;
                            widget.setFocused(true);
                        }

                        return true;
                    }
                }

                return true;
            } else {
                return super.handleMouseClicked(mouseX, mouseY, button);
            }
        }
    }

    @Override
    protected final boolean handleMouseDragged(double mouseX, double mouseY, int button, double deltaX, double deltaY) {
        if (this.previewPanel.mouseDragged(deltaX, deltaY)) {
            return true;
        } else if (this.navigationList != null && this.navigationList.mouseDragged(GuiInput.click(mouseX, mouseY, button), deltaX, deltaY)) {
            return true;
        } else if (this.draggingControlBar && button == InputConstants.MOUSE_BUTTON_LEFT) {
            ConfigScroll.Geometry scrollbar = this.controlScrollbar();
            if (scrollbar != null) {
                this.controlScroll = ConfigScroll.valueFromDrag(mouseY, this.controlBarOffset, scrollbar, this.maxControlScroll());
            }

            return true;
        } else {
            return this.focusedControl != null && this.focusedControl.mouseDragged(GuiInput.click(mouseX, mouseY, button), deltaX, deltaY)
                || super.handleMouseDragged(mouseX, mouseY, button, deltaX, deltaY);
        }
    }

    @Override
    protected final boolean handleMouseReleased(double mouseX, double mouseY, int button) {
        this.previewPanel.mouseReleased();
        boolean listConsumed = this.navigationList != null && this.navigationList.mouseReleased(GuiInput.click(mouseX, mouseY, button));
        if (this.draggingControlBar && button == InputConstants.MOUSE_BUTTON_LEFT) {
            this.draggingControlBar = false;
            return true;
        } else {
            if (this.focusedControl != null) {
                this.focusedControl.mouseReleased(GuiInput.click(mouseX, mouseY, button));
            }

            this.syncControls();
            return listConsumed || super.handleMouseReleased(mouseX, mouseY, button);
        }
    }

    @Override
    protected final boolean handleMouseScrolled(double mouseX, double mouseY, double delta) {
        if (this.previewPanel.mouseScrolled(mouseX, mouseY, delta)) {
            return true;
        } else if (this.navigationList != null && this.navigationList.mouseScrolled(mouseX, mouseY, 0.0, delta)) {
            return true;
        } else if (mouseX >= this.formLeft() && mouseX < this.formLeft() + this.formWidth() && mouseY >= this.formTop() && mouseY < this.formBottom()) {
            this.controlScroll = Mth.clamp(this.controlScroll - delta * 24.0, 0.0, this.maxControlScroll());
            return true;
        } else {
            return super.handleMouseScrolled(mouseX, mouseY, delta);
        }
    }

    @Override
    protected final boolean handleKeyPressed(int key, int scanCode, int modifiers) {
        return this.focusedControl != null && this.focusedControl.keyPressed(GuiInput.key(key, scanCode, modifiers))
            || super.handleKeyPressed(key, scanCode, modifiers);
    }

    @Override
    protected final boolean handleCharTyped(char character, int modifiers) {
        return this.focusedControl != null && this.focusedControl.charTyped(GuiInput.character(character, modifiers))
            || super.handleCharTyped(character, modifiers);
    }

    @Override
    protected final void tickScreen() {
    }

    public void onClose() {
        if (this.parent instanceof FrameEditorScreen editor && this.previousPreview != null) {
            editor.selectPreviewItem(this.previewPanel.selectedStack());
        }

        this.previewPanel.close();
        this.returnToParent();
    }

    public void removed() {
        this.previewPanel.close();
        super.removed();
    }

    private final class SubEditorFormEntry extends ConfigFormEntry {
        @Nullable
        private final Runnable reset;
        @Nullable
        IntSupplier swatchColor;
        @Nullable
        BiConsumer<Integer, Integer> swatchOpen;
        boolean swatchHovered;

        SubEditorFormEntry(Component label, String description, AbstractWidget widget, String key, @Nullable Runnable reset) {
            Objects.requireNonNull(AbstractFrameSubEditorScreen.this);
            super(label, description, widget, key, AbstractFrameSubEditorScreen.this.accent, 32);
            this.reset = reset;
        }

        private int swatchX() {
            return this.widget == null ? 0 : this.widget.getX() - 16;
        }

        private int swatchY() {
            return this.widget == null ? 0 : this.widget.getY() + 3;
        }

        @Override
        protected void renderAccessories(
            GuiGraphicsExtractor graphics, int mouseX, int mouseY, int widgetX, int widgetY, int alpha, float textFade, float entrance, float hover
        ) {
            this.swatchHovered = false;
            int resetX = widgetX - 24;
            if (this.swatchColor != null && textFade > 0.5F) {
                int sx = widgetX - 16;
                int sy = widgetY + 3;
                this.swatchHovered = mouseX >= sx && mouseX < sx + 12 && mouseY >= sy && mouseY < sy + 12;
                ConfigScreenStyle.drawColorSwatch(graphics, sx, sy, 12, this.swatchColor.getAsInt(), this.accent, this.swatchHovered, alpha);
                resetX -= 16;
            }

            if (this.reset != null && !(hover <= 0.3F)) {
                int resetY = this.currentY + (this.height - 18) / 2;
                boolean resetHovered = mouseX >= resetX && mouseX < resetX + 18 && mouseY >= resetY && mouseY < resetY + 18;
                int resetAlpha = (int)(255.0F * (hover - 0.3F) / 0.7F);
                ConfigScreenStyle.drawCard(
                    graphics,
                    resetX,
                    resetY,
                    resetX + 18,
                    resetY + 18,
                    ColorUtils.withAlpha(resetHovered ? 2105380 : 1710620, resetAlpha),
                    ColorUtils.withAlpha(resetHovered ? ColorUtils.dimAccent(this.accent) : 3026482, resetAlpha)
                );
                ConfigIconButton.drawIcon(
                    graphics,
                    ConfigIconButton.Icon.REPEAT,
                    resetX + (18 - ConfigIconButton.Icon.REPEAT.width) / 2,
                    resetY + (18 - ConfigIconButton.Icon.REPEAT.height) / 2,
                    resetHovered ? ColorUtils.withAlpha(this.accent & 16777215, resetAlpha) : ColorUtils.withAlpha(9079434, resetAlpha)
                );
            }
        }

        boolean clickedSwatch(double mouseX, double mouseY) {
            if (this.swatchOpen != null && this.widget != null) {
                int sx = this.swatchX();
                int sy = this.swatchY();
                if (mouseX >= sx && mouseX < sx + 12 && mouseY >= sy && mouseY < sy + 12) {
                    ConfigScreenStyle.playClickSound();
                    this.swatchOpen.accept(sx, sy);
                    return true;
                } else {
                    return false;
                }
            } else {
                return false;
            }
        }

        boolean clickedReset(double mouseX, double mouseY) {
            if (this.reset != null && this.widget != null && !(this.hoverAnim <= 0.3F)) {
                int resetX = this.widget.getX() - 24 - (this.swatchColor != null ? 16 : 0);
                int resetY = this.currentY + (this.height - 18) / 2;
                if (mouseX >= resetX && mouseX < resetX + 18 && mouseY >= resetY && mouseY < resetY + 18) {
                    ConfigScreenStyle.playClickSound();
                    this.reset.run();
                    return true;
                } else {
                    return false;
                }
            } else {
                return false;
            }
        }

        @Override
        protected void prepareWidgetWidth(int rowWidth) {
            int controlWidth = Math.min(Math.max(40, rowWidth - 28), Math.min(220, Math.max(100, (int)(rowWidth * 0.42F))));
            if (this.widget instanceof StyledEditBox box) {
                box.setBaseWidth(controlWidth);
            } else if (this.widget != null) {
                this.widget.setWidth(controlWidth);
            }
        }

        @Override
        protected int expandedWidgetWidth(int rowWidth) {
            return rowWidth - 16;
        }
    }
}
