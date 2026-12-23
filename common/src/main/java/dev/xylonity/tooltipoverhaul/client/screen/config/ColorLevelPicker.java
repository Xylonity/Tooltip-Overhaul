package dev.xylonity.tooltipoverhaul.client.screen.config;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import org.lwjgl.glfw.GLFW;

import static dev.xylonity.tooltipoverhaul.client.screen.config.ConfigScreenStyle.*;
import static dev.xylonity.tooltipoverhaul.client.util.ColorUtils.*;

/**
 * HSV color picker shared by the config screens
 */
final class ColorLevelPicker extends ConfigPopup {

    private static final int SV_WIDTH = 134;
    private static final int SV_HEIGHT = 84;
    private static final int BAR_HEIGHT = 10;
    private static final int INSET = 8;

    private final Commit commit;

    private final boolean alwaysAlphaHex;
    private final boolean alphaEnabled;

    private float hue;
    private float saturation;
    private float value;
    private int alpha;

    private final StyledEditBox hexBox;
    private boolean syncingHex = false;

    // 0 none, 1 sv square, 2 hue bar, 3 alpha bar
    private int dragZone = 0;

    ColorLevelPicker(Anchor anchor, int accent, int initialArgb, boolean alwaysAlphaHex, Commit commit) {
        this(anchor, accent, initialArgb, alwaysAlphaHex, true, commit);
    }

    ColorLevelPicker(Anchor anchor, int accent, int initialArgb, boolean alwaysAlphaHex, boolean alphaEnabled, Commit commit) {
        super(anchor, accent);
        this.commit = commit;
        this.alphaEnabled = alphaEnabled;
        this.alwaysAlphaHex = alwaysAlphaHex;

        final float[] hsv = rgbToHsv(initialArgb & 0x00FFFFFF);
        this.hue = hsv[0];
        this.saturation = hsv[1];
        this.value = hsv[2];
        this.alpha = alphaEnabled ? initialArgb >>> 24 : 255;

        this.hexBox = new StyledEditBox(font, 0, 0, SV_WIDTH - 20, 16, Component.empty(), accent);
        this.hexBox.setMaxLength(alphaEnabled ? 9 : 7);
        this.hexBox.setValue(currentHex());
        this.hexBox.setResponder(this::onHexTyped);
    }

    @Override
    protected int desiredWidth() {
        return INSET * 2 + SV_WIDTH;
    }

    @Override
    protected int desiredHeight() {
        return INSET + SV_HEIGHT + 6 + BAR_HEIGHT + (alphaEnabled ? 6 + BAR_HEIGHT : 0) + 8 + 16 + INSET;
    }

    private int svX() {
        return x + (width - SV_WIDTH) / 2;
    }

    private int svY() {
        return top() + INSET;
    }

    private int hueY() {
        return svY() + SV_HEIGHT + 6;
    }

    private int alphaY() {
        return hueY() + BAR_HEIGHT + 6;
    }

    private int argb() {
        return (alpha << 24) | hsvToRgb(hue, saturation, value);
    }

    private String currentHex() {
        return formatHex(argb(), alwaysAlphaHex);
    }

    private void onHexTyped(String raw) {
        if (syncingHex) {
            return;
        }

        String hex = raw.trim();
        if (hex.startsWith("#")) {
            hex = hex.substring(1);
        }
        else if (hex.startsWith("0x") || hex.startsWith("0X")) {
            hex = hex.substring(2);
        }

        if (!hex.matches("[0-9a-fA-F]{6}([0-9a-fA-F]{2})?")) {
            return;
        }

        final long value = Long.parseLong(hex, 16);
        if (alphaEnabled && hex.length() == 8) {
            alpha = (int) ((value >> 24) & 0xFF);
        }

        final float[] hsv = rgbToHsv((int) (value & 0x00FFFFFF));
        // Grays lose their hue in the conversion
        if (hsv[1] > 0f) {
            hue = hsv[0];
        }

        saturation = hsv[1];
        this.value = hsv[2];

        commit();
    }

    private void syncHex() {
        syncingHex = true;
        hexBox.setValue(currentHex());
        syncingHex = false;
    }

    private void commit() {
        commit.accept(argb());
    }

