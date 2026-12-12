package dev.ftb.mods.ftbchunks.core.mixin;

import java.util.Random;

import net.minecraft.block.BlockFire;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;

import dev.ftb.mods.ftbchunks.util.FireSpreadHelper;
import dev.ftb.mods.ftblibrary.modern.core.BlockPos;

/// Fire spreading across claims of different teams (upstream wraps `FireBlock#getIgniteOdds`). 1.7.10's fire tick
/// both lights new fires (odds from `getChanceOfNeighborsEncouragingFire`) and burns its neighbours away
/// (`tryCatchFire`); both are kept inside the claim.
@Mixin(BlockFire.class)
public abstract class BlockFireMixin {

    @WrapOperation(
        method = "updateTick",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/block/BlockFire;getChanceOfNeighborsEncouragingFire(Lnet/minecraft/world/World;III)I"))
    private int ftbchunks$wrapIgniteOdds(BlockFire instance, World world, int tx, int ty, int tz,
        Operation<Integer> original, @Local(argsOnly = true, ordinal = 0) int x,
        @Local(argsOnly = true, ordinal = 1) int y, @Local(argsOnly = true, ordinal = 2) int z) {
        if (FireSpreadHelper.shouldPreventFireSpread(world, new BlockPos(x, y, z), new BlockPos(tx, ty, tz))) {
            return 0;
        }
        return original.call(instance, world, tx, ty, tz);
    }

    @WrapWithCondition(
        method = "updateTick",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/block/BlockFire;tryCatchFire(Lnet/minecraft/world/World;IIIILjava/util/Random;ILnet/minecraftforge/common/util/ForgeDirection;)V"))
    private boolean ftbchunks$wrapCatchFire(BlockFire instance, World world, int tx, int ty, int tz, int chance,
        Random random, int age, ForgeDirection face, @Local(argsOnly = true, ordinal = 0) int x,
        @Local(argsOnly = true, ordinal = 1) int y, @Local(argsOnly = true, ordinal = 2) int z) {
        return !FireSpreadHelper.shouldPreventFireSpread(world, new BlockPos(x, y, z), new BlockPos(tx, ty, tz));
    }
}
