package io.github.danclypse.minelock.core;

/** What a tick of {@link MovementCore#tick} decided, for feedback and the action payload. */
public enum TickEvent {
  /** No action started and none failed. */
  NONE,
  /** A ground dash started this tick. */
  DASH_STARTED,
  /**
   * An action was asked for and refused for lack of stamina; the failed action feedback plays
   * (AC-14).
   */
  ACTION_FAILED
}
