package dev.ftb.mods.ftbchunks.core.mixin;

import net.minecraft.block.BlockFarmland;
import net.minecraft.entity.Entity;
import net.minecraft.world.World;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import dev.ftb.mods.ftbchunks.util.ProtectionHooks;

/// Farmland trampling by players in protected claims (upstream: NeoForge's `FarmlandTrampleEvent`).
@Mixin(BlockFarmland.class)
public abstract class BlockFarmlandMixin {

    @Inject(method = "onFallenUpon", at = @At("HEAD"), cancellable = true)
    private void ftbchunks$onFallenUpon(World world, int x, int y, int z, Entity entity, float fallDistance,
        CallbackInfo ci) {
        if (!world.isRemote && ProtectionHooks.preventFarmlandTrample(entity, x, y, z)) {
            ci.cancel();
        }
    }
}
