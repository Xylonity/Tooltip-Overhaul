package dev.xylonity.tooltipoverhaul.client.screen.config;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;

import static dev.xylonity.tooltipoverhaul.client.screen.config.ConfigMotion.approach;
import static dev.xylonity.tooltipoverhaul.client.screen.config.ConfigScreenStyle.*;
import static dev.xylonity.tooltipoverhaul.client.util.ColorUtils.mixRgb;

/**
 * Search box field
 */
final class SearchBox extends EditBox {

    static final int TEXT_PADDING = 18;

    private static final int CLEAR_ZONE = 14;

    private float focusAnimation;
    private float hoverAnimation;
    private float clearHoverAnimation;
    private final int accent;

    SearchBox(Font font, int x, int y, int width, int height, int accent) {
        super(font, x, y, width, height, Component.literal("Search"));
        this.accent = accent;
        setBordered(false);
        setTextColor(0xFFDADADF);
        setTextColorUneditable(0xFF55555B);
        setMaxLength(128);
        setHint(Component.translatable("tooltipoverhaul.config.search").withStyle(style -> style.withColor(TEXT_MUTED)));
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && overClear(mouseX, mouseY)) {
            setValue("");
            playClickSound();
            return true;
        }

        return super.mouseClicked(mouseX, mouseY, button);
    }

    private boolean overClear(double mouseX, double mouseY) {
        return !getValue().isEmpty() && isMouseOver(mouseX, mouseY) && mouseX >= getX() + getWidth() - CLEAR_ZONE;
    }

    /**
     * The text ends before the clear icon
     */
    @Override
    public int getInnerWidth() {
        return width - TEXT_PADDING - CLEAR_ZONE;
    }

    @Override
    public void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        final int x0 = getX();
        final int y0 = getY();
        final int x1 = x0 + getWidth();
        final int height = getHeight();
        final boolean hovered = isMouseOver(mouseX, mouseY);
        hoverAnimation = approach(hoverAnimation, hovered ? 1f : 0f, hovered ? 16f : 8f);
        focusAnimation = approach(focusAnimation, isFocused() ? 1f : 0f, 14f);

        final int border = mixRgb(mixRgb(INPUT_BORDER, FIELD_BORDER_HOVER, hoverAnimation), accent, focusAnimation);
        frame(graphics, x0, y0, x1, y0 + height, opaque(mixRgb(INPUT, INPUT_HOVER, Math.max(hoverAnimation, focusAnimation))), opaque(border), 1);

        final ConfigIconButton.Icon icon = ConfigIconButton.Icon.SEARCH;
        ConfigIconButton.drawIcon(graphics, icon, x0 + 5, y0 + (height - icon.height) / 2, opaque(mixRgb(0x55555C, 0xBDBDC4, Math.max(focusAnimation, hoverAnimation * 0.4f))));

        if (!getValue().isEmpty()) {
            clearHoverAnimation = approach(clearHoverAnimation, overClear(mouseX, mouseY) ? 1f : 0f, 18f);
            PixelIcon.CLEAR.draw(graphics, x1 - 10, y0 + (height - PixelIcon.CLEAR.height) / 2, opaque(mixRgb(0x6A6A72, 0xFFFFFF, clearHoverAnimation)));
        }

        final int offsetY = (height - Minecraft.getInstance().font.lineHeight) / 2 + 1;

        graphics.pose().pushPose();

        graphics.pose().translate(TEXT_PADDING, offsetY, 0);
        super.renderWidget(graphics, mouseX - TEXT_PADDING, mouseY - offsetY, partialTick);

        graphics.pose().popPose();
    }

}
