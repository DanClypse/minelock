package io.github.danclypse.minelock.hud;

/**
 * The shape of the stamina arc for a count of sections and a scale (REQ-HUD-01).
 *
 * <p>Sizes are fractions of the screen height (S), measured from the crosshair center, positive
 * downward; the renderer turns them into pixels. Angles are degrees from straight down, negative to
 * the left and positive to the right; a point at angle {@code a} and radius {@code r} lies at
 * {@code (r * sin(a), centerBelow + r * cos(a))} from the crosshair center, with y pointing down.
 * Sections count from 0 on the left; section {@code i} shows stamina from {@code i} to {@code i +
 * 1}.
 *
 * <p>The band's outer edge stays in place when the fill grows or shrinks (spending) and under the
 * empty track; the dash jump window thickens the band evenly around its middle radius.
 *
 * @param sections Sections, one per point of maximum stamina, 1 to 10.
 * @param sectionDegrees Angle of each section, in degrees.
 * @param gapDegrees Angle of each gap between sections, in degrees.
 * @param scale The client key {@code hud.arcScale}, 0.5 to 2.0 (AC-77).
 */
public record ArcGeometry(int sections, double sectionDegrees, double gapDegrees, double scale) {
  /** Arc center below the crosshair center at scale 1, in S (AC-73; PARITY, 12 px at 1440p). */
  public static final double CENTER_BELOW = 0.0083;

  /** Radius to the middle of the band at scale 1, in S (AC-73; PARITY, 67.5 px at 1440p). */
  public static final double MIDDLE_RADIUS = 0.0469;

  /** Band thickness at scale 1, in S (AC-73; PARITY, 10.5 px at 1440p). */
  public static final double BAND = 0.0073;

  /** Angle the sections and gaps share, in degrees, for counts other than 2 and 3 (AC-75). */
  public static final double SPAN_DEGREES = 106.0;

  /** Gap between sections, in degrees, for every count but 2 (AC-74, AC-75). */
  public static final double GAP_DEGREES = 3.0;

  /** Share of the band, along its outer edge, that the empty track covers (PARITY, colors). */
  public static final double TRACK_SHARE = 0.4;

  /** Thickness of the band in the dash jump window, against its normal thickness. */
  public static final double WINDOW_THICKNESS = 1.25;

  /**
   * Checks the values.
   *
   * @throws IllegalArgumentException When a value is outside its range, or the sections and gaps
   *     add up past a half turn.
   */
  public ArcGeometry {
    if (sections < 1 || sections > 10) {
      throw new IllegalArgumentException("sections must be 1 to 10: " + sections);
    }
    if (!(sectionDegrees > 0) || !(gapDegrees >= 0)) {
      throw new IllegalArgumentException("angles must be positive");
    }
    if (sections * sectionDegrees + (sections - 1) * gapDegrees > 180) {
      throw new IllegalArgumentException("the arc must stay in the lower half");
    }
    if (!(scale >= 0.5 && scale <= 2.0)) {
      throw new IllegalArgumentException("scale must be 0.5 to 2.0: " + scale);
    }
  }

  /**
   * Gives the arc for a maximum stamina and a scale: 3 sections of 33.25 degrees with 3 degree gaps
   * (AC-74), 2 of 39 degrees with a 10 degree gap, and any other count sharing 106 degrees with 3
   * degree gaps (AC-75).
   *
   * @param maxPoints Maximum stamina, 1 to 10.
   * @param scale The client key {@code hud.arcScale}, 0.5 to 2.0.
   * @return The arc.
   * @throws IllegalArgumentException When a value is outside its range.
   */
  public static ArcGeometry of(int maxPoints, double scale) {
    return switch (maxPoints) {
      case 2 -> new ArcGeometry(2, 39.0, 10.0, scale);
      case 3 -> new ArcGeometry(3, 33.25, GAP_DEGREES, scale);
      default ->
          new ArcGeometry(
              maxPoints,
              (SPAN_DEGREES - (maxPoints - 1) * GAP_DEGREES) / maxPoints,
              GAP_DEGREES,
              scale);
    };
  }

  /**
   * Gives the angle all sections and gaps cover together.
   *
   * @return Degrees, symmetric around straight down.
   */
  public double spanDegrees() {
    return sections * sectionDegrees + (sections - 1) * gapDegrees;
  }

  /**
   * Gives the left end of a section.
   *
   * @param section Section index, 0 on the left.
   * @return Degrees from straight down, negative to the left.
   */
  public double startDegrees(int section) {
    return -spanDegrees() / 2 + section * (sectionDegrees + gapDegrees);
  }

  /**
   * Gives the right end of a section.
   *
   * @param section Section index, 0 on the left.
   * @return Degrees from straight down.
   */
  public double endDegrees(int section) {
    return startDegrees(section) + sectionDegrees;
  }

