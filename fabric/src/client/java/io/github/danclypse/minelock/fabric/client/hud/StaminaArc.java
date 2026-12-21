package io.github.danclypse.minelock.fabric.client.hud;

import io.github.danclypse.minelock.hud.ArcAnimation;
import io.github.danclypse.minelock.hud.ArcGeometry;
import io.github.danclypse.minelock.hud.ArcSnapshot;
import java.util.function.LongSupplier;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import net.minecraft.util.Util;

/**
 * The stamina arc of one connection: the snapshot the movement tick writes, the animation timed
 * from it, and the element that draws it under the crosshair (REQ-HUD-01, REQ-HUD-02).
 *
 * <p>Client main thread only. {@link #extract} and {@link #attackIndicatorY} run in every frame
 * while mechanics are on and allocate nothing; the geometry is rebuilt only when the maximum
 * stamina or the scale changes, and the attack indicator's place only when the GUI size does.
 */
public final class StaminaArc {
  /** Vanilla's attack indicator width, in GUI pixels ({@code Gui.extractCrosshair}). */
  private static final int INDICATOR_WIDTH = 16;

  /** Height of vanilla's attack indicator bar, in GUI pixels. */
  private static final int BAR_HEIGHT = 4;

  /** Height of vanilla's full attack indicator sprite, in GUI pixels. */
  private static final int SPRITE_HEIGHT = 16;

  private final ArcSnapshot snapshot;
  private final ArcAnimation animation = new ArcAnimation();
  private final StaminaArcElement element = new StaminaArcElement();
  private ArcGeometry geometry;
  private double scale;
  private boolean fadeWhenFull;
  private long seenSpends;
  private LongSupplier clock = Util::getMillis;
  private long frames;

  private int indicatorWidth = -1;
  private int indicatorHeight = -1;
  private int indicatorScreenHeight = -1;
  private int indicatorGuiScale = -1;
  private ArcGeometry indicatorGeometry;
  private int barY;
  private int spriteY;

  /**
   * Creates the arc of a player at full stamina.
   *
   * @param maxPoints Maximum stamina, 1 to 10 (server key {@code stamina.max}).
   * @param scale The client key {@code hud.arcScale}, 0.5 to 2.0 (AC-77).
   * @param fadeWhenFull The client key {@code hud.fadeWhenFull} (AC-82).
   */
  public StaminaArc(int maxPoints, double scale, boolean fadeWhenFull) {
    this.snapshot = new ArcSnapshot(maxPoints);
    this.scale = scale;
    this.fadeWhenFull = fadeWhenFull;
    this.geometry = ArcGeometry.of(maxPoints, scale);
    this.indicatorGeometry = geometry;
  }

  /**
   * Takes the session's settings: full stamina at the server's maximum (AC-07), and the client's
   * scale and fade keys after the server's locks.
   *
   * @param maxPoints Maximum stamina, 1 to 10.
   * @param scale The client key {@code hud.arcScale}, 0.5 to 2.0.
   * @param fadeWhenFull The client key {@code hud.fadeWhenFull}.
   */
  public void configure(int maxPoints, double scale, boolean fadeWhenFull) {
    snapshot.reset(maxPoints);
    this.scale = scale;
    this.fadeWhenFull = fadeWhenFull;
  }

  /**
   * Gives the snapshot that the movement tick writes and each frame reads.
   *
   * @return The snapshot, the same object for the arc's life.
   */
  public ArcSnapshot snapshot() {
    return snapshot;
  }

  /**
   * Replaces the clock the animation reads, so a test can draw a state at an exact time.
   *
   * @param clock Milliseconds; {@code Util.getMillis} unless a test sets another.
   */
  public void useClock(LongSupplier clock) {
    this.clock = clock;
  }

  /**
   * Gives how many frames added the arc.
   *
   * @return The count since the arc was made.
   */
  public long framesDrawn() {
    return frames;
  }

