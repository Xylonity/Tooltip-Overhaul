package dev.xylonity.tooltipoverhaul.client.screen.config;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;

import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

import static dev.xylonity.tooltipoverhaul.client.screen.config.ConfigMotion.approach;
import static dev.xylonity.tooltipoverhaul.client.screen.config.ConfigMotion.smooth;
import static dev.xylonity.tooltipoverhaul.client.screen.config.ConfigScreenStyle.*;
import static dev.xylonity.tooltipoverhaul.client.util.ColorUtils.mixRgb;

final class OrderStepper extends AbstractWidget {

    private final IntSupplier index;
    private final IntSupplier count;
    private final IntConsumer onMove;
    private final Tooltip earlier;
    private final Tooltip later;

    private float leftAnimation;
    private float rightAnimation;

    OrderStepper(IntSupplier index, IntSupplier count, Component earlier, Component later, IntConsumer onMove) {
        super(0, 0, 0, 16, Component.empty());
        this.index = index;
        this.count = count;
        this.earlier = Tooltip.create(earlier);
        this.later = Tooltip.create(later);
        this.onMove = onMove;
        refresh();
    }

    void refresh() {
        final int total = count.getAsInt();
        visible = index.getAsInt() >= 0 && total > 1;
        setWidth(Minecraft.getInstance().font.width(total + " / " + total) + 28);
    }

    private int directionAt(double mouseX) {
        return mouseX < getX() + width / 2.0 ? -1 : 1;
    }

    private boolean canMove(int direction) {
        final int target = index.getAsInt() + direction;
        return target >= 0 && target < count.getAsInt();
    }

    @Override
    protected boolean clicked(double mouseX, double mouseY) {
        return super.clicked(mouseX, mouseY) && canMove(directionAt(mouseX));
    }

    @Override
    public void onClick(double mouseX, double mouseY) {
        onMove.accept(directionAt(mouseX));
    }

    @Override
    protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        final int hovered = isHovered() ? directionAt(mouseX) : 0;
        setTooltip(hovered < 0 ? earlier : later);

        leftAnimation = approach(leftAnimation, hovered < 0 && canMove(-1) ? 1f : 0f, 16f);
        rightAnimation = approach(rightAnimation, hovered > 0 && canMove(1) ? 1f : 0f, 16f);

        final int x0 = getX();
        final int y0 = getY();
        final int x1 = x0 + width;
        final float lit = smooth(Math.max(leftAnimation, rightAnimation));
        frame(graphics, x0, y0, x1, y0 + height, opaque(mixRgb(FIELD, FIELD_HOVER, lit)), opaque(mixRgb(FIELD_BORDER, FIELD_BORDER_HOVER, lit)), 1);

        final int chevronY = y0 + (height - PixelIcon.CHEVRON_LEFT.height) / 2;
        PixelIcon.CHEVRON_LEFT.draw(graphics, x0 + 5 - Math.round(leftAnimation), chevronY, chevronColor(-1, leftAnimation));
        PixelIcon.CHEVRON_RIGHT.draw(graphics, x1 - 5 - PixelIcon.CHEVRON_RIGHT.width + Math.round(rightAnimation), chevronY, chevronColor(1, rightAnimation));

        final Font font = Minecraft.getInstance().font;
        final String text = index.getAsInt() + 1 + " / " + count.getAsInt();
        graphics.drawString(font, text, x0 + (width - font.width(text) + 1) / 2, y0 + (height - font.lineHeight) / 2 + 1, opaque(TEXT_LABEL), false);
    }

    private int chevronColor(int direction, float lit) {
        return opaque(canMove(direction) ? mixRgb(TEXT_DIM, 0xFFFFFF, lit) : FIELD_BORDER_HOVER);
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
        ;;
    }

}