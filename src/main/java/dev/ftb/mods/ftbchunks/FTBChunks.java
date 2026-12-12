package dev.ftb.mods.ftbchunks;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.stats.StatList;
import net.minecraft.util.DamageSource;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.fluids.FluidContainerRegistry;

import org.apache.commons.lang3.tuple.Pair;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jspecify.annotations.Nullable;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import dev.ftb.mods.ftbchunks.api.ClaimedChunk;
import dev.ftb.mods.ftbchunks.api.FTBChunksAPI;
import dev.ftb.mods.ftbchunks.api.FTBChunksProperties;
import dev.ftb.mods.ftbchunks.api.Protection;
import dev.ftb.mods.ftbchunks.client.ClientBouncer;
import dev.ftb.mods.ftbchunks.config.FTBChunksClientConfig;
import dev.ftb.mods.ftbchunks.config.FTBChunksWorldConfig;
import dev.ftb.mods.ftbchunks.data.ChunkSyncInfo;
import dev.ftb.mods.ftbchunks.data.ChunkTeamDataImpl;
import dev.ftb.mods.ftbchunks.data.ClaimExpirationManager;
import dev.ftb.mods.ftbchunks.data.ClaimedChunkImpl;
import dev.ftb.mods.ftbchunks.data.ClaimedChunkManagerImpl;
import dev.ftb.mods.ftbchunks.data.LongRangePlayerTracker;
import dev.ftb.mods.ftbchunks.data.PvPMode;
import dev.ftb.mods.ftbchunks.net.FTBChunksNet;
import dev.ftb.mods.ftbchunks.net.LoginDataPacket;
import dev.ftb.mods.ftbchunks.net.MapWorldPacket;
import dev.ftb.mods.ftbchunks.net.PlayerDeathPacket;
import dev.ftb.mods.ftbchunks.net.PlayerVisibilityPacket;
import dev.ftb.mods.ftbchunks.net.SendChunkPacket;
import dev.ftb.mods.ftbchunks.net.SendGeneralDataPacket;
import dev.ftb.mods.ftbchunks.net.SendManyChunksPacket;
import dev.ftb.mods.ftbchunks.util.FTBCUtils;
import dev.ftb.mods.ftbchunks.util.PlayerNotifier;
import dev.ftb.mods.ftblibrary.config.manager.ConfigManager;
import dev.ftb.mods.ftblibrary.integration.stages.StageHelper;
import dev.ftb.mods.ftblibrary.math.ChunkDimPos;
import dev.ftb.mods.ftblibrary.math.MathUtils;
import dev.ftb.mods.ftblibrary.math.XZ;
import dev.ftb.mods.ftblibrary.modern.ChatFormatting;
import dev.ftb.mods.ftblibrary.modern.commands.CommandSourceStack;
import dev.ftb.mods.ftblibrary.modern.core.BlockPos;
import dev.ftb.mods.ftblibrary.modern.core.GlobalPos;
import dev.ftb.mods.ftblibrary.modern.network.chat.Component;
import dev.ftb.mods.ftblibrary.modern.resources.ResourceKey;
import dev.ftb.mods.ftblibrary.modern.server.ServerCompat;
import dev.ftb.mods.ftblibrary.modern.util.Util;
import dev.ftb.mods.ftblibrary.modern.world.InteractionHand;
import dev.ftb.mods.ftblibrary.modern.world.InteractionResult;
import dev.ftb.mods.ftblibrary.modern.world.level.Level;
import dev.ftb.mods.ftblibrary.platform.Platform;
import dev.ftb.mods.ftblibrary.platform.network.Server2PlayNetworking;
import dev.ftb.mods.ftbteams.api.FTBTeamsAPI;
import dev.ftb.mods.ftbteams.api.TeamManager;
import dev.ftb.mods.ftbteams.api.event.CollectTeamPropertiesEvent;
import dev.ftb.mods.ftbteams.api.event.PlayerJoinedPartyTeamEvent;
import dev.ftb.mods.ftbteams.api.event.PlayerLeftPartyTeamEvent;
import dev.ftb.mods.ftbteams.api.event.PlayerTransferredOwnershipEvent;
import dev.ftb.mods.ftbteams.api.event.TeamAllyEvent;
import dev.ftb.mods.ftbteams.api.event.TeamCreatedEvent;
import dev.ftb.mods.ftbteams.api.event.TeamLoadedEvent;
import dev.ftb.mods.ftbteams.api.event.TeamManagerEvent;
import dev.ftb.mods.ftbteams.api.event.TeamPlayerLoggedInEvent;
import dev.ftb.mods.ftbteams.api.event.TeamPropertiesChangedEvent;
import dev.ftb.mods.ftbteams.api.event.TeamSavedEvent;

