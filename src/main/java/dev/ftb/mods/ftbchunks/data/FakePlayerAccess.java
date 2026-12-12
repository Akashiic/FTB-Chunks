package dev.ftb.mods.ftbchunks.data;

import java.util.List;
import java.util.UUID;
import java.util.function.Predicate;

import com.mojang.authlib.GameProfile;

import dev.ftb.mods.ftbteams.api.property.PrivacyMode;

final class FakePlayerAccess {

    // BuildCraft 7.1.x uses UUID.nameUUIDFromBytes("buildcraft.core") for all its machines.
    private static final UUID BUILDCRAFT = UUID.fromString("77456a1f-b9f9-3f84-8863-ddef5b8e2209");

    private FakePlayerAccess() {}

    static boolean canUse(PrivacyMode mode, GameProfile profile, boolean allowAll, boolean allowById,
        List<String> names, Predicate<UUID> isAlly, Predicate<UUID> isMember) {
        UUID id = profile.getId();
        // A missing profile ID must not inherit the offline UUID inferred by vanilla from the name.
        boolean checkId = allowById && id != null;
        return switch (mode) {
            case PUBLIC -> true;
            case PRIVATE -> checkId && isMember.test(id);
            case ALLIES -> allowAll || (checkId && isAlly.test(id)) || matches(profile, names);
        };
    }

    private static boolean matches(GameProfile profile, List<String> names) {
        String id = profile.getId() == null ? null
            : profile.getId()
                .toString();
        for (String entry : names) {
            String allowed = entry.trim();
            if (allowed.isEmpty()) {
                continue;
            }
            if (allowed.equalsIgnoreCase(profile.getName()) || allowed.equalsIgnoreCase(id)) {
                return true;
            }
            // In the settings command [BuildCraft] is a one-element list containing "BuildCraft".
            if (BUILDCRAFT.equals(profile.getId()) && allowed.equalsIgnoreCase("BuildCraft")
                && "[BuildCraft]".equalsIgnoreCase(profile.getName())) {
                return true;
            }
        }
        return false;
    }
}
