package io.github.danclypse.minelock.fabric.compat.mc;

import io.github.danclypse.minelock.net.ByteReader;
import io.github.danclypse.minelock.net.ByteWriter;
import io.github.danclypse.minelock.net.MalformedPayloadException;
import net.minecraft.network.FriendlyByteBuf;

/**
 * Reads and writes payload values on a {@link FriendlyByteBuf}, with vanilla's varint and big
 * endian layout.
 *
 * <p>Reads check the bytes left first, so a short or broken payload fails with {@link
 * MalformedPayloadException}, never with the buffer's own exceptions.
 */
public final class FriendlyByteBufIo implements ByteWriter, ByteReader {
  private final FriendlyByteBuf buf;

  /**
   * Wraps a buffer; reads and writes move its indexes.
   *
   * @param buf The buffer.
   */
  public FriendlyByteBufIo(FriendlyByteBuf buf) {
    this.buf = buf;
  }

  @Override
  public void writeByte(int value) {
    buf.writeByte(value);
  }

  @Override
  public void writeVarInt(int value) {
    buf.writeVarInt(value);
  }

  @Override
  public void writeShort(int value) {
    buf.writeShort(value);
  }

  @Override
  public void writeDouble(double value) {
    buf.writeDouble(value);
  }

  @Override
  public int readUnsignedByte() throws MalformedPayloadException {
    need(1);
    return buf.readUnsignedByte();
  }

  @Override
  public int readVarInt() throws MalformedPayloadException {
    // A varint takes 1 to 5 bytes; read it by hand so its errors stay ours.
    int value = 0;
    for (int i = 0; i < 5; i++) {
      int next = readUnsignedByte();
      value |= (next & 0x7F) << (7 * i);
      if ((next & 0x80) == 0) {
        return value;
      }
    }
    throw new MalformedPayloadException("varint longer than 5 bytes");
  }

  @Override
  public int readUnsignedShort() throws MalformedPayloadException {
    need(2);
    return buf.readUnsignedShort();
  }

  @Override
  public double readDouble() throws MalformedPayloadException {
    need(8);
    return buf.readDouble();
  }

  @Override
  public int remaining() {
    return buf.readableBytes();
  }

  private void need(int bytes) throws MalformedPayloadException {
    if (buf.readableBytes() < bytes) {
      throw new MalformedPayloadException("payload ends early");
    }
  }
}
