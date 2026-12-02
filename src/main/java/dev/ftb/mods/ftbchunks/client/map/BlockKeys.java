package dev.ftb.mods.ftbchunks.client.map;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.util.ResourceLocation;

import org.jspecify.annotations.Nullable;

/// Map palette keys for 1.7.10 blocks. Upstream keys the palette by block id; a 1.7.10 block's look depends on its
/// metadata too (wool colours, wood types), so a key is `modid:name@meta` (`minecraft:wool@14`). Keys without `@`
/// (written by hand in colour files) mean every metadata value.
public final class BlockKeys {

    public static final ResourceLocation AIR = new ResourceLocation("minecraft", "air@0");

    private BlockKeys() {}

    public static ResourceLocation of(@Nullable Block block, int meta) {
        if (block == null || block == Blocks.air) {
            return AIR;
        }
        String name = Block.blockRegistry.getNameForObject(block);
        if (name == null) {
            return AIR;
        }
        int colon = name.indexOf(':');
        String domain = colon < 0 ? "minecraft" : name.substring(0, colon);
        String path = colon < 0 ? name : name.substring(colon + 1);
        return new ResourceLocation(domain, path + "@" + (meta & 15));
    }

    /// The registry name without the metadata, `modid:name`.
    public static String blockName(ResourceLocation key) {
        String path = key.getResourcePath();
        int at = path.indexOf('@');
        return key.getResourceDomain() + ":" + (at < 0 ? path : path.substring(0, at));
    }

    public static int meta(ResourceLocation key) {
        String path = key.getResourcePath();
        int at = path.indexOf('@');
        if (at < 0) {
            return 0;
        }
        try {
            return Integer.parseInt(path.substring(at + 1)) & 15;
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    public static Block block(ResourceLocation key) {
        Block block = Block.getBlockFromName(blockName(key));
        return block == null ? Blocks.air : block;
    }
}
