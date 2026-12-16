package dev.xylonity.tooltipoverhaul.client.screen.config;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.CommonComponents;

final class GlobalPreviewModal implements ConfigModal {
    private final FramePreviewPanel preview;
    private final FlatButton closeButton;
    private final int width;
    private final int height;
    private boolean closed;

    GlobalPreviewModal(int width, int height, int accent) {
        this.width = width;
        this.height = height;
        this.preview = new FramePreviewPanel(accent);
        this.preview.refreshGlobal();
        int margin = Math.min(20, Math.min(width, height) / 10);
        this.preview.setBounds(margin, margin, width - margin * 2, Math.max(1, height - margin * 2 - 26));
        this.closeButton = new FlatButton((width - 90) / 2, height - margin - 18, 90, 18, CommonComponents.GUI_BACK, button -> this.close(), accent, true);
    }

    private void close() {
        this.closed = true;
        this.preview.close();
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        graphics.fill(0, 0, this.width, this.height, -620428025);
        this.preview.render(graphics, Minecraft.getInstance().font, this.width, this.height, mouseX, mouseY, "");
        this.closeButton.extractRenderState(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mouseX = event.x();
        double mouseY = event.y();
        int button = event.button();
        return this.closeButton.mouseClicked(event, doubleClick) || this.preview.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double deltaX, double deltaY) {
        double mouseX = event.x();
        double mouseY = event.y();
        int button = event.button();
        return this.preview.mouseDragged(deltaX, deltaY);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        double mouseX = event.x();
        double mouseY = event.y();
        int button = event.button();
        this.preview.mouseReleased();
        return true;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        return this.preview.mouseScrolled(mouseX, mouseY, delta);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int key = event.key();
        int scanCode = event.keycode();
        int modifiers = event.modifiers();
        if (key == InputConstants.KEY_ESCAPE || key == InputConstants.KEY_RETURN) {
            this.close();
        }

        return true;
    }

    @Override
    public boolean closed() {
        return this.closed;
    }
}
