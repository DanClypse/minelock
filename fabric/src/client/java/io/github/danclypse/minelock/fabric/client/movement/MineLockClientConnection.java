package io.github.danclypse.minelock.fabric.client.movement;

/**
 * A client game connection that carries a MineLock session; H-20 and H-23 add it to vanilla's
 * {@code ClientPacketListener}, so each connection starts with mechanics off.
 */
public interface MineLockClientConnection {
  /**
   * Gives the connection's MineLock session, creating it on first use.
   *
   * @return The session.
   */
  MineLockClientSession minelock$session();
}
