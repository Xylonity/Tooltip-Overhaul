package dev.xylonity.tooltipoverhaul.client.screen.config;

import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipPositioner;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import org.jetbrains.annotations.Nullable;
import java.util.ArrayList;
import java.util.List;

import static dev.xylonity.tooltipoverhaul.client.screen.config.ConfigScreenStyle.*;

/**
 * Common screen shared by the complete configuration screen family
 */
abstract class AbstractConfigScreen extends Screen {

    private static final int MODAL_LAYER_Z = 4000;

    protected final Screen parent;
    protected final int accent;

    protected final Minecraft minecraft = Minecraft.getInstance();

    protected final long openedAt = Util.getMillis();

    protected final ConfigModalHost modals = new ConfigModalHost();

    private @Nullable List<FormattedCharSequence> widgetTooltip;
    private ClientTooltipPositioner widgetTooltipPositioner;

    protected AbstractConfigScreen(Component title, Screen parent, int accent) {
        super(title);
        this.parent = parent;
        this.accent = accent;
    }

    @Override
    protected final void init() {
        ConfigMotion.resetFrameClock();
        modals.clear();
        initScreen();
    }

    @Override
    public void removed() {
        modals.clear();
        super.removed();
    }

    /**
     * Builds the concrete screen after shared transient state has been reset
     */
    protected abstract void initScreen();

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        ;;
    }

    /**
     * The title lines up with the first column of text below it
     */
    protected int titleX() {
        return MARGIN + ConfigNavigationList.TEXT_INSET;
    }

    /**
     * Where the title has to end
     */
    protected int titleRight() {
        return width - MARGIN;
    }

    /**
     * Has to be the first thing drawn
     */
    protected final void renderScreenShell(GuiGraphics graphics, String description) {
        ConfigMotion.advanceFrame();
        widgetTooltip = null;
        ConfigScreenStyle.renderBackground(graphics, width, height);
        renderBrandedHeader(graphics, font, titleX(), titleRight() - titleX(), title.getString(), description, openedAt);
    }

    @Override
    public void setTooltipForNextRenderPass(List<FormattedCharSequence> tooltip, ClientTooltipPositioner positioner, boolean override) {
        if (widgetTooltip == null || override) {
            widgetTooltip = tooltip;
            widgetTooltipPositioner = positioner;
        }

    }

    protected final void returnToParent() {
        minecraft.setScreen(parent);
    }

    protected final List<FlatButton> addCenteredFooterButtons(int buttonWidth, FooterAction... actions) {
        final List<FlatButton> buttons = new ArrayList<>();
        final int gap = 6;
        final int totalWidth = buttonWidth * actions.length + gap * Math.max(0, actions.length - 1);
        final int startX = (width - totalWidth) / 2;
        final int buttonY = height - FOOTER_BUTTONS;
        for (int index = 0; index < actions.length; index++) {
            final FooterAction action = actions[index];
            final FlatButton button = new FlatButton(startX + index * (buttonWidth + gap), buttonY, buttonWidth, 18, action.label(),
                    ignored -> action.press().run(), accent, action.primary()).withEntranceAt(footerEntrance(index));
            buttons.add(addRenderableWidget(button));
        }

        return buttons;
    }

    protected final long footerEntrance(int index) {
        return openedAt + 160L + index * 40L;
    }

    /**
     * Renders the modal above the screen own overlays
     */
    protected final void renderModalLayer(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        if (widgetTooltip != null && !modals.isOpen()) {
            ConfigTooltipRenderer.render(graphics, font, widgetTooltip, widgetTooltipPositioner, mouseX, mouseY, width, height);
        }

        graphics.pose().pushPose();

        graphics.pose().translate(0, 0, MODAL_LAYER_Z);
        try {
            modals.render(graphics, mouseX, mouseY, partialTick);
        }
        finally {
            graphics.pose().popPose();
        }

    }

    @Override
    public final boolean mouseClicked(double mouseX, double mouseY, int button) {
        return modals.mouseClicked(mouseX, mouseY, button) || handleMouseClicked(mouseX, mouseY, button);
    }

    protected boolean handleMouseClicked(double mouseX, double mouseY, int button) {
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public final boolean mouseDragged(double mouseX, double mouseY, int button, double deltaX, double deltaY) {
        return modals.mouseDragged(mouseX, mouseY, button, deltaX, deltaY) || handleMouseDragged(mouseX, mouseY, button, deltaX, deltaY);
    }

    protected boolean handleMouseDragged(double mouseX, double mouseY, int button, double deltaX, double deltaY) {
        return super.mouseDragged(mouseX, mouseY, button, deltaX, deltaY);
    }

    @Override
    public final boolean mouseReleased(double mouseX, double mouseY, int button) {
        return modals.mouseReleased(mouseX, mouseY, button) || handleMouseReleased(mouseX, mouseY, button);
    }

    protected boolean handleMouseReleased(double mouseX, double mouseY, int button) {
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public final boolean mouseScrolled(double mouseX, double mouseY, double deltaX, double delta) {
        return modals.mouseScrolled(mouseX, mouseY, delta) || handleMouseScrolled(mouseX, mouseY, delta);
    }

    protected boolean handleMouseScrolled(double mouseX, double mouseY, double delta) {
        return super.mouseScrolled(mouseX, mouseY, 0, delta);
    }

    @Override
    public final boolean keyPressed(int key, int scanCode, int modifiers) {
        return modals.keyPressed(key, scanCode, modifiers) || handleKeyPressed(key, scanCode, modifiers);
    }

    protected boolean handleKeyPressed(int key, int scanCode, int modifiers) {
        return super.keyPressed(key, scanCode, modifiers);
    }

    @Override
    public final boolean charTyped(char character, int modifiers) {
        return modals.charTyped(character, modifiers) || handleCharTyped(character, modifiers);
    }

    protected boolean handleCharTyped(char character, int modifiers) {
        return super.charTyped(character, modifiers);
    }

    @Override
    public final void tick() {
        tickBeforeModals();
        modals.tick();
        tickScreen();
    }

    protected void tickBeforeModals() {
        ;;
    }

    protected void tickScreen() {
        super.tick();
    }

    protected record FooterAction(
            Component label,
            Runnable press,
            boolean primary
    ) {
        ;;
    }

}