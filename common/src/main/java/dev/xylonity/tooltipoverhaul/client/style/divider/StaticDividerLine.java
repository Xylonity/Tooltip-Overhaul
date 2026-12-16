package dev.xylonity.tooltipoverhaul.client.style.divider;

import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import dev.xylonity.tooltipoverhaul.client.layer.impl.DividerLineLayer;
import dev.xylonity.tooltipoverhaul.client.render.TooltipContext;
import dev.xylonity.tooltipoverhaul.client.render.gui.GuiMesh;
import dev.xylonity.tooltipoverhaul.client.util.ColorUtils;
import net.minecraft.world.phys.Vec2;

public class StaticDividerLine implements DividerLineLayer {
    @Override
    public void render(TooltipContext context, Vec2 position) {
        int y = (int)position.y;
        int x = (int)position.x;
        int paddingX = context.getPaddingX();
        int width = (int)context.getTooltipSize().x;
        GuiMesh buf = GuiMesh.begin(context.getGraphics(), PrimitiveTopology.QUADS);
        int baseColor = ColorUtils.getDividerLineColor(context);
        int r = baseColor >>> 16 & 0xFF;
        int g = baseColor >>> 8 & 0xFF;
        int b = baseColor & 0xFF;
        buf.addVertex(x - paddingX - 2, y + 1, 0.0F).setColor(r, g, b, 255);
        buf.addVertex(x + width - paddingX + 1, y + 1, 0.0F).setColor(r, g, b, 255);
        buf.addVertex(x + width - paddingX + 1, y, 0.0F).setColor(r, g, b, 255);
        buf.addVertex(x - paddingX - 2, y, 0.0F).setColor(r, g, b, 255);
        buf.submit();
    }
}
