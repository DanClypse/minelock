package io.github.danclypse.minelock.fabric.client.mixin;

import io.github.danclypse.minelock.fabric.spike.SpikeLog;
import io.github.danclypse.minelock.fabric.spike.SpikePayload;
import io.netty.buffer.Unpooled;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Spike 53: one payload per client tick, before the tick's move packet, while walking. */
@Mixin(LocalPlayer.class)
abstract class SpikeLocalPlayerMixin {
  @Inject(method = "tick", at = @At("HEAD"))
  private void minelock$send(CallbackInfo ci) {
    Minecraft mc = Minecraft.getInstance();
    if (mc.getConnection() == null || mc.isLocalServer() || mc.player != (Object) this) {
      return;
    }
    if (System.getProperty("minelock.spike53.wait") == null && SpikeLog.sent == 0) {
      // Give the world time to load before walking.
      System.setProperty("minelock.spike53.wait", Long.toString(System.currentTimeMillis()));
      return;
    }
    long started = Long.parseLong(System.getProperty("minelock.spike53.wait"));
    if (System.currentTimeMillis() - started < 5000) {
      return;
    }
    if (SpikeLog.sent < SpikeLog.SENDS) {
      mc.options.keyUp.setDown(true);
      SpikePayload payload = new SpikePayload((byte) 2, SpikeLog.sent++);
      ServerboundCustomPayloadPacket packet = new ServerboundCustomPayloadPacket(payload);
      if (payload.seq() == 0) {
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        ServerboundCustomPayloadPacket.STREAM_CODEC.encode(buf, packet);
        SpikeLog.LOG.info("SPIKE53 encoded payload packet body {} bytes", buf.readableBytes());
      }
      mc.getConnection().send(packet);
    } else {
      mc.options.keyUp.setDown(false);
      SpikeLog.sent++;
      if (SpikeLog.sent == SpikeLog.SENDS + 40) {
        int bad = 0;
        for (int i = 0; i < SpikeLog.CLIENT.size(); i++) {
          if (SpikeLog.CLIENT.get(i) != i) {
            bad++;
          }
        }
        SpikeLog.LOG.info(
            "SPIKE53 client echoes={} out of order={} codecHits={}",
            SpikeLog.CLIENT.size(),
            bad,
            SpikeLog.codecHits);
        if (System.getProperty("minelock.spike53.stay") == null) {
          mc.stop();
        }
      }
    }
  }
}
