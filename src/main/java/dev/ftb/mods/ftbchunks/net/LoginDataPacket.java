package dev.ftb.mods.ftbchunks.net;

import java.util.Optional;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import dev.ftb.mods.ftbchunks.api.FTBChunksAPI;
import dev.ftb.mods.ftbchunks.client.FTBChunksClientNet;
import dev.ftb.mods.ftblibrary.modern.core.UUIDUtil;
import dev.ftb.mods.ftblibrary.modern.network.FriendlyByteBuf;
import dev.ftb.mods.ftblibrary.modern.network.codec.StreamCodec;
import dev.ftb.mods.ftblibrary.modern.network.protocol.CustomPacketPayload;
import dev.ftb.mods.ftblibrary.modern.resources.ResourceKey;
import dev.ftb.mods.ftblibrary.modern.world.level.Level;
import dev.ftb.mods.ftblibrary.platform.network.PacketContext;

public record LoginDataPacket(UUID serverId, @Nullable ResourceKey<Level> dimension, Optional<UUID> worldId)
    implements CustomPacketPayload {

    public LoginDataPacket(UUID serverId) {
        this(serverId, null, Optional.empty());
    }

    public LoginDataPacket(MapWorldPacket world) {
        this(world.serverId(), world.dimension(), world.worldId());
    }

    public static final Type<LoginDataPacket> TYPE = new Type<>(FTBChunksAPI.id("login_data_packet"));

    // Keep the original 16-byte UUID prefix for older clients. New clients can select the right
    // map before the first terrain packet, even when a proxy reuses the connection.
    public static final StreamCodec<FriendlyByteBuf, LoginDataPacket> STREAM_CODEC = StreamCodec.of((buf, packet) -> {
        if (packet.dimension == null) {
            UUIDUtil.STREAM_CODEC.encode(buf, packet.serverId);
        } else {
            MapWorldPacket.STREAM_CODEC
                .encode(buf, new MapWorldPacket(packet.serverId, packet.dimension, packet.worldId));
        }
    },
        buf -> buf.readableBytes() == 16 ? new LoginDataPacket(UUIDUtil.STREAM_CODEC.decode(buf))
            : new LoginDataPacket(MapWorldPacket.STREAM_CODEC.decode(buf)));

    @Override
    public Type<LoginDataPacket> type() {
        return TYPE;
    }

    public static void handle(LoginDataPacket message, PacketContext ignoredContext) {
        FTBChunksClientNet.handleLoginDataPacket(message);
    }
}
