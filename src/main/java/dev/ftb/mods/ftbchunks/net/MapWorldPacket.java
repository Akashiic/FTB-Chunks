package dev.ftb.mods.ftbchunks.net;

import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.UUID;

import net.minecraft.world.World;

import dev.ftb.mods.ftbchunks.FTBChunks;
import dev.ftb.mods.ftbchunks.api.FTBChunksAPI;
import dev.ftb.mods.ftbchunks.client.FTBChunksClientNet;
import dev.ftb.mods.ftblibrary.modern.core.UUIDUtil;
import dev.ftb.mods.ftblibrary.modern.core.registries.Registries;
import dev.ftb.mods.ftblibrary.modern.network.FriendlyByteBuf;
import dev.ftb.mods.ftblibrary.modern.network.codec.ByteBufCodecs;
import dev.ftb.mods.ftblibrary.modern.network.codec.StreamCodec;
import dev.ftb.mods.ftblibrary.modern.network.protocol.CustomPacketPayload;
import dev.ftb.mods.ftblibrary.modern.resources.ResourceKey;
import dev.ftb.mods.ftblibrary.modern.world.level.Level;
import dev.ftb.mods.ftblibrary.platform.network.PacketContext;

/// A hybrid server can present several different worlds as dimension 0 on the wire.
/// Keep the server's logical key for claims and teleportation, and scope the map files by world.
public record MapWorldPacket(UUID serverId, ResourceKey<Level> dimension, Optional<UUID> worldId)
    implements CustomPacketPayload {

    public static final Type<MapWorldPacket> TYPE = new Type<>(FTBChunksAPI.id("map_world"));
    public static final StreamCodec<FriendlyByteBuf, MapWorldPacket> STREAM_CODEC = StreamCodec.composite(
        UUIDUtil.STREAM_CODEC,
        MapWorldPacket::serverId,
        ResourceKey.streamCodec(Registries.DIMENSION),
        MapWorldPacket::dimension,
        UUIDUtil.STREAM_CODEC.apply(ByteBufCodecs::optional),
        MapWorldPacket::worldId,
        MapWorldPacket::new);

    public static MapWorldPacket of(UUID serverId, World world) {
        ResourceKey<Level> key = Level.dimension(world);
        return new MapWorldPacket(serverId, key, worldId(world, key, world.provider.dimensionId));
    }

    static Optional<UUID> worldId(Object world, ResourceKey<Level> key, int id) {
        Optional<UUID> uid = bukkitId(world);
        // An extra vanilla provider can also receive a vanilla key on pure Forge.
        if (uid.isEmpty()
            && (key == Level.OVERWORLD && id != 0 || key == Level.NETHER && id != -1 || key == Level.END && id != 1)) {
            uid = Optional.of(UUID.nameUUIDFromBytes(("dimension:" + id).getBytes(StandardCharsets.UTF_8)));
        }
        return uid;
    }

    private static Optional<UUID> bukkitId(Object world) {
        // Neither CraftBukkit nor its version-specific CraftWorld is a compile-time dependency.
        try {
            Object craftWorld = world.getClass()
                .getMethod("getWorld")
                .invoke(world);
            if (craftWorld == null) {
                return Optional.empty();
            }
            return Optional.ofNullable(
                (UUID) craftWorld.getClass()
                    .getMethod("getUID")
                    .invoke(craftWorld));
        } catch (NoSuchMethodException ignored) {
            return Optional.empty();
        } catch (ReflectiveOperationException ex) {
            FTBChunks.LOGGER.warn("Could not obtain the Bukkit world UUID", ex);
            return Optional.empty();
        }
    }

    @Override
    public Type<MapWorldPacket> type() {
        return TYPE;
    }

    public static void handle(MapWorldPacket message, PacketContext ignored) {
        FTBChunksClientNet.handleMapWorld(message);
    }
}
