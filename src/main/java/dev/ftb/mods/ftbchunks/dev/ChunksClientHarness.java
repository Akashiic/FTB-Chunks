package dev.ftb.mods.ftbchunks.dev;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.FutureTask;

import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.client.gui.inventory.GuiInventory;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.init.Blocks;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ScreenShotHelper;
import net.minecraft.world.WorldServer;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.event.world.BlockEvent;

import com.mojang.authlib.GameProfile;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import dev.ftb.mods.ftbchunks.FTBChunks;
import dev.ftb.mods.ftbchunks.api.FTBChunksAPI;
import dev.ftb.mods.ftbchunks.api.FTBChunksProperties;
import dev.ftb.mods.ftbchunks.api.ProtectionPolicy;
import dev.ftb.mods.ftbchunks.api.event.ChunkChangeEvent;
import dev.ftb.mods.ftbchunks.client.gui.WaypointEditorScreen;
import dev.ftb.mods.ftbchunks.client.gui.map.ChunkScreen;
import dev.ftb.mods.ftbchunks.client.gui.map.LargeMapScreen;
import dev.ftb.mods.ftbchunks.client.map.MapDimension;
import dev.ftb.mods.ftbchunks.client.map.MapManager;
import dev.ftb.mods.ftbchunks.client.minimap.MinimapRegionCutoutTexture;
import dev.ftb.mods.ftbchunks.config.FTBChunksClientConfig;
import dev.ftb.mods.ftbchunks.config.FTBChunksWorldConfig;
import dev.ftb.mods.ftbchunks.net.RequestChunkChangePacket;
import dev.ftb.mods.ftbchunks.util.FTBCUtils;
import dev.ftb.mods.ftblibrary.client.util.ClientUtils;
import dev.ftb.mods.ftblibrary.math.ChunkDimPos;
import dev.ftb.mods.ftblibrary.math.XZ;
import dev.ftb.mods.ftblibrary.modern.core.BlockPos;
import dev.ftb.mods.ftblibrary.modern.server.ServerCompat;
import dev.ftb.mods.ftblibrary.modern.world.level.ChunkPos;
import dev.ftb.mods.ftblibrary.platform.forge.ServerTasks;
import dev.ftb.mods.ftblibrary.platform.network.Play2ServerNetworking;
import dev.ftb.mods.ftbteams.api.FTBTeamsAPI;
import dev.ftb.mods.ftbteams.api.Team;
import dev.ftb.mods.ftbteams.api.property.PrivacyMode;
import dev.ftb.mods.ftbteams.api.property.TeamProperties;
import dev.ftb.mods.ftbteams.net.OpenGUIMessage;

/// Development-only client test (never in the release jar: `shadowJar` excludes `dev/**`). With a file
/// `ftbchunks-harness` in the dev client's run directory, the client creates a single-player world, lets the map scan
/// it, and takes screenshots of the HUD (minimap), the large map, the claim screen before and after claiming, the
/// waypoint editor, the inventory (sidebar buttons) and the FTB Teams screen. Screenshots go to
/// `screenshots/ftbchunks-*.png`, the report to `ftbchunks-harness.txt`, then the client quits.
public final class ChunksClientHarness {

    private static final String WORLD = "ftbchunks-harness";

    private final List<String> report = new ArrayList<>();
    private int menuTicks;
    private boolean launched;
    private int worldTicks;
    private int step;
    private int stepTicks;
    private int claimX;
    private int claimZ;
    private int targetY;
    private FutureTask<Void> fakePlayerTest;
    private Block targetBlock;
    private XZ netherClaim;
    private int netherClaimColor;
    private Boolean originalMinimapEnabled;

    public static void start() {
        File marker = new File(Minecraft.getMinecraft().mcDataDir, "ftbchunks-harness");
        if (!marker.exists()) {
            return;
        }
        ChunksClientHarness harness = new ChunksClientHarness();
        FMLCommonHandler.instance()
            .bus()
            .register(harness);
        MinecraftForge.EVENT_BUS.register(harness);
    }

