package io.github.danclypse.minelock.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.management.ManagementFactory;
import org.junit.jupiter.api.Test;

class ArcAnimationTest {
  private static final double EPSILON = 1e-9;

  // One frame at 60 frames per second, the tolerance of AC-80, in ms.
  private static final long FRAME_MS = 17;

  // REQ-HUD-02, AC-80: collapse at once, regrow to 1.2 by 180 ms, settled at 195 ms.
  @Test
  void spending() {
    ArcAnimation arc = new ArcAnimation();
    assertEquals(1, arc.fillFactor(0), EPSILON);
    arc.spend(1000);
    assertEquals(0, arc.fillFactor(1000), EPSILON);
    assertEquals(0.6, arc.fillFactor(1090), EPSILON);
    assertEquals(1.2, arc.fillFactor(1180), EPSILON);
    assertEquals(1.1, arc.fillFactor(1187), 0.02);
    assertEquals(1, arc.fillFactor(1195), EPSILON);
    assertEquals(1, arc.fillFactor(5000), EPSILON);
    // Within one frame of each measured point, the factor is within a frame's change of it.
    assertTrue(arc.fillFactor(1180 - FRAME_MS) > 1.0);
    assertTrue(arc.fillFactor(1195 - FRAME_MS) > 1.0);
  }

  // REQ-HUD-02, AC-26: the window shows on dash ticks 6 through 10.
  @Test
  void dashJumpWindowTicks() {
    for (int tick = 0; tick <= 14; tick++) {
      assertEquals(
          tick >= 6 && tick <= 10, ArcAnimation.dashJumpWindow(true, tick, 2, 1), "tick " + tick);
    }
    assertFalse(ArcAnimation.dashJumpWindow(false, 8, 2, 1));
  }

  // AC-79: with less than 1 point left after the dash, the arc does not turn cyan.
  @Test
  void noWindowWithoutStaminaForTheJump() {
    assertFalse(ArcAnimation.dashJumpWindow(true, 8, 0.99, 1));
    assertTrue(ArcAnimation.dashJumpWindow(true, 8, 1.0, 1));
  }

  // REQ-HUD-02: cyan in the window, darkening back over 33 ms after it.
  @Test
  void windowFadesOver33Ms() {
    ArcAnimation arc = new ArcAnimation();
    assertEquals(0, arc.windowBlend(0), EPSILON);
    arc.window(true, 100);
    assertEquals(1, arc.windowBlend(200), EPSILON);
    arc.window(true, 300);
    arc.window(false, 350);
    assertEquals(1, arc.windowBlend(350), EPSILON);
    assertEquals(0.5, arc.windowBlend(366), 0.04);
    assertEquals(0, arc.windowBlend(383), EPSILON);
    assertEquals(0, arc.windowBlend(1000), EPSILON);
  }

  // AC-86: red for 50 ms, gone by 90 ms; shake of 0.002 S each way for 250 ms.
  @Test
  void failedAction() {
    ArcAnimation arc = new ArcAnimation();
    assertEquals(0, arc.failOpacity(0), EPSILON);
    assertEquals(0, arc.shake(0), EPSILON);
    arc.fail(2000);
    assertEquals(1, arc.failOpacity(2000), EPSILON);
    assertEquals(1, arc.failOpacity(2050), EPSILON);
    assertEquals(0.5, arc.failOpacity(2070), EPSILON);
    assertEquals(0, arc.failOpacity(2090), EPSILON);
    assertEquals(0.002, arc.shake(2000), EPSILON);
    assertEquals(-0.002, arc.shake(2030), EPSILON);
    assertEquals(0.002, arc.shake(2060), EPSILON);
    assertEquals(-0.002, arc.shake(2249), EPSILON);
    assertEquals(0, arc.shake(2250), EPSILON);
    // A second failure restarts both.
    arc.fail(3000);
    assertEquals(1, arc.failOpacity(3010), EPSILON);
    assertEquals(0.002, arc.shake(3010), EPSILON);
  }

  // REQ-HUD-02: colors blend channel by channel, and opacity scales only alpha.
  @Test
  void colors() {
    assertEquals(
        ArcColors.DASH_JUMP_WINDOW, ArcColors.lerp(ArcColors.FULL, ArcColors.DASH_JUMP_WINDOW, 1));
    assertEquals(ArcColors.FULL, ArcColors.lerp(ArcColors.FULL, ArcColors.DASH_JUMP_WINDOW, 0));
    assertEquals(0xFF7AADAC, ArcColors.lerp(ArcColors.FULL, ArcColors.DASH_JUMP_WINDOW, 0.5));
    assertEquals(0x80A52F22, ArcColors.withOpacity(ArcColors.FAILED, 128 / 255.0));
    assertEquals(77, ArcColors.TRACK >>> 24);
  }

  // AC-82: visible at full stamina, unless hud.fadeWhenFull fades it over 300 ms after 3 s.
  @Test
  void fadeWhenFull() {
    ArcAnimation arc = new ArcAnimation();
    arc.full(true, 1000);
    assertEquals(1, arc.opacity(false, 60_000), EPSILON);
    assertEquals(1, arc.opacity(true, 4000), EPSILON);
    assertEquals(0.5, arc.opacity(true, 4150), EPSILON);
    assertEquals(0, arc.opacity(true, 4300), EPSILON);
    // Spending shows the arc at once; full again restarts the 3 s.
    arc.full(false, 5000);
    assertEquals(1, arc.opacity(true, 5000), EPSILON);
    arc.full(true, 6000);
    arc.full(true, 8000);
    assertEquals(1, arc.opacity(true, 9000), EPSILON);
    assertEquals(0, arc.opacity(true, 9300), EPSILON);
  }

  // RISK-20: a frame's queries allocate nothing.
  @Test
  void queriesAllocateNothing() {
    com.sun.management.ThreadMXBean threads =
        (com.sun.management.ThreadMXBean) ManagementFactory.getThreadMXBean();
    ArcAnimation arc = new ArcAnimation();
    ArcGeometry geometry = ArcGeometry.of(3, 1.0);
    // Warm up so the JIT has compiled the path before it is measured.
    double sink = frames(arc, geometry, 200_000);
    long before = threads.getCurrentThreadAllocatedBytes();
    sink += frames(arc, geometry, 1_000_000);
    long allocated = threads.getCurrentThreadAllocatedBytes() - before;
    assertTrue(allocated < 1024, "allocated " + allocated + " bytes, " + sink);
  }

  private static double frames(ArcAnimation arc, ArcGeometry geometry, int count) {
    double sum = 0;
    for (int frame = 0; frame < count; frame++) {
      long now = frame * 16L;
      if (frame % 50 == 0) {
        arc.spend(now);
      }
      if (frame % 70 == 0) {
        arc.fail(now);
      }
      arc.window(ArcAnimation.dashJumpWindow(true, frame % 15, 2, 1), now);
      arc.full(frame % 300 < 200, now);
      sum += arc.fillFactor(now) + arc.windowBlend(now) + arc.failOpacity(now) + arc.shake(now);
      sum += arc.opacity(true, now);
      for (int section = 0; section < geometry.sections(); section++) {
        sum += geometry.startDegrees(section) + ArcGeometry.sectionFill(section, frame % 4);
      }
      sum += ArcColors.lerp(ArcColors.FULL, ArcColors.DASH_JUMP_WINDOW, arc.windowBlend(now));
    }
    return sum;
  }
}
