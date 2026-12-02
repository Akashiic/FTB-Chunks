package dev.ftb.mods.ftbchunks.net;

import java.util.HashMap;
import java.util.Map;

import dev.ftb.mods.ftbchunks.api.FTBChunksAPI;
import dev.ftb.mods.ftbchunks.client.gui.map.ChunkScreenPanel;
import dev.ftb.mods.ftblibrary.modern.network.FriendlyByteBuf;
import dev.ftb.mods.ftblibrary.modern.network.codec.ByteBufCodecs;
import dev.ftb.mods.ftblibrary.modern.network.codec.StreamCodec;
import dev.ftb.mods.ftblibrary.modern.network.protocol.CustomPacketPayload;
import dev.ftb.mods.ftblibrary.platform.network.PacketContext;

public record ChunkChangeResponsePacket(int totalChunks, int changedChunks, Map<String, Integer> problems)
    implements CustomPacketPayload {

    public static final Type<ChunkChangeResponsePacket> TYPE = new Type<>(
        FTBChunksAPI.id("chunk_change_response_packet"));

    public static final StreamCodec<FriendlyByteBuf, ChunkChangeResponsePacket> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.VAR_INT,
        ChunkChangeResponsePacket::totalChunks,
        ByteBufCodecs.VAR_INT,
        ChunkChangeResponsePacket::changedChunks,
        ByteBufCodecs.map(HashMap::new, ByteBufCodecs.STRING_UTF8, ByteBufCodecs.VAR_INT),
        ChunkChangeResponsePacket::problems,
        ChunkChangeResponsePacket::new);

    @Override
    public Type<ChunkChangeResponsePacket> type() {
        return TYPE;
    }

    public static void handle(ChunkChangeResponsePacket message, PacketContext ignoredContext) {
        ChunkScreenPanel.notifyChunkUpdates(message.totalChunks, message.changedChunks, message.problems);
    }
}
