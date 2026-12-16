package dev.xylonity.tooltipoverhaul.client.screen.config;

import dev.xylonity.tooltipoverhaul.client.util.AnimationUtils;
import dev.xylonity.tooltipoverhaul.client.util.ColorUtils;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import org.jetbrains.annotations.Nullable;

class ConfigFormEntry {
    static final int ROW_GAP = 4;
    Component label;
    String description;
    @Nullable
    AbstractWidget widget;
    String stableKey;
    int accent;
    float hoverAnim;
    long hoverStart;
    int height;
    int currentY;
    private int minimumHeight;
    private List<FormattedCharSequence> descriptionLines = List.of();
    private int cachedWidth = -1;

    ConfigFormEntry() {
        this(Component.empty(), "", null, "", 0, 0);
    }

    ConfigFormEntry(Component label, String description, @Nullable AbstractWidget widget, String stableKey, int accent, int minimumHeight) {
        this.label = label;
        this.description = description;
        this.widget = widget;
        this.stableKey = stableKey;
        this.accent = accent;
        this.minimumHeight = minimumHeight;
        this.height = minimumHeight;
    }

    final void initialize(Component label, String description, @Nullable AbstractWidget widget, String stableKey, int accent, int minimumHeight) {
        this.label = label;
        this.description = description;
        this.widget = widget;
        this.stableKey = stableKey;
        this.accent = accent;
        this.minimumHeight = minimumHeight;
        this.height = minimumHeight;
        this.cachedWidth = -1;
        this.descriptionLines = List.of();
    }

    boolean isModified() {
        return false;
    }

    boolean requiresRestart() {
        return false;
    }

    protected void prepareWidgetWidth(int rowWidth) {
    }

    protected int expandedWidgetWidth(int rowWidth) {
        return rowWidth - 40;
    }

    protected int descriptionSpacing() {
        return 54;
    }

    final void recalcHeight(int rowWidth) {
        if (this.widget == null) {
            this.height = this.minimumHeight;
            this.descriptionLines = List.of();
        } else {
            this.prepareWidgetWidth(rowWidth);
            int layoutWidth = Math.max(1, rowWidth);
            if (this.cachedWidth != layoutWidth) {
                this.cachedWidth = layoutWidth;
                Minecraft minecraft = Minecraft.getInstance();
                int available = rowWidth - this.widget.getWidth() - this.descriptionSpacing();
                int descriptionWidth = Math.min(available, (int)(rowWidth * 0.5F));
                this.descriptionLines = !this.description.isEmpty() && descriptionWidth > 30
                    ? minecraft.font.split(Component.literal(this.description), descriptionWidth)
                    : List.of();
                int contentHeight = 9 + (this.descriptionLines.isEmpty() ? 0 : 2 + this.descriptionLines.size() * 9);
                this.height = Math.max(this.minimumHeight, Math.max(contentHeight + 12, this.widget.getHeight() + 12));
            }
        }
    }

