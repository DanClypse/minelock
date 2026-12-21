package io.github.danclypse.minelock.fabric.server;

import io.github.danclypse.minelock.fabric.MineLockFabric;
import io.github.danclypse.minelock.fabric.compat.mc.MineLockPacket;
import io.github.danclypse.minelock.net.MineLockPayload;
import io.github.danclypse.minelock.net.PayloadCodec;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.server.network.ServerGamePacketListenerImpl;

/**
 * MineLock's state for one player connection on the server, created on the first MineLock payload
 * (H-19).
 *
 * <p>Server thread only. It receives the client's payloads in arrival order and sends payloads
 * back. A client's hello at the same protocol marks the connection as MineLock and gets the
 * server's settings; a hello at another protocol gets the server's own hello back, and the
 * connection stays vanilla. A connection that never sends a hello stays vanilla and is sent
 * nothing.
 *
 * @see "docs/flows/session-handshake.md"
 */
public final class MineLockServerSession {
  /**
   * System property that makes the server ignore MineLock's payloads, as a server without MineLock
   * does; read on every payload. Only the game tests set it (RISK-15).
   */
  public static final String DISABLE_PROPERTY = "minelock.test.disableServer";

  private final ServerGamePacketListenerImpl connection;
  private int received;
  private int lastActionTick = -1;
  private int actionsOutOfOrder;
  private int malformed;
  private int sent;
  private boolean mineLock;
  private boolean mismatchLogged;

  /**
   * Creates the session of a connection.
   *
   * @param connection The player's game connection.
   */
  public MineLockServerSession(ServerGamePacketListenerImpl connection) {
    this.connection = connection;
  }

  /**
   * Takes a payload the client sent, on the server thread. A refused payload, or one meant for
   * clients, is dropped, with one log line in the whole session.
   *
   * @param packet The payload as decoded by H-18.
   */
  public void receive(MineLockPacket packet) {
    MineLockPayload payload = packet.payload();
    if (payload == null) {
      drop(packet.error());
      return;
    }
    switch (payload) {
      case MineLockPayload.Hello hello -> {
        received++;
        hello(hello.protocol());
      }
      case MineLockPayload.ActionPayload action -> {
        received++;
        // Actions carry the client's tick, which only moves forward.
        if (action.clientTick() <= lastActionTick) {
          actionsOutOfOrder++;
        }
        lastActionTick = action.clientTick();
      }
      case MineLockPayload.Settings settings -> drop("settings come only from servers");
      case MineLockPayload.Correction correction -> drop("corrections come only from servers");
    }
  }

  /**
   * Sends a payload to this connection's client.
   *
   * @param payload The payload.
   */
  public void send(MineLockPayload payload) {
    sent++;
    connection.send(new ClientboundCustomPayloadPacket(MineLockPacket.of(payload)));
  }

  /**
   * Tells whether the server ignores MineLock's payloads for this run, as a vanilla server does.
   *
   * @return True while {@link #DISABLE_PROPERTY} is set to true.
   */
  public static boolean disabled() {
    return Boolean.getBoolean(DISABLE_PROPERTY);
  }

  /**
   * Tells whether the client said hello at this server's protocol.
   *
   * @return True once the handshake succeeded; false for vanilla clients and other protocols.
   */
  public boolean mineLock() {
    return mineLock;
  }

  /**
   * Gives how many payloads this session sent to its client.
   *
   * @return The count; 0 for a client that never said hello.
   */
  public int sent() {
    return sent;
  }

  /**
   * Gives how many payloads were taken.
   *
   * @return Hello and action payloads received, refused ones not counted.
   */
  public int received() {
    return received;
  }

  /**
   * Gives the client tick of the last action payload.
   *
   * @return The tick, or -1 before the first action.
   */
  public int lastActionTick() {
    return lastActionTick;
  }

  /**
   * Gives how many action payloads arrived with a client tick not after the previous one.
   *
   * @return The count; 0 while payloads arrive in order.
   */
  public int actionsOutOfOrder() {
    return actionsOutOfOrder;
  }

  /**
   * Gives how many payloads were dropped as malformed or sent the wrong way.
   *
   * @return The count.
   */
  public int malformed() {
    return malformed;
  }

  // Answers a hello once: settings at the same protocol, the server's own hello at another.
  private void hello(int protocol) {
    if (mineLock) {
      return;
    }
    if (protocol == PayloadCodec.PROTOCOL) {
      mineLock = true;
      send(MineLockPayload.Settings.of(MineLockFabric.SERVER_CONFIG));
      return;
    }
    if (!mismatchLogged) {
      mismatchLogged = true;
      MineLockFabric.LOGGER.warn(
          "{} runs MineLock payload protocol {}, this server {}: playing as vanilla",
          connection.player.getName().getString(),
          protocol,
          PayloadCodec.PROTOCOL);
      send(new MineLockPayload.Hello(PayloadCodec.PROTOCOL));
    }
  }

  private void drop(String reason) {
    malformed++;
    if (malformed == 1) {
      MineLockFabric.LOGGER.warn(
          "Dropped a malformed MineLock payload from {}: {} (further ones are dropped silently)",
          connection.player.getName().getString(),
          reason);
    }
  }
}
