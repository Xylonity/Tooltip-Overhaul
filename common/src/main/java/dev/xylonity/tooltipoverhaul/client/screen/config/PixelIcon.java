package dev.xylonity.tooltipoverhaul.client.screen.config;

import net.minecraft.client.gui.GuiGraphics;

/**
 * Tiny icons drawn pixel by pixel, copy
 * https://github.com/Xylonity/Knight-Lib/blob/1.20.1/common/src/main/java/dev/xylonity/knightlib/client/screen/config/KnightLibConfigScreen.java
 */
final class PixelIcon {

    static final PixelIcon CLEAR = new PixelIcon(
            "#...#",
            ".#.#.",
            "..#..",
            ".#.#.",
            "#...#"
    );

    static final PixelIcon CHEVRON_LEFT = new PixelIcon(
            "..#",
            ".#.",
            "#..",
            ".#.",
            "..#"
    );

    static final PixelIcon CHEVRON_RIGHT = new PixelIcon(
            "#..",
            ".#.",
            "..#",
            ".#.",
            "#.."
    );

    static final PixelIcon CHEVRON_DOWN = new PixelIcon(
            "#...#",
            ".#.#.",
            "..#.."
    );

    static final PixelIcon CHEVRON_UP = new PixelIcon(
            "..#..",
            ".#.#.",
            "#...#"
    );

    static final PixelIcon CHECK = new PixelIcon(
            "....#",
            "...#.",
            "#.#..",
            ".#..."
    );

    static final PixelIcon PLUS = new PixelIcon(
            "..#..",
            "..#..",
            "#####",
            "..#..",
            "..#.."
    );

    final int width;
    final int height;
    private final String[] rows;

    private PixelIcon(String... rows) {
        this.rows = rows;
        this.width = rows[0].length();
        this.height = rows.length;
    }

    void draw(GuiGraphics graphics, int x, int y, int color) {
        for (int row = 0; row < height; row++) {
            for (int column = 0; column < width; column++) {
                if (rows[row].charAt(column) == '#') {
                    graphics.fill(x + column, y + row, x + column + 1, y + row + 1, color);
                }

            }

        }

    }

}