    private void log(String s) {
        report.add(s);
        System.out.println("[ftbchunks-harness] " + s);
    }

    private void shot(String name) {
        Minecraft mc = Minecraft.getMinecraft();
        ScreenShotHelper.saveScreenshot(
            mc.mcDataDir,
            "ftbchunks-" + name + ".png",
            mc.displayWidth,
            mc.displayHeight,
            mc.getFramebuffer());
        log(
            "screenshot " + name
                + " (screen: "
                + (mc.currentScreen == null ? "none"
                    : mc.currentScreen.getClass()
                        .getSimpleName())
                + ")");
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft mc = Minecraft.getMinecraft();
        try {
            if (!launched) {
                if (mc.currentScreen instanceof GuiMainMenu || mc.currentScreen != null && ++menuTicks > 60) {
                    launched = true;
                    log("launching world");
                    // survival, so that the survival inventory (with the sidebar column) opens; no pause when unfocused
                    mc.gameSettings.pauseOnLostFocus = false;
                    mc.launchIntegratedServer(
                        WORLD,
                        WORLD,
                        new WorldSettings(4242L, WorldSettings.GameType.SURVIVAL, true, false, WorldType.DEFAULT)
                            .enableCommands());
                }
                return;
            }
            if (mc.theWorld == null || mc.thePlayer == null) {
                return;
            }
            worldTicks++;
            if (worldTicks < 200) {
                return; // let chunks arrive and the map scan them
            }
            stepTicks++;
            switch (step) {
                case 0 -> {
                    log(
                        "map manager: " + MapManager.getInstance()
                            .isPresent()
                            + ", dimension: "
                            + MapDimension.getCurrent()
                                .map(d -> d.dimension.toString())
                                .orElse("none"));
                    mc.displayGuiScreen(null);
                    next();
                }
                case 1 -> {
                    if (stepTicks == 40) {
                        shot("hud");
                        LargeMapScreen.openMap();
                        next();
                    }
                }
                case 2 -> {
                    if (stepTicks == 60) {
                        shot("largemap");
                        mc.displayGuiScreen(null);
                        ChunkScreen.openChunkScreen();
                        next();
                    }
                }
                case 3 -> {
                    if (stepTicks == 40) {
                        shot("claims-before");
                        Set<XZ> chunks = new HashSet<>();
                        int cx = mc.thePlayer.chunkCoordX;
                        int cz = mc.thePlayer.chunkCoordZ;
                        for (int dx = -1; dx <= 1; dx++) {
                            for (int dz = -1; dz <= 1; dz++) {
                                chunks.add(XZ.of(cx + dx, cz + dz));
                            }
                        }
                        Play2ServerNetworking.send(
                            new RequestChunkChangePacket(
                                ChunkChangeEvent.Operation.CLAIM,
                                chunks,
                                false,
                                Optional.empty()));
                        log("claim requested for 9 chunks around " + cx + ", " + cz);
                        next();
                    }
                }
                case 4 -> {
                    if (stepTicks == 60) {
                        shot("claims-after");
                        Set<XZ> one = new HashSet<>();
                        one.add(XZ.of(mc.thePlayer.chunkCoordX, mc.thePlayer.chunkCoordZ));
                        Play2ServerNetworking.send(
                            new RequestChunkChangePacket(
                                ChunkChangeEvent.Operation.LOAD,
                                one,
                                false,
                                Optional.empty()));
                        log("force-load requested for the player's chunk");
                        next();
                    }
                }
                case 5 -> {
                    if (stepTicks == 40) {
                        shot("forceload");
                        mc.displayGuiScreen(null);
                        new WaypointEditorScreen().openGui();
                        next();
                    }
                }
                case 6 -> {
                    if (stepTicks == 30) {
                        shot("waypoints");
                        mc.displayGuiScreen(new GuiInventory(mc.thePlayer));
                        next();
                    }
                }
                case 7 -> {
                    if (stepTicks == 30) {
                        shot("inventory");
                        mc.displayGuiScreen(null);
                        OpenGUIMessage.sendToServer();
                        next();
                    }
                }
                case 8 -> {
                    if (stepTicks == 60) {
                        shot("teams");
                        mc.displayGuiScreen(null);
                        LargeMapScreen.openMap();
                        next();
                    }
                }
                case 9 -> {
                    if (stepTicks == 40) {
                        shot("largemap-claimed");
                        mc.displayGuiScreen(null);
                        // protection test: a server team claims a chunk three chunks east of the player
                        mc.thePlayer.sendChatMessage("/ftbteams server create Base");
                        next();
                    }
                }
                case 10 -> {
                    if (stepTicks == 20) {
                        String shortName = FTBTeamsAPI.api()
                            .getManager()
                            .getTeams()
                            .stream()
                            .filter(
                                t -> "Base".equals(
                                    t.getName()
                                        .getString()))
                            .map(Team::getShortName)
                            .findFirst()
                            .orElse("?");
                        claimX = (mc.thePlayer.chunkCoordX + 3) * 16;
                        claimZ = mc.thePlayer.chunkCoordZ * 16 + 8;
                        mc.thePlayer.sendChatMessage(
                            "/ftbchunks admin claim_as " + shortName + " 0 " + (claimX + 8) + " " + claimZ);
                        log("server team " + shortName + " claims the chunk at block x " + claimX);
                        next();
                    }
                }
                case 11 -> {
                    if (stepTicks == 20) {
                        // stand two blocks west of the claim, looking at the ground just inside it
                        WorldServer sw = MinecraftServer.getServer()
                            .worldServerForDimension(0);
                        targetY = sw.getTopSolidOrLiquidBlock(claimX + 1, claimZ) - 1;
                        int standY = sw.getTopSolidOrLiquidBlock(claimX - 2, claimZ);
                        mc.thePlayer.sendChatMessage("/tp @p " + (claimX - 2) + " " + standY + " " + claimZ);
                        targetBlock = sw.getBlock(claimX + 1, targetY, claimZ);
                        fakePlayerTest = new FutureTask<>(() -> testFakePlayer(sw), null);
                        ServerTasks.schedule(fakePlayerTest);
                        log(
                            "target block " + Block.blockRegistry.getNameForObject(
                                targetBlock) + " at " + (claimX + 1) + ", " + targetY + ", " + claimZ);
                        next();
                    }
                }
                case 12 -> {
                    if (stepTicks == 20) {
                        if (!fakePlayerTest.isDone()) {
                            throw new IllegalStateException("Fake player test did not run on the server");
                        }
                        fakePlayerTest.get();
                        log("Forge FakePlayer checks passed for BuildCraft profile, including a different event world");
                    }
                    if (stepTicks > 20 && stepTicks <= 120) {
                        // dig it like a player (left click held)
                        if (stepTicks == 21) {
                            mc.playerController.clickBlock(claimX + 1, targetY, claimZ, 1);
                        } else {
                            mc.playerController.onPlayerDamageBlock(claimX + 1, targetY, claimZ, 1);
                        }
                    }
                    if (stepTicks == 60) {
                        shot("protected-dig");
                    }
                    if (stepTicks == 140) {
                        Block now = MinecraftServer.getServer()
                            .worldServerForDimension(0)
                            .getBlock(claimX + 1, targetY, claimZ);
                        log(
                            "protection: block " + (now == targetBlock ? "KEPT (protected)"
                                : "BROKEN -> " + Block.blockRegistry.getNameForObject(now)));
                        // walk into the claim: the claim owner's name shows above the hotbar
                        mc.thePlayer.sendChatMessage("/tp @p " + (claimX + 4) + " " + (targetY + 1) + " " + claimZ);
                        next();
                    }
                }
                case 13 -> {
                    if (stepTicks == 30) {
                        shot("enter-claim");
                        next();
                    }
                }
                case 14 -> {
                    // Stand above the Nether roof, in chunk 31. The test claim is across the region boundary.
                    String name = mc.thePlayer.getCommandSenderName();
                    ServerTasks.schedule(() -> {
                        MinecraftServer server = MinecraftServer.getServer();
                        WorldServer nether = server.worldServerForDimension(-1);
                        nether.setBlock(504, 144, 8, Blocks.stone);
                        FTBCUtils.teleportPlayer(ServerCompat.player(server, name), nether, 504.5, 145, 8.5);
                    });
                    next();
                }
                case 15 -> {
                    if (stepTicks > 600) {
                        throw new IllegalStateException("Client did not finish loading the Nether");
                    }
                    ChunkPos playerChunk = ChunkPos.containing(BlockPos.of(mc.thePlayer));
                    if (mc.thePlayer.dimension == -1 && mc.currentScreen == null
                        && playerChunk.x() == 31
                        && playerChunk.z() == 0
                        && stepTicks >= 100) {
                        originalMinimapEnabled = FTBChunksClientConfig.MINIMAP_ENABLED.get();
                        FTBChunksClientConfig.MINIMAP_ENABLED.set(false);
                        netherClaim = XZ.of(playerChunk.x() + 1, playerChunk.z());
                        netherClaimColor = 0xFF000000 | FTBTeamsAPI.api()
                            .getClientManager()
                            .selfTeam()
                            .getProperty(TeamProperties.COLOR)
                            .rgb();
                        ChunkScreen.openChunkScreen();
                        next();
                    }
                }
                case 16 -> {
                    if (stepTicks == 40) {
                        if (netherClaimPixel(mc) == netherClaimColor) {
                            throw new IllegalStateException("Nether test chunk is already claimed; use a fresh world");
                        }
                        shot("nether-claim-before");
                        changeNetherClaim(ChunkChangeEvent.Operation.CLAIM);
                        next();
                    }
                }
                case 17 -> {
                    if (netherClaimPixel(mc) == netherClaimColor) {
                        shot("nether-claim-after");
                        changeNetherClaim(ChunkChangeEvent.Operation.UNCLAIM);
                        next();
                    } else if (stepTicks > 160) {
                        throw new IllegalStateException("Claim colour did not appear in the open Nether claim screen");
                    }
                }
                case 18 -> {
                    if (netherClaimPixel(mc) != netherClaimColor) {
                        shot("nether-unclaim-after");
                        log("Nether claim and unclaim rendered in the open claim screen with the HUD minimap disabled");
                        next();
                    } else if (stepTicks > 160) {
                        throw new IllegalStateException("Claim colour did not clear in the open Nether claim screen");
                    }
                }
                default -> {
                    if (stepTicks == 20) {
                        finish(mc);
                    }
                }
            }
        } catch (Throwable t) {
            log("FAILED at step " + step + ": " + t);
            for (StackTraceElement e : t.getStackTrace()) {
                log("    at " + e);
            }
            finish(mc);
        }
    }

