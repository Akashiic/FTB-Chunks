package dev.ftb.mods.ftbchunks.client.map.color;

import net.minecraft.block.Block;
import net.minecraft.world.World;

import dev.ftb.mods.ftblibrary.icon.Color4I;
import dev.ftb.mods.ftblibrary.modern.core.BlockPos;

/// How a block is coloured on the map. 1.7.10 blocks are a block and a metadata value (upstream: a block state).
@FunctionalInterface
public interface BlockColor {

    Color4I getBlockColor(World level, BlockPos pos);

    default boolean isIgnored(World level, BlockPos pos, Block block, int meta) {
        return false;
    }
}
