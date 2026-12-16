package dev.xylonity.tooltipoverhaul.client.render.gui;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.ColorTargetState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderPipeline.Snippet;
import com.mojang.blaze3d.platform.DestFactor;
import com.mojang.blaze3d.platform.SourceFactor;
import com.mojang.blaze3d.shaders.UniformType;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat.Mode;
import dev.xylonity.tooltipoverhaul.TooltipOverhaul;

public final class TooltipPipelines {
    public static final BlendFunction ADDITIVE_GLOW = new BlendFunction(
        SourceFactor.SRC_ALPHA, DestFactor.ONE, SourceFactor.ONE, DestFactor.ONE_MINUS_SRC_ALPHA
    );
    public static final BlendFunction ADDITIVE_GLOW_PREMULTIPLIED = new BlendFunction(
        SourceFactor.ONE, DestFactor.ONE, SourceFactor.ONE, DestFactor.ONE_MINUS_SRC_ALPHA
    );
    private static final Snippet MATRICES_PROJECTION = RenderPipeline.builder(new Snippet[0])
        .withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER)
        .withUniform("Projection", UniformType.UNIFORM_BUFFER)
        .buildSnippet();
    public static final RenderPipeline GUI_TRANSLUCENT = RenderPipeline.builder(new Snippet[]{MATRICES_PROJECTION})
        .withLocation(TooltipOverhaul.pathOf("pipeline/gui_translucent"))
        .withVertexShader("core/gui")
        .withFragmentShader("core/gui")
        .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
        .withCull(false)
        .withVertexFormat(DefaultVertexFormat.POSITION_COLOR, Mode.QUADS)
        .build();
    public static final RenderPipeline GUI_ADDITIVE = RenderPipeline.builder(new Snippet[]{MATRICES_PROJECTION})
        .withLocation(TooltipOverhaul.pathOf("pipeline/gui_additive"))
        .withVertexShader("core/gui")
        .withFragmentShader("core/gui")
        .withColorTargetState(new ColorTargetState(ADDITIVE_GLOW))
        .withCull(false)
        .withVertexFormat(DefaultVertexFormat.POSITION_COLOR, Mode.QUADS)
        .build();
    public static final RenderPipeline GUI_TEXTURED_ADDITIVE_PREMULTIPLIED = RenderPipeline.builder(new Snippet[]{MATRICES_PROJECTION})
        .withLocation(TooltipOverhaul.pathOf("pipeline/gui_textured_additive_premultiplied"))
        .withVertexShader("core/position_tex_color")
        .withFragmentShader("core/position_tex_color")
        .withSampler("Sampler0")
        .withColorTargetState(new ColorTargetState(ADDITIVE_GLOW_PREMULTIPLIED))
        .withCull(false)
        .withVertexFormat(DefaultVertexFormat.POSITION_TEX_COLOR, Mode.QUADS)
        .build();
    public static final RenderPipeline EFFECT_FIELD = RenderPipeline.builder(new Snippet[]{MATRICES_PROJECTION})
        .withLocation(TooltipOverhaul.pathOf("pipeline/effect_field"))
        .withVertexShader(TooltipOverhaul.pathOf("core/effect_field"))
        .withFragmentShader(TooltipOverhaul.pathOf("core/effect_field"))
        .withUniform("EffectField", UniformType.UNIFORM_BUFFER)
        .withColorTargetState(new ColorTargetState(ADDITIVE_GLOW))
        .withCull(false)
        .withVertexFormat(DefaultVertexFormat.POSITION, Mode.QUADS)
        .build();

    private TooltipPipelines() {
    }

    public static boolean isPremultiplied(RenderPipeline pipeline) {
        return pipeline.getColorTargetState().blendFunction().map(blend -> blend.sourceColor() == SourceFactor.ONE).orElse(false);
    }
}
