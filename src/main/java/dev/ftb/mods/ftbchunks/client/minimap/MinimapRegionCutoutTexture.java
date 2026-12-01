package dev.ftb.mods.ftbchunks.client.minimap;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.util.ResourceLocation;

import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;

import dev.ftb.mods.ftbchunks.FTBChunks;
import dev.ftb.mods.ftbchunks.api.FTBChunksAPI;
import dev.ftb.mods.ftbchunks.client.map.MapDimension;
import dev.ftb.mods.ftbchunks.client.map.MapRegion;
import dev.ftb.mods.ftbchunks.client.map.MapRegionTexture;
import dev.ftb.mods.ftbchunks.config.FTBChunksClientConfig;
import dev.ftb.mods.ftblibrary.math.XZ;
import dev.ftb.mods.ftblibrary.modern.resources.ResourceKey;
import dev.ftb.mods.ftblibrary.modern.world.level.Level;

/// The TILES x TILES chunks around the player, copied out of the region textures into one texture for the minimap.
/// 1.7.10: a `DynamicTexture` (ARGB pixels kept in memory, as the region textures' are); the filter mode is set on
/// the GL texture after each upload (upstream picks a sampler).
public class MinimapRegionCutoutTexture {

    public static final ResourceLocation ID = FTBChunksAPI.id("minimap_region_cutout_texture");

    private final DynamicTexture texture;

    public MinimapRegionCutoutTexture() {
        var size = FTBChunks.MINIMAP_SIZE;
        texture = new DynamicTexture(size, size);
        Minecraft.getMinecraft()
            .getTextureManager()
            .loadTexture(ID, texture);
    }

    public void update(ResourceKey<Level> key, XZ chunkPos) {
        if (MapDimension.getCurrent()
            .isEmpty()) {
            return;
        }
        MapDimension dim = MapDimension.getCurrent()
            .get();
        if (dim.dimension != key) {
            return;
        }

        var size = FTBChunks.MINIMAP_SIZE;
        int[] image = texture.getTextureData();
        java.util.Arrays.fill(image, 0);

        // The TILES x TILES window of chunks can only ever straddle at most 2 regions on each axis
        // (regions are 32x32 chunks, and TILES < 32), so split each axis into contiguous runs of
        // chunks that share the same region and copy one rectangular block per region touched
        // (at most 4 copies total) instead of one per chunk.
        int[] regionSplitX = regionSplits(chunkPos.x());
        int[] regionSplitZ = regionSplits(chunkPos.z());

        for (int ix = 0; ix < regionSplitX.length - 1; ix++) {
            int x1 = regionSplitX[ix];
            int x2 = regionSplitX[ix + 1];
            int ox = chunkPos.x() + x1 - FTBChunks.TILE_OFFSET;

            for (int iz = 0; iz < regionSplitZ.length - 1; iz++) {
                int z1 = regionSplitZ[iz];
                int z2 = regionSplitZ[iz + 1];
                int oz = chunkPos.z() + z1 - FTBChunks.TILE_OFFSET;

                MapRegion region = dim.getRegion(XZ.regionFromChunk(ox, oz));
                MapRegionTexture regionTexture = region.regionTexture();
                DynamicTexture dynamicTexture = regionTexture.bakedTexture();

                if (dynamicTexture == null) {
                    // Trigger baking if not already in progress
                    regionTexture.requestBake();
                    continue;
                }

                int[] regionImage = dynamicTexture.getTextureData();
                int imgSize = 512;
                int chunksPerRegion = imgSize / 16;

                int srcX = (ox & (chunksPerRegion - 1)) * 16;
                int srcZ = (oz & (chunksPerRegion - 1)) * 16;
                int dstX = x1 * 16;
                int dstZ = z1 * 16;
                int w = (x2 - x1) * 16;
                int h = (z2 - z1) * 16;

                for (int row = 0; row < h; row++) {
                    System.arraycopy(regionImage, srcX + (srcZ + row) * imgSize, image, dstX + (dstZ + row) * size, w);
                }
            }
        }

        texture.updateDynamicTexture();

        // filtering: linear when zoomed out far enough, nearest otherwise; clamped at the edges
        int filter = FTBChunksClientConfig.shouldBlurTexture(FTBChunksClientConfig.MINIMAP_ZOOM.get()) ? GL11.GL_LINEAR
            : GL11.GL_NEAREST;
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, texture.getGlTextureId());
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, filter);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, filter);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
    }

    // Splits the [0, FTBChunks.TILES) tile index range on the given axis into contiguous runs of
    // chunks that fall within the same region, given the axis' centre chunk coordinate. Returned as
    // boundary indices, e.g. {0, 5, 15} means tiles [0,5) are in one region and [5,15) are in the next.
    private static int[] regionSplits(int centreChunk) {
        int firstRegion = (centreChunk - FTBChunks.TILE_OFFSET) >> 5;
        for (int m = 1; m < FTBChunks.TILES; m++) {
            if (((centreChunk + m - FTBChunks.TILE_OFFSET) >> 5) != firstRegion) {
                return new int[] { 0, m, FTBChunks.TILES };
            }
        }
        return new int[] { 0, FTBChunks.TILES };
    }
}
