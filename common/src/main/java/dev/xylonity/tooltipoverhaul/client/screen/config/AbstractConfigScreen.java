package dev.xylonity.tooltipoverhaul.client.screen.config;

import dev.xylonity.tooltipoverhaul.client.util.GuiInput;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;

abstract class AbstractConfigScreen extends Screen {
    private static final int MODAL_LAYER_Z = 4000;
    protected final Screen parent;
    protected final int accent;
    protected final Minecraft minecraft = Minecraft.getInstance();
    protected final long openedAt = Util.getMillis();
    protected final ConfigModalHost modals = new ConfigModalHost();

    protected AbstractConfigScreen(Component title, Screen parent, int accent) {
        super(title);
        this.parent = parent;
        this.accent = accent;
    }

    protected final void init() {
        this.modals.clear();
        this.initScreen();
    }

    protected abstract void initScreen();

    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
    }

    protected final void renderScreenShell(GuiGraphicsExtractor graphics, String description) {
        ConfigScreenStyle.renderBackground(graphics, this.width, this.height, 46, this.accent);
        ConfigScreenStyle.renderBrandedHeader(graphics, this.font, this.width, this.title.getString(), description, this.openedAt);
    }

    protected final void returnToParent() {
        this.minecraft.gui.setScreen(this.parent);
    }

    protected final void addCenteredFooterButtons(int buttonWidth, int gap, AbstractConfigScreen.FooterAction... actions) {
        int totalWidth = buttonWidth * actions.length + gap * Math.max(0, actions.length - 1);
        int startX = (this.width - totalWidth) / 2;
        int buttonY = this.height - 26;

        for (int index = 0; index < actions.length; index++) {
            AbstractConfigScreen.FooterAction action = actions[index];
            FlatButton button = new FlatButton(
                    startX + index * (buttonWidth + gap),
                    buttonY,
                    buttonWidth,
                    18,
                    action.label(),
                    ignored -> action.press().run(),
                    this.accent,
                    action.primary()
                )
                .withEntranceDelay(action.entranceDelay());
            this.addRenderableWidget(button);
        }
    }

    protected final void renderModalLayer(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        graphics.pose().pushMatrix();

        try {
            this.modals.extractRenderState(graphics, mouseX, mouseY, partialTick);
        } finally {
            graphics.pose().popMatrix();
        }
    }

    public final boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mouseX = event.x();
        double mouseY = event.y();
        int button = event.button();
        return this.modals.mouseClicked(event, doubleClick) || this.handleMouseClicked(mouseX, mouseY, button);
    }

    protected boolean handleMouseClicked(double mouseX, double mouseY, int button) {
        return super.mouseClicked(GuiInput.click(mouseX, mouseY, button), false);
    }

    public final boolean mouseDragged(MouseButtonEvent event, double deltaX, double deltaY) {
        double mouseX = event.x();
        double mouseY = event.y();
        int button = event.button();
        return this.modals.mouseDragged(event, deltaX, deltaY) || this.handleMouseDragged(mouseX, mouseY, button, deltaX, deltaY);
    }

    protected boolean handleMouseDragged(double mouseX, double mouseY, int button, double deltaX, double deltaY) {
        return super.mouseDragged(GuiInput.click(mouseX, mouseY, button), deltaX, deltaY);
    }

    public final boolean mouseReleased(MouseButtonEvent event) {
        double mouseX = event.x();
        double mouseY = event.y();
        int button = event.button();
        return this.modals.mouseReleased(event) || this.handleMouseReleased(mouseX, mouseY, button);
    }

    protected boolean handleMouseReleased(double mouseX, double mouseY, int button) {
        return super.mouseReleased(GuiInput.click(mouseX, mouseY, button));
    }

    public final boolean mouseScrolled(double mouseX, double mouseY, double deltaX, double delta) {
        return this.modals.mouseScrolled(mouseX, mouseY, delta) || this.handleMouseScrolled(mouseX, mouseY, delta);
    }

    protected boolean handleMouseScrolled(double mouseX, double mouseY, double delta) {
        return super.mouseScrolled(mouseX, mouseY, 0.0, delta);
    }

    public final boolean keyPressed(KeyEvent event) {
        int key = event.key();
        int scanCode = event.keycode();
        int modifiers = event.modifiers();
        return this.modals.keyPressed(event) || this.handleKeyPressed(key, scanCode, modifiers);
    }

    protected boolean handleKeyPressed(int key, int scanCode, int modifiers) {
        return super.keyPressed(GuiInput.key(key, scanCode, modifiers));
    }

    public final boolean charTyped(CharacterEvent event) {
        char character = (char)event.codepoint();
        int modifiers = 0;
        return this.modals.charTyped(event) || this.handleCharTyped(character, modifiers);
    }

    protected boolean handleCharTyped(char character, int modifiers) {
        return super.charTyped(GuiInput.character(character, modifiers));
    }

    public final void tick() {
        this.tickBeforeModals();
        this.modals.tick();
        this.tickScreen();
    }

    protected void tickBeforeModals() {
    }

    protected void tickScreen() {
        super.tick();
    }

    protected record FooterAction(Component label, Runnable press, boolean primary, int entranceDelay) {
        protected FooterAction(Component label, Runnable press, boolean primary) {
            this(label, press, primary, 0);
        }
    }
}
