package dev.ftb.mods.ftbchunks.net;

import java.util.UUID;

import net.minecraft.entity.player.EntityPlayerMP;

import dev.ftb.mods.ftbchunks.ClaimVisibilityOverride;
import dev.ftb.mods.ftbchunks.api.FTBChunksAPI;
import dev.ftb.mods.ftbchunks.data.ClaimedChunkManagerImpl;
import dev.ftb.mods.ftblibrary.modern.network.FriendlyByteBuf;
import dev.ftb.mods.ftblibrary.modern.network.codec.StreamCodec;
import dev.ftb.mods.ftblibrary.modern.network.protocol.CustomPacketPayload;
import dev.ftb.mods.ftblibrary.platform.network.PacketContext;
import dev.ftb.mods.ftbteams.api.FTBTeamsAPI;

public enum ChunkScreenClosed implements CustomPacketPayload {

    INSTANCE;

    public static final Type<ChunkScreenClosed> TYPE = new Type<>(FTBChunksAPI.id("chunk_screen_closed"));
    public static final StreamCodec<FriendlyByteBuf, ChunkScreenClosed> STREAM_CODEC = StreamCodec.unit(INSTANCE);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(ChunkScreenClosed ignored, PacketContext context) {
        if (context.player() instanceof EntityPlayerMP sp) {
            UUID teamId = ClaimVisibilityOverride.INSTANCE.remove(sp);
            if (teamId != null) {
                FTBTeamsAPI.api()
                    .getManager()
                    .getTeamByID(teamId)
                    .ifPresent(
                        team -> ClaimedChunkManagerImpl.getInstance()
                            .getOrCreateData(team)
                            .syncChunksToPlayer(sp));
            }
        }
    }
}
