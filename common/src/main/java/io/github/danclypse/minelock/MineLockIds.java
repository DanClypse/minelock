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

  /**
   * The id of the required client resource pack that serves the jar's assets (H-34). It differs
   * from the mod id, which Fabric API gives its own pack of each mod's assets.
   */
  public static final String BUILT_IN_PACK_ID = "minelock_builtin";

  private MineLockIds() {}
}
