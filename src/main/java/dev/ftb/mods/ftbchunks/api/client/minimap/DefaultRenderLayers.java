package dev.ftb.mods.ftbchunks.api.client.minimap;

import dev.ftb.mods.ftbchunks.api.FTBChunksAPI;
import dev.ftb.mods.ftbchunks.api.client.event.AddMinimapLayerEvent;
import net.minecraft.util.ResourceLocation;

/// All the built-in minimap layer render IDs. You can use these to order against when adding custom layers via the
/// [AddMinimapLayerEvent].
///
/// Note that adding a layer renderer before the `TERRAIN` layer (the first built-in layer) will probably result
/// in your layer being hidden by that layer!
public class DefaultRenderLayers {
    public static final ResourceLocation TERRAIN = FTBChunksAPI.id("terrain");
    public static final ResourceLocation CROSSHAIRS = FTBChunksAPI.id("crosshairs");
    public static final ResourceLocation COMPASS = FTBChunksAPI.id("compass");
    public static final ResourceLocation ICONS = FTBChunksAPI.id("icons");
    public static final ResourceLocation PLAYER = FTBChunksAPI.id("player");
    public static final ResourceLocation INFO = FTBChunksAPI.id("info");
}
