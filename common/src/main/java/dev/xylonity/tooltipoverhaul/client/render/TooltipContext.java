package dev.xylonity.tooltipoverhaul.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.PoseStack.Pose;
import com.mojang.math.Axis;
import dev.xylonity.tooltipoverhaul.client.frame.CustomFrameData;
import dev.xylonity.tooltipoverhaul.client.frame.CustomFrameManager;
import dev.xylonity.tooltipoverhaul.client.layer.ITooltipLayer;
import dev.xylonity.tooltipoverhaul.client.layer.LayerDepth;
import dev.xylonity.tooltipoverhaul.client.layout.FloatingLayout;
import dev.xylonity.tooltipoverhaul.client.layout.TooltipLayout;
import dev.xylonity.tooltipoverhaul.client.layout.TooltipPositionCalculator;
import dev.xylonity.tooltipoverhaul.client.layout.TooltipSizeCalculator;
import dev.xylonity.tooltipoverhaul.client.render.gui.Gui3D;
import dev.xylonity.tooltipoverhaul.client.util.ModNameUtils;
import dev.xylonity.tooltipoverhaul.client.util.RenderUtils;
import dev.xylonity.tooltipoverhaul.client.util.TextAxis;
import dev.xylonity.tooltipoverhaul.client.util.TextUtils;
import dev.xylonity.tooltipoverhaul.config.TooltipsConfig;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTextTooltip;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipPositioner;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec2;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3x2f;
import org.joml.Matrix3x2fStack;
import org.joml.Matrix3x2fc;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;

public class TooltipContext {
    private boolean pinned;
    private final GuiGraphicsExtractor graphics;
    private final Font font;
    private List<ClientTooltipComponent> components;
    private final int mouseX;
    private final int mouseY;
    private final int screenWidth;
    private final int screenHeight;
    private final ClientTooltipPositioner tooltipPositioner;
    private final ItemStack stack;
    private Vec2 tooltipSize;
    private Vec2 tooltipPosition;
    private FloatingLayout floatingLayout;
    private LayerDepth layerDepth;
    private List<ITooltipLayer> layers;
    @Nullable
    private final CustomFrameData frameData;
    private final boolean isMainTooltip;
    private final boolean isEmptyTooltip;
    private final boolean hasIcon;
    private final TooltipLayout.Style layoutStyle;
    private final String compactModName;
    private final boolean hasDividerLine;
    private final int paddingX;
    private final int paddingY;
    private final TooltipPositionCalculator positionCalculator;
    private final TooltipSizeCalculator sizeCalculator;
    private static final long START_TIME = System.currentTimeMillis();
    @Nullable
    private TooltipContext otherTooltipContext = null;
    private final PoseStack pose3D = new PoseStack();
    private final List<TooltipContext.Deferred> deferred = new ArrayList<>();
    private final float viewOffsetX;
    private final float viewOffsetY;

