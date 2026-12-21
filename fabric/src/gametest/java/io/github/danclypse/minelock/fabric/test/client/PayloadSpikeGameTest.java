package io.github.danclypse.minelock.fabric.test.client;

import io.github.danclypse.minelock.fabric.spike.SpikeLog;
import java.util.Properties;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerConnection;

/** Spike 53: the payload round trip on a dedicated server with Fabric API present; throwaway. */
@SuppressWarnings("UnstableApiUsage")
public final class PayloadSpikeGameTest implements FabricClientGameTest {
  /** Creates the test; the framework calls this. */
  public PayloadSpikeGameTest() {}

  /**
   * Joins a flat dedicated server and lets the client's spike mixin send its payloads.
   *
   * @param context The client game test context.
   */
  @Override
  public void runTest(ClientGameTestContext context) {
    System.setProperty("minelock.spike53.stay", "true");
    Properties props = new Properties();
    props.setProperty("level-type", "minecraft:flat");
    try (TestDedicatedServerContext server = context.worldBuilder().createServer(props);
        TestServerConnection connection = server.connect()) {
      connection.getClientLevel().waitForChunksRender();
      String name = context.computeOnClient(mc -> mc.player.getName().getString());
      server.runCommand("gamemode survival " + name);
      context.waitFor(mc -> SpikeLog.sent >= SpikeLog.SENDS + 40, 600);
      int echoes = context.computeOnClient(mc -> SpikeLog.CLIENT.size());
      if (echoes != SpikeLog.SENDS) {
        throw new AssertionError("echoes " + echoes);
      }
    }
  }
}
