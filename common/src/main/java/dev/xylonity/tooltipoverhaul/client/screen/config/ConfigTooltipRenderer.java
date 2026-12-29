package dev.xylonity.tooltipoverhaul.client.screen.config;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipPositioner;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import org.joml.Vector2ic;

import org.jetbrains.annotations.Nullable;
import java.util.ArrayList;
import java.util.List;

import static dev.xylonity.tooltipoverhaul.client.screen.config.ConfigScreenStyle.frame;
import static dev.xylonity.tooltipoverhaul.client.util.ColorUtils.withAlpha;

/**
 * Positions and renders a tooltip card
 */
final class ConfigTooltipRenderer {

    private static final int PADDING_X = 6;
    private static final int PADDING_Y = 5;

    static void render(GuiGraphics graphics, Font font, List<Line> lines, int mouseX, int mouseY, int screenWidth, int screenHeight, float fade) {
        final List<Row> rows = new ArrayList<>();
        for (final Line line : lines) {
            final int indent = line.icon() == null ? 0 : line.icon().width + 3;
            final List<FormattedCharSequence> split = font.split(line.text(), 200 - indent);
            for (int i = 0; i < split.size(); i++) {
                rows.add(new Row(split.get(i), indent, i == 0 ? line.icon() : null, line.iconColor()));
            }

        }

        final int boxWidth = boxWidth(font, rows);
        final int boxHeight = boxHeight(font, rows);
        final int x = Math.min(mouseX + 10, screenWidth - 4 - boxWidth);
        int y = mouseY - boxHeight - 4;
        if (y < 4) {
            y = mouseY + 12;
        }

        drawBox(graphics, font, rows, x, Math.min(y, screenHeight - 4 - boxHeight), boxWidth, boxHeight, fade);
    }

    static void render(GuiGraphics graphics, Font font, Component text, int mouseX, int mouseY, int screenWidth, int screenHeight) {
        render(graphics, font, List.of(Line.of(text)), mouseX, mouseY, screenWidth, screenHeight, 1f);
    }

    static void render(GuiGraphics graphics, Font font, List<FormattedCharSequence> lines, ClientTooltipPositioner positioner, int mouseX, int mouseY, int screenWidth, int screenHeight) {
        final List<Row> rows = lines.stream().map(line -> new Row(line, 0, null, 0)).toList();
        final int boxWidth = boxWidth(font, rows);
        final int boxHeight = boxHeight(font, rows);
        final Vector2ic position = positioner.positionTooltip(screenWidth, screenHeight, mouseX, mouseY, boxWidth, boxHeight);

        drawBox(graphics, font, rows, position.x(), position.y(), boxWidth, boxHeight, 1f);
    }

    private static int boxWidth(Font font, List<Row> rows) {
        int width = 0;
        for (final Row row : rows) {
            width = Math.max(width, row.indent() + font.width(row.text()));
        }

        return width + PADDING_X * 2;
    }

    private static int boxHeight(Font font, List<Row> rows) {
        return rows.size() * (font.lineHeight + 1) - 1 + PADDING_Y * 2;
    }

    private static void drawBox(GuiGraphics graphics, Font font, List<Row> rows, int x, int y, int width, int height, float fade) {
        final int alpha = (int) (0xFF * fade);
        if (alpha < 0x08 || rows.isEmpty()) {
            return;
        }

        graphics.pose().pushPose();

        graphics.pose().translate(0, (1f - fade) * 3f, 400);
        frame(graphics, x, y, x + width, y + height, withAlpha(0x17171A, (int) (0xF4 * fade)), withAlpha(0x2C2C32, alpha), 1);

        int lineY = y + PADDING_Y;
        for (final Row row : rows) {
            if (row.icon() != null) {
                ConfigIconButton.drawIcon(graphics, row.icon(), x + PADDING_X, lineY - 1, withAlpha(row.iconColor(), alpha));
            }

            graphics.drawString(font, row.text(), x + PADDING_X + row.indent(), lineY, withAlpha(0xDDDDE0, alpha), false);
            lineY += font.lineHeight + 1;
        }

        graphics.pose().popPose();
    }

    record Line(
            Component text,
            @Nullable ConfigIconButton.Icon icon,
            int iconColor
    ) {

        static Line of(Component text) {
            return new Line(text, null, 0);
        }

        static Line of(Component text, int color) {
            return of(text.copy().withStyle(style -> style.withColor(color)));
        }

    }

    private record Row(
            FormattedCharSequence text,
            int indent,
            @Nullable ConfigIconButton.Icon icon,
            int iconColor
    ) {
        ;;
    }

}
