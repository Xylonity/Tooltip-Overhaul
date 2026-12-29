package dev.xylonity.tooltipoverhaul.client.screen.config;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import org.lwjgl.glfw.GLFW;

import java.util.List;

import static dev.xylonity.tooltipoverhaul.client.screen.config.ConfigScreenStyle.*;

///Asks before anything that throws work away
final class ConfirmModal implements ConfigModal {

    private static final int INSET = 12;
    private static final int BUTTON_GAP = 6;

    private final Font font = Minecraft.getInstance().font;
    private final Component title;
    private final List<FormattedCharSequence> message;
    private final Runnable action;
    private final FlatButton confirm;
    private final FlatButton cancel;

    private final int x;
    private final int y;
    private final int width;
    private final int height;

    private boolean closed;

    ConfirmModal(int screenWidth, int screenHeight, int accent, Component title, Component message, Component confirmLabel, Runnable action) {
        this.title = title;
        this.action = action;
        this.width = Math.min(260, screenWidth - MARGIN * 2);
        this.message = font.split(message, width - INSET * 2);
        this.height = INSET + font.lineHeight + 7 + this.message.size() * (font.lineHeight + 1) + 12 + 18 + INSET;
        this.x = (screenWidth - width) / 2;
        this.y = Math.max(0, (screenHeight - height) / 2);

        final int buttonWidth = Math.min(90, (width - INSET * 2 - BUTTON_GAP) / 2);
        final int buttonY = y + height - INSET - 18;
        final int cancelX = x + width - INSET - buttonWidth;
        this.confirm = new FlatButton(cancelX - BUTTON_GAP - buttonWidth, buttonY, buttonWidth, 18, confirmLabel, button -> accept(), accent, true).withEntranceAt(0L);
        this.cancel = new FlatButton(cancelX, buttonY, buttonWidth, 18, CommonComponents.GUI_CANCEL, button -> closed = true, accent).withEntranceAt(0L);
    }

    private void accept() {
        closed = true;
        action.run();
    }

    @Override
    public int backdrop() {
        return 0x90000000;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        frame(graphics, x, y, x + width, y + height, opaque(SURFACE), opaque(FIELD_BORDER), 2);

        graphics.drawString(font, ellipsize(font, title.getString(), width - INSET * 2), x + INSET, y + INSET, opaque(TEXT), false);

        int lineY = y + INSET + font.lineHeight + 7;
        for (final FormattedCharSequence line : message) {
            graphics.drawString(font, line, x + INSET, lineY, opaque(TEXT_SOFT), false);
            lineY += font.lineHeight + 1;
        }

        confirm.render(graphics, mouseX, mouseY, partialTick);
        cancel.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        return confirm.mouseClicked(mouseX, mouseY, button) || cancel.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean keyPressed(int key, int scanCode, int modifiers) {
        if (key == GLFW.GLFW_KEY_ESCAPE) {
            closed = true;
        }
        else if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
            accept();
        }

        return true;
    }

    @Override
    public boolean closed() {
        return closed;
    }

}
