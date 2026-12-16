package dev.xylonity.tooltipoverhaul.client.style.effect.internal;

import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.buffers.Std140SizeCalculator;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.systems.RenderSystem.AutoStorageIndexBuffer;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import dev.xylonity.tooltipoverhaul.TooltipOverhaul;
import dev.xylonity.tooltipoverhaul.client.render.TooltipContext;
import dev.xylonity.tooltipoverhaul.client.render.gui.OffscreenRenderer;
import dev.xylonity.tooltipoverhaul.client.render.gui.TooltipPipelines;
import java.nio.ByteBuffer;
import java.util.Optional;
import java.nio.ByteOrder;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Map.Entry;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;

public final class EffectFieldRenderer {
    private static final int MAX_MESHES = 8;
    private static final Map<EffectField.Grid, EffectFieldRenderer.Mesh> MESHES = new LinkedHashMap<>(16, 0.75F, true);
    private static final int UBO_SIZE = new Std140SizeCalculator()
        .putVec4()
        .putVec4()
        .putVec4()
        .putVec4()
        .putVec4()
        .putVec4()
        .putVec4()
        .putVec4()
        .putVec4()
        .putVec4()
        .get();
    private static GpuBuffer uniforms;
    private static boolean failed = false;
    private static final int[][] COLORS = new int[][]{
        {-8930379, -5858349, -2771562, -8419159, -8930379},
        {-9383994, -7106337, -1655669, -9383994, -9383994},
        {-9642056, -7046436, -5117227, -9642056, -9642056},
        {-10830923, -7889701, -2513217, -1712183, -10830923},
        {-10117681, -5069338, -1784678, -2907450, -2561807}
    };
    private static final int[][] CHANNELS = new int[][]{{0, 1, 2, 0, 0}, {0, 1, 2, 0, 0}, {0, 1, 2, 0, 0}, {0, 1, 2, 2, 0}, {0, 1, 2, 1, 1}};

    public static void reset() {
        failed = false;
        MESHES.values().forEach(EffectFieldRenderer.Mesh::close);
        MESHES.clear();
        if (uniforms != null) {
            uniforms.close();
            uniforms = null;
        }
    }

    public static boolean available() {
        return !failed;
    }

    public static void draw(EffectField field, TooltipContext context, EffectClip clip, double time, float interiorVisibility) {
        EffectField.Grid grid = field.grid(clip.width(), clip.height());
        ByteBuffer parameters = parameters(field, grid, time, interiorVisibility);
        OffscreenRenderer.draw(
            context.getGraphics(),
            context.getGraphics().pose(),
            clip.left(),
            clip.top(),
            clip.left() + clip.width(),
            clip.top() + clip.height(),
            OffscreenRenderer.guiScale(),
            TooltipPipelines.GUI_TEXTURED_ADDITIVE_PREMULTIPLIED,
            true,
            clip.screenRegions(context),
            target -> {
                try {
                    render(grid, parameters, target);
                } catch (Throwable var4) {
                    failed = true;
                    TooltipOverhaul.LOGGER.error("Couldn't draw an effect field, falling back to the regular effects", var4);
                }
            }
        );
    }

    private static void render(EffectField.Grid grid, ByteBuffer parameters, OffscreenRenderer.Target target) {
        EffectFieldRenderer.Mesh mesh = mesh(grid);
        if (uniforms == null) {
            uniforms = RenderSystem.getDevice().createBuffer(() -> "Tooltip Overhaul effect field", 136, UBO_SIZE);
        }

        RenderSystem.getDevice().createCommandEncoder().writeToBuffer(uniforms.slice(), parameters);
        Matrix4f modelView = new Matrix4f().translation(target.x0(), target.y0(), 0.0F);
        GpuBufferSlice transforms = RenderSystem.getDynamicUniforms()
            .writeTransform(modelView, new Vector4f(1.0F, 1.0F, 1.0F, 1.0F), new Vector3f(), new Matrix4f());
        AutoStorageIndexBuffer indices = RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS);
        GpuBuffer indexBuffer = indices.getBuffer(mesh.indexCount);
        RenderPass pass = RenderSystem.getDevice()
            .createCommandEncoder()
            .createRenderPass(() -> "Tooltip Overhaul effect field", target.colorView(), Optional.empty());

