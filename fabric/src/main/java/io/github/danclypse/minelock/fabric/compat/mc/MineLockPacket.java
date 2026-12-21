package io.github.danclypse.minelock.fabric.compat.mc;

import io.github.danclypse.minelock.net.MalformedPayloadException;
import io.github.danclypse.minelock.net.MineLockPayload;
import io.github.danclypse.minelock.net.PayloadCodec;
import java.util.Objects;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

/**
 * A payload on MineLock's channel {@code minelock:m} as vanilla's custom payload packets carry it:
 * either a decoded {@link MineLockPayload} or the reason its bytes were refused.
 *
 * <p>Decoding never throws, so a malformed payload never drops the connection; the handler logs it
 * and drops it (docs/DESIGN.md, Errors). Decoding always reads every byte it is given, as vanilla's
 * packet decoder expects.
 *
 * @param payload The payload, or null when the bytes were refused.
 * @param error Why the bytes were refused, or null for a payload.
 */
public record MineLockPacket(@Nullable MineLockPayload payload, @Nullable String error)
    implements CustomPacketPayload {
  /** The channel id, {@code minelock:m}. */
  public static final Identifier ID =
      Identifier.fromNamespaceAndPath(PayloadCodec.CHANNEL_NAMESPACE, PayloadCodec.CHANNEL_PATH);

  /** The payload type of the channel. */
  public static final CustomPacketPayload.Type<MineLockPacket> TYPE =
      new CustomPacketPayload.Type<>(ID);

  /** The one codec H-18 hands to vanilla's payload dispatch, both ways. */
  public static final StreamCodec<FriendlyByteBuf, MineLockPacket> CODEC =
      CustomPacketPayload.codec(MineLockPacket::write, MineLockPacket::read);

  /**
   * Checks that exactly one of the payload and the error is given.
   *
   * @throws IllegalArgumentException When both or neither are given.
   */
  public MineLockPacket {
    if ((payload == null) == (error == null)) {
      throw new IllegalArgumentException("give a payload or an error");
    }
  }

  /**
   * Wraps a payload to send.
   *
   * @param payload The payload.
   * @return The packet payload.
   */
  public static MineLockPacket of(MineLockPayload payload) {
    return new MineLockPacket(Objects.requireNonNull(payload), null);
  }

  private static MineLockPacket read(FriendlyByteBuf buf) {
    try {
      return of(PayloadCodec.read(new FriendlyByteBufIo(buf)));
    } catch (MalformedPayloadException error) {
      return new MineLockPacket(null, error.getMessage());
    } finally {
      buf.skipBytes(buf.readableBytes());
    }
  }

  private void write(FriendlyByteBuf buf) {
    if (payload == null) {
      throw new IllegalStateException("a refused payload is never sent: " + error);
    }
    PayloadCodec.write(payload, new FriendlyByteBufIo(buf));
  }

  @Override
  public CustomPacketPayload.Type<MineLockPacket> type() {
    return TYPE;
  }
}
