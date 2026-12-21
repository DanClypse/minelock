package io.github.danclypse.minelock.config;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Loads a side's config file from the game's config folder, writing it when needed.
 *
 * <p>A missing file is written with the defaults (AC-114). A file that reads with issues is written
 * back with the values in use, so it shows every key and the clamped values; unknown keys stay. A
 * malformed file is never overwritten. Reading and writing errors become issues, never exceptions,
 * so the game always starts.
 */
public final class ConfigFile {
  private ConfigFile() {}

  /**
   * Loads one side's config from its file in a config folder.
   *
   * @param configDir The game's config folder.
   * @param side The side to load.
   * @return The values to use and the issues found, ready for the log.
   */
  public static ConfigLoad load(Path configDir, ConfigSide side) {
    Path file = configDir.resolve(side.fileName());
    if (!Files.exists(file)) {
      Config defaults = Config.defaults(side);
      List<String> issues = new ArrayList<>();
      save(file, defaults, issues);
      return new ConfigLoad(defaults, issues, false);
    }
    String text;
    try {
      text = Files.readString(file, StandardCharsets.UTF_8);
    } catch (IOException error) {
      return new ConfigLoad(
          Config.defaults(side),
          List.of("could not read " + file + ", using every default: " + error),
          true);
    }
    ConfigLoad load = ConfigJson.read(side, text);
    if (load.malformed() || load.issues().isEmpty()) {
      return load;
    }
    List<String> issues = new ArrayList<>(load.issues());
    save(file, load.config(), issues);
    return new ConfigLoad(load.config(), issues, false);
  }

  private static void save(Path file, Config config, List<String> issues) {
    try {
      Files.createDirectories(file.getParent());
      Files.writeString(file, ConfigJson.write(config), StandardCharsets.UTF_8);
    } catch (IOException error) {
      issues.add("could not write " + file + ": " + error);
    }
  }
}
