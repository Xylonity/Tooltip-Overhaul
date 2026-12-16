package dev.xylonity.tooltipoverhaul.client.util;

import dev.xylonity.tooltipoverhaul.client.frame.CustomFrameData;
import dev.xylonity.tooltipoverhaul.client.render.TooltipContext;
import dev.xylonity.tooltipoverhaul.client.style.preview.PreviewPanelDecorations;
import dev.xylonity.tooltipoverhaul.config.TooltipsConfig;
import java.util.Optional;
import net.minecraft.CrashReport;
import net.minecraft.CrashReportCategory;
import net.minecraft.ReportedException;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

public class RenderUtils {
    public static String getTooltipLayout(TooltipContext context) {
        return Optional.ofNullable(context.getFrameData()).map(CustomFrameData::getTooltipLayout).orElse(TooltipsConfig.TOOLTIP_LAYOUT);
    }

    public static boolean shouldShowCompactModName(TooltipContext context) {
        return Optional.ofNullable(context.getFrameData()).map(CustomFrameData::shouldShowCompactModName).orElse(TooltipsConfig.COMPACT_SHOW_MOD_NAME);
    }

    public static boolean hasIcon(TooltipContext context) {
        return !context.getStack().isEmpty()
            && !Optional.ofNullable(context.getFrameData()).map(CustomFrameData::shouldDisableIcon).orElse(TooltipsConfig.DISABLE_ICON);
    }

    public static boolean hasRating(TooltipContext context) {
        return !context.getStack().isEmpty()
            && Optional.ofNullable(context.getFrameData()).map(CustomFrameData::shouldShowRating).orElse(TooltipsConfig.SHOW_RATING);
    }

    public static boolean hasDividerLine(TooltipContext context) {
        return !context.getStack().isEmpty()
            && !Optional.ofNullable(context.getFrameData()).map(CustomFrameData::shouldDisableDividerLine).orElse(TooltipsConfig.DISABLE_DIVIDER_LINE);
    }

    public static boolean hasShadow(TooltipContext context) {
        return Optional.ofNullable(context.getFrameData()).map(CustomFrameData::shouldShowShadow).orElse(TooltipsConfig.SHOW_TOOLTIP_SHADOW);
    }

    public static float getIconScale(TooltipContext context) {
        float scale = Optional.ofNullable(context.getFrameData()).map(CustomFrameData::getIconSize).orElse(1.0F);
        return Float.isFinite(scale) ? Math.max(0.5F, Math.min(2.0F, scale)) : 1.0F;
    }

    public static boolean effectsBehindText(TooltipContext context) {
        return Optional.ofNullable(context.getFrameData()).map(CustomFrameData::shouldRenderEffectsBehindText).orElse(TooltipsConfig.EFFECTS_BEHIND_TEXT);
    }

    public static boolean frameBehindText(TooltipContext context) {
        String overlay = getOverlayLocation(context);
        return overlay != null && !overlay.isBlank()
            ? Optional.ofNullable(context.getFrameData()).map(CustomFrameData::shouldRenderFrameBehindText).orElse(TooltipsConfig.FRAME_BEHIND_TEXT)
            : false;
    }

    public static boolean hasVignette(TooltipContext context) {
        return Optional.ofNullable(context.getFrameData()).map(CustomFrameData::hasVignette).orElse(!TooltipsConfig.VIGNETTES.isBlank());
    }

    public static boolean shouldRender(TooltipContext context) {
        return !Optional.ofNullable(context.getFrameData()).map(CustomFrameData::shouldDisableTooltip).orElse(false);
    }

    public static boolean hasPreviewOfStack(TooltipContext context) {
        if (context.isPinned()) {
            return false;
        } else if (isComparisonActive(context)) {
            return false;
        } else {
            return !context.getStack().isEmpty() && !ItemKinds.isArmor(context.getStack())
                ? Optional.ofNullable(context.getFrameData())
                    .map(data -> data.shouldShowSecondPanel(context))
                    .orElse(ItemKinds.isTiered(context.getStack()) && TooltipsConfig.TIERED_ITEMS_RENDERER)
                : false;
        }
    }

    public static boolean hasPreviewOfArmorItem(TooltipContext context) {
        if (context.isPinned()) {
            return false;
        } else if (isComparisonActive(context)) {
            return false;
        } else {
            return ItemKinds.isArmor(context.getStack())
                ? Optional.ofNullable(context.getFrameData()).map(data -> data.shouldShowSecondPanel(context)).orElse(TooltipsConfig.ARMOR_ITEMS_RENDERER)
                : false;
        }
    }

