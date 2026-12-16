package dev.xylonity.tooltipoverhaul.client.style.divider;

import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import dev.xylonity.tooltipoverhaul.client.layer.impl.DividerLineLayer;
import dev.xylonity.tooltipoverhaul.client.render.TooltipContext;
import dev.xylonity.tooltipoverhaul.client.render.gui.GuiMesh;
import dev.xylonity.tooltipoverhaul.client.util.ColorUtils;
import net.minecraft.world.phys.Vec2;

public class LinearDividerLine implements DividerLineLayer {
    @Override
    public void render(TooltipContext context, Vec2 position) {
        int y = (int)position.y;
        int x = (int)(position.x + context.getTooltipSize().x * 0.1F);
        int paddingX = context.getPaddingX();
        int width = (int)((int)context.getTooltipSize().x - context.getTooltipSize().x * 0.2F);
        GuiMesh buf = GuiMesh.begin(context.getGraphics(), PrimitiveTopology.QUADS);
        int baseColor = ColorUtils.getDividerLineColor(context);
        int r = baseColor >>> 16 & 0xFF;
        int g = baseColor >>> 8 & 0xFF;
        int b = baseColor & 0xFF;
        int halfWidth = width / 2;
        int centerX = x + halfWidth - paddingX;
        buf.addVertex(context.getTooltipPosition().x - paddingX, y + 1, 0.0F).setColor(r, g, b, 255);
        buf.addVertex(centerX, y + 1, 0.0F).setColor(r, g, b, 255);
        buf.addVertex(centerX, y, 0.0F).setColor(r, g, b, 255);
        buf.addVertex(context.getTooltipPosition().x - paddingX, y, 0.0F).setColor(r, g, b, 255);
        buf.addVertex(centerX, y + 1, 0.0F).setColor(r, g, b, 255);
        buf.addVertex(x + width - paddingX, y + 1, 0.0F).setColor(r, g, b, 0);
        buf.addVertex(x + width - paddingX, y, 0.0F).setColor(r, g, b, 0);
        buf.addVertex(centerX, y, 0.0F).setColor(r, g, b, 255);
        buf.submit();
    }
}
