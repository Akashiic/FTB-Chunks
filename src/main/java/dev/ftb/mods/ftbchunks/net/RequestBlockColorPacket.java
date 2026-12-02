package dev.ftb.mods.ftbchunks.net;

import dev.ftb.mods.ftbchunks.api.FTBChunksAPI;
import dev.ftb.mods.ftbchunks.client.FTBChunksClientNet;
import dev.ftb.mods.ftblibrary.modern.network.FriendlyByteBuf;
import dev.ftb.mods.ftblibrary.modern.network.codec.StreamCodec;
import dev.ftb.mods.ftblibrary.modern.network.protocol.CustomPacketPayload;
import dev.ftb.mods.ftblibrary.platform.network.PacketContext;

public enum RequestBlockColorPacket implements CustomPacketPayload {

    INSTANCE;

    public static final Type<RequestBlockColorPacket> TYPE = new Type<>(FTBChunksAPI.id("request_block_color_packet"));

    public static final StreamCodec<FriendlyByteBuf, RequestBlockColorPacket> STREAM_CODEC = StreamCodec.unit(INSTANCE);

    @Override
    public Type<RequestBlockColorPacket> type() {
        return TYPE;
    }

    public static void handle(RequestBlockColorPacket ignoredMessage, PacketContext ignoredContext) {
        FTBChunksClientNet.handleBlockColorRequestPacket();
    }
}
