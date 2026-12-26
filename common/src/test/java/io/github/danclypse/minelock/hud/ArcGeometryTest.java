package io.github.danclypse.minelock.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class ArcGeometryTest {
  private static final double EPSILON = 1e-9;

  // Screen height of the captures the PARITY pixel values come from.
  private static final double S_1440 = 1440;

  // AC-73: at 1440p the arc matches PARITY's pixels within half a pixel.
  @Test
  void sizesMatchTheCapturesAt1440p() {
    ArcGeometry arc = ArcGeometry.of(3, 1.0);
    assertEquals(1, arc.centerBelow() * S_1440, 0.5);
    assertEquals(82.7, arc.outerRadius() * S_1440, 0.5);
    assertEquals(71.6, (arc.outerRadius() - arc.thickness(1)) * S_1440, 0.5);
    assertEquals(11.1, arc.thickness(1) * S_1440, 0.5);
    assertEquals(77.2, ArcGeometry.MIDDLE_RADIUS * S_1440, 0.5);
  }

  // AC-73, PARITY M14: the arc is 118 px wide at 1440p, less than one pixel cut at each corner.
  @Test
  void widthMatchesTheCaptures() {
    ArcGeometry arc = ArcGeometry.of(3, 1.0);
    double width = 2 * arc.outerRadius() * Math.sin(Math.toRadians(arc.spanDegrees() / 2));
    assertEquals(118, width * S_1440, 2);
  }

  // AC-74: 3 sections of 28.5 degrees with 3.1 degree gaps, symmetric around straight down.
  @Test
  void threeSections() {
    ArcGeometry arc = ArcGeometry.of(3, 1.0);
    assertEquals(3, arc.sections());
    assertEquals(28.5, arc.sectionDegrees(), 0.05);
    assertEquals(arc.sectionDegrees(), arc.endDegrees(0) - arc.startDegrees(0), EPSILON);
    assertEquals(3.1, arc.startDegrees(1) - arc.endDegrees(0), EPSILON);
    assertEquals(-arc.startDegrees(0), arc.endDegrees(2), EPSILON);
    assertEquals(0, (arc.startDegrees(1) + arc.endDegrees(1)) / 2, EPSILON);
  }

  // AC-75, PARITY M14: sections of 44.2, 20.6, 16.6 and 11.2 degrees for 2, 4, 5 and 7, as
  // captured.
  @Test
  void measuredCounts() {
    assertEquals(44.2, ArcGeometry.of(2, 1.0).sectionDegrees(), 0.1);
    assertEquals(20.6, ArcGeometry.of(4, 1.0).sectionDegrees(), 0.1);
    assertEquals(16.6, ArcGeometry.of(5, 1.0).sectionDegrees(), 0.1);
    assertEquals(11.2, ArcGeometry.of(7, 1.0).sectionDegrees(), 0.1);
  }

  // AC-75: every count shares 91.6 degrees, with 3.1 degree gaps up to 4 and 2.2 from 5.
  @Test
  void everyCountSharesTheSpan() {
    for (int count = 1; count <= 10; count++) {
      ArcGeometry arc = ArcGeometry.of(count, 1.0);
      assertEquals(count, arc.sections());
      assertEquals(91.6, arc.spanDegrees(), EPSILON, "count " + count);
      assertEquals(-45.8, arc.startDegrees(0), EPSILON, "count " + count);
      assertEquals(45.8, arc.endDegrees(count - 1), EPSILON, "count " + count);
      if (count > 1) {
        double gap = count <= 4 ? 3.1 : 2.2;
        assertEquals(gap, arc.startDegrees(1) - arc.endDegrees(0), EPSILON, "count " + count);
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

  // REQ-HUD-02: the track runs along the outer 40% of the band; the window grows it inward to 1.2
  // times, 69.5 to 82.8 px at 1440p in PARITY V1.
  @Test
  void trackAndWindowThickness() {
    ArcGeometry arc = ArcGeometry.of(3, 1.0);
    assertEquals(0.4 * ArcGeometry.BAND, arc.trackThickness(), EPSILON);
    assertEquals(arc.outerRadius(), arc.windowRadius(true, 0), EPSILON);
    assertEquals(arc.outerRadius() - arc.thickness(1), arc.windowRadius(false, 0), EPSILON);
    assertEquals(arc.outerRadius(), arc.windowRadius(true, 1), EPSILON);
    assertEquals(69.5, arc.windowRadius(false, 1) * S_1440, 0.5);
    double windowBand = arc.windowRadius(true, 1) - arc.windowRadius(false, 1);
    assertEquals(1.2 * ArcGeometry.BAND, windowBand, EPSILON);
  }

  // AC-136: the lowest point is the outer edge straight down, or at the nearest section end.
  @Test
  void lowestPoint() {
    ArcGeometry three = ArcGeometry.of(3, 1.0);
    double outer = three.outerRadius();
    assertEquals(three.centerBelow() + outer, three.lowestPoint(), EPSILON);
    ArcGeometry two = ArcGeometry.of(2, 1.0);
    double end = Math.cos(Math.toRadians(1.55));
    assertEquals(two.centerBelow() + outer * end, two.lowestPoint(), EPSILON);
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
