package dev.xylonity.tooltipoverhaul.client.style.effect.internal;

import dev.xylonity.tooltipoverhaul.client.layout.TooltipLayout;
import dev.xylonity.tooltipoverhaul.client.render.TooltipContext;
import dev.xylonity.tooltipoverhaul.client.render.gui.GuiMesh;
import dev.xylonity.tooltipoverhaul.client.util.Constants;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.world.phys.Vec2;

public final class EffectClip {
    private final TooltipContext context;
    private final List<EffectClip.Rect> regions = new ArrayList<>();
    private final EffectClip.Rect bounds;

    public EffectClip(TooltipContext context, Vec2 position) {
        this.context = context;
        int x = (int)position.x;
        int y = (int)position.y;
        EffectClip.Rect main = new EffectClip.Rect(
            x - context.getPaddingX() - 1,
            y - context.getPaddingY(),
            x + (int)context.getTooltipSize().x + context.getPaddingX(),
            y + (int)context.getTooltipSize().y + context.getPaddingY()
        );
        this.add(main);
        if (context.getLayoutStyle() == TooltipLayout.Style.BADGE) {
            int iconX = x + TooltipLayout.iconX(context);
            int iconY = y + TooltipLayout.iconY(context);
            int size = Constants.getIconSize(context);
            this.addOutside(new EffectClip.Rect(iconX, iconY - 1, iconX + size, iconY), main);
            this.addOutside(new EffectClip.Rect(iconX - 1, iconY, iconX + size + 1, iconY + size), main);
            this.addOutside(new EffectClip.Rect(iconX, iconY + size, iconX + size, iconY + size + 1), main);
        }

        int left = main.left;
        int top = main.top;
        int right = main.right;
        int bottom = main.bottom;

        for (EffectClip.Rect region : this.regions) {
            left = Math.min(left, region.left);
            top = Math.min(top, region.top);
            right = Math.max(right, region.right);
            bottom = Math.max(bottom, region.bottom);
        }

        this.bounds = new EffectClip.Rect(left, top, right, bottom);
    }

    private void add(EffectClip.Rect rect) {
        if (rect.right > rect.left && rect.bottom > rect.top) {
            this.regions.add(rect);
        }
    }

    private void addOutside(EffectClip.Rect rect, EffectClip.Rect main) {
        int left = Math.max(rect.left, main.left);
        int right = Math.min(rect.right, main.right);
        int top = Math.max(rect.top, main.top);
        int bottom = Math.min(rect.bottom, main.bottom);
        if (left < right && top < bottom) {
            this.add(new EffectClip.Rect(rect.left, rect.top, rect.right, top));
            this.add(new EffectClip.Rect(rect.left, bottom, rect.right, rect.bottom));
            this.add(new EffectClip.Rect(rect.left, top, left, bottom));
            this.add(new EffectClip.Rect(right, top, rect.right, bottom));
        } else {
            this.add(rect);
        }
    }

    public int left() {
        return this.bounds.left;
    }

    public int top() {
        return this.bounds.top;
    }

    public int width() {
        return this.bounds.right - this.bounds.left;
    }

    public int height() {
        return this.bounds.bottom - this.bounds.top;
    }

    public boolean hasExtension() {
        return this.regions.size() > 1;
    }

    public List<ScreenRectangle> screenRegions(TooltipContext context) {
        List<ScreenRectangle> rectangles = new ArrayList<>(this.regions.size());

        for (EffectClip.Rect region : this.regions) {
            rectangles.add(
                new ScreenRectangle(region.left, region.top, region.right - region.left, region.bottom - region.top)
                    .transformAxisAligned(context.getGraphics().pose())
            );
        }

        return rectangles;
    }

    public void draw(GuiMesh mesh) {
        if (!mesh.isEmpty()) {
            for (ScreenRectangle region : this.screenRegions(this.context)) {
                mesh.submit(region);
            }
        }
    }

    private record Rect(int left, int top, int right, int bottom) {
    }
}
