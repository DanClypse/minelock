package io.github.danclypse.minelock.fabric.test.client;

import io.github.danclypse.minelock.config.Config;
import io.github.danclypse.minelock.config.ConfigSide;
import io.github.danclypse.minelock.fabric.compat.mc.MineLockPacket;
import io.github.danclypse.minelock.fabric.server.MineLockConnection;
import io.github.danclypse.minelock.fabric.server.MineLockServerSession;
import io.github.danclypse.minelock.net.ActionCode;
import io.github.danclypse.minelock.net.MineLockPayload;
import io.github.danclypse.minelock.net.PayloadCodec;
import java.util.Map;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerConnection;
import net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket;

/**
 * Client game test of MineLock's channel over a real connection to a dedicated server: payloads
 * cross the network thread, reach H-19 on the server thread in order, and a payload sent back
 * reaches H-20 without dropping the connection.
 */
@SuppressWarnings("UnstableApiUsage")
public final class PayloadClientGameTest implements FabricClientGameTest {
  private static final int ACTIONS = 100;

  /** Creates the test class; the client game test framework calls this. */
  public PayloadClientGameTest() {}

  /**
   * Sends a hello and 100 action payloads, one per client tick, then checks the server's session.
   *
   * @param context The client game test context.
   * @throws AssertionError When a payload is lost, out of order or drops the connection.
   */
  @Override
  public void runTest(ClientGameTestContext context) {
    try (TestDedicatedServerContext server = context.worldBuilder().createServer();
        TestServerConnection connection = server.connect()) {
      connection.getClientLevel().waitForChunksRender();
      context.runOnClient(client ->
          client
              .getConnection()
              .send(
                  new ServerboundCustomPayloadPacket(
                      MineLockPacket.of(new MineLockPayload.Hello(PayloadCodec.PROTOCOL)))));
      // One action per client tick, as the movement controller sends them.
      for (int tick = 0; tick < ACTIONS; tick++) {
        int clientTick = tick;
        context.runOnClient(client ->
            client
                .getConnection()
                .send(
                    new ServerboundCustomPayloadPacket(
                        MineLockPacket.of(
                            new MineLockPayload.ActionPayload(
                                clientTick, ActionCode.DASH, 0, 0)))));
        context.waitTick();
      }
      context.waitTicks(10);
      int[] seen =
          server.computeOnServer(minecraft -> {
            var player = minecraft.getPlayerList().getPlayers().getFirst();
            MineLockServerSession session =
                ((MineLockConnection) player.connection).minelock$session();
            // A payload back to the client exercises H-18 clientbound and H-20.
            session.send(
                new MineLockPayload.Settings(
                    PayloadCodec.PROTOCOL, Config.defaults(ConfigSide.SERVER), Map.of()));
            return new int[] {
              session.received(),
              session.lastActionTick(),
              session.actionsOutOfOrder(),
              session.malformed()
            };
          });
      context.waitTicks(10);
      if (seen[0] != ACTIONS + 1 || seen[1] != ACTIONS - 1 || seen[2] != 0 || seen[3] != 0) {
        throw new AssertionError(
            "Session saw received "
                + seen[0]
                + ", last tick "
                + seen[1]
                + ", out of order "
                + seen[2]
                + ", malformed "
                + seen[3]);
      }
      boolean connected = context.computeOnClient(client -> client.getConnection() != null);
      if (!connected) {
        throw new AssertionError("The payload from the server dropped the connection");
      }
    }
  }
}
