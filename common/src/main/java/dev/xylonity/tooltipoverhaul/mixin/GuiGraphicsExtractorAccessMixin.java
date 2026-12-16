package dev.xylonity.tooltipoverhaul.mixin;

import dev.xylonity.tooltipoverhaul.client.render.gui.GuiAccess;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Objects;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3x2fStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({GuiGraphicsExtractor.class})
public abstract class GuiGraphicsExtractorAccessMixin implements GuiAccess {
    @Shadow
    @Final
    private GuiRenderState guiRenderState;
    @Shadow
    @Final
    private Matrix3x2fStack pose;
    @Unique
    private final Deque<ScreenRectangle> tooltipoverhaul$scissors = new ArrayDeque<>();

    @Inject(
        method = {"enableScissor"},
        at = {@At("TAIL")}
    )
    private void tooltipoverhaul$pushScissor(int x0, int y0, int x1, int y1, CallbackInfo ci) {
        ScreenRectangle rectangle = new ScreenRectangle(x0, y0, x1 - x0, y1 - y0).transformAxisAligned(this.pose);
        ScreenRectangle last = this.tooltipoverhaul$scissors.peekLast();
        this.tooltipoverhaul$scissors.addLast(last == null ? rectangle : Objects.requireNonNullElse(rectangle.intersection(last), ScreenRectangle.empty()));
    }

    @Inject(
        method = {"disableScissor"},
        at = {@At("TAIL")}
    )
    private void tooltipoverhaul$popScissor(CallbackInfo ci) {
        this.tooltipoverhaul$scissors.pollLast();
    }

    @Override
    public GuiRenderState tooltipoverhaul$renderState() {
        return this.guiRenderState;
    }

    @Nullable
    @Override
    public ScreenRectangle tooltipoverhaul$scissor() {
        return this.tooltipoverhaul$scissors.peekLast();
    }
}
