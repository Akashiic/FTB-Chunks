# FTB Chunks on Forge 1.7.10: how the port is done

This branch ports FTB Chunks (upstream `main`, MC 26.1.2, NeoForge/Fabric) to Forge 1.7.10 for private tests in the
TEOF modpack. Upstream is "All Rights Reserved" (Feed The Beast Ltd): this port is not for public packs.

It is built on the FTB Library and FTB Teams ports (Akashiic/FTB-Library, Akashiic/FTB-Teams, branch `1.7.10`):
read their `docs/PORT-1.7.10.md` first. The modern Minecraft types the upstream code uses come from FTB Library's
`dev.ftb.mods.ftblibrary.modern` tree; what is specific to FTB Chunks is below.

## Build

* GTNH convention (RetroFuturaGradle), JVM Downgrader to Java 8, UniMixins (with MixinExtras) for the mixins.
* FTB Library and FTB Teams come from `mavenLocal()`: publish both first, from their checkouts:
  ```bash
  VERSION=0.1.0-port ./gradlew publishToMavenLocal
  ```
  The CI workflow does the same with the branches named in `.github/workflows/build.yml`.
* `./gradlew spotlessApply build`, then `scripts/check-jvmdg-stubs.sh`.
* `./gradlew runServer` / `runClient` start a dev server or client with the three mods.

## Wiring

* `forge/FTBChunksForge` is the `@Mod` class (upstream `FTBChunksNeoForge`); `FTBChunks` keeps upstream's logic.
* `forge/ForgeEventListeners` (upstream `NeoEventListeners`) hears Forge and FML events at the highest priority for
  protections: block break/place (multi-place included), left/right click on blocks and in the air, entity
  interaction, attacks, PvP (`LivingAttackEvent`), mob spawns, explosions (blocks and entities in protected claims
  are taken out of the explosion), chunk crossing, logins, deaths, respawns, dimension changes, world load/unload.
* `forge/FTBChunksForgeClient` (upstream `FTBChunksNeoForgeClient`): client tick, HUD (`RenderGameOverlayEvent.Post`),
  world render (`RenderWorldLastEvent`: camera matrices and waypoint beams), sidebar clicks, team property changes.
* `api/forge/FTBChunksEvent` and `FTBChunksClientEvent` are upstream's NeoForge events, on `MinecraftForge.EVENT_BUS`.

## What 1.7.10 forces

Anything not verified in game is "to be checked".

* **Tags** do not exist: upstream's data pack tags are lists in `ftbchunks-world.json5`, group `tags`
  (`api/ConfigTag`): `modid:name`, `modid:name@meta`, `modid:*`, `ore:name` for blocks and items, the `/summon` name
  (`Enderman`, `modid.Name`) or `modid:*` for entities. Defaults: crafting tables and every Waystones block may be
  right-clicked by anyone; buckets, leads and name tags are blacklisted for right-click in claims; endermen may not
  grief. Harmful splash potions are blocked in claims (splash potions are a damage bit of the potion item here).
