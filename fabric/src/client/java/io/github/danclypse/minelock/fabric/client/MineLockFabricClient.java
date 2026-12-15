package io.github.danclypse.minelock.fabric.client;

import io.github.danclypse.minelock.MineLockIds;
import io.github.danclypse.minelock.fabric.MineLockFabric;
import net.fabricmc.api.ClientModInitializer;

/**
 * Fabric entrypoint that runs only on the client.
 *
 * <p>Registered as the {@code client} entrypoint in {@code fabric.mod.json}.
 */
public final class MineLockFabricClient implements ClientModInitializer {
  /** Creates the entrypoint; Fabric Loader calls this once on the client. */
  public MineLockFabricClient() {}

  /** Logs that the client side of MineLock started. */
  @Override
  public void onInitializeClient() {
    MineLockFabric.LOGGER.info("{} client started", MineLockIds.MOD_NAME);
  }
}
