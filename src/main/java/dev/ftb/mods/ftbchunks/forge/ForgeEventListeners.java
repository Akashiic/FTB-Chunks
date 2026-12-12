package dev.ftb.mods.ftbchunks.forge;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.world.ChunkPosition;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.util.BlockSnapshot;
import net.minecraftforge.event.entity.EntityEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingSpawnEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.player.EntityInteractEvent;
import net.minecraftforge.event.entity.player.FillBucketEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.world.BlockEvent;
import net.minecraftforge.event.world.ExplosionEvent;
import net.minecraftforge.event.world.WorldEvent;

import cpw.mods.fml.common.eventhandler.Event;
import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.PlayerEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import dev.ftb.mods.ftbchunks.FTBChunks;
import dev.ftb.mods.ftbchunks.api.FTBChunksAPI;
import dev.ftb.mods.ftbchunks.api.FTBChunksProperties;
import dev.ftb.mods.ftbchunks.api.Protection;
import dev.ftb.mods.ftbchunks.data.ChunkTeamDataImpl;
import dev.ftb.mods.ftbchunks.data.ClaimedChunkImpl;
import dev.ftb.mods.ftbchunks.data.ClaimedChunkManagerImpl;
import dev.ftb.mods.ftblibrary.math.ChunkDimPos;
import dev.ftb.mods.ftblibrary.modern.core.BlockPos;
import dev.ftb.mods.ftblibrary.modern.server.ServerCompat;
import dev.ftb.mods.ftblibrary.modern.world.InteractionHand;
import dev.ftb.mods.ftblibrary.modern.world.InteractionResult;
import dev.ftb.mods.ftblibrary.modern.world.level.ChunkPos;
import dev.ftb.mods.ftblibrary.modern.world.level.Level;
import dev.ftb.mods.ftblibrary.platform.Platform;
import dev.ftb.mods.ftbteams.api.FTBTeamsAPI;
import dev.ftb.mods.ftbteams.api.forge.FTBTeamsEvent;

/// Upstream's `NeoEventListeners`, on Forge 1.7.10 and FML events. Protection events are heard at the highest
/// priority, so that a cancelled action never reaches other mods. What 1.7.10 has no event for is done by mixins
/// (`core.mixin`): farmland trampling, fire and fluid spread, pistons, mob griefing, damage to non-living entities and
/// nether portals.
public class ForgeEventListeners {

    private final FTBChunks mod;

    public ForgeEventListeners(FTBChunks mod) {
        this.mod = mod;
    }

    // ---- FTB Teams events ------------------------------------------------------------------------------------------

    @SubscribeEvent
    public void onTeamPlayerLoggedIn(FTBTeamsEvent.TeamPlayerLoggedIn event) {
        mod.onPlayerLogin(event.getEventData());
    }

    @SubscribeEvent
    public void onTeamManager(FTBTeamsEvent.TeamManager event) {
        mod.onTeamManagerEvent(event.getEventData());
    }

    @SubscribeEvent
    public void onTeamCreated(FTBTeamsEvent.TeamCreated event) {
        mod.onTeamCreated(event.getEventData());
    }

    @SubscribeEvent
    public void onTeamLoaded(FTBTeamsEvent.TeamLoaded event) {
        mod.onTeamLoaded(event.getEventData());
    }

    @SubscribeEvent
    public void onTeamSaved(FTBTeamsEvent.TeamSaved event) {
        mod.onTeamSaved(event.getEventData());
    }

    @SubscribeEvent
    public void onPlayerJoinedParty(FTBTeamsEvent.PlayerJoinedPartyTeam event) {
        mod.onPlayerJoinedParty(event.getEventData());
    }

    @SubscribeEvent
    public void onPlayerLeftParty(FTBTeamsEvent.PlayerLeftPartyTeam event) {
        mod.onPlayerLeftParty(event.getEventData());
    }

    @SubscribeEvent
    public void onOwnershipTransferred(FTBTeamsEvent.PlayerTransferredOwnership event) {
        mod.onTeamOwnershipTransferred(event.getEventData());
    }

    @SubscribeEvent
    public void onTeamPropertiesChanged(FTBTeamsEvent.TeamPropertiesChanged event) {
        mod.onTeamPropertiesChanged(event.getEventData());
    }

