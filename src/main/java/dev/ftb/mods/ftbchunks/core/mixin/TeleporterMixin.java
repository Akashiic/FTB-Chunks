package dev.ftb.mods.ftbchunks.core.mixin;

import net.minecraft.entity.Entity;
import net.minecraft.world.Teleporter;
import net.minecraft.world.WorldServer;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import dev.ftb.mods.ftbchunks.util.ClaimRespectingNetherPortals;
import dev.ftb.mods.ftbchunks.util.ClaimRespectingNetherPortals.PortalBehaviour;
import dev.ftb.mods.ftblibrary.modern.core.BlockPos;

/// Nether portals made in claims of other teams (upstream: a mixin on `NetherPortalBlock#getExitPortal` around
/// `PortalForcer#createPortal`). Only vanilla's `Teleporter` (and subclasses that keep its `makePortal`) is affected.
@Mixin(Teleporter.class)
public abstract class TeleporterMixin {

    @Shadow
    @Final
    private WorldServer worldServerInstance;

    @Inject(method = "makePortal", at = @At("HEAD"), cancellable = true)
    private void ftbchunks$onMakePortal(Entity entity, CallbackInfoReturnable<Boolean> cir) {
        var result = ClaimRespectingNetherPortals.tryCreatePortal(entity, worldServerInstance, BlockPos.of(entity));
        // An enum switch generates a nested class in the Java 21 jar entry, which a JAVA_8 mixin cannot load.
        if (result.type() == PortalBehaviour.NO_PORTAL || result.type() == PortalBehaviour.FAILURE) {
            BlockPos pos = result.pos();
            if (pos != null) {
                entity.setLocationAndAngles(
                    pos.getX() + 0.5D,
                    pos.getY(),
                    pos.getZ() + 0.5D,
                    entity.rotationYaw,
                    entity.rotationPitch);
                entity.motionX = entity.motionY = entity.motionZ = 0D;
            }
            // With no new portal, vanilla looks for an existing one again and leaves the entity here if it finds none.
            cir.setReturnValue(true);
        }
    }
}
