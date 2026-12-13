package dev.xylonity.tooltipoverhaul.client.style.overlay;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * How a frame overlay texture is cut into its 3x3 grid of pieces and how its frames are played
 */
public record OverlaySettings(
        int[] columns,
        int[] rows,
        int offsetX,
        int offsetY,
        int frameTime,
        List<Step> frames
) {

    public static final String SECTION = "tooltipoverhaul";

    public static final int DEFAULT_FRAME_TIME = 120;

    public static final OverlaySettings DEFAULT = new OverlaySettings(null, null, 0, 0, DEFAULT_FRAME_TIME, null);

    private static final Set<String> KEYS = Set.of("columns", "rows", "offsetX", "offsetY", "frameTime", "frames");

    /**
     * Strict so a typo shows up in the log instead of a silently wrong cut
     */
    public static OverlaySettings parse(JsonObject section) {
        for (final String key : section.keySet()) {
            if (!KEYS.contains(key)) {
                throw new JsonParseException("unknown key " + key + ", expected columns, rows, offsetX, offsetY, frameTime or frames");
            }

        }

        return new OverlaySettings(
                sizes(section, "columns"),
                sizes(section, "rows"),
                checkInteger(section, "offsetX", Integer.MIN_VALUE, 0),
                checkInteger(section, "offsetY", Integer.MIN_VALUE, 0),
                checkInteger(section, "frameTime", 1, DEFAULT_FRAME_TIME),
                steps(section)
        );

    }

    /**
     * Cuts the texture
     */
    public Sheet cut(int textureWidth, int textureHeight) {
        final int[] cutColumns = columns != null ? columns : thirds(textureWidth);
        final int[] cutRows = rows != null ? rows : thirds(Math.min(textureWidth, textureHeight));
        final int frameHeight = Math.max(1, cutRows[0] + cutRows[1] + cutRows[2]);

        return new Sheet(cutColumns, cutRows, frameHeight, Math.max(1, textureHeight / frameHeight));
    }

    public int frameAt(long millis, int frameCount) {
        if (frames == null) {
            return frameCount <= 1 ? 0 : (int) ((millis / frameTime) % frameCount);
        }

        long total = 0;
        for (Step step : frames) {
            total += step.time() > 0 ? step.time() : frameTime;
        }

        long remaining = Math.floorMod(millis, total);
        for (Step step : frames) {
            remaining -= step.time() > 0 ? step.time() : frameTime;
            if (remaining < 0) {
                return Math.min(step.index(), frameCount - 1);
            }

        }

        return 0;
    }

    private static int[] thirds(int length) {
        final int side = length / 3;
        return new int[] { side, length - side * 2, side };
    }

    private static int[] sizes(JsonObject section, String key) {
        final JsonElement element = section.get(key);
        if (element == null) {
            return null;
        }

        final int[] sizes = new int[3];
        try {
            if (!element.isJsonArray() || element.getAsJsonArray().size() != 3) {
                throw new NumberFormatException();
            }

            for (int i = 0; i < 3; i++) {
                sizes[i] = whole(element.getAsJsonArray().get(i));
                if (sizes[i] < 0) {
                    throw new NumberFormatException();
                }

            }

        }
        catch (RuntimeException exception) {
            throw new JsonParseException(key + " must be a list of three whole numbers of zero or more, such as [32, 96, 32]");
        }

        if (sizes[0] + sizes[1] + sizes[2] == 0) {
            throw new JsonParseException(key + " can't be all zeros");
        }

        return sizes;
    }

    /**
     * Each entry is a frame number
     */
    private static List<Step> steps(JsonObject section) {
        final JsonElement element = section.get("frames");
        if (element == null) {
            return null;
        }

        if (!element.isJsonArray() || element.getAsJsonArray().isEmpty()) {
            throw new JsonParseException("frames must be a list with at least one frame");
        }

        final List<Step> steps = new ArrayList<>();
        for (JsonElement entry : element.getAsJsonArray()) {
            try {
                final Step step;
                if (entry.isJsonObject()) {
                    final JsonObject object = entry.getAsJsonObject();
                    step = new Step(whole(object.get("index")), object.has("time") ? whole(object.get("time")) : 0);
                    if (object.has("time") && step.time() == 0) {
                        throw new NumberFormatException();
                    }

                }
                else if (entry.isJsonPrimitive() && entry.getAsJsonPrimitive().isString()) {
                    final String text = entry.getAsString();
                    final int colon = text.indexOf(':');
                    step = new Step(Integer.parseInt((colon < 0 ? text : text.substring(0, colon)).trim()), colon < 0 ? 0 : Integer.parseInt(text.substring(colon + 1).trim()));
                    if (colon >= 0 && step.time() == 0) {
                        throw new NumberFormatException();
                    }

                }
                else {
                    step = new Step(whole(entry), 0);
                }

                if (step.index() < 0 || step.time() < 0) {
                    throw new NumberFormatException();
                }

                steps.add(step);
            }
            catch (RuntimeException exception) {
                throw new JsonParseException("frames entries must be a frame number, \"frame:milliseconds\" or {\"index\": frame, \"time\": milliseconds}, such as [\"0:600\", 1, 2, 3]");
            }

        }

        return List.copyOf(steps);
    }

    private static int checkInteger(JsonObject section, String key, int min, int fallback) {
        final JsonElement element = section.get(key);
        if (element == null) {
            return fallback;
        }

        try {
            final int value = whole(element);
            if (value >= min) {
                return value;
            }

        }
        catch (RuntimeException ignored) {
            ;;
        }

        throw new JsonParseException(key + " must be a whole number" + (min > Integer.MIN_VALUE ? " of at least " + min : ""));
    }

    private static int whole(JsonElement element) {
        if (element == null || !element.isJsonPrimitive() || !element.getAsJsonPrimitive().isNumber()) {
            throw new NumberFormatException();
        }

        final double value = element.getAsDouble();
        if (value != Math.rint(value) || value < Integer.MIN_VALUE || value > Integer.MAX_VALUE) {
            throw new NumberFormatException();
        }

        return (int) value;
    }

    /**
     * One frame of the sequence
     */
    public record Step(
            int index,
            int time
    ) {
        ;;
    }

    /**
     * A texture cut into pieces
     */
    public record Sheet(
            int[] columns,
            int[] rows,
            int frameHeight,
            int frameCount
    ) {

        public int frameWidth() {
            return columns[0] + columns[1] + columns[2];
        }

    }

}