    private static boolean isComparisonActive(TooltipContext context) {
        return EquippedContextCalculator.isComparisonRequested() && context.getOtherTooltipContext() != null;
    }

    public static int calculateSecondPanelSize(TooltipContext context, TextAxis axis) {
        return axis == TextAxis.X
            ? Optional.ofNullable(context.getFrameData()).map(CustomFrameData::getSecondPanelSizeX).orElse(TooltipsConfig.SECOND_PANEL_SIZE_X)
            : Optional.ofNullable(context.getFrameData()).map(CustomFrameData::getSecondPanelSizeY).orElse(TooltipsConfig.SECOND_PANEL_SIZE_Y);
    }

    public static String getIconAppearAnimation(TooltipContext context) {
        return !TooltipsConfig.REDUCED_MOTION && !context.isPinned()
            ? Optional.ofNullable(context.getFrameData()).map(CustomFrameData::getIconAppearAnimation).orElse(TooltipsConfig.ICON_APPEAR_ANIMATION)
            : "none";
    }

    public static float getIconRotatingSpeed(TooltipContext context) {
        return TooltipsConfig.REDUCED_MOTION
            ? 0.0F
            : Optional.ofNullable(context.getFrameData()).map(CustomFrameData::getIconRotatingSpeed).orElse(TooltipsConfig.ICON_ROTATING_SPEED);
    }

    public static String getIconBackgroundType(TooltipContext context) {
        return Optional.ofNullable(context.getFrameData()).map(CustomFrameData::getIconBackground).orElse(TooltipsConfig.ICON_BACKGROUND_TYPE);
    }

    public static String getDividerLineType(TooltipContext context) {
        return Optional.ofNullable(context.getFrameData()).map(CustomFrameData::getDividerLineType).orElse(TooltipsConfig.DIVIDER_LINE_TYPE);
    }

    public static String getEffect(TooltipContext context) {
        return Optional.ofNullable(context.getFrameData()).map(CustomFrameData::getEffect).orElse(TooltipsConfig.EFFECTS);
    }

    public static boolean usePlayerSkinInPreview(TooltipContext context) {
        return Optional.ofNullable(context.getFrameData()).map(CustomFrameData::getUsePlayerSkinInPreview).orElse(TooltipsConfig.USE_PLAYER_SKIN_IN_PREVIEW);
    }

    public static String getPreviewPanelModel(TooltipContext context) {
        return Optional.ofNullable(context.getFrameData()).map(CustomFrameData::getPreviewPanelModel).orElse(TooltipsConfig.PREVIEW_PANEL_MODEL);
    }

    public static boolean hasPreviewPanelSideTriangles(TooltipContext context) {
        return getPreviewPanelSideTriangles(context) != PreviewPanelDecorations.SideTriangles.NONE;
    }

    public static PreviewPanelDecorations.SideTriangles getPreviewPanelSideTriangles(TooltipContext context) {
        return PreviewPanelDecorations.SideTriangles.fromString(
            Optional.ofNullable(context.getFrameData()).map(CustomFrameData::getPreviewPanelSideTriangles).orElse(TooltipsConfig.PREVIEW_PANEL_SIDE_TRIANGLES)
        );
    }

    public static String getPreviewPanelCornerType(TooltipContext context) {
        return Optional.ofNullable(context.getFrameData()).map(CustomFrameData::getPreviewPanelCornerType).orElse(TooltipsConfig.PREVIEW_PANEL_CORNER_TYPE);
    }

    public static PreviewPanelDecorations.BackgroundCornerType getPreviewPanelBackgroundCornerType(TooltipContext context) {
        return PreviewPanelDecorations.BackgroundCornerType.fromString(
            Optional.ofNullable(context.getFrameData())
                .map(CustomFrameData::getPreviewPanelBackgroundCornerType)
                .orElse(TooltipsConfig.PREVIEW_PANEL_BACKGROUND_CORNER_TYPE)
        );
    }

