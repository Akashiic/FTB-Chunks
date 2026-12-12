package dev.ftb.mods.ftbchunks.util;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.network.play.server.S2FPacketSetSlot;
import net.minecraft.world.Teleporter;
import net.minecraft.world.WorldServer;

import dev.ftb.mods.ftbchunks.api.FTBChunksProperties;
import dev.ftb.mods.ftbchunks.api.LevelMinYCalculator;
import dev.ftb.mods.ftbchunks.api.event.CustomMinYEvent;
import dev.ftb.mods.ftbchunks.data.CustomMinYRegistry;
import dev.ftb.mods.ftblibrary.modern.world.InteractionHand;
import dev.ftb.mods.ftblibrary.platform.Platform;
import dev.ftb.mods.ftblibrary.platform.event.NativeEventPosting;
import dev.ftb.mods.ftbteams.api.property.PrivacyProperty;

public class FTBCUtils {

    /// Used after various events have been canceled server-side; client may already have updated the held item for the
    /// player, but it needs to be brought back in sync with the server.
    ///
    /// @param sp the player
    /// @param hand the hand being used
    public static void forceHeldItemSync(EntityPlayerMP sp, InteractionHand hand) {
        // 1.7.10: one hand; the held item is slot 36 + currentItem of the player's inventory container (window 0)
        if (hand == InteractionHand.MAIN_HAND && !Platform.get()
            .misc()
            .isFakePlayer(sp)) {
            sp.playerNetServerHandler
                .sendPacket(new S2FPacketSetSlot(0, 36 + sp.inventory.currentItem, sp.getHeldItem()));
        }
    }

    public static void postMinYEvent(boolean clientSide) {
        List<LevelMinYCalculator> list = new CopyOnWriteArrayList<>();
        NativeEventPosting.get()
            .postEvent(new CustomMinYEvent.Data(list));
        CustomMinYRegistry.getInstance(clientSide)
            .register(list);
    }

    public static PrivacyProperty getPlatformEditProp() {
        // Forge 1.7.10 has separate block break/place and interact events, as NeoForge
        return FTBChunksProperties.BLOCK_EDIT_MODE;
    }

    /// Modern `ServerPlayer#teleportTo(level, x, y, z, ...)`, which may change dimension. On 1.7.10 a dimension change
    /// goes through the configuration manager with a teleporter that only sets the position (no portal).
    public static void teleportPlayer(EntityPlayerMP player, WorldServer level, double x, double y, double z) {
        if (player.ridingEntity != null) {
            player.mountEntity(null);
        }
        if (player.dimension != level.provider.dimensionId) {
            player.mcServer.getConfigurationManager()
                .transferPlayerToDimension(player, level.provider.dimensionId, new PositionTeleporter(level, x, y, z));
        }
        player.setPositionAndUpdate(x, y, z);
        player.fallDistance = 0F;
    }

    private static final class PositionTeleporter extends Teleporter {

        private final double x, y, z;

        PositionTeleporter(WorldServer level, double x, double y, double z) {
            super(level);
            this.x = x;
            this.y = y;
            this.z = z;
        }

        @Override
        public void placeInPortal(Entity entity, double px, double py, double pz, float yaw) {
            entity.setLocationAndAngles(x, y, z, entity.rotationYaw, entity.rotationPitch);
            entity.motionX = entity.motionY = entity.motionZ = 0D;
        }

        @Override
        public boolean placeInExistingPortal(Entity entity, double px, double py, double pz, float yaw) {
            placeInPortal(entity, px, py, pz, yaw);
            return true;
        }

        @Override
        public boolean makePortal(Entity entity) {
            return true;
        }

        @Override
        public void removeStalePortalLocations(long time) {}
    }
}
