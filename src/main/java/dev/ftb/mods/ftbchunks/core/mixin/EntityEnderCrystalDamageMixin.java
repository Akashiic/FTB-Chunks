package dev.ftb.mods.ftbchunks.core.mixin;

import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityEnderCrystal;
import net.minecraft.util.DamageSource;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import dev.ftb.mods.ftbchunks.util.ProtectionHooks;

/// Damage to a non-living entity in a claim (upstream's `EntityMixin` on `Entity#hurtOrSimulate`; 1.7.10 entities
/// override `attackEntityFrom` without calling the base class, so each kind is targeted).
@Mixin(EntityEnderCrystal.class)
public abstract class EntityEnderCrystalDamageMixin {

    @Inject(method = "attackEntityFrom", at = @At("HEAD"), cancellable = true)
    private void ftbchunks$onAttack(DamageSource source, float amount, CallbackInfoReturnable<Boolean> cir) {
        if (ProtectionHooks.preventNonLivingDamage((Entity) (Object) this, source)) {
            cir.setReturnValue(false);
        }
    }
}
