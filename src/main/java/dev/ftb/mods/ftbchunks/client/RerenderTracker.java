package dev.ftb.mods.ftbchunks.client;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import net.minecraft.client.Minecraft;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.EmptyChunk;

import dev.ftb.mods.ftbchunks.client.map.ChunkUpdateTask;
import dev.ftb.mods.ftbchunks.client.map.MapDimension;
import dev.ftb.mods.ftbchunks.client.map.MapManager;
import dev.ftb.mods.ftbchunks.config.FTBChunksClientConfig;
import dev.ftb.mods.ftblibrary.modern.core.BlockPos;
import dev.ftb.mods.ftblibrary.modern.world.level.ChunkPos;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;

/// Tracks blocks which need updating from the world into MapRegionData structures
public class RerenderTracker {

    // map of chunk pos -> set of offset within that chunk
    private final Map<ChunkPos, IntOpenHashSet> rerenderCache = new HashMap<>();
    private final Set<ChunkPos> pendingChunks = new HashSet<>();
    // for debug reporting
    private int rerenderCount = 0;

    public Set<ChunkPos> getPendingRerender() {
        return rerenderCache.keySet();
    }

    public void requestRerender(BlockPos pos) {
        ChunkPos chunkPos = ChunkPos.containing(pos);
        IntOpenHashSet set = rerenderCache.computeIfAbsent(chunkPos, _ -> new IntOpenHashSet());

        if (set.add((pos.getX() & 15) + ((pos.getZ() & 15) * 16))) {
            if (FTBChunksClientConfig.DEBUG_INFO.get()) {
                rerenderCount++;
            }
        }
    }

    public void requestRerender(ChunkPos pos) {
        World level = Minecraft.getMinecraft().theWorld;
        MapManager manager = MapManager.getInstance()
            .orElse(null);
        if (manager == null || level == null) {
            return;
        }
        if (manager.isAwaitingWorld()) {
            pendingChunks.add(pos);
            return;
        }
        Chunk chunk = loadedChunk(level, pos.x(), pos.z());
        if (chunk != null) {
            MapDimension dimension = manager.getDimension(manager.currentKey(level.provider.dimensionId));
            FTBChunksClient.MAP_EXECUTOR.execute(new ChunkUpdateTask(dimension, level, chunk, pos));
        }
    }

    public void run(World level, MapManager manager) {
        if (manager.isAwaitingWorld()) {
            return;
        }
        pendingChunks.forEach(this::requestRerender);
        pendingChunks.clear();
        if (!rerenderCache.isEmpty()) {
            MapDimension dimension = manager.getDimension(manager.currentKey(level.provider.dimensionId));
            rerenderCache.forEach((chunkPos, blocks) -> {
                Chunk chunkAccess = loadedChunk(level, chunkPos.x(), chunkPos.z());
                if (chunkAccess != null) {
                    FTBChunksClient.MAP_EXECUTOR
                        .execute(new ChunkUpdateTask(dimension, level, chunkAccess, chunkPos, blocks.toIntArray()));
                }
            });
            rerenderCache.clear();
        }
    }

    /// The chunk if the client has it (1.7.10's client provider hands out an empty chunk otherwise).
    private static Chunk loadedChunk(World level, int x, int z) {
        if (!level.getChunkProvider()
            .chunkExists(x, z)) {
            return null;
        }
        Chunk chunk = level.getChunkFromChunkCoords(x, z);
        return chunk instanceof EmptyChunk || !chunk.isChunkLoaded ? null : chunk;
    }

    public void clear() {
        pendingChunks.clear();
        rerenderCache.clear();
        rerenderCount = 0;
    }

    public int getRerenderCount() {
        return rerenderCount;
    }
}
