package dev.ftb.mods.ftbchunks.client.map.color;

import net.minecraft.world.World;
import dev.ftb.mods.ftblibrary.icon.Color4I;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import dev.ftb.mods.ftblibrary.modern.core.BlockPos;
import dev.ftb.mods.ftblibrary.modern.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

@FunctionalInterface
public interface BlockColor {
	Color4I getBlockColor(BlockAndTintGetter blockAndTintGetter, BlockPos pos);

	default boolean isIgnored(World level, BlockPos pos, BlockState state) {
		return false;
	}
}
