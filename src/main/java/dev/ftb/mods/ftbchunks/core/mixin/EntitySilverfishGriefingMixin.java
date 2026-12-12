package dev.ftb.mods.ftbchunks.core.mixin;

import net.minecraft.entity.Entity;
import net.minecraft.entity.monster.EntitySilverfish;
import net.minecraft.world.GameRules;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import dev.ftb.mods.ftbchunks.util.ProtectionHooks;

/// See [MobGriefingMixins].
@Mixin(EntitySilverfish.class)
public abstract class EntitySilverfishGriefingMixin {

    @Redirect(
        method = "updateEntityActionState",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/world/GameRules;getGameRuleBooleanValue(Ljava/lang/String;)Z"))
    private boolean ftbchunks$mobGriefing(GameRules rules, String rule) {
        return ProtectionHooks.allowMobGriefing((Entity) (Object) this, rules.getGameRuleBooleanValue(rule));
    }
}
