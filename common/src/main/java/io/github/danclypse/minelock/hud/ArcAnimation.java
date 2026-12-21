package io.github.danclypse.minelock.hud;

import io.github.danclypse.minelock.core.DashRules;

/**
 * The stamina arc's animation state for one client: when stamina was last spent, when an action
 * last failed, when the dash jump window last closed and since when stamina has been full, with the
 * values each frame draws from (REQ-HUD-02, AC-82, AC-86).
 *
 * <p>Mutable and reused; times are milliseconds on one clock the caller chooses. Client render
 * thread only. Queries allocate nothing. Curves between the measured points are linear, since the
 * captures give only those points.
 */
public final class ArcAnimation {
  /** Time the filled parts take to regrow after a spend and reach their overshoot, in ms. */
  public static final double REGROW_MS = 180;

  /** Time after a spend when the filled parts have settled at their normal thickness, in ms. */
  public static final double SETTLED_MS = 195;

  /** Thickness of the filled parts at the end of the regrow, against normal (PARITY: about 1.2). */
  public static final double OVERSHOOT = 1.2;

  /** Time the arc takes to darken from cyan back to its stamina state after the window, in ms. */
  public static final double WINDOW_FADE_MS = 33;

  /** Time the failed action flash stays fully red, in ms (AC-86). */
  public static final double FAIL_HOLD_MS = 50;

  /** Time after a failed action when the red flash is gone, in ms (AC-86). */
  public static final double FAIL_GONE_MS = 90;

  /** Time the arc shakes after a failed action, in ms (AC-86). */
  public static final double SHAKE_MS = 250;

  /** Time each side of the shake lasts, one and a half frames at 60 frames per second, in ms. */
  public static final double SHAKE_STEP_MS = 25;

  /** Sideways shake of the whole arc, in fractions of the screen height (AC-86: 0.002 S). */
  public static final double SHAKE_AMPLITUDE = 0.002;

  /** Time at full stamina before the arc fades, with {@code hud.fadeWhenFull} on, in ms (AC-82). */
  public static final double FULL_FADE_DELAY_MS = 3000;

  /** Time the arc takes to fade out once the delay has passed, in ms (AC-82). */
  public static final double FULL_FADE_MS = 300;

  private boolean spent;
  private long spendMs;
  private boolean failed;
  private long failMs;
  private boolean inWindow;
  private boolean windowClosed;
  private long windowClosedMs;
  private boolean full;
  private long fullSinceMs;

  /** Creates the state of an arc at rest: no spend, failure or window yet. */
  public ArcAnimation() {}

  /**
   * Tells whether the dash jump window shows on the arc this tick: ticks 6 through 10 of a ground
   * dash, and only when the jump's cost is left after the dash (AC-79; REQ-HUD-02).
   *
   * @param inGroundDash Whether the player is in a ground dash.
   * @param dashTick The dash's tick, 0 on the tick it starts.
   * @param stamina Stamina after the dash, in points.
   * @param dashJumpCost Points the jump of a dash jump costs.
   * @return True while the arc turns cyan.
   */
  public static boolean dashJumpWindow(
      boolean inGroundDash, int dashTick, double stamina, double dashJumpCost) {
    return inGroundDash
        && dashTick >= DashRules.DASH_JUMP_FIRST_TICK
        && dashTick <= DashRules.DASH_JUMP_LAST_TICK
        && stamina >= dashJumpCost;
  }

  /**
   * Records that stamina was spent: every section collapses to the empty track at once.
   *
   * @param nowMs The time, in ms.
   */
  public void spend(long nowMs) {
    spent = true;
    spendMs = nowMs;
  }

  /**
   * Records a failed action: the red flash and the shake start.
   *
   * @param nowMs The time, in ms.
   */
  public void fail(long nowMs) {
    failed = true;
    failMs = nowMs;
  }

  /**
   * Tells the animation whether the dash jump window shows, once per frame, so it can time the fade
   * after the window closes.
   *
   * @param windowNow Whether {@link #dashJumpWindow} holds now.
   * @param nowMs The time, in ms.
   */
  public void window(boolean windowNow, long nowMs) {
    if (inWindow && !windowNow) {
      windowClosed = true;
      windowClosedMs = nowMs;
    }
    inWindow = windowNow;
  }

