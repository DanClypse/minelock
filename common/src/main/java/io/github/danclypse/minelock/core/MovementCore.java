package io.github.danclypse.minelock.core;

/**
 * The rules that change a {@link MovementState}, the same on the client and the server.
 *
 * <p>Deterministic and allocation free. Stamina counts in client ticks on both sides (design,
 * D-17).
 */
public final class MovementCore {
  // Refills add 1/ticksPerPoint per tick, so sums land a rounding error below whole and half
  // points; this margin lets such a sum pay a cost it equals.
  private static final double EPSILON = 1e-9;

  private final StaminaRules rules;

  /**
   * Creates a core for a session's settings.
   *
   * @param rules The stamina settings.
   */
  public MovementCore(StaminaRules rules) {
    this.rules = rules;
  }

  /**
   * Gives the settings this core applies.
   *
   * @return The stamina settings.
   */
  public StaminaRules rules() {
    return rules;
  }

  /**
   * Starts a player's state with full stamina, on joining or on a restart from the server.
   *
   * @param state The player's state.
   */
  public void join(MovementState state) {
    state.setStamina(rules.maxPoints());
  }

  /**
   * Refills stamina by one client tick, up to the maximum.
   *
   * <p>The refill never pauses: spending or failing an action does not delay it (AC-09).
   *
   * @param state The player's state.
   */
  public void tickStamina(MovementState state) {
    double next = state.stamina() + 1.0 / rules.ticksPerPoint();
    state.setStamina(Math.min(next, rules.maxPoints()));
  }

  /**
   * Takes the cost of an action, or refuses it when stamina is short.
   *
   * @param state The player's state.
   * @param action The action that asks for stamina.
   * @param unlimited Whether the player is in creative or spectator mode.
   * @return {@link SpendResult#SPENT} with the cost taken, {@link SpendResult#FREE} when stamina is
   *     unlimited, or {@link SpendResult#NOT_ENOUGH} with the state unchanged.
   */
  public SpendResult spend(MovementState state, Action action, boolean unlimited) {
    if (unlimited && rules.creativeUnlimited()) {
      return SpendResult.FREE;
    }
    double cost = rules.cost(action);
    double stamina = state.stamina();
    if (stamina + EPSILON < cost) {
      return SpendResult.NOT_ENOUGH;
    }
    state.setStamina(Math.max(0.0, stamina - cost));
    return SpendResult.SPENT;
  }
}
