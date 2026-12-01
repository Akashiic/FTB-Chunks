package dev.ftb.mods.ftbchunks.util;

import net.minecraft.block.material.Material;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.world.WorldServer;

import org.jspecify.annotations.Nullable;

import dev.ftb.mods.ftbchunks.api.FTBChunksAPI;
import dev.ftb.mods.ftbchunks.api.FTBChunksProperties;
import dev.ftb.mods.ftbchunks.config.FTBChunksWorldConfig;
import dev.ftb.mods.ftblibrary.math.ChunkDimPos;
import dev.ftb.mods.ftblibrary.modern.ChatFormatting;
import dev.ftb.mods.ftblibrary.modern.core.BlockPos;
import dev.ftb.mods.ftblibrary.modern.network.chat.Component;
import dev.ftb.mods.ftblibrary.modern.server.ServerCompat;
import dev.ftb.mods.ftblibrary.util.NameMap;

/// Nether portals created in claims of other teams. Upstream wraps `PortalForcer#createPortal`; on 1.7.10 the
/// `TeleporterMixin` asks this before `Teleporter#makePortal` builds a portal at the entity's position.
public class ClaimRespectingNetherPortals {

    public static ClaimResult tryCreatePortal(Entity entity, WorldServer destLevel, BlockPos exitPos) {
        PortalBehaviour portalBehaviour = FTBChunksWorldConfig.PORTAL_CREATION.get();
        if (portalBehaviour == PortalBehaviour.ALLOW || !FTBChunksAPI.api()
            .isManagerLoaded()) {
            return new ClaimResult(PortalBehaviour.ALLOW, null);
        }

        if (entity instanceof EntityPlayerMP player) {
            var cc = FTBChunksAPI.api()
                .getManager()
                .getChunk(new ChunkDimPos(destLevel, exitPos));
            if (cc != null && !cc.getTeamData()
                .canPlayerUse(player, FTBChunksProperties.BLOCK_EDIT_MODE)
                || cc == null && FTBChunksWorldConfig.NO_WILDERNESS.get()) {
                // can't place a portal here; let the player through (if a safe spot is found) without a portal.
                // FAILURE can't stop the teleport at this point on 1.7.10 (the player is already in the new
                // dimension when the portal is made): it is told it failed and is left at the safe spot, like NO_PORTAL.
                int maxY = destLevel.getActualHeight() - 1;
                for (int r = 0; r <= 16; r++) {
                    for (int dx = -r; dx <= r; dx++) {
                        for (int dz = -r; dz <= r; dz++) {
                            if (Math.max(Math.abs(dx), Math.abs(dz)) != r) {
                                continue; // the ring at distance r only (spiral outwards, as upstream)
                            }
                            int x = exitPos.getX() + dx;
                            int z = exitPos.getZ() + dz;
                            // search down from exitPos.y, then up
                            for (int y = exitPos.getY(); y > 3; y--) {
                                if (isSafeExitPos(destLevel, x, y, z)) {
                                    portalBehaviour.notifyEntity(entity);
                                    return new ClaimResult(PortalBehaviour.NO_PORTAL, new BlockPos(x, y, z));
                                }
                            }
                            for (int y = exitPos.getY() + 1; y < maxY - 2; y++) {
                                if (isSafeExitPos(destLevel, x, y, z)) {
                                    portalBehaviour.notifyEntity(entity);
                                    return new ClaimResult(PortalBehaviour.NO_PORTAL, new BlockPos(x, y, z));
                                }
                            }
                        }
                    }
                }
                PortalBehaviour.FAILURE.notifyEntity(entity);
                return new ClaimResult(PortalBehaviour.FAILURE, null);
            }
        }
        return new ClaimResult(PortalBehaviour.ALLOW, null);
    }

    /// Solid ground under, two blocks of air for the feet and head.
    private static boolean isSafeExitPos(WorldServer level, int x, int y, int z) {
        Material below = level.getBlock(x, y - 1, z)
            .getMaterial();
        return below.isSolid() && below != Material.lava
            && level.isAirBlock(x, y, z)
            && level.isAirBlock(x, y + 1, z);
    }

    public enum PortalBehaviour {

        NO_PORTAL, // port the player but don't create a portal
        FAILURE, // don't port the player at all
        ALLOW; // fall back to vanilla behavior, creating a portal

        public static final NameMap<PortalBehaviour> NAME_MAP = NameMap.of(NO_PORTAL, PortalBehaviour.values())
            .create();

        public void notifyEntity(Entity entity) {
            if (entity instanceof EntityPlayerMP sp) {
                // 1.7.10 servers have no overlay (action bar) messages: chat
                ServerCompat.displayClientMessage(
                    sp,
                    Component.translatable("ftbchunks.nether_portal." + NAME_MAP.getName(this))
                        .withStyle(ChatFormatting.GOLD),
                    true);
            }
        }
    }

    /// @param type what to do
    /// @param pos  where to put the entity when no portal is made (the block its feet are in), or null
    public record ClaimResult(PortalBehaviour type, @Nullable BlockPos pos) {}
}
