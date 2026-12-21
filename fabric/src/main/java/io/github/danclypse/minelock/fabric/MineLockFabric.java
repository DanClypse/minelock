package io.github.danclypse.minelock.fabric;

import io.github.danclypse.minelock.MineLockIds;
import io.github.danclypse.minelock.config.Config;
import io.github.danclypse.minelock.config.ConfigFile;
import io.github.danclypse.minelock.config.ConfigKeys;
import io.github.danclypse.minelock.config.ConfigLoad;
import io.github.danclypse.minelock.config.ConfigSide;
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

  /**
   * The server config from {@code config/minelock-server.json}, read once when this class loads,
   * which Fabric Loader does at start before {@link #onInitialize} (H-01). Also used by the
   * integrated server of single player.
   */
  public static final Config SERVER_CONFIG = loadConfig(ConfigSide.SERVER);

  /** Creates the entrypoint; Fabric Loader calls this once. */
  public MineLockFabric() {}

  /** Logs that MineLock loaded, with its version and whether its mechanics are on. */
  @Override
  public void onInitialize() {
    String version =
        FabricLoader.getInstance()
            .getModContainer(MineLockIds.MOD_ID)
            .map(mod -> mod.getMetadata().getVersion().getFriendlyString())
            .orElse("unknown");
    LOGGER.info(
        "{} {} loaded, mechanics {}",
        MineLockIds.MOD_NAME,
        version,
        SERVER_CONFIG.get(ConfigKeys.ENABLED) ? "on" : "off");
  }

  /**
   * Loads one side's config file from the game's config folder, writing it on first start, and logs
   * one warning per issue found in it.
   *
   * @param side The side to load.
   * @return The values to use; the defaults when the file cannot be read.
   */
  public static Config loadConfig(ConfigSide side) {
    ConfigLoad load = ConfigFile.load(FabricLoader.getInstance().getConfigDir(), side);
    for (String issue : load.issues()) {
      LOGGER.warn("{}: {}", side.fileName(), issue);
    }
    return load.config();
  }
}
