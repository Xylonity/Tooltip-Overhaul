package dev.xylonity.tooltipoverhaul.client.style.vignette;

import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import dev.xylonity.tooltipoverhaul.client.layer.impl.VignetteLayer;
import dev.xylonity.tooltipoverhaul.client.render.TooltipContext;
import dev.xylonity.tooltipoverhaul.client.render.gui.GuiMesh;
import dev.xylonity.tooltipoverhaul.client.style.effect.internal.EffectClip;
import dev.xylonity.tooltipoverhaul.client.style.vignette.parser.VignetteEntry;
import dev.xylonity.tooltipoverhaul.client.util.ColorUtils;
import net.minecraft.world.phys.Vec2;

public final class LinearVignette implements VignetteLayer {
    private final VignetteEntry entry;

    public LinearVignette(VignetteEntry entry) {
        this.entry = entry;
    }

    @Override
    public void render(TooltipContext context, Vec2 position) {
        float width = context.getTooltipSize().x;
        float height = context.getTooltipSize().y;
        if (Float.isFinite(this.entry.radius()) && !(this.entry.radius() <= 0.0F)) {
            float left = position.x - context.getPaddingX() - 1.0F;
            float top = position.y - context.getPaddingY();
            float right = position.x + width + context.getPaddingX();
            float bottom = position.y + height + context.getPaddingY();
            float offsetX = height * this.entry.extraPositionX() / 100.0F;
            float offsetY = width * this.entry.extraPositionY() / 100.0F;
            EffectClip clip = new EffectClip(context, position);
            float x0 = clip.left() + offsetX;
            float x1 = clip.left() + clip.width() + offsetX;
            float y0 = clip.top() + offsetY;
            float y1 = clip.top() + clip.height() + offsetY;
            GuiMesh buffer = GuiMesh.begin(context.getGraphics(), PrimitiveTopology.QUADS, GuiMesh.Blend.TRANSLUCENT);
            String anchor = this.entry.position();
            int alpha = ColorUtils.alpha(this.entry.color());
            float depthY = Math.min(bottom - top, (bottom - top) * this.entry.radius());
            float depthX = Math.min(right - left, (right - left) * this.entry.radius());
            if (anchor.startsWith("top") || anchor.equals("middle")) {
                float edge = top + offsetY;
                this.vertical(buffer, x0, x1, y0, edge, alpha);
                this.vertical(buffer, x0, x1, edge, edge + depthY, 0);
            }

            if (anchor.startsWith("bottom") || anchor.equals("middle")) {
                float edge = bottom + offsetY;
                this.vertical(buffer, x0, x1, y1, edge, alpha);
                this.vertical(buffer, x0, x1, edge, edge - depthY, 0);
            }

            if (anchor.equals("left")) {
                float edge = left + offsetX;
                this.horizontal(buffer, y0, y1, x0, edge, alpha);
                this.horizontal(buffer, y0, y1, edge, edge + depthX, 0);
            }

            if (anchor.equals("right")) {
                float edge = right + offsetX;
                this.horizontal(buffer, y0, y1, x1, edge, alpha);
                this.horizontal(buffer, y0, y1, edge, edge - depthX, 0);
            }

            clip.draw(buffer);
        }
    }

    private void vertical(GuiMesh buffer, float x0, float x1, float edgeY, float innerY, int innerAlpha) {
        int alpha = ColorUtils.alpha(this.entry.color());
        this.vertex(buffer, x0, edgeY, alpha);
        this.vertex(buffer, x0, innerY, innerAlpha);
        this.vertex(buffer, x1, innerY, innerAlpha);
        this.vertex(buffer, x1, edgeY, alpha);
    }

    private void horizontal(GuiMesh buffer, float y0, float y1, float edgeX, float innerX, int innerAlpha) {
        int alpha = ColorUtils.alpha(this.entry.color());
        this.vertex(buffer, edgeX, y0, alpha);
        this.vertex(buffer, innerX, y0, innerAlpha);
        this.vertex(buffer, innerX, y1, innerAlpha);
        this.vertex(buffer, edgeX, y1, alpha);
    }

    private void vertex(GuiMesh buffer, float x, float y, int alpha) {
        buffer.addVertex(x, y, 0.0F)
            .setColor(ColorUtils.red(this.entry.color()), ColorUtils.green(this.entry.color()), ColorUtils.blue(this.entry.color()), alpha);
    }
}