/// Upstream's platform-neutral mod logic. On Forge 1.7.10, `forge.FTBChunksForge` is the `@Mod` class and
/// `forge.ForgeEventListeners` calls these methods from Forge/FML events and mixins (as NeoForge's listeners do).
public class FTBChunks {

    public static final String MOD_ID = "ftbchunks";
    public static final Logger LOGGER = LogManager.getLogger("FTB Chunks");
    // Gson 2.2.4 (1.7.10): no Strictness; lenient reading is set on the readers that need it
    public static final Gson GSON = new GsonBuilder().disableHtmlEscaping()
        .create();

    public static final int TILES = 15;
    public static final int TILE_SIZE = 16;
    public static final int TILE_OFFSET = TILES / 2;
    public static final int MINIMAP_SIZE = TILE_SIZE * TILES;

    public static final XZ[] RELATIVE_SPIRAL_POSITIONS = new XZ[TILES * TILES];

    private record PlayerMapWorld(World world, MapWorldPacket packet) {}

    private final Map<UUID, PlayerMapWorld> playerWorlds = new HashMap<>();

    public FTBChunks() {
        FTBChunksAPI._init(FTBChunksAPIImpl.INSTANCE);

        FTBChunksNet.init();

        ConfigManager.getInstance()
            .registerServerConfig(
                FTBChunksWorldConfig.CONFIG,
                MOD_ID + ".config.server",
                true,
                FTBChunksWorldConfig::onConfigChanged);
        ConfigManager.getInstance()
            .registerClientConfig(
                FTBChunksClientConfig.CONFIG,
                MOD_ID + ".config.client",
                ClientBouncer::onConfigChanged);

        for (int i = 0; i < RELATIVE_SPIRAL_POSITIONS.length; i++) {
            RELATIVE_SPIRAL_POSITIONS[i] = MathUtils.getSpiralPoint(i + 1);
        }
    }

    private boolean preventInteraction(World level, @Nullable Entity actor, InteractionHand hand, BlockPos pos,
        Protection protection, @Nullable Entity targetEntity) {
        return ClaimedChunkManagerImpl.getInstance()
            .shouldPreventInteraction(level, actor, hand, pos, protection, targetEntity);
    }

    public InteractionResult playerAttackEntity(EntityPlayer player, InteractionHand interactionHand, Entity entity) {
        // note: intentionally does not prevent attacking living entities;
        // this is for preventing griefing of entities like paintings & item frames
        if (player instanceof EntityPlayerMP) {
            if (isNonLivingOrArmorStand(entity) && preventInteraction(
                entity.worldObj,
                player,
                interactionHand,
                BlockPos.of(entity),
                Protection.ATTACK_NONLIVING_ENTITY,
                entity)) {
                return InteractionResult.FAIL;
            }
        }

        return InteractionResult.PASS;
    }

    public static boolean isNonLivingOrArmorStand(Entity e) {
        // upstream: armor stands count as non-living; 1.7.10 has no armor stands
        return !(e instanceof EntityLivingBase);
    }

    public static boolean onLivingHurt(EntityLivingBase living, DamageSource damageSource, float ignoredDamage) {
        if (!living.worldObj.isRemote && living instanceof EntityPlayer target
            && damageSource.getEntity() instanceof EntityPlayer attacker
            && attacker != target) {
            PvPMode mode = FTBChunksWorldConfig.PVP_MODE.get();
            if (mode == PvPMode.ALWAYS) {
                return true;
            }
            if (isPvPProtectedChunk(mode, attacker) || isPvPProtectedChunk(mode, target)) {
                PlayerNotifier.notifyWithCooldown(
                    attacker,
                    Component.translatable("ftbchunks.message.no_pvp")
                        .withStyle(ChatFormatting.GOLD),
                    3000L);
                return false;
            }
        }
        return true;
    }

