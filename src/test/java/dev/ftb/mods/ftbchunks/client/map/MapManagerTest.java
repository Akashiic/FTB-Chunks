package dev.ftb.mods.ftbchunks.client.map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import dev.ftb.mods.ftblibrary.math.XZ;
import dev.ftb.mods.ftblibrary.modern.world.level.Level;

class MapManagerTest {

    @TempDir
    Path data;
    private final UUID server = UUID.randomUUID();

    private MapRegion open(UUID worldId) {
        MapManager manager = new MapManager(server, Optional.of(worldId), data);
        return manager.getDimension(Level.OVERWORLD)
            .getRegion(XZ.of(0, 0));
    }

    private void save(UUID worldId, short height) {
        MapRegion mapRegion = open(worldId);
        MapRegionData region = mapRegion.getDataBlocking();
        MapChunk chunk = new MapChunk(mapRegion, XZ.of(0, 0));
        chunk.setModified(1);
        mapRegion.addMapChunk(chunk);
        region.height[0] = height;
        region.write(Runnable::run);
    }

    @Test
    void sameCoordinatesInTwoOverworldsStaySeparateAcrossLobbyTransfers() {
        UUID lobby = UUID.randomUUID();
        UUID survival = UUID.randomUUID();
        save(lobby, (short) 100);
        save(survival, (short) 64);
        assertEquals(100, open(lobby).getDataBlocking().height[0]);
        assertEquals(64, open(survival).getDataBlocking().height[0]);
    }

    @Test
    void respawnWaitsForTheServerEvenIfTheClientDimensionStaysZero() {
        MapManager manager = new MapManager(server, Optional.empty(), data);
        manager.setMapWorld(Level.OVERWORLD, Optional.empty());
        manager.beginRespawn();
        assertTrue(manager.isAwaitingWorld());
        manager.setMapWorld(Level.NETHER, Optional.empty());
        assertFalse(manager.isAwaitingWorld());
        assertEquals(Level.NETHER, manager.currentKey(0));
        manager.beginRespawn();
        manager.setMapWorld(Level.OVERWORLD, Optional.empty());
        assertEquals(Level.OVERWORLD, manager.currentKey(0));
    }

    @Test
    void unscopedServerKeepsExistingMapDirectory() {
        MapManager manager = new MapManager(server, Optional.empty(), data);
        manager.beginRespawn();
        assertFalse(manager.isAwaitingWorld());
        assertEquals(Level.NETHER, manager.currentKey(-1));
        assertEquals(data.resolve("minecraft_overworld"), manager.getDimension(Level.OVERWORLD).directory);
    }
}
