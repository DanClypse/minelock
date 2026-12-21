package io.github.danclypse.minelock.fabric.mixin;

import io.github.danclypse.minelock.fabric.compat.mc.MineLockPacket;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.DiscardedPayload;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * H-18: gives vanilla's payload dispatch MineLock's codec for {@code minelock:m}, both ways and in
 * every phase, instead of the codec that discards unknown payloads. The dispatch asks for each
 * packet, so it returns one shared codec.
 */
@Mixin(DiscardedPayload.class)
abstract class DiscardedPayloadMixin {
  // The dispatch only needs a codec of some CustomPacketPayload for this id.
  @SuppressWarnings({"unchecked", "rawtypes"})
  @Inject(method = "codec", at = @At("HEAD"), cancellable = true)
  private static <T extends FriendlyByteBuf> void minelock$codec(
      Identifier id,
      int maxPayloadSize,
      CallbackInfoReturnable<StreamCodec<T, DiscardedPayload>> cir) {
    if (MineLockPacket.ID.equals(id)) {
      cir.setReturnValue((StreamCodec) MineLockPacket.CODEC);
    }
  }
}
