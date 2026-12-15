package io.github.danclypse.minelock;

/**
 * Identifiers that every MineLock module shares.
 *
 * <p>The mod id is a contract: changing it breaks configs, payload ids and key mapping ids.
 */
public final class MineLockIds {
  /** The mod id, as written in each loader's mod metadata. */
  public static final String MOD_ID = "minelock";

  /** The mod's display name. */
  public static final String MOD_NAME = "MineLock";

  private MineLockIds() {}
}
