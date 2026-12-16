package dev.xylonity.tooltipoverhaul.client.screen.config;

import dev.xylonity.tooltipoverhaul.TooltipOverhaul;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.Button.OnPress;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

final class ConfigIconButton extends Button {
    private final ConfigIconButton.Icon icon;
    private final int accent;

    ConfigIconButton(int x, int y, int width, ConfigIconButton.Icon icon, Component label, OnPress action, int accent) {
        super(x, y, width, 18, label, action, DEFAULT_NARRATION);
        this.icon = icon;
        this.accent = accent;
        this.setTooltip(Tooltip.create(label));
    }

    protected void extractContents(GuiGraphicsExtractor graphics, int mx, int my, float delta) {
        ConfigScreenStyle.drawCard(
            graphics,
            this.getX(),
            this.getY(),
            this.getX() + this.width,
            this.getY() + this.height,
            this.isHoveredOrFocused() ? -14408661 : -15329768,
            ConfigScreenStyle.buttonBorder(this.accent, this.isHoveredOrFocused() ? 1.0F : 0.0F)
        );
        int x = this.getX() + (this.width - this.icon.width) / 2;
        int y = this.getY() + (this.height - this.icon.height) / 2;
        int color = !this.active ? -11184803 : (this.isHoveredOrFocused() ? this.accent : -3750192);
        drawIcon(graphics, this.icon, x, y, color);
    }

    static void drawIcon(GuiGraphicsExtractor graphics, ConfigIconButton.Icon icon, int x, int y, int color) {
        graphics.blit(
            RenderPipelines.GUI_TEXTURED, icon.texture, x + icon.offsetX, y + icon.offsetY, 0.0F, 0.0F, icon.width, icon.height, icon.width, icon.height, color
        );
    }

    static void drawDiamond(GuiGraphicsExtractor graphics, int cx, int cy, int color) {
        for (int row = -3; row <= 3; row++) {
            int half = 3 - Math.abs(row);
            graphics.fill(cx - half, cy + row, cx + half + 1, cy + row + 1, color);
        }
    }

    static enum Icon {
        ADD("icon_add", 9, 9),
        ALIGN("icon_align", 9, 9),
        COPY("icon_copy", 9, 9),
        EXPAND("icon_expand", 9, 9),
        MENU("icon_menu", 9, 9, 1, 1),
        PLAY("icon_play", 9, 9, 1, 1),
        QUESTION("icon_question", 9, 9),
        REPEAT("icon_repeat", 9, 11, 1, 1),
        RESIZE_PANEL("icon_resize_panel", 11, 9),
        SEARCH("icon_search", 9, 9),
        TEMPLATES("icon_templates", 9, 9),
        TRASH("icon_trash", 9, 9);

        final Identifier texture;
        final int width;
        final int height;
        final int offsetX;
        final int offsetY;

        private Icon(String name, int width, int height) {
            this(name, width, height, 0, 0);
        }

        private Icon(String name, int width, int height, int offsetX, int offsetY) {
            this.texture = name == null ? null : TooltipOverhaul.pathOf("textures/gui/" + name + ".png");
            this.width = width;
            this.height = height;
            this.offsetX = offsetX;
            this.offsetY = offsetY;
        }
    }
}
