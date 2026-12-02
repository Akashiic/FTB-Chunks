package dev.ftb.mods.ftbchunks.client.map;

import java.util.Arrays;

/// What a modern `NativeImage` is for the map: a block of ARGB pixels, filled off-thread and uploaded into a
/// 1.7.10 `DynamicTexture` (whose pixel array is ARGB as well) on the render thread.
public final class MapImage {

    private final int width;
    private final int height;
    private final int[] pixels;

    public MapImage(int width, int height) {
        this.width = width;
        this.height = height;
        this.pixels = new int[width * height];
    }

    public int getWidth() {
        return width;
    }

    public int getHeight() {
        return height;
    }

    public void setPixel(int x, int y, int argb) {
        pixels[x + y * width] = argb;
    }

    public int getPixel(int x, int y) {
        return pixels[x + y * width];
    }

    public void fillRect(int x, int y, int w, int h, int argb) {
        if (x == 0 && y == 0 && w == width && h == height) {
            Arrays.fill(pixels, argb);
            return;
        }
        for (int py = y; py < y + h; py++) {
            Arrays.fill(pixels, x + py * width, x + w + py * width, argb);
        }
    }

    /// The pixels, ARGB, row by row (not a copy).
    public int[] pixels() {
        return pixels;
    }
}