    private static boolean isPvPProtectedChunk(PvPMode mode, EntityPlayer player) {
        ClaimedChunk cc = ClaimedChunkManagerImpl.getInstance()
            .getChunk(new ChunkDimPos(player));
        return cc != null && (mode == PvPMode.NEVER || !cc.getTeamData()
            .allowPVP());
    }

    public void onServerLevelLoad(WorldServer level) {
        if (ClaimedChunkManagerImpl.exists()) {
            ClaimedChunkManagerImpl.getInstance()
                .initForceLoadedChunks(level);
        } else {
            FTBChunks.LOGGER.warn(
                "Level {} loaded before FTB Chunks manager was initialized! Unable to force-load chunks",
                Level.dimension(level)
                    .identifier());
        }
    }

    public void onTeamManagerEvent(TeamManagerEvent.Data event) {
        switch (event.action()) {
            case CREATED -> onTeamManagerCreated(event.manager());
            case DESTROYED -> onTeamManagerDestroyed();
        }
    }

    private void onTeamManagerCreated(TeamManager manager) {
        ClaimedChunkManagerImpl.init(manager);
    }

    private void onTeamManagerDestroyed() {
        playerWorlds.clear();
        ClaimVisibilityOverride.INSTANCE.clear();
        ClaimedChunkManagerImpl.shutdown();
    }

    public void onPlayerLogin(TeamPlayerLoggedInEvent.Data eventData) {
        EntityPlayerMP player = eventData.player();

        ClaimedChunkManagerImpl.getInstance()
            .clearForceLoadedCache();

        ChunkTeamDataImpl data = ClaimedChunkManagerImpl.getInstance()
            .getOrCreateData(player);
        if (data == null) {
            FTBChunks.LOGGER
                .error("couldn't get chunk team data for player {} on login?", player.getCommandSenderName());
            return;
        }
        data.updateLimits();

        String playerId = player.getUniqueID()
            .toString();
        FTBChunks.LOGGER.debug("handling player team login: player = {}, team = {}", playerId, data.getTeamId());

        UUID managerId = FTBTeamsAPI.api()
            .getManager()
            .getId();
        MapWorldPacket mapWorld = MapWorldPacket.of(managerId, player.worldObj);
        playerWorlds.put(player.getUniqueID(), new PlayerMapWorld(player.worldObj, mapWorld));
        Server2PlayNetworking.send(player, new LoginDataPacket(mapWorld));
        SendGeneralDataPacket.send(data, player);
        FTBChunks.LOGGER.debug("team data sent to {}", playerId);

        long now = System.currentTimeMillis();
        boolean hasAdminBypass = syncClaims(player, now, mapWorld);

        if (hasAdminBypass) {
            ServerCompat.sendSystemMessage(
                eventData.player(),
                Component.translatable("ftbchunks.admin_bypass_reminder")
                    .withStyle(ChatFormatting.YELLOW));
        }

        data.setLastLoginTime(now);

        data.setForceLoadMember(player.getUniqueID(), FTBChunksWorldConfig.canPlayerOfflineForceload(player));

        if (data.getTeam()
            .getOnlineMembers()
            .size() == 1 && !data.canDoOfflineForceLoading()) {
            // first player on the team to log in; force chunks if the team can't do offline chunk-loading
            data.updateChunkTickets(true);
        }

        PlayerVisibilityPacket.syncToLevel(player.worldObj);
        FTBChunks.LOGGER.debug("visible player list sent to {}", playerId);
    }