    public TooltipContext(
        GuiGraphicsExtractor graphics,
        Font font,
        List<ClientTooltipComponent> components,
        int mouseX,
        int mouseY,
        int screenWidth,
        int screenHeight,
        ClientTooltipPositioner tooltipPositioner,
        @NotNull ItemStack stack,
        boolean isMainTooltip
    ) {
        this.graphics = graphics;
        Matrix3x2fc base = graphics.pose();
        this.anchorPose3D();
        this.viewOffsetX = base.m20();
        this.viewOffsetY = base.m21();
        this.font = font;
        List<ClientTooltipComponent> resolvedComponents = ModNameUtils.appendModName(components, stack);
        resolvedComponents = TextUtils.appendDurability(resolvedComponents, stack);
        resolvedComponents = TextUtils.appendRegistryName(resolvedComponents, stack);
        this.mouseX = mouseX;
        this.mouseY = mouseY;
        this.screenWidth = screenWidth;
        this.screenHeight = screenHeight;
        this.tooltipPositioner = tooltipPositioner;
        this.stack = stack;
        this.isMainTooltip = isMainTooltip;
        this.frameData = CustomFrameManager.of(stack).orElse(null);
        this.isEmptyTooltip = stack.isEmpty();
        this.hasIcon = RenderUtils.hasIcon(this);
        this.layoutStyle = TooltipLayout.resolveStyle(
            RenderUtils.getTooltipLayout(this),
            this.hasIcon,
            !stack.isEmpty() && !resolvedComponents.isEmpty() && resolvedComponents.get(0) instanceof ClientTextTooltip
        );
        this.compactModName = this.layoutStyle == TooltipLayout.Style.COMPACT && RenderUtils.shouldShowCompactModName(this)
            ? ModNameUtils.getModName(stack)
            : "";
        this.components = this.compactModName.isEmpty() ? resolvedComponents : ModNameUtils.removeTrailingModName(resolvedComponents, this.compactModName);
        this.hasDividerLine = RenderUtils.hasDividerLine(this);
        this.paddingX = RenderUtils.calculatePadding(this, TextAxis.X);
        this.paddingY = RenderUtils.calculatePadding(this, TextAxis.Y);
        this.positionCalculator = new TooltipPositionCalculator(this);
        this.sizeCalculator = new TooltipSizeCalculator(this);
        int maxWidthPercent = RenderUtils.getMaxTooltipWidth(this);
        if (maxWidthPercent < 100) {
            int maxWidth = screenWidth * maxWidthPercent / 100 - this.paddingX * 2;
            this.components = TextUtils.wrapToWidth(this.components, font, maxWidth - TooltipLayout.titleInset(this), maxWidth);
        }
    }

    public boolean isPinned() {
        return this.pinned;
    }

    public void setPinned(boolean value) {
        this.pinned = value;
        this.floatingLayout = null;
    }

    public GuiGraphicsExtractor getGraphics() {
        return this.graphics;
    }

    public Font getFont() {
        return this.font;
    }

    public List<ClientTooltipComponent> getComponents() {
        return this.components;
    }

    public String getCompactModName() {
        return this.compactModName;
    }

    public int getMouseX() {
        return this.mouseX;
    }

    public int getMouseY() {
        return this.mouseY;
    }

    public int getScreenWidth() {
        return this.screenWidth;
    }

    public int getScreenHeight() {
        return this.screenHeight;
    }

    public ClientTooltipPositioner getTooltipPositioner() {
        return this.tooltipPositioner;
    }

    public ItemStack getStack() {
        return this.stack;
    }

    public boolean isMainTooltip() {
        return this.isMainTooltip;
    }

    public void setTooltipSize(Vec2 tooltipSize) {
        this.tooltipSize = tooltipSize;
        this.floatingLayout = null;
    }

    public Vec2 getTooltipSize() {
        return this.tooltipSize;
    }

    public void setTooltipPosition(Vec2 tooltipPosition) {
        this.tooltipPosition = tooltipPosition;
        this.floatingLayout = null;
    }

    public void setLayerDepth(LayerDepth layerDepth) {
        this.layerDepth = layerDepth;
    }

    public LayerDepth getLayerDepth() {
        return this.layerDepth;
    }

    public Vec2 getTooltipPosition() {
        return this.tooltipPosition;
    }

    public void setTooltipLayers(List<ITooltipLayer> layers) {
        this.layers = layers;
    }

    public List<ITooltipLayer> getTooltipLayers() {
        return this.layers;
    }

    public boolean isEmptyTooltip() {
        return this.isEmptyTooltip;
    }

    public boolean hasIcon() {
        return this.hasIcon;
    }

    public TooltipLayout.Style getLayoutStyle() {
        return this.layoutStyle;
    }

    public FloatingLayout getFloatingLayout() {
        if (this.floatingLayout == null) {
            this.floatingLayout = FloatingLayout.create(this);
        }

        return this.floatingLayout;
    }

