package dev.ftb.mods.ftbchunks.util.platform;

import net.minecraft.world.WorldServer;

import java.util.UUID;

@FunctionalInterface
public interface ForceLoadHandler {
    void updateForceLoadingForChunk(WorldServer level, UUID owner, int chunkX, int chunkZ, boolean add);
}
