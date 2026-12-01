package dev.ftb.mods.ftbchunks.util;

import java.util.List;
import java.util.UUID;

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
    /// 1.7.10 has no `PistonStructureResolver`: the caller (`BlockPistonBaseMixin`) lists the blocks the piston
    /// would push and destroy, the way vanilla's `tryExtend` walks them.
    ///
    /// @param level     the level
    /// @param pistonPos position of the piston itself
    /// @param toPush    positions of the blocks that would move
    /// @param toDestroy positions of the blocks that would be destroyed (dropped)
    /// @param dx        push direction, x step
    /// @param dy        push direction, y step
    /// @param dz        push direction, z step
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
