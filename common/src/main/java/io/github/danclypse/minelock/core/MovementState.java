package io.github.danclypse.minelock.core;

/**
 * The movement state of one player, owned by one side.
 *
 * <p>Mutable and reused every tick, so the tick path allocates nothing. The client keeps one for
 * its own player and the server keeps a copy per session; only {@link MovementCore} changes it.
 */
public final class MovementState {
  private double stamina;

  /** Creates a state with no stamina; {@link MovementCore#join} fills it. */
  public MovementState() {}

  /**
   * Gives the current stamina.
   *
   * @return Stamina in points, fractional, from 0 to the maximum.
   */
  public double stamina() {
    return stamina;
  }

  void setStamina(double points) {
    stamina = points;
  }
}
