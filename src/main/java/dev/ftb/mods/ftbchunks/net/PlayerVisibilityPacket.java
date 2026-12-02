package dev.ftb.mods.ftbchunks.net;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;

import dev.ftb.mods.ftbchunks.api.ChunkTeamData;
import dev.ftb.mods.ftbchunks.api.FTBChunksAPI;
import dev.ftb.mods.ftbchunks.api.FTBChunksProperties;
import dev.ftb.mods.ftbchunks.client.VisibleClientPlayers;
import dev.ftb.mods.ftbchunks.config.FTBChunksWorldConfig;
import dev.ftb.mods.ftbchunks.data.ClaimedChunkManagerImpl;
import dev.ftb.mods.ftblibrary.modern.core.UUIDUtil;
import dev.ftb.mods.ftblibrary.modern.network.FriendlyByteBuf;
import dev.ftb.mods.ftblibrary.modern.network.codec.ByteBufCodecs;
import dev.ftb.mods.ftblibrary.modern.network.codec.StreamCodec;
import dev.ftb.mods.ftblibrary.modern.network.protocol.CustomPacketPayload;
import dev.ftb.mods.ftblibrary.modern.server.ServerCompat;
import dev.ftb.mods.ftblibrary.modern.server.permissions.Permissions;
import dev.ftb.mods.ftblibrary.platform.network.PacketContext;
import dev.ftb.mods.ftblibrary.platform.network.Server2PlayNetworking;

public record PlayerVisibilityPacket(List<UUID> uuids) implements CustomPacketPayload {

    public static final Type<PlayerVisibilityPacket> TYPE = new Type<>(FTBChunksAPI.id("player_visibility_packet"));

    public static final StreamCodec<FriendlyByteBuf, PlayerVisibilityPacket> STREAM_CODEC = StreamCodec.composite(
        UUIDUtil.STREAM_CODEC.apply(ByteBufCodecs.list()),
        PlayerVisibilityPacket::uuids,
        PlayerVisibilityPacket::new);

    @Override
    public Type<PlayerVisibilityPacket> type() {
        return TYPE;
    }

    public static void handle(PlayerVisibilityPacket message, PacketContext ignoredContext) {
        VisibleClientPlayers.updatePlayerList(message.uuids);
    }

    public static void syncToLevel(World level) {
        if (level instanceof WorldServer serverLevel) {
            @SuppressWarnings("unchecked")
            List<EntityPlayerMP> players = new ArrayList<>((List<EntityPlayerMP>) (List<?>) serverLevel.playerEntities);
            syncToPlayers(players);
        }
    }

    public static void syncToAll() {
        syncToPlayers(
            ServerCompat.players(
                ClaimedChunkManagerImpl.getInstance()
                    .getMinecraftServer()));
    }

    public static void syncToPlayers(List<EntityPlayerMP> players) {
        List<VisiblePlayerItem> playerList = new ArrayList<>();
        players.forEach(p -> {
            var team = ClaimedChunkManagerImpl.getInstance()
                .getOrCreateData(p);
            if (team != null) {
                playerList.add(new VisiblePlayerItem(p, team));
            }
        });

        boolean override = FTBChunksWorldConfig.LOCATION_MODE_OVERRIDE.get();
        for (VisiblePlayerItem recipient : playerList) {
            List<UUID> playerIds = new ArrayList<>();

            for (VisiblePlayerItem other : playerList) {
                if (override || ServerCompat.hasPermission(recipient.player, Permissions.COMMANDS_GAMEMASTER)
                    || other.teamData.canPlayerUse(recipient.player, FTBChunksProperties.LOCATION_MODE)) {
                    playerIds.add(other.player.getUniqueID());
                }
            }

            Server2PlayNetworking.send(recipient.player, new PlayerVisibilityPacket(playerIds));
        }
    }

    private record VisiblePlayerItem(EntityPlayerMP player, ChunkTeamData teamData) {}
}
