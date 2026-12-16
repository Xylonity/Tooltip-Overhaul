package dev.xylonity.tooltipoverhaul.client.render.gui;

import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3x2f;

public record GuiMeshRenderState(
    RenderPipeline pipeline,
    Matrix3x2f pose,
    float[] xs,
    float[] ys,
    int[] colors,
    int vertexCount,
    @Nullable ScreenRectangle scissorArea,
    @Nullable ScreenRectangle bounds
) implements GuiElementRenderState {
    public void buildVertices(VertexConsumer vertexConsumer) {
        for (int i = 0; i < this.vertexCount; i++) {
            vertexConsumer.addVertexWith2DPose(this.pose, this.xs[i], this.ys[i]).setColor(this.colors[i]);
        }
    }

    public TextureSetup textureSetup() {
        return TextureSetup.noTexture();
    }
}
