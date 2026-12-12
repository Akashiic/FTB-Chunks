package dev.ftb.mods.ftbchunks.net;

import java.util.List;
import java.util.UUID;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.MinecraftServer;

import dev.ftb.mods.ftbchunks.api.ChunkTeamData;
import dev.ftb.mods.ftbchunks.api.FTBChunksAPI;
import dev.ftb.mods.ftbchunks.client.FTBChunksClientNet;
import dev.ftb.mods.ftbchunks.data.ChunkSyncInfo;
import dev.ftb.mods.ftblibrary.modern.core.UUIDUtil;
import dev.ftb.mods.ftblibrary.modern.core.registries.Registries;
import dev.ftb.mods.ftblibrary.modern.network.FriendlyByteBuf;
import dev.ftb.mods.ftblibrary.modern.network.codec.ByteBufCodecs;
import dev.ftb.mods.ftblibrary.modern.network.codec.StreamCodec;
import dev.ftb.mods.ftblibrary.modern.network.protocol.CustomPacketPayload;
import dev.ftb.mods.ftblibrary.modern.resources.ResourceKey;
import dev.ftb.mods.ftblibrary.modern.server.ServerCompat;
import dev.ftb.mods.ftblibrary.modern.util.Util;
import dev.ftb.mods.ftblibrary.modern.world.level.Level;
import dev.ftb.mods.ftblibrary.platform.network.PacketContext;
import dev.ftb.mods.ftblibrary.platform.network.Server2PlayNetworking;

public record SendManyChunksPacket(ResourceKey<Level> dimension, UUID teamId, List<ChunkSyncInfo> chunks)
    implements CustomPacketPayload {

    public static final Type<SendManyChunksPacket> TYPE = new Type<>(FTBChunksAPI.id("send_many_chunks_packet"));

    public static final StreamCodec<FriendlyByteBuf, SendManyChunksPacket> STREAM_CODEC = StreamCodec.composite(
        ResourceKey.streamCodec(Registries.DIMENSION),
        SendManyChunksPacket::dimension,
        UUIDUtil.STREAM_CODEC,
        SendManyChunksPacket::teamId,
        ChunkSyncInfo.STREAM_CODEC.apply(ByteBufCodecs.list()),
        SendManyChunksPacket::chunks,
        SendManyChunksPacket::new);

    public void sendToAll(MinecraftServer server, ChunkTeamData teamData) {
        if (teamData.shouldHideClaims()) {
            SendManyChunksPacket hiddenPacket = hidden();
            for (EntityPlayerMP player : ServerCompat.players(server)) {
                Server2PlayNetworking
                    .send(player, SendChunkPacket.hasVisibility(teamData, player) ? this : hiddenPacket);
            }
        } else {
            Server2PlayNetworking.sendToAllPlayers(server, this);
        }
    }

    public void sendToPlayer(EntityPlayerMP player, ChunkTeamData teamData) {
        if (teamData.shouldHideClaims()) {
            Server2PlayNetworking.send(player, SendChunkPacket.hasVisibility(teamData, player) ? this : hidden());
        } else {
            Server2PlayNetworking.send(player, this);
        }
    }

    public SendManyChunksPacket hidden() {
        // shallow copy of packet.chunks OK here, it only contains primitive elements
        return new SendManyChunksPacket(
            dimension(),
            Util.NIL_UUID,
            chunks().stream()
                .map(ChunkSyncInfo::hidden)
                .toList());
    }

    @Override
    public Type<SendManyChunksPacket> type() {
        return TYPE;
    }

    public static void handle(SendManyChunksPacket message, PacketContext ignoredContext) {
        FTBChunksClientNet.handleSendChunkPacket(message.dimension, message.teamId, message.chunks);
    }
}
