package dev.ftb.mods.ftbchunks.net;

import java.util.UUID;

import dev.ftb.mods.ftbchunks.api.FTBChunksAPI;
import dev.ftb.mods.ftbchunks.client.gui.map.ChunkScreen;
import dev.ftb.mods.ftblibrary.modern.ChatFormatting;
import dev.ftb.mods.ftblibrary.modern.core.UUIDUtil;
import dev.ftb.mods.ftblibrary.modern.network.FriendlyByteBuf;
import dev.ftb.mods.ftblibrary.modern.network.chat.Component;
import dev.ftb.mods.ftblibrary.modern.network.codec.StreamCodec;
import dev.ftb.mods.ftblibrary.modern.network.protocol.CustomPacketPayload;
import dev.ftb.mods.ftblibrary.modern.server.ServerCompat;
import dev.ftb.mods.ftblibrary.platform.network.PacketContext;
import dev.ftb.mods.ftbteams.api.FTBTeamsAPI;

public record OpenClaimGUIPacket(UUID teamId) implements CustomPacketPayload {

    public static final Type<OpenClaimGUIPacket> TYPE = new Type<>(FTBChunksAPI.id("open_claim_gui_packet"));

    public static final StreamCodec<FriendlyByteBuf, OpenClaimGUIPacket> STREAM_CODEC = StreamCodec
        .composite(UUIDUtil.STREAM_CODEC, OpenClaimGUIPacket::teamId, OpenClaimGUIPacket::new);

    @Override
    public Type<OpenClaimGUIPacket> type() {
        return TYPE;
    }

    public static void handle(OpenClaimGUIPacket message, PacketContext context) {
        FTBTeamsAPI.api()
            .getClientManager()
            .getTeamByID(message.teamId)
            .ifPresentOrElse(
                ChunkScreen::openChunkScreen,
                () -> ServerCompat.sendSystemMessage(
                    context.player(),
                    Component.translatable("ftbteams.team_not_found", message.teamId, ChatFormatting.RED)));
    }

}
