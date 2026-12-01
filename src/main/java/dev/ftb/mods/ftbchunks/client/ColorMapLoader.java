package dev.ftb.mods.ftbchunks.client;

import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import javax.imageio.ImageIO;

import net.minecraft.block.Block;
import net.minecraft.block.BlockFire;
import net.minecraft.block.BlockFlowerPot;
import net.minecraft.block.BlockGrass;
import net.minecraft.block.BlockLeavesBase;
import net.minecraft.block.BlockRailBase;
import net.minecraft.block.BlockVine;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.IResource;
import net.minecraft.client.resources.IResourceManager;
import net.minecraft.client.resources.IResourceManagerReloadListener;
import net.minecraft.init.Blocks;
import net.minecraft.util.IIcon;
import net.minecraft.util.ResourceLocation;

import org.jspecify.annotations.Nullable;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.stream.JsonReader;

import dev.ftb.mods.ftbchunks.FTBChunks;
import dev.ftb.mods.ftbchunks.client.map.BlockKeys;
import dev.ftb.mods.ftbchunks.client.map.color.BlockColor;
import dev.ftb.mods.ftbchunks.client.map.color.BlockColors;
import dev.ftb.mods.ftbchunks.client.map.color.CustomBlockColor;
import dev.ftb.mods.ftblibrary.icon.Color4I;

/// Block colours for the map: `ftbchunks_block_colors.json` from every resource domain, then defaults.
///
/// Upstream fills the defaults for every registered block up front from its map colour. A 1.7.10 block has 16
/// metadata values and many blocks of mods have a bland map colour (their material's), so here a colour is worked out
/// the first time a block and metadata pair is seen (from any thread; the result is cached):
/// <ol>
/// <li>an entry in a colour file, for `modid:name@meta`, then `modid:name`;</li>
/// <li>air and fire are ignored, grass takes the biome grass colour, leaves and vines the biome foliage colour, flower
/// pots and rails have fixed colours (as upstream);</li>
/// <li>a block whose map colour is "air" (glass, torches, buttons...) is ignored (as upstream);</li>
/// <li>vanilla blocks take their map colour; blocks of other mods the average colour of their top texture, tinted
/// with their render colour (falling back to the map colour if the texture can't be read).</li>
/// </ol>
public class ColorMapLoader implements IResourceManagerReloadListener {

    private static final String BLOCK_COLOR_FILE = "ftbchunks_block_colors.json";

    /// colour file entries: `modid:name@meta` or `modid:name` -> colour
    private static final Map<String, BlockColor> FILE_COLORS = new HashMap<>();
    /// resolved colours by block id << 4 | meta
    private static final Map<Integer, BlockColor> RESOLVED = new ConcurrentHashMap<>();

    @Override
    public void onResourceManagerReload(IResourceManager resourceManager) {
        Map<String, BlockColor> loaded = new HashMap<>();
        Gson gson = new Gson();

        for (Object nsObj : resourceManager.getResourceDomains()) {
            String namespace = (String) nsObj;
            List<?> resources;
            try {
                resources = resourceManager.getAllResources(new ResourceLocation(namespace, BLOCK_COLOR_FILE));
            } catch (Exception ignored) {
                continue; // no file in this domain
            }
            for (Object resObj : resources) {
                IResource resource = (IResource) resObj;
                try (Reader reader = new InputStreamReader(resource.getInputStream(), StandardCharsets.UTF_8)) {
                    JsonReader jsonReader = new JsonReader(reader);
                    jsonReader.setLenient(true);
                    JsonObject object = gson.fromJson(jsonReader, JsonObject.class);
                    if (object == null) {
                        continue;
                    }
                    for (Map.Entry<String, JsonElement> entry : object.entrySet()) {
                        String key = entry.getKey();
                        if (key.startsWith("#") || key.startsWith("_")) {
                            continue; // upstream tag entries (1.7.10 has no block tags), comments
                        }
                        String blockId = (key.indexOf(':') < 0 ? namespace + ":" + key : key).toLowerCase(Locale.ROOT);
                        JsonElement value = entry.getValue();
                        if (value.isJsonPrimitive()) {
                            BlockColor col = BlockColors.getFromType(value.getAsString());
                            if (col != null) {
                                loaded.put(blockId, col);
                            } else {
                                FTBChunks.LOGGER
                                    .error("Unknown color type {} -> {} in block colors", blockId, value.getAsString());
                            }
                        } else {
                            FTBChunks.LOGGER
                                .error("Bad Json element for {} in block colors (expected primitive)", blockId);
                        }
                    }
                } catch (Exception ex) {
                    FTBChunks.LOGGER.error(
                        "can't load {} from {}: {} / {}",
                        BLOCK_COLOR_FILE,
                        namespace,
                        ex.getClass(),
                        ex.getMessage());
                }
            }
        }

        synchronized (FILE_COLORS) {
            FILE_COLORS.clear();
            FILE_COLORS.putAll(loaded);
        }
        RESOLVED.clear();
        FTBChunks.LOGGER.debug("Loaded {} color entries from {} resource pack files", loaded.size(), BLOCK_COLOR_FILE);
    }

