package dev.ftb.mods.ftbchunks.util;

import java.util.UUID;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;

import dev.ftb.mods.ftblibrary.modern.network.chat.Component;
import dev.ftb.mods.ftblibrary.modern.network.chat.VanillaComponents;
import dev.ftb.mods.ftblibrary.modern.server.ServerCompat;
import it.unimi.dsi.fastutil.objects.Object2LongMap;
import it.unimi.dsi.fastutil.objects.Object2LongOpenHashMap;

public class PlayerNotifier {

    private static final Object2LongMap<UUID> lastNotified = new Object2LongOpenHashMap<>();

    public static void notifyWithCooldown(EntityPlayer player, Component msg, long cooldownMS) {
        long now = System.currentTimeMillis();
        if (now - lastNotified.getOrDefault(player.getUniqueID(), 0L) > cooldownMS) {
            if (player instanceof EntityPlayerMP sp) {
                ServerCompat.displayClientMessage(sp, msg, true);
            } else {
                player.addChatComponentMessage(VanillaComponents.toVanilla(msg));
            }
            lastNotified.put(player.getUniqueID(), now);
        }
    }
}
