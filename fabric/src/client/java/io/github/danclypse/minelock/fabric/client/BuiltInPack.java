package io.github.danclypse.minelock.fabric.client;

import io.github.danclypse.minelock.MineLockIds;
import io.github.danclypse.minelock.fabric.MineLockFabric;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackSelectionConfig;
import net.minecraft.server.packs.PathPackResources;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackCompatibility;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.server.packs.repository.RepositorySource;
import net.minecraft.world.flag.FeatureFlagSet;

/**
 * The required client resource pack that serves MineLock's own assets (language files) from the
 * jar, so they load without Fabric API (H-34, AC-125).
 *
 * <p>The pack is always selected and sits on top of vanilla's. Client only: H-34 adds {@link
 * #source()} to the client's pack repository.
 */
public final class BuiltInPack {
  /** Translation key of the pack's name in the resource pack screen. */
  public static final String TITLE_KEY = "minelock.pack.title";

  /** Translation key of the pack's description in the resource pack screen. */
  public static final String DESCRIPTION_KEY = "minelock.pack.description";

  private BuiltInPack() {}

  /**
   * Returns a repository source that offers the pack each time the repository reloads.
   *
   * <p>When no root of MineLock's mod container holds an {@code assets} folder, the source offers
   * nothing and logs a warning, so the game still starts.
   *
   * @return The repository source for H-34.
   */
  public static RepositorySource source() {
    return consumer -> {
      Optional<Path> root = assetsRoot();
      if (root.isEmpty()) {
        MineLockFabric.LOGGER.warn("MineLock's assets folder is missing; texts show as keys");
        return;
      }
      PackLocationInfo location =
          new PackLocationInfo(
              MineLockIds.BUILT_IN_PACK_ID,
              Component.translatable(TITLE_KEY),
              PackSource.BUILT_IN,
              Optional.empty());
      Pack.Metadata metadata =
          new Pack.Metadata(
              Component.translatable(DESCRIPTION_KEY),
              PackCompatibility.COMPATIBLE,
              FeatureFlagSet.of(),
              List.of());
      consumer.accept(
          new Pack(
              location,
              new PathPackResources.PathResourcesSupplier(root.get()),
              metadata,
              new PackSelectionConfig(true, Pack.Position.TOP, false)));
    };
  }

  // The root that holds assets: the jar in production, one of the resource folders in development.
  private static Optional<Path> assetsRoot() {
    return FabricLoader.getInstance()
        .getModContainer(MineLockIds.MOD_ID)
        .map(ModContainer::getRootPaths)
        .flatMap(paths ->
            paths.stream().filter(path -> Files.isDirectory(path.resolve("assets"))).findFirst());
  }
}
