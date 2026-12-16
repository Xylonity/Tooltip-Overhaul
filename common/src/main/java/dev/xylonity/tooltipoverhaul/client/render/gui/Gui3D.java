package dev.xylonity.tooltipoverhaul.client.render.gui;

import com.mojang.blaze3d.platform.Lighting.Entry;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.commands.RenderPass;
import java.util.Optional;
import java.util.OptionalDouble;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import net.minecraft.client.renderer.item.TrackingItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3f;
import org.joml.Matrix3x2f;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector3f;

public final class Gui3D {
    private static final int FULL_BRIGHT = 15728880;
    private static final Matrix3x2f IDENTITY = new Matrix3x2f();

    private Gui3D() {
    }

    public static void item(GuiGraphicsExtractor graphics, Matrix4fc model, ItemStack stack, @Nullable LivingEntity owner, @Nullable Level level, int seed) {
        if (!stack.isEmpty()) {
            TrackingItemStackRenderState state = new TrackingItemStackRenderState();
            Minecraft.getInstance().getItemModelResolver().updateForTopItem(state, stack, ItemDisplayContext.GUI, level, owner, seed);
            if (!state.isEmpty()) {
                Matrix4f transform = new Matrix4f(model).scale(16.0F, -16.0F, 16.0F);
                ScreenRectangle area = project(graphics, transform, -1.0F, -1.0F, -1.0F, 1.0F, 1.0F, 1.0F);
                if (area != null) {
                    OffscreenRenderer.draw(
                        graphics,
                        IDENTITY,
                        area.left(),
                        area.top(),
                        area.right(),
                        area.bottom(),
                        OffscreenRenderer.guiScale(),
                        RenderPipelines.GUI_TEXTURED_PREMULTIPLIED_ALPHA,
                        false,
                        null,
                        target -> {
                            Minecraft minecraft = Minecraft.getInstance();
                            minecraft.gameRenderer.lighting().setupFor(state.usesBlockLight() ? Entry.ITEMS_3D : Entry.ITEMS_FLAT);
                            SubmitNodeStorage storage = new SubmitNodeStorage();
                            state.submit(poseOf(transform), storage, 15728880, OverlayTexture.NO_OVERLAY, 0);
                            renderFeatures(target, storage);
                        }
                    );
                }
            }
        }
    }

    public static <E extends Entity> void entity(
        GuiGraphicsExtractor graphics, Matrix4fc model, E entity, float minX, float minY, float minZ, float maxX, float maxY, float maxZ
    ) {
        EntityRenderDispatcher dispatcher = Minecraft.getInstance().getEntityRenderDispatcher();
        EntityRenderState state = dispatcher.getRenderer(entity).createRenderState(entity, 1.0F);
        state.shadowPieces.clear();
        state.outlineColor = 0;
        state.lightCoords = 15728880;
        Matrix4f transform = new Matrix4f(model);
        ScreenRectangle area = project(graphics, transform, minX, minY, minZ, maxX, maxY, maxZ);
        if (area != null) {
            OffscreenRenderer.draw(
                graphics,
                IDENTITY,
                area.left(),
                area.top(),
                area.right(),
                area.bottom(),
                OffscreenRenderer.guiScale(),
                RenderPipelines.GUI_TEXTURED_PREMULTIPLIED_ALPHA,
                false,
                null,
                target -> {
                    Minecraft minecraft = Minecraft.getInstance();
                    minecraft.gameRenderer.lighting().setupFor(Entry.ENTITY_IN_UI);
                    SubmitNodeStorage storage = new SubmitNodeStorage();
                    dispatcher.submit(state, new CameraRenderState(), 0.0, 0.0, 0.0, poseOf(transform), storage);
                    renderFeatures(target, storage);
                }
            );
        }
    }

    private static void renderFeatures(OffscreenRenderer.Target target, SubmitNodeStorage storage) {
        FeatureRenderDispatcher dispatcher = Minecraft.getInstance().gameRenderer.featureRenderDispatcher();
        try (
            FeatureRenderDispatcher.PreparedFrame frame = dispatcher.prepareFrame(storage);
            RenderPass pass = RenderSystem.getDevice()
                .createCommandEncoder()
                .createRenderPass(() -> "Tooltip Overhaul 3D preview", target.colorView(), Optional.empty(), target.depthView(), OptionalDouble.empty())
        ) {
            RenderSystem.bindDefaultUniforms(pass);
            FeatureRenderDispatcher.renderAllFeatures(pass, frame);
        }
    }

    private static PoseStack poseOf(Matrix4f transform) {
        PoseStack poseStack = new PoseStack();
        poseStack.last().pose().set(transform);
        Matrix3f normal = poseStack.last().normal();
        normal.set(transform).invert().transpose();
        float scale = (float)Math.cbrt(Math.abs(normal.determinant()));
        if (scale > 1.0E-8F && Float.isFinite(scale)) {
            normal.scale(1.0F / scale);
        } else {
            normal.identity();
        }

        return poseStack;
    }

    @Nullable
    private static ScreenRectangle project(
        GuiGraphicsExtractor graphics, Matrix4f transform, float minX, float minY, float minZ, float maxX, float maxY, float maxZ
    ) {
        float left = Float.POSITIVE_INFINITY;
        float top = Float.POSITIVE_INFINITY;
        float right = Float.NEGATIVE_INFINITY;
        float bottom = Float.NEGATIVE_INFINITY;
        Vector3f corner = new Vector3f();

        for (int i = 0; i < 8; i++) {
            transform.transformPosition((i & 1) == 0 ? minX : maxX, (i & 2) == 0 ? minY : maxY, (i & 4) == 0 ? minZ : maxZ, corner);
            left = Math.min(left, corner.x);
            top = Math.min(top, corner.y);
            right = Math.max(right, corner.x);
            bottom = Math.max(bottom, corner.y);
        }

        if (Float.isFinite(left) && Float.isFinite(top) && Float.isFinite(right) && Float.isFinite(bottom)) {
            int x0 = Math.max(0, (int)Math.floor(left) - 1);
            int y0 = Math.max(0, (int)Math.floor(top) - 1);
            int x1 = Math.min(graphics.guiWidth(), (int)Math.ceil(right) + 1);
            int y1 = Math.min(graphics.guiHeight(), (int)Math.ceil(bottom) + 1);
            return x1 > x0 && y1 > y0 ? new ScreenRectangle(x0, y0, x1 - x0, y1 - y0) : null;
        } else {
            return null;
        }
    }
}
