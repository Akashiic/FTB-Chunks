package dev.ftb.mods.ftbchunks.client.map.color;

import net.minecraft.block.Block;
import net.minecraft.world.World;

import dev.ftb.mods.ftblibrary.icon.Color4I;
import dev.ftb.mods.ftblibrary.modern.core.BlockPos;

public enum IgnoredBlockColor implements BlockColor {

    INSTANCE;

    @Override
    public Color4I getBlockColor(World level, BlockPos pos) {
        return Color4I.BLACK;
    }

    @Override
    public boolean isIgnored(World level, BlockPos pos, Block block, int meta) {
        return true;
    }
}
