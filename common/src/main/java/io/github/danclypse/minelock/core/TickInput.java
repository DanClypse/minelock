package io.github.danclypse.minelock.core;

/**
 * What the core needs to know about one tick of a player: keys, facing and current velocity.
 *
 * <p>Mutable and reused every tick, so the tick path allocates nothing. The caller fills every
 * field before each {@link MovementCore#tick}.
 */
public final class TickInput {
  /** Forward input: 1 forward, -1 backward, 0 neither (vanilla's {@code Input} impulses). */
  public double forward;

  /** Sideways input: 1 left, -1 right, 0 neither, as vanilla's {@code leftImpulse}. */
  public double left;

  /** The player's yaw in degrees, as Minecraft measures it: 0 faces +z, 90 faces -x. */
  public double yawDegrees;

  /** Whether the dash key went down this tick (a press, not a hold). */
  public boolean dashPressed;

  /** Horizontal velocity on x at the start of the tick, in blocks per tick. */
  public double velocityX;

  /** Horizontal velocity on z at the start of the tick, in blocks per tick. */
  public double velocityZ;

  /**
   * The horizontal speed that holds the player's steady ground movement, in blocks per tick: what
   * vanilla's ground friction and acceleration settle at for the player's movement speed.
   */
  public double groundSpeed;

  /** Whether stamina is unlimited for this player (creative or spectator mode). */
  public boolean unlimitedStamina;

  /** Creates an input with every key up and no velocity. */
  public TickInput() {}

  /**
   * Tells whether a movement key is held.
   *
   * @return True when the forward or sideways input is not 0.
   */
  public boolean hasDirection() {
    return forward != 0 || left != 0;
  }
}
