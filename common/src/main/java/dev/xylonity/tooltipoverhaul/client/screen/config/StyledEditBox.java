package dev.xylonity.tooltipoverhaul.client.screen.config;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;

import java.util.function.Predicate;

import static dev.xylonity.tooltipoverhaul.client.screen.config.ConfigMotion.approach;
import static dev.xylonity.tooltipoverhaul.client.screen.config.ConfigMotion.smooth;
import static dev.xylonity.tooltipoverhaul.client.screen.config.ConfigScreenStyle.*;
import static dev.xylonity.tooltipoverhaul.client.util.ColorUtils.mixRgb;

public class StyledEditBox extends EditBox {

    static final int TEXT_PADDING = 5;

    private float focusAnimation;
    private float hoverAnimation;
    private float expandAnimation;
    private boolean expandable = true;
    private int baseWidth;
    private final int accent;
    private Predicate<String> validator = raw -> true;

    StyledEditBox(Font font, int x, int y, int width, int height, Component message, int accent) {
        super(font, x, y, width, height, message);
        this.baseWidth = width;
        this.accent = accent;
        setBordered(false);
        setTextColor(0xFFD6D6DA);
        setTextColorUneditable(0xFF66666C);
        setMaxLength(512);
    }

    void setValidator(Predicate<String> validator) {
        this.validator = validator;
    }

    ///Without it a field with nothing inside looks like a hole in its row
    void showEmptyHint() {
        setHint(Component.translatable("tooltipoverhaul.config.empty_value").withStyle(style -> style.withColor(TEXT_FAINT)));
    }

    void setBaseWidth(int width) {
        baseWidth = Math.max(1, width);
    }

    int baseWidth() {
        return baseWidth;
    }

    ///Whether the field opens across its whole row while it's being edited
    void setExpandable(boolean expandable) {
        this.expandable = expandable;
    }

    @Override
    public void setValue(String text) {
        super.setValue(text);
        if (!isFocused()) {
            setCursorPosition(0);
            setHighlightPos(0);
        }

    }

    void updateExpand() {
        expandAnimation = approach(expandAnimation, expandable && isFocused() ? 1f : 0f, 14f);
    }

    float expandProgress() {
        return smooth(expandAnimation);
    }

    @Override
    public int getInnerWidth() {
        return width - 12;
    }

    protected int fieldBackgroundColor() {
        return mixRgb(INPUT, INPUT_HOVER, hoverAnimation);
    }

    protected void renderFieldText(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.renderWidget(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        final int x0 = getX();
        final int y0 = getY();
        final int x1 = x0 + getWidth();
        final int y1 = y0 + getHeight();
        final boolean hovered = isMouseOver(mouseX, mouseY);
        hoverAnimation = approach(hoverAnimation, hovered ? 1f : 0f, hovered ? 16f : 8f);
        focusAnimation = approach(focusAnimation, isFocused() ? 1f : 0f, 14f);

        final boolean valid = validator.test(getValue());
        final int border = valid ? mixRgb(mixRgb(INPUT_BORDER, FIELD_BORDER_HOVER, hoverAnimation), accent, focusAnimation) : ERROR;
        frame(graphics, x0, y0, x1, y1, opaque(valid ? fieldBackgroundColor() : 0x231314), opaque(border), 1);

        final int offsetY = (height - Minecraft.getInstance().font.lineHeight) / 2 + 1;
        final int paddingX = TEXT_PADDING;

        ConfigMotion.enableScissor(graphics, x0 + 1, y0 + 1, x1 - 1, y1 - 1);
        graphics.pose().pushPose();

        graphics.pose().translate(paddingX, offsetY, 0);

        renderFieldText(graphics, mouseX - paddingX, mouseY - offsetY, partialTick);

        graphics.pose().popPose();
        graphics.disableScissor();
    }

}
