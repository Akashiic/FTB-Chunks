package dev.ftb.mods.ftbchunks.forge;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.ChunkCoordIntPair;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.ForgeChunkManager;
import net.minecraftforge.common.ForgeChunkManager.Ticket;

import com.google.common.collect.ImmutableList;

import dev.ftb.mods.ftbchunks.FTBChunks;
import dev.ftb.mods.ftbchunks.FTBChunksAPIImpl;

/// Force-loading with Forge 1.7.10 chunk tickets (upstream: a NeoForge `TicketController`).
///
/// A ticket holds at most `maximumChunksPerTicket` chunks (25 by default) and a mod may hold `maximumTicketCount`
/// tickets per world (200 by default), both set per mod in `config/forgeChunkLoading.cfg`; a team gets as many tickets
/// as its force-loaded chunks need, in each world. The team's id is stored in each ticket's data.
///
/// Tickets saved with the world are all released when it loads (the claims are the record of what is force-loaded,
/// as upstream's ticket validation makes sure), and `FTBChunks#onServerLevelLoad` then forces the claims' chunks again:
/// Forge restores tickets at the highest priority of `WorldEvent.Load`, the mod's listener runs after it.
public final class ForceLoading {

    private static final String TEAM_KEY = "team";

    private static Object modInstance;
    /// world -> team -> its tickets in that world
    private static final Map<World, Map<UUID, List<Ticket>>> TICKETS = new HashMap<>();

    private ForceLoading() {}

    public static void init(Object mod) {
        modInstance = mod;
        ForgeChunkManager.setForcedChunkLoadingCallback(mod, new ForgeChunkManager.OrderedLoadingCallback() {

            @Override
            public List<Ticket> ticketsLoaded(List<Ticket> tickets, World world, int maxTicketCount) {
                if (!tickets.isEmpty()) {
                    FTBChunks.LOGGER.debug(
                        "releasing {} saved chunk tickets in dimension {}; the claims force their chunks again",
                        tickets.size(),
                        world.provider.dimensionId);
                }
                return ImmutableList.of(); // every ticket not returned is released
            }

            @Override
            public void ticketsLoaded(List<Ticket> tickets, World world) {}
        });
        FTBChunksAPIImpl.INSTANCE.setForceLoadHandler(ForceLoading::handleForceLoading);
    }

    /// Forgets the tickets of an unloaded world (Forge releases them itself).
    public static synchronized void onWorldUnload(World world) {
        TICKETS.remove(world);
    }

    public static synchronized void clear() {
        TICKETS.clear();
    }

    private static synchronized void handleForceLoading(WorldServer level, UUID owner, int chunkX, int chunkZ,
        boolean add) {
        ChunkCoordIntPair pos = new ChunkCoordIntPair(chunkX, chunkZ);
        List<Ticket> tickets = TICKETS.computeIfAbsent(level, w -> new HashMap<>())
            .computeIfAbsent(owner, id -> new ArrayList<>());
        boolean res;

        if (add) {
            res = holdingTicket(tickets, pos) != null || force(level, owner, tickets, pos);
        } else {
            Ticket ticket = holdingTicket(tickets, pos);
            res = ticket != null;
            if (ticket != null) {
                ForgeChunkManager.unforceChunk(ticket, pos);
                if (ticket.getChunkList()
                    .isEmpty()) {
                    ForgeChunkManager.releaseTicket(ticket);
                    tickets.remove(ticket);
                }
            }
        }

        FTBChunks.LOGGER.debug(
            "force chunk (forge): dim={} owner={}, c=({},{}), load={}, success={}",
            level.provider.dimensionId,
            owner,
            chunkX,
            chunkZ,
            add,
            res);
    }

    private static Ticket holdingTicket(List<Ticket> tickets, ChunkCoordIntPair pos) {
        for (Ticket ticket : tickets) {
            if (ticket.getChunkList()
                .contains(pos)) {
                return ticket;
            }
        }
        return null;
    }

    private static boolean force(WorldServer level, UUID owner, List<Ticket> tickets, ChunkCoordIntPair pos) {
        Ticket ticket = null;
        for (Ticket t : tickets) {
            if (t.getChunkList()
                .size() < t.getChunkListDepth()) {
                ticket = t;
                break;
            }
        }
        if (ticket == null) {
            ticket = ForgeChunkManager.requestTicket(modInstance, level, ForgeChunkManager.Type.NORMAL);
            if (ticket == null) {
                FTBChunks.LOGGER.warn(
                    "no Forge chunk ticket left for FTB Chunks in dimension {} (raise maximumTicketCount for ftbchunks in config/forgeChunkLoading.cfg): chunk ({}, {}) of team {} is not force-loaded",
                    level.provider.dimensionId,
                    pos.chunkXPos,
                    pos.chunkZPos,
                    owner);
                return false;
            }
            NBTTagCompound data = ticket.getModData();
            data.setString(TEAM_KEY, owner.toString());
            tickets.add(ticket);
        }
        ForgeChunkManager.forceChunk(ticket, pos);
        return true;
    }
}
