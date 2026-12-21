package io.github.danclypse.minelock.fabric.test.client;

import io.github.danclypse.minelock.fabric.client.hud.StaminaArc;
import io.github.danclypse.minelock.fabric.client.hud.StaminaArcElement;
import io.github.danclypse.minelock.fabric.client.movement.MineLockClientConnection;
import io.github.danclypse.minelock.fabric.client.movement.MineLockClientSession;
import io.github.danclypse.minelock.fabric.server.MineLockServerSession;
import io.github.danclypse.minelock.hud.ArcGeometry;
import io.github.danclypse.minelock.hud.ArcSnapshot;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import javax.imageio.ImageIO;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotComparisonOptions;
import net.minecraft.client.AttackIndicatorStatus;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.Minecraft;

/**
 * Client game tests of the stamina arc: its size in screen pixels at several windows and GUI
 * scales, each state against a reviewed reference image at GUI scales 1 to 4, the attack
 * indicator's place, and no arc while mechanics are off.
 *
 * <p>The test writes the arc's snapshot and clock itself, as the movement tick will, so each state
 * shows at an exact time. The world is fixed by the test world builder (time and weather stand
 * still); clouds and view bobbing are turned off so the sky behind the arc never changes.
 */
@SuppressWarnings("UnstableApiUsage")
public final class StaminaArcGameTest implements FabricClientGameTest {
  /** Ticks after joining by which the server's settings have arrived. */
  private static final int SETTLE_TICKS = 20;

  /** A morning sky to the west, away from the sun, behind the arc. */
  private static final float YAW = 90f;

  private static final float PITCH = -45f;

  private final long[] now = {1_000_000};

  /** Creates the test class; the client game test framework calls this. */
  public StaminaArcGameTest() {}

  /**
   * Runs the arc's checks in one world, then the world without MineLock's server.
   *
   * @param context The client game test context.
   * @throws AssertionError When the arc is the wrong size, differs from a reference image, covers
   *     the attack indicator, or shows while mechanics are off.
   */
  @Override
  public void runTest(ClientGameTestContext context) {
    context.runOnClient(client -> {
      client.options.hideGui = false;
      client.options.cloudStatus().set(CloudStatus.OFF);
      client.options.bobView().set(false);
      client.options.attackIndicator().set(AttackIndicatorStatus.CROSSHAIR);
    });
    try (TestSingleplayerContext world = context.worldBuilder().create()) {
      world.getClientLevel().waitForChunksRender();
      context.waitTicks(SETTLE_TICKS);
      context.getInput().lookAt(YAW, PITCH);
      StaminaArc arc = context.computeOnClient(client -> session(client).arc());
      check(session(context).mechanicsOn(), "Mechanics are off in singleplayer");
      context.runOnClient(client -> arc.useClock(() -> now[0]));
      sizes(context, arc);
      states(context, arc);
      attackIndicator(context, arc);
      check(arc.framesDrawn() > 0, "The arc was never drawn");
    }
    noArcWithoutServer(context);
  }

  // AC-73: center, middle radius and band, straight down, within one screen pixel.
  private void sizes(ClientGameTestContext context, StaminaArc arc) {
    int[][] windows = {{854, 480}, {1920, 1080}, {3440, 1440}};
    for (int[] window : windows) {
      context.getInput().resizeWindow(window[0], window[1]);
      for (int scale = 1; scale <= 4; scale++) {
        if (window[1] / scale < 240) {
          continue;
        }
        guiScale(context, scale);
        show(context, arc, 3, 3, false);
        String name = "arc-size-" + window[0] + "x" + window[1] + "-gui" + scale;
        measure(context, context.takeScreenshot(name), window[1], scale, name);
      }
    }
  }

