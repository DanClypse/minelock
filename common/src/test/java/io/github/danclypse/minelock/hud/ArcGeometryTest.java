package io.github.danclypse.minelock.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ArcGeometryTest {
  private static final double EPSILON = 1e-9;

  // Screen height of the captures the PARITY pixel values come from.
  private static final double S_1440 = 1440;

  // AC-73: at 1440p the arc matches PARITY's pixels within one screen pixel.
  @Test
  void sizesMatchTheCapturesAt1440p() {
    ArcGeometry arc = ArcGeometry.of(3, 1.0);
    assertEquals(12, arc.centerBelow() * S_1440, 1);
    assertEquals(72.8, arc.outerRadius() * S_1440, 1);
    assertEquals(62.3, (arc.outerRadius() - arc.thickness(1)) * S_1440, 1);
    assertEquals(10.5, arc.thickness(1) * S_1440, 1);
    assertEquals(67.5, ArcGeometry.MIDDLE_RADIUS * S_1440, 1);
  }

  // AC-73, PARITY C4: the width across the outer ends is 0.079 to 0.081 S at every resolution.
  @Test
  void widthMatchesDeadlockAtEveryResolution() {
    ArcGeometry arc = ArcGeometry.of(3, 1.0);
    double width = 2 * arc.outerRadius() * Math.sin(Math.toRadians(arc.spanDegrees() / 2));
    assertTrue(width >= 0.079 && width <= 0.081, "width " + width);
  }

  // AC-74: 3 sections of 33.25 degrees with 3 degree gaps, symmetric around straight down.
  @Test
  void threeSections() {
    ArcGeometry arc = ArcGeometry.of(3, 1.0);
    assertEquals(3, arc.sections());
    assertEquals(33.25, arc.sectionDegrees(), EPSILON);
    assertEquals(33.25, arc.endDegrees(0) - arc.startDegrees(0), EPSILON);
    assertEquals(3, arc.startDegrees(1) - arc.endDegrees(0), EPSILON);
    assertEquals(-arc.startDegrees(0), arc.endDegrees(2), EPSILON);
    assertEquals(0, (arc.startDegrees(1) + arc.endDegrees(1)) / 2, EPSILON);
  }

  // AC-75: 2 sections of 39 degrees with a 10 degree gap; other counts share 106 degrees.
  @Test
  void otherCounts() {
    ArcGeometry two = ArcGeometry.of(2, 1.0);
    assertEquals(39, two.sectionDegrees(), EPSILON);
    assertEquals(10, two.startDegrees(1) - two.endDegrees(0), EPSILON);
    assertEquals(-5, two.endDegrees(0), EPSILON);
    for (int count : new int[] {1, 4, 5, 6, 7, 8, 9, 10}) {
      ArcGeometry arc = ArcGeometry.of(count, 1.0);
      assertEquals(count, arc.sections());
      assertEquals(106, arc.spanDegrees(), EPSILON, "count " + count);
      assertEquals(-53, arc.startDegrees(0), EPSILON, "count " + count);
      assertEquals(53, arc.endDegrees(count - 1), EPSILON, "count " + count);
      if (count > 1) {
        assertEquals(3, arc.startDegrees(1) - arc.endDegrees(0), EPSILON, "count " + count);
      }
    }
    assertThrows(IllegalArgumentException.class, () -> ArcGeometry.of(0, 1.0));
    assertThrows(IllegalArgumentException.class, () -> ArcGeometry.of(11, 1.0));
  }

  // AC-77: hud.arcScale scales every size.
  @Test
  void scaleScalesEverySize() {
    ArcGeometry normal = ArcGeometry.of(3, 1.0);
    for (double scale : new double[] {0.5, 2.0}) {
      ArcGeometry scaled = ArcGeometry.of(3, scale);
      assertEquals(normal.centerBelow() * scale, scaled.centerBelow(), EPSILON);
      assertEquals(normal.outerRadius() * scale, scaled.outerRadius(), EPSILON);
      assertEquals(normal.thickness(1) * scale, scaled.thickness(1), EPSILON);
      assertEquals(normal.trackThickness() * scale, scaled.trackThickness(), EPSILON);
      assertEquals(normal.lowestPoint() * scale, scaled.lowestPoint(), EPSILON);
      assertEquals(normal.sectionDegrees(), scaled.sectionDegrees(), EPSILON);
    }
    assertThrows(IllegalArgumentException.class, () -> ArcGeometry.of(3, 2.1));
  }

  // REQ-HUD-02: the track runs along the outer 40% of the band; the window thickens it 1.25 times.
  @Test
  void trackAndWindowThickness() {
    ArcGeometry arc = ArcGeometry.of(3, 1.0);
    assertEquals(0.4 * ArcGeometry.BAND, arc.trackThickness(), EPSILON);
    assertEquals(arc.outerRadius(), arc.windowRadius(true, 0), EPSILON);
    double windowBand = arc.windowRadius(true, 1) - arc.windowRadius(false, 1);
    assertEquals(1.25 * ArcGeometry.BAND, windowBand, EPSILON);
    assertEquals(
        ArcGeometry.MIDDLE_RADIUS,
        (arc.windowRadius(true, 1) + arc.windowRadius(false, 1)) / 2,
        EPSILON);
  }

  // AC-136: the lowest point is the thickened outer edge straight down, or at the nearest end.
  @Test
  void lowestPoint() {
    ArcGeometry three = ArcGeometry.of(3, 1.0);
    assertEquals(0.0083 + 0.0469 + 1.25 * 0.0073 / 2, three.lowestPoint(), EPSILON);
    ArcGeometry two = ArcGeometry.of(2, 1.0);
    double outer = 0.0469 + 1.25 * 0.0073 / 2;
    assertEquals(0.0083 + outer * Math.cos(Math.toRadians(5)), two.lowestPoint(), EPSILON);
  }

  // AC-136: vanilla's attack indicator bar, 16 by 4 GUI pixels from 9.5 below the crosshair
  // center at 1920x1080, crosses the arc's sides at GUI scale 4 only; its full sprite, 16 tall,
  // reaches the spending overshoot, with the shake, from scale 2. Below the arc, nothing touches.
  @Test
  void attackIndicatorTouches() {
    ArcGeometry arc = ArcGeometry.of(3, 1.0);
    for (int scale = 1; scale <= 4; scale++) {
      double pixel = scale / 1080.0;
      boolean bar = arc.touches(-8 * pixel, 9.5 * pixel, 8 * pixel, 13.5 * pixel);
      boolean sprite = arc.touches(-8 * pixel, 9.5 * pixel, 8 * pixel, 25.5 * pixel);
      assertEquals(scale == 4, bar, "bar at GUI scale " + scale);
      assertEquals(scale >= 2, sprite, "sprite at GUI scale " + scale);
    }
    double below = arc.lowestPoint() + 0.001;
    assertFalse(arc.touches(-0.03, below, 0.03, below + 0.03));
  }

  // REQ-HUD-02, AC-81: fills follow stamina; a new count keeps the fractional stamina.
  @Test
  void sectionFills() {
    assertEquals(1, ArcGeometry.sectionFill(0, 1.5), EPSILON);
    assertEquals(0.5, ArcGeometry.sectionFill(1, 1.5), EPSILON);
    assertEquals(0, ArcGeometry.sectionFill(2, 1.5), EPSILON);
    assertEquals(0, ArcGeometry.sectionFill(0, 0), EPSILON);
    assertEquals(1, ArcGeometry.sectionFill(2, 3), EPSILON);
    // The same 1.5 points on 5 sections: the first full, the second half, the rest empty.
    ArcGeometry five = ArcGeometry.of(5, 1.0);
    double total = 0;
    for (int section = 0; section < five.sections(); section++) {
      total += ArcGeometry.sectionFill(section, 1.5);
    }
    assertEquals(1.5, total, EPSILON);
  }
}
