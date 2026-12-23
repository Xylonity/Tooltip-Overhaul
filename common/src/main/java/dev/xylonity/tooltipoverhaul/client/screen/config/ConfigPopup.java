package dev.xylonity.tooltipoverhaul.client.screen.config;

import com.mojang.blaze3d.platform.Window;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.util.Mth;
import org.lwjgl.glfw.GLFW;

import static dev.xylonity.tooltipoverhaul.client.screen.config.ConfigMotion.approach;
import static dev.xylonity.tooltipoverhaul.client.screen.config.ConfigScreenStyle.*;

/**
 * Popup, copy
 * https://github.com/Xylonity/Knight-Lib/blob/1.20.1/common/src/main/java/dev/xylonity/knightlib/client/screen/config/ConfigPopup.java
 */
abstract class ConfigPopup implements ConfigModal {

    protected static final int PADDING = 3;

    private static final int GAP = 3;
    private static final int SCREEN_MARGIN = 8;

    protected final int accent;
    protected final Font font = Minecraft.getInstance().font;
    protected final long openedAt = Util.getMillis();

    private final Anchor anchor;
    private final int screenWidth;
    private final int screenHeight;

    protected int x;
    protected int width;

    private boolean above;
    private float height;
    private float progress;
    private boolean closed;

    protected ConfigPopup(Anchor anchor, int accent) {
        this.anchor = anchor;
        this.accent = accent;
        final Window window = Minecraft.getInstance().getWindow();
        this.screenWidth = window.getGuiScaledWidth();
        this.screenHeight = window.getGuiScaledHeight();
    }

    protected abstract int desiredWidth();

    protected abstract int desiredHeight();

    protected abstract void renderContent(GuiGraphics graphics, int mouseX, int mouseY, int top, int bottom);

    protected abstract void contentClicked(double mouseX, double mouseY, int button);

    protected void contentKeyPressed(int key, int scanCode, int modifiers) {
        ;;
    }

    @Override
    public void opened() {
        width = Mth.clamp(Math.max(desiredWidth(), anchor.width()), 60, screenWidth - SCREEN_MARGIN * 2);
        x = Mth.clamp(anchor.x() + anchor.width() - width, SCREEN_MARGIN, screenWidth - SCREEN_MARGIN - width);

        final int wanted = desiredHeight();
        above = roomBelow() < wanted && roomAbove() > roomBelow();
        height = Math.min(wanted, maximumHeight());
    }

    private int roomAbove() {
        return anchor.y() - GAP - SCREEN_MARGIN;
    }

    private int roomBelow() {
        return screenHeight - anchor.y() - anchor.height() - GAP - SCREEN_MARGIN;
    }

    private int maximumHeight() {
        return Math.max(30, above ? roomAbove() : roomBelow());
    }

    protected final int top() {
        return above ? anchor.y() - GAP - Math.round(height) : anchor.y() + anchor.height() + GAP;
    }

    protected final int bottom() {
        return top() + Math.round(height);
    }

    protected final boolean isInside(double mouseX, double mouseY) {
        return mouseX >= x && mouseX < x + width && mouseY >= top() && mouseY < bottom();
    }

    protected final void close() {
        closed = true;
    }

    @Override
    public final boolean closed() {
        return closed;
    }

    @Override
    public int backdrop() {
        return 0x48000000;
    }

    @Override
    public final float rise() {
        return 0f;
    }

    @Override
    public final void setProgress(float progress) {
        this.progress = progress;
    }

    @Override
    public final void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        height = approach(height, Math.min(desiredHeight(), maximumHeight()), 18f);

        final int top = top();
        final int bottom = bottom();

        final int shown = Math.max(6, Math.round((bottom - top) * (0.4f + 0.6f * progress)));
        final int frameTop = above ? bottom - shown : top;
        final int frameBottom = above ? bottom : top + shown;

        frame(graphics, x, frameTop, x + width, frameBottom, opaque(SURFACE), opaque(FIELD_BORDER), 2);
        ConfigMotion.enableScissor(graphics, x + 1, frameTop + 1, x + width - 1, frameBottom - 1);
        renderContent(graphics, mouseX, mouseY, top, bottom);
        graphics.disableScissor();

        renderOverlay(graphics, mouseX, mouseY, screenWidth, screenHeight);
    }

    protected void renderOverlay(GuiGraphics graphics, int mouseX, int mouseY, int screenWidth, int screenHeight) {
        ;;
    }

    @Override
    public final boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (isInside(mouseX, mouseY)) {
            contentClicked(mouseX, mouseY, button);
        }
        else {
            close();
        }

        return true;
    }

    @Override
    public final boolean keyPressed(int key, int scanCode, int modifiers) {
        if (key == GLFW.GLFW_KEY_ESCAPE) {
            close();
        }
        else {
            contentKeyPressed(key, scanCode, modifiers);
        }

        return true;
    }

    record Anchor(
            int x,
            int y,
            int width,
            int height
    ) {

        static Anchor of(AbstractWidget widget) {
            return new Anchor(widget.getX(), widget.getY(), widget.getWidth(), widget.getHeight());
        }

    }

}