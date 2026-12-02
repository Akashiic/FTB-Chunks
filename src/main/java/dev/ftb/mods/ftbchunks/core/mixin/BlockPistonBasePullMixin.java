package dev.ftb.mods.ftbchunks.core.mixin;

import java.util.Collections;

import net.minecraft.block.BlockPistonBase;
import net.minecraft.world.World;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;

import dev.ftb.mods.ftbchunks.util.PistonHelper;

/// A sticky piston that may not pull a block across claims just retracts, as a normal one. Vanilla's
/// `onBlockEventReceived` only: Et Futurum Requiem's "better pistons" overwrite it (a mixin cannot inject into a
/// method another mixin overwrote at the same priority), so `FTBChunksMixinPlugin` applies [EtFuturumPistonMixin]
/// instead when those are on.
@Mixin(BlockPistonBase.class)
public abstract class BlockPistonBasePullMixin {

    @ModifyExpressionValue(
        method = "onBlockEventReceived",
        at = @At(value = "FIELD", target = "Lnet/minecraft/block/BlockPistonBase;isSticky:Z"))
    private boolean ftbchunks$mayPull(boolean sticky, World world, int x, int y, int z, int eventId, int side) {
        return sticky && PistonHelper.mayPull(world, x, y, z, side, Collections.emptyList());
    }
}
