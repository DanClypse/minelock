package io.github.danclypse.minelock.hud;

/**
 * What the stamina arc shows, copied from the movement state once per client tick: stamina, its
 * maximum, whether the dash jump window shows, and a count of spends.
 *
 * <p>Mutable and reused. The client's movement controller writes it at the end of each tick and the
 * arc reads it each frame; both run on the client's main thread, so a frame never sees a half
 * written snapshot. Writing and reading allocate nothing.
 */
public final class ArcSnapshot {
  private double stamina;
  private int maxPoints;
  private boolean dashJumpWindow;
  private long spends;

  /**
   * Creates the snapshot of a player at full stamina.
   *
   * @param maxPoints Maximum stamina, 1 to 10 (server key {@code stamina.max}).
   */
  public ArcSnapshot(int maxPoints) {
    reset(maxPoints);
  }

  /**
   * Puts the snapshot back at full stamina, as at join (AC-07), with a new maximum.
   *
   * @param maxPoints Maximum stamina, 1 to 10.
   */
  public void reset(int maxPoints) {
    this.maxPoints = maxPoints;
    stamina = maxPoints;
    dashJumpWindow = false;
  }

  /**
   * Copies this tick's values.
   *
   * @param stamina Current stamina, in points, 0 to {@code maxPoints}.
   * @param maxPoints Maximum stamina, 1 to 10.
   * @param dashJumpWindow {@link ArcAnimation#dashJumpWindow} for this tick.
   */
  public void set(double stamina, int maxPoints, boolean dashJumpWindow) {
    this.stamina = stamina;
    this.maxPoints = maxPoints;
    this.dashJumpWindow = dashJumpWindow;
  }

  /** Records that stamina was spent this tick, which starts the spending animation. */
  public void spend() {
    spends++;
  }

  /**
   * Gives the stamina to draw.
   *
   * @return Points, fractional.
   */
  public double stamina() {
    return stamina;
  }

  /**
   * Gives the maximum stamina, one section per point.
   *
   * @return Points, 1 to 10.
   */
  public int maxPoints() {
    return maxPoints;
  }

  /**
   * Tells whether the dash jump window shows.
   *
   * @return True while the arc turns cyan.
   */
  public boolean dashJumpWindow() {
    return dashJumpWindow;
  }

  /**
   * Gives how many times stamina was spent since the snapshot was made; the arc starts the spending
   * animation each time this grows.
   *
   * @return The count.
   */
  public long spends() {
    return spends;
  }
}
