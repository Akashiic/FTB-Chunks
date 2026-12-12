package dev.ftb.mods.ftbchunks.api;

import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemFood;
import net.minecraft.item.ItemPotion;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;

import org.jspecify.annotations.Nullable;

import dev.ftb.mods.ftblibrary.modern.core.BlockPos;
import dev.ftb.mods.ftblibrary.modern.world.InteractionHand;

@FunctionalInterface
public interface Protection {

    /// Get the protection policy for a specific action
    ///
    /// @param player player doing the action
    /// @param pos blockpos at which the action occurs
    /// @param hand the hand the player is using
    /// @param chunk the claimed chunk in which the action is occurring, or null if not in a claimed chunk
    /// @param entity the entity being acted on, if any
    ///
    /// @return the protection policy
    ProtectionPolicy getProtectionPolicy(EntityPlayerMP player, BlockPos pos, InteractionHand hand,
        @Nullable ClaimedChunk chunk, @Nullable Entity entity);

    /** Forge can reuse a fake player across worlds. Block policies need the actual event world. */
    @FunctionalInterface
    interface WorldAware extends Protection {

        ProtectionPolicy getProtectionPolicy(World world, EntityPlayerMP player, BlockPos pos, InteractionHand hand,
            @Nullable ClaimedChunk chunk, @Nullable Entity entity);

        @Override
        default ProtectionPolicy getProtectionPolicy(EntityPlayerMP player, BlockPos pos, InteractionHand hand,
            @Nullable ClaimedChunk chunk, @Nullable Entity entity) {
            return getProtectionPolicy(player.worldObj, player, pos, hand, chunk, entity);
        }
    }

    Protection EDIT_BLOCK = (WorldAware) (world, player, pos, hand, chunk, entity) -> {
        Block block = world.getBlock(pos.getX(), pos.getY(), pos.getZ());
        int meta = world.getBlockMetadata(pos.getX(), pos.getY(), pos.getZ());

        if (FTBChunksTags.Blocks.EDIT_WHITELIST_TAG.contains(block, meta)) {
            return ProtectionPolicy.ALLOW;
        }

        if (chunk != null && chunk.getTeamData()
            .canPlayerUse(player, FTBChunksProperties.BLOCK_EDIT_MODE)) {
            return ProtectionPolicy.ALLOW;
        }

        return ProtectionPolicy.CHECK;
    };

    Protection INTERACT_BLOCK = (WorldAware) (world, player, pos, hand, chunk, entity) -> {
        Block block = world.getBlock(pos.getX(), pos.getY(), pos.getZ());
        int meta = world.getBlockMetadata(pos.getX(), pos.getY(), pos.getZ());

        if (FTBChunksTags.Blocks.INTERACT_WHITELIST_TAG.contains(block, meta)) {
            return ProtectionPolicy.ALLOW;
        }

        if (chunk != null && chunk.getTeamData()
            .canPlayerUse(player, FTBChunksProperties.BLOCK_INTERACT_MODE)) {
            return ProtectionPolicy.ALLOW;
        }

        return ProtectionPolicy.CHECK;
    };

    Protection RIGHT_CLICK_ITEM = (player, pos, hand, chunk, entity) -> {
        ItemStack stack = InteractionHand.itemInHand(player, hand);

        if (isFood(stack) || isBeneficialPotion(stack)
            || FTBChunksTags.Items.RIGHT_CLICK_WHITELIST_TAG.contains(stack)) {
            return ProtectionPolicy.ALLOW;
        } else if (chunk != null && chunk.getTeamData()
            .canPlayerUse(player, FTBChunksProperties.BLOCK_INTERACT_MODE)) {
                return ProtectionPolicy.ALLOW;
            } else if (chunk != null
                && (FTBChunksTags.Items.RIGHT_CLICK_BLACKLIST_TAG.contains(stack) || isHarmfulSplashPotion(stack))) {
                    return ProtectionPolicy.DENY;
                }

        return ProtectionPolicy.ALLOW;
    };

    static boolean isFood(@Nullable ItemStack stack) {
        return stack != null && stack.getItem() instanceof ItemFood food && food.func_150905_g(stack) > 0; // getHealAmount
    }

    /// A drinkable potion whose effects are all beneficial (1.7.10: not a splash potion, no "bad" effect)
    static boolean isBeneficialPotion(@Nullable ItemStack stack) {
        if (stack != null && stack.getItem() instanceof ItemPotion potion
            && !ItemPotion.isSplash(stack.getItemDamage())) {
            return !HarmfulPotions.hasHarmfulEffect(potion, stack);
        }
        return false;
    }

    /// Splash potions are separate items in modern versions (in the right-click blacklist tag); in 1.7.10 they are
    /// a damage bit of the potion item, so harmful ones are checked here.
    static boolean isHarmfulSplashPotion(@Nullable ItemStack stack) {
        return stack != null && stack.getItem() instanceof ItemPotion potion
            && ItemPotion.isSplash(stack.getItemDamage())
            && HarmfulPotions.hasHarmfulEffect(potion, stack);
    }

    Protection EDIT_FLUID = (player, pos, hand, chunk, entity) -> {
        if (chunk != null && chunk.getTeamData()
            .canPlayerUse(player, FTBChunksProperties.BLOCK_EDIT_MODE)) {
            return ProtectionPolicy.ALLOW;
        }

        return ProtectionPolicy.CHECK;
    };

    Protection INTERACT_ENTITY = (player, pos, hand, chunk, entity) -> {
        if (entity != null && FTBChunksTags.Entities.ENTITY_INTERACT_WHITELIST_TAG.contains(entity)) {
            return ProtectionPolicy.ALLOW;
        } else if (chunk != null && chunk.getTeamData()
            .canPlayerUse(player, FTBChunksProperties.ENTITY_INTERACT_MODE)) {
                return ProtectionPolicy.ALLOW;
            }

        return ProtectionPolicy.CHECK;
    };

    Protection ATTACK_NONLIVING_ENTITY = (player, pos, hand, chunk, entity) -> {
        if (entity != null && FTBChunksTags.Entities.NONLIVING_ENTITY_ATTACK_WHITELIST_TAG.contains(entity)) {
            return ProtectionPolicy.ALLOW;
        } else if (chunk != null && chunk.getTeamData()
            .canPlayerUse(player, FTBChunksProperties.NONLIVING_ENTITY_ATTACK_MODE)) {
                return ProtectionPolicy.ALLOW;
            }

        return ProtectionPolicy.CHECK;
    };

    // for use on Fabric
    Protection EDIT_AND_INTERACT_BLOCK = (WorldAware) (world, player, pos, hand, chunk, entity) -> {
        Block block = world.getBlock(pos.getX(), pos.getY(), pos.getZ());
        int meta = world.getBlockMetadata(pos.getX(), pos.getY(), pos.getZ());

        if (FTBChunksTags.Blocks.INTERACT_WHITELIST_TAG.contains(block, meta)) {
            return ProtectionPolicy.ALLOW;
        }

        if (chunk != null && chunk.getTeamData()
            .canPlayerUse(player, FTBChunksProperties.BLOCK_EDIT_AND_INTERACT_MODE)) {
            return ProtectionPolicy.ALLOW;
        }

        return ProtectionPolicy.CHECK;
    };
}
