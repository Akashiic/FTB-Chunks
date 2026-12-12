package dev.ftb.mods.ftbchunks.client.mapicon;

import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;

import dev.ftb.mods.ftbchunks.config.FTBChunksClientConfig;
import dev.ftb.mods.ftbchunks.util.EntityTypeKeys;
import dev.ftb.mods.ftblibrary.icon.EntityIconLoader;
import dev.ftb.mods.ftblibrary.icon.EntityIconLoader.EntityIconSettings;

public class EntityIconUtils {

    public static boolean canTypeRender(Class<? extends Entity> type) {
        return !EntityPlayer.class.isAssignableFrom(type) && EntityIconLoader.getSettings(type)
            .isPresent();
    }

    public static boolean shouldEntityRender(Entity entity, EntityPlayer player) {
        if (!canTypeRender(entity.getClass()) || entity.isInvisibleToPlayer(player)) {
            return false;
        }

        String key = EntityTypeKeys.key(entity);
        return key != null && isIconEnabled(key, entity.getClass());
    }

    private static boolean isIconEnabled(String key, Class<? extends Entity> type) {
        if (!FTBChunksClientConfig.ENTITY_ICON.get()
            .containsKey(key)) {
            // entity not listed in the config (most likely a new mod was added) - get its defaults if possible
            EntityIconSettings settings = EntityIconLoader.getSettings(type)
                .orElse(EntityIconSettings.legacy());
            FTBChunksClientConfig.ENTITY_ICON.get()
                .put(key, settings.defaultEnabled());
            FTBChunksClientConfig.saveNeeded();
            return settings.defaultEnabled();
        } else {
            return FTBChunksClientConfig.ENTITY_ICON.get()
                .get(key);
        }
    }
}