    private boolean syncClaims(EntityPlayerMP player, long now, MapWorldPacket mapWorld) {
        Map<Pair<ResourceKey<Level>, UUID>, List<ChunkSyncInfo>> chunksToSend = new HashMap<>();

        for (ClaimedChunkImpl chunk : ClaimedChunkManagerImpl.getInstance()
            .getAllClaimedChunks()) {
            if (mapWorld.worldId()
                .isPresent()
                && !mapWorld.dimension()
                    .equals(
                        chunk.getPos()
                            .dimension())) {
                continue;
            }
            chunksToSend.computeIfAbsent(
                Pair.of(
                    chunk.getPos()
                        .dimension(),
                    chunk.getTeamData()
                        .getTeamId()),
                s -> new ArrayList<>())
                .add(
                    ChunkSyncInfo.create(
                        now,
                        chunk.getPos()
                            .x(),
                        chunk.getPos()
                            .z(),
                        chunk));
        }

        boolean hasAdminBypass = FTBChunksAPI.api()
            .getManager()
            .getBypassProtection(player.getUniqueID());
        chunksToSend.forEach((dimensionAndId, chunkPackets) -> {
            FTBTeamsAPI.api()
                .getManager()
                .getTeamByID(dimensionAndId.getRight())
                .ifPresent(team -> {
                    ChunkTeamDataImpl teamData = ClaimedChunkManagerImpl.getInstance()
                        .getOrCreateData(team);
                    if (SendChunkPacket.hasVisibility(teamData, player)) {
                        SendManyChunksPacket packet = new SendManyChunksPacket(
                            dimensionAndId.getLeft(),
                            dimensionAndId.getRight(),
                            chunkPackets);
                        Server2PlayNetworking.send(player, packet);
                    }
                });
        });
        FTBChunks.LOGGER.debug("claimed chunk data sent to {}", player.getUniqueID());
        return hasAdminBypass;
    }

    public void syncMapWorld(EntityPlayerMP player) {
        PlayerMapWorld previous = playerWorlds.get(player.getUniqueID());
        if (previous == null) {
            return;
        }
        MapWorldPacket packet = MapWorldPacket.of(
            previous.packet()
                .serverId(),
            player.worldObj);
        playerWorlds.put(player.getUniqueID(), new PlayerMapWorld(player.worldObj, packet));
        Server2PlayNetworking.send(player, packet);
        // A scoped map has its own in-memory claim overlay.
        if (!packet.worldId()
            .equals(
                previous.packet()
                    .worldId())) {
            syncClaims(player, System.currentTimeMillis(), packet);
        }
    }

    public void onPlayerLogout(EntityPlayerMP player) {
        playerWorlds.remove(player.getUniqueID());
        ClaimVisibilityOverride.INSTANCE.remove(player);
        if (!FTBTeamsAPI.api()
            .isManagerLoaded()
            || !FTBChunksAPI.api()
                .isManagerLoaded()) {
            return;
        }

        ChunkTeamDataImpl data = ClaimedChunkManagerImpl.getInstance()
            .getOrCreateData(player);
        // shouldn't normally be null here, but external problems could force a player logout before they have a team
        // https://github.com/FTBTeam/FTB-Mods-Issues/issues/932
        if (data != null) {
            data.setForceLoadMember(player.getUniqueID(), FTBChunksWorldConfig.canPlayerOfflineForceload(player));
            ClaimedChunkManagerImpl.getInstance()
                .clearForceLoadedCache();
            LongRangePlayerTracker.INSTANCE.stopTracking(player);

            if (data.getTeam()
                .getOnlineMembers()
                .size() == 1 && !data.canDoOfflineForceLoading()) {
                // last player on the team to log out; unforce chunks if the team can't do offline chunk-loading
                data.updateChunkTickets(false);
            }
        } else {
            FTBChunks.LOGGER.warn(
                "on player disconnect: player '{}' has no team?",
                player.getGameProfile()
                    .getName());
        }
    }

    public void onTeamCreated(TeamCreatedEvent.Data event) {
        ClaimedChunkManagerImpl.getInstance()
            .getOrCreateData(event.team());
    }

    public void onTeamLoaded(TeamLoadedEvent.Data event) {
        ClaimedChunkManagerImpl.getInstance()
            .getOrCreateData(event.team());
    }

    public void onTeamSaved(TeamSavedEvent.Data event) {
        ClaimedChunkManagerImpl.getInstance()
            .getOrCreateData(event.team())
            .saveNow();
    }

