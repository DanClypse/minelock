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
 * <p>The band's outer edge stays in place in every state: when the fill grows or shrinks
 * (spending), under the empty track, and in the dash jump window, which thickens the band inward.
 *
 * @param sections Sections, one per point of maximum stamina, 1 to 10.
 * @param sectionDegrees Angle of each section, in degrees.
 * @param gapDegrees Angle of each gap between sections, in degrees.
 * @param scale The client key {@code hud.arcScale}, 0.5 to 2.0 (AC-77).
 */
public record ArcGeometry(int sections, double sectionDegrees, double gapDegrees, double scale) {
  /** Arc center below the crosshair center at scale 1, in S (AC-73; PARITY, 1 px at 1440p). */
  public static final double CENTER_BELOW = 0.0007;

  /** Radius to the middle of the band at scale 1, in S (AC-73; PARITY, 77.2 px at 1440p). */
  public static final double MIDDLE_RADIUS = 0.0536;

  /** Band thickness at scale 1, in S (AC-73; PARITY, 11.1 px at 1440p). */
  public static final double BAND = 0.0077;

  /** Angle the sections and gaps share, in degrees, for every count (AC-74, AC-75). */
  public static final double SPAN_DEGREES = 91.6;

  /** Gap between sections, in degrees, for up to 4 sections (AC-74, AC-75). */
  public static final double GAP_DEGREES = 3.1;

  /** Gap between sections, in degrees, for 5 sections or more (AC-75). */
  public static final double NARROW_GAP_DEGREES = 2.2;

  /** Share of the band, along its outer edge, that the empty track covers (PARITY, colors). */
  public static final double TRACK_SHARE = 0.4;

  /** Thickness of the band in the dash jump window, against its normal thickness. */
  public static final double WINDOW_THICKNESS = 1.2;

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
   * Gives the arc for a maximum stamina and a scale: the sections share 91.6 degrees with 3.1
   * degree gaps, or 2.2 degree gaps from 5 sections up (AC-74, AC-75).
   *
   * @param maxPoints Maximum stamina, 1 to 10.
   * @param scale The client key {@code hud.arcScale}, 0.5 to 2.0.
   * @return The arc.
   * @throws IllegalArgumentException When a value is outside its range.
   */
  public static ArcGeometry of(int maxPoints, double scale) {
    double gapDegrees = maxPoints <= 4 ? GAP_DEGREES : NARROW_GAP_DEGREES;
    double sectionDegrees = (SPAN_DEGREES - (maxPoints - 1) * gapDegrees) / maxPoints;
    return new ArcGeometry(maxPoints, sectionDegrees, gapDegrees, scale);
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
   * Gives the outer or inner radius in the dash jump window, which thickens the band inward.
   *
   * @param outer True for the outer radius, false for the inner.
   * @param windowBlend {@link ArcAnimation#windowBlend}: 1 in the window, 0 outside it.
   * @return Fraction of S, scaled.
   */
  public double windowRadius(boolean outer, double windowBlend) {
    return outer
        ? outerRadius()
        : outerRadius() - thickness(1 + (WINDOW_THICKNESS - 1) * windowBlend);
  }

  /**
   * Gives the lowest point the arc reaches in any state, below the crosshair center: the outer edge
   * where a section crosses straight down, or else at the section end nearest to it (AC-136).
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
