package dev.ftb.mods.ftbchunks.util;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.util.Facing;
import net.minecraft.world.World;

import org.jspecify.annotations.Nullable;

import dev.ftb.mods.ftbchunks.api.ClaimedChunk;
import dev.ftb.mods.ftbchunks.api.ClaimedChunkManager;
import dev.ftb.mods.ftbchunks.api.FTBChunksAPI;
import dev.ftb.mods.ftbchunks.config.FTBChunksWorldConfig;
import dev.ftb.mods.ftblibrary.math.ChunkDimPos;
import dev.ftb.mods.ftblibrary.modern.core.BlockPos;
import dev.ftb.mods.ftblibrary.modern.util.Util;
import dev.ftb.mods.ftbteams.api.property.PrivacyMode;
import dev.ftb.mods.ftbteams.api.property.PrivacyProperty;

public class PistonHelper {

    /// Check if a vanilla piston (or sticky piston) can work across claims. At least one of the following
    /// requirements must be met:
    ///
    /// - Piston protection is disabled in server config
    /// - The moved blocks will all end up in a chunk owned by the same team as the piston base's chunk
    /// - The moved blocks will all end up in an unclaimed chunk, or in a chunk that allows public "edit block" access
    ///
    /// The same restrictions apply to any blocks that would be destroyed by the piston.
    ///
    /// 1.7.10 has no `PistonStructureResolver`: [#mayExtend] and [#mayPull] list the blocks the piston would move,
    /// the way vanilla's `tryExtend` walks them.
    ///
    /// @param level the level
    /// @param pistonPos position of the piston itself
    /// @param toPush positions of the blocks that would move
    /// @param toDestroy positions of the blocks that would be destroyed (dropped)
    /// @param dx push direction, x step
    /// @param dy push direction, y step
    /// @param dz push direction, z step
    /// @return true if the piston should be prevented from moving, false to let it move
    public static boolean shouldPreventPistonMovement(World level, BlockPos pistonPos, List<BlockPos> toPush,
        List<BlockPos> toDestroy, int dx, int dy, int dz) {
        if (!level.isRemote && FTBChunksWorldConfig.PISTON_PROTECTION.get()
            && !FTBChunksWorldConfig.DISABLE_PROTECTION.get()
            && FTBChunksAPI.api()
                .isManagerLoaded()) {
            PrivacyProperty editProp = FTBCUtils.getPlatformEditProp();
            ClaimedChunkManager mgr = FTBChunksAPI.api()
                .getManager();
            ClaimedChunk srcClaim = mgr.getChunk(new ChunkDimPos(level, pistonPos));
            for (BlockPos pos : toPush) {
                // check ownership of position block would be moving from
                if (prevent(editProp, srcClaim, mgr.getChunk(new ChunkDimPos(level, pos)))) {
                    return true;
                }

                BlockPos toPos = pos.offset(dx, dy, dz);
                if (pos.getX() >> 4 != toPos.getX() >> 4 || pos.getZ() >> 4 != toPos.getZ() >> 4) {
                    // if different chunk, also check position block would be moving to
                    if (prevent(editProp, srcClaim, mgr.getChunk(new ChunkDimPos(level, toPos)))) {
                        return true;
                    }
                }
            }
            for (BlockPos pos : toDestroy) {
                // check ownership of positions the blocks are in now
                if (prevent(editProp, srcClaim, mgr.getChunk(new ChunkDimPos(level, pos)))) {
                    return true;
                }
            }
        }
        return false;
    }

    /// Whether a piston at `x, y, z` facing `side` may extend, listing what it would push and destroy the way
    /// vanilla's `tryExtend` walks them (a line of up to 12 blocks, ended by air or by a block that breaks). Extra
    /// pushed blocks found by another implementation (Et Futurum's slime blocks) may be given in `extraPushed`.
    public static boolean mayExtend(World world, int x, int y, int z, int side, List<BlockPos> extraPushed) {
        if (world.isRemote) {
            return true;
        }
        int dx = Facing.offsetsXForSide[side];
        int dy = Facing.offsetsYForSide[side];
        int dz = Facing.offsetsZForSide[side];
        List<BlockPos> toPush = new ArrayList<>(extraPushed);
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
        return !shouldPreventPistonMovement(world, new BlockPos(x, y, z), toPush, toDestroy, dx, dy, dz);
    }

    /// Whether a sticky piston at `x, y, z` facing `side` may pull the block two steps in front of it (pulled back
    /// towards the piston, against its facing), plus `extraPulled` (Et Futurum's slime blocks).
    public static boolean mayPull(World world, int x, int y, int z, int side, List<BlockPos> extraPulled) {
        if (world.isRemote) {
            return true;
        }
        int dx = Facing.offsetsXForSide[side];
        int dy = Facing.offsetsYForSide[side];
        int dz = Facing.offsetsZForSide[side];
        List<BlockPos> pulled = new ArrayList<>(extraPulled);
        int bx = x + dx * 2, by = y + dy * 2, bz = z + dz * 2;
        Block block = world.getBlock(bx, by, bz);
        if (block.getMaterial() != Material.air && block.getMobilityFlag() == 0) {
            pulled.add(new BlockPos(bx, by, bz));
        }
        return pulled.isEmpty()
            || !shouldPreventPistonMovement(world, new BlockPos(x, y, z), pulled, new ArrayList<>(), -dx, -dy, -dz);
    }

    private static boolean prevent(PrivacyProperty editProp, @Nullable ClaimedChunk srcClaim,
        @Nullable ClaimedChunk dstClaim) {
        if (srcClaim != dstClaim && dstClaim != null) {
            UUID srcId = srcClaim == null ? Util.NIL_UUID
                : srcClaim.getTeamData()
                    .getTeam()
                    .getTeamId();
            UUID dstId = dstClaim.getTeamData()
                .getTeam()
                .getTeamId();
            return !srcId.equals(dstId) && dstClaim.getTeamData()
                .getTeam()
                .getProperty(editProp) != PrivacyMode.PUBLIC;
        }
        return false;
    }
}
