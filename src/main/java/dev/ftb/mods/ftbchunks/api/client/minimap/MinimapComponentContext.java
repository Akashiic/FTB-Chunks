package dev.ftb.mods.ftbchunks.api.client.minimap;

import dev.ftb.mods.ftbchunks.client.map.MapDimension;
import dev.ftb.mods.ftblibrary.math.XZ;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.player.EntityPlayer;
import dev.ftb.mods.ftblibrary.modern.world.level.Level;
import dev.ftb.mods.ftblibrary.modern.world.phys.Vec3;

import java.util.Map;
import java.util.Objects;

/// Minimal context for Minimap Info Components
///
/// @param mapDimension The dimension of the players location
/// @param mapChunksPos The chunk for the players location
/// @param playerPos the players pos
/// @param infoSettings raw settings for this component
public record MinimapComponentContext(
   MapDimension mapDimension,
   XZ mapChunksPos,
   Vec3 playerPos,
   Map<String, String> infoSettings
) {
    public String getSetting(MinimapInfoComponent infoComponent) {
        return infoSettings.getOrDefault(infoComponent.id().toString(), "");
    }

    public Level clientLevel() {
        return Objects.requireNonNull(minecraft().level);
    }

    public EntityPlayer clientPlayer() {
        return Objects.requireNonNull(minecraft().player);
    }

    public Minecraft minecraft() {
        return Minecraft.getMinecraft();
    }
}
