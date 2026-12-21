package io.github.danclypse.minelock.hud;

/**
 * Colors of the stamina arc as ARGB integers (0xAARRGGBB), sampled from Deadlock captures
 * (docs/PARITY.md, Colors; REQ-HUD-02, AC-86).
 */
public final class ArcColors {
  /** A full section: light grey {@code #B0ACAB}, opaque. */
  public static final int FULL = 0xFFB0ACAB;

  /** The filled part of the section recharging: yellow {@code #B3A21E}, opaque. */
  public static final int RECHARGING = 0xFFB3A21E;

  /** The whole arc in the dash jump window: cyan {@code #44ADAC}, opaque. */
  public static final int DASH_JUMP_WINDOW = 0xFF44ADAC;

  /** The empty track: black at 30% opacity. */
  public static final int TRACK = 0x4D000000;

  /** The failed action flash over the empty part: red {@code #A52F22}, opaque. */
  public static final int FAILED = 0xFFA52F22;

  private ArcColors() {}

  /**
   * Blends two colors channel by channel, alpha included.
   *
   * @param from The color at {@code t} 0.
   * @param to The color at {@code t} 1.
   * @param t Blend amount, clamped to 0 to 1.
   * @return The blended ARGB color.
   */
  public static int lerp(int from, int to, double t) {
    double amount = Math.max(0, Math.min(1, t));
    int result = 0;
    for (int shift = 0; shift < 32; shift += 8) {
      int a = (from >>> shift) & 0xFF;
      int b = (to >>> shift) & 0xFF;
      result |= ((int) Math.round(a + (b - a) * amount) & 0xFF) << shift;
    }
    return result;
  }

  /**
   * Scales a color's opacity.
   *
   * @param color The ARGB color.
   * @param opacity Factor for its alpha, clamped to 0 to 1.
   * @return The color with its alpha multiplied.
   */
  public static int withOpacity(int color, double opacity) {
    double amount = Math.max(0, Math.min(1, opacity));
    int alpha = (int) Math.round(((color >>> 24) & 0xFF) * amount);
    return (alpha << 24) | (color & 0x00FFFFFF);
  }
}
