package dev.ftb.mods.ftbchunks.client.map;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.UUID;
import java.util.stream.Collectors;

import net.minecraft.block.Block;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.biome.BiomeGenBase;

import org.jspecify.annotations.Nullable;

import dev.ftb.mods.ftbchunks.FTBChunks;
import dev.ftb.mods.ftbchunks.client.ClientTaskQueue;
import dev.ftb.mods.ftbchunks.client.ColorMapLoader;
import dev.ftb.mods.ftbchunks.client.FTBChunksClient;
import dev.ftb.mods.ftbchunks.client.map.color.BlockColor;
import dev.ftb.mods.ftbchunks.client.map.color.BlockColors;
import dev.ftb.mods.ftbchunks.config.FTBChunksClientConfig;
import dev.ftb.mods.ftblibrary.math.ChunkDimPos;
import dev.ftb.mods.ftblibrary.modern.core.registries.Registries;
import dev.ftb.mods.ftblibrary.modern.resources.Identifiers;
import dev.ftb.mods.ftblibrary.modern.resources.ResourceKey;
import dev.ftb.mods.ftblibrary.modern.world.level.Level;
import dev.ftb.mods.ftblibrary.platform.Platform;
import dev.ftb.mods.ftbteams.api.Team;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;

public class MapManager implements MapTask {

    // 4MB per 512x512 region data:
    // - 0.5MB each for heightmap and water/light/biome map
    // - 1MB each for foliage, grass & water
    public static final long MEMORY_PER_REGION = 4L * 1024L * 1024L;

    // A baked region map texture retains a 512x512 RGBA NativeImage mirror (native heap) plus the
    // equivalent GPU-resident texture - ~1MB each, on top of the raw region data above.
    public static final long MEMORY_PER_REGION_TEXTURE = 2L * 1024L * 1024L;

    @Nullable
    private static MapManager instance;

    public final Object lock = new Object();

    private volatile boolean invalid;
    private final Optional<UUID> worldId;
    @Nullable
    private ResourceKey<Level> serverDimension;
    private boolean awaitingWorld;
    private final UUID serverId;
    private final Path directory;
    private final Map<ResourceKey<Level>, MapDimension> dimensions;

    private boolean needsSave;
    @Nullable
    private MapDimension pendingRegionPurge = null;

    private final Int2ObjectOpenHashMap<ResourceLocation> blockColorIndexMap;
    private final Object2IntOpenHashMap<ResourceLocation> blockColorIndexMapReverse;
    // 1.7.10 biomes are numbered (0-255): the colour index is the biome id + 1, and biome_map.txt only records the
    // names (upstream hands out indices per biome key and stores them on the biome with a mixin)
    private final Int2ObjectOpenHashMap<String> biomeColorIndexMap;
    private final Int2ObjectOpenHashMap<BlockColor> blockIdToColCache;
    private final PendingUpdateEvents pendingUpdateEvents;

    MapManager(UUID serverId, Optional<UUID> worldId, Path serverDirectory) {
        this.worldId = worldId;
        this.serverId = serverId;
        this.directory = worldId.map(
            uid -> serverDirectory.resolve("worlds")
                .resolve(uid.toString()))
            .orElse(serverDirectory);

        invalid = false;
        dimensions = new LinkedHashMap<>();
        needsSave = false;

        blockColorIndexMap = new Int2ObjectOpenHashMap<>();
        blockColorIndexMap.defaultReturnValue(BlockKeys.AIR);
        blockColorIndexMapReverse = new Object2IntOpenHashMap<>();
        blockColorIndexMapReverse.defaultReturnValue(0);
        biomeColorIndexMap = new Int2ObjectOpenHashMap<>();

        blockIdToColCache = new Int2ObjectOpenHashMap<>();

        pendingUpdateEvents = new PendingUpdateEvents();

        try {
            Path dimFile = this.directory.resolve("dimensions.txt");
            if (Files.exists(dimFile)) {
                for (String s : Files.readAllLines(dimFile)) {
                    s = s.trim();
                    if (s.length() >= 3) {
                        try {
                            ResourceLocation dimId = Identifiers.parse(s);
                            ResourceKey<Level> key = ResourceKey.create(Registries.DIMENSION, dimId);
                            dimensions.put(key, new MapDimension(this, key, directory));
                        } catch (IllegalArgumentException e) {
                            FTBChunks.LOGGER.warn("skipping invalid entry '{}' in dimensions.txt", s);
                        }
                    }
                }
            } else {
                needsSave = true;
            }

            Path blockFile = this.directory.resolve("block_map.txt");
            if (Files.exists(blockFile)) {
                for (String s : Files.readAllLines(blockFile)) {
                    s = s.trim();
                    if (!s.isEmpty()) {
                        String[] s1 = s.split(" ", 2);
                        try {
                            int i = Integer.decode(s1[0]);
                            // not Identifiers.parse: palette keys carry "@meta", which modern id rules refuse
                            ResourceLocation loc = new ResourceLocation(s1[1]);
                            blockColorIndexMap.put(i, loc);
                            blockColorIndexMapReverse.put(loc, i);
                        } catch (IllegalArgumentException e) {
                            FTBChunks.LOGGER.warn("skipping invalid entry '{}' in block_map.txt", s);
                        }
                    }
                }
            } else {
                needsSave = true;
            }

            // biome_map.txt: written for reference only (indices are biome ids + 1)
        } catch (Exception ex) {
            FTBChunks.LOGGER.error("errors detecting loading map manager data from {}", directory);
            ex.printStackTrace();
        }
    }

