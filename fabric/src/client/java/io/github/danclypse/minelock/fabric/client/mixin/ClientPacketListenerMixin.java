package io.github.danclypse.minelock.fabric.client.mixin;

import io.github.danclypse.minelock.fabric.client.movement.MineLockClientConnection;
import io.github.danclypse.minelock.fabric.client.movement.MineLockClientSession;
import io.github.danclypse.minelock.fabric.compat.mc.MineLockPacket;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.game.ClientboundLoginPacket;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The client's end of MineLock's channel, one session per connection. H-20 takes MineLock's
 * payloads on the main thread before vanilla logs them as unknown; H-23 says hello once the login
 * packet has set up the game.
 */
@Mixin(ClientPacketListener.class)
abstract class ClientPacketListenerMixin implements MineLockClientConnection {
  @Unique private @Nullable MineLockClientSession minelock$session;

  @Override
  public MineLockClientSession minelock$session() {
    if (minelock$session == null) {
      minelock$session = new MineLockClientSession((ClientPacketListener) (Object) this);
    }
    return minelock$session;
  }

  // H-20. Vanilla's common listener has already moved the payload to the main thread.
  @Inject(
      method =
          "handleCustomPayload(Lnet/minecraft/network/protocol/common/custom/CustomPacketPayload;)V",
      at = @At("HEAD"),
      cancellable = true)
  private void minelock$receive(CustomPacketPayload payload, CallbackInfo ci) {
    if (payload instanceof MineLockPacket packet) {
      ci.cancel();
      minelock$session().receive(packet);
    }
  }

  // H-23. The method's first pass on the network thread throws to reschedule, so this runs once,
  // on the main thread.
  @Inject(method = "handleLogin", at = @At("TAIL"))
  private void minelock$login(ClientboundLoginPacket packet, CallbackInfo ci) {
    minelock$session().login();
  }
}
