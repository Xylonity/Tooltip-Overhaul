package dev.xylonity.tooltipoverhaul.client.style.effect.internal;

import dev.xylonity.tooltipoverhaul.client.render.TooltipRenderer;

/// For how long the item has been under the cursor
/// TODO: prolly refactor into util class
public record EffectSubject(
        float hover
) {

    static final EffectSubject NONE = new EffectSubject(2);

    static EffectSubject current() {
        return new EffectSubject((float) EffectRuntime.animationSeconds(TooltipRenderer.ICON_COUNTER));
    }

    /**
     * Progress of an entrance that takes these seconds and slower towards the end
     */
    public float entrance(float seconds) {
        final float left = 1 - Math.min(1, hover / seconds);
        return 1 - left * left * left;
    }

}
