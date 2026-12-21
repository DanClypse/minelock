package io.github.danclypse.minelock.fabric.mixin;

import io.github.danclypse.minelock.fabric.spike.SpikeLog;
import io.github.danclypse.minelock.fabric.spike.SpikePayload;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.DiscardedPayload;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** H-18 for spike 53: MineLock's codec for {@code minelock:m}. */
@Mixin(DiscardedPayload.class)
abstract class SpikeDiscardedPayloadMixin {
  @SuppressWarnings({"unchecked", "rawtypes"})
  @Inject(method = "codec", at = @At("HEAD"), cancellable = true)
  private static <T extends FriendlyByteBuf> void minelock$codec(
      Identifier id,
      int maxPayloadSize,
      CallbackInfoReturnable<StreamCodec<T, DiscardedPayload>> cir) {
    if (SpikePayload.ID.equals(id)) {
      SpikeLog.codecHits++;
      cir.setReturnValue((StreamCodec) SpikePayload.CODEC);
    }
  }
}
