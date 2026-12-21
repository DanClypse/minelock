package io.github.danclypse.minelock.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Reads and writes a side's config as JSON: one flat object whose members are the keys of the
 * config matrix, named as there, such as {@code "stamina.max": 3}.
 *
 * <p>Reading never fails: a missing key takes its default, a value of the wrong type takes the
 * default, a value out of range is clamped, and an unknown key is kept; each adds a line to the
 * issues. Text that is not a JSON object gives the defaults and is marked malformed.
 */
public final class ConfigJson {
  private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

  private ConfigJson() {}

  /**
   * Reads a side's config from the text of its file.
   *
   * @param side The side the file belongs to.
   * @param text The file's text.
   * @return The values to use and the issues found.
   */
  public static ConfigLoad read(ConfigSide side, String text) {
    List<String> issues = new ArrayList<>();
    JsonObject object;
    try {
      JsonElement root = JsonParser.parseString(text);
      if (!root.isJsonObject()) {
        issues.add(side.fileName() + " is not a JSON object, using every default");
        return new ConfigLoad(Config.defaults(side), issues, true);
      }
      object = root.getAsJsonObject();
    } catch (JsonParseException error) {
      issues.add(
          side.fileName() + " is not valid JSON, using every default: " + error.getMessage());
      return new ConfigLoad(Config.defaults(side), issues, true);
    }
    Map<String, Object> values = new LinkedHashMap<>();
    List<String> missing = new ArrayList<>();
    for (ConfigKey key : ConfigKeys.of(side)) {
      JsonElement json = object.get(key.name());
      if (json == null || json.isJsonNull()) {
        missing.add(key.name());
        values.put(key.name(), key.defaultValue());
      } else {
        values.put(key.name(), key.read(json, issues));
      }
    }
    // One line for every missing key, so a short hand written file does not flood the log.
    if (!missing.isEmpty()) {
      issues.add("missing keys, using their defaults: " + String.join(", ", missing));
    }
    Map<String, JsonElement> unknown = new LinkedHashMap<>();
    for (Map.Entry<String, JsonElement> member : object.entrySet()) {
      if (!values.containsKey(member.getKey())) {
        issues.add(member.getKey() + ": unknown key, kept as it is");
        unknown.put(member.getKey(), member.getValue());
      }
    }
    return new ConfigLoad(new Config(side, values, unknown), issues, false);
  }

  /**
   * Writes a config as the text of its file: its keys in file order, then the unknown keys.
   *
   * @param config The config to write.
   * @return Pretty printed JSON, ending with a line break.
   */
  public static String write(Config config) {
    JsonObject object = new JsonObject();
    for (ConfigKey key : ConfigKeys.of(config.side())) {
      object.add(key.name(), key.write(config.value(key)));
    }
    config.unknownKeys().forEach(object::add);
    return GSON.toJson(object) + "\n";
  }
}
