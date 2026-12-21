package io.github.danclypse.minelock.fabric.test.client;

import io.github.danclypse.minelock.fabric.MineLockFabric;
import io.github.danclypse.minelock.fabric.client.movement.MineLockClientConnection;
import io.github.danclypse.minelock.fabric.client.movement.MineLockClientSession;
import io.github.danclypse.minelock.fabric.server.MineLockConnection;
import io.github.danclypse.minelock.fabric.server.MineLockServerSession;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerConnection;
import net.minecraft.server.MinecraftServer;

/**
 * Client game tests of the session handshake on a dedicated server context: a MineLock client on a
 * MineLock server, on a server that plays vanilla, and a client that plays vanilla on a MineLock
 * server.
 */
@SuppressWarnings("UnstableApiUsage")
public final class HandshakeClientGameTest implements FabricClientGameTest {
  /** Ticks after joining by which mechanics must be settled (AC-108). */
  private static final int SETTLE_TICKS = 20;

  /** Creates the test class; the client game test framework calls this. */
  public HandshakeClientGameTest() {}

  /**
   * Runs the three handshakes, each on a fresh dedicated server.
   *
   * @param context The client game test context.
   * @throws AssertionError When a side turns mechanics on or off against the handshake.
   */
  @Override
  public void runTest(ClientGameTestContext context) {
    mineLockServer(context);
    vanillaServer(context);
    vanillaClient(context);
  }

  // AC-112: settings arrive at login and the client runs the server's config.
  private static void mineLockServer(ClientGameTestContext context) {
    try (TestDedicatedServerContext server = context.worldBuilder().createServer();
        TestServerConnection connection = server.connect()) {
      connection.getClientLevel().waitForChunksRender();
      context.waitTicks(SETTLE_TICKS);
      MineLockClientSession session = clientSession(context);
      check(session.mechanicsOn(), "Mechanics are off on a MineLock server");
      check(
          session.settings() != null
              && session.settings().server().equals(MineLockFabric.SERVER_CONFIG),
          "The client does not hold the server's config");
      check(
          server.computeOnServer(minecraft -> serverSession(minecraft).mineLock()),
          "The server did not mark the client");
    }
  }

  // AC-108, RISK-15: a server without MineLock leaves mechanics off and keeps the player.
  private static void vanillaServer(ClientGameTestContext context) {
    System.setProperty(MineLockServerSession.DISABLE_PROPERTY, "true");
    try (TestDedicatedServerContext server = context.worldBuilder().createServer();
        TestServerConnection connection = server.connect()) {
      connection.getClientLevel().waitForChunksRender();
      context.waitTicks(SETTLE_TICKS);
      MineLockClientSession session = clientSession(context);
      check(!session.mechanicsOn(), "Mechanics are on without a MineLock server");
      check(session.settings() == null, "Settings arrived from a vanilla server");
      check(
          context.computeOnClient(client -> client.getConnection() != null),
          "The player left a vanilla server");
    } finally {
      System.clearProperty(MineLockServerSession.DISABLE_PROPERTY);
    }
  }

  // AC-109: a client that never says hello is never marked or sent anything, and keeps playing.
  private static void vanillaClient(ClientGameTestContext context) {
    System.setProperty(MineLockClientSession.DISABLE_PROPERTY, "true");
    try (TestDedicatedServerContext server = context.worldBuilder().createServer();
        TestServerConnection connection = server.connect()) {
      connection.getClientLevel().waitForChunksRender();
      context.waitTicks(2 * SETTLE_TICKS);
      boolean[] seen =
          server.computeOnServer(minecraft -> {
            MineLockServerSession session = serverSession(minecraft);
            return new boolean[] {session.mineLock(), session.sent() > 0};
          });
      check(!seen[0], "The server marked a client that sent no hello");
      check(!seen[1], "The server sent a payload to a client that sent no hello");
      check(!clientSession(context).mechanicsOn(), "Mechanics are on without a hello");
      check(
          context.computeOnClient(client -> client.getConnection() != null),
          "The player left the server");
    } finally {
      System.clearProperty(MineLockClientSession.DISABLE_PROPERTY);
    }
  }

  private static MineLockClientSession clientSession(ClientGameTestContext context) {
    return context.computeOnClient(
        client -> ((MineLockClientConnection) client.getConnection()).minelock$session());
  }

  private static MineLockServerSession serverSession(MinecraftServer minecraft) {
    return ((MineLockConnection) minecraft.getPlayerList().getPlayers().getFirst().connection)
        .minelock$session();
  }

  private static void check(boolean condition, String message) {
    if (!condition) {
      throw new AssertionError(message);
    }
  }
}
