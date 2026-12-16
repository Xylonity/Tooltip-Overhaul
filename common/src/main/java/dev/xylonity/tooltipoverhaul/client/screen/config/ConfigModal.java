package dev.xylonity.tooltipoverhaul.client.screen.config;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;

/**
 * Input and render contract for modal overlays used by configuration screens
 */
interface ConfigModal {

    void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick);

    boolean mouseClicked(MouseButtonEvent event, boolean doubleClick);

    default boolean mouseDragged(MouseButtonEvent event, double deltaX, double deltaY) {
        return true;
    }

    default boolean mouseReleased(MouseButtonEvent event) {
        return true;
    }

    default boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        return true;
    }

    default boolean keyPressed(KeyEvent event) {
        return true;
    }

    default boolean charTyped(CharacterEvent event) {
        return true;
    }

    default void tick() {
        ;;
    }

    boolean closed();
}
