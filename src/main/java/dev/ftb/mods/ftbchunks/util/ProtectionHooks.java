package dev.ftb.mods.ftbchunks.util;

import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.DamageSource;

import dev.ftb.mods.ftbchunks.FTBChunks;
import dev.ftb.mods.ftbchunks.api.FTBChunksProperties;
import dev.ftb.mods.ftbchunks.api.FTBChunksTags;
import dev.ftb.mods.ftbchunks.api.Protection;
import dev.ftb.mods.ftbchunks.config.FTBChunksWorldConfig;
import dev.ftb.mods.ftbchunks.data.ClaimedChunkImpl;
import dev.ftb.mods.ftbchunks.data.ClaimedChunkManagerImpl;
import dev.ftb.mods.ftblibrary.math.ChunkDimPos;
import dev.ftb.mods.ftblibrary.modern.core.BlockPos;
import dev.ftb.mods.ftblibrary.modern.world.InteractionHand;

/// What the protection mixins ask (1.7.10 has no Forge event for these; upstream has NeoForge events or its own
/// mixins).
public final class ProtectionHooks {

    private ProtectionHooks() {}

    private static boolean managerReady() {
        return ClaimedChunkManagerImpl.exists();
    }

    /// Mob griefing (`mobGriefing` game rule checks of endermen, silverfish, withers...): false if the mob is in the
    /// mob griefing blacklist and stands in a claim whose team does not allow mob griefing. Upstream: NeoForge's
    /// `EntityMobGriefingEvent`.
    public static boolean allowMobGriefing(Entity mob, boolean gameRule) {
        if (!gameRule || mob == null
            || mob.worldObj.isRemote
            || !managerReady()
            || !FTBChunksTags.Entities.ENTITY_MOB_GRIEFING_BLACKLIST_TAG.contains(mob)) {
            return gameRule;
        }
        ClaimedChunkImpl cc = ClaimedChunkManagerImpl.getInstance()
            .getChunk(new ChunkDimPos(mob));
        return cc == null || cc.allowMobGriefing();
    }

    /// Farmland trampled by a player: true if it should stay farmland.
    public static boolean preventFarmlandTrample(Entity entity, int x, int y, int z) {
        return entity instanceof EntityPlayerMP && managerReady()
            && ClaimedChunkManagerImpl.getInstance()
                .shouldPreventInteraction(
                    entity,
                    InteractionHand.MAIN_HAND,
                    new BlockPos(x, y, z),
                    Protection.EDIT_BLOCK,
                    null);
    }

    /// Damage to a non-living entity (paintings, item frames, minecarts, boats): true if it should be ignored.
    /// Upstream's `EntityMixin`: explosions in claims that don't allow them, and players without "non-living entity
    /// attack" permission (projectiles included, as the damage source's entity is the shooter).
    public static boolean preventNonLivingDamage(Entity entity, DamageSource source) {
        if (entity.worldObj.isRemote || !managerReady()
            || FTBChunksWorldConfig.DISABLE_PROTECTION.get()
            || !FTBChunks.isNonLivingOrArmorStand(entity)) {
            return false;
        }
        ClaimedChunkManagerImpl manager = ClaimedChunkManagerImpl.getInstance();
        ClaimedChunkImpl cc = manager.getChunk(new ChunkDimPos(entity));
        if (cc == null) {
            return false;
        }
        if (source.isExplosion() && !cc.getTeamData()
            .canExplosionsDamageTerrain()) {
            return true;
        }
        return source.getEntity() instanceof EntityPlayerMP serverPlayer
            && !manager.getBypassProtection(serverPlayer.getUniqueID())
            && !cc.getTeamData()
                .canPlayerUse(serverPlayer, FTBChunksProperties.NONLIVING_ENTITY_ATTACK_MODE);
    }
}
