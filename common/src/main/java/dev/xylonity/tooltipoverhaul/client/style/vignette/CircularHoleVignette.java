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

public class CircularHoleVignette implements VignetteLayer {
    private static final int SEGMENTS = 64;
    private final VignetteEntry vignetteEntry;

    public CircularHoleVignette(VignetteEntry vignetteEntry) {
        this.vignetteEntry = vignetteEntry;
    }

    @Override
    public void render(TooltipContext context, Vec2 position) {
        int positionX = (int)position.x;
        int positionY = (int)position.y;
        int tooltipWidth = (int)context.getTooltipSize().x;
        int tooltipHeight = (int)context.getTooltipSize().y;
        float anchorPositionX = positionX + PositionUtils.getVignettePosition(context, this.vignetteEntry, TextAxis.X)
            + tooltipHeight * (this.vignetteEntry.extraPositionX() / 100.0F);
        float anchorPositionY = positionY + PositionUtils.getVignettePosition(context, this.vignetteEntry, TextAxis.Y)
            + tooltipWidth * (this.vignetteEntry.extraPositionY() / 100.0F);
        float innerRadius = tooltipWidth * this.vignetteEntry.radius();
        float outerRadius = Math.max(tooltipWidth, tooltipHeight) * 1.2F;
        int color = this.vignetteEntry.color();
        context.getGraphics().pose().pushMatrix();
        context.getGraphics().pose().translate(anchorPositionX, anchorPositionY);
        GuiMesh buffer = GuiMesh.begin(context.getGraphics(), PrimitiveTopology.TRIANGLE_STRIP, GuiMesh.Blend.ADDITIVE);
        context.getGraphics().pose().popMatrix();
        int alpha = ColorUtils.alpha(color);
        int red = ColorUtils.red(color);
        int green = ColorUtils.green(color);
        int blue = ColorUtils.blue(color);

        for (int i = 0; i <= 64; i++) {
            float angle = i / 64.0F * (float) Math.PI * 2.0F;
            float cos = (float)Math.cos(angle);
            float sin = (float)Math.sin(angle);
            float innerX = cos * innerRadius;
            float innerY = sin * innerRadius;
            float outerX = cos * outerRadius;
            float outerY = sin * outerRadius;
            buffer.addVertex(outerX, outerY, 0.0F).setColor(red, green, blue, alpha);
            buffer.addVertex(innerX, innerY, 0.0F).setColor(red, green, blue, 0);
        }

        new EffectClip(context, position).draw(buffer);
    }
}
