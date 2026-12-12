package dev.ftb.mods.ftbchunks.core.mixin.compat;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

import net.minecraft.block.BlockPistonBase;
import net.minecraft.util.Facing;
import net.minecraft.world.World;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import dev.ftb.mods.ftbchunks.FTBChunks;
import dev.ftb.mods.ftbchunks.util.PistonHelper;
import dev.ftb.mods.ftblibrary.modern.core.BlockPos;

/// Claim protection for Et Futurum Requiem's "better pistons" (its Back in Slime port, on in the TEOF modpack), which
/// overwrite `BlockPistonBase#onBlockEventReceived` and move blocks with their own `etfuturum$pushBlocks`, so neither
/// vanilla's `tryExtend` ([dev.ftb.mods.ftbchunks.core.mixin.BlockPistonBaseMixin]) nor the sticky check
/// ([dev.ftb.mods.ftbchunks.core.mixin.BlockPistonBasePullMixin]) runs. Applied only when those pistons are on (see
/// `FTBChunksMixinPlugin`), at a priority above Et Futurum's so that Mixin lets it inject into its merged method.
///
/// Read from Et Futurum 2.7.6's bytecode: `pushBlocks(world, x, y, z, side, extending, blocks, positions)` gets the
/// piston head's position; extending, `side` is the piston's facing and a false result keeps the piston in; pulling,
/// `side` is the opposite facing, the result is ignored, and the head is left in place unless set to air, which
/// vanilla does when there is nothing to pull. `positions` (Et Futurum's `BlockPos`, read by reflection) are the
/// blocks it found to move, slime-attached ones included.
@Mixin(value = BlockPistonBase.class, priority = 1100)
public abstract class EtFuturumPistonMixin {

    @Inject(
        method = "etfuturum$pushBlocks(Lnet/minecraft/world/World;IIIIZLjava/util/List;Ljava/util/List;)Z",
        at = @At("HEAD"),
        cancellable = true,
        remap = false)
    private void ftbchunks$onPushBlocks(World world, int x, int y, int z, int side, boolean extending, List<?> blocks,
        List<?> positions, CallbackInfoReturnable<Boolean> cir) {
        if (world.isRemote) {
            return;
        }
        List<BlockPos> moved = ftbchunks$positions(positions);
        int px = x + Facing.offsetsXForSide[side] * (extending ? -1 : 1);
        int py = y + Facing.offsetsYForSide[side] * (extending ? -1 : 1);
        int pz = z + Facing.offsetsZForSide[side] * (extending ? -1 : 1);
        if (extending) {
            if (!PistonHelper.mayExtend(world, px, py, pz, side, moved)) {
                cir.setReturnValue(false);
            }
        } else if (!PistonHelper.mayPull(world, px, py, pz, Facing.oppositeSide[side], moved)) {
            world.setBlockToAir(x, y, z);
            cir.setReturnValue(false);
        }
    }

    private static List<BlockPos> ftbchunks$positions(List<?> positions) {
        List<BlockPos> result = new ArrayList<>();
        try {
            for (Object pos : positions) {
                Class<?> c = pos.getClass();
                Method getX = c.getMethod("getX");
                Method getY = c.getMethod("getY");
                Method getZ = c.getMethod("getZ");
                result.add(
                    new BlockPos((Integer) getX.invoke(pos), (Integer) getY.invoke(pos), (Integer) getZ.invoke(pos)));
            }
        } catch (ReflectiveOperationException | RuntimeException e) {
            FTBChunks.LOGGER.debug("Can't read Et Futurum's piston positions: {}", e.toString());
        }
        return result;
    }
}