    public static Optional<MapManager> getInstance() {
        return Optional.ofNullable(instance);
    }

    public static void startUp(UUID serverId) {
        startUp(serverId, Optional.empty(), null);
    }

    public static void startUp(UUID serverId, Optional<UUID> worldId, @Nullable ResourceKey<Level> dimension) {
        // Ensure if existing manager instance is cleaned up first
        // Necessary if player is switching servers, e.g. with Velocity proxy or similar
        shutdown();

        Path dir = Platform.get()
            .paths()
            .gamePath()
            .resolve("local/ftbchunks/data/" + serverId);
        instance = new MapManager(serverId, worldId, dir);
        instance.serverDimension = dimension;
    }

    public void setMapWorld(ResourceKey<Level> dimension, Optional<UUID> uid) {
        if (!worldId.equals(uid)) {
            startUp(serverId, uid, dimension);
            return;
        }
        serverDimension = dimension;
        awaitingWorld = false;
        MapDimension.clearCurrentDimension();
    }

    public void beginRespawn() {
        // Legacy servers send only LoginDataPacket. Keep local dimension detection on those servers.
        awaitingWorld = serverDimension != null;
        MapDimension.clearCurrentDimension();
    }

    public boolean isAwaitingWorld() {
        return awaitingWorld;
    }

    public ResourceKey<Level> currentKey(int clientDimensionId) {
        return serverDimension == null ? Level.key(clientDimensionId) : serverDimension;
    }

    public static void shutdown() {
        if (instance != null) {
            instance.saveAllRegions();
            ClientTaskQueue.flushTasks();
            instance.release();
            MapDimension.clearCurrentDimension();
            instance = null;
        }
    }

    public UUID getServerId() {
        return serverId;
    }

    public void saveAllRegions() {
        if (MapManager.instance == null) {
            return;
        }

        synchronized (lock) {
            for (MapDimension dimension : MapManager.instance.getDimensions()
                .values()) {
                dimension.getLoadedRegions()
                    .forEach(MapRegion::saveIfChanged);
                dimension.saveIfChanged();
            }
        }

        if (MapManager.instance.needsSave) {
            ClientTaskQueue.queue(MapManager.instance);
            MapManager.instance.needsSave = false;
        }
    }

    public Map<ResourceKey<Level>, MapDimension> getDimensions() {
        synchronized (lock) {
            return dimensions;
        }
    }

    public MapDimension getDimension(ResourceKey<Level> dim) {
        synchronized (lock) {
            return getDimensions().computeIfAbsent(dim, dimKey -> {
                needsSave = true;
                return new MapDimension(this, dimKey, directory);
            });
        }
    }

    public boolean isInvalid() {
        return invalid;
    }

    public void release() {
        for (MapDimension dimension : getDimensions().values()) {
            dimension.release();
        }

        blockIdToColCache.clear();
        invalid = true;
    }

    public void updateAllRegions(boolean save) {
        for (MapDimension dimension : getDimensions().values()) {
            for (MapRegion region : dimension.getRegions()
                .values()) {
                region.update(save);
            }
        }

        FTBChunksClient.INSTANCE.getMinimapRenderer()
            .requestTextureRefresh();
    }

    @Override
    public void runMapTask() throws Exception {
        List<String> dimensionsList = dimensions.keySet()
            .stream()
            .map(
                key -> key.identifier()
                    .toString())
            .collect(Collectors.toList());

        List<String> blockColorIndexMapList = blockColorIndexMap.int2ObjectEntrySet()
            .stream()
            .sorted(
                Comparator.comparing(
                    e -> e.getValue()
                        .toString())) // 1.7.10 ResourceLocation is not Comparable
            .map(key -> String.format("#%06X %s", key.getIntKey(), key.getValue()))
            .collect(Collectors.toList());

        List<String> biomeColorIndexMapList = biomeColorIndexMap.int2ObjectEntrySet()
            .stream()
            .sorted(Comparator.comparingInt(Int2ObjectMap.Entry::getIntKey))
            .map(key -> String.format("#%03X %s", key.getIntKey(), key.getValue()))
            .collect(Collectors.toList());

        FTBChunksClient.MAP_EXECUTOR.execute(() -> {
            try {
                Files.createDirectories(directory);
                Files.write(directory.resolve("dimensions.txt"), dimensionsList);
                Files.write(directory.resolve("block_map.txt"), blockColorIndexMapList);
                Files.write(directory.resolve("biome_map.txt"), biomeColorIndexMapList);
            } catch (Exception ex) {
                ex.printStackTrace();
            }
        });
    }

