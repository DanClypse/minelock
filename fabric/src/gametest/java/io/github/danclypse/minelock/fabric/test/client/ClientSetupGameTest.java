package io.github.danclypse.minelock.fabric.test.client;

import io.github.danclypse.minelock.config.ConfigFile;
import io.github.danclypse.minelock.config.ConfigSide;
import io.github.danclypse.minelock.fabric.client.MineLockFabricClient;
import io.github.danclypse.minelock.fabric.test.MixinTargets;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.loader.api.FabricLoader;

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
   * Checks the client config loaded, loads the client mixin targets, opens a new singleplayer world
   * and saves one screenshot per GUI scale.
   *
   * @param context The client game test context.
   * @throws AssertionError When the client config differs from its file or a client mixin target
   *     fails to load.
   * @throws UncheckedIOException When a mixin config or mixin class file cannot be read.
   */
  @Override
  public void runTest(ClientGameTestContext context) {
    // AC-114: H-02 loaded the client's file, which holds the values in use.
    if (!MineLockFabricClient.CLIENT_CONFIG.equals(
        ConfigFile.load(FabricLoader.getInstance().getConfigDir(), ConfigSide.CLIENT).config())) {
      throw new AssertionError("The client config in use differs from minelock-client.json");
    }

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
