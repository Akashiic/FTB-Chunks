package dev.ftb.mods.ftbchunks.client;

import java.nio.FloatBuffer;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.player.EntityPlayer;

import org.joml.Matrix4f;
import org.joml.Vector4f;
import org.jspecify.annotations.Nullable;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;

import dev.ftb.mods.ftbchunks.api.client.icon.MapIcon;
import dev.ftb.mods.ftbchunks.api.client.icon.MapType;
import dev.ftb.mods.ftbchunks.client.map.MapDimension;
import dev.ftb.mods.ftbchunks.client.map.MapManager;
import dev.ftb.mods.ftbchunks.client.mapicon.InWorldMapIcon;
import dev.ftb.mods.ftbchunks.config.FTBChunksClientConfig;
import dev.ftb.mods.ftbchunks.config.FTBChunksWorldConfig;
import dev.ftb.mods.ftblibrary.client.util.ClientUtils;
import dev.ftb.mods.ftblibrary.math.MathUtils;
import dev.ftb.mods.ftblibrary.modern.client.DeltaTracker;
import dev.ftb.mods.ftblibrary.modern.client.Window;
import dev.ftb.mods.ftblibrary.modern.client.gui.GuiGraphics;
import dev.ftb.mods.ftblibrary.modern.util.Mth;
import dev.ftb.mods.ftblibrary.modern.world.phys.Vec3;

public class InWorldIconRenderer {

    private final List<InWorldMapIcon> inWorldMapIcons = new ArrayList<>();
    @Nullable
    private Vec3 cameraPos = null;
    @Nullable
    private Matrix4f combinedMatrix = null;

    public void renderInWorldIcons(GuiGraphics graphics, DeltaTracker tickDelta, Vec3 playerPos,
        Collection<MapIcon> miniMapIcons) {
        if (combinedMatrix == null || cameraPos == null) {
            return;
        }

        float halfScreenW = Window.get()
            .getGuiScaledWidth() / 2F;
        float halfScreenH = Window.get()
            .getGuiScaledHeight() / 2F;

        InWorldMapIcon focusedIcon = null;
        EntityPlayer player = ClientUtils.getClientPlayer();

        for (MapIcon icon : miniMapIcons) {
            Vec3 pos = icon.getPos(tickDelta.getGameTimeDeltaPartialTick(false));
            double playerDist = pos.distanceTo(playerPos);

            if (icon.isVisible(MapType.WORLD_ICON, playerDist, false)) {
                Vector4f v = new Vector4f(
                    (float) (pos.x - cameraPos.x),
                    (float) (pos.y - cameraPos.y),
                    (float) (pos.z - cameraPos.z),
                    1F);
                double lookAngle = Vec3.of(player.getLookVec())
                    .dot(new Vec3(v.x(), v.y(), v.z()).normalize());
                if (lookAngle > 0) { // icon in front of the player?
                    // transform the icon's camera-relative coords into clip space (-1.0 -> 1.0, -1.0 -> 1.0)
                    // (worldMatrix is a combination of the model/view and projection matrices)
                    combinedMatrix.transform(v);
                    v.div(v.w());
                    // get the actual screen coordinates
                    float ix = halfScreenW + v.x() * halfScreenW;
                    float iy = halfScreenH - v.y() * halfScreenH;
                    double mouseDist = MathUtils.dist(ix, iy, halfScreenW, halfScreenH);
                    InWorldMapIcon inWorldMapIcon = new InWorldMapIcon(icon, ix, iy, playerDist, mouseDist);

                    if (mouseDist <= 5D * FTBChunksClientConfig.WAYPOINT_FOCUS_DISTANCE.get()
                        && (focusedIcon == null || focusedIcon.distanceToMouse() > mouseDist)) {
                        focusedIcon = inWorldMapIcon;
                    }

                    inWorldMapIcons.add(inWorldMapIcon);
                }
            }
        }

        double fadeStart = FTBChunksClientConfig.WAYPOINT_DOT_FADE_DISTANCE.get();
        double fadeMin = fadeStart * 2D / 3D;

        for (InWorldMapIcon icon : inWorldMapIcons) {
            if (icon.distanceToPlayer() > fadeMin) {
                int iconAlpha = icon.distanceToPlayer() < fadeStart
                    ? (int) (255 * ((icon.distanceToPlayer() - fadeMin) / (fadeStart - fadeMin)))
                    : 255;

                float minSize = 0.25f;
                float maxSize = (float) (minSize * FTBChunksClientConfig.WAYPOINT_FOCUS_SCALE.get());
                if (iconAlpha > 0) {
                    float iconScale = Mth
                        .lerp((50f - Math.min((float) icon.distanceToMouse(), 50f)) / 50f, minSize, maxSize);
                    GuiGraphics.Pose poseStack = graphics.pose();
                    poseStack.pushMatrix();
                    poseStack.translate(icon.x(), icon.y());
                    poseStack.scale(iconScale, iconScale);
                    icon.icon()
                        .draw(MapType.WORLD_ICON, graphics, -8, -8, 16, 16, icon != focusedIcon, iconAlpha);
                    poseStack.popMatrix();
                }
            }
        }

        inWorldMapIcons.clear();
    }

    public void renderBeacons() {
        Minecraft mc = Minecraft.getMinecraft();

        if (!mc.gameSettings.hideGUI && mc.theWorld != null
            && mc.thePlayer != null
            && cameraPos != null
            && MapManager.getInstance()
                .isPresent()
            && MapDimension.getCurrent()
                .isPresent()
            && FTBChunksWorldConfig.playerHasMapStage(mc.thePlayer)) {
            WaypointBeaconRenderer.renderBeacons(mc, DeltaTracker.current(), cameraPos);
        }
    }

    /// Called during `RenderWorldLastEvent`: saves the camera position and the combined projection and view matrices
    /// for renderInWorldIcons() and renderBeacons(). (Upstream extracts them from the level render state.) In 1.7.10
    /// the
    /// world is drawn relative to `RenderManager.renderPos`, with the camera's rotation in the GL modelview matrix.
    public void captureCamera() {
        MATRIX_BUFFER.clear();
        GL11.glGetFloat(GL11.GL_PROJECTION_MATRIX, MATRIX_BUFFER);
        Matrix4f projection = new Matrix4f(MATRIX_BUFFER);
        MATRIX_BUFFER.clear();
        GL11.glGetFloat(GL11.GL_MODELVIEW_MATRIX, MATRIX_BUFFER);
        Matrix4f modelView = new Matrix4f(MATRIX_BUFFER);
        combinedMatrix = projection.mul(modelView);
        cameraPos = new Vec3(RenderManager.renderPosX, RenderManager.renderPosY, RenderManager.renderPosZ);
    }

    private static final FloatBuffer MATRIX_BUFFER = BufferUtils.createFloatBuffer(16);
}
