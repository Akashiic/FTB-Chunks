package dev.ftb.mods.ftbchunks.net;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.world.WorldServer;

import dev.ftb.mods.ftbchunks.api.FTBChunksAPI;
import dev.ftb.mods.ftbchunks.util.FTBCUtils;
import dev.ftb.mods.ftbchunks.util.HeightUtils;
import dev.ftb.mods.ftblibrary.modern.core.BlockPos;
import dev.ftb.mods.ftblibrary.modern.core.registries.Registries;
import dev.ftb.mods.ftblibrary.modern.network.FriendlyByteBuf;
import dev.ftb.mods.ftblibrary.modern.network.codec.ByteBufCodecs;
import dev.ftb.mods.ftblibrary.modern.network.codec.StreamCodec;
import dev.ftb.mods.ftblibrary.modern.network.protocol.CustomPacketPayload;
import dev.ftb.mods.ftblibrary.modern.resources.ResourceKey;
import dev.ftb.mods.ftblibrary.modern.server.ServerCompat;
import dev.ftb.mods.ftblibrary.modern.server.permissions.Permissions;
import dev.ftb.mods.ftblibrary.modern.world.level.Level;
import dev.ftb.mods.ftblibrary.platform.network.PacketContext;

public record TeleportFromMapPacket(BlockPos pos, boolean unknownY, ResourceKey<Level> dimension)
    implements CustomPacketPayload {

    public static final Type<TeleportFromMapPacket> TYPE = new Type<>(FTBChunksAPI.id("teleport_from_map_packet"));

    public static final StreamCodec<FriendlyByteBuf, TeleportFromMapPacket> STREAM_CODEC = StreamCodec.composite(
        BlockPos.STREAM_CODEC,
        TeleportFromMapPacket::pos,
        ByteBufCodecs.BOOL,
        TeleportFromMapPacket::unknownY,
        ResourceKey.streamCodec(Registries.DIMENSION),
        TeleportFromMapPacket::dimension,
        TeleportFromMapPacket::new);

    @Override
    public Type<TeleportFromMapPacket> type() {
        return TYPE;
    }

    public static void handle(TeleportFromMapPacket message, PacketContext context) {
        EntityPlayerMP serverPlayer = (EntityPlayerMP) context.player();
        WorldServer level = Level.get(ServerCompat.server(), message.dimension);

        if (level != null && ServerCompat.hasPermission(serverPlayer, Permissions.COMMANDS_GAMEMASTER)) {
            int x1 = message.pos.getX();
            int y1 = message.pos.getY();
            int z1 = message.pos.getZ();

            if (message.unknownY) {
                int topY = HeightUtils.getTeleportY(level, x1, z1);
                if (topY == HeightUtils.UNKNOWN) {
                    return;
                }
                y1 = topY;
            }

            FTBCUtils.teleportPlayer(serverPlayer, level, x1 + 0.5D, y1 + 0.1D, z1 + 0.5D);
        }
    }
}