  /**
   * Adds the arc to this frame, centered under the crosshair (H-31, AC-76), unless {@code
   * hud.fadeWhenFull} has faded it out.
   *
   * @param graphics The frame's GUI extractor.
   * @param renderState The extractor's render state (H-32).
   * @param screenHeight The window height, in screen pixels.
   * @param guiScale The GUI scale: screen pixels per GUI pixel.
   */
  public void extract(
      GuiGraphicsExtractor graphics, GuiRenderState renderState, int screenHeight, int guiScale) {
    long now = clock.getAsLong();
    ArcGeometry arc = geometry();
    if (snapshot.spends() != seenSpends) {
      seenSpends = snapshot.spends();
      animation.spend(now);
    }
    animation.window(snapshot.dashJumpWindow(), now);
    animation.full(snapshot.stamina() >= snapshot.maxPoints(), now);
    double opacity = animation.opacity(fadeWhenFull, now);
    if (opacity <= 0) {
      return;
    }
    element.place(
        arc, graphics.guiWidth(), graphics.guiHeight(), graphics.pose(), screenHeight, guiScale);
    element.frame(
        snapshot.stamina(), animation.fillFactor(now), animation.windowBlend(now), opacity);
    renderState.addGuiElement(element);
    frames++;
  }

  /**
   * Gives where vanilla's attack indicator goes (H-40): its own row while it would not touch the
   * arc in any state, else the first GUI pixel row at least 1 GUI pixel below the arc's lowest
   * point (AC-136).
   *
   * @param vanillaY The row {@code Gui.extractCrosshair} computed, in GUI pixels.
   * @param fullSprite True for the 16 pixel full indicator sprite, false for the 4 pixel bar.
   * @param guiWidth The GUI width, in GUI pixels.
   * @param guiHeight The GUI height, in GUI pixels.
   * @param screenHeight The window height, in screen pixels.
   * @param guiScale The GUI scale.
   * @return The indicator's top row, in GUI pixels.
   */
  public int attackIndicatorY(
      int vanillaY,
      boolean fullSprite,
      int guiWidth,
      int guiHeight,
      int screenHeight,
      int guiScale) {
    ArcGeometry arc = geometry();
    if (arc != indicatorGeometry
        || guiWidth != indicatorWidth
        || guiHeight != indicatorHeight
        || screenHeight != indicatorScreenHeight
        || guiScale != indicatorGuiScale) {
      indicatorGeometry = arc;
      indicatorWidth = guiWidth;
      indicatorHeight = guiHeight;
      indicatorScreenHeight = screenHeight;
      indicatorGuiScale = guiScale;
      double pixelsPerS = (double) screenHeight / guiScale;
      double crossX = StaminaArcElement.crosshairCenter(guiWidth);
      double crossY = StaminaArcElement.crosshairCenter(guiHeight);
      int below = (int) Math.ceil(crossY + arc.lowestPoint() * pixelsPerS + 1);
      double left = (guiWidth / 2 - INDICATOR_WIDTH / 2 - crossX) / pixelsPerS;
      double right = left + INDICATOR_WIDTH / pixelsPerS;
      double top = (vanillaY - crossY) / pixelsPerS;
      barY = arc.touches(left, top, right, top + BAR_HEIGHT / pixelsPerS) ? below : vanillaY;
      spriteY = arc.touches(left, top, right, top + SPRITE_HEIGHT / pixelsPerS) ? below : vanillaY;
    }
    return fullSprite ? spriteY : barY;
  }

  // The geometry for the snapshot's maximum stamina, rebuilt only when it or the scale changes
  // (AC-81: the sections redraw at the new count at once).
  private ArcGeometry geometry() {
    if (geometry.sections() != snapshot.maxPoints() || geometry.scale() != scale) {
      geometry = ArcGeometry.of(snapshot.maxPoints(), scale);
    }
    return geometry;
  }
}
