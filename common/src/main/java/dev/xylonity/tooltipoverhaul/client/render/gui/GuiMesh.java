package dev.xylonity.tooltipoverhaul.client.render.gui;

import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import java.util.Arrays;
import java.util.Objects;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3x2f;
import org.joml.Matrix3x2fc;

public final class GuiMesh implements VertexConsumer {
    private final GuiGraphicsExtractor graphics;
    private final Matrix3x2f pose;
    private final PrimitiveTopology mode;
    private final GuiMesh.Blend blend;
    private float[] xs = new float[64];
    private float[] ys = new float[64];
    private int[] colors = new int[64];
    private int count = 0;
    private GuiMesh.Quads cached;

    private GuiMesh(GuiGraphicsExtractor graphics, PrimitiveTopology mode, GuiMesh.Blend blend) {
        this.graphics = graphics;
        this.pose = new Matrix3x2f(graphics.pose());
        this.mode = mode;
        this.blend = blend;
    }

    public static GuiMesh begin(GuiGraphicsExtractor graphics, PrimitiveTopology mode) {
        return new GuiMesh(graphics, mode, GuiMesh.Blend.TRANSLUCENT);
    }

    public static GuiMesh begin(GuiGraphicsExtractor graphics, PrimitiveTopology mode, GuiMesh.Blend blend) {
        return new GuiMesh(graphics, mode, blend);
    }

    public Matrix3x2fc pose() {
        return this.pose;
    }

    public boolean isEmpty() {
        return this.count == 0;
    }

    public VertexConsumer addVertex(float x, float y, float z) {
        if (this.count == this.xs.length) {
            int size = this.count * 2;
            this.xs = Arrays.copyOf(this.xs, size);
            this.ys = Arrays.copyOf(this.ys, size);
            this.colors = Arrays.copyOf(this.colors, size);
        }

        this.xs[this.count] = x;
        this.ys[this.count] = y;
        this.colors[this.count] = -1;
        this.count++;
        return this;
    }

    public GuiMesh vertex(float x, float y, int argb) {
        this.addVertex(x, y, 0.0F);
        this.colors[this.count - 1] = argb;
        return this;
    }

    public VertexConsumer setColor(int r, int g, int b, int a) {
        return this.setColor((a & 0xFF) << 24 | (r & 0xFF) << 16 | (g & 0xFF) << 8 | b & 0xFF);
    }

    public VertexConsumer setColor(int argb) {
        if (this.count > 0) {
            this.colors[this.count - 1] = argb;
        }

        return this;
    }

    public VertexConsumer setUv(float u, float v) {
        return this;
    }

    public VertexConsumer setUv1(int u, int v) {
        return this;
    }

    public VertexConsumer setUv2(int u, int v) {
        return this;
    }

    public VertexConsumer setUv3(float u, float v) {
        return this;
    }

    public VertexConsumer setNormal(float x, float y, float z) {
        return this;
    }

    public VertexConsumer setLineWidth(float width) {
        return this;
    }

    public void submit() {
        this.submit(null);
    }

    public void submit(@Nullable ScreenRectangle clip) {
        GuiMesh.Quads quads = this.quads();
        if (quads != null) {
            ScreenRectangle scissor = GuiAccess.scissor(this.graphics, clip);
            if (scissor == null || scissor.width() > 0) {
                ScreenRectangle local = new ScreenRectangle(
                    (int)Math.floor(quads.minX),
                    (int)Math.floor(quads.minY),
                    (int)Math.ceil(quads.maxX - Math.floor(quads.minX)) + 1,
                    (int)Math.ceil(quads.maxY - Math.floor(quads.minY)) + 1
                );
                ScreenRectangle bounds = local.transformMaxBounds(this.pose);
                if (scissor != null) {
                    bounds = scissor.intersection(bounds);
                    if (bounds == null) {
                        return;
                    }
                }

                GuiAccess.renderState(this.graphics)
                    .addGuiElement(new GuiMeshRenderState(this.blend.pipeline(), this.pose, quads.xs, quads.ys, quads.colors, quads.count, scissor, bounds));
            }
        }
    }

