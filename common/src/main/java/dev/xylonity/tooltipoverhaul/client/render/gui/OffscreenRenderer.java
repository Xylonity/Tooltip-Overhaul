package dev.xylonity.tooltipoverhaul.client.render.gui;

import com.mojang.blaze3d.ProjectionType;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.systems.GpuDevice;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.textures.TextureFormat;
import dev.xylonity.tooltipoverhaul.TooltipOverhaul;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.ProjectionMatrixBuffer;
import net.minecraft.client.renderer.state.gui.BlitRenderState;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3x2f;
import org.joml.Matrix3x2fc;
import org.joml.Matrix4f;

public final class OffscreenRenderer {
    private static final int MAX_TEXTURE_SIZE = 2048;
    private static final int MAX_IDLE_FRAMES = 120;
    private static final List<OffscreenRenderer.Pending> PENDING = new ArrayList<>();
    private static final Map<Long, ArrayDeque<OffscreenRenderer.Target>> FREE = new HashMap<>();
    private static final List<OffscreenRenderer.Target> USED = new ArrayList<>();
    private static ProjectionMatrixBuffer projectionBuffer;
    private static int frame = 0;

    private OffscreenRenderer() {
    }

    public static boolean draw(
        GuiGraphicsExtractor graphics,
        Matrix3x2fc pose,
        int x0,
        int y0,
        int x1,
        int y1,
        float resolution,
        RenderPipeline composite,
        boolean linear,
        @Nullable List<ScreenRectangle> clips,
        OffscreenRenderer.Job job
    ) {
        if (x1 > x0 && y1 > y0) {
            int width = Math.min(2048, Math.max(1, (int)Math.ceil((x1 - x0) * resolution)));
            int height = Math.min(2048, Math.max(1, (int)Math.ceil((y1 - y0) * resolution)));
            OffscreenRenderer.Target target = acquire(width, height);
            if (target == null) {
                return false;
            } else {
                target.x0 = x0;
                target.y0 = y0;
                target.x1 = x1;
                target.y1 = y1;
                PENDING.add(new OffscreenRenderer.Pending(target, job));
                TextureSetup texture = TextureSetup.singleTexture(
                    target.colorView,
                    linear ? RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR) : RenderSystem.getSamplerCache().getRepeat(FilterMode.NEAREST)
                );
                Matrix3x2f matrix = new Matrix3x2f(pose);
                int color = -1;
                if (clips != null && !clips.isEmpty()) {
                    for (ScreenRectangle clip : clips) {
                        ScreenRectangle scissor = GuiAccess.scissor(graphics, clip);
                        if (scissor != null && scissor.width() > 0 && scissor.height() > 0) {
                            GuiAccess.renderState(graphics)
                                .addGuiElement(new BlitRenderState(composite, texture, matrix, x0, y0, x1, y1, 0.0F, 1.0F, 1.0F, 0.0F, -1, scissor));
                        }
                    }
                } else {
                    GuiAccess.renderState(graphics)
                        .addGuiElement(new BlitRenderState(composite, texture, matrix, x0, y0, x1, y1, 0.0F, 1.0F, 1.0F, 0.0F, -1, GuiAccess.scissor(graphics)));
                }

                return true;
            }
        } else {
            return false;
        }
    }

    public static float guiScale() {
        return (float)Math.max(1.0, (double)Minecraft.getInstance().getWindow().getGuiScale());
    }

    @Nullable
    private static OffscreenRenderer.Target acquire(int width, int height) {
        long key = (long)width << 32 | height;
        ArrayDeque<OffscreenRenderer.Target> free = FREE.get(key);
        OffscreenRenderer.Target target = free == null ? null : free.pollFirst();
        if (target == null) {
            try {
                target = new OffscreenRenderer.Target(width, height);
            } catch (Throwable var7) {
                TooltipOverhaul.LOGGER.error("Couldn't create an offscreen tooltip target of {}x{}", new Object[]{width, height, var7});
                return null;
            }
        }

        target.lastUsedFrame = frame;
        USED.add(target);
        return target;
    }

    public static void renderPending() {
        if (!PENDING.isEmpty()) {
            if (projectionBuffer == null) {
                projectionBuffer = new ProjectionMatrixBuffer("Tooltip Overhaul offscreen");
            }

            List<OffscreenRenderer.Pending> jobs = new ArrayList<>(PENDING);
            PENDING.clear();
            RenderSystem.backupProjectionMatrix();

            try {
                for (OffscreenRenderer.Pending pending : jobs) {
                    OffscreenRenderer.Target target = pending.target;
                    RenderSystem.getDevice().createCommandEncoder().clearColorAndDepthTextures(target.color, 0, target.depth, 1.0);
                    RenderSystem.setProjectionMatrix(projectionBuffer.getBuffer(target.projection()), ProjectionType.ORTHOGRAPHIC);
                    RenderSystem.outputColorTextureOverride = target.colorView;
                    RenderSystem.outputDepthTextureOverride = target.depthView;

                    try {
                        pending.job.render(target);
                        Minecraft.getInstance().renderBuffers().bufferSource().endBatch();
                    } catch (Throwable var13) {
                        TooltipOverhaul.LOGGER.error("Offscreen tooltip render failed", var13);
                    } finally {
                        RenderSystem.outputColorTextureOverride = null;
                        RenderSystem.outputDepthTextureOverride = null;
                    }
                }
            } finally {
                RenderSystem.restoreProjectionMatrix();
            }
        }
    }

    public static void endFrame() {
        PENDING.clear();
        frame++;

        for (OffscreenRenderer.Target target : USED) {
            FREE.computeIfAbsent((long)target.width << 32 | target.height, key -> new ArrayDeque<>()).addLast(target);
        }

        USED.clear();
        Iterator<Entry<Long, ArrayDeque<OffscreenRenderer.Target>>> entries = FREE.entrySet().iterator();

        while (entries.hasNext()) {
            ArrayDeque<OffscreenRenderer.Target> targets = entries.next().getValue();
            targets.removeIf(target -> {
                if (frame - target.lastUsedFrame > 120) {
                    target.close();
                    return true;
                } else {
                    return false;
                }
            });
            if (targets.isEmpty()) {
                entries.remove();
            }
        }
    }

    @FunctionalInterface
    public interface Job {
        void render(OffscreenRenderer.Target var1);
    }

    private record Pending(OffscreenRenderer.Target target, OffscreenRenderer.Job job) {
    }

    public static final class Target implements AutoCloseable {
        private final GpuTexture color;
        private final GpuTextureView colorView;
        private final GpuTexture depth;
        private final GpuTextureView depthView;
        private final int width;
        private final int height;
        private int lastUsedFrame;
        private float x0;
        private float y0;
        private float x1;
        private float y1;

        private Target(int width, int height) {
            GpuDevice device = RenderSystem.getDevice();
            this.width = width;
            this.height = height;
            this.color = device.createTexture(() -> "Tooltip Overhaul offscreen color", 13, TextureFormat.RGBA8, width, height, 1, 1);
            this.colorView = device.createTextureView(this.color);
            this.depth = device.createTexture(() -> "Tooltip Overhaul offscreen depth", 9, TextureFormat.DEPTH32, width, height, 1, 1);
            this.depthView = device.createTextureView(this.depth);
        }

        public GpuTextureView colorView() {
            return this.colorView;
        }

        public GpuTextureView depthView() {
            return this.depthView;
        }

        public int width() {
            return this.width;
        }

        public int height() {
            return this.height;
        }

        public float x0() {
            return this.x0;
        }

        public float y0() {
            return this.y0;
        }

        public float x1() {
            return this.x1;
        }

        public float y1() {
            return this.y1;
        }

        public Matrix4f projection() {
            return new Matrix4f().setOrtho(this.x0, this.x1, this.y1, this.y0, -1000.0F, 1000.0F, RenderSystem.getDevice().isZZeroToOne());
        }

        @Override
        public void close() {
            this.colorView.close();
            this.color.close();
            this.depthView.close();
            this.depth.close();
        }
    }
}
