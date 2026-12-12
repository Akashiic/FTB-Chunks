package dev.ftb.mods.ftbchunks.client;

import java.nio.ByteBuffer;
import java.util.Collection;
import java.util.Date;
import java.util.UUID;

import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.shader.Framebuffer;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;

import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;

import dev.ftb.mods.ftbchunks.FTBChunks;
import dev.ftb.mods.ftbchunks.client.map.BlockKeys;
import dev.ftb.mods.ftbchunks.client.map.ChunkUpdateTask;
import dev.ftb.mods.ftbchunks.client.map.MapDimension;
import dev.ftb.mods.ftbchunks.client.map.MapManager;
import dev.ftb.mods.ftbchunks.client.map.RegionSyncKey;
import dev.ftb.mods.ftbchunks.client.map.UpdateChunkFromServerTask;
import dev.ftb.mods.ftbchunks.client.map.WaypointImpl;
import dev.ftb.mods.ftbchunks.client.map.WaypointType;
import dev.ftb.mods.ftbchunks.config.FTBChunksClientConfig;
import dev.ftb.mods.ftbchunks.config.FTBChunksWorldConfig;
import dev.ftb.mods.ftbchunks.data.ChunkSyncInfo;
import dev.ftb.mods.ftbchunks.net.LoginDataPacket;
import dev.ftb.mods.ftbchunks.net.MapWorldPacket;
import dev.ftb.mods.ftbchunks.net.PartialPackets;
import dev.ftb.mods.ftblibrary.client.util.ClientUtils;
import dev.ftb.mods.ftblibrary.modern.ChatFormatting;
import dev.ftb.mods.ftblibrary.modern.core.BlockPos;
import dev.ftb.mods.ftblibrary.modern.core.GlobalPos;
import dev.ftb.mods.ftblibrary.modern.network.chat.ClickEvent;
import dev.ftb.mods.ftblibrary.modern.network.chat.Component;
import dev.ftb.mods.ftblibrary.modern.network.chat.HoverEvent;
import dev.ftb.mods.ftblibrary.modern.network.chat.Style;
import dev.ftb.mods.ftblibrary.modern.resources.ResourceKey;
import dev.ftb.mods.ftblibrary.modern.server.ServerCompat;
import dev.ftb.mods.ftblibrary.modern.world.level.ChunkPos;
import dev.ftb.mods.ftblibrary.modern.world.level.Level;
import it.unimi.dsi.fastutil.longs.Long2IntMap;

public class FTBChunksClientNet {

    public static void handleSendChunkPacket(ResourceKey<Level> dimId, UUID teamId,
        Collection<ChunkSyncInfo> chunkSyncInfoList) {
        MapManager.getInstance()
            .ifPresent(manager -> {
                MapDimension dimension = manager.getDimension(dimId);
                Date now = new Date();
                chunkSyncInfoList.forEach(
                    chunkSyncInfo -> ClientTaskQueue
                        .queue(new UpdateChunkFromServerTask(dimension, chunkSyncInfo, teamId, now)));
            });
    }

    public static void handleSyncRegionFromServer(RegionSyncKey key, int offset, int total, byte[] data) {
        PartialPackets.REGION.read(key, offset, total, data);
    }

    public static void handlePlayerDeathPacket(GlobalPos pos, int deathNumber) {
        if (FTBChunksClientConfig.DEATH_WAYPOINTS.get()
            && FTBChunksWorldConfig.playerHasMapStage(ClientUtils.getClientPlayer())) {
            MapManager.getInstance()
                .ifPresent(manager -> {
                    MapDimension dimension = manager.getDimension(pos.dimension());
                    for (WaypointImpl w : dimension.getWaypointManager()) {
                        if (w.isDeathpoint()) {
                            w.setHidden(true);
                            w.refreshIcon();
                        }
                    }

                    WaypointImpl deathPoint = new WaypointImpl(WaypointType.DEATH, dimension, pos.pos())
                        .setName("Death #" + deathNumber)
                        .setColor(0xFF0000);
                    dimension.getWaypointManager()
                        .add(deathPoint);
                });
        }
    }

