package dev.xylonity.tooltipoverhaul.client.style.text;

import dev.xylonity.tooltipoverhaul.client.layer.LayerDepth;
import dev.xylonity.tooltipoverhaul.client.layer.impl.TextLayer;
import dev.xylonity.tooltipoverhaul.client.layout.TooltipLayout;
import dev.xylonity.tooltipoverhaul.client.render.TooltipContext;
import dev.xylonity.tooltipoverhaul.client.util.ColorUtils;
import dev.xylonity.tooltipoverhaul.client.util.Constants;
import dev.xylonity.tooltipoverhaul.client.util.PositionUtils;
import dev.xylonity.tooltipoverhaul.client.util.RenderUtils;
import dev.xylonity.tooltipoverhaul.client.util.TextUtils;
import dev.xylonity.tooltipoverhaul.client.util.TooltipScrollState;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTextTooltip;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec2;

public class DefaultText implements TextLayer {
    private final LayerDepth depth;

    public DefaultText() {
        this(LayerDepth.TEXT);
    }

    public DefaultText(LayerDepth depth) {
        this.depth = depth;
    }

    @Override
    public LayerDepth getLayerDepth() {
        return this.depth;
    }

    @Override
    public void render(TooltipContext context, Vec2 position) {
        List<ClientTooltipComponent> components = context.getComponents();
        Font font = context.getFont();
        GuiGraphicsExtractor graphics = context.getGraphics();
        boolean hasIcon = TooltipLayout.hasHeaderIcon(context);
        boolean hasDividerLine = context.hasDividerLine();
        boolean hasRating = RenderUtils.hasRating(context);
        int paddingX = context.getPaddingX();
        int paddingY = context.getPaddingY();
        int x = (int)(position.x + paddingX);
        int y = (int)(position.y + paddingY + 1.0F);
        boolean treatFirstAsTitle = !components.isEmpty() && components.get(0) instanceof ClientTextTooltip;
        int startIndex = treatFirstAsTitle ? 1 : 0;
        if (treatFirstAsTitle && context.getLayoutStyle() == TooltipLayout.Style.COMPACT) {
            ClientTooltipComponent title = components.get(0);
            int titleX = x + TooltipLayout.titleInset(context);
            int titleY = y + (TooltipLayout.headerHeight(context) - title.getHeight(font)) / 2;
            title.extractText(graphics, font, titleX + this.computeTitleAlignment(context, title, titleX), titleY);
            this.renderCompactFooter(context, position);
            y = (int)position.y + TooltipLayout.compactBodyTop(context);
        } else if (treatFirstAsTitle) {
            ClientTooltipComponent titleComponent = components.get(0);
            if (titleComponent != null) {
                int extraX = hasIcon ? TooltipLayout.titleInset(context) : 0;
                int textBlockHeight = titleComponent.getHeight(font) + TooltipLayout.ratingHeight(context);
                int titleY = hasIcon ? y + (TooltipLayout.headerHeight(context) - textBlockHeight) / 2 : y;
                titleComponent.extractText(graphics, font, x + extraX + this.computeTitleAlignment(context, titleComponent, x + extraX), titleY);
                if (hasRating) {
                    Component rating = TextUtils.getRatingText(context);
                    context.getGraphics()
                        .text(
                            font,
                            rating,
                            x + extraX + this.computeRatingAlignment(context, rating, x + extraX),
                            titleY + titleComponent.getHeight(font),
                            -1188234,
                            false
                        );
                }

                y += hasIcon ? TooltipLayout.headerHeight(context) - 2 : textBlockHeight;
            }

            if (hasIcon) {
                y += Constants.getIconTitleSeparation(context);
            }

            if (hasDividerLine && components.size() > 1) {
                if (hasIcon) {
                    y += Constants.getDividerLineFullPadding(context);
                } else {
                    y += Constants.getDividerLineFullPadding(context);
                }
            }
        }

        int contentStartY = y;
        int contentBottom = (int)(position.y + context.getTooltipSize().y) - paddingY - TooltipLayout.footerHeight(context);
        int contentRight = (int)position.x + (int)context.getTooltipSize().x - paddingX;
        boolean scrolling = TooltipScrollState.isIsActive();
        if (scrolling) {
            graphics.enableScissor(x, contentStartY, contentRight, contentBottom);
            y -= TooltipScrollState.getScroll();
        }

        int contentWidth = contentRight - x;
        int contentHeight = Math.max(0, contentBottom - contentStartY);

        try {
            for (int i = startIndex; i < components.size(); i++) {
                ClientTooltipComponent component = components.get(i);
                if (!scrolling || y + component.getHeight(font) >= contentStartY && y <= contentBottom) {
                    if (!(component instanceof ClientTextTooltip)) {
                        int componentY = y;
                        context.defer(LayerDepth.CUSTOM_COMPONENT, () -> {
                            if (scrolling) {
                                graphics.enableScissor(x, contentStartY, contentRight, contentBottom);
                            }

                            try {
                                component.extractText(graphics, font, x, componentY);
                                component.extractImage(font, x, componentY, contentWidth, contentHeight, graphics);
                            } finally {
                                if (scrolling) {
                                    graphics.disableScissor();
                                }
                            }
                        });
                    } else {
                        component.extractText(graphics, font, x, y);
                        component.extractImage(font, x, y, contentWidth, contentHeight, graphics);
                    }
                }

                y += component.getHeight(font);
            }
        } finally {
            if (scrolling) {
                graphics.disableScissor();
            }
        }
    }

