package dev.xylonity.tooltipoverhaul.client.screen.config;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.xylonity.tooltipoverhaul.client.util.AnimationUtils;
import net.minecraft.Util;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;

import static dev.xylonity.tooltipoverhaul.client.util.ColorUtils.withAlpha;

/**
 * Frame clock, copy
 * https://github.com/Xylonity/Knight-Lib/blob/1.20.1/common/src/main/java/dev/xylonity/knightlib/client/screen/config/KnightLibConfigScreen.java
 */
final class ConfigMotion {

    private static float delta;
    private static long lastFrameNanos;

    private static float fade = 1f;

    static void advanceFrame() {
        final long now = Util.getNanos();
        delta = lastFrameNanos == 0L ? 0f : Mth.clamp((now - lastFrameNanos) / 1.0E9f, 0f, 0.1f);
        lastFrameNanos = now;
        fade = 1f;
    }

    static void resetFrameClock() {
        lastFrameNanos = 0L;
    }

    static float approach(float current, float target, float speed) {
        final float next = current + (target - current) * (1f - (float) Math.exp(-speed * delta));
        return Math.abs(target - next) < 0.001f ? target : next;
    }

    static float ease(float progress) {
        final float inverse = 1f - Mth.clamp(progress, 0f, 1f);
        return 1f - inverse * inverse * inverse * inverse;
    }

    static float smooth(float progress) {
        return AnimationUtils.smoothstep(0f, 1f, progress);
    }

    static float rowEntrance(long now, long revealAt, int index) {
        return ease((now - revealAt - Math.min(index, 14) * 26L) / 300f);
    }

    static float pushFade(GuiGraphics graphics, float alpha) {
        final float previous = fade;
        setFade(graphics, previous * Mth.clamp(alpha, 0f, 1f));
        return previous;
    }

    static void popFade(GuiGraphics graphics, float previous) {
        setFade(graphics, previous);
    }

    private static void setFade(GuiGraphics graphics, float value) {
        if (fade != value) {
            fade = value;
            graphics.setColor(1f, 1f, 1f, value);
        }

    }

    static boolean isTooFaint(ItemStack stack) {
        return stack.getItem() instanceof BlockItem && RenderSystem.getShaderColor()[3] < 0.5f;
    }

    static void drawRising(GuiGraphics graphics, Font font, String text, int x, int y, int color, float progress) {
        drawRising(graphics, font, Component.literal(text), x, y, color, progress);
    }

    static void drawRising(GuiGraphics graphics, Font font, Component text, int x, int y, int color, float progress) {
        final int alpha = (int) (0xFF * progress);
        if (alpha < 0x08) {
            return;
        }

        graphics.pose().pushPose();
        graphics.pose().translate(0f, (1f - progress) * 4f, 0f);
        graphics.drawString(font, text, x, y, withAlpha(color, alpha), false);
        graphics.pose().popPose();
    }

    /**
     * Vanilla scissors ignore the pose so they would cut anything drawn while it's still moving into place
     */
    static void enableScissor(GuiGraphics graphics, int x0, int y0, int x1, int y1) {
        final Matrix4f pose = graphics.pose().last().pose();
        final int offsetX = Math.round(pose.m30());
        final int offsetY = Math.round(pose.m31());
        graphics.enableScissor(x0 + offsetX, y0 + offsetY, x1 + offsetX, y1 + offsetY);
    }

    static final class Spring {

        float value;
        float velocity;
        private boolean settled;

        void snap(float target) {
            value = target;
            velocity = 0f;
            settled = true;
        }

        void reset() {
            settled = false;
        }

        float update(float target, float stiffness, float dampingRatio) {
            if (!settled) {
                snap(target);
                return value;
            }

            final float damping = 2f * (float) Math.sqrt(stiffness) * dampingRatio;
            float remaining = delta;
            while (remaining > 0f) {
                final float step = Math.min(remaining, 1f / 240f);
                velocity += ((target - value) * stiffness - velocity * damping) * step;
                value += velocity * step;
                remaining -= step;
            }

            if (Math.abs(target - value) < 0.001f && Math.abs(velocity) < 0.01f) {
                snap(target);
            }

            return value;
        }

    }

}