    public static int calculatePadding(TooltipContext context, TextAxis axis) {
        if (context.getStack().isEmpty()) {
            return axis == TextAxis.X ? TooltipsConfig.NO_STACK_TOOLTIP_PADDING_X : TooltipsConfig.NO_STACK_TOOLTIP_PADDING_Y;
        } else {
            return axis == TextAxis.X
                ? Optional.ofNullable(context.getFrameData()).map(CustomFrameData::getMainPanelPaddingX).orElse(TooltipsConfig.MAIN_PANEL_PADDING_X)
                : Optional.ofNullable(context.getFrameData()).map(CustomFrameData::getMainPanelPaddingY).orElse(TooltipsConfig.MAIN_PANEL_PADDING_Y);
        }
    }

    public static int getMaxTooltipWidth(TooltipContext context) {
        return Mth.clamp(Optional.ofNullable(context.getFrameData()).map(CustomFrameData::getMaxTooltipWidth).orElse(TooltipsConfig.MAX_TOOLTIP_WIDTH), 20, 100);
    }

    public static int getMaxTooltipHeight(TooltipContext context) {
        return Mth.clamp(
            Optional.ofNullable(context.getFrameData()).map(CustomFrameData::getMaxTooltipHeight).orElse(TooltipsConfig.MAX_TOOLTIP_HEIGHT), 10, 100
        );
    }

    public static String getInnerOverlayType(TooltipContext context) {
        return Optional.ofNullable(context.getFrameData()).map(CustomFrameData::getBorderType).orElse(TooltipsConfig.DEFAULT_INNER_OVERLAY_TYPE);
    }

    public static String getInnerFrameCornerType(TooltipContext context) {
        return Optional.ofNullable(context.getFrameData()).map(CustomFrameData::getInnerFrameCornerType).orElse(TooltipsConfig.INNER_FRAME_CORNER_TYPE);
    }

    public static String getBackgroundCornerType(TooltipContext context) {
        return Optional.ofNullable(context.getFrameData()).map(CustomFrameData::getBackgroundCornerType).orElse(TooltipsConfig.BACKGROUND_CORNER_TYPE);
    }

    public static void fillBackgroundShape(
        GuiGraphicsExtractor graphics, int x0, int y0, int x1, int y1, int color, PreviewPanelDecorations.BackgroundCornerType corner
    ) {
        if (corner == PreviewPanelDecorations.BackgroundCornerType.NOTCH) {
            graphics.fill(x0, y0 + 1, x1, y1 - 1, color);
            graphics.fill(x0 + 1, y0, x1 - 1, y1, color);
            graphics.fill(x0 + 1, y0 - 1, x1 - 1, y0, color);
            graphics.fill(x0 + 1, y1, x1 - 1, y1 + 1, color);
            graphics.fill(x0 - 1, y0 + 1, x0, y1 - 1, color);
            graphics.fill(x1, y0 + 1, x1 + 1, y1 - 1, color);
        } else {
            int trim = corner == PreviewPanelDecorations.BackgroundCornerType.ROUNDED ? 1 : 0;
            graphics.fill(x0, y0, x1, y1, color);
            graphics.fill(x0 + trim, y0 - 1, x1 - trim, y0, color);
            graphics.fill(x0 + trim, y1, x1 - trim, y1 + 1, color);
            graphics.fill(x0 - 1, y0 + trim, x0, y1 - trim, color);
            graphics.fill(x1, y0 + trim, x1 + 1, y1 - trim, color);
            if (corner == PreviewPanelDecorations.BackgroundCornerType.SQUARE) {
                graphics.fill(x0 - 1, y0 - 1, x0, y0, color);
                graphics.fill(x1, y0 - 1, x1 + 1, y0, color);
                graphics.fill(x0 - 1, y1, x0, y1 + 1, color);
                graphics.fill(x1, y1, x1 + 1, y1 + 1, color);
            }
        }
    }

    public static int cornerTrim(String type) {
        return switch (type) {
            case "rounded", "bevel" -> 1;
            case "cut", "notch" -> 2;
            default -> 0;
        };
    }

