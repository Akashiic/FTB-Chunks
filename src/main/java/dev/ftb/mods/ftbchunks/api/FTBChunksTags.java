package dev.ftb.mods.ftbchunks.api;

import dev.ftb.mods.ftbchunks.config.FTBChunksWorldConfig;

/**
 * Upstream's tags, as lists in the server config (1.7.10 has no tags; see {@link ConfigTag} for the entry syntax).
 * Same names as upstream.
 */
public class FTBChunksTags {

    public static class Blocks {

        public static final ConfigTag.Blocks EDIT_WHITELIST_TAG = new ConfigTag.Blocks(
            "edit_whitelist",
            FTBChunksWorldConfig.EDIT_WHITELIST::get);
        public static final ConfigTag.Blocks INTERACT_WHITELIST_TAG = new ConfigTag.Blocks(
            "interact_whitelist",
            FTBChunksWorldConfig.INTERACT_WHITELIST::get);
    }

    public static class Items {

        public static final ConfigTag.Items RIGHT_CLICK_BLACKLIST_TAG = new ConfigTag.Items(
            "right_click_blacklist",
            FTBChunksWorldConfig.RIGHT_CLICK_BLACKLIST::get);
        public static final ConfigTag.Items RIGHT_CLICK_WHITELIST_TAG = new ConfigTag.Items(
            "right_click_whitelist",
            FTBChunksWorldConfig.RIGHT_CLICK_WHITELIST::get);
    }

    public static class Entities {

        public static final ConfigTag.Entities ENTITY_INTERACT_WHITELIST_TAG = new ConfigTag.Entities(
            "entity_interact_whitelist",
            FTBChunksWorldConfig.ENTITY_INTERACT_WHITELIST::get);
        public static final ConfigTag.Entities NONLIVING_ENTITY_ATTACK_WHITELIST_TAG = new ConfigTag.Entities(
            "nonliving_entity_attack_whitelist",
            FTBChunksWorldConfig.NONLIVING_ENTITY_ATTACK_WHITELIST::get);
        public static final ConfigTag.Entities ENTITY_MOB_GRIEFING_BLACKLIST_TAG = new ConfigTag.Entities(
            "entity_mob_griefing_blacklist",
            FTBChunksWorldConfig.ENTITY_MOB_GRIEFING_BLACKLIST::get);
    }
}