    @Nullable
    private GuiMesh.Quads quads() {
        if (this.cached != null) {
            return this.cached;
        } else {
            GuiMesh.QuadBuilder out = new GuiMesh.QuadBuilder(this.count);
            switch (this.mode) {
                case QUADS:
                    for (int i = 0; i + 3 < this.count; i += 4) {
                        out.quad(i, i + 1, i + 2, i + 3);
                    }
                    break;
                case TRIANGLES:
                    for (int i = 0; i + 2 < this.count; i += 3) {
                        out.quad(i, i + 1, i + 2, i + 2);
                    }
                    break;
                case TRIANGLE_FAN:
                    for (int i = 1; i + 1 < this.count; i++) {
                        out.quad(0, i, i + 1, i + 1);
                    }
                    break;
                case TRIANGLE_STRIP:
                    for (int i = 0; i + 2 < this.count; i++) {
                        out.quad(i, i + 1, i + 2, i + 2);
                    }
                    break;
                case LINES:
                case DEBUG_LINES:
                    for (int i = 0; i + 1 < this.count; i += 2) {
                        out.line(i, i + 1);
                    }
                    break;
                case DEBUG_LINE_STRIP:
                    for (int i = 0; i + 1 < this.count; i++) {
                        out.line(i, i + 1);
                    }
            }

            if (out.count == 0) {
                return null;
            } else {
                this.cached = out.build();
                return this.cached;
            }
        }
    }

    public static enum Blend {
        TRANSLUCENT,
        ADDITIVE;

        RenderPipeline pipeline() {
            return this == ADDITIVE ? TooltipPipelines.GUI_ADDITIVE : TooltipPipelines.GUI_TRANSLUCENT;
        }
    }

    private final class QuadBuilder {
        private float[] qx;
        private float[] qy;
        private int[] qc;
        private int count;
        private float minX;
        private float minY;
        private float maxX;
        private float maxY;

        private QuadBuilder(int expected) {
            Objects.requireNonNull(GuiMesh.this);
            super();
            this.count = 0;
            this.minX = Float.POSITIVE_INFINITY;
            this.minY = Float.POSITIVE_INFINITY;
            this.maxX = Float.NEGATIVE_INFINITY;
            this.maxY = Float.NEGATIVE_INFINITY;
            int size = Math.max(4, expected + expected / 3 + 4);
            this.qx = new float[size];
            this.qy = new float[size];
            this.qc = new int[size];
        }

        private void quad(int a, int b, int c, int d) {
            this.put(GuiMesh.this.xs[a], GuiMesh.this.ys[a], GuiMesh.this.colors[a]);
            this.put(GuiMesh.this.xs[b], GuiMesh.this.ys[b], GuiMesh.this.colors[b]);
            this.put(GuiMesh.this.xs[c], GuiMesh.this.ys[c], GuiMesh.this.colors[c]);
            this.put(GuiMesh.this.xs[d], GuiMesh.this.ys[d], GuiMesh.this.colors[d]);
        }

        private void line(int a, int b) {
            float dx = GuiMesh.this.xs[b] - GuiMesh.this.xs[a];
            float dy = GuiMesh.this.ys[b] - GuiMesh.this.ys[a];
            float length = (float)Math.sqrt(dx * dx + dy * dy);
            if (!(length < 1.0E-5F)) {
                float half = 0.5F / (float)Math.max(1.0, (double)Minecraft.getInstance().getWindow().getGuiScale());
                float nx = -dy / length * half;
                float ny = dx / length * half;
                this.put(GuiMesh.this.xs[a] - nx, GuiMesh.this.ys[a] - ny, GuiMesh.this.colors[a]);
                this.put(GuiMesh.this.xs[a] + nx, GuiMesh.this.ys[a] + ny, GuiMesh.this.colors[a]);
                this.put(GuiMesh.this.xs[b] + nx, GuiMesh.this.ys[b] + ny, GuiMesh.this.colors[b]);
                this.put(GuiMesh.this.xs[b] - nx, GuiMesh.this.ys[b] - ny, GuiMesh.this.colors[b]);
            }
        }

        private void put(float x, float y, int color) {
            if (this.count == this.qx.length) {
                int size = this.count * 2;
                this.qx = Arrays.copyOf(this.qx, size);
                this.qy = Arrays.copyOf(this.qy, size);
                this.qc = Arrays.copyOf(this.qc, size);
            }

            this.qx[this.count] = x;
            this.qy[this.count] = y;
            this.qc[this.count] = ColorModulator.apply(color);
            this.count++;
            this.minX = Math.min(this.minX, x);
            this.minY = Math.min(this.minY, y);
            this.maxX = Math.max(this.maxX, x);
            this.maxY = Math.max(this.maxY, y);
        }

        private GuiMesh.Quads build() {
            return new GuiMesh.Quads(this.qx, this.qy, this.qc, this.count, this.minX, this.minY, this.maxX, this.maxY);
        }
    }

    private record Quads(float[] xs, float[] ys, int[] colors, int count, float minX, float minY, float maxX, float maxY) {
    }
}
