package io.github.danclypse.minelock.fabric;

import io.github.danclypse.minelock.MineLockIds;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Fabric entrypoint that runs on both the client and the dedicated server.
 *
 * <p>Registered as the {@code main} entrypoint in {@code fabric.mod.json}.
 */
public final class MineLockFabric implements ModInitializer {
  /** Logger for MineLock on Fabric, named after the mod id. */
  public static final Logger LOGGER = LoggerFactory.getLogger(MineLockIds.MOD_ID);

  /** Creates the entrypoint; Fabric Loader calls this once. */
  public MineLockFabric() {}

  /** Logs that MineLock loaded, with its version. */
  @Override
  public void onInitialize() {
    String version =
        FabricLoader.getInstance()
            .getModContainer(MineLockIds.MOD_ID)
            .map(mod -> mod.getMetadata().getVersion().getFriendlyString())
            .orElse("unknown");
    LOGGER.info("{} {} loaded", MineLockIds.MOD_NAME, version);
  }
}
