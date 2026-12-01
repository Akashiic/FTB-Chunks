package dev.ftb.mods.ftbchunks.core.mixin;

import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.ai.EntityAIEatGrass;
import net.minecraft.world.GameRules;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import dev.ftb.mods.ftbchunks.util.ProtectionHooks;

/// Sheep eating grass. See [MobGriefingMixins].
@Mixin(EntityAIEatGrass.class)
public abstract class EntityAIEatGrassGriefingMixin {

    @Shadow
    private EntityLiving field_151500_b; // the grass eater

    @Redirect(
        method = "updateTask",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/world/GameRules;getGameRuleBooleanValue(Ljava/lang/String;)Z"))
    private boolean ftbchunks$mobGriefing(GameRules rules, String rule) {
        return ProtectionHooks.allowMobGriefing(field_151500_b, rules.getGameRuleBooleanValue(rule));
    }
}
