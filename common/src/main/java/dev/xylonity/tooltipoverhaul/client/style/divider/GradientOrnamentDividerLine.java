package dev.xylonity.tooltipoverhaul.client.style.divider;

import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import dev.xylonity.tooltipoverhaul.client.layer.impl.DividerLineLayer;
import dev.xylonity.tooltipoverhaul.client.render.TooltipContext;
import dev.xylonity.tooltipoverhaul.client.render.gui.GuiMesh;
import dev.xylonity.tooltipoverhaul.client.util.ColorUtils;
import net.minecraft.world.phys.Vec2;

public final class GradientOrnamentDividerLine implements DividerLineLayer {
    @Override
    public void render(TooltipContext context, Vec2 position) {
        int width = Math.max(0, (int)context.getTooltipSize().x - context.getPaddingX() * 2);
        int left = (int)position.x;
        int right = left + width;
        int y = (int)position.y;
        int center = left + width / 2;
        int color = ColorUtils.getDividerLineColor(context);
        int red = color >>> 16 & 0xFF;
        int green = color >>> 8 & 0xFF;
        int blue = color & 0xFF;
        int alpha = color >>> 24 & 0xFF;
        if (width < 9) {
            context.getGraphics().fill(left, y, right, y + 1, color);
        } else {
            GuiMesh buffer = GuiMesh.begin(context.getGraphics(), PrimitiveTopology.QUADS);
            buffer.addVertex(left, y + 1, 0.0F).setColor(red, green, blue, 0);
            buffer.addVertex(center - 3, y + 1, 0.0F).setColor(red, green, blue, alpha);
            buffer.addVertex(center - 3, y, 0.0F).setColor(red, green, blue, alpha);
            buffer.addVertex(left, y, 0.0F).setColor(red, green, blue, 0);
            buffer.addVertex(center + 4, y + 1, 0.0F).setColor(red, green, blue, alpha);
            buffer.addVertex(right, y + 1, 0.0F).setColor(red, green, blue, 0);
            buffer.addVertex(right, y, 0.0F).setColor(red, green, blue, 0);
            buffer.addVertex(center + 4, y, 0.0F).setColor(red, green, blue, alpha);
            buffer.submit();
            context.getGraphics().fill(center - 1, y, center + 2, y + 1, color);
            context.getGraphics().fill(center, y - 1, center + 1, y, color);
            context.getGraphics().fill(center, y + 1, center + 1, y + 2, color);
        }
    }
}
