package dev.xylonity.tooltipoverhaul.client.style.effect.internal;

import dev.xylonity.tooltipoverhaul.client.render.gui.GuiMesh;
import net.minecraft.client.Minecraft;
import org.joml.Matrix3x2fc;

public final class EffectCanvas {
    public static final float TAU = (float) (Math.PI * 2);
    private final GuiMesh buffer;
    private EffectCanvas.Knot[] ribbonKnots;
    private float[] ribbonNX;
    private float[] ribbonNY;
    public final float left;
    public final float top;
    public final float width;
    public final float height;
    public final float right;
    public final float bottom;
    public final float cx;
    public final float cy;
    public final double time;
    private final float interiorVisibility;
    private final float intensity;
    private final float size;
    private final float glow;
    private final float thickness;
    private final boolean clipped;
    private static final float[] BAND_OFFSETS = new float[]{-1.0F, -0.5F, 0.0F, 0.5F, 1.0F};
    private static final float[] BAND_ALPHA = new float[]{0.0F, 0.42F, 1.0F, 0.42F, 0.0F};
    private static final EffectCanvas.GlowMesh SMALL_GLOW = new EffectCanvas.GlowMesh(12, 3);
    private static final EffectCanvas.GlowMesh LARGE_GLOW = new EffectCanvas.GlowMesh(24, 5);
    private static final float[] DOT_X = new float[13];
    private static final float[] DOT_Y = new float[13];

    public static int color(int channel, int original) {
        return EffectRuntime.color(channel, original);
    }

    public static int effectCount(int reference) {
        return Math.max(0, Math.round(reference * EffectRuntime.density()));
    }

    public static float parameter(EffectParameter parameter) {
        return EffectRuntime.value(parameter);
    }

    public static float patternPhase(int channel) {
        return parameter(EffectParameter.VARIATION) == 0.0F ? 0.0F : seed(7919, channel) * (float) (Math.PI * 2);
    }

    public static float pixelScale() {
        float guiScale = guiScale();
        return Math.max(1, Math.round(parameter(EffectParameter.SIZE) * guiScale)) / guiScale;
    }

    public static float snap(float value) {
        float guiScale = guiScale();
        return (float)Math.floor(value * guiScale) / guiScale;
    }

    private static float guiScale() {
        return Math.max(1, Minecraft.getInstance().getWindow().getGuiScale());
    }

    public EffectCanvas(GuiMesh buffer, float x, float y, float width, float height, double time, float interiorVisibility) {
        this(buffer, x, y, width, height, time, interiorVisibility, false);
    }

    public EffectCanvas(GuiMesh buffer, float x, float y, float width, float height, double time, float interiorVisibility, boolean clipped) {
        this.buffer = buffer;
        Matrix3x2fc pose = buffer.pose();
        this.left = x;
        this.top = y;
        this.width = width;
        this.height = height;
        this.right = x + width;
        this.bottom = y + height;
        this.cx = x + width * 0.5F;
        this.cy = y + height * 0.5F;
        this.time = time;
        this.interiorVisibility = clamp(interiorVisibility);
        this.intensity = EffectRuntime.intensity();
        this.size = parameter(EffectParameter.SIZE);
        this.glow = parameter(EffectParameter.GLOW);
        this.thickness = parameter(EffectParameter.THICKNESS);
        this.clipped = clipped && pose.m00() > 0.0F && pose.m11() > 0.0F && pose.m01() == 0.0F && pose.m10() == 0.0F;
    }

    private boolean outside(float x0, float y0, float x1, float y1) {
        return this.clipped && (x1 < this.left || y1 < this.top || x0 > this.right || y0 > this.bottom);
    }

    public static float veilOpacity(int color, float opacity, float rim) {
        float alpha = clamp(opacity);
        float neutral = Math.min(color >>> 16 & 0xFF, Math.min(color >>> 8 & 0xFF, color & 0xFF)) / 255.0F;
        float fill = alpha * 0.7F / (1.0F + 5.0F * alpha * neutral);
        return fill + (alpha - fill) * clamp(rim);
    }