* **Protections without a Forge event** are mixins (`core/mixin`):
  * farmland trampling (`BlockFarmland#onFallenUpon`);
  * fire spread across claims (`BlockFire#updateTick`: new fires and burning neighbours) and lava lighting fires
    (`BlockStaticLiquid#updateTick`), with `fire_spread_protection`;
  * fluids flowing across claims (`BlockDynamicLiquid`, `flowing_fluid_protection`);
  * pistons pushing, destroying or pulling across claims (`BlockPistonBase`; the moved blocks are listed as vanilla's
    `tryExtend` walks them; a sticky piston that may not pull retracts like a normal one). Et Futurum Requiem's
    "better pistons" (on in TEOF) overwrite the piston's block event, which made the client crash at start; with them
    on, `FTBChunksMixinPlugin` applies `compat.EtFuturumPistonMixin` on their `etfuturum$pushBlocks` instead
    (slime-attached blocks included) of the vanilla sticky check. Read from Et Futurum 2.7.6's bytecode; in play, to be
    checked;
  * mob griefing (the `mobGriefing` game rule read by endermen, silverfish, withers, the dragon, sheep eating grass,
    zombies breaking doors), for mobs in the blacklist (upstream: NeoForge's `EntityMobGriefingEvent`);
  * damage to non-living entities (paintings, item frames, minecarts, boats, end crystals) from players without
    permission and from explosions;
  * nether portals made in claims of other teams (`Teleporter#makePortal`; `FAILURE` can't stop the teleport this
    late on 1.7.10: the player is told and left at a safe spot without a portal, like `NO_PORTAL`).
* **Buckets** change the world outside the block place event: `FillBucketEvent` is checked ("edit fluid").
* **Force loading** uses Forge chunk tickets (`forge/ForceLoading`): at most `maximumChunksPerTicket` (25) chunks per
  ticket and `maximumTicketCount` (200) tickets per world for the mod, set in `config/forgeChunkLoading.cfg`; a team
  gets as many tickets as it needs. Tickets saved with the world are released on load and the claims force their
  chunks again (upstream's ticket validation). Upstream also lets mobs spawn in force-loaded chunks without players;
  not ported (1.7.10 spawns around players only).
* **Messages above the hotbar** (claim entered, action prevented): FTB Library's overlay message packet.
* **Map colours** (`client/ColorMapLoader`, `client/map/BlockKeys`): the palette key of a block is
  `modid:name@meta` (1.7.10 blocks look different per metadata). A colour comes from `ftbchunks_block_colors.json`
  (a 1.7.10 vanilla one ships; upstream's files for modern mods are removed), then grass/foliage/rail/flower pot
  defaults, then: vanilla blocks take their map colour, blocks of other mods the average colour of their top texture
  (tinted with their render colour). Water is `#3F76E4` times the biome's water multiplier. Biome colour indices are
  biome ids + 1.
* **Chunk scanning** starts above the chunk's highest filled section (1.7.10's heightmap skips see-through blocks the
  map shows) and reads block light, biome grass/foliage colours from `BiomeGenBase`.
* **Rendering**: map regions are `DynamicTexture`s filled from ARGB pixel arrays (`client/map/MapImage`); the round
  minimap is a triangle fan over the cutout texture (upstream: a mask shader); waypoint beams are drawn with the
  tessellator in `RenderWorldLastEvent`; in-world icons use the GL projection and modelview matrices captured there.
* **Vanilla packets** (`core/mixin/client/NetHandlerPlayClientMixin`): chunk data (S21, S26), multi-block (S22, the
  chunk is rescanned) and block (S23) updates trigger map rescans.
* **Entity types** are entity classes; config keys are the modern-style ids FTB Library makes from 1.7.10 names
  (`minecraft:zombie`), so vanilla keys match upstream's (`util/EntityTypeKeys`). Mob categories come from the class
  (monster, creature, ambient, water creature, misc).
* **Minimap**: off by default when JourneyMap (or VoxelMap, Xaero's, Antique Atlas) is installed, as upstream.
  1.7.10 draws no potion icons on the HUD, so upstream's effect-offset mixin is gone.
* **Not ported**: the entity icon slice editor (a dev tool, `/ftbchunks_dev icon_settings` has no create button), FTB
  Backups 3 integration, game stages (none on 1.7.10; `require_game_stage` has no provider).

## Verified

* Dev server: the mod loads with its mixins; console claims and unclaims for a server team, in the Overworld and the
  Nether; team data files are written.
* Dev client (`run/client/ftbchunks-harness`, see `dev/ChunksClientHarness`, Xvfb and Mesa): the map scans a new
  world and the large map, the claim screen, claiming 9 chunks, force-loading one, the waypoint editor, the
  inventory sidebar column, the FTB Teams screen and the minimap draw correctly; a block in a claim of another team
  can't be dug (the "prevented" message shows above the hotbar), and entering it shows the team's name.
* TEOF 6.7 single player (the pack's 226 mods plus these three, Java 8, Angelica on Mesa llvmpipe, launched outside
  Gradle with a test jar, `-PkeepDevHarness` and `-Dftbchunks.harness=true`): the client starts (it crashed at start
  before the Et Futurum piston fix), and the harness passes as in the dev client, in Portuguese; in the inventory,
  AkashInvButtons' Redeem and Quests, then the map and claim buttons under them, the other sidebar buttons at the top
  left, NEI's panels clear of them.
* TEOF 6.7 and JourneyMap 6.0.2: in single player JourneyMap fails when a player joins (`IncompatibleClassChangeError`
  on `com.mojang.serialization.DataResult`) and the world closes, with or without these mods: JourneyMap bundles an old
  DataFixerUpper unrelocated, and GTNHLib 0.12.11 downloads GTNH's DataFixerUpper 10 for every pack, which wins. The
  harness run above was made without JourneyMap. A matter for the pack (JourneyMap or GTNHLib version), not for this
  port; on a dedicated server, to be checked.
* To be checked: JourneyMap next to FTB Chunks, many fake players, CrucibleRPF, multiplayer with several
  teams and allies, fire/fluid/piston/mob protections in play, explosions, portals, waypoint beams and in-world icons.