    public static void applyFrameCorners(GuiGraphicsExtractor graphics, int x0, int y0, int width, int height, int topColor, int bottomColor, String type) {
        int[] cornersToApply = new int[]{0, 1, 2, 3};
        int[][] add;
        switch (type) {
            case "rounded":
                add = new int[0][];
                break;
            case "bevel":
                add = new int[][]{{1, 1}};
                break;
            case "inner":
                add = new int[][]{{1, 1}};
                break;
            case "cut":
                add = new int[][]{{1, 1}};
                break;
            case "thick":
                add = new int[][]{{1, 1}, {2, 1}, {3, 1}, {1, 2}, {2, 2}, {1, 3}};
                cornersToApply = new int[]{1};
                break;
            case "full_thick":
                add = new int[][]{{1, 1}, {2, 1}, {3, 1}, {1, 2}, {2, 2}, {1, 3}};
                break;
            case "bracket":
                add = new int[][]{{2, 2}, {3, 2}, {2, 3}};
                break;
            case "block":
                add = new int[][]{{1, 1}, {2, 1}, {1, 2}, {2, 2}};
                break;
            case "notch":
                add = new int[][]{{2, 1}, {1, 2}, {2, 2}};
                break;
            case "weld":
                add = new int[][]{{1, 1}, {2, 1}, {1, 2}};
                break;
            case "gem":
                add = new int[][]{{2, 1}, {4, 1}, {1, 2}, {3, 2}, {2, 3}, {1, 4}};
                break;
            default:
                return;
        }

        int xr = x0 + width - 1;
        int yb = y0 + height - 1;
        int[][] corners = new int[][]{{x0, y0, 1, 1}, {xr, y0, -1, 1}, {x0, yb, 1, -1}, {xr, yb, -1, -1}};

        for (int idx : cornersToApply) {
            int[] corner = corners[idx];
            int cornerX = corner[0];
            int cornerY = corner[1];
            int stepX = corner[2];
            int stepY = corner[3];
            int color = cornerY == y0 ? topColor : bottomColor;

            for (int[] pixel : add) {
                fillPixel(graphics, cornerX + pixel[0] * stepX, cornerY + pixel[1] * stepY, color);
            }
        }
    }

    private static void fillPixel(GuiGraphicsExtractor graphics, int x, int y, int color) {
        graphics.fill(x, y, x + 1, y + 1, color);
    }

    public static String getOverlayLocation(TooltipContext context) {
        return Optional.ofNullable(context.getFrameData()).map(CustomFrameData::getTextureLocation).orElse(TooltipsConfig.GLOBAL_FRAME_OVERLAY_LOCATION);
    }

    public static void renderItem(TooltipContext context, @Nullable LivingEntity entity, @Nullable Level level, ItemStack stack, int seed) {
        if (!stack.isEmpty()) {
            try {
                context.renderItem3D(stack, entity, level, seed);
            } catch (Throwable var8) {
                CrashReport crashreport = CrashReport.forThrowable(var8, "Rendering item");
                CrashReportCategory crashreportcategory = crashreport.addCategory("Item being rendered");
                crashreportcategory.setDetail("Item Type", () -> String.valueOf(stack.getItem()));
                crashreportcategory.setDetail("Item Components", () -> String.valueOf(stack.getComponents()));
                crashreportcategory.setDetail("Item Foil", () -> String.valueOf(stack.hasFoil()));
                throw new ReportedException(crashreport);
            }
        }
    }

    public static void renderFrameGradient(GuiGraphicsExtractor graphics, int x, int y, int width, int height, int c1, int c2, int c3) {
        renderFrameGradient(graphics, x, y, width, height, c1, c2, c3, 0, 0);
    }

    public static void renderFrameGradient(
        GuiGraphicsExtractor graphics, int x, int y, int width, int height, int c1, int c2, int c3, int trimTop, int trimBottom
    ) {
        int mid = height / 2;

        for (int lineX : new int[]{x, x + width - 1}) {
            gradientColumn(graphics, lineX, y, y + mid, c1, c2, trimTop, 0);
            gradientColumn(graphics, lineX, y + mid, y + height, c2, c3, 0, trimBottom);
        }
    }

    private static void gradientColumn(GuiGraphicsExtractor graphics, int x, int y0, int y1, int c0, int c1, int trimTop, int trimBottom) {
        int top = y0 + trimTop;
        int bottom = y1 - trimBottom;
        int span = y1 - y0;
        if (bottom > top && span > 0) {
            int topColor = trimTop == 0 ? c0 : ColorUtils.lerpColor(c0, c1, (float)trimTop / span);
            int bottomColor = trimBottom == 0 ? c1 : ColorUtils.lerpColor(c0, c1, (float)(span - trimBottom) / span);
            graphics.fillGradient(x, top, x + 1, bottom, topColor, bottomColor);
        }
    }
}
