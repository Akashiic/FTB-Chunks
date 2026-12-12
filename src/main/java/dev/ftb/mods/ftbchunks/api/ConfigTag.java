package dev.ftb.mods.ftbchunks.api;

import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.function.Supplier;

import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityList;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraftforge.oredict.OreDictionary;

import org.jspecify.annotations.Nullable;

/**
 * What a modern {@code TagKey} is in FTB Chunks, for 1.7.10, which has no tags: a list of ids in the server config
 * ({@code ftbchunks-world.json5}, group {@code tags}). An entry is
 * <ul>
 * <li>a registry name, {@code minecraft:crafting_table}, {@code Waystones:waystone};</li>
 * <li>a registry name and a metadata/damage value, {@code minecraft:wool@14};</li>
 * <li>every block or item of a mod, {@code Waystones:*};</li>
 * <li>an ore dictionary name for blocks and items, {@code ore:chest};</li>
 * <li>for entities, the 1.7.10 entity name ({@code Enderman}, {@code modid.Name}, as {@code /summon} takes it), or
 * {@code modid:*} for every entity of a mod.</li>
 * </ul>
 * Names are compared ignoring case. The parsed list is rebuilt when the config changes ({@link #clearCaches()}).
 */
public abstract class ConfigTag {

    private static final Set<ConfigTag> ALL = new HashSet<>();

    private final String name;
    private final Supplier<? extends Iterable<String>> entries;
    @Nullable
    private Parsed parsed;

    protected ConfigTag(String name, Supplier<? extends Iterable<String>> entries) {
        this.name = name;
        this.entries = entries;
        synchronized (ALL) {
            ALL.add(this);
        }
    }

    public String name() {
        return name;
    }

    public static void clearCaches() {
        synchronized (ALL) {
            ALL.forEach(t -> t.parsed = null);
        }
    }

    protected Parsed parsed() {
        Parsed p = parsed;
        if (p == null) {
            p = new Parsed();
            for (String e : entries.get()) {
                String s = e.trim()
                    .toLowerCase(Locale.ROOT);
                if (s.isEmpty()) {
                    continue;
                }
                if (s.startsWith("ore:")) {
                    p.ores.add(s.substring(4));
                } else if (s.endsWith(":*")) {
                    p.mods.add(s.substring(0, s.length() - 2));
                } else {
                    p.ids.add(s);
                }
            }
            parsed = p;
        }
        return p;
    }

    protected static final class Parsed {

        final Set<String> ids = new HashSet<>();
        final Set<String> mods = new HashSet<>();
        final Set<String> ores = new HashSet<>();

        boolean isEmpty() {
            return ids.isEmpty() && mods.isEmpty() && ores.isEmpty();
        }

        boolean matchesName(@Nullable String registryName, int meta) {
            if (registryName == null) {
                return false;
            }
            String n = registryName.toLowerCase(Locale.ROOT);
            if (ids.contains(n) || ids.contains(n + "@" + meta)) {
                return true;
            }
            int colon = n.indexOf(':');
            return colon > 0 && mods.contains(n.substring(0, colon));
        }

        boolean matchesOre(@Nullable ItemStack stack) {
            if (ores.isEmpty() || stack == null || stack.getItem() == null) {
                return false;
            }
            for (int id : OreDictionary.getOreIDs(stack)) {
                if (ores.contains(
                    OreDictionary.getOreName(id)
                        .toLowerCase(Locale.ROOT))) {
                    return true;
                }
            }
            return false;
        }
    }

    /** Blocks, by registry name and metadata. */
    public static final class Blocks extends ConfigTag {

        public Blocks(String name, Supplier<? extends Iterable<String>> entries) {
            super(name, entries);
        }

        public boolean contains(Block block, int meta) {
            Parsed p = parsed();
            if (p.isEmpty() || block == null) {
                return false;
            }
            if (p.matchesName(Block.blockRegistry.getNameForObject(block), meta)) {
                return true;
            }
            Item item = Item.getItemFromBlock(block);
            return item != null && p.matchesOre(new ItemStack(item, 1, meta));
        }
    }

    /** Items, by registry name and damage. */
    public static final class Items extends ConfigTag {

        public Items(String name, Supplier<? extends Iterable<String>> entries) {
            super(name, entries);
        }

        public boolean contains(@Nullable ItemStack stack) {
            Parsed p = parsed();
            if (p.isEmpty() || stack == null || stack.getItem() == null) {
                return false;
            }
            return p.matchesName(Item.itemRegistry.getNameForObject(stack.getItem()), stack.getItemDamage())
                || p.matchesOre(stack);
        }
    }

    /** Entities, by 1.7.10 entity name ({@code EntityList}). */
    public static final class Entities extends ConfigTag {

        public Entities(String name, Supplier<? extends Iterable<String>> entries) {
            super(name, entries);
        }

        public boolean contains(@Nullable Entity entity) {
            Parsed p = parsed();
            if (p.isEmpty() || entity == null) {
                return false;
            }
            String id = EntityList.getEntityString(entity);
            if (id == null) {
                return false;
            }
            String n = id.toLowerCase(Locale.ROOT);
            if (p.ids.contains(n)) {
                return true;
            }
            // mod entities are registered as "<mod id>.<name>"
            int dot = n.indexOf('.');
            return dot > 0 && p.mods.contains(n.substring(0, dot));
        }
    }
}
