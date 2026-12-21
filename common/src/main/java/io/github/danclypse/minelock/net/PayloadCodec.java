package io.github.danclypse.minelock.net;

import io.github.danclypse.minelock.config.Config;
import io.github.danclypse.minelock.config.ConfigKey;
import io.github.danclypse.minelock.config.ConfigKeys;
import io.github.danclypse.minelock.config.ConfigSide;
import io.github.danclypse.minelock.core.MovementMode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Writes and reads MineLock's payloads (docs/DESIGN.md, Payloads).
 *
 * <p>Each payload is a type byte and then its fields. Config values go by key type: on or off as a
 * byte, whole numbers as varints, decimals as doubles, choices as the byte index of the word. A
 * settings payload holds every server key but {@code locks} in {@link ConfigKeys#SERVER_KEYS}
 * order, then the count of locked keys and, for each, the index of the client key in {@link
 * ConfigKeys#CLIENT_KEYS} and its value.
 */
public final class PayloadCodec {
  /** The protocol version; a change to any layout raises it. */
  public static final int PROTOCOL = 1;

  /** Namespace of the channel id {@code minelock:m}. */
  public static final String CHANNEL_NAMESPACE = "minelock";

  /** Path of the channel id {@code minelock:m}. */
  public static final String CHANNEL_PATH = "m";

  /**
   * Largest payload body MineLock accepts, in bytes: vanilla's limit for serverbound payloads,
   * applied both ways.
   */
  public static final int MAX_BYTES = 32767;

  private static final int MODE_GROUND = 0;
  private static final int MODE_DASH = 1;

  private PayloadCodec() {}

  /**
   * Writes a payload.
   *
   * @param payload The payload.
   * @param out Where the bytes go.
   */
  public static void write(MineLockPayload payload, ByteWriter out) {
    out.writeByte(payload.type());
    switch (payload) {
      case MineLockPayload.Hello hello -> out.writeVarInt(hello.protocol());
      case MineLockPayload.Settings settings -> writeSettings(settings, out);
      case MineLockPayload.ActionPayload action -> {
        out.writeVarInt(action.clientTick());
        out.writeByte(action.action().id());
        out.writeShort(action.yaw());
        out.writeByte(action.flags());
      }
      case MineLockPayload.Correction correction -> {
        out.writeVarInt(correction.clientTick());
        out.writeDouble(correction.stamina());
        out.writeByte(correction.mode() == MovementMode.DASH ? MODE_DASH : MODE_GROUND);
        out.writeVarInt(correction.dashTick());
        out.writeDouble(correction.dashDirectionX());
        out.writeDouble(correction.dashDirectionZ());
      }
    }
  }

  /**
   * Reads one payload that fills the bytes exactly.
   *
   * @param in The bytes of one payload body.
   * @return The payload.
   * @throws MalformedPayloadException When the bytes are not one payload of this protocol: an
   *     unknown type, a value out of range, too few bytes or bytes left over.
   */
  public static MineLockPayload read(ByteReader in) throws MalformedPayloadException {
    if (in.remaining() > MAX_BYTES) {
      throw new MalformedPayloadException("payload of " + in.remaining() + " bytes");
    }
    int type = in.readUnsignedByte();
    MineLockPayload payload;
    try {
      payload =
          switch (type) {
            case MineLockPayload.Hello.TYPE -> new MineLockPayload.Hello(in.readVarInt());
            case MineLockPayload.Settings.TYPE -> readSettings(in);
            case MineLockPayload.ActionPayload.TYPE ->
                new MineLockPayload.ActionPayload(
                    in.readVarInt(),
                    ActionCode.byId(in.readUnsignedByte()),
                    in.readUnsignedShort(),
                    in.readUnsignedByte());
            case MineLockPayload.Correction.TYPE ->
                new MineLockPayload.Correction(
                    in.readVarInt(),
                    in.readDouble(),
                    readMode(in.readUnsignedByte()),
                    in.readVarInt(),
                    in.readDouble(),
                    in.readDouble());
            default -> throw new MalformedPayloadException("unknown type " + type);
          };
    } catch (IllegalArgumentException error) {
      throw new MalformedPayloadException("type " + type + ": " + error.getMessage());
    }
    if (in.remaining() != 0) {
      throw new MalformedPayloadException(in.remaining() + " bytes left after type " + type);
    }
    return payload;
  }

  private static void writeSettings(MineLockPayload.Settings settings, ByteWriter out) {
    out.writeVarInt(settings.protocol());
    for (ConfigKey key : ConfigKeys.SERVER_KEYS) {
      if (key != ConfigKeys.LOCKS) {
        writeValue(key, settings.server().value(key), out);
      }
    }
    out.writeVarInt(settings.locked().size());
    for (Map.Entry<String, Object> lock : settings.locked().entrySet()) {
      ConfigKey key = ConfigKeys.find(ConfigSide.CLIENT, lock.getKey()).orElseThrow();
      out.writeVarInt(ConfigKeys.CLIENT_KEYS.indexOf(key));
      writeValue(key, lock.getValue(), out);
    }
  }

  private static MineLockPayload.Settings readSettings(ByteReader in)
      throws MalformedPayloadException {
    int protocol = in.readVarInt();
    Map<String, Object> values = new LinkedHashMap<>();
    for (ConfigKey key : ConfigKeys.SERVER_KEYS) {
      if (key != ConfigKeys.LOCKS) {
        values.put(key.name(), readValue(key, in));
      }
    }
    int count = in.readVarInt();
    if (count < 0 || count > ConfigKeys.CLIENT_KEYS.size()) {
      throw new MalformedPayloadException(count + " locked keys");
    }
    List<String> names = new ArrayList<>();
    Map<String, Object> locked = new LinkedHashMap<>();
    for (int i = 0; i < count; i++) {
      int index = in.readVarInt();
      if (index < 0 || index >= ConfigKeys.CLIENT_KEYS.size()) {
        throw new MalformedPayloadException("client key index " + index);
      }
      ConfigKey key = ConfigKeys.CLIENT_KEYS.get(index);
      names.add(key.name());
      locked.put(key.name(), readValue(key, in));
    }
    values.put(ConfigKeys.LOCKS.name(), names);
    Config server = Config.of(ConfigSide.SERVER, values);
    return new MineLockPayload.Settings(protocol, server, locked);
  }

  private static void writeValue(ConfigKey key, Object value, ByteWriter out) {
    switch (key) {
      case ConfigKey.Bool bool -> out.writeByte((Boolean) value ? 1 : 0);
      case ConfigKey.Int number -> out.writeVarInt((Integer) value);
      case ConfigKey.Decimal number -> out.writeDouble((Double) value);
      case ConfigKey.Choice choice -> out.writeByte(choice.choices().indexOf(value));
      case ConfigKey.KeyList list -> throw new IllegalArgumentException("lists are not values");
    }
  }

  private static Object readValue(ConfigKey key, ByteReader in) throws MalformedPayloadException {
    return switch (key) {
      case ConfigKey.Bool bool -> {
        int value = in.readUnsignedByte();
        if (value > 1) {
          throw new MalformedPayloadException(key.name() + ": " + value + " is not 0 or 1");
        }
        yield value == 1;
      }
      case ConfigKey.Int number -> in.readVarInt();
      case ConfigKey.Decimal number -> in.readDouble();
      case ConfigKey.Choice choice -> {
        int index = in.readUnsignedByte();
        if (index >= choice.choices().size()) {
          throw new MalformedPayloadException(key.name() + ": choice " + index);
        }
        yield choice.choices().get(index);
      }
      case ConfigKey.KeyList list -> throw new MalformedPayloadException("lists are not values");
    };
  }

  private static MovementMode readMode(int id) throws MalformedPayloadException {
    return switch (id) {
      case MODE_GROUND -> MovementMode.GROUND;
      case MODE_DASH -> MovementMode.DASH;
      default -> throw new MalformedPayloadException("unknown mode " + id);
    };
  }
}