  /**
   * Gives the arc center's distance below the crosshair center.
   *
   * @return Fraction of S, scaled.
   */
  public double centerBelow() {
    return CENTER_BELOW * scale;
  }

  /**
   * Gives the radius of the band's outer edge, which stays put while the fill changes.
   *
   * @return Fraction of S, scaled.
   */
  public double outerRadius() {
    return (MIDDLE_RADIUS + BAND / 2) * scale;
  }

  /**
   * Gives the band's thickness at a fill factor: 0 when collapsed, 1 normally, up to 1.2 while
   * spending overshoots ({@link ArcAnimation#fillFactor}).
   *
   * @param fillFactor The fill factor.
   * @return Fraction of S, scaled; the band runs inward from {@link #outerRadius()}.
   */
  public double thickness(double fillFactor) {
    return BAND * scale * fillFactor;
  }

  /**
   * Gives the empty track's thickness, along the outer edge of the band.
   *
   * @return Fraction of S, scaled.
   */
  public double trackThickness() {
    return BAND * TRACK_SHARE * scale;
  }

  /**
   * Gives the outer and inner radius in the dash jump window, thickened evenly around the middle.
   *
   * @param outer True for the outer radius, false for the inner.
   * @param windowBlend {@link ArcAnimation#windowBlend}: 1 in the window, 0 outside it.
   * @return Fraction of S, scaled.
   */
  public double windowRadius(boolean outer, double windowBlend) {
    double half = BAND / 2 * (1 + (WINDOW_THICKNESS - 1) * windowBlend);
    return (MIDDLE_RADIUS + (outer ? half : -half)) * scale;
  }

  /**
   * Gives the lowest point the arc reaches in any state, below the crosshair center: the outer edge
   * in the dash jump window, where a section crosses straight down, or else at the section end
   * nearest to it (AC-136).
   *
   * @return Fraction of S, scaled.
   */
  public double lowestPoint() {
    double nearest = Double.MAX_VALUE;
    for (int section = 0; section < sections; section++) {
      double start = startDegrees(section);
      double end = endDegrees(section);
      if (start <= 0 && end >= 0) {
        nearest = 0;
        break;
      }
      nearest = Math.min(nearest, Math.min(Math.abs(start), Math.abs(end)));
    }
    return centerBelow() + windowRadius(true, 1.0) * Math.cos(Math.toRadians(nearest));
  }

  /**
   * Tells whether a rectangle touches any part the arc covers in any state: the band from the
   * innermost edge of the spending overshoot or the dash jump window to the window's outer edge,
   * across each section, moved by up to the failed action shake each way (AC-136).
   *
   * <p>Coordinates are fractions of S from the crosshair center, y downward. The rectangle is
   * checked on a grid of 65 by 65 points, finer than a quarter of a GUI pixel for vanilla's attack
   * indicator; it allocates nothing.
   *
   * @param left Left edge.
   * @param top Top edge.
   * @param right Right edge, at least {@code left}.
   * @param bottom Bottom edge, at least {@code top}.
   * @return True when a point of the rectangle lies on the arc.
   */
  public boolean touches(double left, double top, double right, double bottom) {
    double inner =
        Math.min(outerRadius() - thickness(ArcAnimation.OVERSHOOT), windowRadius(false, 1));
    double outer = windowRadius(true, 1);
    int steps = 64;
    for (int i = 0; i <= steps; i++) {
      double x = left + (right - left) * i / steps;
      for (int j = 0; j <= steps; j++) {
        double y = top + (bottom - top) * j / steps - centerBelow();
        for (int side = -1; side <= 1; side++) {
          if (onBand(x + side * ArcAnimation.SHAKE_AMPLITUDE, y, inner, outer)) {
            return true;
          }
        }
      }
    }
    return false;
  }

  private boolean onBand(double x, double y, double inner, double outer) {
    double radius = Math.hypot(x, y);
    if (radius < inner || radius > outer) {
      return false;
    }
    // Degrees from straight down, negative to the left, as the sections count them.
    double angle = Math.toDegrees(Math.atan2(x, y));
    for (int section = 0; section < sections; section++) {
      if (angle >= startDegrees(section) && angle <= endDegrees(section)) {
        return true;
      }
    }
    return false;
  }

  /**
   * Gives how much of a section is filled at a stamina value.
   *
   * @param section Section index, 0 on the left.
   * @param stamina Current stamina, in points.
   * @return 0 when empty, 1 when full, the fraction in between for the section recharging, filled
   *     from its left end.
   */
  public static double sectionFill(int section, double stamina) {
    return Math.max(0, Math.min(1, stamina - section));
  }
}