  // AC-78: each state of REQ-HUD-02, AC-77's scales and AC-82's fade at GUI scales 1 to 4.
  private void states(ClientGameTestContext context, StaminaArc arc) {
    context.getInput().resizeWindow(1920, 1080);
    for (int scale = 1; scale <= 4; scale++) {
      guiScale(context, scale);
      String gui = "-gui" + scale;
      show(context, arc, 3, 3, false);
      compare(context, "full" + gui);
      // Spending: collapsed then regrowing at 90 ms, overshooting at 180 ms.
      spend(context, arc, 2, 3, 90);
      compare(context, "spending-90ms" + gui);
      spend(context, arc, 2, 3, 180);
      compare(context, "spending-180ms" + gui);
      show(context, arc, 1.6, 3, false);
      compare(context, "recharging" + gui);
      show(context, arc, 0.3, 3, false);
      compare(context, "depleted" + gui);
      show(context, arc, 2, 3, true);
      compare(context, "dash-jump-window" + gui);
      // The window closed 16 ms ago: halfway back to the stamina state.
      show(context, arc, 2, 3, false);
      advance(context, 16);
      compare(context, "dash-jump-window-closing" + gui);
      // AC-75 and AC-81, pending #14: 2 and 4 sections.
      show(context, arc, 1.5, 2, false);
      compare(context, "two-sections" + gui);
      show(context, arc, 2.5, 4, false);
      compare(context, "four-sections" + gui);
      // AC-77: hud.arcScale at both ends of its range.
      configure(context, arc, 0.5, false);
      show(context, arc, 1.6, 3, false);
      compare(context, "scale-0.5" + gui);
      configure(context, arc, 2.0, false);
      show(context, arc, 1.6, 3, false);
      compare(context, "scale-2.0" + gui);
      // AC-82: hud.fadeWhenFull, 150 ms into the fade after 3 s at full stamina.
      configure(context, arc, 1.0, true);
      show(context, arc, 3, 3, false);
      advance(context, 3150);
      compare(context, "fading-when-full" + gui);
      configure(context, arc, 1.0, false);
    }
  }

  // AC-136, AC-89: the bar crosses the arc at GUI scale 4 only, and then moves below it.
  private void attackIndicator(ClientGameTestContext context, StaminaArc arc) {
    context.getInput().resizeWindow(1920, 1080);
    for (int scale = 1; scale <= 4; scale++) {
      guiScale(context, scale);
      show(context, arc, 3, 3, false);
      int gui = scale;
      int[] rows =
          context.computeOnClient(client -> {
            int width = client.getWindow().getGuiScaledWidth();
            int height = client.getWindow().getGuiScaledHeight();
            int vanilla = height / 2 - 7 + 16;
            int moved = arc.attackIndicatorY(vanilla, false, width, height, 1080, gui);
            client.player.resetAttackStrengthTicker();
            return new int[] {vanilla, moved};
          });
      check(
          (rows[1] != rows[0]) == (scale == 4),
          "The attack indicator bar at GUI scale " + scale + " is at " + rows[1]);
      compare(context, "attack-indicator-gui" + scale);
    }
  }

  // AC-108: on a server without MineLock, the arc never shows.
  private static void noArcWithoutServer(ClientGameTestContext context) {
    System.setProperty(MineLockServerSession.DISABLE_PROPERTY, "true");
    try (TestSingleplayerContext world = context.worldBuilder().create()) {
      world.getClientLevel().waitForChunksRender();
      context.waitTicks(SETTLE_TICKS);
      check(!session(context).mechanicsOn(), "Mechanics are on without MineLock's server");
      check(
          context.computeOnClient(client -> session(client).arc().framesDrawn()) == 0,
          "The arc showed while mechanics are off");
    } finally {
      System.clearProperty(MineLockServerSession.DISABLE_PROPERTY);
    }
  }

  // Writes the snapshot as the movement tick does and lets two ticks of frames draw it, with the
  // clock far past any earlier animation.
  private void show(
      ClientGameTestContext context, StaminaArc arc, double stamina, int max, boolean window) {
    now[0] += 10_000;
    context.runOnClient(client -> arc.snapshot().set(stamina, max, window));
    context.waitTicks(2);
  }

