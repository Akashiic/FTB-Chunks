package dev.ftb.mods.ftbchunks.integration;

import net.minecraft.entity.player.EntityPlayerMP;

import dev.ftb.mods.ftblibrary.integration.permissions.PermissionHelper;

public class PermissionsHelper {

    public static final String MAX_CLAIMED_PERM = "ftbchunks.max_claimed";
    public static final String MAX_FORCE_LOADED_PERM = "ftbchunks.max_force_loaded";
    public static final String CHUNK_LOAD_OFFLINE_PERM = "ftbchunks.chunk_load_offline";
    public static final String NO_WILDERNESS_PERM = "ftbchunks.no_wilderness";

    public static int getMaxClaimedChunks(EntityPlayerMP player, int def) {
        return PermissionHelper.getProvider()
            .getIntegerPermission(player, MAX_CLAIMED_PERM, def);
    }

    public static int getMaxForceLoadedChunks(EntityPlayerMP player, int def) {
        return PermissionHelper.getProvider()
            .getIntegerPermission(player, MAX_FORCE_LOADED_PERM, def);
    }

    public static boolean getChunkLoadOffline(EntityPlayerMP player, boolean def) {
        return PermissionHelper.getProvider()
            .getBooleanPermission(player, CHUNK_LOAD_OFFLINE_PERM, def);
    }

    public static boolean getNoWilderness(EntityPlayerMP player, boolean def) {
        return PermissionHelper.getProvider()
            .getBooleanPermission(player, NO_WILDERNESS_PERM, def);
    }
}
