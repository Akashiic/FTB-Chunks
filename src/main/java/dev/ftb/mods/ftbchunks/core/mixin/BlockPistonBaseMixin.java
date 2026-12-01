package dev.ftb.mods.ftbchunks.core.mixin;

import java.util.Collections;

import net.minecraft.block.BlockPistonBase;
import net.minecraft.world.World;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import dev.ftb.mods.ftbchunks.util.PistonHelper;

/// Pistons pushing blocks across claims of different teams (upstream: a mixin on `PistonBaseBlock#moveBlocks`
/// reading the structure resolver). 1.7.10 has no resolver: [PistonHelper#mayExtend] lists the blocks the way
/// vanilla's `tryExtend` walks them. Pulling is in [BlockPistonBasePullMixin]; with Et Futurum's pistons, which
/// replace both, in [EtFuturumPistonMixin].
@Mixin(BlockPistonBase.class)
public abstract class BlockPistonBaseMixin {

    @Inject(method = "tryExtend", at = @At("HEAD"), cancellable = true)
    private void ftbchunks$onTryExtend(World world, int x, int y, int z, int side,
        CallbackInfoReturnable<Boolean> cir) {
        if (!PistonHelper.mayExtend(world, x, y, z, side, Collections.emptyList())) {
            cir.setReturnValue(false);
        }
    }
}
