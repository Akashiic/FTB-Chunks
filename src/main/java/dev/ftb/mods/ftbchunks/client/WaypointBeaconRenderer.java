package dev.ftb.mods.ftbchunks.client;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.ResourceLocation;

import org.lwjgl.opengl.GL11;

import dev.ftb.mods.ftbchunks.api.FTBChunksAPI;
import dev.ftb.mods.ftbchunks.api.client.icon.WaypointIcon;
import dev.ftb.mods.ftbchunks.api.client.waypoint.Waypoint;
import dev.ftb.mods.ftbchunks.client.map.MapDimension;
import dev.ftb.mods.ftbchunks.client.map.MapManager;
import dev.ftb.mods.ftbchunks.client.mapicon.MapIconComparator;
import dev.ftb.mods.ftbchunks.config.FTBChunksClientConfig;
import dev.ftb.mods.ftblibrary.modern.client.DeltaTracker;
import dev.ftb.mods.ftblibrary.modern.world.level.Level;
import dev.ftb.mods.ftblibrary.modern.world.phys.Vec3;

/// Waypoint beams in the world. Upstream draws into the beacon beam render type; 1.7.10 draws the same two crossed
/// quads with the tessellator during `RenderWorldLastEvent`, the GL state set as vanilla's beacon beam (blended, no
/// lighting, no culling, full brightness, no depth writes).
public class WaypointBeaconRenderer {

    public static final ResourceLocation WAYPOINT_BEAM = FTBChunksAPI.id("textures/waypoint_beam.png");

    static void renderBeacons(Minecraft mc, DeltaTracker tickDelta, Vec3 cameraPos) {
        if (FTBChunksClientConfig.IN_WORLD_WAYPOINTS.get() && mc.thePlayer != null) {
            List<WaypointIcon> visibleWaypoints = findVisibleBeacons(mc.thePlayer, tickDelta);
            if (!visibleWaypoints.isEmpty()) {
                drawWaypointBeacons(mc, visibleWaypoints, cameraPos);
            }
        }
    }

    private static void drawWaypointBeacons(Minecraft mc, List<WaypointIcon> waypoints, Vec3 cameraPos) {
        float y1 = (float) (cameraPos.y + 30D);
        float y2 = y1 + 70F;
        int yMin = 0; // 1.7.10 worlds start at y = 0

        mc.getTextureManager()
            .bindTexture(WAYPOINT_BEAM);

        GL11.glPushMatrix();
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT);
        GL11.glTranslated(-cameraPos.x, -cameraPos.y, -cameraPos.z);
        GL11.glDisable(GL11.GL_LIGHTING);
        GL11.glDisable(GL11.GL_CULL_FACE);
        GL11.glDisable(GL11.GL_FOG);
        GL11.glEnable(GL11.GL_TEXTURE_2D);
        GL11.glEnable(GL11.GL_BLEND);
        OpenGlHelper.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE, 1, 0);
        GL11.glDepthMask(false);
        GL11.glDisable(GL11.GL_ALPHA_TEST);
        OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240F, 240F);

        Tessellator t = Tessellator.instance;
        t.startDrawingQuads();
        for (WaypointIcon waypoint : waypoints) {
            drawWaypointBeacon(t, cameraPos, y1, y2, yMin, waypoint);
        }
        t.draw();

        GL11.glDepthMask(true);
        GL11.glPopAttrib();
        GL11.glPopMatrix();
        GL11.glColor4f(1F, 1F, 1F, 1F);
    }

    private static void drawWaypointBeacon(Tessellator t, Vec3 cameraPos, float y1, float y2, int yMin,
        WaypointIcon waypoint) {
        Vec3 pos = waypoint.getPos(1f);
        int alpha = waypoint.getAlpha();
        double angle = Math.atan2(cameraPos.z - pos.z, cameraPos.x - pos.x);

        int r = waypoint.getColor()
            .redi();
        int g = waypoint.getColor()
            .greeni();
        int b = waypoint.getColor()
            .bluei();

        // the quad faces the camera: a horizontal segment across the beam, turned by the camera angle
        // (upstream: a rotation of -angle - 135 degrees about Y of the points (-s, s) and (s, -s))
        double rot = -angle - Math.toRadians(135D);
        double s = 0.6D;
        double cos = Math.cos(rot);
        double sin = Math.sin(rot);
        // Y rotation of (x, z) = (-s, s) and (s, -s)
        double ax = pos.x + (-s * cos + s * sin);
        double az = pos.z + (s * sin + s * cos);
        double bx = pos.x + (s * cos - s * sin);
        double bz = pos.z + (-s * sin - s * cos);

        t.setColorRGBA(r, g, b, alpha);
        t.addVertexWithUV(ax, yMin, az, 0F, 1F);
        t.addVertexWithUV(ax, y1, az, 0F, 0F);
        t.addVertexWithUV(bx, y1, bz, 1F, 0F);
        t.addVertexWithUV(bx, yMin, bz, 1F, 1F);

        t.setColorRGBA(r, g, b, alpha);
        t.addVertexWithUV(ax, y1, az, 0F, 1F);
        t.setColorRGBA(r, g, b, 0);
        t.addVertexWithUV(ax, y2, az, 0F, 0F);
        t.addVertexWithUV(bx, y2, bz, 1F, 0F);
        t.setColorRGBA(r, g, b, alpha);
        t.addVertexWithUV(bx, y1, bz, 1F, 1F);
    }

    private static List<WaypointIcon> findVisibleBeacons(EntityPlayer player, DeltaTracker tickDelta) {
        return MapManager.getInstance()
            .map(manager -> {
                List<WaypointIcon> visibleWaypoints = new ArrayList<>();

                double fadeOutDistance = FTBChunksClientConfig.WAYPOINT_BEACON_FADE_DISTANCE.get();
                double fadeOutDistanceP = fadeOutDistance * 2D / 3D;

                MapDimension dim = manager.getDimension(Level.dimension(player.worldObj));
                for (Waypoint waypoint : dim.getWaypointManager()) {
                    if (!waypoint.isHidden()) {
                        double distance = Math.sqrt(waypoint.getDistanceSq(player));

                        if (distance > fadeOutDistanceP
                            && distance <= FTBChunksClientConfig.WAYPOINT_MAX_DISTANCE.get()) {
                            int alpha = distance < fadeOutDistance
                                ? (int) (150 * ((distance - fadeOutDistanceP) / (fadeOutDistance - fadeOutDistanceP)))
                                : 150;
                            if (alpha > 0) {
                                waypoint.getMapIcon()
                                    .ifPresent(icon -> {
                                        icon.setAlpha(alpha);
                                        visibleWaypoints.add(icon);
                                    });
                            }
                        }
                    }
                }

                visibleWaypoints
                    .sort(new MapIconComparator(Vec3.position(player), tickDelta.getGameTimeDeltaPartialTick(false)));

                return visibleWaypoints;
            })
            .orElse(new ArrayList<>());
    }
}
