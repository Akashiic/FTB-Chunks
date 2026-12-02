package dev.ftb.mods.ftbchunks.client;

import java.util.Optional;

import net.minecraft.world.World;

import dev.ftb.mods.ftbchunks.client.map.MapDimension;
import dev.ftb.mods.ftbchunks.client.map.MapRegion;
import dev.ftb.mods.ftbchunks.net.LoadedChunkViewPacket;
import dev.ftb.mods.ftblibrary.client.util.ClientUtils;
import dev.ftb.mods.ftblibrary.math.XZ;
import dev.ftb.mods.ftblibrary.modern.world.level.ChunkPos;
import dev.ftb.mods.ftblibrary.modern.world.level.Level;
import dev.ftb.mods.ftbteams.api.Team;

/// The client side of `FTBChunksAPIImpl`'s chunk queries, kept apart so that the common class never names client-only
/// types (the JVM verifier would load them on a dedicated server).
public final class ClientChunkQueries {

    private ClientChunkQueries() {}

    private static boolean isClientLevel(World level) {
        World clientLevel = ClientUtils.getClientLevel();
        return Level.dimension(level)
            .equals(Level.dimension(clientLevel));
    }

    public static boolean isForceLoadingRequested(World level, ChunkPos pos) {
        if (!isClientLevel(level)) {
            return false;
        }
        return MapDimension.getCurrent()
            .map(dim -> {
                MapRegion mapRegion = dim.getRegions()
                    .get(XZ.regionFromChunk(pos));
                int l = dim.getLoadedView(mapRegion, pos.x() & 0x1f, pos.z() & 0x1f);
                return l == LoadedChunkViewPacket.FORCE_LOADED;
            })
            .orElse(false);
    }

    public static Optional<Team> getOwningTeam(World level, ChunkPos pos) {
        if (!isClientLevel(level)) {
            return Optional.empty();
        }
        return MapDimension.getCurrent()
            .map(dim -> dim.getOwningTeam(pos));
    }
}
