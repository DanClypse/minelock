package io.github.danclypse.minelock.fabric.course;

import java.util.List;

/**
 * A station of the movement course, in the course's local coordinates.
 *
 * <p>Local coordinates count blocks from the course origin: {@code right} to the right of the
 * course's forward direction, {@code up} above the floor and {@code ahead} along the forward
 * direction. Each station starts at a lime start line at {@code ahead} 0, three blocks wide from
 * {@code right} to {@code right + 2}, with its sign to the left of the line.
 *
 * @param id Short name used in the sign's translation keys, {@code minelock.course.<id>.<line>}.
 * @param right Right offset of the station's leftmost run column, in blocks.
 * @param length Number of floor rows from the start line onward, in blocks.
 * @param lines English text of the sign's 4 lines, shown where the translation is missing (vanilla
 *     clients); the same text is in {@code assets/minelock/lang/en_us.json}.
 */
public record CourseStation(String id, int right, int length, List<String> lines) {
  /** Number of sign lines, each a translation key. */
  public static final int SIGN_LINES = 4;

  /**
   * Checks that the station has one English text per sign line.
   *
   * @throws IllegalArgumentException When {@code lines} does not hold {@value #SIGN_LINES} lines.
   */
  public CourseStation {
    if (lines.size() != SIGN_LINES) {
      throw new IllegalArgumentException("A sign has " + SIGN_LINES + " lines: " + id);
    }
    lines = List.copyOf(lines);
  }

  /**
   * Gives the translation key of one line of the station's sign.
   *
   * @param line Line index, 0 to 3.
   * @return The key, such as {@code minelock.course.dash.1} for line 0.
   */
  public String signKey(int line) {
    return "minelock.course." + id + "." + (line + 1);
  }
}
