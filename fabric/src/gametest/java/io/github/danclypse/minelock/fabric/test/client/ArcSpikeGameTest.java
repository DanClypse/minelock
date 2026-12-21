package io.github.danclypse.minelock.fabric.test.client;

import io.github.danclypse.minelock.fabric.client.spike.SpikeArcElement;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Spike 54: screenshots of the arc at GUI scales 1 to 4 and its cost per frame; throwaway. */
@SuppressWarnings("UnstableApiUsage")
public final class ArcSpikeGameTest implements FabricClientGameTest {
  private static final Logger LOG = LoggerFactory.getLogger("minelock-spike54");

  /** Creates the test; the framework calls this. */
  public ArcSpikeGameTest() {}

  /**
   * Captures the arc in a flat world and logs its cost.
   *
   * @param context The client game test context.
   */
  @Override
  public void runTest(ClientGameTestContext context) {
    try (TestSingleplayerContext world = context.worldBuilder().create()) {
      world.getClientLevel().waitForChunksRender();
      context.runOnClient(mc -> mc.options.hideGui = false);
      int[][] windows = {{1920, 1080}, {854, 480}, {3440, 1440}};
      for (int[] size : windows) {
        context.getInput().resizeWindow(size[0], size[1]);
        for (int scale = 1; scale <= 4; scale++) {
          int s = scale;
          context.runOnClient(mc -> {
            mc.options.guiScale().set(s);
            mc.resizeGui();
          });
          for (float pitch : new float[] {-60f, 60f}) {
            context.getInput().lookAt(0f, pitch);
            context.waitTicks(3);
            String sky = pitch < 0 ? "sky" : "ground";
            context.takeScreenshot("arc-" + size[0] + "x" + size[1] + "-gui" + s + "-" + sky);
          }
        }
      }
      // The same at 3440x1440 with a one screen pixel alpha fade on the curved edges.
      context.getInput().resizeWindow(3440, 1440);
      for (int scale = 1; scale <= 4; scale++) {
        int s = scale;
        context.runOnClient(mc -> {
          mc.options.guiScale().set(s);
          mc.resizeGui();
          SpikeArcElement.feather = 1f / s;
        });
        context.getInput().lookAt(0f, -60f);
        context.waitTicks(3);
        context.takeScreenshot("feather-3440x1440-gui" + s + "-sky");
      }
      // Cost at 3440x1440, GUI scale 4, over 400 frames, for two tessellations.
      for (int quads : new int[] {24, 48}) {
        context.runOnClient(mc -> {
          SpikeArcElement.quadsPerSection = quads;
          SpikeArcElement.resetStats();
        });
        context.waitTicks(400);
        context.runOnClient(mc ->
            LOG.info(
                "SPIKE54 quads={} feather={} frames={} build={} us/frame extract={} us/frame alloc={} bytes",
                quads,
                SpikeArcElement.frames,
                SpikeArcElement.buildNanos / 1000.0 / SpikeArcElement.frames,
                SpikeArcElement.extractNanos / 1000.0 / SpikeArcElement.frames,
                SpikeArcElement.allocatedBytes));
      }
    }
  }
}
