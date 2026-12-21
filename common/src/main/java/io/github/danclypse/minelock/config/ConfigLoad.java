package io.github.danclypse.minelock.config;

import java.util.List;

/**
 * The result of reading a config: the values to use and what was wrong with the file.
 *
 * @param config The values to use: the file's values, accepted or clamped, and defaults for the
 *     rest.
 * @param issues One line per value replaced, clamped or left out, and per unknown key kept, ready
 *     for the log. Empty when the file was fine.
 * @param malformed True when the text was not a JSON object, so every value is a default and the
 *     file must not be overwritten.
 */
public record ConfigLoad(Config config, List<String> issues, boolean malformed) {
  /**
   * Copies the issues so the record stays immutable.
   *
   * @throws NullPointerException When {@code config} or {@code issues} is null.
   */
  public ConfigLoad {
    java.util.Objects.requireNonNull(config);
    issues = List.copyOf(issues);
  }
}
