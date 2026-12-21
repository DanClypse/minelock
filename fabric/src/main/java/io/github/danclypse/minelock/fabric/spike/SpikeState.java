package io.github.danclypse.minelock.fabric.spike;

/** Mutable switches that the spike's game test sets on the client thread; throwaway. */
public final class SpikeState {
  /** Ticks of set velocity left; each travel call uses one. */
  public static int dashTicks;

  /** Set horizontal velocity on x, in blocks per tick. */
  public static double dashX;

  /** Set horizontal velocity on z, in blocks per tick. */
  public static double dashZ;

  /** Whether this tick's travel runs under a set velocity. */
  public static boolean dashThisTick;

  /** Ticks with gravity off left. */
  public static int gravityOffTicks;

  /** Whether this tick's travel runs with gravity off. */
  public static boolean gravityOffThisTick;

  /** Whether airborne horizontal decay uses MineLock's drag instead of vanilla's 0.91. */
  public static boolean airDrag;

  /** Whether the sprint jump boost is dropped. */
  public static boolean noSprintBoost;

  /** MineLock's air drag factor per tick (design, values per tick). */
  public static final double AIR_DRAG = 0.989679;

  private SpikeState() {}

  /** Clears every switch. */
  public static void reset() {
    dashTicks = 0;
    dashThisTick = false;
    gravityOffTicks = 0;
    gravityOffThisTick = false;
    airDrag = false;
    noSprintBoost = false;
  }
}
