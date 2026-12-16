package dev.xylonity.tooltipoverhaul.client.style.animation;

import com.mojang.math.Axis;
import dev.xylonity.tooltipoverhaul.client.layer.ITooltipLayer;
import dev.xylonity.tooltipoverhaul.client.render.TooltipContext;
import dev.xylonity.tooltipoverhaul.client.render.gui.ColorModulator;
import dev.xylonity.tooltipoverhaul.client.util.AnimationUtils;
import dev.xylonity.tooltipoverhaul.config.TooltipsConfig;
import net.minecraft.world.phys.Vec2;
import org.jetbrains.annotations.Nullable;

public final class TooltipAnimator {
    private static final float POP_MIN_SCALE = 0.8F;
    private static final float RISE_DISTANCE = 18.0F;
    private static final float UNFOLD_MIN_SCALE = 0.05F;
    private static final float ZOOM_MIN_SCALE = 0.3F;
    private static final float SLIDE_DISTANCE = 16.0F;
    private static final float SWING_MIN_SCALE = 0.9F;
    private static final float SWING_ANGLE = -16.0F;
    private static final float SQUASH_WIDE = 1.4F;
    private static final float SQUASH_SHORT = 0.6F;
    private static final float CARD_UP_ANGLE = -12.0F;
    private static final float CARD_DOWN_ANGLE = 12.0F;
    private static final float SHAKE_AMPLITUDE = 4.0F;
    public static final String MATCH_APPEAR = "match_appear";

    public static float duration(@Nullable TooltipContext context) {
        float duration = context != null && context.getFrameData() != null
            ? context.getFrameData().getTooltipAnimationDuration()
            : TooltipsConfig.TOOLTIP_ANIMATION_DURATION;
        return Math.max(duration, 1.0E-4F);
    }

    public static TooltipAnimation animation(@Nullable TooltipContext context) {
        return animation(context, false);
    }

    public static TooltipAnimation animation(@Nullable TooltipContext context, boolean out) {
        if (!TooltipsConfig.REDUCED_MOTION && (context == null || !context.isPinned())) {
            boolean framed = context != null && context.getFrameData() != null;
            String appear = framed ? context.getFrameData().getTooltipAppearAnimation() : TooltipsConfig.TOOLTIP_APPEAR_ANIMATION;
            if (!out) {
                return TooltipAnimation.fromString(appear);
            } else {
                String disappear = framed ? context.getFrameData().getTooltipDisappearAnimation() : TooltipsConfig.TOOLTIP_DISAPPEAR_ANIMATION;
                return TooltipAnimation.fromString("match_appear".equalsIgnoreCase(disappear == null ? "" : disappear.trim()) ? appear : disappear);
            }
        } else {
            return TooltipAnimation.fromString("none");
        }
    }

    public static void render(TooltipContext context, boolean out, float progress) {
        TooltipAnimation animation = animation(context, out);
        TooltipAnimator.Transform transform = computeTransform(animation, out, AnimationUtils.clamp01(progress));
        boolean faded = transform.alpha < 1.0F;
        if (faded) {
            ColorModulator.pushAlpha(transform.alpha);
        }

        context.anchorPose3D();
        context.pushPose();

        try {
            boolean transformed = transform.scaleX != 1.0F
                || transform.scaleY != 1.0F
                || transform.rotation != 0.0F
                || transform.offsetX != 0.0F
                || transform.offsetY != 0.0F;
            if (transformed) {
                Vec2 position = context.getTooltipPosition();
                Vec2 size = context.getTooltipSize();
                float pivotX = position.x + size.x * transform.originX;
                float pivotY = position.y + size.y * transform.originY;
                context.translate(transform.offsetX, transform.offsetY, 0.0F);
                context.translate(pivotX, pivotY, 0.0F);
                if (transform.rotation != 0.0F) {
                    context.multiply(Axis.ZP, transform.rotation);
                }

                context.scale(transform.scaleX, transform.scaleY, 1.0F);
                context.translate(-pivotX, -pivotY, 0.0F);
            }

            for (ITooltipLayer layer : context.getTooltipLayers()) {
                context.runDeferred(layer.getLayerDepth().getZ());
                layer.renderInternal(context);
            }

            context.runDeferred(Integer.MAX_VALUE);
        } finally {
            context.popPose();
            if (faded) {
                ColorModulator.pop();
            }
        }
    }

    private static TooltipAnimator.Transform computeTransform(TooltipAnimation animation, boolean out, float progress) {
        TooltipAnimator.Transform transform = new TooltipAnimator.Transform();
        float shown = out ? 1.0F - AnimationUtils.easeInQuad(progress) : AnimationUtils.easeOutQuad(progress);
        float bounced = out ? 1.0F - AnimationUtils.easeInQuad(progress) : AnimationUtils.easeOutBack(progress);
        switch (animation) {
            case FADE:
                transform.alpha = shown;
                break;
            case POP:
                setScale(transform, AnimationUtils.lerp(0.8F, 1.0F, bounced));
                transform.alpha = shown;
                break;
            case RISE:
                transform.offsetY = AnimationUtils.lerp(18.0F, 0.0F, bounced);
                transform.alpha = shown;
                break;
            case UNFOLD:
                transform.scaleY = AnimationUtils.lerp(0.05F, 1.0F, shown);
                transform.originY = 0.0F;
                transform.alpha = shown;
                break;
            case ZOOM:
                setScale(transform, AnimationUtils.lerp(0.3F, 1.0F, shown));
                transform.alpha = shown;
                break;
            case SLIDE:
                transform.offsetX = AnimationUtils.lerp(-16.0F, 0.0F, shown);
                transform.alpha = shown;
                break;
            case SWING:
                setScale(transform, AnimationUtils.lerp(0.9F, 1.0F, bounced));
                transform.rotation = AnimationUtils.lerp(-16.0F, 0.0F, bounced);
                transform.alpha = shown;
                break;
            case EMERGE:
                setScale(transform, shown);
                transform.originX = 0.0F;
                transform.originY = 0.0F;
                transform.alpha = shown;
                break;
            case SQUASH:
                transform.scaleX = AnimationUtils.lerp(1.4F, 1.0F, bounced);
                transform.scaleY = AnimationUtils.lerp(0.6F, 1.0F, bounced);
                transform.alpha = out ? shown : AnimationUtils.clamp01(progress * 3.0F);
                break;
            case CARD:
                transform.originX = 0.0F;
                transform.originY = 0.0F;
                transform.rotation = out ? AnimationUtils.lerp(0.0F, 12.0F, 1.0F - shown) : AnimationUtils.lerp(-12.0F, 0.0F, shown);
                transform.alpha = shown;
                break;
            case SHAKE:
                if (!out) {
                    transform.offsetX = (float)Math.sin(progress * Math.PI * 6.0) * (1.0F - progress) * 4.0F;
                }

                transform.alpha = out ? shown : AnimationUtils.clamp01(progress * 2.5F);
        }

        return transform;
    }

    private static void setScale(TooltipAnimator.Transform transform, float scale) {
        transform.scaleX = scale;
        transform.scaleY = scale;
    }

    private static final class Transform {
        private float scaleX = 1.0F;
        private float scaleY = 1.0F;
        private float alpha = 1.0F;
        private float offsetX = 0.0F;
        private float offsetY = 0.0F;
        private float rotation = 0.0F;
        private float originX = 0.5F;
        private float originY = 0.5F;
    }
}
