package io.github.danclypse.minelock.fabric.client.mixin;

import io.github.danclypse.minelock.fabric.client.BuiltInPack;
import java.util.Arrays;
import net.minecraft.client.Minecraft;
import net.minecraft.server.packs.repository.RepositorySource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/**
 * H-34: adds MineLock's built in pack to the sources of the client's pack repository, which {@code
 * Minecraft}'s constructor builds.
 */
@Mixin(Minecraft.class)
abstract class MinecraftPackMixin {
  @ModifyArg(
      method = "<init>",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/server/packs/repository/PackRepository;<init>([Lnet/minecraft/server/packs/repository/RepositorySource;)V"))
  private RepositorySource[] minelock$addBuiltInPack(RepositorySource[] sources) {
    RepositorySource[] all = Arrays.copyOf(sources, sources.length + 1);
    all[sources.length] = BuiltInPack.source();
    return all;
  }
}
