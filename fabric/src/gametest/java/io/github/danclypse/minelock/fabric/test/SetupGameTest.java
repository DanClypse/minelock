package io.github.danclypse.minelock.fabric.test;

import io.github.danclypse.minelock.MineLockIds;
import io.github.danclypse.minelock.config.ConfigFile;
import io.github.danclypse.minelock.config.ConfigSide;
import io.github.danclypse.minelock.fabric.MineLockFabric;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.gametest.framework.GameTestHelper;

/** Server game tests that check MineLock is installed and its mixins apply. */
public final class SetupGameTest {
  /** Creates the test class; the game test framework calls this. */
  public SetupGameTest() {}

  /**
   * Fails when MineLock is not loaded on the test server.
   *
   * @param helper The game test helper.
   */
  @GameTest
  public void modIsLoaded(GameTestHelper helper) {
    helper.assertTrue(
        FabricLoader.getInstance().isModLoaded(MineLockIds.MOD_ID), "MineLock is not loaded");
    helper.succeed();
  }

  /**
   * Fails when H-01 did not load the server config from its file in the config folder.
   *
   * @param helper The game test helper.
   */
  @GameTest
  public void serverConfigIsLoaded(GameTestHelper helper) {
    // AC-114: the server's file exists after start and holds the values in use.
    Path configDir = FabricLoader.getInstance().getConfigDir();
    helper.assertTrue(
        Files.exists(configDir.resolve(ConfigSide.SERVER.fileName())),
        "minelock-server.json was not written");
    helper.assertTrue(
        MineLockFabric.SERVER_CONFIG.equals(ConfigFile.load(configDir, ConfigSide.SERVER).config()),
        "The server config in use differs from its file");
    helper.succeed();
  }

  /**
   * Fails when a target class of the common mixin config does not load with its mixins applied.
   *
   * @param helper The game test helper.
   * @throws IOException When the mixin config or a mixin class file cannot be read.
   */
  @GameTest
  public void commonMixinTargetsLoad(GameTestHelper helper) throws IOException {
    List<String> failures =
        MixinTargets.loadAll("minelock.mixins.json", List.of("mixins", "server"));
    helper.assertTrue(failures.isEmpty(), "Mixin targets failed: " + failures);
    helper.succeed();
  }
}