    @Override
    protected void renderContent(GuiGraphics graphics, int mouseX, int mouseY, int top, int bottom) {
        // Color level square
        for (int i = 0; i < SV_WIDTH; i++) {
            final int brightest = 0xFF000000 | hsvToRgb(hue, (float) i / (SV_WIDTH - 1), 1f);
            graphics.fillGradient(svX() + i, svY(), svX() + i + 1, svY() + SV_HEIGHT, brightest, 0xFF000000);
        }

        outline(graphics, svX() - 1, svY() - 1, svX() + SV_WIDTH + 1, svY() + SV_HEIGHT + 1, opaque(INPUT_BORDER));

        final int svCursorX = svX() + (int) (saturation * (SV_WIDTH - 1));
        final int svCursorY = svY() + (int) ((1f - value) * (SV_HEIGHT - 1));
        graphics.fill(svCursorX - 2, svCursorY - 2, svCursorX + 3, svCursorY + 3, 0xFFFFFFFF);
        graphics.fill(svCursorX - 1, svCursorY - 1, svCursorX + 2, svCursorY + 2, 0xFF000000 | hsvToRgb(hue, saturation, value));

        // Hue bar
        for (int i = 0; i < SV_WIDTH; i++) {
            graphics.fill(svX() + i, hueY(), svX() + i + 1, hueY() + BAR_HEIGHT, 0xFF000000 | hsvToRgb((float) i / (SV_WIDTH - 1) * 360f, 1f, 1f));
        }

        final int hueCursorX = svX() + (int) (hue / 360f * (SV_WIDTH - 1));
        graphics.fill(hueCursorX - 1, hueY() - 1, hueCursorX + 2, hueY() + BAR_HEIGHT + 1, 0xFFFFFFFF);
        graphics.fill(hueCursorX, hueY(), hueCursorX + 1, hueY() + BAR_HEIGHT, 0xFF000000 | hsvToRgb(hue, 1f, 1f));

        // Alpha bar
        final int rgb = hsvToRgb(hue, saturation, value);
        if (alphaEnabled) {
            for (int i = 0; i < SV_WIDTH; i++) {
                final float ratio = (float) i / (SV_WIDTH - 1);
                graphics.fill(svX() + i, alphaY(), svX() + i + 1, alphaY() + BAR_HEIGHT, 0xFF000000 | mixRgb(FIELD, rgb, ratio));
            }

            final int alphaCursorX = svX() + (int) (alpha / 255f * (SV_WIDTH - 1));
            graphics.fill(alphaCursorX - 1, alphaY() - 1, alphaCursorX + 2, alphaY() + BAR_HEIGHT + 1, 0xFFFFFFFF);
            graphics.fill(alphaCursorX, alphaY(), alphaCursorX + 1, alphaY() + BAR_HEIGHT, opaque(SURFACE));
        }

        final int footerY = bottom - INSET - 16;
        hexBox.setX(svX());
        hexBox.setY(footerY);
        hexBox.render(graphics, mouseX, mouseY, 0);

        final int swatchX = svX() + SV_WIDTH - 16;
        frame(graphics, swatchX, footerY, swatchX + 16, footerY + 16, opaque(mixRgb(ROW, rgb, alpha / 255f)), opaque(FIELD_BORDER_HOVER), 1);
    }

    @Override
    protected void contentClicked(double mouseX, double mouseY, int button) {
        if (button != 0) {
            return;
        }

        if (mouseY >= svY() && mouseY < svY() + SV_HEIGHT && mouseX >= svX() && mouseX < svX() + SV_WIDTH) {
            dragZone = 1;
        }
        else if (mouseY >= hueY() - 2 && mouseY < hueY() + BAR_HEIGHT + 2 && mouseX >= svX() && mouseX < svX() + SV_WIDTH) {
            dragZone = 2;
        }
        else if (alphaEnabled && mouseY >= alphaY() - 2 && mouseY < alphaY() + BAR_HEIGHT + 2 && mouseX >= svX() && mouseX < svX() + SV_WIDTH) {
            dragZone = 3;
        }

        if (dragZone != 0) {
            hexBox.setFocused(false);
            update(mouseX, mouseY);
            return;
        }

        hexBox.setFocused(hexBox.mouseClicked(mouseX, mouseY, button));
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double deltaX, double deltaY) {
        if (dragZone == 0) {
            return true;
        }

        update(mouseX, mouseY);
        return true;
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (dragZone != 0) {
            dragZone = 0;
            commit();
        }

        return true;
    }

    private void update(double mouseX, double mouseY) {
        final float tx = Mth.clamp((float) (mouseX - svX()) / (SV_WIDTH - 1), 0f, 1f);

        if (dragZone == 1) {
            saturation = tx;
            value = 1f - Mth.clamp((float) (mouseY - svY()) / (SV_HEIGHT - 1), 0f, 1f);
        }
        else if (dragZone == 2) {
            hue = tx * 360f;
        }
        else if (dragZone == 3) {
            alpha = Math.round(tx * 255f);
        }

        syncHex();
        commit();
    }

    @Override
    protected void contentKeyPressed(int key, int scanCode, int modifiers) {
        if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
            close();
        }
        else if (hexBox.isFocused()) {
            hexBox.keyPressed(key, scanCode, modifiers);
        }

    }

    @Override
    public boolean charTyped(char chr, int modifiers) {
        if (hexBox.isFocused()) {
            hexBox.charTyped(chr, modifiers);
        }

        return true;
    }

    @Override
    public void tick() {
        hexBox.tick();
    }

    interface Commit {
        void accept(int argb);
    }

}