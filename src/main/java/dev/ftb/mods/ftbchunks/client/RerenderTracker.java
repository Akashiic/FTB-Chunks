package dev.ftb.mods.ftbchunks.client;

import net.minecraft.world.World;
import dev.ftb.mods.ftbchunks.client.map.ChunkUpdateTask;
import dev.ftb.mods.ftbchunks.client.map.MapManager;
import dev.ftb.mods.ftbchunks.config.FTBChunksClientConfig;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import net.minecraft.client.Minecraft;
import dev.ftb.mods.ftblibrary.modern.core.BlockPos;
import dev.ftb.mods.ftblibrary.modern.world.level.ChunkPos;
import dev.ftb.mods.ftblibrary.modern.world.level.Level;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.EmptyChunk;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/// Tracks blocks which need updating from the world into MapRegionData structures
public class RerenderTracker {
    // map of chunk pos -> set of offset within that chunk
    private final Map<ChunkPos, IntOpenHashSet> rerenderCache = new HashMap<>();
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
        MapManager manager = MapManager.getInstance().orElse(null);
        World level = Minecraft.getMinecraft().theWorld;

        if (level != null) {
            Chunk chunkAccess = loadedChunk(level, pos.x(), pos.z());
            if (chunkAccess != null) {
                FTBChunksClient.MAP_EXECUTOR.execute(new ChunkUpdateTask(manager, level, chunkAccess, pos));
            }
        }
    }

    public void run(World level, MapManager manager) {
        if (!rerenderCache.isEmpty()) {
            rerenderCache.forEach((chunkPos, blocks) -> {
                    Chunk chunkAccess = loadedChunk(level, chunkPos.x(), chunkPos.z());
                    if (chunkAccess != null) {
                        FTBChunksClient.MAP_EXECUTOR.execute(new ChunkUpdateTask(manager, level, chunkAccess, chunkPos, blocks.toIntArray()));
                    }
            });
            rerenderCache.clear();
        }
    }

    /// The chunk if the client has it (1.7.10's client provider hands out an empty chunk otherwise).
    private static Chunk loadedChunk(World level, int x, int z) {
        if (!level.getChunkProvider().chunkExists(x, z)) {
            return null;
        }
        Chunk chunk = level.getChunkFromChunkCoords(x, z);
        return chunk instanceof EmptyChunk || !chunk.isChunkLoaded ? null : chunk;
    }

    public void clear() {
        rerenderCache.clear();
        rerenderCount = 0;
    }

    public int getRerenderCount() {
        return rerenderCount;
    }
}
