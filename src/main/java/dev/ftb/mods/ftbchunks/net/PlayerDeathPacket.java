package dev.ftb.mods.ftbchunks.net;

import dev.ftb.mods.ftbchunks.api.FTBChunksAPI;
import dev.ftb.mods.ftbchunks.client.FTBChunksClientNet;
import dev.ftb.mods.ftblibrary.modern.core.GlobalPos;
import dev.ftb.mods.ftblibrary.modern.network.FriendlyByteBuf;
import dev.ftb.mods.ftblibrary.modern.network.codec.ByteBufCodecs;
import dev.ftb.mods.ftblibrary.modern.network.codec.StreamCodec;
import dev.ftb.mods.ftblibrary.modern.network.protocol.CustomPacketPayload;
import dev.ftb.mods.ftblibrary.platform.network.PacketContext;

public record PlayerDeathPacket(GlobalPos pos, int number) implements CustomPacketPayload {

    public static final Type<PlayerDeathPacket> TYPE = new Type<>(FTBChunksAPI.id("player_death_packet"));

    public static final StreamCodec<FriendlyByteBuf, PlayerDeathPacket> STREAM_CODEC = StreamCodec.composite(
        GlobalPos.STREAM_CODEC,
        PlayerDeathPacket::pos,
        ByteBufCodecs.INT,
        PlayerDeathPacket::number,
        PlayerDeathPacket::new);

    @Override
    public Type<PlayerDeathPacket> type() {
        return TYPE;
    }

    public static void handle(PlayerDeathPacket message, PacketContext ignoredContext) {
        FTBChunksClientNet.handlePlayerDeathPacket(message.pos, message.number);
    }
}
