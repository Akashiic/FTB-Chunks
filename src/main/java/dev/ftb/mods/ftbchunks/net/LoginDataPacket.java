package dev.ftb.mods.ftbchunks.net;

import java.util.UUID;

import dev.ftb.mods.ftbchunks.api.FTBChunksAPI;
import dev.ftb.mods.ftbchunks.client.FTBChunksClientNet;
import dev.ftb.mods.ftblibrary.modern.core.UUIDUtil;
import dev.ftb.mods.ftblibrary.modern.network.FriendlyByteBuf;
import dev.ftb.mods.ftblibrary.modern.network.codec.StreamCodec;
import dev.ftb.mods.ftblibrary.modern.network.protocol.CustomPacketPayload;
import dev.ftb.mods.ftblibrary.platform.network.PacketContext;

public record LoginDataPacket(UUID serverId) implements CustomPacketPayload {

    public static final Type<LoginDataPacket> TYPE = new Type<>(FTBChunksAPI.id("login_data_packet"));

    public static final StreamCodec<FriendlyByteBuf, LoginDataPacket> STREAM_CODEC = StreamCodec
        .composite(UUIDUtil.STREAM_CODEC, LoginDataPacket::serverId, LoginDataPacket::new);

    @Override
    public Type<LoginDataPacket> type() {
        return TYPE;
    }

    public static void handle(LoginDataPacket message, PacketContext ignoredContext) {
        FTBChunksClientNet.handleLoginDataPacket(message.serverId);
    }
}