    public InteractionResult blockLeftClick(EntityPlayer player, World level, InteractionHand hand, BlockPos pos,
        int face) {
        var prot = FTBChunksAPIImpl.INSTANCE.getProtectionImplementations()
            .blockBreakProtection();
        if (player instanceof EntityPlayerMP && preventInteraction(level, player, hand, pos, prot, null)) {
            return InteractionResult.FAIL;
        }

        return InteractionResult.PASS;
    }

    public InteractionResult blockRightClick(EntityPlayer player, InteractionHand hand, BlockPos pos, int face) {
        return blockRightClick(player, player.worldObj, hand, pos, face);
    }

    public InteractionResult blockRightClick(EntityPlayer player, World level, InteractionHand hand, BlockPos pos,
        int face) {
        if (player instanceof EntityPlayerMP sp) {
            ItemStack held = InteractionHand.itemInHand(sp, hand);
            boolean blockItem = held != null && held.getItem() instanceof ItemBlock;
            ClaimedChunkManagerImpl mgr = ClaimedChunkManagerImpl.getInstance();
            // not ideal since it also prevents right-clicking *any* blocks if holding a block item when block placement
            // is prevented
            // but necessary - https://github.com/FTBTeam/FTB-Mods-Issues/issues/1752
            var prot = FTBChunksAPIImpl.INSTANCE.getProtectionImplementations();
            if (mgr.shouldPreventInteraction(level, player, hand, pos, prot.blockInteractProtection(), null)
                || blockItem
                    && mgr.shouldPreventInteraction(level, player, hand, pos, prot.blockPlaceProtection(), null)) {
                FTBCUtils.forceHeldItemSync(sp, hand);
                return InteractionResult.FAIL;
            }
        }

        return InteractionResult.PASS;
    }

    public InteractionResult itemRightClick(EntityPlayer player, InteractionHand hand) {
        return itemRightClick(player, player.worldObj, hand);
    }

    public InteractionResult itemRightClick(EntityPlayer player, World level, InteractionHand hand) {
        if (player instanceof EntityPlayerMP sp && preventInteraction(
            level,
            player,
            hand,
            BlockPos.containing(player.posX, player.posY + player.getEyeHeight(), player.posZ),
            Protection.RIGHT_CLICK_ITEM,
            null)) {
            FTBCUtils.forceHeldItemSync(sp, hand);
            return InteractionResult.FAIL;
        }

        return InteractionResult.PASS;
    }

    public boolean interactEntity(EntityPlayer player, Entity entity, InteractionHand hand) {
        return !(player instanceof EntityPlayerMP) || !preventInteraction(
            entity.worldObj,
            player,
            hand,
            BlockPos.of(entity),
            Protection.INTERACT_ENTITY,
            entity);
    }

    public boolean blockBreak(World level, BlockPos pos, EntityPlayer player) {
        if (player instanceof EntityPlayerMP) {
            var prot = FTBChunksAPIImpl.INSTANCE.getProtectionImplementations()
                .blockBreakProtection();
            return !preventInteraction(level, player, InteractionHand.MAIN_HAND, pos, prot, null);
        }
        return true;
    }

    public boolean blockPlace(World level, BlockPos pos, @Nullable Entity entity, Protection protection) {
        if (entity instanceof EntityPlayerMP sp
            && preventInteraction(level, entity, InteractionHand.MAIN_HAND, pos, protection, null)) {
            FTBCUtils.forceHeldItemSync(sp, InteractionHand.MAIN_HAND);
            return false;
        }

        return true;
    }

    public InteractionResult fillBucket(EntityPlayer player, World level, ItemStack bucket,
        @Nullable MovingObjectPosition target) {
        if (player instanceof EntityPlayerMP && target != null
            && target.typeOfHit == MovingObjectPosition.MovingObjectType.BLOCK) {
            InteractionHand hand = InteractionHand.MAIN_HAND;
            BlockPos clicked = new BlockPos(target.blockX, target.blockY, target.blockZ);
            if (preventInteraction(level, player, hand, clicked, Protection.EDIT_FLUID, null)) {
                return InteractionResult.FAIL;
            }
            // Filled buckets place on the adjacent face, possibly across a claim boundary.
            if (FluidContainerRegistry.isFilledContainer(bucket)) {
                ForgeDirection side = ForgeDirection.getOrientation(target.sideHit);
                BlockPos destination = clicked.offset(side.offsetX, side.offsetY, side.offsetZ);
                if (preventInteraction(level, player, hand, destination, Protection.EDIT_FLUID, null)) {
                    return InteractionResult.FAIL;
                }
            }
        }

        return InteractionResult.PASS;
    }

