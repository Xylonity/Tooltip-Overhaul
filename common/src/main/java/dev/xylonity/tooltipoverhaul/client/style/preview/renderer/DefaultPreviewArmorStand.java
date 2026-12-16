package dev.xylonity.tooltipoverhaul.client.style.preview.renderer;

import com.mojang.math.Axis;
import dev.xylonity.tooltipoverhaul.client.layer.impl.PreviewRendererLayer;
import dev.xylonity.tooltipoverhaul.client.render.TooltipContext;
import dev.xylonity.tooltipoverhaul.client.render.gui.Gui3D;
import dev.xylonity.tooltipoverhaul.client.util.AnimationUtils;
import dev.xylonity.tooltipoverhaul.client.util.ItemKinds;
import dev.xylonity.tooltipoverhaul.client.util.RenderUtils;
import dev.xylonity.tooltipoverhaul.client.util.TextAxis;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec2;
import org.joml.Matrix4f;

public class DefaultPreviewArmorStand implements PreviewRendererLayer {

    @Override
    public void render(TooltipContext context, Vec2 startPosition, Vec2 endPosition) {

        int sizeX = RenderUtils.calculateSecondPanelSize(context, TextAxis.X);
        int sizeY = RenderUtils.calculateSecondPanelSize(context, TextAxis.Y);
        int y0 = (int) startPosition.y;
        int x1 = (int) endPosition.x;

        final EquipmentSlot slot = ItemKinds.equipmentSlot(context.getStack());
        if (slot == null || !ItemKinds.isArmor(context.getStack())) {
            return;
        }

        final Minecraft minecraft = Minecraft.getInstance();

        // Without a loaded level the armor stand entity doesnt exist, so the armor piece itself is drawn as a flat icon instead
        if (minecraft.level == null) {
            final float iconScale = Math.min(sizeX, sizeY) / 20f;
            context.translate(x1 + sizeX / 2f + 2 - 8 * iconScale, y0 + sizeY / 2f - 8 * iconScale, 0);
            context.scale(iconScale, iconScale, 1f);
            context.getGraphics().item(context.getStack(), 0, 0);
            return;
        }

        context.translate((x1 + sizeX / 2f + 2), (y0 + sizeY / 1.15f) + 2, 0);

        context.multiply(Axis.XP, -30);
        context.multiply(Axis.YP, -45);

        context.multiply(Axis.YP, (((System.currentTimeMillis() - context.getStartTime()) / 20f) % 360) * AnimationUtils.getSecondPanelRendererSpeed(context));

        final float scale = Math.min(sizeX, sizeY / 2f) / 1.25f;

        context.scale(-scale, -scale, scale);

        final ArmorStand armorStand = PreviewEntityCache.armorStand(minecraft.level);

        armorStand.setItemSlot(slot, context.getStack());

        try {
            Gui3D.entity(context.getGraphics(), new Matrix4f(context.getPose3D()), armorStand, -1, -0.2f, -1, 1, 2.2f, 1);
        }
        finally {
            armorStand.setItemSlot(slot, ItemStack.EMPTY);
        }

    }

}
