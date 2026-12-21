package io.github.danclypse.minelock.net;

import io.github.danclypse.minelock.core.Action;

/**
 * The action byte of an action payload: every action, and every slide or mantle start and end.
 *
 * <p>Each id is a contract; new codes take new ids.
 */
public enum ActionCode {
  /** A ground or air dash. */
  DASH(0),
  /** A jump in the air. */
  AIR_JUMP(1),
  /** The jump of a dash jump. */
  DASH_JUMP(2),
  /** A dash straight down. */
  DOWN_DASH(3),
  /** A wall jump. */
  WALL_JUMP(4),
  /** A slide starts. */
  SLIDE_START(5),
  /** A slide ends. */
  SLIDE_END(6),
  /** A mantle starts. */
  MANTLE_START(7),
  /** A mantle ends. */
  MANTLE_END(8);

  private static final ActionCode[] BY_ID = values();

  private final int id;

  ActionCode(int id) {
    this.id = id;
  }

  /**
   * Gives the byte that stands for this code in a payload.
   *
   * @return The id, 0 to 255.
   */
  public int id() {
    return id;
  }

  /**
   * Finds the code of an id.
   *
   * @param id The byte read from a payload.
   * @return The code.
   * @throws MalformedPayloadException When no code has that id.
   */
  public static ActionCode byId(int id) throws MalformedPayloadException {
    for (ActionCode code : BY_ID) {
      if (code.id == id) {
        return code;
      }
    }
    throw new MalformedPayloadException("unknown action " + id);
  }

  /**
   * Gives the code of a stamina action of the movement core.
   *
   * @param action The action.
   * @return Its code.
   */
  public static ActionCode of(Action action) {
    return switch (action) {
      case DASH -> DASH;
      case AIR_JUMP -> AIR_JUMP;
      case DASH_JUMP -> DASH_JUMP;
      case DOWN_DASH -> DOWN_DASH;
      case WALL_JUMP -> WALL_JUMP;
    };
  }
}