    public boolean canFarmlandTrample(Entity entity, BlockPos pos) {
        return !(entity instanceof EntityPlayerMP) || !preventInteraction(
            entity.worldObj,
            entity,
            InteractionHand.MAIN_HAND,
            pos,
            Protection.EDIT_BLOCK,
            null);
    }

    /// Upstream checks the spawn reason (natural, spawner, structure...); 1.7.10's `CheckSpawn` event fires for natural
    /// and spawner spawns, the reasons upstream checks.
    public boolean checkSpawn(Entity entity, World level, double x, double y, double z) {
        if (!level.isRemote && !(entity instanceof EntityPlayer) && ClaimedChunkManagerImpl.exists()) {
            ClaimedChunkImpl chunk = ClaimedChunkManagerImpl.getInstance()
                .getChunk(new ChunkDimPos(level, BlockPos.containing(x, y, z)));
            if (chunk != null && !chunk.canEntitySpawn(entity.getClass())) {
                return false;
            }
        }

        return true;
    }

    /// Where each player last died: modern players remember it (`getLastDeathLocation`), 1.7.10 ones don't, so
    /// `onPlayerDeath` records it for `playerCloned`.
    private final Map<UUID, GlobalPos> lastDeathLocations = new HashMap<>();

    public void onPlayerDeath(EntityPlayerMP player) {
        lastDeathLocations.put(player.getUniqueID(), GlobalPos.of(player));
    }

    public void playerCloned(EntityPlayerMP oldPlayer, EntityPlayerMP newPlayer, boolean wonGame) {
        // this is better than checking for living death event, because player cloning isn't cancellable
        if (!wonGame) {
            GlobalPos loc = lastDeathLocations.remove(newPlayer.getUniqueID());
            if (loc != null) {
                int num = newPlayer.func_147099_x()
                    .writeStat(StatList.deathsStat); // getStatFile().readStat
                Server2PlayNetworking.send(newPlayer, new PlayerDeathPacket(loc, num));
            }
        }
    }

    public void playerChangedDimension(EntityPlayerMP serverPlayer, ResourceKey<Level> oldLevel,
        ResourceKey<Level> newLevel) {
        LongRangePlayerTracker.INSTANCE.stopTracking(serverPlayer);

        StageHelper.getInstance()
            .getProvider()
            .sync(serverPlayer);
    }

    public void addCommonTeamProperties(CollectTeamPropertiesEvent.Data event) {
        // see Neo & Fabric event handlers for platform-specific properties
        event.addProperty(FTBChunksProperties.ALLOW_EXPLOSIONS);
        event.addProperty(FTBChunksProperties.ALLOW_MOB_GRIEFING);
        event.addProperty(FTBChunksProperties.ALLOW_ALL_FAKE_PLAYERS);
        event.addProperty(FTBChunksProperties.ALLOW_NAMED_FAKE_PLAYERS);
        event.addProperty(FTBChunksProperties.ALLOW_FAKE_PLAYERS_BY_ID);
        event.addProperty(FTBChunksProperties.ALLOW_PVP);
        event.addProperty(FTBChunksProperties.ENTITY_INTERACT_MODE);
        event.addProperty(FTBChunksProperties.NONLIVING_ENTITY_ATTACK_MODE);
        event.addProperty(FTBChunksProperties.CLAIM_VISIBILITY);
        event.addProperty(FTBChunksProperties.LOCATION_MODE);
        event.addProperty(FTBChunksProperties.BYPASS_PROTECTION);
    }

