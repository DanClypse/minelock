package io.github.danclypse.minelock.platform;

/**
 * World queries the movement core asks about one player, answered from the world of the side that
 * runs the core.
 *
 * <p>On the server the answers come from collision queries, never from what the client reports, so
 * a modified client cannot fake them (docs/DESIGN.md, RISK-05).
 */
public interface WorldProbe {
  /**
   * Tells whether the player stands on ground.
   *
   * @return True when a block's collision shape is directly under the player's feet.
   */
  boolean onGround();
}
