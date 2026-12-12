package dev.ftb.mods.ftbchunks.client.minimap.components;

import net.minecraft.util.ResourceLocation;

import dev.ftb.mods.ftbchunks.api.FTBChunksAPI;
import dev.ftb.mods.ftbchunks.api.client.minimap.MinimapComponentContext;
import dev.ftb.mods.ftbchunks.api.client.minimap.MinimapInfoComponent;
import dev.ftb.mods.ftblibrary.modern.client.gui.Font;
import dev.ftb.mods.ftblibrary.modern.client.gui.GuiGraphics;
import dev.ftb.mods.ftblibrary.modern.util.Mth;

public class PlayerPosInfoComponent implements MinimapInfoComponent {

    public static final ResourceLocation ID = FTBChunksAPI.id("player_pos");

    @Override
    public ResourceLocation id() {
        return ID;
    }

    @Override
    public void render(MinimapComponentContext context, GuiGraphics graphics, Font font) {
        String text = Mth.floor(
            context.playerPos()
                .x())
            + " "
            + Mth.floor(
                context.playerPos()
                    .y())
            + " "
            + Mth.floor(
                context.playerPos()
                    .z());
        drawCenteredText(font, graphics, "minimap.info.ftbchunks.player_pos.title", text, 0);
    }
}
