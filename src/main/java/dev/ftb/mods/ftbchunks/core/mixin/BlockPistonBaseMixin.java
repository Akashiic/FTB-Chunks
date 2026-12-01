package dev.ftb.mods.ftbchunks.core.mixin;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.block.Block;
import net.minecraft.block.BlockPistonBase;
import net.minecraft.block.material.Material;
import net.minecraft.util.Facing;
import net.minecraft.world.World;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;

import dev.ftb.mods.ftbchunks.util.PistonHelper;
import dev.ftb.mods.ftblibrary.modern.core.BlockPos;

/// Pistons pushing or pulling blocks across claims of different teams (upstream: a mixin on
/// `PistonBaseBlock#moveBlocks`
/// reading the structure resolver). 1.7.10 has no resolver: the blocks a piston would push and destroy are listed
/// here the way vanilla's `tryExtend` walks them; a sticky piston that may not pull just retracts, as a normal one.
@Mixin(BlockPistonBase.class)
public abstract class BlockPistonBaseMixin {

    @Inject(method = "tryExtend", at = @At("HEAD"), cancellable = true)
    private void ftbchunks$onTryExtend(World world, int x, int y, int z, int side,
        CallbackInfoReturnable<Boolean> cir) {
        if (world.isRemote) {
            return;
        }
        int dx = Facing.offsetsXForSide[side];
        int dy = Facing.offsetsYForSide[side];
        int dz = Facing.offsetsZForSide[side];
        List<BlockPos> toPush = new ArrayList<>();
        List<BlockPos> toDestroy = new ArrayList<>();
        int bx = x + dx, by = y + dy, bz = z + dz;
        for (int i = 0; i < 13 && by > 0 && by < world.getHeight(); i++) {
            Block block = world.getBlock(bx, by, bz);
            if (block.isAir(world, bx, by, bz)) {
                break;
            }
            if (block.getMobilityFlag() == 1) {
                toDestroy.add(new BlockPos(bx, by, bz));
                break;
            }
            toPush.add(new BlockPos(bx, by, bz));
            bx += dx;
            by += dy;
            bz += dz;
        }
        if (PistonHelper.shouldPreventPistonMovement(world, new BlockPos(x, y, z), toPush, toDestroy, dx, dy, dz)) {
            cir.setReturnValue(false);
        }
    }

    @ModifyExpressionValue(
        method = "onBlockEventReceived",
        at = @At(value = "FIELD", target = "Lnet/minecraft/block/BlockPistonBase;isSticky:Z"))
    private boolean ftbchunks$mayPull(boolean sticky, World world, int x, int y, int z, int eventId, int side) {
        if (!sticky || world.isRemote) {
            return sticky;
        }
        int dx = Facing.offsetsXForSide[side];
        int dy = Facing.offsetsYForSide[side];
        int dz = Facing.offsetsZForSide[side];
        int bx = x + dx * 2, by = y + dy * 2, bz = z + dz * 2;
        Block block = world.getBlock(bx, by, bz);
        if (block.getMaterial() == Material.air || block.getMobilityFlag() != 0) {
            return true; // nothing to pull
        }
        List<BlockPos> pulled = new ArrayList<>();
        pulled.add(new BlockPos(bx, by, bz));
        // pulled back towards the piston: the move is against the facing
        return !PistonHelper
            .shouldPreventPistonMovement(world, new BlockPos(x, y, z), pulled, new ArrayList<>(), -dx, -dy, -dz);
    }
}
