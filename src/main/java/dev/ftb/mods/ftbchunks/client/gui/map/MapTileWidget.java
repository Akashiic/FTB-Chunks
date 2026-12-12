package dev.ftb.mods.ftbchunks.client.gui.map;

import dev.ftb.mods.ftbchunks.client.map.MapRegion;
import dev.ftb.mods.ftblibrary.client.gui.theme.Theme;
import dev.ftb.mods.ftblibrary.client.gui.widget.Widget;
import dev.ftb.mods.ftblibrary.icon.Color4I;
import dev.ftb.mods.ftblibrary.modern.client.gui.GuiGraphics;

public class MapTileWidget extends Widget {

    public final MapRegion region;

    public MapTileWidget(RegionMapPanel panel, MapRegion region) {
        super(panel);
        this.region = region;
    }

    @Override
    public DrawLayer getDrawLayer() {
        return DrawLayer.BACKGROUND;
    }

    @Override
    public void draw(GuiGraphics graphics, Theme theme, int x, int y, int w, int h) {
        var regionTexture = region.regionTexture()
            .getTextureID();
        if (regionTexture == null) {
            return;
        }

        graphics.blit(regionTexture, x, y, x + w, y + h, 0F, 1F, 0F, 1F, Color4I.WHITE.rgba());
    }
}
