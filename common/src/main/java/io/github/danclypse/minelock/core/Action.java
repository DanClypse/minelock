package io.github.danclypse.minelock.core;

/** A movement action that can cost stamina (docs/SPEC.md, REQ-STAM-02). */
public enum Action {
  /** A ground dash or an air dash. */
  DASH,
  /** A jump in the air. */
  AIR_JUMP,
  /** The jump of a dash jump, on top of the dash that started it. */
  DASH_JUMP,
  /** A dash straight down in the air. */
  DOWN_DASH,
  /** A wall jump after the first in an airtime. */
  WALL_JUMP
}
