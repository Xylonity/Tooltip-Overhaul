package dev.xylonity.tooltipoverhaul.client.style.vignette;

import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import dev.xylonity.tooltipoverhaul.client.layer.impl.VignetteLayer;
import dev.xylonity.tooltipoverhaul.client.render.TooltipContext;
import dev.xylonity.tooltipoverhaul.client.render.gui.GuiMesh;
import dev.xylonity.tooltipoverhaul.client.style.effect.internal.EffectClip;
import dev.xylonity.tooltipoverhaul.client.style.vignette.parser.VignetteEntry;
import dev.xylonity.tooltipoverhaul.client.util.ColorUtils;
import dev.xylonity.tooltipoverhaul.client.util.PositionUtils;
import dev.xylonity.tooltipoverhaul.client.util.TextAxis;
import net.minecraft.world.phys.Vec2;

public final class ShapedVignette implements VignetteLayer {
    private final VignetteEntry entry;

    public ShapedVignette(VignetteEntry entry) {
        this.entry = entry;
    }

    @Override
    public void render(TooltipContext context, Vec2 position) {
        float width = context.getTooltipSize().x;
        float height = context.getTooltipSize().y;
        float radius = width * this.entry.radius();
        if (Float.isFinite(radius) && !(radius <= 0.0F)) {
            float x = position.x + PositionUtils.getVignettePosition(context, this.entry, TextAxis.X) + height * this.entry.extraPositionX() / 100.0F;
            float y = position.y + PositionUtils.getVignettePosition(context, this.entry, TextAxis.Y) + width * this.entry.extraPositionY() / 100.0F;
            context.getGraphics().pose().pushMatrix();
            context.getGraphics().pose().translate(x, y);
            GuiMesh buffer = GuiMesh.begin(context.getGraphics(), PrimitiveTopology.QUADS, GuiMesh.Blend.TRANSLUCENT);
            context.getGraphics().pose().popMatrix();
            if (this.entry.type().equals("ring")) {
                this.band(buffer, radius, 0.6F, 0.8F, 0, ColorUtils.alpha(this.entry.color()));
                this.band(buffer, radius, 0.8F, 1.0F, ColorUtils.alpha(this.entry.color()), 0);
            } else {
                this.band(buffer, radius, 0.0F, 1.0F, ColorUtils.alpha(this.entry.color()), 0);
            }

            new EffectClip(context, position).draw(buffer);
        }
    }

    private void band(GuiMesh buffer, float radius, float inner, float outer, int innerAlpha, int outerAlpha) {
        int segments = this.entry.type().equals("diamond") ? 4 : 64;
        float aspect = this.entry.type().equals("ellipse") ? 0.5F : 1.0F;

        for (int i = 0; i < segments; i++) {
            double from = i * Math.PI * 2.0 / segments;
            double to = (i + 1) * Math.PI * 2.0 / segments;
            float ax = (float)Math.cos(from) * radius;
            float ay = (float)Math.sin(from) * radius * aspect;
            float bx = (float)Math.cos(to) * radius;
            float by = (float)Math.sin(to) * radius * aspect;
            this.vertex(buffer, ax * inner, ay * inner, innerAlpha);
            this.vertex(buffer, ax * outer, ay * outer, outerAlpha);
            this.vertex(buffer, bx * outer, by * outer, outerAlpha);
            this.vertex(buffer, bx * inner, by * inner, innerAlpha);
        }
    }

    private void vertex(GuiMesh buffer, float x, float y, int alpha) {
        buffer.addVertex(x, y, 0.0F)
            .setColor(ColorUtils.red(this.entry.color()), ColorUtils.green(this.entry.color()), ColorUtils.blue(this.entry.color()), alpha);
    }
}
