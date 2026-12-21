package io.github.danclypse.minelock.core;

/** The state a player's movement is in (docs/DESIGN.md, States). */
public enum MovementMode {
  /** Walking, automatic sprint or crouch, on the ground or falling, with no MineLock move. */
  GROUND,
  /** A ground dash: a set horizontal velocity for a fixed number of ticks. */
  DASH
}
