package io.github.danclypse.minelock.fabric.test.client;

import io.github.danclypse.minelock.fabric.test.MixinTargets;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

/**
 * Client game test that checks the client mixins apply and that a singleplayer world renders with
 * MineLock installed, at each fixed GUI scale.
 */
@SuppressWarnings("UnstableApiUsage")
public final class ClientSetupGameTest implements FabricClientGameTest {
  /** GUI scales the HUD is captured at; 0 is the automatic scale. */
  private static final int[] GUI_SCALES = {1, 2, 3, 4, 0};

  /** Creates the test class; the client game test framework calls this. */
  public ClientSetupGameTest() {}

  /**
   * Loads the client mixin targets, opens a new singleplayer world and saves one screenshot per GUI
   * scale.
   *
   * @param context The client game test context.
   * @throws AssertionError When a client mixin target fails to load.
   * @throws UncheckedIOException When a mixin config or mixin class file cannot be read.
   */
  @Override
  public void runTest(ClientGameTestContext context) {
    List<String> failures;
    try {
      failures = MixinTargets.loadAll("minelock.client.mixins.json", List.of("mixins", "client"));
      failures.addAll(MixinTargets.loadAll("minelock.mixins.json", List.of("mixins", "client")));
    } catch (IOException error) {
      throw new UncheckedIOException(error);
    }
    if (!failures.isEmpty()) {
      throw new AssertionError("Client mixin targets failed: " + failures);
    }

    try (TestSingleplayerContext world = context.worldBuilder().create()) {
      world.getClientLevel().waitForChunksRender();
      for (int scale : GUI_SCALES) {
        context.runOnClient(client -> client.options.guiScale().set(scale));
        context.waitTick();
        context.takeScreenshot("minelock-world-gui" + scale);
      }
    }
  }
}
