package dev.xylonity.tooltipoverhaul.client.screen.config;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;

final class ConfigModalHost {
    private ConfigModal modal;

    void open(ConfigModal modal) {
        this.modal = modal;
    }

    void clear() {
        this.modal = null;
    }

    boolean isOpen() {
        return this.modal != null;
    }

    void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        if (this.modal != null) {
            this.modal.extractRenderState(graphics, mouseX, mouseY, partialTick);
            this.closeFinished();
        }
    }

    void tick() {
        if (this.modal != null) {
            this.modal.tick();
            this.closeFinished();
        }
    }

    boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mouseX = event.x();
        double mouseY = event.y();
        int button = event.button();
        if (this.modal == null) {
            return false;
        } else {
            this.modal.mouseClicked(event, doubleClick);
            this.closeFinished();
            return true;
        }
    }

    boolean mouseDragged(MouseButtonEvent event, double deltaX, double deltaY) {
        double mouseX = event.x();
        double mouseY = event.y();
        int button = event.button();
        if (this.modal == null) {
            return false;
        } else {
            this.modal.mouseDragged(event, deltaX, deltaY);
            this.closeFinished();
            return true;
        }
    }

    boolean mouseReleased(MouseButtonEvent event) {
        double mouseX = event.x();
        double mouseY = event.y();
        int button = event.button();
        if (this.modal == null) {
            return false;
        } else {
            this.modal.mouseReleased(event);
            this.closeFinished();
            return true;
        }
    }

    boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        if (this.modal == null) {
            return false;
        } else {
            this.modal.mouseScrolled(mouseX, mouseY, delta);
            this.closeFinished();
            return true;
        }
    }

    boolean keyPressed(KeyEvent event) {
        int key = event.key();
        int scanCode = event.scancode();
        int modifiers = event.modifiers();
        if (this.modal == null) {
            return false;
        } else {
            this.modal.keyPressed(event);
            this.closeFinished();
            return true;
        }
    }

    boolean charTyped(CharacterEvent event) {
        char character = (char)event.codepoint();
        int modifiers = 0;
        if (this.modal == null) {
            return false;
        } else {
            this.modal.charTyped(event);
            this.closeFinished();
            return true;
        }
    }

    private void closeFinished() {
        if (this.modal != null && this.modal.closed()) {
            this.modal = null;
        }
    }
}
