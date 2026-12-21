package io.github.danclypse.minelock.net;

import java.io.ByteArrayOutputStream;

/** An in-memory byte buffer for codec tests, with the game's varint and big endian layout. */
final class TestBytes implements ByteWriter, ByteReader {
  private final ByteArrayOutputStream written = new ByteArrayOutputStream();
  private byte[] bytes;
  private int position;

  static TestBytes of(byte[] bytes) {
    TestBytes buffer = new TestBytes();
    buffer.bytes = bytes.clone();
    return buffer;
  }

  byte[] toArray() {
    return written.toByteArray();
  }

  @Override
  public void writeByte(int value) {
    written.write(value);
  }

  @Override
  public void writeVarInt(int value) {
    int rest = value;
    while ((rest & ~0x7F) != 0) {
      written.write((rest & 0x7F) | 0x80);
      rest >>>= 7;
    }
    written.write(rest);
  }

  @Override
  public void writeShort(int value) {
    written.write(value >>> 8);
    written.write(value);
  }

  @Override
  public void writeDouble(double value) {
    long raw = Double.doubleToRawLongBits(value);
    for (int shift = 56; shift >= 0; shift -= 8) {
      written.write((int) (raw >>> shift));
    }
  }

  @Override
  public int readUnsignedByte() throws MalformedPayloadException {
    if (position >= bytes.length) {
      throw new MalformedPayloadException("out of bytes");
    }
    return bytes[position++] & 0xFF;
  }

  @Override
  public int readVarInt() throws MalformedPayloadException {
    int value = 0;
    for (int i = 0; i < 5; i++) {
      int next = readUnsignedByte();
      value |= (next & 0x7F) << (7 * i);
      if ((next & 0x80) == 0) {
        return value;
      }
    }
    throw new MalformedPayloadException("varint too long");
  }

  @Override
  public int readUnsignedShort() throws MalformedPayloadException {
    return readUnsignedByte() << 8 | readUnsignedByte();
  }

  @Override
  public double readDouble() throws MalformedPayloadException {
    long raw = 0;
    for (int i = 0; i < 8; i++) {
      raw = raw << 8 | readUnsignedByte();
    }
    return Double.longBitsToDouble(raw);
  }

  @Override
  public int remaining() {
    return bytes.length - position;
  }
}
