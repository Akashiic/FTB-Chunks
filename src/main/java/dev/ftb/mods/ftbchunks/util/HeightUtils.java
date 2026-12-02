package dev.ftb.mods.ftbchunks.util;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.init.Blocks;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;

import org.apache.commons.lang3.mutable.MutableInt;
import org.jspecify.annotations.Nullable;

import dev.ftb.mods.ftbchunks.client.ColorMapLoader;
import dev.ftb.mods.ftbchunks.data.CustomMinYRegistry;
import dev.ftb.mods.ftblibrary.modern.core.BlockPos;
import dev.ftb.mods.ftblibrary.modern.util.Mth;

/// Finding the visible surface of a column, for the map (client) and map teleports (server). 1.7.10 blocks are a
/// block and a metadata value; upstream works on block states.
public class HeightUtils {

    public static final int UNKNOWN = Short.MIN_VALUE + 1;

    public static boolean isWater(@Nullable Block block) {
        // upstream also counts waterlogged blocks; 1.7.10 has none
        return block != null && block.getMaterial() == Material.water;
    }

    public static boolean skipBlock(World level, int x, int y, int z, Block block, int meta) {
        if (level.isRemote) {
            return block.getMaterial() == Material.air || shouldSkipBlock(level, x, y, z, block, meta);
        } else {
            return false;
        }
    }

    private static boolean shouldSkipBlock(World level, int x, int y, int z, Block block, int meta) {
        return ColorMapLoader.getBlockColor(block, meta)
            .isIgnored(level, new BlockPos(x, y, z), block, meta);
    }

    /// Walks down the column from `pos` (its y is the start), skipping blocks the map does not show.
    ///
    /// @param level the level
    /// @param chunk the chunk holding the column, or null if it isn't loaded
    /// @param x block x
    /// @param z block z
    /// @param pos in: the y to start at; out: the y of the first shown block below the water (or [#UNKNOWN])
    /// @return the y of the topmost water block above that block, or [#UNKNOWN] if there is no water
    public static int getHeight(World level, @Nullable Chunk chunk, int x, int z, MutableInt pos) {
        if (chunk == null) {
            return UNKNOWN;
        }

        int startY = CustomMinYRegistry.getInstance(level.isRemote)
            .getMinYAt(level, new BlockPos(x, pos.intValue(), z));
        int bottomY = Mth.clamp(startY, 0, level.getHeight() - 1);

        int topY = Math.min(pos.intValue(), level.getHeight() - 1);
        boolean hasCeiling = level.provider.hasNoSky;
        int currentWaterY = UNKNOWN;
        int cx = x & 15;
        int cz = z & 15;

        outer: for (int by = topY; by >= bottomY; by--) {
            pos.setValue(by);
            Block block = chunk.getBlock(cx, by, cz);
            int meta = chunk.getBlockMetadata(cx, by, cz);

            if (hasCeiling && (by == topY || block == Blocks.bedrock)) {
                for (; by > bottomY; by--) {
                    pos.setValue(by);
                    block = chunk.getBlock(cx, by, cz);
                    meta = chunk.getBlockMetadata(cx, by, cz);

                    if (skipBlock(level, x, by, z, block, meta)) {
                        continue outer;
                    }
                }
            }

            boolean water = isWater(block);

            if (water && currentWaterY == UNKNOWN) {
                currentWaterY = by;
            }

            if (!water && !skipBlock(level, x, by, z, block, meta)) {
                return currentWaterY;
            }
        }

        pos.setValue(UNKNOWN);
        return UNKNOWN;
    }

    /// The y a player teleported to this column from the map should stand at (server side), or [#UNKNOWN] if the
    /// column has no ground. Upstream uses the MOTION_BLOCKING_NO_LEAVES heightmap; under a ceiling (the Nether) the
    /// first open space below the ceiling is used.
    public static int getTeleportY(World level, int x, int z) {
        Chunk chunk = level.getChunkFromBlockCoords(x, z);
        int cx = x & 15;
        int cz = z & 15;
        int start = level.provider.hasNoSky ? Math.min(level.getActualHeight(), level.getHeight()) - 2
            : chunk.getTopFilledSegment() + 16;
        boolean underCeiling = level.provider.hasNoSky;
        for (int y = Math.min(start, level.getHeight() - 2); y > 0; y--) {
            Block block = chunk.getBlock(cx, y, cz);
            if (underCeiling) {
                // get below the roof first
                if (block.getMaterial() == Material.air && chunk.getBlock(cx, y + 1, cz)
                    .getMaterial() == Material.air) {
                    underCeiling = false;
                }
                continue;
            }
            Material m = block.getMaterial();
            if (m != Material.air && m != Material.leaves && (m.blocksMovement() || m.isLiquid())) {
                return y + 1;
            }
        }
        return UNKNOWN;
    }
}
