package dev.xylonity.tooltipoverhaul.client.render.gui;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.renderpearl.api.pipeline.BindGroupLayout;
import com.mojang.renderpearl.api.pipeline.BlendFactor;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.pipeline.UniformType;
import dev.xylonity.tooltipoverhaul.TooltipOverhaul;
import net.minecraft.client.renderer.BindGroupLayouts;

public final class TooltipPipelines {
    public static final BlendFunction ADDITIVE_GLOW = new BlendFunction(BlendFactor.SRC_ALPHA, BlendFactor.ONE, BlendFactor.ONE, BlendFactor.ONE_MINUS_SRC_ALPHA);
    public static final BlendFunction ADDITIVE_GLOW_PREMULTIPLIED = new BlendFunction(BlendFactor.ONE, BlendFactor.ONE, BlendFactor.ONE, BlendFactor.ONE_MINUS_SRC_ALPHA);

    public static final BindGroupLayout EFFECT_FIELD_LAYOUT = BindGroupLayout.builder().withUniform("EffectField", UniformType.UNIFORM_BUFFER).build();

    // Mirrors the vanilla GUI snippets, which are private in 26.3
    private static final RenderPipeline.Snippet MATRICES_PROJECTION = RenderPipeline.builder()
        .withBindGroupLayout(BindGroupLayouts.GLOBALS)
        .withBindGroupLayout(BindGroupLayouts.PROJECTION)
        .withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
        .buildSnippet();

    public static final RenderPipeline GUI_TRANSLUCENT = RenderPipeline.builder(MATRICES_PROJECTION)
        .withLocation(TooltipOverhaul.pathOf("pipeline/gui_translucent"))
        .withVertexShader("core/gui")
        .withFragmentShader("core/gui")
        .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
        .withCull(false)
        .withVertexBinding(0, DefaultVertexFormat.POSITION_COLOR)
        .withPrimitiveTopology(PrimitiveTopology.QUADS)
        .build();
    public static final RenderPipeline GUI_ADDITIVE = RenderPipeline.builder(MATRICES_PROJECTION)
        .withLocation(TooltipOverhaul.pathOf("pipeline/gui_additive"))
        .withVertexShader("core/gui")
        .withFragmentShader("core/gui")
        .withColorTargetState(new ColorTargetState(ADDITIVE_GLOW))
        .withCull(false)
        .withVertexBinding(0, DefaultVertexFormat.POSITION_COLOR)
        .withPrimitiveTopology(PrimitiveTopology.QUADS)
        .build();
    public static final RenderPipeline GUI_TEXTURED_ADDITIVE_PREMULTIPLIED = RenderPipeline.builder(MATRICES_PROJECTION)
        .withLocation(TooltipOverhaul.pathOf("pipeline/gui_textured_additive_premultiplied"))
        .withVertexShader("core/position_tex_color")
        .withFragmentShader("core/position_tex_color")
        .withBindGroupLayout(BindGroupLayouts.SAMPLER0)
        .withColorTargetState(new ColorTargetState(ADDITIVE_GLOW_PREMULTIPLIED))
        .withCull(false)
        .withVertexBinding(0, DefaultVertexFormat.POSITION_TEX_COLOR)
        .withPrimitiveTopology(PrimitiveTopology.QUADS)
        .build();
    public static final RenderPipeline EFFECT_FIELD = RenderPipeline.builder(MATRICES_PROJECTION)
        .withLocation(TooltipOverhaul.pathOf("pipeline/effect_field"))
        .withVertexShader(TooltipOverhaul.pathOf("core/effect_field"))
        .withFragmentShader(TooltipOverhaul.pathOf("core/effect_field"))
        .withBindGroupLayout(EFFECT_FIELD_LAYOUT)
        .withColorTargetState(new ColorTargetState(ADDITIVE_GLOW))
        .withCull(false)
        .withVertexBinding(0, DefaultVertexFormat.POSITION)
        .withPrimitiveTopology(PrimitiveTopology.QUADS)
        .build();

    private TooltipPipelines() {
    }

    public static boolean isPremultiplied(RenderPipeline pipeline) {
        ColorTargetState target = pipeline.getColorTargetStates().isEmpty() ? null : pipeline.getColorTargetStates().get(0);
        return target != null && target.blendFunction().map(blend -> blend.color().sourceFactor() == BlendFactor.ONE).orElse(false);
    }
}
