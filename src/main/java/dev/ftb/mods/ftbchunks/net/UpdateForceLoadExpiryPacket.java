package dev.ftb.mods.ftbchunks.net;

import java.util.Date;

import net.minecraft.entity.player.EntityPlayerMP;

import org.jspecify.annotations.Nullable;

import dev.ftb.mods.ftbchunks.api.ClaimedChunk;
import dev.ftb.mods.ftbchunks.api.FTBChunksAPI;
import dev.ftb.mods.ftbchunks.data.ChunkSyncInfo;
import dev.ftb.mods.ftbchunks.data.ClaimedChunkManagerImpl;
import dev.ftb.mods.ftblibrary.math.ChunkDimPos;
import dev.ftb.mods.ftblibrary.modern.network.FriendlyByteBuf;
import dev.ftb.mods.ftblibrary.modern.network.codec.ByteBufCodecs;
import dev.ftb.mods.ftblibrary.modern.network.codec.StreamCodec;
import dev.ftb.mods.ftblibrary.modern.network.protocol.CustomPacketPayload;
import dev.ftb.mods.ftblibrary.modern.server.ServerCompat;
import dev.ftb.mods.ftblibrary.modern.world.level.Level;
import dev.ftb.mods.ftblibrary.platform.network.PacketContext;

public record UpdateForceLoadExpiryPacket(ChunkDimPos pos, long relativeExpiryTime) implements CustomPacketPayload {

    public static final Type<UpdateForceLoadExpiryPacket> TYPE = new Type<>(
        FTBChunksAPI.id("update_force_load_expiry_packet"));

    public static final StreamCodec<FriendlyByteBuf, UpdateForceLoadExpiryPacket> STREAM_CODEC = StreamCodec.composite(
        ChunkDimPos.STREAM_CODEC,
        UpdateForceLoadExpiryPacket::pos,
        ByteBufCodecs.VAR_LONG,
        UpdateForceLoadExpiryPacket::relativeExpiryTime,
        UpdateForceLoadExpiryPacket::new);

    public UpdateForceLoadExpiryPacket(ChunkDimPos pos, @Nullable Date expiryDate) {
        this(pos, expiryDate == null ? 0L : Math.max(0L, expiryDate.getTime() - System.currentTimeMillis()));
    }

    @Override
    public Type<UpdateForceLoadExpiryPacket> type() {
        return TYPE;
    }

    public static void handle(UpdateForceLoadExpiryPacket message, PacketContext context) {
        long now = System.currentTimeMillis();
        if (message.relativeExpiryTime < 0 || message.relativeExpiryTime > Long.MAX_VALUE - now) {
            return;
        }
        ChunkDimPos pos = message.pos;

        if (context.player() instanceof EntityPlayerMP sp && Level.dimension(sp.worldObj)
            .equals(pos.dimension())) {
            ClaimedChunk chunk = ClaimedChunkManagerImpl.getInstance()
                .getChunk(pos);
            if (chunk != null && chunk.getTeamData()
                .getTeam()
                .getRankForPlayer(sp.getUniqueID())
                .isMemberOrBetter() && chunk.isForceLoaded()) {
                chunk.setForceLoadExpiryTime(message.relativeExpiryTime == 0L ? 0L : now + message.relativeExpiryTime);
                SendChunkPacket packet = new SendChunkPacket(
                    pos.dimension(),
                    chunk.getTeamData()
                        .getTeam()
                        .getId(),
                    ChunkSyncInfo.create(
                        System.currentTimeMillis(),
                        chunk.getPos()
                            .x(),
                        chunk.getPos()
                            .z(),
                        chunk));
                packet.sendToAll(ServerCompat.server(), chunk.getTeamData());
            }
        }
    }
}