    // Reproduce BuildCraft 7.1.x BlockMiner's Forge break check without adding a BuildCraft dependency.
    private void testFakePlayer(WorldServer world) {
        BlockPos pos = new BlockPos(claimX + 1, targetY, claimZ);
        Team team = FTBChunksAPI.api()
            .getManager()
            .getChunk(new ChunkDimPos(world, pos))
            .getTeamData()
            .getTeam();
        var names = team.getProperty(FTBChunksProperties.ALLOW_NAMED_FAKE_PLAYERS);
        var edit = team.getProperty(FTBChunksProperties.BLOCK_EDIT_MODE);
        var policy = FTBChunksWorldConfig.ALLOW_FAKE_PLAYERS.get();
        GameProfile profile = new GameProfile(
            UUID.nameUUIDFromBytes("buildcraft.core".getBytes(StandardCharsets.UTF_8)),
            "[BuildCraft]");
        // Simulate a profile cached by Forge while working in another dimension.
        var player = FakePlayerFactory.get(
            MinecraftServer.getServer()
                .worldServerForDimension(-1),
            profile);
        player.setPosition(claimX - 2, targetY, claimZ);
        try {
            FTBChunksWorldConfig.ALLOW_FAKE_PLAYERS.set(ProtectionPolicy.CHECK);
            team.setProperty(FTBChunksProperties.BLOCK_EDIT_MODE, PrivacyMode.ALLIES);
            team.setProperty(FTBChunksProperties.ALLOW_NAMED_FAKE_PLAYERS, List.of());
            checkBreak(world, player, true, "unlisted");
            team.setProperty(FTBChunksProperties.ALLOW_NAMED_FAKE_PLAYERS, List.of("[BuildCraft]"));
            checkBreak(world, player, false, "named");
            team.setProperty(FTBChunksProperties.BLOCK_EDIT_MODE, PrivacyMode.PRIVATE);
            checkBreak(world, player, true, "private");
            FTBChunksWorldConfig.ALLOW_FAKE_PLAYERS.set(ProtectionPolicy.ALLOW);
            checkBreak(world, player, false, "global allow");
            team.setProperty(FTBChunksProperties.BLOCK_EDIT_MODE, PrivacyMode.PUBLIC);
            FTBChunksWorldConfig.ALLOW_FAKE_PLAYERS.set(ProtectionPolicy.DENY);
            checkBreak(world, player, true, "global deny");
        } finally {
            FTBChunksWorldConfig.ALLOW_FAKE_PLAYERS.set(policy);
            team.setProperty(FTBChunksProperties.ALLOW_NAMED_FAKE_PLAYERS, names);
            team.setProperty(FTBChunksProperties.BLOCK_EDIT_MODE, edit);
        }
    }

