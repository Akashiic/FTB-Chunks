package dev.ftb.mods.ftbchunks.client;

import java.lang.reflect.Field;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiIngameMenu;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.entity.Entity;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;

import cpw.mods.fml.relauncher.ReflectionHelper;
import dev.ftb.mods.ftbchunks.api.FTBChunksAPI;
import dev.ftb.mods.ftbchunks.api.client.event.AddMapIconEvent;
import dev.ftb.mods.ftbchunks.api.client.event.AddMinimapLayerEvent;
import dev.ftb.mods.ftbchunks.api.client.event.WaypointManagerAvailableEvent;
import dev.ftb.mods.ftbchunks.api.client.minimap.MinimapRenderContext;
import dev.ftb.mods.ftbchunks.api.client.waypoint.Waypoint;
import dev.ftb.mods.ftbchunks.client.gui.EntityIconSettingsScreen;
import dev.ftb.mods.ftbchunks.client.gui.PointerIcon;
import dev.ftb.mods.ftbchunks.client.gui.WaypointAddScreen;
import dev.ftb.mods.ftbchunks.client.gui.WaypointEditorScreen;
import dev.ftb.mods.ftbchunks.client.gui.map.ChunkScreen;
import dev.ftb.mods.ftbchunks.client.gui.map.LargeMapScreen;
import dev.ftb.mods.ftbchunks.client.map.MapDimension;
import dev.ftb.mods.ftbchunks.client.map.MapManager;
import dev.ftb.mods.ftbchunks.client.map.MapRegion;
import dev.ftb.mods.ftbchunks.client.map.MapRegionData;
import dev.ftb.mods.ftbchunks.client.map.WaypointManagerImpl;
import dev.ftb.mods.ftbchunks.client.map.color.ColorUtils;
import dev.ftb.mods.ftbchunks.client.mapicon.EntityIconUtils;
import dev.ftb.mods.ftbchunks.client.mapicon.EntityMapIcon;
import dev.ftb.mods.ftbchunks.client.minimap.MinimapRenderer;
import dev.ftb.mods.ftbchunks.client.minimap.components.MinimapComponentSetup;
import dev.ftb.mods.ftbchunks.config.FTBChunksClientConfig;
import dev.ftb.mods.ftbchunks.config.FTBChunksWorldConfig;
import dev.ftb.mods.ftbchunks.net.SendGeneralDataPacket.GeneralChunkData;
import dev.ftb.mods.ftbchunks.util.FTBCUtils;
import dev.ftb.mods.ftblibrary.client.config.editable.EditableString;
import dev.ftb.mods.ftblibrary.client.gui.widget.BaseScreen;
import dev.ftb.mods.ftblibrary.client.util.ClientUtils;
import dev.ftb.mods.ftblibrary.client.util.OverlayMessages;
import dev.ftb.mods.ftblibrary.icon.EntityIconLoader;
import dev.ftb.mods.ftblibrary.icon.FaceIcon;
import dev.ftb.mods.ftblibrary.icon.Icon;
import dev.ftb.mods.ftblibrary.math.XZ;
import dev.ftb.mods.ftblibrary.modern.ChatFormatting;
import dev.ftb.mods.ftblibrary.modern.client.DeltaTracker;
import dev.ftb.mods.ftblibrary.modern.client.gui.Font;
import dev.ftb.mods.ftblibrary.modern.client.gui.GuiGraphics;
import dev.ftb.mods.ftblibrary.modern.core.BlockPos;
import dev.ftb.mods.ftblibrary.modern.core.GlobalPos;
import dev.ftb.mods.ftblibrary.modern.network.chat.Component;
import dev.ftb.mods.ftblibrary.modern.util.Mth;
import dev.ftb.mods.ftblibrary.modern.util.Util;
import dev.ftb.mods.ftblibrary.modern.world.level.Level;
import dev.ftb.mods.ftblibrary.modern.world.phys.Vec3;
import dev.ftb.mods.ftblibrary.platform.client.PlatformClient;

public enum FTBChunksClient {

    INSTANCE;

