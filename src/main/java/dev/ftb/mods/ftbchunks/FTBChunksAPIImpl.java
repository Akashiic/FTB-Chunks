package dev.ftb.mods.ftbchunks;

import java.util.Objects;
import java.util.Optional;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.world.World;

import org.jetbrains.annotations.UnknownNullability;
import org.jspecify.annotations.Nullable;

import dev.ftb.mods.ftbchunks.api.ClaimResult;
import dev.ftb.mods.ftbchunks.api.FTBChunksAPI;
import dev.ftb.mods.ftbchunks.client.ClientChunkQueries;
import dev.ftb.mods.ftbchunks.data.ClaimedChunkManagerImpl;
import dev.ftb.mods.ftbchunks.util.platform.ForceLoadHandler;
import dev.ftb.mods.ftbchunks.util.platform.PlatformProtections;
import dev.ftb.mods.ftblibrary.math.ChunkDimPos;
import dev.ftb.mods.ftblibrary.modern.commands.CommandSourceStack;
import dev.ftb.mods.ftblibrary.modern.resources.ResourceKey;
import dev.ftb.mods.ftblibrary.modern.world.level.ChunkPos;
import dev.ftb.mods.ftblibrary.modern.world.level.Level;
import dev.ftb.mods.ftbteams.api.Team;

public enum FTBChunksAPIImpl implements FTBChunksAPI.API {

    INSTANCE;

    private ForceLoadHandler forceLoadHandler = (_, _, _, _, _) -> FTBChunks.LOGGER
        .warn("no force loaded handler has been set!");
    @Nullable
    private PlatformProtections platformProtections;

    @Override
    public ClaimedChunkManagerImpl getManager() {
        return Objects.requireNonNull(ClaimedChunkManagerImpl.getInstance());
    }

    @Override
    public boolean isManagerLoaded() {
        return ClaimedChunkManagerImpl.exists();
    }

    @Override
    public ClaimResult claimAsPlayer(EntityPlayerMP player, ResourceKey<Level> dimension, ChunkPos pos,
        boolean checkOnly) {
        return getManager().getOrCreateData(player)
            .claim(CommandSourceStack.of(player), new ChunkDimPos(dimension, pos), checkOnly);
    }

    @Override
    public boolean isChunkForceLoaded(ChunkDimPos chunkPos) {
        return isManagerLoaded() && getManager().isChunkForceLoaded(chunkPos);
    }

    @Override
    public boolean isForceLoadingRequested(World level, ChunkPos pos) {
        if (level.isRemote) {
            return ClientChunkQueries.isForceLoadingRequested(level, pos);
        } else {
            return isManagerLoaded() && getManager().isChunkForceLoaded(new ChunkDimPos(Level.dimension(level), pos));
        }
    }

    @Override
    public Optional<Team> getOwningTeam(World level, @UnknownNullability ChunkPos pos) {
        if (level.isRemote) {
            return ClientChunkQueries.getOwningTeam(level, pos);
        } else {
            var cc = FTBChunksAPI.api()
                .getManager()
                .getChunk(new ChunkDimPos(Level.dimension(level), pos));
            return cc == null ? Optional.empty()
                : Optional.of(
                    cc.getTeamData()
                        .getTeam());
        }
    }

    public void setForceLoadHandler(ForceLoadHandler handler) {
        this.forceLoadHandler = handler;
    }

    public ForceLoadHandler getForceLoadHandler() {
        return forceLoadHandler;
    }

    public PlatformProtections getProtectionImplementations() {
        return Objects.requireNonNull(platformProtections);
    }

    public void setPlatformProtections(PlatformProtections platformProtections) {
        this.platformProtections = platformProtections;
    }
}
