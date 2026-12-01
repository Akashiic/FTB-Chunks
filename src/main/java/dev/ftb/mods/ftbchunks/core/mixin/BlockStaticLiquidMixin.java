package dev.ftb.mods.ftbchunks.core.mixin;

import net.minecraft.block.Block;
import net.minecraft.block.BlockStaticLiquid;
import net.minecraft.world.World;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.sugar.Local;

import dev.ftb.mods.ftbchunks.util.FireSpreadHelper;
import dev.ftb.mods.ftblibrary.modern.core.BlockPos;

/// Lava lighting fires across claims of different teams (upstream: NeoForge's `FluidPlaceBlockEvent`).
@Mixin(BlockStaticLiquid.class)
public abstract class BlockStaticLiquidMixin {

    @WrapWithCondition(
        method = "updateTick",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/World;setBlock(IIILnet/minecraft/block/Block;)Z"))
    private boolean ftbchunks$wrapLavaFire(World world, int tx, int ty, int tz, Block block,
        @Local(argsOnly = true, ordinal = 0) int x, @Local(argsOnly = true, ordinal = 1) int y,
        @Local(argsOnly = true, ordinal = 2) int z) {
        return !FireSpreadHelper.shouldPreventFireSpread(world, new BlockPos(x, y, z), new BlockPos(tx, ty, tz));
    }
}