    @SubscribeEvent
    public void onTeamAlly(FTBTeamsEvent.TeamAlly event) {
        mod.onPlayerAllianceChange(event.getEventData());
    }

    @SubscribeEvent
    public void collectTeamProperties(FTBTeamsEvent.CollectTeamProperties event) {
        // common properties
        mod.addCommonTeamProperties(event.getEventData());

        // Forge has separate block break/place and interact events, as NeoForge: its two properties
        event.getEventData()
            .addProperty(FTBChunksProperties.BLOCK_EDIT_MODE);
        event.getEventData()
            .addProperty(FTBChunksProperties.BLOCK_INTERACT_MODE);
    }

    // ---- protection ------------------------------------------------------------------------------------------------

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void playerInteract(PlayerInteractEvent event) {
        if (event.world.isRemote) {
            return;
        }
        BlockPos pos = new BlockPos(event.x, event.y, event.z);
        InteractionResult result = switch (event.action) {
            case LEFT_CLICK_BLOCK -> mod
                .blockLeftClick(event.entityPlayer, event.world, InteractionHand.MAIN_HAND, pos, event.face);
            case RIGHT_CLICK_BLOCK -> mod
                .blockRightClick(event.entityPlayer, event.world, InteractionHand.MAIN_HAND, pos, event.face);
            case RIGHT_CLICK_AIR -> mod.itemRightClick(event.entityPlayer, event.world, InteractionHand.MAIN_HAND);
        };
        if (result == InteractionResult.FAIL) {
            event.setCanceled(true); // denies both the block and the item use
        }
    }

