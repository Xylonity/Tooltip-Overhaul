package dev.xylonity.tooltipoverhaul.client.screen.config;

import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;

import org.jetbrains.annotations.Nullable;
import java.util.ArrayList;
import java.util.List;

import static dev.xylonity.tooltipoverhaul.client.screen.config.ConfigMotion.*;
import static dev.xylonity.tooltipoverhaul.client.screen.config.ConfigScreenStyle.*;
import static dev.xylonity.tooltipoverhaul.client.util.ColorUtils.mixRgb;

/**
 * Visual and interaction contract for one configuration value
 */
class ConfigFormEntry {

    // Vertical gap
    static final int ROW_GAP = 2;
    static final int TEXT_INSET = 10;

    private static final int MINIMUM_HEIGHT = 30;
    private static final int RESET_SIZE = 16;

    Component label;
    String description;
    @Nullable AbstractWidget widget;
    String stableKey;
    int accent;

    long hoverStart;
    long flashAt;

    int height;
    int currentY;

    private float hoverAnim;
    private float modifiedAnim;
    private float resetAnim;
    private float resetHoverAnim;
    private int resetX;
    private int resetY;

    private List<FormattedCharSequence> descriptionLines = List.of();
    private int cachedWidth = -1;
    private int cachedAccessories;
    private boolean labelCut;

    ConfigFormEntry() {
        this(Component.empty(), "", null, "", 0);
    }

    ConfigFormEntry(Component label, String description, @Nullable AbstractWidget widget, String stableKey, int accent) {
        this.label = label;
        this.description = description;
        this.widget = widget;
        this.stableKey = stableKey;
        this.accent = accent;
        this.height = MINIMUM_HEIGHT;
    }

    final void initialize(Component label, String description, @Nullable AbstractWidget widget, String stableKey, int accent, int height) {
        this.label = label;
        this.description = description;
        this.widget = widget;
        this.stableKey = stableKey;
        this.accent = accent;
        this.height = height;
        this.cachedWidth = -1;
        this.descriptionLines = List.of();
    }

    boolean isModified() {
        return false;
    }

    boolean requiresRestart() {
        return false;
    }

    protected boolean canReset() {
        return false;
    }

    protected void reset() {
        ;;
    }

    protected void prepareWidgetWidth(int rowWidth) {
        ;;
    }

    protected int accessoryWidth() {
        return 0;
    }

    /// Every field of the frame editor and its subscreens is as wide as this
    static int widgetWidth(int formWidth) {
        return Mth.clamp((int) (formWidth / 3.5f), Math.min(88, (int) (formWidth * 0.42f)), 130);
    }

    protected final void fitWidget(int width) {
        if (widget instanceof StyledEditBox box) {
            box.setBaseWidth(Math.max(40, width - accessoryWidth()));
        }
        else if (widget != null) {
            widget.setWidth(width);
        }

    }

    private int restingWidgetWidth() {
        return widget instanceof StyledEditBox box ? box.baseWidth() : widget.getWidth();
    }

    final void tickExpand() {
        if (widget instanceof StyledEditBox box) {
            box.updateExpand();
        }

    }

    private float expansion() {
        return widget instanceof StyledEditBox box ? box.expandProgress() : 0f;
    }

    final int extraHeight() {
        return Math.round(22 * expansion());
    }

    final int fullHeight() {
        return height + extraHeight();
    }

    final int overflowBelow(int viewportBottom) {
        final float open = expansion();
        if (open <= 0f || open >= 1f || !widget.isFocused()) {
            return 0;
        }

        return Math.max(0, currentY + fullHeight() + FORM_PADDING - viewportBottom);
    }

    void hide() {
        currentY = -10000;
        hoverStart = 0;
        hoverAnim = resetAnim = 0f;
        if (widget != null) {
            widget.setY(-1000);
        }

    }

