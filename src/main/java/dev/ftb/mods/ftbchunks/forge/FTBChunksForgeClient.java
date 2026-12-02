package dev.ftb.mods.ftbchunks.forge;

import net.minecraft.client.Minecraft;
import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.common.MinecraftForge;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import cpw.mods.fml.common.network.FMLNetworkEvent;
import dev.ftb.mods.ftbchunks.api.client.event.AddMapIconEvent;
import dev.ftb.mods.ftbchunks.api.client.event.AddMinimapLayerEvent;
import dev.ftb.mods.ftbchunks.api.client.event.ChunksUpdatedFromServerEvent;
import dev.ftb.mods.ftbchunks.api.client.event.WaypointManagerAvailableEvent;
import dev.ftb.mods.ftbchunks.api.forge.FTBChunksClientEvent;
import dev.ftb.mods.ftbchunks.client.FTBChunksClient;
import dev.ftb.mods.ftblibrary.api.forge.FTBLibraryEvent;
import dev.ftb.mods.ftblibrary.modern.client.DeltaTracker;
import dev.ftb.mods.ftblibrary.modern.client.gui.GuiGraphics;
import dev.ftb.mods.ftblibrary.platform.Platform;
import dev.ftb.mods.ftblibrary.platform.event.NativeEventPosting;
import dev.ftb.mods.ftbteams.api.forge.FTBTeamsEvent;

/// Upstream's `FTBChunksNeoForgeClient`, on Forge 1.7.10 events. Client side only.
public final class FTBChunksForgeClient {

    private final FTBChunksClient client;

    private FTBChunksForgeClient(FTBChunksClient client) {
        this.client = client;
    }

    static void init() {
        FTBChunksForgeClient handler = new FTBChunksForgeClient(FTBChunksClient.INSTANCE.init());
        MinecraftForge.EVENT_BUS.register(handler);
        FMLCommonHandler.instance()
            .bus()
            .register(handler);
        registerEventPosters();
    }

    static void onClientStarted() {
        FTBChunksClient.INSTANCE.onClientStarted(Minecraft.getMinecraft());

        if (Platform.get()
            .isDev() || Boolean.getBoolean("ftbchunks.harness")) {
            // development-only client test harness (not in the release jar; -Dftbchunks.harness=true runs it from a
            // test jar built with -PkeepDevHarness, in the real modpack)
            try {
                Class.forName("dev.ftb.mods.ftbchunks.dev.ChunksClientHarness")
                    .getMethod("start")
                    .invoke(null);
            } catch (ReflectiveOperationException ignored) {}
        }
    }

    private static void registerEventPosters() {
        NativeEventPosting.INSTANCE.registerEvent(
            AddMapIconEvent.Data.class,
            data -> MinecraftForge.EVENT_BUS.post(new FTBChunksClientEvent.MapIcon(data)));
        NativeEventPosting.INSTANCE.registerEvent(
            WaypointManagerAvailableEvent.Data.class,
            data -> MinecraftForge.EVENT_BUS.post(new FTBChunksClientEvent.WaypointManagerAvailable(data)));
        NativeEventPosting.INSTANCE.registerEvent(
            AddMinimapLayerEvent.Data.class,
            data -> MinecraftForge.EVENT_BUS.post(new FTBChunksClientEvent.AddMinimapLayer(data)));
        NativeEventPosting.INSTANCE.registerEvent(
            ChunksUpdatedFromServerEvent.Data.class,
            data -> MinecraftForge.EVENT_BUS.post(new FTBChunksClientEvent.ChunksUpdatedFromServer(data)));
    }

    @SubscribeEvent
    public void onDisconnect(FMLNetworkEvent.ClientDisconnectionFromServerEvent event) {
        // fired on the network thread; onPlayerQuit schedules the map shutdown on the game thread
        client.onPlayerQuit();
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase == TickEvent.Phase.START) {
            client.onClientTick(Minecraft.getMinecraft());
        }
    }

    /// Camera matrices for the in-world icons, and the waypoint beams (upstream: level render state extraction and
    /// the stage after translucent particles).
    @SubscribeEvent
    public void onRenderWorldLast(RenderWorldLastEvent event) {
        client.getInWorldIconRenderer()
            .captureCamera();
        client.getInWorldIconRenderer()
            .renderBeacons();
    }

    @SubscribeEvent
    public void onRenderHud(RenderGameOverlayEvent.Post event) {
        if (event.type == RenderGameOverlayEvent.ElementType.ALL) {
            client.onRenderHUD(new GuiGraphics(Minecraft.getMinecraft()), DeltaTracker.of(event.partialTicks));
        }
    }

    @SubscribeEvent
    public void onGuiInit(GuiScreenEvent.InitGuiEvent.Pre event) {
        client.onGuiInit(event.gui);
    }

    @SubscribeEvent
    public void onCustomClick(FTBLibraryEvent.CustomClick event) {
        if (client.handleCustomClick(
            event.getEventData()
                .id())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public void onTeamPropertiesChanged(FTBTeamsEvent.TeamPropertiesChanged event) {
        if (event.getEventData()
            .isClient()) {
            client.onTeamPropertiesChanged();
        }
    }

    @SubscribeEvent
    public void onMapIcon(FTBChunksClientEvent.MapIcon event) {
        client.onMapIconEvent(event.getEventData());
    }

    @SubscribeEvent
    public void onWaypointManagerAvailable(FTBChunksClientEvent.WaypointManagerAvailable event) {
        if (Platform.get()
            .isDev()) {
            client.onWaypointManagerAvailable(event.getEventData());
        }
    }

    @SubscribeEvent
    public void onAddMinimapLayer(FTBChunksClientEvent.AddMinimapLayer event) {
        if (Platform.get()
            .isDev()) {
            client.addTestMinimapLayer(event.getEventData());
        }
    }
}
