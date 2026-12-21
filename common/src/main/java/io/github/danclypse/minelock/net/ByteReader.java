package io.github.danclypse.minelock.net;

/**
 * Reads the primitive values of a payload, the counterpart of {@link ByteWriter}.
 *
 * <p>Every read fails with {@link MalformedPayloadException} when the bytes run out or do not form
 * the value, never with another exception.
 */
public interface ByteReader {
  /**
   * Reads one byte.
   *
   * @return The byte, 0 to 255.
   * @throws MalformedPayloadException When no byte is left.
   */
  int readUnsignedByte() throws MalformedPayloadException;

  /**
   * Reads a varint.
   *
   * @return The int.
   * @throws MalformedPayloadException When the bytes run out or the varint is longer than 5 bytes.
   */
  int readVarInt() throws MalformedPayloadException;

  /**
   * Reads two bytes, big endian.
   *
   * @return The value, 0 to 65535.
   * @throws MalformedPayloadException When fewer than 2 bytes are left.
   */
  int readUnsignedShort() throws MalformedPayloadException;

  /**
   * Reads a double from 8 bytes, big endian.
   *
   * @return The double.
   * @throws MalformedPayloadException When fewer than 8 bytes are left.
   */
  double readDouble() throws MalformedPayloadException;

  /**
   * Gives the bytes not read yet.
   *
   * @return The count, 0 or more.
   */
  int remaining();
}
