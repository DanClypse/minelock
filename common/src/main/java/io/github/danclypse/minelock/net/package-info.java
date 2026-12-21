/**
 * MineLock's payloads on its one channel, {@code minelock:m}: what each holds and how it is written
 * to and read from bytes (docs/DESIGN.md, Payloads).
 *
 * <p>Layouts are contracts: changing one raises {@link PayloadCodec#PROTOCOL}. Bytes go through the
 * {@link ByteWriter} and {@link ByteReader} interfaces, which each loader implements on its buffer
 * type. No Minecraft or loader classes go here.
 */
package io.github.danclypse.minelock.net;