    final void recalcHeight(int rowWidth) {
        if (widget == null) {
            return;
        }

        prepareWidgetWidth(rowWidth);

        final int layoutWidth = Math.max(1, rowWidth);
        final int accessories = accessoryWidth();
        if (cachedWidth == layoutWidth && cachedAccessories == accessories) {
            return;
        }

        cachedWidth = layoutWidth;
        cachedAccessories = accessories;

        final Minecraft minecraft = Minecraft.getInstance();

        final int available = rowWidth - TEXT_INSET - restingWidgetWidth() - accessories - RESET_SIZE - 20;
        final int descriptionWidth = Math.min(available, (int) (rowWidth * 0.5f));

        descriptionLines = !description.isEmpty() && descriptionWidth >= 60 ? minecraft.font.split(Component.literal(description), descriptionWidth) : List.of();

        final int contentHeight = minecraft.font.lineHeight + (descriptionLines.isEmpty() ? 0 : 2 + descriptionLines.size() * minecraft.font.lineHeight);
        height = Math.max(MINIMUM_HEIGHT, Math.max(contentHeight + 14, widget.getHeight() + 12));
    }

    void render(GuiGraphics graphics, float top, int left, int width, int mouseX, int mouseY, boolean hovered, float entrance, float partialTick) {
        if (widget == null) {
            return;
        }

        recalcHeight(width);

        final int baseTop = Mth.floor(top);
        currentY = baseTop;
        if (!hovered) {
            hoverStart = 0;
        }

        hoverAnim = approach(hoverAnim, hovered ? 1f : 0f, hovered ? 18f : 8f);
        modifiedAnim = approach(modifiedAnim, isModified() ? 1f : 0f, 10f);
        resetAnim = approach(resetAnim, hovered && canReset() ? 1f : 0f, hovered ? 16f : 10f);
        final float hover = smooth(hoverAnim);
        final float open = expansion();

        prepareWidgetWidth(width);

        final int labelX = left + TEXT_INSET;
        final int right = left + width - 8;
        final int restingX = right - restingWidgetWidth();
        final int restingY = baseTop + (height - widget.getHeight()) / 2;
        final int widgetX = Math.round(Mth.lerp(open, restingX, labelX - StyledEditBox.TEXT_PADDING));
        widget.setX(widgetX);
        widget.setY(Math.round(Mth.lerp(open, restingY, baseTop + height - 3)));
        if (widget instanceof StyledEditBox) {
            widget.setWidth(right - widgetX);
        }

        if (entrance <= 0f) {
            return;
        }

        final float fade = pushFade(graphics, entrance);

        graphics.pose().pushPose();

        graphics.pose().translate(0f, (top - baseTop) + (1f - entrance) * 6f, 0f);

        final float lit = Math.max(hover, open);
        rounded(graphics, left, baseTop, left + width, baseTop + fullHeight(), opaque(mixRgb(mixRgb(ROW, ROW_HOVER, lit), accent, 0.2f * flash())), 2);

        final int leftmost = renderAccessories(graphics, mouseX, mouseY, Math.round(Mth.lerp(open, restingX, right + 4)), restingY);

        final Font font = Minecraft.getInstance().font;
        final int contentHeight = font.lineHeight + (descriptionLines.isEmpty() ? 0 : 2 + descriptionLines.size() * font.lineHeight);
        final int contentTop = baseTop + (height - contentHeight) / 2 + 1;
        final ConfigIconButton.Icon restart = ConfigIconButton.Icon.RESTART;

        // TODO: tweak, overriden default values might have a diff color
        final int labelColor = mixRgb(mixRgb(TEXT_LABEL, 0xFFFFFF, hover), accent, modifiedAnim);
        final int labelWidth = leftmost - 6 - labelX - (requiresRestart() ? restart.width + 5 : 0) - Math.round(smooth(resetAnim) * (RESET_SIZE + 4));
        final String text = ellipsize(font, label.getString(), labelWidth);
        labelCut = !text.equals(label.getString());
        graphics.drawString(font, text, labelX, contentTop, opaque(labelColor), false);
        if (requiresRestart()) {
            ConfigIconButton.drawIcon(graphics, restart, labelX + font.width(text) + 5, contentTop - 1, opaque(WARNING));
        }

        int descriptionY = contentTop + font.lineHeight + 2;
        for (final FormattedCharSequence line : descriptionLines) {
            graphics.drawString(font, line, labelX, descriptionY, opaque(mixRgb(0x66666D, 0x7E7E86, hover)), false);
            descriptionY += font.lineHeight;
        }

        renderReset(graphics, mouseX, mouseY, leftmost - 4 - RESET_SIZE);

        widget.render(graphics, mouseX, mouseY, partialTick);

        graphics.pose().popPose();

        popFade(graphics, fade);
    }

