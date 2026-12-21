package io.github.danclypse.minelock.fabric.mixin;

import io.github.danclypse.minelock.fabric.compat.mc.MineLockPacket;
import io.github.danclypse.minelock.fabric.server.MineLockConnection;
import io.github.danclypse.minelock.fabric.server.MineLockServerSession;
import net.minecraft.network.protocol.PacketUtils;
import net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * H-19: hands MineLock's payloads to the connection's session on the server thread, in arrival
 * order with vanilla's move and tick end packets. While {@link MineLockServerSession#disabled()},
 * they reach vanilla's empty handler, as on a server without MineLock.
 */
@Mixin(ServerGamePacketListenerImpl.class)
abstract class ServerGamePacketListenerImplMixin implements MineLockConnection {
  @Shadow public ServerPlayer player;

  @Unique private @Nullable MineLockServerSession minelock$session;

  @Override
  public MineLockServerSession minelock$session() {
    if (minelock$session == null) {
      minelock$session = new MineLockServerSession((ServerGamePacketListenerImpl) (Object) this);
    }
    return minelock$session;
  }

  // On the network thread this throws to schedule the packet on the server thread, the same
  // executor as vanilla's move packets, which calls this method again there.
  @Inject(method = "handleCustomPayload", at = @At("HEAD"))
  private void minelock$receive(ServerboundCustomPayloadPacket packet, CallbackInfo ci) {
    if (packet.payload() instanceof MineLockPacket minelockPacket
        && !MineLockServerSession.disabled()) {
      PacketUtils.ensureRunningOnSameThread(
          packet, (ServerGamePacketListenerImpl) (Object) this, player.level());
      minelock$session().receive(minelockPacket);
    }
  }
}
