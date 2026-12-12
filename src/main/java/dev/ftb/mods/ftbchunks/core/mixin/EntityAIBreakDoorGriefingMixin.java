package dev.ftb.mods.ftbchunks.core.mixin;

import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.ai.EntityAIBreakDoor;
import net.minecraft.entity.ai.EntityAIDoorInteract;
import net.minecraft.world.GameRules;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import dev.ftb.mods.ftbchunks.util.ProtectionHooks;

/// Zombies breaking doors. See [MobGriefingMixins]. Extends the target's superclass to reach its door-opening entity.
@Mixin(EntityAIBreakDoor.class)
public abstract class EntityAIBreakDoorGriefingMixin extends EntityAIDoorInteract {

    private EntityAIBreakDoorGriefingMixin(EntityLiving entity) {
        super(entity);
    }

    @Redirect(
        method = "shouldExecute",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/world/GameRules;getGameRuleBooleanValue(Ljava/lang/String;)Z"))
    private boolean ftbchunks$mobGriefing(GameRules rules, String rule) {
        return ProtectionHooks.allowMobGriefing(theEntity, rules.getGameRuleBooleanValue(rule));
    }
}
