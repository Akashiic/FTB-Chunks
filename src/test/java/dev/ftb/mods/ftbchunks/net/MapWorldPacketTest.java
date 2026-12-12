package dev.ftb.mods.ftbchunks.net;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import dev.ftb.mods.ftblibrary.modern.network.FriendlyByteBuf;
import dev.ftb.mods.ftblibrary.modern.world.level.Level;
import io.netty.buffer.Unpooled;

class MapWorldPacketTest {

    public record HybridWorld(UUID uid) {

        public HybridWorld getWorld() {
            return this;
        }

        public UUID getUID() {
            return uid;
        }
    }

    @Test
    void bukkitIdentitySurvivesDimensionRemappingAndPacketRoundTrip() {
        UUID server = UUID.randomUUID();
        UUID world = UUID.randomUUID();
        Optional<UUID> uid = MapWorldPacket.worldId(new HybridWorld(world), Level.OVERWORLD, 0);
        assertEquals(Optional.of(world), uid);
        assertEquals(uid, MapWorldPacket.worldId(new HybridWorld(world), Level.OVERWORLD, 42));
        assertNotEquals(uid, MapWorldPacket.worldId(new HybridWorld(UUID.randomUUID()), Level.OVERWORLD, 0));

        MapWorldPacket packet = new MapWorldPacket(server, Level.OVERWORLD, uid);
        FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            MapWorldPacket.STREAM_CODEC.encode(buffer, packet);
            assertEquals(packet, MapWorldPacket.STREAM_CODEC.decode(buffer));
            assertEquals(0, buffer.readableBytes());
        } finally {
            buffer.release();
        }
    }

    @Test
    void loginPreservesTheServerPrefixAndAcceptsOlderServers() {
        UUID server = UUID.randomUUID();
        LoginDataPacket legacy = new LoginDataPacket(server);
        LoginDataPacket scoped = new LoginDataPacket(server, Level.OVERWORLD, Optional.of(UUID.randomUUID()));
        FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            LoginDataPacket.STREAM_CODEC.encode(buffer, legacy);
            assertEquals(16, buffer.readableBytes());
            assertEquals(legacy, LoginDataPacket.STREAM_CODEC.decode(buffer));
            LoginDataPacket.STREAM_CODEC.encode(buffer, scoped);
            buffer.markReaderIndex();
            assertEquals(server, buffer.readUUID());
            buffer.resetReaderIndex();
            assertEquals(scoped, LoginDataPacket.STREAM_CODEC.decode(buffer));
        } finally {
            buffer.release();
        }
    }

    @Test
    void extraVanillaProvidersDoNotReuseTheDefaultMap() {
        Object forge = new Object();
        assertTrue(
            MapWorldPacket.worldId(forge, Level.OVERWORLD, 0)
                .isEmpty());
        assertTrue(
            MapWorldPacket.worldId(forge, Level.NETHER, -1)
                .isEmpty());
        assertTrue(
            MapWorldPacket.worldId(forge, Level.END, 1)
                .isEmpty());
        var extra = MapWorldPacket.worldId(forge, Level.OVERWORLD, 7);
        assertTrue(extra.isPresent());
        assertNotEquals(extra, MapWorldPacket.worldId(forge, Level.OVERWORLD, 8));
    }
}
