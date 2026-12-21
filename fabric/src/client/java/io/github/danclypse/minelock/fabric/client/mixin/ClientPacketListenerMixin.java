package io.github.danclypse.minelock.fabric.client.mixin;

import io.github.danclypse.minelock.fabric.MineLockFabric;
import io.github.danclypse.minelock.fabric.compat.mc.MineLockPacket;
import io.github.danclypse.minelock.net.MineLockPayload;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * H-20: takes MineLock's payloads on the client's main thread before vanilla logs them as unknown.
 * A refused payload, or one meant for servers, is dropped with one log line per connection.
 */
@Mixin(ClientPacketListener.class)
abstract class ClientPacketListenerMixin {
  @Unique private boolean minelock$droppedOne;

  @Inject(
      method =
          "handleCustomPayload(Lnet/minecraft/network/protocol/common/custom/CustomPacketPayload;)V",
      at = @At("HEAD"),
      cancellable = true)
  private void minelock$receive(CustomPacketPayload payload, CallbackInfo ci) {
    if (!(payload instanceof MineLockPacket packet)) {
      return;
    }
    ci.cancel();
    MineLockPayload received = packet.payload();
    if (received instanceof MineLockPayload.Settings
        || received instanceof MineLockPayload.Correction) {
      // Settings and corrections are logged at debug level; no client code acts on them.
      MineLockFabric.LOGGER.debug("Received MineLock {}", received);
      return;
    }
    if (!minelock$droppedOne) {
      minelock$droppedOne = true;
      MineLockFabric.LOGGER.warn(
          "Dropped a malformed MineLock payload from the server: {} (further ones are dropped"
              + " silently)",
          received == null ? packet.error() : "a client payload sent to the client");
    }
  }
}
