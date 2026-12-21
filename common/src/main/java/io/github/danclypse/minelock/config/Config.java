package io.github.danclypse.minelock.config;

import com.google.gson.JsonElement;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * The values of one side's config: one accepted value per key, plus unknown keys kept from the
 * file.
 *
 * <p>Immutable. Reading a value allocates nothing, so it is safe in per tick paths. Build one with
 * {@link #defaults} or {@link ConfigJson#read}.
 */
public final class Config {
  private final ConfigSide side;
  private final Map<String, Object> values;
  private final Map<String, JsonElement> unknown;

  Config(ConfigSide side, Map<String, Object> values, Map<String, JsonElement> unknown) {
    this.side = side;
    this.values = Collections.unmodifiableMap(new LinkedHashMap<>(values));
    Map<String, JsonElement> copies = new LinkedHashMap<>();
    unknown.forEach((name, json) -> copies.put(name, json.deepCopy()));
    this.unknown = Collections.unmodifiableMap(copies);
  }

  /**
   * Gives a side's config with every key at its default.
   *
   * @param side The side.
   * @return The defaults, with no unknown keys.
   */
  public static Config defaults(ConfigSide side) {
    Map<String, Object> values = new LinkedHashMap<>();
    for (ConfigKey key : ConfigKeys.of(side)) {
      values.put(key.name(), key.defaultValue());
    }
    return new Config(side, values, Map.of());
  }

  /**
   * Builds a side's config from a value for each of its keys, such as values decoded from a
   * payload.
   *
   * @param side The side.
   * @param values One value per key of the side, by key name, each one the key {@link
   *     ConfigKey#accepts}.
   * @return The config, with no unknown keys.
   * @throws IllegalArgumentException When a key is missing, a value is refused, or a name is not a
   *     key of the side.
   */
  public static Config of(ConfigSide side, Map<String, Object> values) {
    Map<String, Object> checked = new LinkedHashMap<>();
    for (ConfigKey key : ConfigKeys.of(side)) {
      Object value = values.get(key.name());
      if (!key.accepts(value)) {
        throw new IllegalArgumentException(key.name() + ": " + value + " is not accepted");
      }
      checked.put(key.name(), value instanceof List<?> list ? List.copyOf(list) : value);
    }
    if (checked.size() != values.size()) {
      throw new IllegalArgumentException("values hold names that are not " + side + " keys");
    }
    return new Config(side, checked, Map.of());
  }

  /**
   * Gives the side this config belongs to.
   *
   * @return The side.
   */
  public ConfigSide side() {
    return side;
  }

  /**
   * Reads an on or off key.
   *
   * @param key A key of this config's side.
   * @return Its value.
   * @throws IllegalArgumentException When the key belongs to the other side.
   */
  public boolean get(ConfigKey.Bool key) {
    return (Boolean) value(key);
  }

  /**
   * Reads a whole number key.
   *
   * @param key A key of this config's side.
   * @return Its value, within the key's range.
   * @throws IllegalArgumentException When the key belongs to the other side.
   */
  public int get(ConfigKey.Int key) {
    return (Integer) value(key);
  }

  /**
   * Reads a decimal key.
   *
   * @param key A key of this config's side.
   * @return Its value, within the key's range.
   * @throws IllegalArgumentException When the key belongs to the other side.
   */
  public double get(ConfigKey.Decimal key) {
    return (Double) value(key);
  }

  /**
   * Reads a key that holds one word of a set.
   *
   * @param key A key of this config's side.
   * @return Its value, one of the key's choices.
   * @throws IllegalArgumentException When the key belongs to the other side.
   */
  public String get(ConfigKey.Choice key) {
    return (String) value(key);
  }

  /**
   * Reads a list of client key names, such as the server's {@code locks}.
   *
   * @param key A key of this config's side.
   * @return Its value, an unmodifiable list of lockable client key names without repeats.
   * @throws IllegalArgumentException When the key belongs to the other side.
   */
  @SuppressWarnings("unchecked")
  public List<String> get(ConfigKey.KeyList key) {
    return (List<String>) value(key);
  }

  /**
   * Reads any key's value, as {@link ConfigKey#read} returns it.
   *
   * @param key A key of this config's side.
   * @return Its value.
   * @throws IllegalArgumentException When the key belongs to the other side.
   */
  public Object value(ConfigKey key) {
    if (key.side() != side) {
      throw new IllegalArgumentException(key.name() + " is not a " + side + " key");
    }
    return values.get(key.name());
  }

  /**
   * Gives the keys in the file that MineLock does not know, kept so that saving keeps them.
   *
   * @return Unmodifiable map from name to a copy of the value, in file order.
   */
  public Map<String, JsonElement> unknownKeys() {
    Map<String, JsonElement> copies = new LinkedHashMap<>();
    unknown.forEach((name, json) -> copies.put(name, json.deepCopy()));
    return Collections.unmodifiableMap(copies);
  }

  @Override
  public boolean equals(Object other) {
    return other instanceof Config config
        && side == config.side
        && values.equals(config.values)
        && unknown.equals(config.unknown);
  }

  @Override
  public int hashCode() {
    return Objects.hash(side, values, unknown);
  }

  @Override
  public String toString() {
    return "Config" + values + (unknown.isEmpty() ? "" : " unknown " + unknown);
  }
}