    public void onPlayerJoinedParty(PlayerJoinedPartyTeamEvent.Data event) {
        ChunkTeamDataImpl playerData = ClaimedChunkManagerImpl.getInstance()
            .getOrCreateData(event.previousTeam());
        ChunkTeamDataImpl partyData = ClaimedChunkManagerImpl.getInstance()
            .getOrCreateData(event.team());

        partyData.addMemberData(event.player(), playerData);
        partyData.updateLimits();

        // keep a note of the claims the player had - if/when they leave the party, they get those claims back
        // prevents malicious party stealing a player's claims by inviting and then kicking the player
        transferClaims(playerData, partyData, playerData.getClaimedChunks());

        partyData.setForceLoadMember(
            event.player()
                .getUniqueID(),
            FTBChunksWorldConfig.canPlayerOfflineForceload(event.player()));

        PlayerVisibilityPacket.syncToLevel(event.player().worldObj);
        partyData.syncChunksToPlayer(event.player());
    }

    public void onPlayerLeftParty(PlayerLeftPartyTeamEvent.Data event) {
        ChunkTeamDataImpl partyData = ClaimedChunkManagerImpl.getInstance()
            .getOrCreateData(event.team());

        FTBTeamsAPI.api()
            .getManager()
            .getPlayerTeamForPlayerID(event.playerId())
            .ifPresent(personalTeam -> {
                ChunkTeamDataImpl playerData = ClaimedChunkManagerImpl.getInstance()
                    .getOrCreateData(personalTeam);
                if (event.teamDeleted()) {
                    // last player leaving the party; transfer any remaining claims the party had back to that player,
                    // if possible
                    transferClaims(partyData, playerData, partyData.getClaimedChunks());
                    // and purge party team data from manager & disk
                    ClaimedChunkManagerImpl.getInstance()
                        .deleteTeam(event.team());
                } else {
                    // return the departing player's original claims to them, if possible
                    transferClaims(partyData, playerData, partyData.getOriginalClaims(event.playerId()));
                }

                partyData.deleteMemberData(event.playerId());
                partyData.updateLimits();

                if (event.player() != null) {
                    PlayerVisibilityPacket.syncToLevel(event.player().worldObj);
                    SendGeneralDataPacket.send(playerData, event.player());
                }
            });
    }

    private void transferClaims(ChunkTeamDataImpl transferFrom, ChunkTeamDataImpl transferTo,
        Collection<ClaimedChunkImpl> chunksToTransfer) {
        CommandSourceStack sourceStack = CommandSourceStack.of(
            ClaimedChunkManagerImpl.getInstance()
                .getMinecraftServer());

        String fromName = transferFrom.getTeam()
            .getShortName();
        String toName = transferTo.getTeam()
            .getShortName();

        transferFrom.clearClaimCaches();
        transferTo.clearClaimCaches();

        int nChunks = transferTo.getClaimedChunks()
            .size();

        Map<ResourceKey<Level>, List<ChunkSyncInfo>> chunksToSend = new HashMap<>();
        Map<ResourceKey<Level>, List<ChunkSyncInfo>> chunksToUnclaim = new HashMap<>();
        int transferred = 0;
        int unclaimed = 0;
        long now = System.currentTimeMillis();
        int total = transferTo.getClaimedChunks()
            .size();

        FTBChunks.LOGGER
            .info("attempting to transfer {} chunks from {} to {}", chunksToTransfer.size(), fromName, toName);

        for (ClaimedChunkImpl chunk : chunksToTransfer) {
            ChunkDimPos cdp = chunk.getPos();
            if (total >= transferTo.getMaxClaimChunks()) {
                chunk.unclaim(sourceStack, false);
                chunksToUnclaim.computeIfAbsent(cdp.dimension(), _ -> new ArrayList<>())
                    .add(ChunkSyncInfo.create(now, cdp.x(), cdp.z(), null));
                unclaimed++;
            } else {
                chunk.setTeamData(transferTo);
                chunksToSend.computeIfAbsent(cdp.dimension(), _ -> new ArrayList<>())
                    .add(ChunkSyncInfo.create(now, cdp.x(), cdp.z(), chunk));
                transferred++;
            }

            if (chunk.isForceLoaded()) {
                // also transfer any force-load tickets for the old team's ID, since it's no longer valid
                WorldServer level = Level.get(
                    ClaimedChunkManagerImpl.getInstance()
                        .getMinecraftServer(),
                    cdp.dimension());
                if (level != null) {
                    var handler = FTBChunksAPIImpl.INSTANCE.getForceLoadHandler();
                    handler.updateForceLoadingForChunk(level, transferFrom.getTeamId(), cdp.x(), cdp.z(), false);
                    if (chunk.isActuallyForceLoaded()) {
                        handler.updateForceLoadingForChunk(level, transferTo.getTeamId(), cdp.x(), cdp.z(), true);
                    }
                }
            }

            total++;
        }

        transferFrom.updateLimits();
        transferTo.updateLimits();

        if (transferred > 0 || unclaimed > 0) {
            chunksToSend.forEach((dimension, chunkPackets) -> {
                if (!chunkPackets.isEmpty()) {
                    new SendManyChunksPacket(dimension, transferTo.getTeamId(), chunkPackets)
                        .sendToAll(sourceStack.getServer(), transferTo);
                }
            });

            chunksToUnclaim.forEach((dimension, chunkPackets) -> {
                if (!chunkPackets.isEmpty()) {
                    Server2PlayNetworking.sendToAllPlayers(
                        sourceStack.getServer(),
                        new SendManyChunksPacket(dimension, Util.NIL_UUID, chunkPackets));
                }
            });
        }

        FTBChunks.LOGGER.info(
            "Transferred {} chunks from {} ({}) to {} ({})",
            transferred,
            transferFrom,
            fromName,
            transferTo,
            toName);
        FTBChunks.LOGGER.info("Unclaimed {} chunks for {} ({}) due to claim limits", unclaimed, transferFrom, fromName);
        FTBChunks.LOGGER.info("Team {} had {} claimed chunks, now has {}", toName, nChunks, nChunks + transferred);
    }

