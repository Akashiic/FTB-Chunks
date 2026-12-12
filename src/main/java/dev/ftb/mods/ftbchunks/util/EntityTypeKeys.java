package dev.ftb.mods.ftbchunks.util;

import java.util.HashMap;
import java.util.Map;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityList;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.passive.EntityAmbientCreature;
import net.minecraft.entity.passive.EntityAnimal;
import net.minecraft.entity.passive.EntityWaterMob;
import net.minecraft.util.ResourceLocation;

import org.jspecify.annotations.Nullable;

import dev.ftb.mods.ftblibrary.icon.EntityIconLoader;

/// Entity types for the client config and icon screens. Upstream keys entity settings by entity type id
/// (`minecraft:zombie`); 1.7.10 has entity classes and names (`Zombie`, `modid.Name`), so a type is its class and
/// its key the modern-style id FTB Library makes from its name (`minecraft:zombie`, `modid:name`), so that the
/// same config keys work as upstream's for vanilla entities.
public final class EntityTypeKeys {

    private static Map<String, Class<? extends Entity>> byKey;

    private EntityTypeKeys() {}

    @Nullable
    public static String key(Class<? extends Entity> type) {
        ResourceLocation id = EntityIconLoader.modernId(type);
        return id == null ? null : id.toString();
    }

    @Nullable
    public static String key(Entity entity) {
        return key(entity.getClass());
    }

    /// The entity class for a key, or null if no registered entity has it.
    @Nullable
    @SuppressWarnings("unchecked")
    public static synchronized Class<? extends Entity> type(String key) {
        if (byKey == null) {
            byKey = new HashMap<>();
            for (Object o : EntityList.classToStringMapping.keySet()) {
                Class<? extends Entity> type = (Class<? extends Entity>) o;
                String k = key(type);
                if (k != null) {
                    byKey.putIfAbsent(k, type);
                }
            }
        }
        return byKey.get(key);
    }

    /// The translation key of the entity's name (upstream: `EntityType#getDescriptionId`).
    public static String descriptionId(Class<? extends Entity> type) {
        Object name = EntityList.classToStringMapping.get(type);
        return "entity." + name + ".name";
    }

    /// 1.7.10's spawn categories, as the classes decide them (upstream: `MobCategory`).
    public enum Category {

        MONSTER("monster"),
        CREATURE("creature"),
        AMBIENT("ambient"),
        WATER_CREATURE("water_creature"),
        MISC("misc");

        private final String name;

        Category(String name) {
            this.name = name;
        }

        public String getName() {
            return name;
        }

        public static Category of(Class<? extends Entity> type) {
            if (IMob.class.isAssignableFrom(type)) {
                return MONSTER;
            } else if (EntityAnimal.class.isAssignableFrom(type)) {
                return CREATURE;
            } else if (EntityAmbientCreature.class.isAssignableFrom(type)) {
                return AMBIENT;
            } else if (EntityWaterMob.class.isAssignableFrom(type)) {
                return WATER_CREATURE;
            }
            return MISC;
        }
    }
}