    public static float noise(double x, double y) {
        int cellX = (int)Math.floor(x);
        int cellY = (int)Math.floor(y);
        float fractionX = smooth((float)(x - cellX));
        float fractionY = smooth((float)(y - cellY));
        float topLeft = seed(cellX, cellY);
        float topRight = seed(cellX + 1, cellY);
        float bottomLeft = seed(cellX, cellY + 1);
        float bottomRight = seed(cellX + 1, cellY + 1);
        float top = topLeft + (topRight - topLeft) * fractionX;
        float bottom = bottomLeft + (bottomRight - bottomLeft) * fractionX;
        return top * (1.0F - fractionY) + bottom * fractionY;
    }

    public static float flow(double x, double time) {
        return noise(x, time) - 0.5F + (noise(x * 2.07 + 17.0, time * 1.37) - 0.5F) * 0.45F;
    }

    public int particleCount(int reference) {
        return Math.max(0, Math.round(reference * Math.max(0.55F, Math.min(1.4F, (this.width + this.height) / 184.0F)) * EffectRuntime.density()));
    }

    public static float seed(int index, int channel) {
        int value = index * 521288629 + channel * 1597334677 + (int)EffectRuntime.value(EffectParameter.VARIATION) * 1821285621;
        value = (value ^ value >>> 16) * 73244475;
        value = (value ^ value >>> 16) * 73244475;
        return ((value ^ value >>> 16) & 16777215) / 1.6777216E7F;
    }

