package dev.ftb.mods.ftbchunks.api.client.minimap;

import java.util.Set;

import net.minecraft.client.Minecraft;
import net.minecraft.util.ResourceLocation;

import dev.ftb.mods.ftbchunks.config.FTBChunksClientConfig;
import dev.ftb.mods.ftblibrary.modern.client.gui.Font;
import dev.ftb.mods.ftblibrary.modern.client.gui.GuiGraphics;
import dev.ftb.mods.ftblibrary.modern.network.chat.Component;

/// An entry point for developers to create custom minimap info components.
///
/// Instances of this can be registered via
/// [dev.ftb.mods.ftbchunks.api.client.FTBChunksClientAPI#registerMinimapComponent(dev.ftb.mods.ftbchunks.api.client.minimap.MinimapInfoComponent)]
public interface MinimapInfoComponent {

    /// The ID of this component.
    ResourceLocation id();

    /// Render your component here, the [com.mojang.blaze3d.vertex.PoseStack] will already be scaled and
    /// translated to the correct position (centered by default). We do not provide an X and Y position as
    /// 0, 0 is the center of the correct location. Use 0, 0 as the center of the component and
    /// [#height(MinimapComponentContext)]
    /// to allocate the correct height for the component.
    ///
    /// @param context The minimap context
    /// @param graphics The graphics object see [GuiGraphics]
    /// @param font The font object
    void render(MinimapComponentContext context, GuiGraphics graphics, Font font);

    /// Set of Info [TranslatedOption] that are used to configure options for rendering the waypoint
    /// this is exposed in the right click action of Minimap Info GUI
    /// @return the set of [TranslatedOption].
    default Set<TranslatedOption> getConfigComponents() {
        return Set.of();
    }

    /// The height of the component is used to allocate the correct space for the component. Failure to return the
    /// correct
    /// height will result in the component overlapping with other components.
    ///
    /// @param context The minimap context
    /// @return The height of the component
    default int height(MinimapComponentContext context) {
        return computeLineHeight(context.minecraft(), 1);
    }

    /// Checked on each render frame to determine if the height for the component should be allocated
    default boolean shouldRender(MinimapComponentContext context) {
        return true;
    }

    /// Helper method to compute the height of a text component whilst taking into account the font scale
    default int computeLineHeight(Minecraft minecraft, int lines) {
        final float fontScale = FTBChunksClientConfig.MINIMAP_FONT_SCALE.get()
            .floatValue();
        return (int) ((minecraft.fontRenderer.FONT_HEIGHT + 1) * lines * fontScale);
    }

    /// Helper method to draw centered text without the need to calculate the width of the text
    default void drawCenteredText(Font font, GuiGraphics graphics, Component text, int y) {
        int textWidth = font.width(text.getVisualOrderText());
        graphics.text(font, text, -textWidth / 2, y, 0xFFFFFFFF, true);
    }

    /// Draw centered text, with or without preceding label, depending on client config
    /// See also [#drawCenteredText(Font, GuiGraphics, Component, int)]
    default void drawCenteredText(Font font, GuiGraphics graphics, String translationKey, Component text, int y) {
        if (FTBChunksClientConfig.MINIMAP_INFO_LABELS.get()) {
            drawCenteredText(font, graphics, Component.translatable(translationKey, text), y);
        } else {
            drawCenteredText(font, graphics, text, y);
        }
    }

    /// See [#drawCenteredText(Font, GuiGraphics, String, Component, int)]
    default void drawCenteredText(Font font, GuiGraphics graphics, String translationKey, String text, int y) {
        drawCenteredText(font, graphics, translationKey, Component.literal(text), y);
    }

    /// @return display name render in the Minimap Info Settings GUI
    default Component displayName() {
        return Component
            .translatable("minimap.info." + id().getResourceDomain() + "." + id().getResourcePath() + ".title");
    }

    /// @return hover texted displayed render in the Minimap Info Settings GUI
    default Component description() {
        return Component
            .translatable("minimap.info." + id().getResourceDomain() + "." + id().getResourcePath() + ".description");
    }

    /// @return whether label prefixes should be included on info text lines
    default boolean showLabels() {
        return FTBChunksClientConfig.MINIMAP_INFO_LABELS.get();
    }
}
