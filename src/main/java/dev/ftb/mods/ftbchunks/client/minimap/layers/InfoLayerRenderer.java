package dev.ftb.mods.ftbchunks.client.minimap.layers;

import dev.ftb.mods.ftbchunks.api.client.minimap.MinimapInfoComponent;
import dev.ftb.mods.ftbchunks.api.client.minimap.MinimapLayerRenderer;
import dev.ftb.mods.ftbchunks.api.client.minimap.MinimapRenderContext;
import dev.ftb.mods.ftbchunks.config.FTBChunksClientConfig;
import dev.ftb.mods.ftblibrary.modern.client.gui.Font;
import dev.ftb.mods.ftblibrary.modern.client.gui.GuiGraphics;

public enum InfoLayerRenderer implements MinimapLayerRenderer {

    INSTANCE;

    @Override
    public void extractLayer(GuiGraphics graphics, GuiGraphics.Pose poseStack, MinimapRenderContext ctx) {
        var fontScale = FTBChunksClientConfig.MINIMAP_FONT_SCALE.get()
            .floatValue();
        int yPos = FTBChunksClientConfig.TEXT_ABOVE_MINIMAP.get() ? -ctx.size() / 2 - ctx.componentsHeight()
            : ctx.size() / 2 + 1;

        for (MinimapInfoComponent component : ctx.components()) {
            if (component.shouldRender(ctx.componentContext())) {
                poseStack.pushMatrix();
                poseStack.translate(0, yPos);
                poseStack.scale(fontScale, fontScale);
                component.render(ctx.componentContext(), graphics, Font.get());
                poseStack.popMatrix();
                yPos += component.height(ctx.componentContext());
            }
        }
    }
}
