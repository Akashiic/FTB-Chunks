package dev.ftb.mods.ftbchunks.net;

import net.minecraft.entity.player.EntityPlayerMP;

import dev.ftb.mods.ftbchunks.api.FTBChunksAPI;
import dev.ftb.mods.ftbchunks.client.map.RegionSyncKey;
import dev.ftb.mods.ftbchunks.data.ChunkTeamDataImpl;
import dev.ftb.mods.ftbchunks.data.ClaimedChunkManagerImpl;
import dev.ftb.mods.ftblibrary.modern.network.FriendlyByteBuf;
import dev.ftb.mods.ftblibrary.modern.network.codec.ByteBufCodecs;
import dev.ftb.mods.ftblibrary.modern.network.codec.StreamCodec;
import dev.ftb.mods.ftblibrary.modern.network.protocol.CustomPacketPayload;
import dev.ftb.mods.ftblibrary.modern.server.ServerCompat;
import dev.ftb.mods.ftblibrary.platform.network.PacketContext;
import dev.ftb.mods.ftblibrary.platform.network.Server2PlayNetworking;

public record SyncTXPacket(RegionSyncKey key, int offset, int total, byte[] data) implements CustomPacketPayload {

    public static final Type<SyncTXPacket> TYPE = new Type<>(FTBChunksAPI.id("sync_tx_packet"));

    public static final StreamCodec<FriendlyByteBuf, SyncTXPacket> STREAM_CODEC = StreamCodec.composite(
        RegionSyncKey.STREAM_CODEC,
        SyncTXPacket::key,
        ByteBufCodecs.VAR_INT,
        SyncTXPacket::offset,
        ByteBufCodecs.VAR_INT,
        SyncTXPacket::total,
        ByteBufCodecs.BYTE_ARRAY,
        SyncTXPacket::data,
        SyncTXPacket::new);

    @Override
    public Type<SyncTXPacket> type() {
        return TYPE;
    }

    public static void handle(SyncTXPacket message, PacketContext context) {
        EntityPlayerMP serverPlayer = (EntityPlayerMP) context.player();
        ChunkTeamDataImpl teamData = ClaimedChunkManagerImpl.getInstance()
            .getOrCreateData(serverPlayer);
        if (teamData != null) {
            for (EntityPlayerMP p1 : ServerCompat.players(ServerCompat.server())) {
                if (p1 != serverPlayer && teamData.isAlly(serverPlayer.getUniqueID())) {
                    Server2PlayNetworking.send(p1, message);
                }
            }
        }
    }
}