  // Spends at the current time, then shows the arc the given time later.
  private void spend(
      ClientGameTestContext context, StaminaArc arc, double after, int max, long ms) {
    now[0] += 10_000;
    context.runOnClient(client -> {
      ArcSnapshot snapshot = arc.snapshot();
      snapshot.set(after, max, false);
      snapshot.spend();
    });
    context.waitTicks(1);
    advance(context, ms);
  }

  private void advance(ClientGameTestContext context, long ms) {
    now[0] += ms;
    context.waitTicks(1);
  }

  private static void configure(
      ClientGameTestContext context, StaminaArc arc, double scale, boolean fade) {
    context.runOnClient(client -> arc.configure(arc.snapshot().maxPoints(), scale, fade));
  }

  private static void guiScale(ClientGameTestContext context, int scale) {
    context.runOnClient(client -> {
      client.options.guiScale().set(scale);
      client.resizeGui();
    });
  }

  // The crosshair and the arc at hud.arcScale 2.0, which reaches 0.12 screen heights down.
  private static void compare(ClientGameTestContext context, String name) {
    int[] window =
        context.computeOnClient(
            client -> new int[] {client.getWindow().getWidth(), client.getWindow().getHeight()});
    int width = (int) (0.30 * window[1]);
    int height = (int) (0.18 * window[1]);
    context.assertScreenshotEquals(
        TestScreenshotComparisonOptions.of("arc/" + name)
            .withRegion((window[0] - width) / 2, window[1] / 2 - window[1] / 25, width, height)
            .saveWithFileName("arc-" + name));
  }

  // Scans the column under the crosshair for the full band's grey against the blue sky.
  private static void measure(
      ClientGameTestContext context, Path screenshot, int screenHeight, int scale, String name) {
    BufferedImage image;
    try {
      image = ImageIO.read(screenshot.toFile());
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
    float[] cross =
        context.computeOnClient(client ->
            new float[] {
              StaminaArcElement.crosshairCenter(client.getWindow().getGuiScaledWidth()) * scale,
              StaminaArcElement.crosshairCenter(client.getWindow().getGuiScaledHeight()) * scale
            });
    int x = (int) cross[0];
    int first = -1;
    int last = -1;
    // Below the crosshair sprite, 7.5 GUI pixels under its center.
    for (int y = (int) (cross[1] + 8 * scale);
        y < Math.min(image.getHeight(), cross[1] + 0.2 * screenHeight);
        y++) {
      int rgb = image.getRGB(x, y);
      int red = (rgb >> 16) & 0xFF;
      int blue = rgb & 0xFF;
      // The sky is far bluer than red; the full band's grey is not (#B0ACAB).
      if (blue - red < 40) {
        first = first < 0 ? y : first;
        last = y;
      }
    }
    check(first >= 0, name + ": no band under the crosshair");
    double inner = first - cross[1];
    double outer = last + 1 - cross[1];
    double expectedInner = (ArcGeometry.CENTER_BELOW + ArcGeometry.MIDDLE_RADIUS) * screenHeight;
    double half = ArcGeometry.BAND / 2 * screenHeight;
    check(
        Math.abs(inner - (expectedInner - half)) <= 1
            && Math.abs(outer - (expectedInner + half)) <= 1,
        name
            + ": band from "
            + inner
            + " to "
            + outer
            + " pixels below the crosshair, expected "
            + (expectedInner - half)
            + " to "
            + (expectedInner + half));
  }

  private static MineLockClientSession session(ClientGameTestContext context) {
    return context.computeOnClient(StaminaArcGameTest::session);
  }

  private static MineLockClientSession session(Minecraft client) {
    return ((MineLockClientConnection) client.getConnection()).minelock$session();
  }

  private static void check(boolean condition, String message) {
    if (!condition) {
      throw new AssertionError(message);
    }
  }
}
