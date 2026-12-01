package dev.ftb.mods.ftbchunks.util.platform;

import java.util.UUID;

import net.minecraft.world.WorldServer;

@FunctionalInterface
public interface ForceLoadHandler {

    void updateForceLoadingForChunk(WorldServer level, UUID owner, int chunkX, int chunkZ, boolean add);
}