    public EffectCanvas.Point edge(double turn, float padding) {
        float x = this.left - padding;
        float y = this.top - padding;
        float boxWidth = Math.max(2.0F, this.width + padding * 2.0F);
        float boxHeight = Math.max(2.0F, this.height + padding * 2.0F);
        float round = Math.min(5.0F + Math.max(0.0F, padding) * 0.35F, Math.min(boxWidth, boxHeight) * 0.25F);
        float horizontal = boxWidth - 2.0F * round;
        float vertical = boxHeight - 2.0F * round;
        float arc = (float) (Math.PI * 2) * round * 0.25F;
        float distance = cycle(turn) * (2.0F * horizontal + 2.0F * vertical + 4.0F * arc);
        if (distance < horizontal) {
            return new EffectCanvas.Point(x + round + distance, y);
        } else {
            distance -= horizontal;
            if (distance < arc) {
                return corner(x + boxWidth - round, y + round, round, (float) (-Math.PI / 2) + distance / round);
            } else {
                distance -= arc;
                if (distance < vertical) {
                    return new EffectCanvas.Point(x + boxWidth, y + round + distance);
                } else {
                    distance -= vertical;
                    if (distance < arc) {
                        return corner(x + boxWidth - round, y + boxHeight - round, round, distance / round);
                    } else {
                        distance -= arc;
                        if (distance < horizontal) {
                            return new EffectCanvas.Point(x + boxWidth - round - distance, y + boxHeight);
                        } else {
                            distance -= horizontal;
                            if (distance < arc) {
                                return corner(x + round, y + boxHeight - round, round, (float) (Math.PI / 2) + distance / round);
                            } else {
                                distance -= arc;
                                if (distance < vertical) {
                                    return new EffectCanvas.Point(x, y + boxHeight - round - distance);
                                } else {
                                    distance -= vertical;
                                    return corner(x + round, y + round, round, (float) Math.PI + distance / round);
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private static EffectCanvas.Point corner(float x, float y, float radius, float angle) {
        return new EffectCanvas.Point(x + cos(angle) * radius, y + sin(angle) * radius);
    }

    private float visibility(float x, float y) {
        float inset = Math.min(Math.min(x - this.left, this.right - x), Math.min(y - this.top, this.bottom - y));
        return (1.0F - (1.0F - this.interiorVisibility) * smooth(inset / 10.0F)) * smooth((inset + 28.0F) / 12.0F);
    }

    public void vertex(float x, float y, int color, float opacity) {
        int alpha = Math.round((color >>> 24 & 0xFF) * clamp(opacity) * this.visibility(x, y) * this.intensity);
        this.buffer.vertex(x, y, Math.max(0, Math.min(255, alpha)) << 24 | color & 16777215);
    }

    public void triangle(float x1, float y1, float x2, float y2, float x3, float y3, int color, float alpha1, float alpha2, float alpha3) {
        this.vertex(x1, y1, color, alpha1);
        this.vertex(x2, y2, color, alpha2);
        this.vertex(x3, y3, color, alpha3);
    }

    public void glow(float x, float y, float radius, int color, float alpha) {
        this.haze(x, y, radius, radius, color, alpha);
    }

    public void dot(float x, float y, float radius, int color, float alpha) {
        radius *= this.size;
        if (!(alpha < 0.002F) && !(radius <= 0.0F)) {
            if (!this.outside(x - radius, y - radius, x + radius, y + radius)) {
                for (int i = 0; i < 12; i++) {
                    float ax = DOT_X[i] * radius;
                    float ay = DOT_Y[i] * radius;
                    float bx = DOT_X[i + 1] * radius;
                    float by = DOT_Y[i + 1] * radius;
                    this.triangle(x, y, x + ax * 0.55F, y + ay * 0.55F, x + bx * 0.55F, y + by * 0.55F, color, alpha, alpha, alpha);
                    this.triangle(x + ax * 0.55F, y + ay * 0.55F, x + ax, y + ay, x + bx, y + by, color, alpha, 0.0F, 0.0F);
                    this.triangle(x + ax * 0.55F, y + ay * 0.55F, x + bx, y + by, x + bx * 0.55F, y + by * 0.55F, color, alpha, 0.0F, alpha);
                }
            }
        }
    }

    public void haze(float x, float y, float rx, float ry, int color, float alpha) {
        rx *= this.size;
        ry *= this.size;
        alpha *= this.glow;
        float radius = Math.max(rx, ry);
        if (!(alpha < 0.002F) && !(radius <= 0.0F)) {
            if (!this.outside(x - rx, y - ry, x + rx, y + ry)) {
                EffectCanvas.GlowMesh mesh = radius > 5.0F ? LARGE_GLOW : SMALL_GLOW;

                for (int i = 0; i < mesh.x.length; i++) {
                    this.vertex(x + mesh.x[i] * rx, y + mesh.y[i] * ry, color, alpha * mesh.alpha[i]);
                }
            }
        }
    }

    public void ribbon(int segments, EffectCanvas.RibbonPath path) {
        if (this.ribbonKnots == null || this.ribbonKnots.length < segments + 1) {
            this.ribbonKnots = new EffectCanvas.Knot[segments + 1];
            this.ribbonNX = new float[segments + 1];
            this.ribbonNY = new float[segments + 1];
        }

        EffectCanvas.Knot[] knots = this.ribbonKnots;
        float[] nx = this.ribbonNX;
        float[] ny = this.ribbonNY;

        for (int i = 0; i <= segments; i++) {
            knots[i] = path.at((float)i / segments);
        }

        boolean closed = Math.hypot(knots[0].x - knots[segments].x, knots[0].y - knots[segments].y) < 0.001;
        if (closed) {
            knots[segments] = knots[0];
        }

        for (int i = 0; i <= segments; i++) {
            EffectCanvas.Knot previous = knots[i == 0 && closed ? segments - 1 : Math.max(0, i - 1)];
            EffectCanvas.Knot next = knots[i == segments && closed ? 1 : Math.min(segments, i + 1)];
            float dx = next.x - previous.x;
            float dy = next.y - previous.y;
            float length = Math.max(1.0E-4F, (float)Math.hypot(dx, dy));
            EffectCanvas.Knot current = knots[i];
            float width = current.width * this.thickness;
            float backX = current.x - previous.x;
            float backY = current.y - previous.y;
            float forwardX = next.x - current.x;
            float forwardY = next.y - current.y;
            float cross = Math.abs(backX * forwardY - backY * forwardX);
            if (cross > 1.0E-5F) {
                float radius = (float)(Math.hypot(backX, backY) * Math.hypot(forwardX, forwardY)) * length / (2.0F * cross);
                width = Math.min(width, radius * 0.8F);
            }

            nx[i] = -dy / length * width;
            ny[i] = dx / length * width;
        }

        for (int i = 0; i < segments; i++) {
            EffectCanvas.Knot start = knots[i];
            EffectCanvas.Knot end = knots[i + 1];
            if (!(Math.max(start.alpha, end.alpha) < 0.002F)) {
                float minX = Math.min(start.x - Math.abs(nx[i]), end.x - Math.abs(nx[i + 1]));
                float minY = Math.min(start.y - Math.abs(ny[i]), end.y - Math.abs(ny[i + 1]));
                float maxX = Math.max(start.x + Math.abs(nx[i]), end.x + Math.abs(nx[i + 1]));
                float maxY = Math.max(start.y + Math.abs(ny[i]), end.y + Math.abs(ny[i + 1]));
                if (!this.outside(minX, minY, maxX, maxY)) {
                    for (int band = 0; band < 4; band++) {
                        float from = BAND_OFFSETS[band];
                        float to = BAND_OFFSETS[band + 1];
                        float fromAlpha = BAND_ALPHA[band];
                        float toAlpha = BAND_ALPHA[band + 1];
                        this.vertex(start.x + nx[i] * from, start.y + ny[i] * from, start.color, start.alpha * fromAlpha);
                        this.vertex(end.x + nx[i + 1] * from, end.y + ny[i + 1] * from, end.color, end.alpha * fromAlpha);
                        this.vertex(end.x + nx[i + 1] * to, end.y + ny[i + 1] * to, end.color, end.alpha * toAlpha);
                        this.vertex(start.x + nx[i] * from, start.y + ny[i] * from, start.color, start.alpha * fromAlpha);
                        this.vertex(end.x + nx[i + 1] * to, end.y + ny[i + 1] * to, end.color, end.alpha * toAlpha);
                        this.vertex(start.x + nx[i] * to, start.y + ny[i] * to, start.color, start.alpha * toAlpha);
                    }
                }
            }
        }
    }

    public void mote(float x, float y, float radius, int color, float alpha) {
        this.glow(x, y, radius * 3.5F, color, alpha * 0.15F);
        radius *= this.size;
        this.triangle(x, y - radius, x + radius * 0.65F, y, x, y + radius, color, alpha * 0.25F, alpha, alpha * 0.25F);
        this.triangle(x, y - radius, x, y + radius, x - radius * 0.65F, y, color, alpha * 0.25F, alpha * 0.25F, alpha);
    }

    public void rectangle(float x0, float y0, float x1, float y1, int color, float alpha) {
        if (!(alpha < 0.002F) && !(x1 <= x0) && !(y1 <= y0) && !this.outside(x0, y0, x1, y1)) {
            this.triangle(x0, y0, x1, y0, x1, y1, color, alpha, alpha, alpha);
            this.triangle(x0, y0, x1, y1, x0, y1, color, alpha, alpha, alpha);
        }
    }

    public void line(float x0, float y0, float x1, float y1, float width0, float width1, int color, float alpha0, float alpha1) {
        width0 *= this.thickness;
        width1 *= this.thickness;
        float dx = x1 - x0;
        float dy = y1 - y0;
        float length = (float)Math.hypot(dx, dy);
        if (!(length < 1.0E-4F)) {
            float nx = -dy / length;
            float ny = dx / length;

            for (int side = -1; side <= 1; side += 2) {
                float ax = x0 + nx * width0 * side;
                float ay = y0 + ny * width0 * side;
                float bx = x1 + nx * width1 * side;
                float by = y1 + ny * width1 * side;
                this.triangle(x0, y0, ax, ay, bx, by, color, alpha0, 0.0F, 0.0F);
                this.triangle(x0, y0, bx, by, x1, y1, color, alpha0, 0.0F, alpha1);
            }
        }
    }

    public void sparkle(float x, float y, float radius, float rotation, int color, float alpha) {
        this.glow(x, y, radius * 1.8F, color, alpha * 0.22F);
        radius *= this.size;

        for (int i = 0; i < 4; i++) {
            float angle = rotation + (float) (Math.PI * 2) * i / 4.0F;
            float dx = cos(angle);
            float dy = sin(angle);
            float length = radius * (i % 2 == 0 ? 1.0F : 0.72F);
            this.triangle(
                x - dy * radius * 0.16F,
                y + dx * radius * 0.16F,
                x + dx * length,
                y + dy * length,
                x + dy * radius * 0.16F,
                y - dx * radius * 0.16F,
                color,
                alpha,
                0.0F,
                alpha
            );
        }

        this.glow(x, y, 0.9F, -1, alpha);
    }

    public void star(float x, float y, float radius, int points, float inner, float rotation, int color, float alpha) {
        this.glow(x, y, radius * 1.8F, color, alpha * 0.15F);
        radius *= this.size;

        for (int i = 0; i < points * 2; i++) {
            float from = rotation + (float) (Math.PI * 2) * i / (points * 2);
            float to = rotation + (float) (Math.PI * 2) * (i + 1) / (points * 2);
            float fromRadius = radius * (i % 2 == 0 ? 1.0F : inner);
            float toRadius = radius * (i % 2 == 0 ? inner : 1.0F);
            this.triangle(
                x,
                y,
                x + cos(from) * fromRadius,
                y + sin(from) * fromRadius,
                x + cos(to) * toRadius,
                y + sin(to) * toRadius,
                color,
                alpha,
                alpha * (i % 2 == 0 ? 0.08F : 0.55F),
                alpha * (i % 2 == 0 ? 0.55F : 0.08F)
            );
        }

        this.glow(x, y, 0.65F, -1, alpha);
    }

    public void arc(float x, float y, float rx, float ry, float start, float sweep, float thickness, int color, float alpha) {
        int segments = Math.max(8, Math.min(128, (int)(Math.max(rx, ry) * Math.abs(sweep) / 2.0F)));

        for (int i = 0; i < segments; i++) {
            float from = start + sweep * i / segments;
            float to = start + sweep * (i + 1) / segments;
            this.line(x + cos(from) * rx, y + sin(from) * ry, x + cos(to) * rx, y + sin(to) * ry, thickness, thickness, color, alpha, alpha);
        }
    }

    public static float sin(double angle) {
        return (float)Math.sin(angle);
    }

    public static float cos(double angle) {
        return (float)Math.cos(angle);
    }

    public static float cycle(double value) {
        return (float)(value - Math.floor(value));
    }

    public static float clamp(float value) {
        return Math.max(0.0F, Math.min(1.0F, value));
    }

    public static float smooth(float value) {
        float clamped = clamp(value);
        return clamped * clamped * (3.0F - 2.0F * clamped);
    }

    public static float life(float phase) {
        return smooth(phase / 0.16F) * smooth((1.0F - phase) / 0.32F);
    }

    public static float bell(float phase) {
        float curve = sin(clamp(phase) * Math.PI);
        return curve * curve;
    }

    public static int mix(int from, int to, float amount) {
        float blend = clamp(amount);
        int result = 0;

        for (int shift = 0; shift <= 24; shift += 8) {
            result |= Math.round((from >>> shift & 0xFF) * (1.0F - blend) + (to >>> shift & 0xFF) * blend) << shift;
        }

        return result;
    }

    static {
        for (int i = 0; i <= 12; i++) {
            float angle = (float) (Math.PI * 2) * i / 12.0F;
            DOT_X[i] = cos(angle);
            DOT_Y[i] = sin(angle);
        }
    }

    public static final class GlowMesh {
        public final float[] x;
        public final float[] y;
        public final float[] alpha;
        private int cursor;

        public GlowMesh(int segments, int rings) {
            int vertices = segments * (rings * 6 - 3);
            this.x = new float[vertices];
            this.y = new float[vertices];
            this.alpha = new float[vertices];

            for (int ring = 0; ring < rings; ring++) {
                float inner = (float)ring / rings;
                float outer = (ring + 1.0F) / rings;

                for (int i = 0; i < segments; i++) {
                    float from = (float) (Math.PI * 2) * i / segments;
                    float to = (float) (Math.PI * 2) * (i + 1) / segments;
                    this.add(from, inner);
                    this.add(from, outer);
                    this.add(to, outer);
                    if (ring > 0) {
                        this.add(from, inner);
                        this.add(to, outer);
                        this.add(to, inner);
                    }
                }
            }
        }

        private void add(float angle, float radius) {
            this.x[this.cursor] = EffectCanvas.cos(angle) * radius;
            this.y[this.cursor] = EffectCanvas.sin(angle) * radius;
            this.alpha[this.cursor++] = Math.max(0.0F, ((float)Math.exp(-5.0F * radius * radius) - 0.006738F) / 0.993262F);
        }
    }

    public record Knot(float x, float y, float width, int color, float alpha) {
    }

    public record Point(float x, float y) {
    }

    @FunctionalInterface
    public interface RibbonPath {
        EffectCanvas.Knot at(float var1);
    }
}
