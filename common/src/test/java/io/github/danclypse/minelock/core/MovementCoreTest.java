package io.github.danclypse.minelock.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.danclypse.minelock.platform.WorldProbe;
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

  // Ground dash

  private static final WorldProbe GROUND = () -> true;
  private static final WorldProbe AIR = () -> false;
  private static final double DASH_SPEED = 0.4536;

  private final TickInput input = new TickInput();

  private MovementState joined() {
    MovementState state = new MovementState();
    core.join(state);
    return state;
  }

  private TickEvent pressDash(MovementState state, double forward, double left, WorldProbe world) {
    input.forward = forward;
    input.left = left;
    input.dashPressed = true;
    TickEvent event = core.tick(state, input, world);
    input.dashPressed = false;
    return event;
  }

  private double horizontalSpeed(MovementState state) {
    return Math.hypot(state.velocityX(), state.velocityZ());
  }

  // AC-16: 14 ticks at a constant 0.4536 b/t cover 6.35 blocks.
  @Test
  void groundDashCoversItsDistanceAtConstantSpeed() {
    MovementState state = joined();
    input.yawDegrees = 0;
    assertEquals(TickEvent.DASH_STARTED, pressDash(state, 1, 0, GROUND));
    double distance = state.velocityZ();
    for (int tick = 1; tick < 14; tick++) {
      assertEquals(TickEvent.NONE, core.tick(state, input, GROUND));
      assertTrue(state.setsVelocity(), "tick " + tick);
      assertEquals(DASH_SPEED, state.velocityZ(), 1e-4, "tick " + tick);
      assertEquals(0.0, state.velocityX(), DELTA, "tick " + tick);
      distance += state.velocityZ();
    }
    assertEquals(6.35, distance, 0.01);
    core.tick(state, input, GROUND);
    assertEquals(MovementMode.GROUND, state.mode());
  }

  // AC-16: the speed before the dash does not matter; the dash replaces it.
  @Test
  void groundDashReplacesPreviousVelocity() {
    MovementState state = joined();
    input.velocityX = 0.6;
    input.velocityZ = -0.2;
    pressDash(state, 1, 0, GROUND);
    assertEquals(0.0, state.velocityX(), DELTA);
    assertEquals(DASH_SPEED, state.velocityZ(), 1e-4);
  }

  // AC-16: any key or pair of keys sets the direction, relative to the yaw.
  @Test
  void groundDashFollowsKeysAndYaw() {
    MovementState state = joined();
    input.yawDegrees = 90;
    pressDash(state, 1, 0, GROUND);
    assertEquals(-DASH_SPEED, state.velocityX(), 1e-4);
    assertEquals(0.0, state.velocityZ(), 1e-9);

    state = joined();
    input.yawDegrees = 0;
    pressDash(state, 1, 1, GROUND);
    double diagonal = DASH_SPEED / Math.sqrt(2);
    assertEquals(diagonal, state.velocityX(), 1e-4);
    assertEquals(diagonal, state.velocityZ(), 1e-4);
    assertEquals(DASH_SPEED, horizontalSpeed(state), 1e-4);

    state = joined();
    pressDash(state, -1, 0, GROUND);
    assertEquals(-DASH_SPEED, state.velocityZ(), 1e-4);
  }

  // AC-16: with no key held but moving, the dash goes along the velocity.
  @Test
  void groundDashWithoutKeyFollowsVelocity() {
    MovementState state = joined();
    input.velocityX = 0.1;
    input.velocityZ = 0;
    assertEquals(TickEvent.DASH_STARTED, pressDash(state, 0, 0, GROUND));
    assertEquals(DASH_SPEED, state.velocityX(), 1e-4);
  }

  // AC-17: a held key ends the dash at ground speed in the key's direction.
  @Test
  void dashEndsAtGroundSpeedWithKeyHeld() {
    MovementState state = joined();
    input.groundSpeed = 0.156;
    pressDash(state, 1, 0, GROUND);
    for (int tick = 1; tick < 14; tick++) {
      core.tick(state, input, GROUND);
    }
    input.left = 1;
    input.forward = 0;
    core.tick(state, input, GROUND);
    assertEquals(MovementMode.GROUND, state.mode());
    assertTrue(state.setsVelocity());
    assertEquals(0.156, state.velocityX(), DELTA);
    assertEquals(0.0, state.velocityZ(), DELTA);
    assertFalse(state.holdsHorizontalSpeed());
  }

  // AC-17: with no key the dash's velocity carries into the end tick; friction then applies.
  @Test
  void dashEndsWithoutDropWithNoKey() {
    MovementState state = joined();
    pressDash(state, 1, 0, GROUND);
    assertTrue(state.holdsHorizontalSpeed());
    input.forward = 0;
    for (int tick = 1; tick < 14; tick++) {
      core.tick(state, input, GROUND);
      assertTrue(state.holdsHorizontalSpeed(), "tick " + tick);
    }
    core.tick(state, input, GROUND);
    assertEquals(MovementMode.GROUND, state.mode());
    assertFalse(state.setsVelocity());
    assertFalse(state.holdsHorizontalSpeed());
  }

  // AC-18: no key and no speed: no dash, no stamina spent, no failed feedback.
  @Test
  void noDashWithoutDirection() {
    MovementState state = joined();
    input.velocityX = 0.002;
    input.velocityZ = 0;
    assertEquals(TickEvent.NONE, pressDash(state, 0, 0, GROUND));
    assertEquals(MovementMode.GROUND, state.mode());
    assertEquals(3.0, state.stamina(), 0.0);
    assertEquals(TickEvent.NONE, pressDash(state, 0, 0, AIR));
    assertEquals(3.0, state.stamina(), 0.0);
  }

  // AC-13: the dash takes its point on the tick it starts.
  @Test
  void dashSpendsOnItsFirstTick() {
    MovementState state = joined();
    pressDash(state, 1, 0, GROUND);
    assertEquals(2.0, state.stamina(), DELTA);
  }

  // AC-14: a dash with too little stamina fails and changes nothing.
  @Test
  void dashFailsWithoutStamina() {
    MovementState state = joined();
    state.setStamina(0.5);
    assertEquals(TickEvent.ACTION_FAILED, pressDash(state, 1, 0, GROUND));
    assertEquals(MovementMode.GROUND, state.mode());
    assertFalse(state.setsVelocity());
    assertEquals(0.5 + 1.0 / 90, state.stamina(), DELTA);
  }

  // A dash press during a dash is ignored: no second dash and no stamina.
  @Test
  void dashPressDuringDashIsIgnored() {
    MovementState state = joined();
    pressDash(state, 1, 0, GROUND);
    core.tick(state, input, GROUND);
    assertEquals(TickEvent.NONE, pressDash(state, 0, 1, GROUND));
    assertEquals(2, state.dashTick());
    assertEquals(DASH_SPEED, state.velocityZ(), 1e-4);
    assertEquals(2.0 + 2.0 / 90, state.stamina(), DELTA);
  }

  // The ground dash needs ground; the air dash is its own action.
  @Test
  void noGroundDashInTheAir() {
    MovementState state = joined();
    assertEquals(TickEvent.NONE, pressDash(state, 1, 0, AIR));
    assertEquals(3.0, state.stamina(), 0.0);
  }

  // Dash rules follow the speed scale: 10 m times s over 14 ticks.
  @Test
  void dashRulesFollowSpeedScale() {
    assertEquals(0.45357, DashRules.DEFAULTS.groundDashSpeed(), 1e-5);
    assertEquals(14, DashRules.DEFAULTS.groundDashTicks());
    assertEquals(10.0 / 14, DashRules.forSpeedScale(1.0).groundDashSpeed(), DELTA);
    assertThrows(IllegalArgumentException.class, () -> new DashRules(0, 14));
    assertThrows(IllegalArgumentException.class, () -> new DashRules(0.4, 0));
  }
}
