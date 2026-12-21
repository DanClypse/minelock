package io.github.danclypse.minelock.fabric.test.client;

import io.github.danclypse.minelock.fabric.spike.SpikeState;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerConnection;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Spike 52: runs the travel hooks on a dedicated server and logs what vanilla does; throwaway. */
@SuppressWarnings("UnstableApiUsage")
public final class TravelSpikeGameTest implements FabricClientGameTest {
  private static final Logger LOG = LoggerFactory.getLogger("minelock-spike");

  /** Creates the test; the framework calls this. */
  public TravelSpikeGameTest() {}

  /**
   * Runs each scenario on a flat dedicated server in survival and logs positions per tick.
   *
   * @param context The client game test context.
   */
  @Override
  public void runTest(ClientGameTestContext context) {
    Properties props = new Properties();
    props.setProperty("level-type", "minecraft:flat");
    props.setProperty("spawn-protection", "0");
    try (TestDedicatedServerContext server = context.worldBuilder().createServer(props);
        TestServerConnection connection = server.connect()) {
      connection.getClientLevel().waitForChunksRender();
      String name = context.computeOnClient(mc -> mc.player.getName().getString());
      server.runCommand("gamemode survival " + name);
      server.runCommand("gamerule fall_damage false");

      // Ground dash: 0.4536 b/t for 14 ticks along +z.
      start(context, server, name);
      context.runOnClient(mc -> {
        SpikeState.dashX = 0;
        SpikeState.dashZ = 0.4536;
        SpikeState.dashTicks = 14;
      });
      report(context, server, name, "ground dash", trace(context, 24));

      // Ground dash holding forward: H-12 must stop input acceleration.
      start(context, server, name);
      context.getInput().holdKey(options -> options.keyUp);
      context.runOnClient(mc -> {
        SpikeState.dashX = 0;
        SpikeState.dashZ = 0.4536;
        SpikeState.dashTicks = 14;
      });
      List<double[]> held = trace(context, 16);
      context.getInput().releaseKey(options -> options.keyUp);
      report(context, server, name, "ground dash holding forward", held);

      // Dash into a wall 3 blocks ahead.
      start(context, server, name);
      server.runCommand("fill -2 -60 4 2 -57 4 minecraft:stone");
      context.waitTicks(5);
      context.runOnClient(mc -> {
        SpikeState.dashX = 0;
        SpikeState.dashZ = 0.4536;
        SpikeState.dashTicks = 14;
      });
      report(context, server, name, "dash into wall", trace(context, 24));
      server.runCommand("fill -2 -60 4 2 -57 4 minecraft:air");

      // Air drag: launch at 0.45 b/t forward and 0.42 up, no keys.
      start(context, server, name);
      context.runOnClient(mc -> {
        SpikeState.airDrag = true;
        mc.player.setDeltaMovement(0, 0.42, 0.45);
      });
      report(context, server, name, "air drag", trace(context, 24));

      // Vanilla air friction for comparison.
      start(context, server, name);
      context.runOnClient(mc -> mc.player.setDeltaMovement(0, 0.42, 0.45));
      report(context, server, name, "vanilla air", trace(context, 24));

      // Air dash: jump, then at tick 5 set 0.406 b/t with gravity off 9 ticks.
      start(context, server, name);
      context.runOnClient(mc -> {
        SpikeState.airDrag = true;
        mc.player.setDeltaMovement(0, 0.42, 0);
      });
      List<double[]> rows = trace(context, 5);
      context.runOnClient(mc -> {
        Vec3 v = mc.player.getDeltaMovement();
        mc.player.setDeltaMovement(0, 0, 0.406);
        SpikeState.gravityOffTicks = 9;
      });
      rows.addAll(trace(context, 30));
      report(context, server, name, "air dash hold", rows);

      // Sprint jump with the boost dropped, against vanilla's.
      for (boolean drop : new boolean[] {false, true}) {
        start(context, server, name);
        boolean dropBoost = drop;
        context.runOnClient(mc -> {
          SpikeState.noSprintBoost = dropBoost;
          mc.player.setSprinting(true);
          mc.player.jumpFromGround();
        });
        report(context, server, name, "sprint jump drop=" + drop, trace(context, 6));
      }
    }
  }

  private static void start(
      ClientGameTestContext context, TestDedicatedServerContext server, String name) {
    context.runOnClient(mc -> SpikeState.reset());
    server.runCommand("tp " + name + " 0.5 -60 0.5 0 0");
    context.waitTicks(40);
  }

  // One row per tick: x, y, z, then horizontal and vertical velocity on the client.
  private static List<double[]> trace(ClientGameTestContext context, int ticks) {
    List<double[]> rows = new ArrayList<>();
    for (int i = 0; i < ticks; i++) {
      context.waitTick();
      rows.add(
          context.computeOnClient(mc -> {
            Vec3 p = mc.player.position();
            Vec3 v = mc.player.getDeltaMovement();
            return new double[] {p.x, p.y, p.z, v.horizontalDistance(), v.y};
          }));
    }
    return rows;
  }

  private static void report(
      ClientGameTestContext context,
      TestDedicatedServerContext server,
      String name,
      String label,
      List<double[]> rows) {
    context.waitTicks(10);
    Vec3 client = context.computeOnClient(mc -> mc.player.position());
    Vec3 serverPos =
        server.computeOnServer(s -> s.getPlayerList().getPlayerByName(name).position());
    StringBuilder out = new StringBuilder("SPIKE " + label + "\n");
    double lastZ = Double.NaN;
    int jumpsBack = 0;
    for (int i = 0; i < rows.size(); i++) {
      double[] r = rows.get(i);
      if (!Double.isNaN(lastZ) && r[2] < lastZ - 0.2) {
        jumpsBack++;
      }
      lastZ = r[2];
      out.append(
          String.format(
              "  t%02d x=%.4f y=%.4f z=%.4f h=%.5f vy=%.5f%n",
              i + 1, r[0], r[1], r[2], r[3], r[4]));
    }
    out.append(
        String.format(
            "  backward jumps=%d client=%s server=%s gap=%.4f",
            jumpsBack, client, serverPos, client.distanceTo(serverPos)));
    LOG.info(out.toString());
  }
}
