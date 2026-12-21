package io.github.danclypse.minelock.core;

/**
 * The movement state of one player, owned by one side.
 *
 * <p>Mutable and reused every tick, so the tick path allocates nothing. The client keeps one for
 * its own player and the server keeps a copy per session; only {@link MovementCore} changes it.
 */
public final class MovementState {
  private double stamina;
  private MovementMode mode = MovementMode.GROUND;
  private int dashTick;
  private double dashDirectionX;
  private double dashDirectionZ;
  private boolean setsVelocity;
  private double velocityX;
  private double velocityZ;

  /** Creates a state on the ground with no stamina; {@link MovementCore#join} fills it. */
  public MovementState() {}

  /**
   * Gives the current stamina.
   *
   * @return Stamina in points, fractional, from 0 to the maximum.
   */
  public double stamina() {
    return stamina;
  }

  /**
   * Gives the movement mode.
   *
   * @return The mode after the last tick.
   */
  public MovementMode mode() {
    return mode;
  }

  /**
   * Gives how far into the dash the player is.
   *
   * @return 0 on the tick the dash starts, then 1, 2 and on; meaningful only in {@link
   *     MovementMode#DASH}.
   */
  public int dashTick() {
    return dashTick;
  }

  /**
   * Gives the x part of the dash direction.
   *
   * @return The x part of a unit vector; meaningful only in {@link MovementMode#DASH}.
   */
  public double dashDirectionX() {
    return dashDirectionX;
  }

  /**
   * Gives the z part of the dash direction.
   *
   * @return The z part of a unit vector; meaningful only in {@link MovementMode#DASH}.
   */
  public double dashDirectionZ() {
    return dashDirectionZ;
  }

  /**
   * Tells whether the last tick sets the player's horizontal velocity.
   *
   * @return True when the travel hook (H-11) replaces the horizontal velocity with {@link
   *     #velocityX()} and {@link #velocityZ()} this tick.
   */
  public boolean setsVelocity() {
    return setsVelocity;
  }

  /**
   * Gives the horizontal velocity to set on x.
   *
   * @return Blocks per tick; meaningful only when {@link #setsVelocity()} is true.
   */
  public double velocityX() {
    return velocityX;
  }

  /**
   * Gives the horizontal velocity to set on z.
   *
   * @return Blocks per tick; meaningful only when {@link #setsVelocity()} is true.
   */
  public double velocityZ() {
    return velocityZ;
  }

  /**
   * Tells whether movement input and friction leave horizontal speed alone this tick.
   *
   * @return True during a dash: no input acceleration (H-12) and no decay (H-13).
   */
  public boolean holdsHorizontalSpeed() {
    return mode == MovementMode.DASH;
  }

  void setStamina(double points) {
    stamina = points;
  }

  void startDash(double directionX, double directionZ) {
    mode = MovementMode.DASH;
    dashTick = 0;
    dashDirectionX = directionX;
    dashDirectionZ = directionZ;
  }

  void advanceDash() {
    dashTick++;
  }

  void setMode(MovementMode next) {
    mode = next;
  }

  void setVelocity(double x, double z) {
    setsVelocity = true;
    velocityX = x;
    velocityZ = z;
  }

  void clearVelocity() {
    setsVelocity = false;
    velocityX = 0;
    velocityZ = 0;
  }
}
