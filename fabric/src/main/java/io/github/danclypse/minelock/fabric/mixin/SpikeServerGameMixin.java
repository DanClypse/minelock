package io.github.danclypse.minelock.fabric.mixin;

import io.github.danclypse.minelock.fabric.spike.SpikeLog;
import io.github.danclypse.minelock.fabric.spike.SpikePayload;
import net.minecraft.network.protocol.PacketUtils;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket;
import net.minecraft.network.protocol.game.ServerboundClientTickEndPacket;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** H-19 and H-21 for spike 53: dispatch on the server thread and log the order. */
@Mixin(ServerGamePacketListenerImpl.class)
abstract class SpikeServerGameMixin {
  @Shadow public ServerPlayer player;

  @Inject(method = "handleCustomPayload", at = @At("HEAD"))
  private void minelock$payload(ServerboundCustomPayloadPacket packet, CallbackInfo ci) {
    if (packet.payload() instanceof SpikePayload payload) {
      ServerGamePacketListenerImpl self = (ServerGamePacketListenerImpl) (Object) this;
      PacketUtils.ensureRunningOnSameThread(packet, self, player.level());
      synchronized (SpikeLog.class) {
        SpikeLog.SERVER.add("P" + payload.seq());
      }
      self.send(new ClientboundCustomPayloadPacket(new SpikePayload((byte) 3, payload.seq())));
      if (payload.seq() == SpikeLog.SENDS - 1) {
        SpikeLog.reportServer();
      }
    }
  }

  @Inject(
      method = "handleMovePlayer",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/network/protocol/PacketUtils;ensureRunningOnSameThread(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketListener;Lnet/minecraft/server/level/ServerLevel;)V",
              shift = At.Shift.AFTER))
  private void minelock$move(ServerboundMovePlayerPacket packet, CallbackInfo ci) {
    synchronized (SpikeLog.class) {
      SpikeLog.SERVER.add("M");
    }
  }

  @Inject(
      method = "handleClientTickEnd",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/network/protocol/PacketUtils;ensureRunningOnSameThread(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketListener;Lnet/minecraft/server/level/ServerLevel;)V",
              shift = At.Shift.AFTER))
  private void minelock$tickEnd(ServerboundClientTickEndPacket packet, CallbackInfo ci) {
    synchronized (SpikeLog.class) {
      SpikeLog.SERVER.add("E");
    }
  }
}
