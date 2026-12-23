package dev.xylonity.tooltipoverhaul.client.screen.config;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.xylonity.tooltipoverhaul.TooltipOverhaul;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import static dev.xylonity.tooltipoverhaul.client.screen.config.ConfigMotion.approach;
import static dev.xylonity.tooltipoverhaul.client.screen.config.ConfigScreenStyle.*;
import static dev.xylonity.tooltipoverhaul.client.util.ColorUtils.mixRgb;
import static dev.xylonity.tooltipoverhaul.client.util.ColorUtils.withAlpha;

/**
 * Small textured pixel icons with accessible names (per resource location)
 */
final class ConfigIconButton extends Button {

    enum Icon {

        ADD("icon_add", 9, 9),
        ALIGN("icon_align", 9, 9),
        COPY("icon_copy", 9, 9),
        EXPAND("icon_expand", 9, 9),
        MENU("icon_menu", 9, 9, 1, 1),
        PLAY("icon_play", 9, 9, 1, 1),
        QUESTION("icon_question", 9, 9),
        RELOAD("icon_reload", 9, 9),
        RESIZE_PANEL("icon_resize_panel", 11, 9),
        RESTART("icon_restart", 9, 9),
        SEARCH("icon_search", 9, 9),
        TEMPLATES("icon_templates", 9, 9),
        TRASH("icon_trash", 9, 9);

        final ResourceLocation texture;
        final int width;
        final int height;
        final int offsetX;
        final int offsetY;

        Icon(String name, int width, int height) {
            this(name, width, height, 0, 0);
        }

        Icon(String name, int width, int height, int offsetX, int offsetY) {
            this.texture = name == null ? null : TooltipOverhaul.pathOf("textures/gui/" + name + ".png");
            this.width = width;
            this.height = height;
            this.offsetX = offsetX;
            this.offsetY = offsetY;
        }

    }

    private final Icon icon;
    private float hoverAnimation;

    ConfigIconButton(int x, int y, int width, Icon icon, Component label, OnPress action) {
        super(x, y, width, 18, label, action, DEFAULT_NARRATION);
        this.icon = icon;
        setTooltip(Tooltip.create(label));
    }

    @Override
    protected void renderWidget(GuiGraphics graphics, int mx, int my, float delta) {
        final boolean lit = active && isHovered();
        hoverAnimation = approach(hoverAnimation, lit ? 1f : 0f, lit ? 18f : 8f);
        drawFace(graphics, icon, getX(), getY(), width, height, hoverAnimation, active ? 0xFF : 0x60);
    }

    static void drawFace(GuiGraphics graphics, Icon icon, int x, int y, int width, int height, float hover, int iconAlpha) {
        frame(graphics, x, y, x + width, y + height, opaque(mixRgb(FIELD, FIELD_HOVER, hover)), opaque(mixRgb(FIELD_BORDER, FIELD_BORDER_HOVER, hover)), 1);
        drawIcon(graphics, icon, x + (width - icon.width) / 2, y + (height - icon.height) / 2, withAlpha(mixRgb(0x9A9AA1, 0xFFFFFF, hover), iconAlpha));
    }

    static void drawIcon(GuiGraphics graphics, Icon icon, int x, int y, int color) {
        final float[] saved = RenderSystem.getShaderColor().clone();
        final float red = ((color >> 16) & 0xFF) / 255f;
        final float green = ((color >> 8) & 0xFF) / 255f;
        final float blue = (color & 0xFF) / 255f;
        final float alpha = ((color >>> 24) & 0xFF) / 255f;

        graphics.flush();

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShaderColor(saved[0] * red, saved[1] * green, saved[2] * blue, saved[3] * alpha);
        try {
            graphics.blit(icon.texture, x + icon.offsetX, y + icon.offsetY, 0, 0, icon.width, icon.height, icon.width, icon.height);

            graphics.flush();
        }
        finally {
            RenderSystem.setShaderColor(saved[0], saved[1], saved[2], saved[3]);
        }

    }

}