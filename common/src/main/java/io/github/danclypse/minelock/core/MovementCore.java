package io.github.danclypse.minelock.core;

import io.github.danclypse.minelock.platform.WorldProbe;

/**
 * The rules that change a {@link MovementState}, the same on the client and the server.
 *
 * <p>Deterministic and allocation free. Stamina and timers count in client ticks on both sides
 * (design, D-17).
 */
public final class MovementCore {
  /**
   * Horizontal speed below which a player counts as not moving, in blocks per tick: vanilla sets
   * each part of a velocity under this to 0.
   */
  public static final double STILL_SPEED = 0.003;

  // Refills add 1/ticksPerPoint per tick, so sums land a rounding error below whole and half
  // points; this margin lets such a sum pay a cost it equals.
  private static final double EPSILON = 1e-9;

  private final StaminaRules rules;
  private final DashRules dash;

  /**
   * Creates a core with the default dash.
   *
   * @param rules The stamina settings.
   */
  public MovementCore(StaminaRules rules) {
    this(rules, DashRules.DEFAULTS);
  }

  /**
   * Creates a core for a session's settings.
   *
   * @param rules The stamina settings.
   * @param dash The ground dash settings.
   */
  public MovementCore(StaminaRules rules, DashRules dash) {
    this.rules = rules;
    this.dash = dash;
  }

  /**
   * Gives the stamina settings this core applies.
   *
   * @return The stamina settings.
   */
  public StaminaRules rules() {
    return rules;
  }

  /**
   * Gives the dash settings this core applies.
   *
   * @return The ground dash settings.
   */
  public DashRules dash() {
    return dash;
  }

  /**
   * Starts a player's state with full stamina on the ground, on joining or on a restart from the
   * server.
   *
   * @param state The player's state.
   */
  public void join(MovementState state) {
    state.setStamina(rules.maxPoints());
    state.setMode(MovementMode.GROUND);
    state.clearVelocity();
  }

  /**
   * Runs one client tick: refills stamina, advances or ends a dash, then starts a dash when the
   * dash key was pressed and the rules allow it.
   *
   * <p>Afterwards {@link MovementState#setsVelocity()} says whether the travel hook sets the
   * horizontal velocity this tick, and {@link MovementState#holdsHorizontalSpeed()} whether input
   * and friction leave it alone.
   *
   * @param state The player's state.
   * @param input This tick's keys, facing and velocity.
   * @param world World queries for the player.
   * @return What started or failed this tick.
   */
  public TickEvent tick(MovementState state, TickInput input, WorldProbe world) {
    tickStamina(state);
    state.clearVelocity();
    if (state.mode() == MovementMode.DASH) {
      state.advanceDash();
      if (state.dashTick() < dash.groundDashTicks()) {
        holdDash(state);
        return TickEvent.NONE;
      }
      endDash(state, input);
    }
    if (input.dashPressed) {
      return tryDash(state, input, world);
    }
    return TickEvent.NONE;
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

  private TickEvent tryDash(MovementState state, TickInput input, WorldProbe world) {
    double x;
    double z;
    if (input.hasDirection()) {
      x = inputX(input);
      z = inputZ(input);
    } else {
      // No key held: dash along the current velocity, or not at all when standing still (AC-18).
      x = input.velocityX;
      z = input.velocityZ;
    }
    double length = Math.hypot(x, z);
    if (length < STILL_SPEED) {
      return TickEvent.NONE;
    }
    if (!world.onGround()) {
      return TickEvent.NONE;
    }
    if (!spend(state, Action.DASH, input.unlimitedStamina).allowed()) {
      return TickEvent.ACTION_FAILED;
    }
    state.startDash(x / length, z / length);
    holdDash(state);
    return TickEvent.DASH_STARTED;
  }

  private void holdDash(MovementState state) {
    double speed = dash.groundDashSpeed();
    state.setVelocity(state.dashDirectionX() * speed, state.dashDirectionZ() * speed);
  }

  // A held key ends the dash at ground speed in the key's direction; with no key the dash's
  // velocity carries into this tick and vanilla's friction slows it from here (AC-17).
  private void endDash(MovementState state, TickInput input) {
    state.setMode(MovementMode.GROUND);
    if (input.hasDirection()) {
      double x = inputX(input);
      double z = inputZ(input);
      double length = Math.hypot(x, z);
      state.setVelocity(x / length * input.groundSpeed, z / length * input.groundSpeed);
    }
  }

  // Input turned into world axes by the yaw, as vanilla's Entity.getInputVector does.
  private static double inputX(TickInput input) {
    double yaw = Math.toRadians(input.yawDegrees);
    return input.left * Math.cos(yaw) - input.forward * Math.sin(yaw);
  }

  private static double inputZ(TickInput input) {
    double yaw = Math.toRadians(input.yawDegrees);
    return input.forward * Math.cos(yaw) + input.left * Math.sin(yaw);
  }
}
