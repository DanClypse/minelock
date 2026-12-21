package io.github.danclypse.minelock.fabric.server;

/**
 * A server game connection that carries a MineLock session; H-19 adds it to vanilla's {@code
 * ServerGamePacketListenerImpl}.
 */
public interface MineLockConnection {
  /**
   * Gives the connection's MineLock session, creating it on first use.
   *
   * @return The session.
   */
  MineLockServerSession minelock$session();
}
