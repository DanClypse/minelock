package io.github.danclypse.minelock.fabric.server;

import io.github.danclypse.minelock.fabric.MineLockFabric;
import io.github.danclypse.minelock.fabric.compat.mc.MineLockPacket;
import io.github.danclypse.minelock.net.MineLockPayload;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.server.network.ServerGamePacketListenerImpl;

/**
 * MineLock's state for one player connection on the server, created on the first MineLock payload
 * (H-19).
 *
 * <p>Server thread only. It receives the client's payloads in arrival order and sends payloads
 * back; what each payload does comes with the handshake and validation.
 *
 * @see "docs/flows/session-handshake.md"
 */
public final class MineLockServerSession {
  private final ServerGamePacketListenerImpl connection;
  private int received;
  private int lastActionTick = -1;
  private int actionsOutOfOrder;
  private int malformed;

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
      case MineLockPayload.Hello hello -> received++;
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
    connection.send(new ClientboundCustomPayloadPacket(MineLockPacket.of(payload)));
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
