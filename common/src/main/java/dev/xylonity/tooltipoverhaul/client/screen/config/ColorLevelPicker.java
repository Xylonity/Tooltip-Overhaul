package dev.xylonity.tooltipoverhaul.client.screen.config;

import com.mojang.blaze3d.platform.InputConstants;
import dev.xylonity.tooltipoverhaul.client.util.ColorUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

final class ColorLevelPicker implements ConfigModal {
    private static final int SV_WIDTH = 134;
    private static final int SV_HEIGHT = 84;
    private static final int BAR_HEIGHT = 10;
    private static final int PADDING = 8;
    private final ColorLevelPicker.Commit commit;
    private final int accent;
    private final boolean alwaysAlphaHex;
    private final boolean alphaEnabled;
    private final int x;
    private final int y;
    private final int width;
    private final int height;
    private float hue;
    private float saturation;
    private float value;
    private int alpha;
    private final StyledEditBox hexBox;
    private boolean syncingHex = false;
    private boolean closed;
    private int dragZone = 0;

    ColorLevelPicker(
        int anchorX,
        int anchorY,
        int minY,
        int screenWidth,
        int screenHeight,
        int accent,
        int initialArgb,
        boolean alwaysAlphaHex,
        ColorLevelPicker.Commit commit
    ) {
        this(anchorX, anchorY, minY, screenWidth, screenHeight, accent, initialArgb, alwaysAlphaHex, true, commit);
    }

    ColorLevelPicker(
        int anchorX,
        int anchorY,
        int minY,
        int screenWidth,
        int screenHeight,
        int accent,
        int initialArgb,
        boolean alwaysAlphaHex,
        boolean alphaEnabled,
        ColorLevelPicker.Commit commit
    ) {
        this.commit = commit;
        this.alphaEnabled = alphaEnabled;
        this.accent = accent;
        this.alwaysAlphaHex = alwaysAlphaHex;
        this.width = 150;
        this.height = 108 + (alphaEnabled ? 16 : 0) + 8 + 16 + 8;
        this.x = Mth.clamp(anchorX - this.width - 6, 4, Math.max(4, screenWidth - this.width - 4));
        this.y = Mth.clamp(anchorY - this.height / 2, minY, Math.max(minY, screenHeight - this.height - 4));
        float[] hsv = ColorUtils.rgbToHsv(initialArgb & 16777215);
        this.hue = hsv[0];
        this.saturation = hsv[1];
        this.value = hsv[2];
        this.alpha = alphaEnabled ? initialArgb >>> 24 : 255;
        int var10004 = this.x + 8;
        this.hexBox = new StyledEditBox(Minecraft.getInstance().font, var10004, this.y + this.height - 8 - 16, 110, 16, Component.empty(), accent);
        this.hexBox.setMaxLength(alphaEnabled ? 9 : 7);
        this.hexBox.setValue(this.currentHex());
        this.hexBox.setResponder(this::onHexTyped);
    }

    private int svX() {
        return this.x + 8;
    }

    private int svY() {
        return this.y + 8;
    }

    private int hueY() {
        return this.svY() + 84 + 6;
    }

    private int alphaY() {
        return this.hueY() + 10 + 6;
    }

    private int argb() {
        return this.alpha << 24 | ColorUtils.hsvToRgb(this.hue, this.saturation, this.value);
    }

    private String currentHex() {
        return ColorUtils.formatHex(this.argb(), this.alwaysAlphaHex);
    }

    private void onHexTyped(String raw) {
        if (!this.syncingHex) {
            String hex = raw.trim();
            if (hex.startsWith("#")) {
                hex = hex.substring(1);
            } else if (hex.startsWith("0x") || hex.startsWith("0X")) {
                hex = hex.substring(2);
            }

            if (hex.matches("[0-9a-fA-F]{6}([0-9a-fA-F]{2})?")) {
                long value = Long.parseLong(hex, 16);
                if (this.alphaEnabled && hex.length() == 8) {
                    this.alpha = (int)(value >> 24 & 255L);
                }

                float[] hsv = ColorUtils.rgbToHsv((int)(value & 16777215L));
                if (hsv[1] > 0.0F) {
                    this.hue = hsv[0];
                }

                this.saturation = hsv[1];
                this.value = hsv[2];
                this.commit();
            }
        }
    }

    private void syncHex() {
        this.syncingHex = true;
        this.hexBox.setValue(this.currentHex());
        this.syncingHex = false;
    }