    public static final ExecutorService MAP_EXECUTOR = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "FTB Chunks map");
        t.setDaemon(true);
        return t;
    });

    private static Field debugFpsField;

    /// Frames per second (1.7.10 keeps it in a private static field of Minecraft).
    public static int getFps() {
        try {
            if (debugFpsField == null) {
                debugFpsField = ReflectionHelper.findField(Minecraft.class, "debugFPS", "field_71470_ab");
            }
            return debugFpsField.getInt(null);
        } catch (Exception e) {
            return 0;
        }
    }

    private static final ResourceLocation BUTTON_ID_MAP = FTBChunksAPI.id("open_gui");
    private static final ResourceLocation BUTTON_ID_CLAIM = FTBChunksAPI.id("open_claim_gui");

    private long taskQueueTicks = 0L;
    private long nextRegionSave = 0L;
    private GeneralChunkData generalChunkData = GeneralChunkData.NONE;
    private final MinimapRenderer minimapRenderer = new MinimapRenderer();
    private final InWorldIconRenderer inWorldIconRenderer = new InWorldIconRenderer();
    private final LongRangePlayerTrackerClient longRangePlayerTracker = new LongRangePlayerTrackerClient();
    private final RerenderTracker rerenderTracker = new RerenderTracker();
    private boolean clientConfigSavePending;

    public FTBChunksClient init() {
        FTBChunksAPI._initClient(new FTBChunksClientAPIImpl());

        FTBChunksKeyMappings.init();

        PlatformClient.get()
            .addResourcePackReloadListener(FTBChunksAPI.MOD_ID, FTBChunksAPI.id("colormap"), new ColorMapLoader());

        MinimapComponentSetup.registerComponents();

        return this;
    }

    public void addTestMinimapLayer(AddMinimapLayerEvent.Data event) {
        event.addLayer(
            FTBChunksAPI.id("test"),
            FTBChunksClient::renderTestMinimapLayer,
            AddMinimapLayerEvent.Order.atEnd());
    }

    public void onClientStarted(Minecraft ignoredMc) {
        minimapRenderer.addExtraRenderLayers();
        minimapRenderer.setupComponents();

        FTBCUtils.postMinYEvent(true);
    }

    private static void renderTestMinimapLayer(GuiGraphics graphics, GuiGraphics.Pose poseStack,
        MinimapRenderContext ctx) {
        // only in dev mode: testing minimap layer registration event
        if (ClientUtils.getClientPlayer()
            .isSneaking()) {
            poseStack.pushMatrix();
            poseStack.translate(-ctx.size() / 2f + 2, -ctx.size() / 2f + 2);
            poseStack.scale(ctx.scale() / 2f);
            graphics.text(Font.get(), "Crouch!", 0, 0, 0xFF80FF80);
            poseStack.popMatrix();
        }
    }

    public void onWaypointManagerAvailable(WaypointManagerAvailableEvent.Data event) {
        // only in dev mode: testing transient waypoints
        if (Level.dimension(ClientUtils.getClientLevel())
            .equals(Level.OVERWORLD)) {
            event.manager()
                .addTransientWaypointAt(new BlockPos(0, 65, 0), "Transient Dev-Mode Waypoint")
                .setColor(0x808080);
        }
    }

    public void onPlayerQuit() {
        // Note: on Fabric, this gets called on a network thread
        Minecraft.getMinecraft()
            .func_152344_a(MapManager::shutdown);
        ColorUtils.cleanup();
    }

    public boolean handleCustomClick(ResourceLocation id) {
        if (FTBChunksWorldConfig.playerHasMapStage(ClientUtils.getClientPlayer())) {
            if (id.equals(BUTTON_ID_MAP)) {
                LargeMapScreen.openMap();
                return true;
            } else if (id.equals(BUTTON_ID_CLAIM)) {
                ChunkScreen.openChunkScreen();
                return true;
            }
        }

        return false;
    }

    private void checkKeyPresses(Minecraft client) {
        if (client.currentScreen != null || !FTBChunksWorldConfig.playerHasMapStage(ClientUtils.getClientPlayer())) {
            return;
        }

        if (FTBChunksKeyMappings.MAP_KEY.consumeClick()) {
            LargeMapScreen.openMap();
        } else if (FTBChunksKeyMappings.TOGGLE_MINIMAP_KEY.consumeClick()) {
            FTBChunksClientConfig.MINIMAP_ENABLED.set(!FTBChunksClientConfig.MINIMAP_ENABLED.get());
            FTBChunksClientConfig.saveNeeded();
        } else if (FTBChunksKeyMappings.CLAIM_MANAGER_KEY.consumeClick()) {
            ChunkScreen.openChunkScreen();
        } else if (FTBChunksKeyMappings.ZOOM_IN_KEY.consumeClick()) {
            minimapRenderer.changeZoom(true);
        } else if (FTBChunksKeyMappings.ZOOM_OUT_KEY.consumeClick()) {
            minimapRenderer.changeZoom(false);
        } else if (FTBChunksKeyMappings.ADD_WAYPOINT_KEY.consumeClick()) {
            addQuickWaypoint();
        } else if (FTBChunksKeyMappings.WAYPOINT_MANAGER_KEY.consumeClick()) {
            new WaypointEditorScreen().openGui();
        }
    }

    public void onRenderHUD(GuiGraphics graphics, DeltaTracker tickDelta) {
        if (FTBChunksClientConfig.IN_WORLD_WAYPOINTS.get()) {
            inWorldIconRenderer.renderInWorldIcons(
                graphics,
                tickDelta,
                Vec3.position(ClientUtils.getClientPlayer()),
                minimapRenderer.getMapIcons());
        }

        minimapRenderer.render(graphics, tickDelta);
    }

    public void onGuiInit(GuiScreen screen) {
        if (screen instanceof GuiIngameMenu) {
            nextRegionSave = System.currentTimeMillis() + 60000L;
            MapManager.getInstance()
                .ifPresent(MapManager::saveAllRegions);
        }
    }

    public void onClientTick(Minecraft mc) {
        if (mc.theWorld == null) return;

        MapManager.getInstance()
            .ifPresent(manager -> {
                checkKeyPresses(mc);

                minimapRenderer.tick(mc);

                World level = Objects.requireNonNull(mc.theWorld);

                if (taskQueueTicks % FTBChunksClientConfig.RERENDER_QUEUE_TICKS.get() == 0L) {
                    rerenderTracker.run(level, manager);
                }

                if (taskQueueTicks % FTBChunksClientConfig.TASK_QUEUE_TICKS.get() == 0L) {
                    ClientTaskQueue.runQueuedTasks();
                }

                int releaseInterval = FTBChunksClientConfig.REGION_RELEASE_TIME.get();
                if (releaseInterval > 0 && level.getTotalWorldTime() % (releaseInterval * 20L) == 0) {
                    manager.releaseStaleRegionData(releaseInterval * 1000L);
                }

                if (mc.currentScreen == null) {
                    manager.checkForRegionPurge();
                }

                long now = Util.getEpochMillis();
                if (now >= nextRegionSave) {
                    nextRegionSave = now + 60000L;
                    manager.saveAllRegions();
                }

                MapDimension.getCurrent()
                    .ifPresent(dim -> {
                        if (!dim.dimension.equals(Level.dimension(mc.theWorld))) {
                            MapDimension.clearCurrentDimension();
                            longRangePlayerTracker.clear();
                        }
                    });

                if (mc.thePlayer != null && mc.thePlayer.ticksExisted % 20 == 0) {
                    maybeClearDeathpoint(mc.thePlayer);

                    if (clientConfigSavePending) {
                        FTBChunksClientConfig.saveNow();
                        clientConfigSavePending = false;
                    }
                }

                manager.firePendingUpdateEvents();

                taskQueueTicks++;
            });
    }

    public void onTeamPropertiesChanged() {
        MapManager.getInstance()
            .ifPresent(manager -> {
                manager.updateAllRegions(false);

                MapDimension.getCurrent()
                    .ifPresent(
                        dim -> FTBChunksClient.INSTANCE.getMinimapRenderer()
                            .refreshMinimapTextureNow(Vec3.position(ClientUtils.getClientPlayer()), dim));
            });
    }

    public void onMapIconEvent(AddMapIconEvent.Data event) {
        Minecraft mc = Minecraft.getMinecraft();

        if (mc.theWorld == null || mc.thePlayer == null
            || MapDimension.getCurrent()
                .isEmpty())
            return;

        MapDimension mapDimension = MapDimension.getCurrent()
            .orElseThrow();

        if (FTBChunksClientConfig.MINIMAP_WAYPOINTS.get()) {
            for (Waypoint w : mapDimension.getWaypointManager()) {
                if (!w.isHidden() || !event.mapType()
                    .isMinimap()) {
                    w.getMapIcon()
                        .ifPresent(event::add);
                }
            }
        }

        if (FTBChunksClientConfig.MINIMAP_ENTITIES.get()) {
            for (Entity entity : mc.theWorld.loadedEntityList) {
                if (!EntityIconUtils.shouldEntityRender(entity, mc.thePlayer)) {
                    continue;
                }

                Icon<?> icon = FTBChunksClientConfig.MINIMAP_ENTITY_HEADS.get() ? EntityIconLoader.getIcon(entity)
                    : (entity instanceof IMob ? EntityIconLoader.HOSTILE : EntityIconLoader.NORMAL);
                Optional<EntityIconLoader.EntityIconSettings> settings = EntityIconLoader
                    .getSettings(entity.getClass());
                if (settings.isEmpty()) {
                    continue;
                }
                EntityIconLoader.WidthHeight wh = settings.get()
                    .widthHeight();

                if (!icon.isEmpty()) {
                    if (FTBChunksClientConfig.ONLY_SURFACE_ENTITIES.get() && !mc.theWorld.provider.hasNoSky) {
                        int x = Mth.floor(entity.posX);
                        int z = Mth.floor(entity.posZ);
                        MapRegion region = mapDimension.getRegion(XZ.regionFromBlock(x, z));
                        MapRegionData data = region.getData();
                        if (data != null) {
                            int y = data.height[(x & 511) + (z & 511) * 512];
                            if (entity.posY >= y - 10) {
                                event.add(new EntityMapIcon(entity, icon, wh));
                            }
                        }
                    } else {
                        event.add(new EntityMapIcon(entity, icon, wh));
                    }
                }
            }
        }

        if (FTBChunksClientConfig.MINIMAP_PLAYER_HEADS.get()) {
            if (mc.theWorld.playerEntities.size() > 1) {
                for (EntityPlayer player : mc.theWorld.playerEntities) {
                    if (player == mc.thePlayer || player.isInvisibleToPlayer(mc.thePlayer)
                        || !VisibleClientPlayers.isPlayerVisible(player)) {
                        continue;
                    }

                    // this player is tracked by vanilla, so we don't need to track it on long-range tracking
                    longRangePlayerTracker.removePlayer(player.getUniqueID());

                    event.add(new EntityMapIcon(player, FaceIcon.getFace(player.getGameProfile(), true)));
                }
            }

            longRangePlayerTracker.addAllToEvent(event);
        }

        if (!event.mapType()
            .isMinimap()) {
            PointerIconMode pointerIconMode = FTBChunksClientConfig.POINTER_ICON_MODE.get();
            if (pointerIconMode.showFace()) {
                event.add(new EntityMapIcon(mc.thePlayer, FaceIcon.getFace(mc.thePlayer.getGameProfile(), true)));
            }
            if (pointerIconMode.showPointer()) {
                event.add(new PointerIcon());
            }
        }
    }

    public void updateGeneralData(GeneralChunkData chunkData) {
        generalChunkData = chunkData;
    }

    private void addQuickWaypoint() {
        MapManager.getInstance()
            .ifPresent(_ -> {
                BaseScreen screen = new WaypointAddScreen(new EditableString(), ClientUtils.getClientPlayer());
                // later needed to prevent keypress being passed into gui
                screen.openGuiLater();
            });
    }

    private void maybeClearDeathpoint(EntityPlayer player) {
        int maxDist = FTBChunksClientConfig.DEATH_WAYPOINT_AUTOREMOVE_DISTANCE.get();
        MapManager.getInstance()
            .ifPresent(manager -> {
                if (maxDist > 0 && Minecraft.getMinecraft().currentScreen == null) {
                    WaypointManagerImpl wpm = manager.getDimension(Level.dimension(player.worldObj))
                        .getWaypointManager();
                    wpm.getNearestDeathpoint(player)
                        .ifPresent(wp -> {
                            if (wp.getDistanceSq(player) < maxDist * maxDist) {
                                wpm.remove(wp);
                                wpm.getNearestDeathpoint(player)
                                    .ifPresent(wp1 -> wp1.setHidden(false));
                                OverlayMessages.show(
                                    Component.translatable("ftbchunks.deathpoint_removed", wp.getDisplayName())
                                        .withStyle(ChatFormatting.YELLOW));
                            }
                        });
                }
            });
    }

    public static Optional<Waypoint> addWaypoint(String name, GlobalPos position, int color) {
        return FTBChunksAPI.clientApi()
            .getWaypointManager(position.dimension())
            .map(
                mgr -> mgr.addWaypointAt(position.pos(), name)
                    .setColor(color));
    }

    public MinimapRenderer getMinimapRenderer() {
        return minimapRenderer;
    }

    public InWorldIconRenderer getInWorldIconRenderer() {
        return inWorldIconRenderer;
    }

    public GeneralChunkData getGeneralChunkData() {
        return generalChunkData;
    }

    public LongRangePlayerTrackerClient getLongRangePlayerTracker() {
        return longRangePlayerTracker;
    }

    public RerenderTracker getRerenderTracker() {
        return rerenderTracker;
    }

    public static void openIconSettingsScreen() {
        new EntityIconSettingsScreen(true).openGuiLater();
    }

    public void markClientConfigDirty() {
        clientConfigSavePending = true;
    }
}
