package io.github.danclypse.minelock.core;

/** What happened when an action asked for its stamina. */
public enum SpendResult {
  /** The cost was taken; the action happens. */
  SPENT,
  /** Stamina is unlimited (creative or spectator mode); the action happens and nothing is taken. */
  FREE,
  /**
   * Stamina is below the cost; the action does not happen, nothing is taken, and the failed action
   * feedback plays (AC-14).
   */
  NOT_ENOUGH;

  /**
   * Tells whether the action goes ahead.
   *
   * @return True for {@link #SPENT} and {@link #FREE}.
   */
  public boolean allowed() {
    return this != NOT_ENOUGH;
  }
}
