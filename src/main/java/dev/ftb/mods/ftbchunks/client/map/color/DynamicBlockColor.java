package dev.ftb.mods.ftbchunks.client.map.color;

import net.minecraft.block.Block;
import net.minecraft.block.material.MapColor;
import net.minecraft.world.World;

import dev.ftb.mods.ftblibrary.icon.Color4I;
import dev.ftb.mods.ftblibrary.modern.core.BlockPos;

/// The block's map colour where it stands (1.7.10's `Block#getMapColor(meta)`).
public enum DynamicBlockColor implements BlockColor {

    INSTANCE;

    @Override
    public Color4I getBlockColor(World level, BlockPos pos) {
        // we can run off-thread, so be paranoid
        Block block = level.getBlock(pos.getX(), pos.getY(), pos.getZ());
        if (block == null) {
            return Color4I.BLACK;
        }
        MapColor color = block.getMapColor(level.getBlockMetadata(pos.getX(), pos.getY(), pos.getZ()));
        return color == null ? Color4I.BLACK : Color4I.rgb(color.colorValue);
    }

    @Override
    public boolean isIgnored(World level, BlockPos pos, Block block, int meta) {
        return block.getMapColor(meta) == MapColor.airColor;
    }
}