  /**
   * Tells the animation whether stamina is full, once per frame, so it can time the fade of {@code
   * hud.fadeWhenFull}.
   *
   * @param fullNow Whether stamina is at its maximum now.
   * @param nowMs The time, in ms.
   */
  public void full(boolean fullNow, long nowMs) {
    if (fullNow && !full) {
      fullSinceMs = nowMs;
    }
    full = fullNow;
  }

  /**
   * Gives the opacity of the whole arc: 1, except with {@code hud.fadeWhenFull} on, where it fades
   * to 0 over 300 ms after 3 s at full stamina and shows again at once when stamina drops (AC-82).
   *
   * @param fadeWhenFull The client key {@code hud.fadeWhenFull}.
   * @param nowMs The time, in ms.
   * @return 0 to 1.
   */
  public double opacity(boolean fadeWhenFull, long nowMs) {
    if (!fadeWhenFull || !full) {
      return 1;
    }
    double t = nowMs - fullSinceMs - FULL_FADE_DELAY_MS;
    if (t <= 0) {
      return 1;
    }
    return t >= FULL_FADE_MS ? 0 : 1 - t / FULL_FADE_MS;
  }

  /**
   * Gives the thickness of the filled parts (full sections and the recharging fill) against normal:
   * 0 at a spend, growing to 1.2 over 180 ms, back to 1 at 195 ms (REQ-HUD-02, Spending).
   *
   * @param nowMs The time, in ms.
   * @return The factor, 0 to 1.2; 1 at rest.
   */
  public double fillFactor(long nowMs) {
    if (!spent) {
      return 1;
    }
    double t = nowMs - spendMs;
    if (t < 0 || t >= SETTLED_MS) {
      return 1;
    }
    if (t <= REGROW_MS) {
      return OVERSHOOT * t / REGROW_MS;
    }
    return OVERSHOOT - (OVERSHOOT - 1) * (t - REGROW_MS) / (SETTLED_MS - REGROW_MS);
  }

  /**
   * Gives how much of the dash jump window's look shows: 1 in the window, falling to 0 over 33 ms
   * after it closes, as the arc darkens back to its stamina state.
   *
   * @param nowMs The time, in ms.
   * @return 0 to 1: the blend toward cyan and toward {@link ArcGeometry#WINDOW_THICKNESS}.
   */
  public double windowBlend(long nowMs) {
    if (inWindow) {
      return 1;
    }
    if (!windowClosed) {
      return 0;
    }
    double t = nowMs - windowClosedMs;
    return t < 0 || t >= WINDOW_FADE_MS ? 0 : 1 - t / WINDOW_FADE_MS;
  }

  /**
   * Gives the opacity of the red flash over the empty part: full for 50 ms after a failed action,
   * then fading to nothing at 90 ms (AC-86).
   *
   * @param nowMs The time, in ms.
   * @return 0 to 1.
   */
  public double failOpacity(long nowMs) {
    if (!failed) {
      return 0;
    }
    double t = nowMs - failMs;
    if (t < 0 || t >= FAIL_GONE_MS) {
      return 0;
    }
    return t <= FAIL_HOLD_MS ? 1 : 1 - (t - FAIL_HOLD_MS) / (FAIL_GONE_MS - FAIL_HOLD_MS);
  }

  /**
   * Gives the sideways shake of the whole arc: right then left every 25 ms for 250 ms after a
   * failed action, 0.002 screen heights each way (AC-86). Not scaled by {@code hud.arcScale}.
   *
   * @param nowMs The time, in ms.
   * @return Offset in fractions of the screen height, positive to the right; 0 when still.
   */
  public double shake(long nowMs) {
    if (!failed) {
      return 0;
    }
    double t = nowMs - failMs;
    if (t < 0 || t >= SHAKE_MS) {
      return 0;
    }
    return ((long) (t / SHAKE_STEP_MS)) % 2 == 0 ? SHAKE_AMPLITUDE : -SHAKE_AMPLITUDE;
  }
}
