package dev.ftb.mods.ftbchunks;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import net.minecraft.entity.player.EntityPlayer;

import org.jspecify.annotations.Nullable;

import dev.ftb.mods.ftbteams.api.Team;

/**
 * Tracks server-side temporary claim visibility overrides for admin players who are editing claims for other teams.
 */
public enum ClaimVisibilityOverride {

    INSTANCE;

    private final Map<UUID, UUID> visibilityOverride = new HashMap<>();

    public void add(EntityPlayer player, Team team) {
        visibilityOverride.put(player.getUniqueID(), team.getTeamId());
    }

    @Nullable
    public UUID remove(EntityPlayer player) {
        return visibilityOverride.remove(player.getUniqueID());
    }

    public void clear() {
        visibilityOverride.clear();
    }

    public boolean hasVisibility(EntityPlayer player, Team team) {
        return team.getTeamId()
            .equals(visibilityOverride.get(player.getUniqueID()));
    }
}
