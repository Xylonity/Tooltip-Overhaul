package dev.xylonity.tooltipoverhaul.client.style.overlay;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import dev.xylonity.tooltipoverhaul.TooltipOverhaul;
import dev.xylonity.tooltipoverhaul.client.layer.LayerDepth;
import dev.xylonity.tooltipoverhaul.client.layer.impl.OverlayLayer;
import dev.xylonity.tooltipoverhaul.client.render.TooltipContext;
import dev.xylonity.tooltipoverhaul.client.util.RenderUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.IoSupplier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.world.phys.Vec2;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

public class DefaultOverlay implements OverlayLayer {

    private static final Map<ResourceLocation, OverlayTexture> TEXTURES = new ConcurrentHashMap<>();

    private final LayerDepth depth;
    private final boolean maskedByText;

    public DefaultOverlay() {
        this(LayerDepth.OVERLAY, false);
    }

    /**
     * whether the text has already been drawn at a higher depth so the frame has to leave its pixels untouched
     */
    public DefaultOverlay(LayerDepth depth, boolean maskedByText) {
        this.depth = depth;
        this.maskedByText = maskedByText;
    }

    @Override
    public LayerDepth getLayerDepth() {
        return depth;
    }

    @Override
    public void render(TooltipContext context, Vec2 position) {

        final String rawTexturePath = RenderUtils.getOverlayLocation(context);
        if (rawTexturePath == null || rawTexturePath.isBlank() || rawTexturePath.isEmpty()) {
            return;
        }

        final ResourceLocation textureLocation = TooltipOverhaul.rawPathOf(rawTexturePath);
        final OverlayTexture textureMetadata = textureOf(textureLocation);
        final OverlaySettings settings = textureMetadata.settings();
        final OverlaySettings.Sheet sheet = textureMetadata.sheet();

        final int frameOffset = textureMetadata.currentFrame() * sheet.frameHeight();
        final int[] columns = sheet.columns();
        final int[] rows = sheet.rows();

        final int x = (int) position.x;
        final int y = (int) position.y;
        final int width = (int) context.getTooltipSize().x;
        final int height = (int) context.getTooltipSize().y;

        // Corners are centered a few pixels outside the box corners
        final int leftX = x - columns[0] / 2 - 3 - settings.offsetX();
        final int rightX = x + width - columns[2] / 2 + 2 + settings.offsetX();
        final int topY = y - rows[0] / 2 - 2 - settings.offsetY();
        final int bottomY = y + height - rows[2] / 2 + 2 + settings.offsetY();

        final int centerX = x + width / 2 - 1 - columns[1] / 2;
        final int centerY = y + height / 2 + 1 - rows[1] / 2;

        final int centerU = columns[0];
        final int rightU = columns[0] + columns[1];
        final int middleV = frameOffset + rows[0];
        final int bottomV = frameOffset + rows[0] + rows[1];

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();

        if (maskedByText) {
            context.flush();
            RenderSystem.enableDepthTest();
        }

        // LEFT
        blit(context, textureLocation, textureMetadata, leftX, centerY, 0, middleV, columns[0], rows[1]);

        // RIGHT
        blit(context, textureLocation, textureMetadata, rightX, centerY, rightU, middleV, columns[2], rows[1]);

        // TOP LEFT
        blit(context, textureLocation, textureMetadata, leftX, topY, 0, frameOffset, columns[0], rows[0]);

        // TOP RIGHT
        blit(context, textureLocation, textureMetadata, rightX, topY, rightU, frameOffset, columns[2], rows[0]);

        // BOTTOM LEFT
        blit(context, textureLocation, textureMetadata, leftX, bottomY, 0, bottomV, columns[0], rows[2]);

        // BOTTOM RIGHT
        blit(context, textureLocation, textureMetadata, rightX, bottomY, rightU, bottomV, columns[2], rows[2]);

        // TOP
        blit(context, textureLocation, textureMetadata, centerX, topY, centerU, frameOffset, columns[1], rows[0]);

        // BOTTOM
        blit(context, textureLocation, textureMetadata, centerX, bottomY, centerU, bottomV, columns[1], rows[2]);

        RenderSystem.disableBlend();
    }

    private static void blit(TooltipContext context, ResourceLocation texture, OverlayTexture metadata, int x, int y, int u, int v, int width, int height) {
        if (width > 0 && height > 0) {
            context.getGraphics().blit(texture, x, y, u, v, width, height, metadata.width(), metadata.height());
        }

    }

    public static OverlayTexture textureOf(ResourceLocation texture) {
        return TEXTURES.computeIfAbsent(texture, DefaultOverlay::readTexture);
    }

    public static void reset() {
        TEXTURES.clear();
    }

    private static OverlayTexture readTexture(ResourceLocation texture) {
        final int fallback = 132;
        try {
            final Optional<Resource> resource = Minecraft.getInstance().getResourceManager().getResource(texture);
            if (resource.isEmpty()) {
                return OverlayTexture.of(fallback, fallback, OverlaySettings.DEFAULT);
            }

            try (InputStream inputStream = resource.get().open(); NativeImage img = NativeImage.read(inputStream)) {
                return OverlayTexture.of(img.getWidth(), img.getHeight(), readSettings(texture, resource.get()));
            }

        }
        catch (Exception exception) {
            TooltipOverhaul.LOGGER.error("Failed to read texture {}: {}", texture, exception.toString());
            return OverlayTexture.of(fallback, fallback, OverlaySettings.DEFAULT);
        }

    }

    /**
     * Reads the .png.mcmeta from the same pack as the texture (like vanilla does)
     */
    private static OverlaySettings readSettings(ResourceLocation texture, Resource resource) {
        final IoSupplier<InputStream> metadata = resource.source().getResource(PackType.CLIENT_RESOURCES, texture.withSuffix(".mcmeta"));
        if (metadata == null) {
            return OverlaySettings.DEFAULT;
        }

        try (final Reader reader = new InputStreamReader(metadata.get(), StandardCharsets.UTF_8)) {
            final JsonElement section = JsonParser.parseReader(reader).getAsJsonObject().get(OverlaySettings.SECTION);
            if (section == null) {
                return OverlaySettings.DEFAULT;
            }

            if (!section.isJsonObject()) {
                throw new IllegalStateException(OverlaySettings.SECTION + " must be an object");
            }

            return OverlaySettings.parse(section.getAsJsonObject());
        }
        catch (Exception exception) {
            TooltipOverhaul.LOGGER.error("Invalid {}.mcmeta, using the default config: {}", texture, exception.getMessage());
            return OverlaySettings.DEFAULT;
        }

    }

    public record OverlayTexture(
            int width,
            int height,
            OverlaySettings settings,
            OverlaySettings.Sheet sheet
    ) {

        static OverlayTexture of(int width, int height, OverlaySettings settings) {
            return new OverlayTexture(width, height, settings, settings.cut(width, height));
        }

        public int currentFrame() {
            return settings.frameAt(System.currentTimeMillis(), sheet.frameCount());
        }

    }

}