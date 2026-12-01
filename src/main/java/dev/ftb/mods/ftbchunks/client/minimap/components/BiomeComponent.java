package dev.ftb.mods.ftbchunks.client.minimap.components;

import net.minecraft.util.MathHelper;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.biome.BiomeGenBase;

import org.jspecify.annotations.Nullable;

import dev.ftb.mods.ftbchunks.api.FTBChunksAPI;
import dev.ftb.mods.ftbchunks.api.client.minimap.MinimapComponentContext;
import dev.ftb.mods.ftbchunks.api.client.minimap.MinimapInfoComponent;
import dev.ftb.mods.ftblibrary.modern.client.gui.Font;
import dev.ftb.mods.ftblibrary.modern.client.gui.GuiGraphics;
import dev.ftb.mods.ftblibrary.modern.network.chat.Component;

public class BiomeComponent implements MinimapInfoComponent {

    public static final ResourceLocation ID = FTBChunksAPI.id("biome");

    // 1.7.10 biomes have a name, not a translation key
    @Nullable
    private String biomeName;

    @Override
    public ResourceLocation id() {
        return ID;
    }

    @Override
    public void render(MinimapComponentContext context, GuiGraphics graphics, Font font) {
        if (biomeName != null) {
            var biome = Component.literal(biomeName);
            drawCenteredText(Font.get(), graphics, "ftbchunks.minimap.biome", biome, 0);
        }
    }

    @Override
    public boolean shouldRender(MinimapComponentContext context) {
        int x = MathHelper.floor_double(context.clientPlayer().posX);
        int z = MathHelper.floor_double(context.clientPlayer().posZ);
        BiomeGenBase biome = context.clientLevel()
            .getBiomeGenForCoords(x, z);
        if (biome != null && biome.biomeName != null) {
            biomeName = biome.biomeName;
            return true;
        }

        return false;
    }
}