    private void renderCompactFooter(TooltipContext context, Vec2 position) {
        if (TooltipLayout.footerHeight(context) != 0) {
            Font font = context.getFont();
            GuiGraphicsExtractor graphics = context.getGraphics();
            int x = (int)(position.x + context.getPaddingX());
            int right = (int)(position.x + context.getTooltipSize().x) - context.getPaddingX();
            int y = (int)(position.y + context.getTooltipSize().y) - context.getPaddingY() - TooltipLayout.footerTextHeight(context) + 2;
            int availableWidth = right - x;
            if (RenderUtils.hasRating(context)) {
                Component rating = TextUtils.getRatingText(context);
                int ratingX = right - font.width(rating);
                graphics.text(font, rating, ratingX, y, -1188234, false);
                availableWidth = ratingX - x - TooltipLayout.footerTextGap();
            }

            String name = context.getCompactModName();
            if (!name.isEmpty() && availableWidth > 0) {
                if (font.width(name) > availableWidth) {
                    String ellipsis = "…";
                    int ellipsisWidth = font.width("…");
                    if (availableWidth < ellipsisWidth) {
                        return;
                    }

                    name = font.plainSubstrByWidth(name, availableWidth - ellipsisWidth) + "…";
                }

                int color = ColorUtils.getCompactModNameColor(context);
                graphics.text(font, Component.literal(name), x, y, color, false);
            }
        }
    }

    private int computeTitleAlignment(TooltipContext context, ClientTooltipComponent component, int startX) {
        return this.computeAlignment(context, PositionUtils.getTitleTextAlignment(context), component.getWidth(context.getFont()), startX);
    }

    private int computeRatingAlignment(TooltipContext context, Component component, int startX) {
        return this.computeAlignment(context, PositionUtils.getRatingTextAlignment(context), context.getFont().width(component), startX);
    }

    private int computeAlignment(TooltipContext context, String alignment, int textWidth, int startX) {
        int left = (int)context.getTooltipPosition().x + context.getPaddingX();
        int right = (int)(context.getTooltipPosition().x + context.getTooltipSize().x) - context.getPaddingX();

        return switch (alignment) {
            case "middle" -> PositionUtils.alignmentIgnoresIcon(context)
                ? Math.max(0, (left + right) / 2 - textWidth / 2 - startX)
                : (right - startX) / 2 - textWidth / 2;
            case "right" -> right - startX - textWidth;
            default -> 0;
        };
    }
}
