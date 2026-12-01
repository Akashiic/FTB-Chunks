package dev.ftb.mods.ftbchunks.client.map.color;

import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.util.HashMap;

import javax.imageio.ImageIO;

import net.minecraft.client.Minecraft;

import org.jspecify.annotations.Nullable;

import dev.ftb.mods.ftbchunks.api.FTBChunksAPI;
import dev.ftb.mods.ftblibrary.icon.Color4I;
import dev.ftb.mods.ftblibrary.modern.util.Mth;

public class ColorUtils {

    private static Color4I @Nullable [] reducedColorPalette = null;
    private static Color4I @Nullable [] topographyPalette = null;
    private static Color4I @Nullable [][] lightMapPalette = null;
    private static final HashMap<Color4I, Color4I> reducedColorMap = new HashMap<>();

    /// Modern `NativeImage`s are ABGR in memory; the map images here are plain ARGB `int[]`s, which is what 1.7.10's
    /// `DynamicTexture` uploads, so the "native" format is ARGB and these are identities (kept for upstream's call
    /// sites).
    public static int convertToNative(int c) {
        return c;
    }

    public static int convertFromNative(int c) {
        return c;
    }

    /// An image from this mod's resources, or null.
    @Nullable
    private static BufferedImage readImage(String path) {
        try (InputStream stream = Minecraft.getMinecraft()
            .getResourceManager()
            .getResource(FTBChunksAPI.id(path))
            .getInputStream()) {
            return ImageIO.read(stream);
        } catch (Exception ignored) {
            return null;
        }
    }

    public static Color4I addBrightness(Color4I c, float f) {
        float r = c.redf() + f;
        float g = c.greenf() + f;
        float b = c.bluef() + f;

        int ri = Mth.clamp((int) (r * 255F), 0, 255);
        int gi = Mth.clamp((int) (g * 255F), 0, 255);
        int bi = Mth.clamp((int) (b * 255F), 0, 255);

        return Color4I.rgb(ri, gi, bi);
    }

    public static Color4I reduce(Color4I c) {
        if (reducedColorPalette == null) {
            reducedColorPalette = new Color4I[0];

            BufferedImage image = readImage("textures/reduced_color_palette.png");
            if (image != null) {
                int w = image.getWidth();
                int h = image.getHeight();

                reducedColorPalette = new Color4I[w * h];

                for (int x = 0; x < w; x++) {
                    for (int y = 0; y < h; y++) {
                        reducedColorPalette[x + y * w] = Color4I.rgb(image.getRGB(x, y) & 0xFFFFFF);
                    }
                }
            }
        }

        if (reducedColorPalette.length == 0) {
            return c;
        }

        return reducedColorMap.computeIfAbsent(c, col -> {
            int r = col.redi();
            int g = col.greeni();
            int b = col.bluei();
            long prevDist = Long.MAX_VALUE;
            Color4I colr = Color4I.BLACK;

            for (Color4I rcol : reducedColorPalette) {
                long dr = r - rcol.redi();
                long dg = g - rcol.greeni();
                long db = b - rcol.bluei();
                long d = dr * dr + dg * dg + db * db;

                if (d < prevDist) {
                    prevDist = d;
                    colr = rcol;
                }
            }

            return colr;
        });
    }

    public static Color4I[] getTopographyPalette() {
        if (topographyPalette == null) {
            topographyPalette = new Color4I[0];

            BufferedImage image = readImage("textures/topography_palette.png");
            if (image != null) {
                int w = image.getWidth();
                int h = image.getHeight();

                topographyPalette = new Color4I[w * h];

                for (int x = 0; x < w; x++) {
                    for (int y = 0; y < h; y++) {
                        topographyPalette[x + y * w] = Color4I.rgb(image.getRGB(x, y))
                            .withAlpha(255);
                    }
                }
            }
        }

        return topographyPalette;
    }

    public static Color4I[][] getLightMapPalette() {
        if (lightMapPalette == null) {
            lightMapPalette = new Color4I[0][0];

            BufferedImage image = readImage("textures/lightmap_palette.png");
            if (image != null) {
                int w = image.getWidth();
                int h = image.getHeight();

                lightMapPalette = new Color4I[w][h];

                for (int x = 0; x < w; x++) {
                    for (int y = 0; y < h; y++) {
                        lightMapPalette[x][y] = Color4I.rgb(image.getRGB(x, y))
                            .withAlpha(255);
                    }
                }
            }
        }

        return lightMapPalette;
    }

    public static void cleanup() {
        reducedColorMap.clear();
    }
}
