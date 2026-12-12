package dev.ftb.mods.ftbchunks.util;

import java.util.UUID;

import net.minecraft.world.World;

import dev.ftb.mods.ftbchunks.api.ClaimedChunk;
import dev.ftb.mods.ftbchunks.api.ClaimedChunkManager;
import dev.ftb.mods.ftbchunks.api.FTBChunksAPI;
import dev.ftb.mods.ftbchunks.config.FTBChunksWorldConfig;
import dev.ftb.mods.ftblibrary.math.ChunkDimPos;
import dev.ftb.mods.ftblibrary.modern.core.BlockPos;
import dev.ftb.mods.ftblibrary.modern.util.Util;
import dev.ftb.mods.ftbteams.api.property.PrivacyMode;

public class FireSpreadHelper {

    public static boolean shouldPreventFireSpread(World level, BlockPos fromPos, BlockPos toPos) {
        if (level.isRemote || !FTBChunksWorldConfig.FIRE_SPREAD_PROTECTION.get()
            || FTBChunksWorldConfig.DISABLE_PROTECTION.get()
            || !FTBChunksAPI.api()
                .isManagerLoaded()) {
            return false;
        }

        if ((fromPos.getX() >> 4 != toPos.getX() >> 4 || fromPos.getZ() >> 4 != toPos.getZ() >> 4)) {
            ClaimedChunkManager mgr = FTBChunksAPI.api()
                .getManager();
            ClaimedChunk dstClaim = mgr.getChunk(new ChunkDimPos(level, toPos));
            if (dstClaim == null) {
                return false;
            }
            ClaimedChunk srcClaim = mgr.getChunk(new ChunkDimPos(level, fromPos));
            if (srcClaim != dstClaim) {
                UUID srcId = srcClaim == null ? Util.NIL_UUID
                    : srcClaim.getTeamData()
                        .getTeam()
                        .getTeamId();
                UUID dstId = dstClaim.getTeamData()
                    .getTeam()
                    .getTeamId();
                return !srcId.equals(dstId) && dstClaim.getTeamData()
                    .getTeam()
                    .getProperty(FTBCUtils.getPlatformEditProp()) != PrivacyMode.PUBLIC;
            }
        }
        return false;
    }
}
