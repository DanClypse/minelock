package io.github.danclypse.minelock.config;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import java.util.ArrayList;
import java.util.List;

/**
 * One key of the config matrix: its name in the file, its side, its default and the values it
 * accepts.
 *
 * <p>{@link #read} turns a JSON value into an accepted value: a value of the wrong type takes the
 * default and a value out of range is clamped, each with a line added to {@code issues}. All keys
 * are defined in {@link ConfigKeys}.
 */
public sealed interface ConfigKey
    permits ConfigKey.Bool, ConfigKey.Int, ConfigKey.Decimal, ConfigKey.Choice, ConfigKey.KeyList {

  /**
   * Gives the key's name, as written in the file and in the spec's config matrix.
   *
   * @return The name, such as {@code stamina.max}.
   */
  String name();

  /**
   * Gives the side whose file holds the key.
   *
   * @return The side.
   */
  ConfigSide side();

  /**
   * Tells whether a server can force this key's value on clients through {@code locks}.
   *
   * @return True for client keys the matrix marks as lockable.
   */
  boolean lockable();

  /**
   * Gives the value a missing or unreadable key takes.
   *
   * @return The default, of the type {@link #read} returns.
   */
  Object defaultValue();

  /**
   * Tells whether a value is one this key accepts as it is, without clamping.
   *
   * @param value A value, such as one decoded from a payload.
   * @return True when it has the key's type and lies in its range.
   */
  boolean accepts(Object value);

  /**
   * Turns a JSON value from the file into a value this key accepts.
   *
   * @param json The value in the file.
   * @param issues List to add one line to when the value is replaced or clamped.
   * @return The accepted value: a {@link Boolean}, {@link Integer}, {@link Double}, {@link String}
   *     or list of strings, by the key's type.
   */
  Object read(JsonElement json, List<String> issues);

  /**
   * Turns an accepted value into JSON for the file.
   *
   * @param value A value {@link #read} returned for this key, or its default.
   * @return The JSON value.
   */
  JsonElement write(Object value);

  /**
   * A key that is on or off.
   *
   * @param name The key's name.
   * @param side The side whose file holds it.
   * @param defaultValue The default.
   * @param lockable Whether a server can lock it.
   */
  record Bool(String name, ConfigSide side, Boolean defaultValue, boolean lockable)
      implements ConfigKey {
    @Override
    public boolean accepts(Object value) {
      return value instanceof Boolean;
    }

    @Override
    public Object read(JsonElement json, List<String> issues) {
      if (json.isJsonPrimitive() && json.getAsJsonPrimitive().isBoolean()) {
        return json.getAsBoolean();
      }
      issues.add(name + ": " + json + " is not true or false, using " + defaultValue);
      return defaultValue;
    }

    @Override
    public JsonElement write(Object value) {
      return new JsonPrimitive((Boolean) value);
    }
  }

  /**
   * A whole number within a range.
   *
   * @param name The key's name.
   * @param side The side whose file holds it.
   * @param defaultValue The default.
   * @param min The smallest accepted value.
   * @param max The largest accepted value.
   * @param lockable Whether a server can lock it.
   */
  record Int(String name, ConfigSide side, Integer defaultValue, int min, int max, boolean lockable)
      implements ConfigKey {
    @Override
    public boolean accepts(Object value) {
      return value instanceof Integer number && number >= min && number <= max;
    }

    @Override
    public Object read(JsonElement json, List<String> issues) {
      if (!isFiniteNumber(json)) {
        issues.add(name + ": " + json + " is not a number, using " + defaultValue);
        return defaultValue;
      }
      double number = json.getAsDouble();
      long rounded = Math.round(number);
      int clamped = (int) Math.max(min, Math.min(max, rounded));
      if (rounded != number) {
        issues.add(name + ": " + json + " is not a whole number, using " + clamped);
      } else if (clamped != rounded) {
        issues.add(name + ": " + json + " is outside " + min + " to " + max + ", using " + clamped);
      }
      return clamped;
    }

    @Override
    public JsonElement write(Object value) {
      return new JsonPrimitive((Integer) value);
    }
  }

  /**
   * A decimal number within a range.
   *
   * @param name The key's name.
   * @param side The side whose file holds it.
   * @param defaultValue The default.
   * @param min The smallest accepted value.
   * @param max The largest accepted value.
   * @param lockable Whether a server can lock it.
   */
  record Decimal(
      String name, ConfigSide side, Double defaultValue, double min, double max, boolean lockable)
      implements ConfigKey {
    @Override
    public boolean accepts(Object value) {
      return value instanceof Double number && number >= min && number <= max;
    }

    @Override
    public Object read(JsonElement json, List<String> issues) {
      if (!isFiniteNumber(json)) {
        issues.add(name + ": " + json + " is not a number, using " + defaultValue);
        return defaultValue;
      }
      double number = json.getAsDouble();
      double clamped = Math.max(min, Math.min(max, number));
      if (clamped != number) {
        issues.add(name + ": " + json + " is outside " + min + " to " + max + ", using " + clamped);
      }
      return clamped;
    }

    @Override
    public JsonElement write(Object value) {
      return new JsonPrimitive((Double) value);
    }
  }

  /**
   * One word out of a fixed set.
   *
   * @param name The key's name.
   * @param side The side whose file holds it.
   * @param defaultValue The default, one of {@code choices}.
   * @param choices The accepted words.
   * @param lockable Whether a server can lock it.
   */
  record Choice(
      String name, ConfigSide side, String defaultValue, List<String> choices, boolean lockable)
      implements ConfigKey {
    /**
     * Checks that the default is one of the choices.
     *
     * @throws IllegalArgumentException When {@code defaultValue} is not in {@code choices}.
     */
    public Choice {
      choices = List.copyOf(choices);
      if (!choices.contains(defaultValue)) {
        throw new IllegalArgumentException(name + ": default is not a choice");
      }
    }

    @Override
    public boolean accepts(Object value) {
      return value instanceof String word && choices.contains(word);
    }

    @Override
    public Object read(JsonElement json, List<String> issues) {
      if (json.isJsonPrimitive() && json.getAsJsonPrimitive().isString()) {
        String word = json.getAsString();
        if (choices.contains(word)) {
          return word;
        }
      }
      issues.add(name + ": " + json + " is not one of " + choices + ", using " + defaultValue);
      return defaultValue;
    }

    @Override
    public JsonElement write(Object value) {
      return new JsonPrimitive((String) value);
    }
  }

  /**
   * A list of lockable client key names: the server's {@code locks}.
   *
   * @param name The key's name.
   * @param side The side whose file holds it.
   */
  record KeyList(String name, ConfigSide side) implements ConfigKey {
    @Override
    public boolean lockable() {
      return false;
    }

    @Override
    public List<String> defaultValue() {
      return List.of();
    }

    @Override
    public boolean accepts(Object value) {
      if (!(value instanceof List<?> names) || names.stream().distinct().count() != names.size()) {
        return false;
      }
      for (Object keyName : names) {
        if (!(keyName instanceof String text)
            || !ConfigKeys.find(ConfigSide.CLIENT, text).map(ConfigKey::lockable).orElse(false)) {
          return false;
        }
      }
      return true;
    }

    @Override
    public Object read(JsonElement json, List<String> issues) {
      if (!json.isJsonArray()) {
        issues.add(name + ": " + json + " is not a list of client keys, using []");
        return List.of();
      }
      List<String> names = new ArrayList<>();
      for (JsonElement element : json.getAsJsonArray()) {
        String keyName =
            element.isJsonPrimitive() && element.getAsJsonPrimitive().isString()
                ? element.getAsString()
                : null;
        if (keyName != null
            && ConfigKeys.find(ConfigSide.CLIENT, keyName).map(ConfigKey::lockable).orElse(false)
            && !names.contains(keyName)) {
          names.add(keyName);
        } else {
          issues.add(name + ": " + element + " is not a lockable client key, left out");
        }
      }
      return List.copyOf(names);
    }

    @Override
    public JsonElement write(Object value) {
      JsonArray array = new JsonArray();
      for (Object keyName : (List<?>) value) {
        array.add((String) keyName);
      }
      return array;
    }
  }

  private static boolean isFiniteNumber(JsonElement json) {
    return json.isJsonPrimitive()
        && json.getAsJsonPrimitive().isNumber()
        && Double.isFinite(json.getAsDouble());
  }
}
