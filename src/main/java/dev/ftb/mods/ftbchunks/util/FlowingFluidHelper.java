package dev.ftb.mods.ftbchunks.util;

import java.util.UUID;

import net.minecraft.world.World;

import dev.ftb.mods.ftbchunks.api.ClaimedChunk;
import dev.ftb.mods.ftbchunks.api.FTBChunksAPI;
import dev.ftb.mods.ftbchunks.config.FTBChunksWorldConfig;
import dev.ftb.mods.ftblibrary.math.ChunkDimPos;
import dev.ftb.mods.ftblibrary.modern.core.BlockPos;
import dev.ftb.mods.ftblibrary.modern.util.Util;
import dev.ftb.mods.ftbteams.api.property.PrivacyMode;

public class FlowingFluidHelper {

    /// Whether a fluid may flow from one block into a horizontally adjacent one. Upstream filters the result of
    /// `FlowingFluid#getSpread`; 1.7.10's `BlockDynamicLiquid` flows into one neighbour at a time
    /// (`func_149813_h`), so the mixin asks for each neighbour.
    ///
    /// @return true if the flow should be prevented (it crosses into a claim of another team without public
    ///         "edit block" permission)
    public static boolean shouldPreventFlow(World level, int fromX, int fromY, int fromZ, int toX, int toY, int toZ) {
        if (level.isRemote || !FTBChunksWorldConfig.FLOWING_FLUID_PROTECTION.get()
            || FTBChunksWorldConfig.DISABLE_PROTECTION.get()
            || (fromX >> 4 == toX >> 4 && fromZ >> 4 == toZ >> 4)
            || !FTBChunksAPI.api()
                .isManagerLoaded()) {
            return false;
        }

        ClaimedChunk dstClaim = FTBChunksAPI.api()
            .getManager()
            .getChunk(new ChunkDimPos(level, new BlockPos(toX, toY, toZ)));
        if (dstClaim == null) {
            return false;
        }
        ClaimedChunk srcClaim = FTBChunksAPI.api()
            .getManager()
            .getChunk(new ChunkDimPos(level, new BlockPos(fromX, fromY, fromZ)));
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
        return false;
    }
}
