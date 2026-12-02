package dev.ftb.mods.ftbchunks.client;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import net.minecraft.entity.player.EntityPlayer;

/// Tracks which players are visible to this client player based on their team privacy settings
public final class VisibleClientPlayers {

    private static final Set<UUID> CLIENT_LIST = new HashSet<>();

    public static void updatePlayerList(List<UUID> uuids) {
        // see PlayerVisibilityPacket
        CLIENT_LIST.clear();
        CLIENT_LIST.addAll(uuids);
    }

    public static boolean isPlayerVisible(EntityPlayer player) {
        return CLIENT_LIST.contains(player.getUniqueID());
    }
}
