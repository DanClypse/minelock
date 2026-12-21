package io.github.danclypse.minelock.fabric.client.mixin;

import io.github.danclypse.minelock.fabric.spike.SpikeLog;
import io.github.danclypse.minelock.fabric.spike.SpikePayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** H-20 for spike 53: take MineLock's payloads before vanilla logs them as unknown. */
@Mixin(ClientPacketListener.class)
abstract class SpikeClientPacketListenerMixin {
  @Inject(
      method =
          "handleCustomPayload(Lnet/minecraft/network/protocol/common/custom/CustomPacketPayload;)V",
      at = @At("HEAD"),
      cancellable = true)
  private void minelock$payload(CustomPacketPayload payload, CallbackInfo ci) {
    if (payload instanceof SpikePayload spike) {
      if (!Minecraft.getInstance().isSameThread()) {
        SpikeLog.LOG.warn("SPIKE53 client payload off the main thread");
      }
      SpikeLog.CLIENT.add(spike.seq());
      ci.cancel();
    }
  }
}
