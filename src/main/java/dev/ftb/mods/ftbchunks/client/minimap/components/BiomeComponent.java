package dev.ftb.mods.ftbchunks.client.minimap.components;

import dev.ftb.mods.ftbchunks.api.FTBChunksAPI;
import dev.ftb.mods.ftbchunks.api.client.minimap.MinimapComponentContext;
import dev.ftb.mods.ftbchunks.api.client.minimap.MinimapInfoComponent;
import dev.ftb.mods.ftblibrary.modern.client.gui.Font;
import dev.ftb.mods.ftblibrary.modern.client.gui.GuiGraphics;
import net.minecraft.core.Holder;
import dev.ftb.mods.ftblibrary.modern.network.chat.Component;
import net.minecraft.util.ResourceLocation;
import dev.ftb.mods.ftblibrary.modern.resources.ResourceKey;
import net.minecraft.world.level.biome.Biome;
import org.jspecify.annotations.Nullable;

public class BiomeComponent implements MinimapInfoComponent {
    public static final ResourceLocation ID = FTBChunksAPI.id("biome");

    @Nullable
    private ResourceKey<Biome> biomeKey;

    @Override
    public ResourceLocation id() {
        return ID;
    }

    @Override
    public void render(MinimapComponentContext context, GuiGraphics graphics, Font font) {
        if (biomeKey != null) {
            var biome = Component.translatable("biome." + biomeKey.identifier().getResourceDomain() + "." + biomeKey.identifier().getResourcePath());
            drawCenteredText(context.minecraft().font, graphics, "ftbchunks.minimap.biome", biome, 0);
        }
    }

    @Override
    public boolean shouldRender(MinimapComponentContext context) {
        Holder<Biome> biome = context.clientLevel().getBiome(context.clientPlayer().blockPosition());
        if (biome.unwrapKey().isPresent()) {
            biomeKey = biome.unwrapKey().get();
            return true;
        }

        return false;
    }
}
