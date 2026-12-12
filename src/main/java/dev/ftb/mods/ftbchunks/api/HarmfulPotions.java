package dev.ftb.mods.ftbchunks.api;

import java.util.List;

import net.minecraft.item.ItemPotion;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;

import cpw.mods.fml.relauncher.ReflectionHelper;

/**
 * Whether a potion item carries a harmful effect. {@code Potion#isBadEffect()} is client-only in 1.7.10, so the server
 * reads its field (once per potion type).
 */
final class HarmfulPotions {

    private static final Boolean[] BAD = new Boolean[Potion.potionTypes.length];

    private HarmfulPotions() {}

    static boolean hasHarmfulEffect(ItemPotion potion, ItemStack stack) {
        List<PotionEffect> effects = potion.getEffects(stack);
        if (effects != null) {
            for (PotionEffect effect : effects) {
                if (isBad(effect.getPotionID())) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean isBad(int id) {
        if (id < 0 || id >= BAD.length || Potion.potionTypes[id] == null) {
            return false;
        }
        Boolean bad = BAD[id];
        if (bad == null) {
            bad = ReflectionHelper
                .getPrivateValue(Potion.class, Potion.potionTypes[id], "isBadEffect", "field_76418_K");
            BAD[id] = bad;
        }
        return bad;
    }
}