    public void onTeamOwnershipTransferred(PlayerTransferredOwnershipEvent.Data event) {
        ChunkTeamDataImpl data = ClaimedChunkManagerImpl.getInstance()
            .getOrCreateData(event.team());
        data.updateLimits();
    }

    public void onTeamPropertiesChanged(TeamPropertiesChangedEvent.Data event) {
        if (!event.isClient()) {
            MinecraftServer server = ClaimedChunkManagerImpl.getInstance()
                .getMinecraftServer();

            if (event.hasPropertyChanged(FTBChunksProperties.LOCATION_MODE)) {
                // team is showing or hiding player locations; sync visible player UUIDs to all players
                PlayerVisibilityPacket.syncToAll();
            }

            if (event.hasPropertyChanged(FTBChunksProperties.CLAIM_VISIBILITY)) {
                // team is showing or hiding claims; sync all their claims to all players
                ChunkTeamDataImpl teamData = ClaimedChunkManagerImpl.getInstance()
                    .getOrCreateData(event.team());
                teamData.syncChunksToAll(server);
            }
        }
    }

    public void onPlayerAllianceChange(TeamAllyEvent.Data event) {
        // player(s) have become allied or unallied with a team; sync team's chunks to them (either to show or hide
        // claims)
        ChunkTeamDataImpl teamData = ClaimedChunkManagerImpl.getInstance()
            .getOrCreateData(event.team());
        List<EntityPlayerMP> players = new ArrayList<>();
        event.players()
            .forEach(profile -> {
                EntityPlayerMP p = ServerCompat.player(
                    ClaimedChunkManagerImpl.getInstance()
                        .getMinecraftServer(),
                    profile.getId());
                if (p != null) {
                    teamData.syncChunksToPlayer(p);
                    players.add(p);
                }
            });

        // also sync player head visibility; that might have changed too
        PlayerVisibilityPacket.syncToPlayers(players);
    }

    public void serverTickPost(MinecraftServer minecraftServer) {
        // Bukkit teleports between overworlds need not fire Forge's dimension event.
        for (EntityPlayerMP player : ServerCompat.players(minecraftServer)) {
            PlayerMapWorld previous = playerWorlds.get(player.getUniqueID());
            if (previous != null && previous.world() != player.worldObj) {
                syncMapWorld(player);
            }
        }
        ClaimExpirationManager.INSTANCE.tick(minecraftServer);
        LongRangePlayerTracker.INSTANCE.tick(minecraftServer);
    }

    public static boolean isDevMode() {
        return Platform.get()
            .isDev() || FTBChunksWorldConfig.DEV_COMMANDS.get();
    }

}
