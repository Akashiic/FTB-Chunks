package dev.ftb.mods.ftbchunks.core.mixin;

import net.minecraft.block.BlockDynamicLiquid;
import net.minecraft.world.World;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.sugar.Local;

import dev.ftb.mods.ftbchunks.util.FlowingFluidHelper;

/// Fluids flowing across claims of different teams (upstream filters `FlowingFluid#getSpread`). 1.7.10 flows into
/// one neighbour at a time with `func_149813_h` (flowIntoBlock).
@Mixin(BlockDynamicLiquid.class)
public abstract class BlockDynamicLiquidMixin {

    @WrapWithCondition(
        method = "updateTick",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/block/BlockDynamicLiquid;func_149813_h(Lnet/minecraft/world/World;IIII)V"))
    private boolean ftbchunks$wrapFlow(BlockDynamicLiquid instance, World world, int tx, int ty, int tz, int meta,
        @Local(argsOnly = true, ordinal = 0) int x, @Local(argsOnly = true, ordinal = 1) int y,
        @Local(argsOnly = true, ordinal = 2) int z) {
        return !FlowingFluidHelper.shouldPreventFlow(world, x, y, z, tx, ty, tz);
    }
}
