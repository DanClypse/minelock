package io.github.danclypse.minelock.core;

/**
 * The ground dash of a session: its speed and length.
 *
 * @param groundDashSpeed Horizontal speed of the dash, in blocks per tick.
 * @param groundDashTicks Ticks the dash lasts.
 */
public record DashRules(double groundDashSpeed, int groundDashTicks) {
  /** Deadlock's ground dash distance in meters (docs/PARITY.md, ground dash distance). */
  public static final double GROUND_DASH_METERS = 10.0;

  /** Ground dash length in ticks: 0.68 s (docs/PARITY.md, ground dash duration). */
  public static final int GROUND_DASH_TICKS = 14;

  /**
   * First dash tick of the dash jump window, counted from 0 on the tick the dash starts: 0.30 s
   * (AC-26; docs/PARITY.md, dash jump window).
   */
  public static final int DASH_JUMP_FIRST_TICK = 6;

  /** Last dash tick of the dash jump window, inclusive: 0.50 s, 5 ticks in all (AC-26). */
  public static final int DASH_JUMP_LAST_TICK = 10;

  /** The defaults at the default speed scale of 0.635: 0.4536 b/t for 14 ticks (AC-16). */
  public static final DashRules DEFAULTS = forSpeedScale(0.635);

  /**
   * Checks the values.
   *
   * @throws IllegalArgumentException When the speed is not above 0 or the length is below 1 tick.
   */
  public DashRules {
    if (!(groundDashSpeed > 0)) {
      throw new IllegalArgumentException("groundDashSpeed must be above 0: " + groundDashSpeed);
    }
    if (groundDashTicks < 1) {
      throw new IllegalArgumentException("groundDashTicks must be 1 or more: " + groundDashTicks);
    }
  }

  /**
   * Converts Deadlock's ground dash with a speed scale: the distance times the scale, over the
   * dash's ticks (docs/DESIGN.md, Conversion).
   *
   * @param speedScale The server key {@code speedScale}, Minecraft blocks per Deadlock meter for
   *     horizontal distances.
   * @return The dash rules.
   */
  public static DashRules forSpeedScale(double speedScale) {
    return new DashRules(GROUND_DASH_METERS * speedScale / GROUND_DASH_TICKS, GROUND_DASH_TICKS);
  }
}
