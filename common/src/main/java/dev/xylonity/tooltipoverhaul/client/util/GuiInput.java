package dev.xylonity.tooltipoverhaul.client.util;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;

public final class GuiInput {
    private GuiInput() {
    }

    public static MouseButtonEvent click(double x, double y, int button) {
        return new MouseButtonEvent(x, y, new MouseButtonInfo(button, modifiers()));
    }

    public static MouseButtonEvent click(double x, double y, MouseButtonEvent source) {
        return new MouseButtonEvent(x, y, source.buttonInfo());
    }

    public static KeyEvent key(int key, int scanCode, int modifiers) {
        return new KeyEvent(key, scanCode, modifiers);
    }

    public static CharacterEvent character(int codepoint) {
        return new CharacterEvent(codepoint);
    }

    public static CharacterEvent character(char character, int modifiers) {
        return new CharacterEvent(character);
    }

    public static boolean hasControlDown() {
        return Minecraft.getInstance().hasControlDown();
    }

    public static boolean hasShiftDown() {
        return Minecraft.getInstance().hasShiftDown();
    }

    public static boolean hasAltDown() {
        return Minecraft.getInstance().hasAltDown();
    }

    public static int modifiers() {
        int modifiers = 0;
        if (hasShiftDown()) {
            modifiers |= InputConstants.MOD_SHIFT;
        }

        if (hasControlDown()) {
            modifiers |= InputConstants.MOD_CONTROL;
        }

        if (hasAltDown()) {
            modifiers |= InputConstants.MOD_ALT;
        }

        return modifiers;
    }
}
