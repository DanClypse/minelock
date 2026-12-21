package io.github.danclypse.minelock.fabric.test.client;

import io.github.danclypse.minelock.MineLockIds;
import io.github.danclypse.minelock.fabric.client.BuiltInPack;
import io.github.danclypse.minelock.fabric.course.CourseCommand;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.locale.Language;
import net.minecraft.server.packs.repository.Pack;

/**
 * Client game test of H-34: MineLock's built in pack is required and selected, and MineLock's
 * translation keys resolve to English.
 *
 * <p>Fabric API, which the test mod loads, also serves mod language files, so the test checks the
 * pack itself and not only the text.
 */
@SuppressWarnings("UnstableApiUsage")
public final class BuiltInPackGameTest implements FabricClientGameTest {
  /** Creates the test class; the client game test framework calls this. */
  public BuiltInPackGameTest() {}

  /**
   * Checks the pack in the client's repository and resolves MineLock's keys.
   *
   * @param context The client game test context.
   * @throws AssertionError When the pack is missing, not required or not selected, or a key does
   *     not resolve.
   */
  @Override
  public void runTest(ClientGameTestContext context) {
    // AC-125: H-34 added the pack, and it is always selected.
    String problem =
        context.computeOnClient(client -> {
          Pack pack = client.getResourcePackRepository().getPack(MineLockIds.BUILT_IN_PACK_ID);
          if (pack == null) {
            return "The built in pack is missing from the repository";
          }
          if (!pack.isRequired()) {
            return "The built in pack is not required";
          }
          if (!client
              .getResourcePackRepository()
              .getSelectedIds()
              .contains(MineLockIds.BUILT_IN_PACK_ID)) {
            return "The built in pack is not selected";
          }
          return null;
        });
    if (problem != null) {
      throw new AssertionError(problem);
    }

    // AC-125: MineLock's texts come from translation keys with English provided.
    String built =
        context.computeOnClient(client ->
            Language.getInstance().has(CourseCommand.BUILT_KEY)
                ? I18n.get(CourseCommand.BUILT_KEY)
                : null);
    if (!"Built the MineLock movement course".equals(built)) {
      throw new AssertionError("The course key resolved to " + built);
    }
    String title = context.computeOnClient(client -> I18n.get(BuiltInPack.TITLE_KEY));
    if (!"MineLock".equals(title)) {
      throw new AssertionError("The pack title key resolved to " + title);
    }
  }
}