    void render(
        GuiGraphicsExtractor graphics, int index, int top, int left, int width, int mouseX, int mouseY, boolean hovered, float entrance, float partialTick
    ) {
        if (this.widget != null) {
            this.recalcHeight(width);
            this.currentY = top;
            if (!hovered) {
                this.hoverStart = 0L;
            }

            float target = hovered ? 1.0F : 0.0F;
            float difference = target - this.hoverAnim;
            this.hoverAnim += difference * 0.12F;
            if (Math.abs(difference) < 0.005F) {
                this.hoverAnim = target;
            }

            float hover = AnimationUtils.smoothstep(0.0F, 1.0F, this.hoverAnim);
            int slide = (int)((1.0F - entrance) * 16.0F);
            left += slide;
            int alpha = (int)(255.0F * entrance);
            int background = alpha << 24 | ColorUtils.mixRgb(1381655, 1776415, hover);
            int border = alpha << 24 | ColorUtils.mixRgb(2500138, ColorUtils.dimAccent(this.accent), hover);
            ConfigScreenStyle.drawCard(graphics, left, top, left + width, top + this.height, background, border);
            ConfigScreenStyle.drawCardHoverFx(graphics, left, top, width, this.height, hover * entrance, this.accent, index * 73 + this.stableKey.hashCode());
            this.prepareWidgetWidth(width);
            float textFade = 1.0F;
            if (this.widget instanceof StyledEditBox box) {
                this.widget.setWidth(Math.max(1, box.layoutWidth(Math.max(1, this.expandedWidgetWidth(width)))));
                textFade = 1.0F - box.expandProgress();
            }

            int textAlpha = (int)(alpha * textFade);
            Minecraft minecraft = Minecraft.getInstance();
            int contentHeight = 9 + (this.descriptionLines.isEmpty() ? 0 : 2 + this.descriptionLines.size() * 9);
            int contentTop = top + (this.height - contentHeight) / 2;
            int labelX = left + 10;
            if (textAlpha >= 16) {
                graphics.text(
                    minecraft.font, this.label, labelX, contentTop, ColorUtils.withAlpha(ColorUtils.mixRgb(12895428, 16777215, hover), textAlpha), false
                );
                int afterLabel = labelX + minecraft.font.width(this.label);
                if (this.requiresRestart()) {
                    graphics.text(minecraft.font, "⟳", afterLabel + 4, contentTop, ColorUtils.withAlpha(16746564, textAlpha), false);
                    afterLabel += 4 + minecraft.font.width("⟳");
                }

                if (this.isModified()) {
                    int[] channels = ColorUtils.rgb(this.accent);
                    graphics.fill(
                        afterLabel + 5, contentTop + 2, afterLabel + 8, contentTop + 5, textAlpha << 24 | channels[0] << 16 | channels[1] << 8 | channels[2]
                    );
                }

                int descriptionY = contentTop + 9 + 2;

                for (FormattedCharSequence line : this.descriptionLines) {
                    graphics.text(
                        minecraft.font, line, labelX, descriptionY, ColorUtils.withAlpha(ColorUtils.mixRgb(6579300, 9211020, hover), textAlpha), false
                    );
                    descriptionY += 9;
                }
            }

            int widgetX = left + width - this.widget.getWidth() - 8;
            int widgetY = top + (this.height - this.widget.getHeight()) / 2;
            this.widget.setX(widgetX);
            this.widget.setY(widgetY);
            this.widget.setAlpha(entrance);
            if (!(entrance <= 0.0F)) {
                this.renderAccessories(graphics, mouseX, mouseY, widgetX, widgetY, alpha, textFade, entrance, hover);
                this.widget.extractRenderState(graphics, mouseX, mouseY, partialTick);
            }
        }
    }

    protected void renderAccessories(
        GuiGraphicsExtractor graphics, int mouseX, int mouseY, int widgetX, int widgetY, int alpha, float textFade, float entrance, float hover
    ) {
    }

    void setFocused(boolean focused) {
        if (this.widget != null) {
            this.widget.setFocused(focused);
            if (this.widget instanceof EditBox editBox) {
                editBox.setFocused(focused);
            }
        }
    }

    boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mouseX = event.x();
        double mouseY = event.y();
        int button = event.button();
        return this.widget != null && this.widget.mouseClicked(event, doubleClick);
    }

    boolean mouseReleased(MouseButtonEvent event) {
        double mouseX = event.x();
        double mouseY = event.y();
        int button = event.button();
        return this.widget != null && this.widget.mouseReleased(event);
    }

    boolean mouseDragged(MouseButtonEvent event, double deltaX, double deltaY) {
        double mouseX = event.x();
        double mouseY = event.y();
        int button = event.button();
        return this.widget != null && this.widget.mouseDragged(event, deltaX, deltaY);
    }

    boolean keyPressed(KeyEvent event) {
        int key = event.key();
        int scanCode = event.scancode();
        int modifiers = event.modifiers();
        return this.widget != null && this.widget.keyPressed(event);
    }

    boolean charTyped(CharacterEvent event) {
        char character = (char)event.codepoint();
        int modifiers = 0;
        return this.widget != null && this.widget.charTyped(event);
    }
}