    /// Filling and emptying buckets (upstream leaves this as a TODO on NeoForge). In 1.7.10 a bucket changes the world
    /// outside of the block place event, so it is checked here: "edit fluid" protection.
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void fillBucket(FillBucketEvent event) {
        if (!event.world.isRemote
            && mod.fillBucket(event.entityPlayer, event.world, event.current, event.target) == InteractionResult.FAIL) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void interactEntity(EntityInteractEvent event) {
        if (!event.entityPlayer.worldObj.isRemote
            && !mod.interactEntity(event.entityPlayer, event.target, InteractionHand.MAIN_HAND)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void blockBreak(BlockEvent.BreakEvent event) {
        if (!event.world.isRemote
            && !mod.blockBreak(event.world, new BlockPos(event.x, event.y, event.z), event.getPlayer())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void blockPlace(BlockEvent.PlaceEvent event) {
        if (event.world.isRemote) {
            return;
        }
        if (event instanceof BlockEvent.MultiPlaceEvent multi) {
            // beds, doors...: every block placed must be allowed
            for (BlockSnapshot snapshot : multi.getReplacedBlockSnapshots()) {
                if (!mod.blockPlace(
                    event.world,
                    new BlockPos(snapshot.x, snapshot.y, snapshot.z),
                    event.player,
                    Protection.EDIT_BLOCK)) {
                    event.setCanceled(true);
                    return;
                }
            }
        } else if (!mod
            .blockPlace(event.world, new BlockPos(event.x, event.y, event.z), event.player, Protection.EDIT_BLOCK)) {
                event.setCanceled(true);
            }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void playerAttackEntity(AttackEntityEvent event) {
        if (!event.entityPlayer.worldObj.isRemote
            && mod.playerAttackEntity(event.entityPlayer, InteractionHand.MAIN_HAND, event.target)
                == InteractionResult.FAIL) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onLivingAttack(LivingAttackEvent event) {
        if (!FTBChunks.onLivingHurt(event.entityLiving, event.source, event.ammount)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public void checkSpawn(LivingSpawnEvent.CheckSpawn event) {
        if (!mod.checkSpawn(event.entityLiving, event.world, event.x, event.y, event.z)) {
            event.setResult(Event.Result.DENY);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void explosionDetonate(ExplosionEvent.Detonate event) {
        if (event.world.isRemote || !ClaimedChunkManagerImpl.exists()) {
            return;
        }
        var dimension = Level.dimension(event.world);
        ClaimedChunkManagerImpl manager = ClaimedChunkManagerImpl.getInstance();

        List<ChunkPosition> posList = event.getAffectedBlocks();
        Map<ChunkPos, Boolean> allowed = new HashMap<>();
        List<ChunkPosition> newPosList = new ArrayList<>(posList.size());
        for (ChunkPosition p : posList) {
            ChunkPos chunkPos = new ChunkPos(p.chunkPosX >> 4, p.chunkPosZ >> 4);
            boolean ok = allowed.computeIfAbsent(chunkPos, cp -> {
                ClaimedChunkImpl cc = manager.getChunk(new ChunkDimPos(dimension, cp));
                return cc == null || cc.allowExplosions();
            });
            if (ok) {
                newPosList.add(p);
            }
        }
        if (newPosList.size() != posList.size()) {
            posList.clear();
            posList.addAll(newPosList);
        }

        List<Entity> entityList = event.getAffectedEntities();
        List<Entity> newEntityList = new ArrayList<>(entityList.size());
        for (Entity e : entityList) {
            ClaimedChunkImpl cc = manager.getChunk(new ChunkDimPos(e));
            // in protected chunks, don't allow non-living entities to be damaged
            if (cc == null || cc.allowExplosions() || !FTBChunks.isNonLivingOrArmorStand(e)) {
                newEntityList.add(e);
            }
        }
        if (newEntityList.size() != entityList.size()) {
            entityList.clear();
            entityList.addAll(newEntityList);
        }
    }

    // ---- players and worlds ----------------------------------------------------------------------------------------

    @SubscribeEvent
    public void enteringChunk(EntityEvent.EnteringChunk event) {
        if (event.entity instanceof EntityPlayerMP sp && !Platform.get()
            .misc()
            .isFakePlayer(sp)
            && !sp.worldObj.isRemote
            && FTBTeamsAPI.api()
                .isManagerLoaded()
            && FTBChunksAPI.api()
                .isManagerLoaded()) {
            FTBTeamsAPI.api()
                .getManager()
                .getTeamForPlayerID(sp.getUniqueID())
                .ifPresent(team -> {
                    ChunkTeamDataImpl data = ClaimedChunkManagerImpl.getInstance()
                        .getOrCreateData(team);
                    data.checkForChunkChange(sp, event.newChunkX, event.newChunkZ);
                });
        }
    }

    @SubscribeEvent
    public void onPlayerLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.player instanceof EntityPlayerMP sp && !Platform.get()
            .misc()
            .isFakePlayer(sp)) {
            mod.onPlayerLogout(sp);
        }
    }

    @SubscribeEvent
    public void onPlayerDeath(LivingDeathEvent event) {
        if (event.entityLiving instanceof EntityPlayerMP sp && !Platform.get()
            .misc()
            .isFakePlayer(sp)) {
            mod.onPlayerDeath(sp);
        }
    }

    @SubscribeEvent
    public void playerCloned(net.minecraftforge.event.entity.player.PlayerEvent.Clone event) {
        if (event.original instanceof EntityPlayerMP prev && event.entityPlayer instanceof EntityPlayerMP current
            && !Platform.get()
                .misc()
                .isFakePlayer(prev)) {
            mod.playerCloned(prev, current, !event.wasDeath);
        }
    }

    @SubscribeEvent
    public void playerRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.player instanceof EntityPlayerMP sp && !Platform.get()
            .misc()
            .isFakePlayer(sp)) {
            mod.syncMapWorld(sp);
        }
    }

    @SubscribeEvent
    public void playerChangeDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.player instanceof EntityPlayerMP sp && !Platform.get()
            .misc()
            .isFakePlayer(sp)) {
            mod.playerChangedDimension(sp, Level.key(event.fromDim), Level.key(event.toDim));
        }
    }

    @SubscribeEvent
    public void onLevelLoad(WorldEvent.Load event) {
        if (event.world instanceof WorldServer serverLevel) {
            mod.onServerLevelLoad(serverLevel);
        }
    }

    @SubscribeEvent
    public void onLevelUnload(WorldEvent.Unload event) {
        if (!event.world.isRemote) {
            ForceLoading.onWorldUnload(event.world);
        }
    }

    @SubscribeEvent
    public void serverTick(TickEvent.ServerTickEvent event) {
        if (event.phase == TickEvent.Phase.END && ServerCompat.server() != null) {
            mod.serverTickPost(ServerCompat.server());
        }
    }
}