    public int getBlockColorIndex(ResourceLocation id) {
        int i = blockColorIndexMapReverse.getInt(id);

        if (i == 0) {
            Random random = new Random(
                (long) id.getResourceDomain()
                    .hashCode() & 4294967295L
                    | ((long) id.getResourcePath()
                        .hashCode() & 4294967295L) << 32);
            i = id.hashCode() & 0xFFFFFF;

            while (i == 0 || blockColorIndexMap.containsKey(i)) {
                i = random.nextInt() & 0xFFFFFF;
            }

            blockColorIndexMap.put(i, id);
            blockColorIndexMapReverse.put(id, i);
            needsSave = true;
        }

        return i;
    }

    public int getBiomeColorIndex(@Nullable BiomeGenBase biome) {
        if (biome == null || biome.biomeID < 0 || biome.biomeID > 0b111_11111110) {
            return 0;
        }

        int i = biome.biomeID + 1;
        if (!biomeColorIndexMap.containsKey(i)) {
            biomeColorIndexMap.put(i, biome.biomeName == null ? String.valueOf(biome.biomeID) : biome.biomeName);
            needsSave = true;
        }
        return i;
    }

    /// The block and metadata behind a palette index (upstream: `getBlock`, a block).
    public ResourceLocation getBlockKey(int id) {
        return blockColorIndexMap.get(id & 0xFFFFFF);
    }

    public Block getBlock(int id) {
        return BlockKeys.block(getBlockKey(id));
    }

    public BlockColor getBlockColor(int id) {
        try {
            return blockIdToColCache
                .computeIfAbsent(id & 0xFFFFFF, i -> ColorMapLoader.getBlockColor(blockColorIndexMap.get(i)));
        } catch (Exception ex) {
            FTBChunks.LOGGER
                .error("Exception thrown while trying to get block color for id {}: {}", id, ex.getMessage());
            return BlockColors.ERROR;
        }
    }

    /// The biome behind a colour index, or null (upstream: `getBiomeKey`).
    @Nullable
    public BiomeGenBase getBiome(int id) {
        int i = (id & 0b111_11111111) - 1;
        BiomeGenBase[] biomes = BiomeGenBase.getBiomeGenArray();
        return i >= 0 && i < biomes.length ? biomes[i] : null;
    }

    public void releaseStaleRegionData(long releaseIntervalMillis) {
        long now = System.currentTimeMillis();
        dimensions.values()
            .forEach(dim -> dim.releaseStaleRegionData(now, releaseIntervalMillis));
    }

    public long estimateMemoryUsage() {
        long memory = 0L;

        for (MapDimension dim : dimensions.values()) {
            for (MapRegion region : dim.getLoadedRegions()) {
                if (region.isDataLoaded()) {
                    memory += MEMORY_PER_REGION;
                }
                if (region.regionTexture()
                    .isOpen()) {
                    memory += MEMORY_PER_REGION_TEXTURE;
                }
            }
        }

        return memory;
    }

    public void scheduleRegionPurge(MapDimension toPurge) {
        pendingRegionPurge = toPurge;
    }

    public void checkForRegionPurge() {
        if (pendingRegionPurge != null) {
            synchronized (lock) {
                int autoRelease = FTBChunksClientConfig.AUTORELEASE_ON_MAP_CLOSE.get();
                List<MapRegion> dataLoadedRegions = pendingRegionPurge.getLoadedRegions()
                    .stream()
                    .filter(MapRegion::isDataLoaded)
                    .toList();
                long nLoaded = dataLoadedRegions.size();
                autoRelease = Math.max(4, autoRelease); // not useful to release regions which will be reloaded pretty
                                                        // much immediately
                if (nLoaded > autoRelease) {
                    dataLoadedRegions.stream()
                        .sorted(Comparator.comparingLong(MapRegion::getLastDataAccess))
                        .limit(nLoaded - autoRelease)
                        .forEach(r -> r.release(false));
                }
                pendingRegionPurge = null;
            }
        }
    }

    public void addPendingUpdateEvent(Team team, ChunkDimPos dim, MapChunk.DateInfo dateInfo) {
        pendingUpdateEvents.addPending(team, dim, dateInfo);
    }

    public void firePendingUpdateEvents() {
        pendingUpdateEvents.fireEvents();
    }
}
