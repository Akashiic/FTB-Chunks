package dev.ftb.mods.ftbchunks.client.map;

import dev.ftb.mods.ftblibrary.modern.core.registries.Registries;
import dev.ftb.mods.ftblibrary.modern.network.FriendlyByteBuf;
import dev.ftb.mods.ftblibrary.modern.network.codec.ByteBufCodecs;
import dev.ftb.mods.ftblibrary.modern.network.codec.StreamCodec;
import dev.ftb.mods.ftblibrary.modern.resources.ResourceKey;
import dev.ftb.mods.ftblibrary.modern.world.level.Level;

public record RegionSyncKey(ResourceKey<Level> dim, int x, int z, int random) {

    public static StreamCodec<FriendlyByteBuf, RegionSyncKey> STREAM_CODEC = StreamCodec.composite(
        ResourceKey.streamCodec(Registries.DIMENSION),
        RegionSyncKey::dim,
        ByteBufCodecs.INT,
        RegionSyncKey::x,
        ByteBufCodecs.INT,
        RegionSyncKey::z,
        ByteBufCodecs.INT,
        RegionSyncKey::random,
        RegionSyncKey::new);
}