    private void commit() {
        this.commit.accept(this.argb());
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        graphics.pose().pushMatrix();
        ConfigScreenStyle.drawCard(
            graphics, this.x, this.y, this.x + this.width, this.y + this.height, -133165038, ColorUtils.withAlpha(ColorUtils.dimAccent(this.accent), 255)
        );

        for (int i = 0; i < 134; i++) {
            int top = 0xFF000000 | ColorUtils.hsvToRgb(this.hue, i / 133.0F, 1.0F);
            graphics.fillGradient(this.svX() + i, this.svY(), this.svX() + i + 1, this.svY() + 84, top, -16777216);
        }

        int svCursorX = this.svX() + (int)(this.saturation * 133.0F);
        int svCursorY = this.svY() + (int)((1.0F - this.value) * 83.0F);
        graphics.fill(svCursorX - 2, svCursorY - 2, svCursorX + 3, svCursorY + 3, -1);
        graphics.fill(svCursorX - 1, svCursorY - 1, svCursorX + 2, svCursorY + 2, 0xFF000000 | ColorUtils.hsvToRgb(this.hue, this.saturation, this.value));

        for (int i = 0; i < 134; i++) {
            graphics.fill(this.svX() + i, this.hueY(), this.svX() + i + 1, this.hueY() + 10, 0xFF000000 | ColorUtils.hsvToRgb(i / 133.0F * 360.0F, 1.0F, 1.0F));
        }

        int hueCursorX = this.svX() + (int)(this.hue / 360.0F * 133.0F);
        graphics.fill(hueCursorX - 1, this.hueY() - 1, hueCursorX + 2, this.hueY() + 10 + 1, -1);
        graphics.fill(hueCursorX, this.hueY(), hueCursorX + 1, this.hueY() + 10, 0xFF000000 | ColorUtils.hsvToRgb(this.hue, 1.0F, 1.0F));
        int rgb = ColorUtils.hsvToRgb(this.hue, this.saturation, this.value);
        if (this.alphaEnabled) {
            for (int i = 0; i < 134; i++) {
                float ratio = i / 133.0F;
                graphics.fill(this.svX() + i, this.alphaY(), this.svX() + i + 1, this.alphaY() + 10, 0xFF000000 | ColorUtils.mixRgb(2302759, rgb, ratio));
            }

            int alphaCursorX = this.svX() + (int)(this.alpha / 255.0F * 133.0F);
            graphics.fill(alphaCursorX - 1, this.alphaY() - 1, alphaCursorX + 2, this.alphaY() + 10 + 1, -1);
            graphics.fill(alphaCursorX, this.alphaY(), alphaCursorX + 1, this.alphaY() + 10, -15263974);
        }

        this.hexBox.extractRenderState(graphics, mouseX, mouseY, 0.0F);
        int swatchX = this.x + this.width - 8 - 16;
        int swatchY = this.y + this.height - 8 - 16;
        graphics.fill(swatchX, swatchY, swatchX + 16, swatchY + 16, -13750734);
        graphics.fill(swatchX + 1, swatchY + 1, swatchX + 15, swatchY + 15, 0xFF000000 | ColorUtils.mixRgb(1381655, rgb, this.alpha / 255.0F));
        graphics.pose().popMatrix();
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mouseX = event.x();
        double mouseY = event.y();
        int button = event.button();
        if (mouseX < this.x || mouseX >= this.x + this.width || mouseY < this.y || mouseY >= this.y + this.height) {
            this.closed = true;
            return true;
        } else if (button != InputConstants.MOUSE_BUTTON_LEFT) {
            return true;
        } else {
            if (mouseY >= this.svY() && mouseY < this.svY() + 84 && mouseX >= this.svX() && mouseX < this.svX() + 134) {
                this.dragZone = 1;
            } else if (mouseY >= this.hueY() - 2 && mouseY < this.hueY() + 10 + 2 && mouseX >= this.svX() && mouseX < this.svX() + 134) {
                this.dragZone = 2;
            } else if (this.alphaEnabled && mouseY >= this.alphaY() - 2 && mouseY < this.alphaY() + 10 + 2 && mouseX >= this.svX() && mouseX < this.svX() + 134
                )
             {
                this.dragZone = 3;
            }

            if (this.dragZone != 0) {
                this.hexBox.setFocused(false);
                this.update(mouseX, mouseY);
                return true;
            } else {
                this.hexBox.setFocused(this.hexBox.mouseClicked(event, doubleClick));
                return true;
            }
        }
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double deltaX, double deltaY) {
        double mouseX = event.x();
        double mouseY = event.y();
        int button = event.button();
        if (this.dragZone == 0) {
            return true;
        } else {
            this.update(mouseX, mouseY);
            return true;
        }
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        double mouseX = event.x();
        double mouseY = event.y();
        int button = event.button();
        if (this.dragZone != 0) {
            this.dragZone = 0;
            this.commit();
        }

        return true;
    }

    private void update(double mouseX, double mouseY) {
        float tx = Mth.clamp((float)(mouseX - this.svX()) / 133.0F, 0.0F, 1.0F);
        if (this.dragZone == 1) {
            this.saturation = tx;
            this.value = 1.0F - Mth.clamp((float)(mouseY - this.svY()) / 83.0F, 0.0F, 1.0F);
        } else if (this.dragZone == 2) {
            this.hue = tx * 360.0F;
        } else if (this.dragZone == 3) {
            this.alpha = Math.round(tx * 255.0F);
        }

        this.syncHex();
        this.commit();
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int key = event.key();
        int scancode = event.keycode();
        int modifiers = event.modifiers();
        if (key == InputConstants.KEY_ESCAPE || key == InputConstants.KEY_RETURN || key == InputConstants.KEY_NUMPADENTER) {
            this.closed = true;
            return true;
        } else if (this.hexBox.isFocused()) {
            this.hexBox.keyPressed(event);
            return true;
        } else {
            return false;
        }
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        char chr = (char)event.codepoint();
        int modifiers = 0;
        if (this.hexBox.isFocused()) {
            this.hexBox.charTyped(event);
        }

        return true;
    }

    @Override
    public void tick() {
    }

    @Override
    public boolean closed() {
        return this.closed;
    }

    interface Commit {
        void accept(int var1);
    }
}
