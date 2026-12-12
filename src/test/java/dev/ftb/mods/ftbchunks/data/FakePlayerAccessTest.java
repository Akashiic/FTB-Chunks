package dev.ftb.mods.ftbchunks.data;

import static dev.ftb.mods.ftbteams.api.property.PrivacyMode.*;
import static org.junit.jupiter.api.Assertions.*;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.mojang.authlib.GameProfile;

import dev.ftb.mods.ftbteams.api.property.PrivacyMode;

class FakePlayerAccessTest {

    private static final UUID BC_ID = UUID.nameUUIDFromBytes("buildcraft.core".getBytes(StandardCharsets.UTF_8));
    private static final GameProfile QUARRY = new GameProfile(BC_ID, "[BuildCraft]");
    private static final UUID OWNER = UUID.randomUUID();
    private static final UUID ALLY = UUID.randomUUID();

    private static boolean allowed(PrivacyMode mode, GameProfile profile, boolean all, boolean byId,
        List<String> names) {
        return FakePlayerAccess
            .canUse(mode, profile, all, byId, names, id -> OWNER.equals(id) || ALLY.equals(id), OWNER::equals);
    }

    @Test
    void quarryHasNoImplicitAccessAndCanBeRevoked() {
        var names = new ArrayList<String>();
        assertFalse(allowed(ALLIES, QUARRY, false, true, names));
        names.add("  [buildCRAFT]  ");
        assertTrue(allowed(ALLIES, QUARRY, false, false, names));
        names.clear();
        assertFalse(allowed(ALLIES, QUARRY, false, true, names));
        assertTrue(allowed(PUBLIC, QUARRY, false, false, names));
    }

    @Test
    void commandAliasOnlyAppliesToBuildCraftProfile() {
        var names = List.of("BuildCraft");
        assertTrue(allowed(ALLIES, QUARRY, false, false, names));
        assertFalse(allowed(ALLIES, new GameProfile(UUID.randomUUID(), "[BuildCraft]"), false, true, names));
        assertFalse(allowed(ALLIES, QUARRY, false, true, List.of("Build", "*", "[BuildCraft2]")));
    }

    @Test
    void explicitUuidWorksEvenWithoutNameOrOwnerInheritance() {
        var names = List.of("77456A1F-B9F9-3F84-8863-DDEF5B8E2209");
        assertTrue(allowed(ALLIES, new GameProfile(BC_ID, null), false, false, names));
        assertFalse(allowed(ALLIES, new GameProfile(null, "[BuildCraft]"), false, true, names));
    }

    @Test
    void alliedMachinesNeverBecomeMembersThroughTheList() {
        var names = List.of("[BuildCraft]", BC_ID.toString());
        assertFalse(allowed(PRIVATE, QUARRY, false, true, names));
        assertFalse(allowed(PRIVATE, QUARRY, true, true, names));
        assertTrue(allowed(ALLIES, QUARRY, true, false, List.of()));
    }

    @Test
    void ownerInheritanceIsIndependentOfTheAllowAllFlag() {
        var owner = new GameProfile(OWNER, "machine");
        var friend = new GameProfile(ALLY, "machine");
        assertTrue(allowed(PRIVATE, owner, true, true, List.of()));
        assertFalse(allowed(PRIVATE, owner, true, false, List.of()));
        assertFalse(allowed(PRIVATE, friend, true, true, List.of()));
        assertTrue(allowed(ALLIES, friend, false, true, List.of()));
        assertFalse(allowed(ALLIES, friend, false, false, List.of()));
    }
}
