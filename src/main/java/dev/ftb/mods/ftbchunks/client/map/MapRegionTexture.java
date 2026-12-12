package dev.ftb.mods.ftbchunks.client.map;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.util.ResourceLocation;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jspecify.annotations.Nullable;

import dev.ftb.mods.ftbchunks.api.FTBChunksAPI;
import dev.ftb.mods.ftbchunks.client.FTBChunksClient;
import dev.ftb.mods.ftbchunks.util.RetryTracker;

public class MapRegionTexture {

    private static final Logger LOGGER = LogManager.getLogger("FTB Chunks");

    private final MapRegion region;
    private final ResourceLocation textureID;

    private boolean baking;
    private boolean bakeRequested;
    @Nullable
    private DynamicTexture texture;

    private final RetryTracker retryTracker = new RetryTracker();

    public MapRegionTexture(MapRegion region) {
        this.region = region;
        this.textureID = makeTextureId(region);
    }

    private static ResourceLocation makeTextureId(MapRegion region) {
        String id = region.dimension.dimension.identifier()
            .toString()
            .replace(':', '_');
        return FTBChunksAPI.id(id + "/" + region.pos.x() + "_" + region.pos.z());
    }

    @Nullable
    public ResourceLocation getTextureID() {
        if (!isBaking() && texture == null) {
            requestBake();
            return null;
        }

        if (texture == null) {
            return null;
        }

        // This texture is actually being drawn right now - keep the region "fresh" so the stale-data
        // reaper doesn't release it (and close this very texture) while it's still on screen.
        region.touch();
        return textureID;
    }

    public void requestBake() {
        bakeRequested = true;
        bakeIfNeeded();
    }

    private void bakeIfNeeded() {
        if (!bakeRequested || baking
            || !retryTracker.readyToTry()
            || region.dimension.getManager()
                .isInvalid()) {
            return;
        }

        bakeRequested = false;
        baking = true;

        RenderMapImageTask task = new RenderMapImageTask(
            this.region,
            image -> Minecraft.getMinecraft()
                .func_152344_a(() -> upload(image)) // addScheduledTask
        );

        FTBChunksClient.MAP_EXECUTOR.execute(() -> {
            try {
                task.runMapTask();
                retryTracker.succeeded();
            } catch (Exception ex) {
                retryTracker.failed();
                LOGGER.error(
                    "Failed to bake map region texture for {} (attempt {}), retrying in {} ms",
                    region,
                    retryTracker.failureCount(),
                    retryTracker.getDelay(),
                    ex);
            } finally {
                Minecraft.getMinecraft()
                    .func_152344_a(() -> {
                        baking = false;
                        // A claim may have changed after the running bake read this region.
                        bakeIfNeeded();
                    });
            }
        });
    }

    private void upload(MapImage image) {
        if (region.dimension.getManager()
            .isInvalid()) {
            return;
        }
        if (texture == null) {
            // First time - create texture (1.7.10: a GL texture of the image's size, pixels copied in below)
            texture = new DynamicTexture(image.getWidth(), image.getHeight());
            Minecraft.getMinecraft()
                .getTextureManager()
                .loadTexture(textureID, this.texture);
        }
        // copy the pixels and upload them
        System.arraycopy(image.pixels(), 0, texture.getTextureData(), 0, image.pixels().length);
        texture.updateDynamicTexture();
        FTBChunksClient.INSTANCE.getMinimapRenderer()
            .requestTextureRefresh();
    }

    public void close() {
        if (texture == null) {
            throw new IllegalStateException("Texture is null");
        }

        try {
            // deletes the GL texture too
            Minecraft.getMinecraft()
                .getTextureManager()
                .deleteTexture(textureID);
            texture = null;
        } catch (Exception error) {
            LOGGER.error("Failed to release texture", error);
        }
    }

    public boolean isBaking() {
        return baking;
    }

    public boolean isOpen() {
        return texture != null;
    }

    @Nullable
    public DynamicTexture bakedTexture() {
        if (texture != null) {
            // As with getTextureID(), this texture is about to be used for real rendering (minimap) -
            // keep the region fresh so it isn't released out from under the minimap either.
            region.touch();
        }
        return texture;
    }
}
