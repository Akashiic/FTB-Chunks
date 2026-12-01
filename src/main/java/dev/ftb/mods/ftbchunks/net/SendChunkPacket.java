package dev.ftb.mods.ftbchunks.net;

import java.util.List;
import java.util.UUID;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.MinecraftServer;

import dev.ftb.mods.ftbchunks.ClaimVisibilityOverride;
import dev.ftb.mods.ftbchunks.api.ChunkTeamData;
import dev.ftb.mods.ftbchunks.api.FTBChunksAPI;
import dev.ftb.mods.ftbchunks.client.FTBChunksClientNet;
import dev.ftb.mods.ftbchunks.data.ChunkSyncInfo;
import dev.ftb.mods.ftblibrary.modern.core.UUIDUtil;
import dev.ftb.mods.ftblibrary.modern.core.registries.Registries;
import dev.ftb.mods.ftblibrary.modern.network.FriendlyByteBuf;
import dev.ftb.mods.ftblibrary.modern.network.codec.StreamCodec;
import dev.ftb.mods.ftblibrary.modern.network.protocol.CustomPacketPayload;
import dev.ftb.mods.ftblibrary.modern.resources.ResourceKey;
import dev.ftb.mods.ftblibrary.modern.server.ServerCompat;
import dev.ftb.mods.ftblibrary.modern.util.Util;
import dev.ftb.mods.ftblibrary.modern.world.level.Level;
import dev.ftb.mods.ftblibrary.platform.network.PacketContext;
import dev.ftb.mods.ftblibrary.platform.network.Server2PlayNetworking;

public record SendChunkPacket(ResourceKey<Level> dimension, UUID teamId, ChunkSyncInfo chunk)
    implements CustomPacketPayload {

    public static final Type<SendChunkPacket> TYPE = new Type<>(FTBChunksAPI.id("send_chunk_packet"));

    public static final StreamCodec<FriendlyByteBuf, SendChunkPacket> STREAM_CODEC = StreamCodec.composite(
        ResourceKey.streamCodec(Registries.DIMENSION),
        SendChunkPacket::dimension,
        UUIDUtil.STREAM_CODEC,
        SendChunkPacket::teamId,
        ChunkSyncInfo.STREAM_CODEC,
        SendChunkPacket::chunk,
        SendChunkPacket::new);

    public void sendToAll(MinecraftServer server, ChunkTeamData teamData) {
        if (teamData.shouldHideClaims()) {
            // only send to those players who are allies of the team
            SendChunkPacket hiddenPacket = new SendChunkPacket(dimension(), Util.NIL_UUID, chunk().hidden());
            for (EntityPlayerMP player : ServerCompat.players(server)) {
                Server2PlayNetworking.send(player, hasVisibility(teamData, player) ? this : hiddenPacket);
            }
        } else {
            // just send to everyone
            Server2PlayNetworking.sendToAllPlayers(server, this);
        }
    }

    static boolean hasVisibility(ChunkTeamData teamData, EntityPlayer player) {
        return ClaimVisibilityOverride.INSTANCE.hasVisibility(player, teamData.getTeam())
            || teamData.isAlly(player.getUniqueID())
            || teamData.getManager()
                .getBypassProtection(player.getUniqueID());
    }

    @Override
    public Type<SendChunkPacket> type() {
        return TYPE;
    }

    public static void handle(SendChunkPacket message, PacketContext ignoredContext) {
        FTBChunksClientNet.handleSendChunkPacket(message.dimension, message.teamId, List.of(message.chunk));
    }
}
