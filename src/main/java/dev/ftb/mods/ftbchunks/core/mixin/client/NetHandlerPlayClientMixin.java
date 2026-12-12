package dev.ftb.mods.ftbchunks.core.mixin.client;

import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.network.play.server.S01PacketJoinGame;
import net.minecraft.network.play.server.S07PacketRespawn;
import net.minecraft.network.play.server.S21PacketChunkData;
import net.minecraft.network.play.server.S22PacketMultiBlockChange;
import net.minecraft.network.play.server.S23PacketBlockChange;
import net.minecraft.network.play.server.S26PacketMapChunkBulk;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import dev.ftb.mods.ftbchunks.client.FTBChunksClientNet;

/// Rescans the map where the world changed (upstream's `ClientPacketListenerMixin`): whole chunks (S21, S26),
/// several blocks of a chunk (S22) and single blocks (S23).
@Mixin(NetHandlerPlayClient.class)
public abstract class NetHandlerPlayClientMixin {

    @Inject(method = "handleJoinGame", at = @At("HEAD"))
    private void ftbchunks$onJoinGame(S01PacketJoinGame packet, CallbackInfo ci) {
        FTBChunksClientNet.handleJoinGame();
    }

    @Inject(method = "handleRespawn", at = @At("HEAD"))
    private void ftbchunks$onRespawn(S07PacketRespawn packet, CallbackInfo ci) {
        FTBChunksClientNet.handleRespawn();
    }

    @Inject(method = "handleChunkData", at = @At("RETURN"))
    private void ftbchunks$onChunkData(S21PacketChunkData packet, CallbackInfo ci) {
        FTBChunksClientNet.handleChunkLoaded(packet.func_149273_e(), packet.func_149271_f());
    }

    @Inject(method = "handleMapChunkBulk", at = @At("RETURN"))
    private void ftbchunks$onMapChunkBulk(S26PacketMapChunkBulk packet, CallbackInfo ci) {
        for (int i = 0; i < packet.func_149254_d(); i++) {
            FTBChunksClientNet.handleChunkLoaded(packet.func_149255_a(i), packet.func_149253_b(i));
        }
    }

    @Inject(method = "handleMultiBlockChange", at = @At("RETURN"))
    private void ftbchunks$onMultiBlockChange(S22PacketMultiBlockChange packet, CallbackInfo ci) {
        FTBChunksClientNet.handleBlocksChanged(packet.func_148920_c().chunkXPos, packet.func_148920_c().chunkZPos);
    }

    @Inject(method = "handleBlockChange", at = @At("RETURN"))
    private void ftbchunks$onBlockChange(S23PacketBlockChange packet, CallbackInfo ci) {
        FTBChunksClientNet.handleBlockChanged(packet.func_148879_d(), packet.func_148878_e(), packet.func_148877_f());
    }
}
