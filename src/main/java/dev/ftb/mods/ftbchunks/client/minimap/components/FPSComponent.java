package dev.ftb.mods.ftbchunks.client.minimap.components;

import dev.ftb.mods.ftbchunks.client.FTBChunksClient;
import dev.ftb.mods.ftbchunks.api.FTBChunksAPI;
import dev.ftb.mods.ftbchunks.api.client.minimap.MinimapComponentContext;
import dev.ftb.mods.ftbchunks.api.client.minimap.MinimapInfoComponent;
import net.minecraft.client.Minecraft;
import dev.ftb.mods.ftblibrary.modern.client.gui.Font;
import dev.ftb.mods.ftblibrary.modern.client.gui.GuiGraphics;
import dev.ftb.mods.ftblibrary.modern.network.chat.Component;
import net.minecraft.util.ResourceLocation;

public class FPSComponent implements MinimapInfoComponent {

    public static final ResourceLocation ID = FTBChunksAPI.id("fps");

    public FPSComponent() {
        super();
    }

    @Override
    public ResourceLocation id() {
        return ID;
    }

    @Override
    public void render(MinimapComponentContext context, GuiGraphics graphics, Font font) {
        // note: not using the config-aware variant of drawCenteredText here
        // "FPS" label is short, and a bare FPS number doesn't have enough context to be meaningful
        drawCenteredText(Font.get(), graphics, Component.translatable("ftbchunks.fps", FTBChunksClient.getFps()), 0);
    }

}