    /// The colour for a palette key (`modid:name@meta`).
    public static BlockColor getBlockColor(ResourceLocation key) {
        return getBlockColor(BlockKeys.block(key), BlockKeys.meta(key));
    }

    public static BlockColor getBlockColor(Block block, int meta) {
        if (block == null) {
            return BlockColors.IGNORED;
        }
        int id = Block.getIdFromBlock(block);
        return RESOLVED.computeIfAbsent((id << 4) | (meta & 15), k -> resolve(block, meta & 15));
    }

    private static BlockColor resolve(Block block, int meta) {
        String name = Block.blockRegistry.getNameForObject(block);
        if (name != null) {
            String n = name.toLowerCase(Locale.ROOT);
            synchronized (FILE_COLORS) {
                BlockColor fromFile = FILE_COLORS.get(n + "@" + meta);
                if (fromFile == null) {
                    fromFile = FILE_COLORS.get(n);
                }
                if (fromFile != null) {
                    return fromFile;
                }
            }
        }

        if (block == Blocks.air || block.getMaterial() == Material.air || block instanceof BlockFire) {
            return BlockColors.IGNORED;
        } else if (block instanceof BlockGrass) {
            return BlockColors.GRASS;
        } else if (block instanceof BlockLeavesBase || block instanceof BlockVine) {
            return BlockColors.FOLIAGE;
        } else if (block instanceof BlockFlowerPot) {
            return CustomBlockColor.FLOWER_POT;
        } else if (block instanceof BlockRailBase) {
            return CustomBlockColor.RAIL;
        }

        MapColor mapColor;
        try {
            mapColor = block.getMapColor(meta);
        } catch (Exception e) {
            mapColor = null;
        }
        if (mapColor == null || mapColor == MapColor.airColor) {
            return BlockColors.IGNORED;
        }

        boolean vanilla = name == null || name.startsWith("minecraft:");
        if (!vanilla) {
            Color4I fromTexture = averageTopTextureColor(block, meta);
            if (fromTexture != null) {
                return new CustomBlockColor(fromTexture);
            }
        }

        return CustomBlockColor.ofMapColor(mapColor);
    }

    /// The average colour of the block's top face texture (first animation frame, transparent pixels left out),
    /// multiplied by its render colour. Null if the texture can't be read.
    @Nullable
    private static Color4I averageTopTextureColor(Block block, int meta) {
        try {
            IIcon icon = block.getIcon(1, meta);
            if (icon == null) {
                return null;
            }
            String iconName = icon.getIconName();
            if (iconName == null || iconName.isEmpty() || "missingno".equals(iconName)) {
                return null;
            }
            int colon = iconName.indexOf(':');
            String domain = colon < 0 ? "minecraft" : iconName.substring(0, colon);
            String path = colon < 0 ? iconName : iconName.substring(colon + 1);
            ResourceLocation texture = new ResourceLocation(domain, "textures/blocks/" + path + ".png");

            BufferedImage image;
            try (InputStream in = Minecraft.getMinecraft()
                .getResourceManager()
                .getResource(texture)
                .getInputStream()) {
                image = ImageIO.read(in);
            }
            if (image == null) {
                return null;
            }

            int w = image.getWidth();
            int h = Math.min(image.getHeight(), w); // animated textures are frames stacked vertically
            long r = 0, g = 0, b = 0, weight = 0;
            for (int y = 0; y < h; y++) {
                for (int x = 0; x < w; x++) {
                    int argb = image.getRGB(x, y);
                    int a = (argb >>> 24) & 0xFF;
                    if (a < 16) {
                        continue;
                    }
                    r += (long) ((argb >> 16) & 0xFF) * a;
                    g += (long) ((argb >> 8) & 0xFF) * a;
                    b += (long) (argb & 0xFF) * a;
                    weight += a;
                }
            }
            if (weight == 0) {
                return null;
            }

            int tint = block.getRenderColor(meta) & 0xFFFFFF;
            int ri = (int) (r / weight) * ((tint >> 16) & 0xFF) / 255;
            int gi = (int) (g / weight) * ((tint >> 8) & 0xFF) / 255;
            int bi = (int) (b / weight) * (tint & 0xFF) / 255;
            return Color4I.rgb(ri, gi, bi);
        } catch (Throwable t) {
            // textures of mods may be anywhere (or generated): fall back to the map colour
            return null;
        }
    }
}