    public static void handleBlockColorRequestPacket() {
        Minecraft mc = Minecraft.getMinecraft();

        mc.func_152344_a(() -> { // addScheduledTask
            mc.displayGuiScreen(null);

            new Thread(() -> {
                try {
                    Thread.sleep(50L);
                } catch (InterruptedException e) {
                    e.printStackTrace();
                }

                mc.func_152344_a(() -> {
                    MovingObjectPosition hitResult = mc.objectMouseOver;
                    if (hitResult != null && hitResult.typeOfHit == MovingObjectPosition.MovingObjectType.BLOCK
                        && mc.theWorld != null
                        && mc.thePlayer != null) {
                        Block block = mc.theWorld.getBlock(hitResult.blockX, hitResult.blockY, hitResult.blockZ);
                        int meta = mc.theWorld.getBlockMetadata(hitResult.blockX, hitResult.blockY, hitResult.blockZ);
                        ResourceLocation id = BlockKeys.of(block, meta);
                        // upstream reads a screenshot; here one pixel of the last frame, a little up and left of the
                        // crosshair (GL rows count from the bottom)
                        int scale = new ScaledResolution(mc, mc.displayWidth, mc.displayHeight).getScaleFactor();
                        int col = readFramePixel(mc, mc.displayWidth / 2 - 2 * scale, mc.displayHeight / 2 + 2 * scale);
                        String s = String.format("\"%s\": \"#%06X\"", id.getResourcePath(), col & 0xFFFFFF);
                        ServerCompat.sendSystemMessage(
                            mc.thePlayer,
                            Component.literal(id.getResourceDomain() + " - " + s)
                                .withStyle(
                                    Style.EMPTY.applyFormat(ChatFormatting.GOLD)
                                        .withClickEvent(new ClickEvent.CopyToClipboard(s))
                                        .withHoverEvent(new HoverEvent.ShowText(Component.literal("Click to copy")))));
                    }
                });
            }, "Color getter").start();
        });
    }

    private static int readFramePixel(Minecraft mc, int x, int y) {
        ByteBuffer buf = BufferUtils.createByteBuffer(4);
        Framebuffer fb = mc.getFramebuffer();
        boolean useFb = OpenGlHelper.isFramebufferEnabled() && fb != null;
        if (useFb) {
            fb.bindFramebuffer(false);
        }
        GL11.glReadPixels(x, y, 1, 1, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, buf);
        if (useFb) {
            fb.unbindFramebuffer();
        }
        return ((buf.get(0) & 0xFF) << 16) | ((buf.get(1) & 0xFF) << 8) | (buf.get(2) & 0xFF);
    }

    public static void handleLoadedChunkViewPacket(ResourceKey<Level> dimension, Long2IntMap chunks) {
        MapManager.getInstance()
            .ifPresent(manager -> {
                manager.getDimension(dimension)
                    .updateLoadedChunkView(chunks);
                manager.updateAllRegions(false);
            });
    }

    public static void handleLoginDataPacket(LoginDataPacket login) {
        FTBChunks.LOGGER
            .info("Loading FTB Chunks client data for server {} and world {}", login.serverId(), login.worldId());
        MapManager.startUp(login.serverId(), login.worldId(), login.dimension());
        resetMapView();
        ChunkUpdateTask.init();
    }

    public static void handleJoinGame() {
        // A proxy can start another play session without a Forge disconnect, including a lobby without Chunks.
        MapManager.shutdown();
        resetMapView();
    }

    public static void handleRespawn() {
        MapManager.getInstance()
            .ifPresent(MapManager::beginRespawn);
        resetMapView();
    }

    public static void handleMapWorld(MapWorldPacket message) {
        MapManager.getInstance()
            .filter(
                manager -> manager.getServerId()
                    .equals(message.serverId()))
            .ifPresent(manager -> {
                if (!manager.isAwaitingWorld()) {
                    resetMapView();
                }
                manager.setMapWorld(message.dimension(), message.worldId());
            });
    }

    private static void resetMapView() {
        FTBChunksClient client = FTBChunksClient.INSTANCE;
        client.getRerenderTracker()
            .clear();
        client.getLongRangePlayerTracker()
            .clear();
        client.getMinimapRenderer()
            .getMapIcons()
            .clear();
        client.getMinimapRenderer()
            .refreshIcons();
        client.getMinimapRenderer()
            .requestTextureRefresh();
    }

    // Vanilla packet hooks (NetHandlerPlayClientMixin). 1.7.10 sends whole chunks (S21, S26), several blocks of one
    // chunk (S22: the chunk's columns are rescanned) and single blocks (S23).

    public static void handleChunkLoaded(int chunkX, int chunkZ) {
        World level = Minecraft.getMinecraft().theWorld;
        if (level != null && level.getChunkProvider()
            .chunkExists(chunkX, chunkZ)) {
            FTBChunksClient.INSTANCE.getRerenderTracker()
                .requestRerender(new ChunkPos(chunkX, chunkZ));
        }
    }

    public static void handleBlocksChanged(int chunkX, int chunkZ) {
        handleChunkLoaded(chunkX, chunkZ);
    }

    public static void handleBlockChanged(int x, int y, int z) {
        FTBChunksClient.INSTANCE.getRerenderTracker()
            .requestRerender(new BlockPos(x, y, z));
    }
}
