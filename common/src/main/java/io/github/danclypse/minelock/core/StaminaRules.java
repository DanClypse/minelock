package io.github.danclypse.minelock.core;

/**
 * The stamina settings of a session: maximum, refill time and the cost of each action.
 *
 * <p>Each value mirrors a server key of the spec's config matrix ({@code stamina.max}, {@code
 * stamina.secondsPerPoint}, {@code stamina.cost.*}, {@code stamina.creativeUnlimited}).
 *
 * @param maxPoints Maximum stamina, in points, 1 to 10.
 * @param ticksPerPoint Client ticks to refill one point, above 0.
 * @param dashCost Points a ground or air dash costs.
 * @param airJumpCost Points an air jump costs.
 * @param dashJumpCost Points the jump of a dash jump costs, on top of the dash.
 * @param downDashCost Points a down dash costs.
 * @param wallJumpCost Points each wall jump after the first in an airtime costs.
 * @param creativeUnlimited Whether players in creative or spectator mode never spend stamina.
 */
public record StaminaRules(
    int maxPoints,
    double ticksPerPoint,
    double dashCost,
    double airJumpCost,
    double dashJumpCost,
    double downDashCost,
    double wallJumpCost,
    boolean creativeUnlimited) {

  /**
   * The defaults: 3 points, 4.5 s (90 ticks) per point, 1 point for a dash, an air jump and a dash
   * jump, 0.5 for a down dash and a wall jump (docs/PARITY.md, Stamina; docs/SPEC.md, REQ-STAM-02).
   */
  public static final StaminaRules DEFAULTS =
      new StaminaRules(3, 90.0, 1.0, 1.0, 1.0, 0.5, 0.5, true);

  /**
   * Checks the values.
   *
   * @throws IllegalArgumentException When {@code maxPoints} is outside 1 to 10, {@code
   *     ticksPerPoint} is not above 0, or a cost is negative or not a number.
   */
  public StaminaRules {
    if (maxPoints < 1 || maxPoints > 10) {
      throw new IllegalArgumentException("maxPoints must be 1 to 10: " + maxPoints);
    }
    if (!(ticksPerPoint > 0)) {
      throw new IllegalArgumentException("ticksPerPoint must be above 0: " + ticksPerPoint);
    }
    for (double cost :
        new double[] {dashCost, airJumpCost, dashJumpCost, downDashCost, wallJumpCost}) {
      if (!(cost >= 0)) {
        throw new IllegalArgumentException("costs must be 0 or more: " + cost);
      }
    }
  }

  /**
   * Gives the cost of an action.
   *
   * @param action The action.
   * @return Its cost, in points.
   */
  public double cost(Action action) {
    return switch (action) {
      case DASH -> dashCost;
      case AIR_JUMP -> airJumpCost;
      case DASH_JUMP -> dashJumpCost;
      case DOWN_DASH -> downDashCost;
      case WALL_JUMP -> wallJumpCost;
    };
  }
}
