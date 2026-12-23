package dev.xylonity.tooltipoverhaul.client.screen.config;

import net.minecraft.client.gui.GuiGraphics;

/**
 * Input and render contract for modal overlays used by configuration screens
 */
interface ConfigModal {

    void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick);

    boolean mouseClicked(double mouseX, double mouseY, int button);

    default boolean mouseDragged(double mouseX, double mouseY, int button, double deltaX, double deltaY) {
        return true;
    }

    default boolean mouseReleased(double mouseX, double mouseY, int button) {
        return true;
    }

    default boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        return true;
    }

    default boolean keyPressed(int key, int scanCode, int modifiers) {
        return true;
    }

    default boolean charTyped(char character, int modifiers) {
        return true;
    }

    default void tick() {
        ;;
    }

    ///Called right after it takes the screen
    default void opened() {
        ;;
    }

    default void setProgress(float progress) {
        ;;
    }

    ///Pixels it climbs while it comes in
    default float rise() {
        return 6f;
    }

    ///Color the host covers the rest of the screen with
    default int backdrop() {
        return 0;
    }

    ///Called once it's gone from the screen
    default void removed() {
        ;;
    }

    boolean closed();
}