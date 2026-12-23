package dev.xylonity.tooltipoverhaul.client.screen.config;

import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;

import static dev.xylonity.tooltipoverhaul.client.screen.config.ConfigMotion.*;

/**
 * Owns the single modal layer of a screen and centralizes all modal input routing
 */
final class ConfigModalHost {

    private ConfigModal modal;
    private long openedAt;

    // Still fading out no longer takes any input
    private ConfigModal closing;
    private long closedAt;

    void open(ConfigModal modal) {
        fadeOut();
        this.modal = modal;
        openedAt = Util.getMillis();
        modal.opened();
    }

    void clear() {
        fadeOut();
        dropClosing();
    }

    private void fadeOut() {
        if (modal == null) {
            return;
        }

        dropClosing();
        closing = modal;
        closedAt = Util.getMillis();
        modal = null;
    }

    private void dropClosing() {
        if (closing != null) {
            closing.removed();
            closing = null;
        }

    }

    boolean isOpen() {
        return modal != null;
    }

    boolean isShowing(ConfigModal modal) {
        return modal != null && this.modal == modal;
    }

    void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        final long now = Util.getMillis();
        final boolean replacing = modal != null && closing != null;
        if (closing != null) {
            final float progress = 1f - ease((now - closedAt) / 130f);
            if (progress > 0f) {
                renderFaded(closing, graphics, -10000, -10000, partialTick, progress);
            }
            else {
                dropClosing();
            }

        }

        if (modal != null) {
            graphics.pose().pushPose();
            graphics.pose().translate(0f, 0f, replacing ? 700 : 0f);
            renderFaded(modal, graphics, mouseX, mouseY, partialTick, ease((now - openedAt) / 220f));
            graphics.pose().popPose();
            closeFinished();
        }

    }

    private static void renderFaded(ConfigModal modal, GuiGraphics graphics, int mouseX, int mouseY, float partialTick, float progress) {
        final float fade = pushFade(graphics, progress);
        if (modal.backdrop() != 0) {
            graphics.fill(0, 0, graphics.guiWidth(), graphics.guiHeight(), modal.backdrop());
        }

        graphics.pose().pushPose();

        graphics.pose().translate(0f, (1f - progress) * modal.rise(), 0f);
        modal.setProgress(progress);
        modal.render(graphics, mouseX, mouseY, partialTick);

        graphics.pose().popPose();

        popFade(graphics, fade);
    }

    void tick() {
        if (modal != null) {
            modal.tick();
            closeFinished();
        }

    }

    boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (modal == null) {
            return false;
        }

        modal.mouseClicked(mouseX, mouseY, button);
        closeFinished();

        return true;
    }

    boolean mouseDragged(double mouseX, double mouseY, int button, double deltaX, double deltaY) {
        if (modal == null) {
            return false;
        }

        modal.mouseDragged(mouseX, mouseY, button, deltaX, deltaY);
        closeFinished();

        return true;
    }

    boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (modal == null) {
            return false;
        }

        modal.mouseReleased(mouseX, mouseY, button);
        closeFinished();

        return true;
    }

    boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        if (modal == null) {
            return false;
        }

        modal.mouseScrolled(mouseX, mouseY, delta);
        closeFinished();

        return true;
    }

    boolean keyPressed(int key, int scanCode, int modifiers) {
        if (modal == null) {
            return false;
        }

        modal.keyPressed(key, scanCode, modifiers);
        closeFinished();

        return true;
    }

    boolean charTyped(char character, int modifiers) {
        if (modal == null) {
            return false;
        }

        modal.charTyped(character, modifiers);
        closeFinished();

        return true;
    }

    private void closeFinished() {
        if (modal != null && modal.closed()) {
            fadeOut();
        }

    }

}