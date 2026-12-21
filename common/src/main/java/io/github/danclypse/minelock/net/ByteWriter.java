package io.github.danclypse.minelock.net;

/** Writes the primitive values a payload is made of, in the byte order the game's buffers use. */
public interface ByteWriter {
  /**
   * Writes one byte.
   *
   * @param value The byte, from its lowest 8 bits.
   */
  void writeByte(int value);

  /**
   * Writes an int as a varint: 1 byte up to 127, up to 5 bytes.
   *
   * @param value The int.
   */
  void writeVarInt(int value);

  /**
   * Writes two bytes, big endian.
   *
   * @param value The short, from its lowest 16 bits.
   */
  void writeShort(int value);

  /**
   * Writes a double in 8 bytes, big endian.
   *
   * @param value The double.
   */
  void writeDouble(double value);
}