        try {
            pass.setPipeline(RenderSystem.getCompiledPipeline(TooltipPipelines.EFFECT_FIELD));
            RenderSystem.bindDefaultUniforms(pass);
            pass.setUniform("DynamicTransforms", transforms);
            pass.setUniform("EffectField", uniforms);
            pass.setVertexBuffer(0, mesh.vertices.slice());
            pass.setIndexBuffer(indexBuffer, indices.type());
            pass.drawIndexed(mesh.indexCount, 1, 0, 0, 0);
        } catch (Throwable var12) {
            if (pass != null) {
                try {
                    pass.close();
                } catch (Throwable var11) {
                    var12.addSuppressed(var11);
                }
            }

            throw var12;
        }

        if (pass != null) {
            pass.close();
        }
    }

    private static ByteBuffer parameters(EffectField field, EffectField.Grid grid, double time, float interiorVisibility) {
        ByteBuffer buffer = ByteBuffer.allocateDirect(UBO_SIZE).order(ByteOrder.nativeOrder());
        Std140Builder builder = Std140Builder.intoBuffer(buffer);
        builder.putVec4(field.ordinal(), (float)time, interiorVisibility, (int)EffectRuntime.value(EffectParameter.VARIATION));
        builder.putVec4(grid.width(), grid.height(), 0.0F, 0.0F);
        builder.putVec4(grid.scale(), EffectRuntime.value(EffectParameter.FIELD_SCALE), grid.pixelSize(), 0.0F);
        builder.putVec4(
            EffectRuntime.value(EffectParameter.DISTORTION),
            EffectRuntime.value(EffectParameter.SHARPNESS),
            EffectRuntime.value(EffectParameter.CURTAIN_HEIGHT),
            EffectRuntime.intensity()
        );
        builder.putVec4(EffectCanvas.patternPhase(80), EffectCanvas.patternPhase(81), EffectCanvas.patternPhase(82), 0.0F);

        for (int i = 0; i < 5; i++) {
            int color = EffectRuntime.color(CHANNELS[field.ordinal()][i], COLORS[field.ordinal()][i]);
            builder.putVec4(color >>> 16 & 0xFF, color >>> 8 & 0xFF, color & 0xFF, 0.0F);
        }

        buffer.rewind();
        return buffer;
    }

    private static EffectFieldRenderer.Mesh mesh(EffectField.Grid grid) {
        EffectFieldRenderer.Mesh mesh = MESHES.get(grid);
        if (mesh == null) {
            mesh = createMesh(grid);
            MESHES.put(grid, mesh);
            if (MESHES.size() > 8) {
                Iterator<Entry<EffectField.Grid, EffectFieldRenderer.Mesh>> oldest = MESHES.entrySet().iterator();
                oldest.next().getValue().close();
                oldest.remove();
            }
        }

        return mesh;
    }

    private static EffectFieldRenderer.Mesh createMesh(EffectField.Grid grid) {
        int quads = grid.rows() * grid.columns();
        ByteBufferBuilder bytes = new ByteBufferBuilder(Math.max(256, quads * 4 * DefaultVertexFormat.POSITION.getVertexSize()));

        EffectFieldRenderer.Mesh var16;
        try {
            BufferBuilder builder = new BufferBuilder(bytes, PrimitiveTopology.QUADS, DefaultVertexFormat.POSITION);

            for (int row = 0; row < grid.rows(); row++) {
                float y0 = grid.y(row);
                float y1 = grid.y(row + 1);

                for (int column = 0; column < grid.columns(); column++) {
                    float x0 = grid.x(column);
                    float x1 = grid.x(column + 1);
                    builder.addVertex(x0, y0, 0.0F);
                    builder.addVertex(x1, y0, 0.0F);
                    builder.addVertex(x1, y1, 0.0F);
                    builder.addVertex(x0, y1, 0.0F);
                }
            }

            MeshData data = builder.buildOrThrow();

            try {
                GpuBuffer vertices = RenderSystem.getDevice().createBuffer(() -> "Tooltip Overhaul effect field mesh", 32, data.vertexBuffer());
                var16 = new EffectFieldRenderer.Mesh(vertices, data.drawState().indexCount());
            } catch (Throwable var12) {
                if (data != null) {
                    try {
                        data.close();
                    } catch (Throwable var11) {
                        var12.addSuppressed(var11);
                    }
                }

                throw var12;
            }

            if (data != null) {
                data.close();
            }
        } catch (Throwable var13) {
            try {
                bytes.close();
            } catch (Throwable var10) {
                var13.addSuppressed(var10);
            }

            throw var13;
        }

        bytes.close();
        return var16;
    }

    private record Mesh(GpuBuffer vertices, int indexCount) {
        void close() {
            this.vertices.close();
        }
    }
}
