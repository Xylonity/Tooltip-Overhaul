package dev.xylonity.tooltipoverhaul.client.screen.config;

import com.mojang.blaze3d.platform.InputConstants;
import dev.xylonity.tooltipoverhaul.client.util.ColorUtils;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

final class StringListEditor implements ConfigModal {
    private static final int ROW_HEIGHT = 18;
    private static final int PADDING = 8;
    private static final int MAX_VISIBLE = 8;
    private final Minecraft client = Minecraft.getInstance();
    private final Component title;
    private final List<String> values = new ArrayList<>();
    private final StyledEditBox addBox;
    private final Consumer<String> update;
    private final StringListEditor.IconRenderer iconRenderer;
    private final int screenHeight;
    private final int accent;
    private final int x;
    private final int anchorY;
    private final int width = 230;
    private int scroll;
    private boolean closed;

    StringListEditor(
        int screenWidth,
        int screenHeight,
        int anchorX,
        int anchorY,
        int accent,
        Component title,
        String initial,
        StringListEditor.IconRenderer iconRenderer,
        Consumer<String> update
    ) {
        this.screenHeight = screenHeight;
        this.anchorY = anchorY;
        this.accent = accent;
        this.title = title;
        this.iconRenderer = iconRenderer;
        this.update = update;
        this.x = Mth.clamp(anchorX - 230 - 6, 4, screenWidth - 230 - 4);

        for (String part : initial.split(",")) {
            if (!part.trim().isEmpty()) {
                this.values.add(part.trim());
            }
        }

        this.addBox = new StyledEditBox(this.client.font, 0, 0, 214, 16, Component.empty(), accent);
        this.addBox.setMaxLength(256);
        this.addBox.setFocused(true);
    }

    private int visibleRows() {
        return Math.max(1, Math.min(this.values.size(), 8));
    }

    private int height() {
        return 21 + this.visibleRows() * 18 + 6 + 16 + 8;
    }

    private int top() {
        int minimum = 50;
        return Mth.clamp(this.anchorY - this.height() / 2, 50, Math.max(50, this.screenHeight - this.height() - 4));
    }

    private int rowsTop() {
        return this.top() + 8 + 13;
    }

    private void clampScroll() {
        this.scroll = Mth.clamp(this.scroll, 0, Math.max(0, this.values.size() - 8));
    }

    private void sync() {
        this.update.accept(String.join(", ", this.values));
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        int y0 = this.top();
        int y1 = y0 + this.height();
        graphics.pose().pushMatrix();
        ConfigScreenStyle.drawCard(graphics, this.x, y0, this.x + 230, y1, -133165038, ColorUtils.withAlpha(ColorUtils.dimAccent(this.accent), 255));
        graphics.text(this.client.font, this.title, this.x + 8, y0 + 6, -7829368, false);
        if (this.values.isEmpty()) {
            graphics.text(
                this.client.font,
                I18n.get("tooltipoverhaul.config.frames.list.empty", new Object[0]),
                this.x + 8,
                this.rowsTop() + (18 - 9) / 2,
                -11184811,
                false
            );
        }

        this.clampScroll();

        for (int i = this.scroll; i < Math.min(this.values.size(), this.scroll + 8); i++) {
            int rowY = this.rowsTop() + (i - this.scroll) * 18;
            boolean hovered = mouseX >= this.x + 4 && mouseX < this.x + 230 - 4 && mouseY >= rowY && mouseY < rowY + 18;
            if (hovered) {
                graphics.fill(this.x + 4, rowY, this.x + 230 - 4, rowY + 18, -15000801);
            }

            String value = this.values.get(i);
            boolean known = this.iconRenderer == null;
            if (this.iconRenderer != null) {
                known = this.iconRenderer.render(graphics, value, this.x + 8, rowY + 1);
                if (!known) {
                    graphics.text(this.client.font, "?", this.x + 8 + 5, rowY + 5, -3375040, false);
                }
            } else {
                graphics.fill(this.x + 8 + 6, rowY + 8, this.x + 8 + 9, rowY + 11, -10987432);
            }

            graphics.text(
                this.client.font, this.client.font.plainSubstrByWidth(value, 182), this.x + 8 + 20, rowY + (18 - 9) / 2, known ? -3092272 : -3375040, false
            );
            if (hovered) {
                boolean overDelete = mouseX >= this.x + 230 - 8 - 12 && mouseX < this.x + 230 - 8;
                graphics.text(this.client.font, "×", this.x + 230 - 8 - 8, rowY + (18 - 9) / 2 + 2, overDelete ? -2072480 : -7253936, false);
            }
        }

        if (this.values.size() > 8) {
            int trackTop = this.rowsTop();
            int trackHeight = 144;
            ConfigScroll.render(
                graphics,
                this.x + 230,
                ConfigScroll.fromContent(trackTop, trackTop + 144, this.values.size() * 18, this.scroll * 18),
                this.accent,
                mouseX,
                mouseY,
                false
            );
        }

        this.addBox.setX(this.x + 8);
        this.addBox.setY(y1 - 8 - 16);
        this.addBox.extractRenderState(graphics, mouseX, mouseY, partialTick);
        if (this.addBox.getValue().isEmpty()) {
            graphics.text(
                this.client.font, I18n.get("tooltipoverhaul.config.frames.list.add_hint", new Object[0]), this.x + 8 + 11, y1 - 8 - 12, -11908526, false
            );
        }

        graphics.pose().popMatrix();
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mouseX = event.x();
        double mouseY = event.y();
        int button = event.button();
        int y0 = this.top();
        if (!(mouseX < this.x) && !(mouseX >= this.x + 230) && !(mouseY < y0) && !(mouseY >= y0 + this.height())) {
            if (button != InputConstants.MOUSE_BUTTON_LEFT) {
                return true;
            } else {
                for (int i = this.scroll; i < Math.min(this.values.size(), this.scroll + 8); i++) {
                    int rowY = this.rowsTop() + (i - this.scroll) * 18;
                    if (mouseX >= this.x + 230 - 8 - 12 && mouseX < this.x + 230 - 8 && mouseY >= rowY && mouseY < rowY + 18) {
                        this.values.remove(i);
                        this.clampScroll();
                        this.sync();
                        ConfigScreenStyle.playClickSound();
                        return true;
                    }
                }

                this.addBox.mouseClicked(event, doubleClick);
                this.addBox.setFocused(true);
                return true;
            }
        } else {
            this.closed = true;
            return true;
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        this.scroll = this.scroll - (int)Math.signum(delta);
        this.clampScroll();
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int key = event.key();
        int scanCode = event.keycode();
        int modifiers = event.modifiers();
        if (key == InputConstants.KEY_ESCAPE) {
            this.closed = true;
            return true;
        } else if (key != InputConstants.KEY_RETURN && key != InputConstants.KEY_NUMPADENTER) {
            return this.addBox.keyPressed(event);
        } else {
            String value = this.addBox.getValue().trim();
            if (value.isEmpty()) {
                this.closed = true;
            } else {
                this.values.add(value);
                this.addBox.setValue("");
                this.scroll = Math.max(0, this.values.size() - 8);
                this.sync();
                ConfigScreenStyle.playClickSound();
            }

            return true;
        }
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        char character = (char)event.codepoint();
        int modifiers = 0;
        this.addBox.charTyped(event);
        return true;
    }

    @Override
    public void tick() {
    }

    @Override
    public boolean closed() {
        return this.closed;
    }

    @FunctionalInterface
    interface IconRenderer {
        boolean render(GuiGraphicsExtractor var1, String var2, int var3, int var4);
    }
}
