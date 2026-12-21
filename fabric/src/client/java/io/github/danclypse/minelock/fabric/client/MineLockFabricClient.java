package io.github.danclypse.minelock.fabric.client;

import io.github.danclypse.minelock.MineLockIds;
import io.github.danclypse.minelock.config.Config;
import io.github.danclypse.minelock.config.ConfigSide;
import io.github.danclypse.minelock.fabric.MineLockFabric;
import net.fabricmc.api.ClientModInitializer;

/**
 * Fabric entrypoint that runs only on the client.
 *
 * <p>Registered as the {@code client} entrypoint in {@code fabric.mod.json}.
 */
public final class MineLockFabricClient implements ClientModInitializer {
  /**
   * The client config from {@code config/minelock-client.json}, read once when this class loads,
   * which Fabric Loader does at start before {@link #onInitializeClient} (H-02).
   */
  public static final Config CLIENT_CONFIG = MineLockFabric.loadConfig(ConfigSide.CLIENT);

  /** Creates the entrypoint; Fabric Loader calls this once on the client. */
  public MineLockFabricClient() {}

  /** Logs that the client side of MineLock started, with the client config file it read. */
  @Override
  public void onInitializeClient() {
    MineLockFabric.LOGGER.info(
        "{} client started with {}", MineLockIds.MOD_NAME, CLIENT_CONFIG.side().fileName());
  }
}