    final List<ConfigTooltipRenderer.Line> hiddenTexts() {
        final List<ConfigTooltipRenderer.Line> lines = new ArrayList<>();
        if (labelCut) {
            lines.add(ConfigTooltipRenderer.Line.of(label));
        }

        if (!description.isEmpty() && descriptionLines.isEmpty()) {
            lines.add(ConfigTooltipRenderer.Line.of(Component.literal(description), TEXT_SOFT));
        }

        return lines;
    }

    private float flash() {
        final long elapsed = Util.getMillis() - flashAt;
        if (flashAt == 0L || elapsed < 0L || elapsed >= 700L) {
            return 0f;
        }

        final float remaining = 1f - elapsed / 700f;
        return remaining * remaining;
    }

    protected int renderAccessories(GuiGraphics graphics, int mouseX, int mouseY, int widgetX, int widgetY) {
        return widgetX;
    }

    private void renderReset(GuiGraphics graphics, int mouseX, int mouseY, int x) {
        if (resetAnim < 0.02f) {
            return;
        }

        final float shown = smooth(resetAnim);
        resetX = x + Math.round((1f - shown) * 6f);
        resetY = currentY + (height - RESET_SIZE) / 2;
        resetHoverAnim = approach(resetHoverAnim, overReset(mouseX, mouseY) ? 1f : 0f, 18f);

        final float fade = pushFade(graphics, shown);
        ConfigIconButton.drawFace(graphics, ConfigIconButton.Icon.RELOAD, resetX, resetY, RESET_SIZE, RESET_SIZE, resetHoverAnim, 0xFF);
        popFade(graphics, fade);
    }

    private boolean overReset(double mouseX, double mouseY) {
        return mouseX >= resetX && mouseX < resetX + RESET_SIZE && mouseY >= resetY && mouseY < resetY + RESET_SIZE;
    }

    final boolean clickedReset(double mouseX, double mouseY, int button) {
        if (button != 0 || resetAnim < 0.5f || !overReset(mouseX, mouseY)) {
            return false;
        }

        flashAt = Util.getMillis();
        reset();
        playClickSound();

        return true;
    }

    void setFocused(boolean focused) {
        if (widget != null) {
            widget.setFocused(focused);
            if (widget instanceof EditBox editBox) {
                editBox.setFocused(focused);
            }

        }

    }

    boolean mouseClicked(double mouseX, double mouseY, int button) {
        return widget != null && widget.mouseClicked(mouseX, mouseY, button);
    }

    boolean mouseReleased(double mouseX, double mouseY, int button) {
        return widget != null && widget.mouseReleased(mouseX, mouseY, button);
    }

    boolean mouseDragged(double mouseX, double mouseY, int button, double deltaX, double deltaY) {
        return widget != null && widget.mouseDragged(mouseX, mouseY, button, deltaX, deltaY);
    }

    boolean keyPressed(int key, int scanCode, int modifiers) {
        return widget != null && widget.keyPressed(key, scanCode, modifiers);
    }

    boolean charTyped(char character, int modifiers) {
        return widget != null && widget.charTyped(character, modifiers);
    }

}