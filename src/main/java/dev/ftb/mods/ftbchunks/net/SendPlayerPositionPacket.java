package dev.ftb.mods.ftbchunks.net;

import java.util.Optional;

import net.minecraft.entity.player.EntityPlayerMP;

import com.mojang.authlib.GameProfile;

import dev.ftb.mods.ftbchunks.api.FTBChunksAPI;
import dev.ftb.mods.ftbchunks.client.FTBChunksClient;
import dev.ftb.mods.ftblibrary.modern.core.BlockPos;
import dev.ftb.mods.ftblibrary.modern.network.FriendlyByteBuf;
import dev.ftb.mods.ftblibrary.modern.network.codec.ByteBufCodecs;
import dev.ftb.mods.ftblibrary.modern.network.codec.StreamCodec;
import dev.ftb.mods.ftblibrary.modern.network.protocol.CustomPacketPayload;
import dev.ftb.mods.ftblibrary.platform.network.PacketContext;

public record SendPlayerPositionPacket(GameProfile profile, Optional<BlockPos> pos) implements CustomPacketPayload {

    public static final Type<SendPlayerPositionPacket> TYPE = new Type<>(
        FTBChunksAPI.id("send_player_position_packet"));

    public static final StreamCodec<FriendlyByteBuf, SendPlayerPositionPacket> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.GAME_PROFILE,
        SendPlayerPositionPacket::profile,
        ByteBufCodecs.optional(BlockPos.STREAM_CODEC),
        SendPlayerPositionPacket::pos,
        SendPlayerPositionPacket::new);

    public static SendPlayerPositionPacket startTracking(EntityPlayerMP player) {
        return new SendPlayerPositionPacket(player.getGameProfile(), Optional.of(BlockPos.of(player)));
    }

    public static SendPlayerPositionPacket stopTracking(EntityPlayerMP player) {
        return new SendPlayerPositionPacket(player.getGameProfile(), Optional.empty());
    }

    @Override
    public Type<SendPlayerPositionPacket> type() {
        return TYPE;
    }

    public static void handle(SendPlayerPositionPacket message, PacketContext ignoredContext) {
        FTBChunksClient.INSTANCE.getLongRangePlayerTracker()
            .updatePlayerPos(message.profile, message.pos.orElse(null));
    }
}
