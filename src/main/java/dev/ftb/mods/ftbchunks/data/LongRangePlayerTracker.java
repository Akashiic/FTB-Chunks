package dev.ftb.mods.ftbchunks.data;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.MinecraftServer;

import com.google.common.collect.HashBasedTable;
import com.google.common.collect.Table;

import dev.ftb.mods.ftbchunks.api.FTBChunksProperties;
import dev.ftb.mods.ftbchunks.config.FTBChunksWorldConfig;
import dev.ftb.mods.ftbchunks.net.SendPlayerPositionPacket;
import dev.ftb.mods.ftblibrary.modern.core.BlockPos;
import dev.ftb.mods.ftblibrary.modern.server.ServerCompat;
import dev.ftb.mods.ftblibrary.platform.network.Server2PlayNetworking;

/// Tracks which players can see which players on the long-range display (i.e. outside of standard vanilla entity
/// tracking range). Updated once a second, if a player has moved by >4 blocks, to keep network chatter down.
///
/// By default, players must be in the same party, or allied, to be able to see each other long-range. Non-party players
/// won't be long-range visible to others unless they make their "Location Visibility" team property PUBLIC.
public enum LongRangePlayerTracker {

    INSTANCE;

    private long lastTick = 0L;

    private final Table<UUID, UUID, BlockPos> trackingMap = HashBasedTable.create();

    public void tick(MinecraftServer server) {
        int interval = FTBChunksWorldConfig.LONG_RANGE_TRACKER_INTERVAL.get();

        if (interval != 0 && server.getTickCounter() - lastTick > interval) {
            lastTick = server.getTickCounter();

            List<EntityPlayerMP> players = ServerCompat.players(server);
            // 16 blocks in chunk
            int maxDistSq = server.getConfigurationManager()
                .getViewDistance()
                * server.getConfigurationManager()
                    .getViewDistance()
                * 256;

            players.forEach(trackingPlayer -> trackingPlayer.worldObj.playerEntities.forEach(p2a -> {
                if (p2a instanceof EntityPlayerMP trackedPlayer) {
                    if (shouldTrack(trackingPlayer, trackedPlayer, maxDistSq)) {
                        // send a tracking update to p1's client IF p2's pos has changed by more than 4 blocks
                        BlockPos lastPos = trackingMap.get(trackingPlayer.getUniqueID(), trackedPlayer.getUniqueID());
                        if (lastPos == null || BlockPos.of(trackedPlayer)
                            .distSqr(lastPos) > 16) {
                            Server2PlayNetworking
                                .send(trackingPlayer, SendPlayerPositionPacket.startTracking(trackedPlayer));
                            trackingMap.put(
                                trackingPlayer.getUniqueID(),
                                trackedPlayer.getUniqueID(),
                                BlockPos.of(trackedPlayer));
                        }
                    } else if (trackingMap.contains(trackingPlayer.getUniqueID(), trackedPlayer.getUniqueID())) {
                        // tell p1's client to stop tracking p2
                        Server2PlayNetworking
                            .send(trackingPlayer, SendPlayerPositionPacket.stopTracking(trackedPlayer));
                        trackingMap.remove(trackingPlayer.getUniqueID(), trackedPlayer.getUniqueID());
                    }
                }
            }));
        }
    }

    public void stopTracking(EntityPlayerMP player) {
        // called when a player logs out or changes dimension

        Map<UUID, UUID> toRemove = new HashMap<>();
        for (UUID trackingId : trackingMap.rowKeySet()) {
            if (trackingMap.contains(trackingId, player.getUniqueID())) {
                toRemove.put(trackingId, player.getUniqueID());
            }
        }

        toRemove.forEach((trackingId, disconnectedId) -> {
            EntityPlayerMP trackingPlayer = ServerCompat.player(ServerCompat.server(), trackingId);
            if (trackingPlayer != null) {
                Server2PlayNetworking.send(trackingPlayer, SendPlayerPositionPacket.stopTracking(player));
            }
            trackingMap.remove(trackingId, disconnectedId);
        });
    }

    private boolean shouldTrack(EntityPlayerMP p1, EntityPlayerMP p2, int maxDistSq) {
        // must be a different player, in the same dimension, and outside the standard vanilla player tracking distance
        if (p1 == p2 || p1.getDistanceSqToEntity(p2) < maxDistSq) return false;

        if (FTBChunksWorldConfig.LOCATION_MODE_OVERRIDE.get()) {
            return true;
        }

        // and player 1 must be able to see player 2 (i.e. player 2's team settings must allow it)
        ChunkTeamDataImpl p2Team = ClaimedChunkManagerImpl.getInstance()
            .getOrCreateData(p2);
        return p2Team != null && p2Team.canPlayerUse(p1, FTBChunksProperties.LOCATION_MODE);
    }
}