    public boolean hasDividerLine() {
        return this.hasDividerLine;
    }

    public long getStartTime() {
        return START_TIME;
    }

    public int getPaddingX() {
        return this.paddingX;
    }

    public int getPaddingY() {
        return this.paddingY;
    }

    public TooltipPositionCalculator getPositionCalculator() {
        return this.positionCalculator;
    }

    public TooltipSizeCalculator getSizeCalculator() {
        return this.sizeCalculator;
    }

    @Nullable
    public CustomFrameData getFrameData() {
        return this.frameData;
    }

    public void setOtherTooltipContext(@Nullable TooltipContext otherTooltipContext) {
        this.otherTooltipContext = otherTooltipContext;
        this.floatingLayout = null;
    }

    @Nullable
    public TooltipContext getOtherTooltipContext() {
        return this.otherTooltipContext;
    }

    public Matrix3x2fStack getPose() {
        return this.graphics.pose();
    }

    public Matrix4fc getPose3D() {
        return this.pose3D.last().pose();
    }

    public float getViewOffsetX() {
        return this.viewOffsetX;
    }

    public float getViewOffsetY() {
        return this.viewOffsetY;
    }

    public void anchorPose3D() {
        Matrix3x2fc base = this.graphics.pose();
        Pose current = this.pose3D.last();
        current.setIdentity();
        current.pose().set(base.m00(), base.m01(), 0.0F, 0.0F, base.m10(), base.m11(), 0.0F, 0.0F, 0.0F, 0.0F, 1.0F, 0.0F, base.m20(), base.m21(), 0.0F, 1.0F);
    }

    public void pushPose() {
        this.graphics.pose().pushMatrix();
        this.pose3D.pushPose();
    }

    public void popPose() {
        this.pose3D.popPose();
        this.graphics.pose().popMatrix();
    }

    public void push(Runnable r) {
        this.pushPose();

        try {
            r.run();
        } finally {
            this.popPose();
        }
    }

    public void enableScissor(int x0, int y0, int x1, int y1) {
        this.graphics.enableScissor(x0, y0, x1, y1);
    }

    public void disableScissor() {
        this.graphics.disableScissor();
    }

    public void translate(float x, float y, float z) {
        this.graphics.pose().translate(x, y);
        this.pose3D.translate(x, y, 0.0F);
    }

    public void scale(float x, float y, float z) {
        this.graphics.pose().scale(x, y);
        this.pose3D.scale(x, y, z);
    }

    public void multiply(Axis axis, float degrees) {
        this.pose3D.mulPose(axis.rotationDegrees(degrees));
        if (axis == Axis.ZP) {
            this.graphics.pose().rotate((float)Math.toRadians(degrees));
        } else if (axis == Axis.ZN) {
            this.graphics.pose().rotate((float)(-Math.toRadians(degrees)));
        }
    }

    public void defer(LayerDepth depth, Runnable task) {
        this.deferred.add(new TooltipContext.Deferred(depth.getZ(), new Matrix3x2f(this.graphics.pose()), task));
    }

    public void runDeferred(int belowDepth) {
        if (!this.deferred.isEmpty()) {
            Iterator<TooltipContext.Deferred> iterator = this.deferred.iterator();

            while (iterator.hasNext()) {
                TooltipContext.Deferred task = iterator.next();
                if (task.depth < belowDepth) {
                    iterator.remove();
                    this.graphics.pose().pushMatrix();

                    try {
                        this.graphics.pose().set(task.pose);
                        task.task.run();
                    } finally {
                        this.graphics.pose().popMatrix();
                    }
                }
            }
        }
    }

    public void renderItem3D(ItemStack stack, @Nullable LivingEntity owner, @Nullable Level level, int seed) {
        Gui3D.item(this.graphics, new Matrix4f(this.getPose3D()), stack, owner, level, seed);
    }

    private record Deferred(int depth, Matrix3x2f pose, Runnable task) {
    }
}