    private void checkBreak(WorldServer world, net.minecraft.entity.player.EntityPlayer player, boolean denied,
        String scenario) {
        int x = claimX + 1;
        var event = new BlockEvent.BreakEvent(
            x,
            targetY,
            claimZ,
            world,
            targetBlock,
            world.getBlockMetadata(x, targetY, claimZ),
            player);
        MinecraftForge.EVENT_BUS.post(event);
        if (event.isCanceled() != denied) {
            throw new IllegalStateException("Wrong break decision for " + scenario);
        }
    }

    private void changeNetherClaim(ChunkChangeEvent.Operation operation) {
        log("Nether " + operation + " requested for " + netherClaim);
        Play2ServerNetworking
            .send(new RequestChunkChangePacket(operation, Set.of(netherClaim), false, Optional.empty()));
    }

    private int netherClaimPixel(Minecraft mc) {
        if (ClientUtils.getCurrentGuiAs(ChunkScreen.class) == null || mc.thePlayer.dimension != -1) {
            throw new IllegalStateException(
                "Expected the Nether claim screen, got " + mc.currentScreen
                    + " in dimension "
                    + mc.thePlayer.dimension);
        }
        DynamicTexture texture = (DynamicTexture) mc.getTextureManager()
            .getTexture(MinimapRegionCutoutTexture.ID);
        int x = (FTBChunks.TILE_OFFSET + 1) * FTBChunks.TILE_SIZE;
        int z = FTBChunks.TILE_OFFSET * FTBChunks.TILE_SIZE;
        return texture.getTextureData()[x + z * FTBChunks.MINIMAP_SIZE];
    }

    private void next() {
        step++;
        stepTicks = 0;
    }

    private void finish(Minecraft mc) {
        if (originalMinimapEnabled != null) {
            FTBChunksClientConfig.MINIMAP_ENABLED.set(originalMinimapEnabled);
        }
        log("done");
        try {
            Files.write(new File(mc.mcDataDir, "ftbchunks-harness.txt").toPath(), report, StandardCharsets.UTF_8);
        } catch (Exception ignored) {}
        mc.shutdown();
    }
}
