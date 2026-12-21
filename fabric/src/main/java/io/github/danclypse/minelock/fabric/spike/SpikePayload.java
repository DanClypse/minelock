package io.github.danclypse.minelock.fabric.spike;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/**
 * A test payload on {@code minelock:m}: a type byte, a sequence number and 12 filler bytes, about
 * the size of the design's action payload.
 *
 * @param kind 2 from the client, 3 for the server's echo.
 * @param seq The sender's sequence number, one per client tick.
 */
public record SpikePayload(byte kind, int seq) implements CustomPacketPayload {
  /** The channel id. */
  public static final Identifier ID = Identifier.fromNamespaceAndPath("minelock", "m");

  /** The payload type. */
  public static final CustomPacketPayload.Type<SpikePayload> TYPE =
      new CustomPacketPayload.Type<>(ID);

  /** The codec that H-18 hands to vanilla's payload dispatch. */
  public static final StreamCodec<FriendlyByteBuf, SpikePayload> CODEC =
      CustomPacketPayload.codec(SpikePayload::write, SpikePayload::read);

  private static SpikePayload read(FriendlyByteBuf buf) {
    byte kind = buf.readByte();
    int seq = buf.readVarInt();
    buf.skipBytes(12);
    return new SpikePayload(kind, seq);
  }

  private void write(FriendlyByteBuf buf) {
    buf.writeByte(kind);
    buf.writeVarInt(seq);
    buf.writeZero(12);
  }

  @Override
  public CustomPacketPayload.Type<SpikePayload> type() {
    return TYPE;
  }
}
