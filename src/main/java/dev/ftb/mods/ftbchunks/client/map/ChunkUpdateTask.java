package dev.ftb.mods.ftbchunks.client.map;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.world.EnumSkyBlock;
import net.minecraft.world.World;
import net.minecraft.world.biome.BiomeGenBase;
import net.minecraft.world.chunk.Chunk;

import org.apache.commons.lang3.mutable.MutableInt;
import org.jspecify.annotations.Nullable;

import dev.ftb.mods.ftbchunks.client.ColorMapLoader;
import dev.ftb.mods.ftbchunks.client.map.color.BlockColor;
import dev.ftb.mods.ftbchunks.client.map.color.CustomBlockColor;
import dev.ftb.mods.ftbchunks.util.HeightUtils;
import dev.ftb.mods.ftblibrary.icon.Color4I;
import dev.ftb.mods.ftblibrary.math.XZ;
import dev.ftb.mods.ftblibrary.modern.resources.ResourceKey;
import dev.ftb.mods.ftblibrary.modern.util.Mth;
import dev.ftb.mods.ftblibrary.modern.util.Util;
import dev.ftb.mods.ftblibrary.modern.world.level.ChunkPos;
import dev.ftb.mods.ftblibrary.modern.world.level.Level;

/// Scans a chunk's columns into its map region (heights, water, block light, biome tints, block palette index).
/// 1.7.10: the scan starts above the chunk's highest non-empty section (the heightmap leaves out see-through blocks
/// such as flowers, which the map shows), biome tints come from `BiomeGenBase`, and water's colour is the water
/// texture's average times the biome's water multiplier (1.7.10 water is coloured by its texture, modern water by
/// the biome).
public class ChunkUpdateTask implements MapTask {

    private static final int[] ALL_BLOCKS = Util.make(new int[256], array -> {
        for (int i = 0; i < 256; i++) {
            array[i] = i;
        }
    });
    private static long debugLastTime = 0L;
    @Nullable
    private static Color4I waterColor;

    @Nullable
    private MapManager manager;
    private final World level;
    private final Chunk chunkAccess;
    private final ChunkPos chunkPos;
    private final int[] blocksToUpdate;

    public ChunkUpdateTask(@Nullable MapManager manager, World level, Chunk chunkAccess, ChunkPos chunkPos) {
        this(manager, level, chunkAccess, chunkPos, ALL_BLOCKS);
    }

    public ChunkUpdateTask(@Nullable MapManager manager, World level, Chunk chunkAccess, ChunkPos chunkPos,
        int[] blocksToUpdate) {
        this.manager = manager;
        this.level = level;
        this.chunkAccess = chunkAccess;
        this.chunkPos = chunkPos;
        this.blocksToUpdate = blocksToUpdate;
    }

    public static void init() {
        debugLastTime = 0L;
        waterColor = null;
    }

    public static long getDebugLastTime() {
        return debugLastTime;
    }

    private static int waterBaseColor() {
		Color4I c = waterColor;
		if (c == null) {
			BlockColor col = ColorMapLoader.getBlockColor(Blocks.water, 0);
			c = col instanceof CustomBlockColor(Color4I color) ? color : Color4I.rgb(0x3F76E4);
			waterColor = c;
		}
		return c.rgb() & 0xFFFFFF;
	}

    private static int multiply(int rgb, int tint) {
        int r = ((rgb >> 16) & 0xFF) * ((tint >> 16) & 0xFF) / 255;
        int g = ((rgb >> 8) & 0xFF) * ((tint >> 8) & 0xFF) / 255;
        int b = (rgb & 0xFF) * (tint & 0xFF) / 255;
        return (r << 16) | (g << 8) | b;
    }

