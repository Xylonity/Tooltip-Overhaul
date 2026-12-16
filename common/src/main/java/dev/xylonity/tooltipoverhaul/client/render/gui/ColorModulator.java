package dev.xylonity.tooltipoverhaul.client.render.gui;

public final class ColorModulator {
    private static final int MAX_DEPTH = 64;
    private static final float[] STACK = new float[256];
    private static int depth = 0;
    private static float red = 1.0F;
    private static float green = 1.0F;
    private static float blue = 1.0F;
    private static float alpha = 1.0F;

    private ColorModulator() {
    }

    public static void pushAlpha(float alpha) {
        push(1.0F, 1.0F, 1.0F, alpha);
    }

    public static void push(float r, float g, float b, float a) {
        if (depth >= 64) {
            throw new IllegalStateException("Color modulator stack overflow");
        } else {
            int index = depth++ * 4;
            STACK[index] = red;
            STACK[index + 1] = green;
            STACK[index + 2] = blue;
            STACK[index + 3] = alpha;
            red = red * clamp(r);
            green = green * clamp(g);
            blue = blue * clamp(b);
            alpha = alpha * clamp(a);
        }
    }

    public static void pop() {
        if (depth <= 0) {
            throw new IllegalStateException("Color modulator stack underflow");
        } else {
            int index = --depth * 4;
            red = STACK[index];
            green = STACK[index + 1];
            blue = STACK[index + 2];
            alpha = STACK[index + 3];
        }
    }

    public static void reset() {
        depth = 0;
        alpha = 1.0F;
        blue = 1.0F;
        green = 1.0F;
        red = 1.0F;
    }

    public static boolean active() {
        return red != 1.0F || green != 1.0F || blue != 1.0F || alpha != 1.0F;
    }

    public static float alpha() {
        return alpha;
    }

    public static int apply(int argb) {
        if (!active()) {
            return argb;
        } else {
            int a = Math.round((argb >>> 24 & 0xFF) * alpha);
            int r = Math.round((argb >>> 16 & 0xFF) * red);
            int g = Math.round((argb >>> 8 & 0xFF) * green);
            int b = Math.round((argb & 0xFF) * blue);
            return a << 24 | r << 16 | g << 8 | b;
        }
    }

    public static int applyPremultiplied(int argb) {
        if (!active()) {
            return argb;
        } else {
            int a = Math.round((argb >>> 24 & 0xFF) * alpha);
            int r = Math.round((argb >>> 16 & 0xFF) * red * alpha);
            int g = Math.round((argb >>> 8 & 0xFF) * green * alpha);
            int b = Math.round((argb & 0xFF) * blue * alpha);
            return a << 24 | r << 16 | g << 8 | b;
        }
    }

    private static float clamp(float value) {
        return Float.isFinite(value) ? Math.max(0.0F, Math.min(1.0F, value)) : 1.0F;
    }
}
