package dev.ftb.mods.ftbchunks.net;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;

import net.minecraft.entity.player.EntityPlayerMP;

import org.jetbrains.annotations.Nullable;

import dev.ftb.mods.ftbchunks.FTBChunks;
import dev.ftb.mods.ftbchunks.api.ChunkTeamData;
import dev.ftb.mods.ftbchunks.api.ClaimResult;
import dev.ftb.mods.ftbchunks.api.FTBChunksAPI;
import dev.ftb.mods.ftbchunks.api.event.ChunkChangeEvent.Operation;
import dev.ftb.mods.ftbchunks.data.ClaimedChunkManagerImpl;
import dev.ftb.mods.ftblibrary.math.XZ;
import dev.ftb.mods.ftblibrary.modern.ChatFormatting;
import dev.ftb.mods.ftblibrary.modern.commands.CommandSourceStack;
import dev.ftb.mods.ftblibrary.modern.core.UUIDUtil;
import dev.ftb.mods.ftblibrary.modern.network.FriendlyByteBuf;
import dev.ftb.mods.ftblibrary.modern.network.chat.Component;
import dev.ftb.mods.ftblibrary.modern.network.codec.ByteBufCodecs;
import dev.ftb.mods.ftblibrary.modern.network.codec.StreamCodec;
import dev.ftb.mods.ftblibrary.modern.network.protocol.CustomPacketPayload;
import dev.ftb.mods.ftblibrary.modern.server.ServerCompat;
import dev.ftb.mods.ftblibrary.modern.server.permissions.Permissions;
import dev.ftb.mods.ftblibrary.modern.world.level.Level;
import dev.ftb.mods.ftblibrary.platform.network.PacketContext;
import dev.ftb.mods.ftblibrary.platform.network.Server2PlayNetworking;
import dev.ftb.mods.ftblibrary.util.NetworkHelper;
import dev.ftb.mods.ftbteams.api.FTBTeamsAPI;

/// Sent by client to claim/unclaim/load/unload one or more chunks.
///
/// - If `tryAdminChanges` is true, the requesting player must be an admin
/// - If a non-empty `teamId` is supplied, the requesting player must either be an admin, or be a member of that team
///
/// @param action the action to carry out
/// @param chunks positions of the chunks to change
/// @param tryAdminChanges if true, chunks owned by a team other than the operating team can be affected
/// @param teamId if non-empty, operate as the team for this ID; otherwise, operate as the requesting player's team
public record RequestChunkChangePacket(Operation action, Set<XZ> chunks, boolean tryAdminChanges, Optional<UUID> teamId)
    implements CustomPacketPayload {

    public static final Type<RequestChunkChangePacket> TYPE = new Type<>(
        FTBChunksAPI.id("request_chunk_change_packet"));

    public static final StreamCodec<FriendlyByteBuf, RequestChunkChangePacket> STREAM_CODEC = StreamCodec.composite(
        NetworkHelper.enumStreamCodec(Operation.class),
        RequestChunkChangePacket::action,
        XZ.STREAM_CODEC.apply(ByteBufCodecs.collection(HashSet::new)),
        RequestChunkChangePacket::chunks,
        ByteBufCodecs.BOOL,
        RequestChunkChangePacket::tryAdminChanges,
        UUIDUtil.STREAM_CODEC.apply(ByteBufCodecs::optional),
        RequestChunkChangePacket::teamId,
        RequestChunkChangePacket::new);

    @Override
    public Type<RequestChunkChangePacket> type() {
        return TYPE;
    }

    public static void handle(RequestChunkChangePacket message, PacketContext context) {
        EntityPlayerMP player = (EntityPlayerMP) context.player();
        CommandSourceStack source = CommandSourceStack.of(player);

        ChunkTeamData data = getTeamData(player, message);
        if (data == null) {
            return;
        }

        Function<XZ, ClaimResult> consumer = switch (message.action) {
            case CLAIM -> pos -> data.claim(source, pos.dim(player.worldObj), false);
            case UNCLAIM -> pos -> data.unclaim(source, pos.dim(player.worldObj), false, message.tryAdminChanges);
            case LOAD -> pos -> data.forceLoad(source, pos.dim(player.worldObj), false, message.tryAdminChanges);
            case UNLOAD -> pos -> data.unForceLoad(source, pos.dim(player.worldObj), false, message.tryAdminChanges);
        };

        Map<String, Integer> problems = new HashMap<>();

        int changed = 0;
        for (XZ pos : message.chunks) {
            ClaimResult r = consumer.apply(pos);
            if (!r.isSuccess()) {
                FTBChunks.LOGGER.debug(
                    "{} tried to {} @ {}:{}:{} but got result {}",
                    player.getCommandSenderName(),
                    message.action.name(),
                    Level.dimension(player.worldObj)
                        .identifier(),
                    pos.x(),
                    pos.z(),
                    r);
                problems.put(r.getResultId(), problems.getOrDefault(r.getResultId(), 0) + 1);
            } else {
                changed++;
            }
        }

        Server2PlayNetworking.send(player, new ChunkChangeResponsePacket(message.chunks.size(), changed, problems));

        SendGeneralDataPacket.send(data, player);

        if (message.teamId.isPresent()) {
            SendGeneralDataPacket.send(
                data,
                data.getTeam()
                    .getOnlineMembers());
        }
    }

    @Nullable
    private static ChunkTeamData getTeamData(EntityPlayerMP player, RequestChunkChangePacket message) {
        return message.teamId()
            .map(
                teamId -> FTBTeamsAPI.api()
                    .getManager()
                    .getTeamByID(teamId)
                    .map(team -> {
                        ChunkTeamData data = ClaimedChunkManagerImpl.getInstance()
                            .getOrCreateData(team);
                        if (!ServerCompat.hasPermission(player, Permissions.COMMANDS_GAMEMASTER) && !data.getTeam()
                            .getMembers()
                            .contains(player.getUniqueID())) {
                            // player must be an admin to make changes as a different team!
                            return null;
                        }
                        return data;
                    })
                    .orElseGet(() -> {
                        ServerCompat.sendSystemMessage(
                            player,
                            Component.translatable("ftbteams.team_not_found", teamId, ChatFormatting.RED));
                        return null;
                    }))
            .orElseGet(
                () -> ClaimedChunkManagerImpl.getInstance()
                    .getOrCreateData(player));
    }
}