    @Override
    public void runMapTask() throws Exception {
        if (manager == null) {
            manager = MapManager.getInstance()
                .orElse(null);
        }

        if (manager == null || manager.isInvalid() || !chunkAccess.isChunkLoaded) {
            return;
        }

        long startTime = System.nanoTime();

        ResourceKey<Level> dimId = Level.dimension(level);

        MapChunk mapChunk = manager.getDimension(dimId)
            .getRegion(XZ.regionFromChunk(chunkPos))
            .getDataBlocking()
            .getChunk(XZ.of(chunkPos));
        MapRegionData data = mapChunk.getRegionData();

        int blockX = chunkPos.getMinBlockX();
        int blockZ = chunkPos.getMinBlockZ();
        int startY = Math.min(chunkAccess.getTopFilledSegment() + 16, level.getHeight() - 1);
        MutableInt column = new MutableInt();

        boolean changed = false;
        boolean versionChange = mapChunk.getVersion() != MapChunk.VERSION;

        if (versionChange) {
            mapChunk.setVersion(MapChunk.VERSION);
            changed = true;
        }

        for (int wi : blocksToUpdate) {
            int wx = wi % 16;
            int wz = wi / 16;
            int x = blockX + wx;
            int z = blockZ + wz;
            column.setValue(level.provider.hasNoSky ? level.getActualHeight() - 1 : startY);
            int waterY = Mth
                .clamp(HeightUtils.getHeight(level, chunkAccess, x, z, column), Short.MIN_VALUE, Short.MAX_VALUE);
            int height = column.intValue();

            int ax = mapChunk.getPos()
                .x() * 16 + wx;
            int az = mapChunk.getPos()
                .z() * 16 + wz;
            int index = ax + az * 512;

            int waterLightAndBiome0 = data.waterLightAndBiome[index] & 0xFFFF;
            int blockIndex0 = data.getBlockIndex(index);
            int height0 = data.height[index]; // Get old height

            Block block;
            int meta;
            int lightY;
            if (height == HeightUtils.UNKNOWN) {
                block = Blocks.air;
                meta = 0;
                lightY = 0;
            } else {
                block = chunkAccess.getBlock(wx, height, wz);
                meta = chunkAccess.getBlockMetadata(wx, height, wz);
                lightY = waterY == HeightUtils.UNKNOWN ? height : waterY;
            }

            int waterLightAndBiome = (waterLightAndBiome0 & 0b111_11111111); // Clear water and light bits
            waterLightAndBiome |= (waterY != HeightUtils.UNKNOWN) ? (1 << 15) : 0; // Water
            // light of the block above the surface (a solid block's own block light is 0)
            int light = height == HeightUtils.UNKNOWN ? 0
                : chunkAccess
                    .getSavedLightValue(EnumSkyBlock.Block, wx, Math.min(lightY + 1, level.getHeight() - 1), wz);
            waterLightAndBiome |= (light & 15) << 11; // Light

            int blockIndex = manager.getBlockColorIndex(BlockKeys.of(block, meta));

            BiomeGenBase biome = chunkAccess.getBiomeGenForWorldCoords(wx, wz, level.getWorldChunkManager());
            waterLightAndBiome &= 0b11111000_00000000; // Clear biome bits
            waterLightAndBiome |= (manager.getBiomeColorIndex(biome) & 0b111_11111111); // Biome

            if (versionChange || height0 != height) {
                data.height[index] = (short) height;
                changed = true;
            }

            if (versionChange || waterLightAndBiome0 != waterLightAndBiome) {
                data.waterLightAndBiome[index] = (short) waterLightAndBiome;

                if (biome != null && (versionChange
                    || (waterLightAndBiome0 & 0b111_11111111) != (waterLightAndBiome & 0b111_11111111))) {
                    int by = height == HeightUtils.UNKNOWN ? 64 : height;
                    data.foliage[index] = (data.foliage[index] & 0xFF000000)
                        | (biome.getBiomeFoliageColor(x, by, z) & 0xFFFFFF);
                    data.grass[index] = (data.grass[index] & 0xFF000000)
                        | (biome.getBiomeGrassColor(x, by, z) & 0xFFFFFF);
                    data.water[index] = (data.water[index] & 0xFF000000)
                        | multiply(waterBaseColor(), biome.getWaterColorMultiplier() & 0xFFFFFF);
                }

                changed = true;
            }

            if (versionChange || blockIndex0 != blockIndex) {
                data.setBlockIndex(index, blockIndex);
                changed = true;
            }
        }

        if (changed) {
            mapChunk.forceUpdate();
        }

        debugLastTime = System.nanoTime() - startTime;
    }

    @Override
    public String toString() {
        return "ChunkUpdateTask@" + chunkPos;
    }
}
