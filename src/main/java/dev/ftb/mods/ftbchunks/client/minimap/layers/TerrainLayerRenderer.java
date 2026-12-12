package dev.ftb.mods.ftbchunks.client.minimap.layers;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.util.ResourceLocation;

import org.lwjgl.opengl.GL11;

import dev.ftb.mods.ftbchunks.FTBChunks;
import dev.ftb.mods.ftbchunks.api.FTBChunksAPI;
import dev.ftb.mods.ftbchunks.api.client.minimap.MinimapLayerRenderer;
import dev.ftb.mods.ftbchunks.api.client.minimap.MinimapRenderContext;
import dev.ftb.mods.ftbchunks.client.minimap.MinimapRegionCutoutTexture;
import dev.ftb.mods.ftbchunks.config.FTBChunksClientConfig;
import dev.ftb.mods.ftblibrary.math.MathUtils;
import dev.ftb.mods.ftblibrary.modern.client.gui.GuiGraphics;
import dev.ftb.mods.ftblibrary.modern.util.Mth;

/// The map itself. Upstream draws a round minimap with a mask texture and a shader; 1.7.10 has neither, so the
/// round minimap is a fan of triangles on a circle, the texture coordinates spread over the same square of the
/// cutout texture (the mask texture's circle, drawn exactly).
public enum TerrainLayerRenderer implements MinimapLayerRenderer {

    INSTANCE;

    public static final ResourceLocation CIRCLE_MASK = FTBChunksAPI.id("textures/circle_mask.png");
    public static final ResourceLocation CIRCLE_BORDER = FTBChunksAPI.id("textures/circle_border.png");
    public static final ResourceLocation SQUARE_BORDER = FTBChunksAPI.id("textures/square_border.png");

    private static final int CIRCLE_SEGMENTS = 96;

    @Override
    public void extractLayer(GuiGraphics graphics, GuiGraphics.Pose poseStack, MinimapRenderContext ctx) {
        poseStack.pushMatrix();

        poseStack.rotate(ctx.rotation() + Mth.PI);
        poseStack.translate(-ctx.size() / 2f, -ctx.size() / 2f);

        // draw the terrain background
        drawTerrain(ctx);

        // draw the map border
        var borderId = FTBChunksClientConfig.SQUARE_MINIMAP.get() ? SQUARE_BORDER : CIRCLE_BORDER;
        graphics.blit(borderId, 0, 0, ctx.size(), ctx.size(), 0F, 1F, 0F, 1F, 0xFFFFFFFF);

        poseStack.popMatrix();
    }

    private void drawTerrain(MinimapRenderContext ctx) {
        float offX = 0.5F + (float) ((MathUtils.mod(
            ctx.playerPos()
                .x(),
            16D) / 16D - 0.5D) / (double) FTBChunks.TILES);
        float offZ = 0.5F + (float) ((MathUtils.mod(
            ctx.playerPos()
                .z(),
            16D) / 16D - 0.5D) / (double) FTBChunks.TILES);
        float zws = 2F / (FTBChunks.TILES * ctx.zoom());

        float u0 = offX - zws;
        float u1 = offX + zws;
        float v0 = offZ - zws;
        float v1 = offZ + zws;

        int alpha = FTBChunksClientConfig.MINIMAP_ALPHA.get();
        int size = ctx.size();

        Minecraft.getMinecraft()
            .getTextureManager()
            .bindTexture(MinimapRegionCutoutTexture.ID);
        GL11.glEnable(GL11.GL_TEXTURE_2D);
        GL11.glEnable(GL11.GL_BLEND);
        OpenGlHelper.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, 1, 0);
        GL11.glDisable(GL11.GL_ALPHA_TEST);
        GL11.glColor4f(1F, 1F, 1F, alpha / 255F);

        Tessellator t = Tessellator.instance;
        if (FTBChunksClientConfig.SQUARE_MINIMAP.get()) {
            t.startDrawingQuads();
            t.addVertexWithUV(0, size, 0, u0, v1);
            t.addVertexWithUV(size, size, 0, u1, v1);
            t.addVertexWithUV(size, 0, 0, u1, v0);
            t.addVertexWithUV(0, 0, 0, u0, v0);
            t.draw();
        } else {
            float half = size / 2F;
            float uc = (u0 + u1) / 2F;
            float vc = (v0 + v1) / 2F;
            float du = (u1 - u0) / 2F;
            float dv = (v1 - v0) / 2F;
            t.startDrawing(GL11.GL_TRIANGLE_FAN);
            t.addVertexWithUV(half, half, 0, uc, vc);
            for (int i = CIRCLE_SEGMENTS; i >= 0; i--) {
                double a = i * Math.PI * 2D / CIRCLE_SEGMENTS;
                double cos = Math.cos(a);
                double sin = Math.sin(a);
                t.addVertexWithUV(half + cos * half, half + sin * half, 0, uc + cos * du, vc + sin * dv);
            }
            t.draw();
        }

        GL11.glEnable(GL11.GL_ALPHA_TEST);
        GL11.glColor4f(1F, 1F, 1F, 1F);
    }
}
