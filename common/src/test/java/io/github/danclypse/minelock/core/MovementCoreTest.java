package io.github.danclypse.minelock.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class MovementCoreTest {
  private static final double DELTA = 1e-9;

  private final MovementCore core = new MovementCore(StaminaRules.DEFAULTS);

  private MovementState stateWith(double stamina) {
    MovementState state = new MovementState();
    state.setStamina(stamina);
    return state;
  }

  private void ticks(MovementState state, int count) {
    for (int i = 0; i < count; i++) {
      core.tickStamina(state);
    }
  }

  // AC-07
  @Test
  void joinGivesFullStamina() {
    MovementState state = new MovementState();
    core.join(state);
    assertEquals(3.0, state.stamina(), DELTA);
  }

  // AC-08: 90 ticks give 1 point, 270 ticks give 3, within 1 tick per point.
  @Test
  void refillTakesNinetyTicksPerPoint() {
    MovementState state = stateWith(0);
    ticks(state, 89);
    assertEquals(
        SpendResult.NOT_ENOUGH, core.spend(stateWith(state.stamina()), Action.DASH, false));
    ticks(state, 1);
    assertEquals(1.0, state.stamina(), DELTA);
    assertEquals(SpendResult.SPENT, core.spend(stateWith(state.stamina()), Action.DASH, false));
    ticks(state, 180);
    assertEquals(3.0, state.stamina(), DELTA);
  }

  // AC-08: the refill stops at the maximum.
  @Test
  void refillStopsAtMaximum() {
    MovementState state = stateWith(2.995);
    ticks(state, 10);
    assertEquals(3.0, state.stamina(), 0.0);
  }

  // AC-09: spending or failing does not pause the refill.
  @Test
  void refillContinuesAfterSpendAndFailure() {
    MovementState state = stateWith(1.0);
    core.spend(state, Action.DASH, false);
    core.tickStamina(state);
    assertEquals(1.0 / 90, state.stamina(), DELTA);
    core.spend(state, Action.DASH, false);
    core.tickStamina(state);
    assertEquals(2.0 / 90, state.stamina(), DELTA);
  }

  // AC-10
  @Test
  void spendIsFractional() {
    MovementState state = stateWith(1.98);
    assertEquals(SpendResult.SPENT, core.spend(state, Action.DASH, false));
    assertEquals(0.98, state.stamina(), DELTA);
  }

  // AC-12
  @Test
  void creativeNeverSpends() {
    MovementState state = stateWith(0.2);
    assertEquals(SpendResult.FREE, core.spend(state, Action.DASH, true));
    assertEquals(0.2, state.stamina(), 0.0);
  }

  // AC-12: with stamina.creativeUnlimited off, creative players spend like everyone.
  @Test
  void creativeSpendsWhenTheOptionIsOff() {
    StaminaRules rules = new StaminaRules(3, 90, 1, 1, 1, 0.5, 0.5, false);
    MovementState state = stateWith(2.0);
    assertEquals(SpendResult.SPENT, new MovementCore(rules).spend(state, Action.DASH, true));
    assertEquals(1.0, state.stamina(), DELTA);
  }

  // AC-13: each action takes exactly its cost from the table of REQ-STAM-02.
  @Test
  void eachActionTakesItsCost() {
    double[][] cases = {
      {Action.DASH.ordinal(), 1.0},
      {Action.AIR_JUMP.ordinal(), 1.0},
      {Action.DASH_JUMP.ordinal(), 1.0},
      {Action.DOWN_DASH.ordinal(), 0.5},
      {Action.WALL_JUMP.ordinal(), 0.5},
    };
    for (double[] c : cases) {
      MovementState state = stateWith(3.0);
      Action action = Action.values()[(int) c[0]];
      assertEquals(SpendResult.SPENT, core.spend(state, action, false), action.name());
      assertEquals(3.0 - c[1], state.stamina(), DELTA, action.name());
    }
  }

  // AC-13: a dash jump costs 2 in all, the dash and the jump.
  @Test
  void dashJumpCostsTwoInAll() {
    MovementState state = stateWith(3.0);
    core.spend(state, Action.DASH, false);
    core.spend(state, Action.DASH_JUMP, false);
    assertEquals(1.0, state.stamina(), DELTA);
  }

  // AC-14
  @Test
  void shortStaminaRefusesAndKeepsState() {
    MovementState state = stateWith(0.99);
    SpendResult result = core.spend(state, Action.DASH, false);
    assertEquals(SpendResult.NOT_ENOUGH, result);
    assertEquals(false, result.allowed());
    assertEquals(0.99, state.stamina(), 0.0);
  }

  // AC-14: half a point pays a down dash and not a dash.
  @Test
  void halfPointPaysOnlyHalfCosts() {
    MovementState state = stateWith(0.5);
    assertEquals(SpendResult.NOT_ENOUGH, core.spend(state, Action.DASH, false));
    assertEquals(SpendResult.SPENT, core.spend(state, Action.DOWN_DASH, false));
    assertEquals(0.0, state.stamina(), DELTA);
  }

  // Values outside the config matrix's ranges are rejected.
  @Test
  void rulesRejectBadValues() {
    assertThrows(
        IllegalArgumentException.class, () -> new StaminaRules(0, 90, 1, 1, 1, 1, 1, true));
    assertThrows(
        IllegalArgumentException.class, () -> new StaminaRules(11, 90, 1, 1, 1, 1, 1, true));
    assertThrows(IllegalArgumentException.class, () -> new StaminaRules(3, 0, 1, 1, 1, 1, 1, true));
    assertThrows(
        IllegalArgumentException.class, () -> new StaminaRules(3, 90, -1, 1, 1, 1, 1, true));
    assertThrows(
        IllegalArgumentException.class,
        () -> new StaminaRules(3, 90, Double.NaN, 1, 1, 1, 1, true));
  }
}
