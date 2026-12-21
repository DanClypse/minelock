package io.github.danclypse.minelock.net;

import io.github.danclypse.minelock.config.Config;
import io.github.danclypse.minelock.config.ConfigKey;
import io.github.danclypse.minelock.config.ConfigKeys;
import io.github.danclypse.minelock.config.ConfigSide;
import io.github.danclypse.minelock.core.MovementMode;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * One payload on {@code minelock:m}, as the design's payload table lists them; {@link PayloadCodec}
 * writes and reads them.
 */
public sealed interface MineLockPayload
    permits MineLockPayload.Hello,
        MineLockPayload.Settings,
        MineLockPayload.ActionPayload,
        MineLockPayload.Correction {

  /**
   * Gives the type byte the payload starts with.
   *
   * @return 0 for hello, 1 for settings, 2 for action, 3 for correction.
   */
  int type();

  /**
   * Client to server at login: the client runs MineLock with this protocol.
   *
   * @param protocol The client's {@link PayloadCodec#PROTOCOL}.
   */
  record Hello(int protocol) implements MineLockPayload {
    /** The type byte of hello. */
    public static final int TYPE = 0;

    @Override
    public int type() {
      return TYPE;
    }
  }

  /**
   * Server to client after a hello: the server's gameplay keys and the client keys it locks, with
   * the value each lock forces (AC-112, AC-113).
   *
   * @param protocol The server's {@link PayloadCodec#PROTOCOL}.
   * @param server The server's config; its {@code locks} names the locked keys.
   * @param locked The forced value of each locked client key, by name, in the order of {@code
   *     locks}.
   */
  record Settings(int protocol, Config server, Map<String, Object> locked)
      implements MineLockPayload {
    /** The type byte of settings. */
    public static final int TYPE = 1;

    /**
     * Checks that {@code locked} holds exactly the keys of {@code locks}, each with a value the key
     * accepts.
     *
     * @throws IllegalArgumentException When the config is not a server config, or a locked key has
     *     no value, a refused value, or is not in {@code locks}.
     */
    public Settings {
      if (server.side() != ConfigSide.SERVER) {
        throw new IllegalArgumentException("settings need the server config");
      }
      Map<String, Object> ordered = new LinkedHashMap<>();
      for (String name : server.get(ConfigKeys.LOCKS)) {
        ConfigKey key = ConfigKeys.find(ConfigSide.CLIENT, name).orElseThrow();
        Object value = locked.get(name);
        if (!key.accepts(value)) {
          throw new IllegalArgumentException(name + ": " + value + " is not accepted");
        }
        ordered.put(name, value);
      }
      if (ordered.size() != locked.size()) {
        throw new IllegalArgumentException("locked holds keys that locks does not name");
      }
      locked = Collections.unmodifiableMap(ordered);
    }

    /**
     * Builds the settings a server sends: its config, and each key it locks at that key's default
     * from the spec's config matrix (issue #87 asks whether a server should choose the value).
     *
     * @param server The server config.
     * @return The settings payload, at {@link PayloadCodec#PROTOCOL}.
     * @throws IllegalArgumentException When the config is not a server config.
     */
    public static Settings of(Config server) {
      Map<String, Object> locked = new LinkedHashMap<>();
      if (server.side() == ConfigSide.SERVER) {
        for (String name : server.get(ConfigKeys.LOCKS)) {
          locked.put(name, ConfigKeys.find(ConfigSide.CLIENT, name).orElseThrow().defaultValue());
        }
      }
      return new Settings(PayloadCodec.PROTOCOL, server, locked);
    }

    /**
     * Applies the locked keys to a client config: the client uses the server's value for each.
     *
     * @param client The client's own config.
     * @return The config the client uses on this server.
     * @throws IllegalArgumentException When the config is not a client config.
     */
    public Config lock(Config client) {
      if (client.side() != ConfigSide.CLIENT) {
        throw new IllegalArgumentException("locks apply to the client config");
      }
      if (locked.isEmpty()) {
        return client;
      }
      Map<String, Object> values = new LinkedHashMap<>();
      for (ConfigKey key : ConfigKeys.CLIENT_KEYS) {
        values.put(key.name(), locked.getOrDefault(key.name(), client.value(key)));
      }
      return Config.of(ConfigSide.CLIENT, values);
    }

    @Override
    public int type() {
      return TYPE;
    }
  }

  /**
   * Client to server: an action the client took on one of its ticks, sent before that tick's move
   * packet.
   *
   * @param clientTick The client's tick count since login, 0 or more.
   * @param action What the client did.
   * @param yaw Direction of the action in units of 1/65536 turn, 0 to 65535; see {@link
   *     #yawUnits(double)}.
   * @param flags {@link #CROUCH}, {@link #JUMP} and {@link #LEFT}, or 0.
   */
  record ActionPayload(int clientTick, ActionCode action, int yaw, int flags)
      implements MineLockPayload {
    /** The type byte of action. */
    public static final int TYPE = 2;

    /** Flag: crouch was held. */
    public static final int CROUCH = 1;

    /** Flag: jump was held. */
    public static final int JUMP = 2;

    /** Flag: the sideways input pointed left. */
    public static final int LEFT = 4;

    /** All flags together; other bits are refused. */
    public static final int ALL_FLAGS = CROUCH | JUMP | LEFT;

    /**
     * Checks the ranges.
     *
     * @throws IllegalArgumentException When a value is out of its range.
     */
    public ActionPayload {
      if (clientTick < 0 || yaw < 0 || yaw > 0xFFFF || (flags & ~ALL_FLAGS) != 0) {
        throw new IllegalArgumentException("action payload out of range");
      }
      Objects.requireNonNull(action);
    }

    /**
     * Turns a yaw in degrees into payload units, 1/65536 of a turn.
     *
     * @param degrees Yaw in degrees, any value.
     * @return Units, 0 to 65535.
     */
    public static int yawUnits(double degrees) {
      return (int) Math.round(degrees / 360.0 * 65536.0) & 0xFFFF;
    }

    /**
     * Gives the direction in degrees.
     *
     * @return Yaw in degrees, 0 up to 360.
     */
    public double yawDegrees() {
      return yaw * 360.0 / 65536.0;
    }

    @Override
    public int type() {
      return TYPE;
    }
  }

  /**
   * Server to client: the server's copy of the client's movement state at a client tick, which the
   * client takes before it replays its later inputs (AC-110).
   *
   * @param clientTick The client tick the state belongs to.
   * @param stamina Stamina, in points, 0 to 10.
   * @param mode The movement mode.
   * @param dashTick Ticks into the dash, 0 or more.
   * @param dashDirectionX The x part of the dash direction, a unit vector.
   * @param dashDirectionZ The z part of the dash direction.
   */
  record Correction(
      int clientTick,
      double stamina,
      MovementMode mode,
      int dashTick,
      double dashDirectionX,
      double dashDirectionZ)
      implements MineLockPayload {
    /** The type byte of correction. */
    public static final int TYPE = 3;

    /**
     * Checks the ranges.
     *
     * @throws IllegalArgumentException When a value is out of its range or not a number.
     */
    public Correction {
      if (clientTick < 0
          || !(stamina >= 0 && stamina <= 10)
          || dashTick < 0
          || !Double.isFinite(dashDirectionX)
          || !Double.isFinite(dashDirectionZ)) {
        throw new IllegalArgumentException("correction out of range");
      }
      Objects.requireNonNull(mode);
    }

    @Override
    public int type() {
      return TYPE;
    }
  }
}
