package io.github.danclypse.minelock.fabric.client.movement;

import io.github.danclypse.minelock.config.Config;
import io.github.danclypse.minelock.config.ConfigKeys;
import io.github.danclypse.minelock.fabric.MineLockFabric;
import io.github.danclypse.minelock.fabric.client.MineLockFabricClient;
import io.github.danclypse.minelock.fabric.client.hud.StaminaArc;
import io.github.danclypse.minelock.fabric.compat.mc.MineLockPacket;
import io.github.danclypse.minelock.net.MineLockPayload;
import io.github.danclypse.minelock.net.PayloadCodec;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket;
import org.jspecify.annotations.Nullable;

/**
 * MineLock's state for one connection to a server, on the client's main thread.
 *
 * <p>Mechanics are off from login until the server's settings arrive, and stay off on a server
 * without MineLock, on a server with {@code enabled} false, and on a server at another payload
 * protocol (AC-108). Once settings arrive, the client uses the server's config and the server's
 * value for each locked client key (AC-112, AC-113).
 *
 * @see "docs/flows/session-handshake.md"
 */
public final class MineLockClientSession {
  /**
   * System property that makes the client send no hello, as a client without MineLock; read at each
   * login. Only the game tests set it.
   */
  public static final String DISABLE_PROPERTY = "minelock.test.disableClient";

  private final ClientPacketListener connection;
  private MineLockPayload.@Nullable Settings settings;
  private Config clientConfig = MineLockFabricClient.CLIENT_CONFIG;
  private boolean mismatch;
  private boolean droppedOne;
  private final StaminaArc arc =
      new StaminaArc(
          ConfigKeys.STAMINA_MAX.defaultValue(),
          MineLockFabricClient.CLIENT_CONFIG.get(ConfigKeys.HUD_ARC_SCALE),
          MineLockFabricClient.CLIENT_CONFIG.get(ConfigKeys.HUD_FADE_WHEN_FULL));

  /**
   * Creates the session of a connection, with mechanics off.
   *
   * @param connection The client's game connection.
   */
  public MineLockClientSession(ClientPacketListener connection) {
    this.connection = connection;
  }

  /** Says hello to the server at this client's protocol, once the game has logged in (H-23). */
  public void login() {
    if (Boolean.getBoolean(DISABLE_PROPERTY)) {
      return;
    }
    connection.send(
        new ServerboundCustomPayloadPacket(
            MineLockPacket.of(new MineLockPayload.Hello(PayloadCodec.PROTOCOL))));
  }

  /**
   * Takes a payload the server sent (H-20). A refused payload, or one meant for servers, is dropped
   * with one log line per connection.
   *
   * @param packet The payload as decoded by H-18.
   */
  public void receive(MineLockPacket packet) {
    MineLockPayload payload = packet.payload();
    switch (payload) {
      case null -> drop(packet.error());
      case MineLockPayload.Settings received -> settings(received);
      // A server at another protocol answers with its own hello, whose layout never changes.
      case MineLockPayload.Hello hello -> mismatch(hello.protocol());
      case MineLockPayload.Correction correction ->
          MineLockFabric.LOGGER.debug("Received MineLock {}", correction);
      case MineLockPayload.ActionPayload action -> drop("actions come only from clients");
    }
  }

  /**
   * Tells whether MineLock's mechanics run on this connection.
   *
   * @return True once the server's settings arrived and the server has {@code enabled} on.
   */
  public boolean mechanicsOn() {
    return settings != null && settings.server().get(ConfigKeys.ENABLED);
  }

  /**
   * Gives the settings the server sent.
   *
   * @return The settings, or null before they arrive and on servers that send none.
   */
  public MineLockPayload.@Nullable Settings settings() {
    return settings;
  }

  /**
   * Gives the client config in use: the player's own, with the server's locked keys applied once
   * settings arrived.
   *
   * @return The client config.
   */
  public Config clientConfig() {
    return clientConfig;
  }

  /**
   * Gives the connection's stamina arc, which the HUD shows while {@link #mechanicsOn()}.
   *
   * @return The arc, the same object for the connection's life.
   */
  public StaminaArc arc() {
    return arc;
  }

  /**
   * Tells whether the server runs MineLock at another payload protocol.
   *
   * @return True after the server answered with a hello at another protocol.
   */
  public boolean protocolMismatch() {
    return mismatch;
  }

  private void settings(MineLockPayload.Settings received) {
    settings = received;
    clientConfig = received.lock(MineLockFabricClient.CLIENT_CONFIG);
    arc.configure(
        received.server().get(ConfigKeys.STAMINA_MAX),
        clientConfig.get(ConfigKeys.HUD_ARC_SCALE),
        clientConfig.get(ConfigKeys.HUD_FADE_WHEN_FULL));
    MineLockFabric.LOGGER.info(
        "MineLock server settings received, mechanics {}", mechanicsOn() ? "on" : "off");
  }

  private void mismatch(int protocol) {
    if (protocol == PayloadCodec.PROTOCOL) {
      drop("hello comes only from servers at another protocol");
      return;
    }
    if (!mismatch) {
      mismatch = true;
      MineLockFabric.LOGGER.warn(
          "The server runs MineLock payload protocol {}, this client {}: mechanics off",
          protocol,
          PayloadCodec.PROTOCOL);
    }
  }

  private void drop(@Nullable String reason) {
    if (!droppedOne) {
      droppedOne = true;
      MineLockFabric.LOGGER.warn(
          "Dropped a malformed MineLock payload from the server: {} (further ones are dropped"
              + " silently)",
          reason);
    }
  }
}
