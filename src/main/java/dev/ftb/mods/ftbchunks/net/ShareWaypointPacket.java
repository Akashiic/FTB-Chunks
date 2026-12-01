package dev.ftb.mods.ftbchunks.net;

import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

import net.minecraft.entity.player.EntityPlayerMP;

import dev.ftb.mods.ftbchunks.api.FTBChunksAPI;
import dev.ftb.mods.ftblibrary.modern.ChatFormatting;
import dev.ftb.mods.ftblibrary.modern.core.GlobalPos;
import dev.ftb.mods.ftblibrary.modern.core.UUIDUtil;
import dev.ftb.mods.ftblibrary.modern.network.FriendlyByteBuf;
import dev.ftb.mods.ftblibrary.modern.network.chat.ClickEvent;
import dev.ftb.mods.ftblibrary.modern.network.chat.Component;
import dev.ftb.mods.ftblibrary.modern.network.chat.HoverEvent;
import dev.ftb.mods.ftblibrary.modern.network.codec.ByteBufCodecs;
import dev.ftb.mods.ftblibrary.modern.network.codec.StreamCodec;
import dev.ftb.mods.ftblibrary.modern.network.protocol.CustomPacketPayload;
import dev.ftb.mods.ftblibrary.modern.server.ServerCompat;
import dev.ftb.mods.ftblibrary.platform.network.PacketContext;
import dev.ftb.mods.ftblibrary.util.NetworkHelper;
import dev.ftb.mods.ftbteams.api.FTBTeamsAPI;
import dev.ftb.mods.ftbteams.api.Team;

public record ShareWaypointPacket(String name, GlobalPos position, ShareType shareType, List<UUID> targets)
    implements CustomPacketPayload {

    public static final Type<ShareWaypointPacket> TYPE = new Type<>(FTBChunksAPI.id("share_waypoint_packet"));

    public static final StreamCodec<FriendlyByteBuf, ShareWaypointPacket> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.STRING_UTF8,
        ShareWaypointPacket::name,
        GlobalPos.STREAM_CODEC,
        ShareWaypointPacket::position,
        ShareType.STREAM_CODEC,
        ShareWaypointPacket::shareType,
        UUIDUtil.STREAM_CODEC.apply(ByteBufCodecs.list()),
        ShareWaypointPacket::targets,
        ShareWaypointPacket::new);

    @Override
    public Type<ShareWaypointPacket> type() {
        return TYPE;
    }

    public static void handle(ShareWaypointPacket message, PacketContext context) {
        EntityPlayerMP serverPlayer = (EntityPlayerMP) context.player();
        Collection<EntityPlayerMP> playersToSend = switch (message.shareType) {
            case SERVER -> ServerCompat.players();
            case PARTY -> FTBTeamsAPI.api()
                .getManager()
                .getTeamForPlayer(serverPlayer)
                .map(Team::getOnlineMembers)
                .orElse(List.of(serverPlayer));
            case PLAYER -> message.targets.stream()
                .map(id -> ServerCompat.player(ServerCompat.server(), id))
                .filter(Objects::nonNull)
                .toList();
        };

        for (EntityPlayerMP playerListPlayer : playersToSend) {
            String cords = message.position.pos()
                .getX() + " "
                + message.position.pos()
                    .getY()
                + " "
                + message.position.pos()
                    .getZ();
            String dim = message.position.dimension()
                .identifier()
                .toString();

            Component waypointText = Component.translatable(message.name)
                .withStyle(
                    style -> style.withColor(ChatFormatting.AQUA)
                        .withHoverEvent(new HoverEvent.ShowText(Component.literal(dim + " " + cords))));

            // 1.7.10 has no signed chat: a "<player> message" system line (vanilla's chat.type.text format)
            Component content = Component.translatable("ftbchunks.waypoint.shared", waypointText)
                .withStyle(
                    style -> style.withClickEvent(
                        new ClickEvent.RunCommand(
                            "/ftbchunks waypoint add \"" + message.name + "\" " + cords + " " + dim + " white true")));
            ServerCompat.sendSystemMessage(
                playerListPlayer,
                Component.translatable("chat.type.text", ServerCompat.nameComponent(serverPlayer), content));
        }
    }

    public enum ShareType {

        SERVER,
        PARTY,
        PLAYER;

        public static final StreamCodec<FriendlyByteBuf, ShareType> STREAM_CODEC = NetworkHelper
            .enumStreamCodec(ShareType.class);
    }
}
