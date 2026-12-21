package io.github.danclypse.minelock.fabric.client.hud;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.danclypse.minelock.hud.ArcColors;
import io.github.danclypse.minelock.hud.ArcGeometry;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import org.joml.Matrix3x2f;
import org.joml.Matrix3x2fc;
import org.jspecify.annotations.Nullable;

/**
 * The stamina arc as one reused GUI element: quads with float coordinates on {@link
 * RenderPipelines#GUI}, so the arc lands on the screen's real pixels instead of the GUI pixel grid
 * (AC-73, D-12).
 *
 * <p>Each curved edge and each section end fades to transparent across one screen pixel, which
 * smooths the steps the GUI pipeline's lack of antialiasing leaves. The element applies the
 * extractor's pose to each vertex itself, so a frame allocates nothing; its sizes and bounds change
 * only with the window, the GUI scale or the arc's geometry. Client main thread for {@link #place}
 * and {@link #frame}, render thread for {@link #buildVertices}, which runs after both in the same
 * frame.
 */
public final class StaminaArcElement implements GuiElementRenderState {
  /** Quads per degree of a band: 24 for a section of 33.25 degrees, smooth at 3440x1440. */
  private static final double QUADS_PER_DEGREE = 0.75;

  /** Vanilla's crosshair sprite size, in GUI pixels ({@code Gui.extractCrosshair}). */
  private static final int CROSSHAIR = 15;

  private final Matrix3x2f pose = new Matrix3x2f();
  private @Nullable ArcGeometry geometry;
  private int lastWidth = -1;
  private int lastHeight = -1;
  private int lastScreenHeight = -1;
  private int lastGuiScale = -1;
  private float pixelsPerS;
  private float feather;
  private float centerX;
  private float centerY;
  private @Nullable ScreenRectangle bounds;

  private double stamina;
  private double fillFactor;
  private double windowBlend;
  private double opacity;

  /** Creates an element with nothing placed yet; {@link #bounds()} is null until placed. */
  public StaminaArcElement() {}

  /**
   * Places the arc under the crosshair for this frame: recomputes sizes and bounds only when the
   * GUI size, the window height, the GUI scale or the geometry changed.
   *
   * @param arc The arc's geometry.
   * @param guiWidth The GUI width, in GUI pixels.
   * @param guiHeight The GUI height, in GUI pixels.
   * @param currentPose The extractor's pose.
   * @param screenHeight The window height, in screen pixels.
   * @param guiScale The GUI scale: screen pixels per GUI pixel.
   */
  public void place(
      ArcGeometry arc,
      int guiWidth,
      int guiHeight,
      Matrix3x2fc currentPose,
      int screenHeight,
      int guiScale) {
    pose.set(currentPose);
    if (arc == geometry
        && guiWidth == lastWidth
        && guiHeight == lastHeight
        && screenHeight == lastScreenHeight
        && guiScale == lastGuiScale) {
      return;
    }
    geometry = arc;
    lastWidth = guiWidth;
    lastHeight = guiHeight;
    lastScreenHeight = screenHeight;
    lastGuiScale = guiScale;
    // Sizes are fractions of the screen height, turned into GUI pixels (AC-73).
    pixelsPerS = (float) screenHeight / guiScale;
    feather = 1f / guiScale;
    centerX = crosshairCenter(guiWidth);
    centerY = crosshairCenter(guiHeight) + (float) (arc.centerBelow() * pixelsPerS);
    int reach = (int) Math.ceil(arc.windowRadius(true, 1) * pixelsPerS + feather) + 1;
    bounds =
        new ScreenRectangle(
                (int) Math.floor(centerX - reach),
                (int) Math.floor(centerY - reach),
                2 * reach + 1,
                2 * reach + 1)
            .transformMaxBounds(pose);
  }

  /**
   * Sets what this frame draws.
   *
   * @param stamina Stamina, in points.
   * @param fillFactor {@link io.github.danclypse.minelock.hud.ArcAnimation#fillFactor}.
   * @param windowBlend {@link io.github.danclypse.minelock.hud.ArcAnimation#windowBlend}.
   * @param opacity {@link io.github.danclypse.minelock.hud.ArcAnimation#opacity}, 0 to 1.
   */
  public void frame(double stamina, double fillFactor, double windowBlend, double opacity) {
    this.stamina = stamina;
    this.fillFactor = fillFactor;
    this.windowBlend = windowBlend;
    this.opacity = opacity;
  }

  /**
   * Gives the center of vanilla's crosshair along one axis, as {@code Gui.extractCrosshair} places
   * the 15 pixel sprite at half of the size less 15.
   *
   * @param guiSize The GUI width or height, in GUI pixels.
   * @return The center, in GUI pixels.
   */
  public static float crosshairCenter(int guiSize) {
    return (guiSize - CROSSHAIR) / 2 + CROSSHAIR / 2f;
  }

  /**
   * Builds the arc's quads: the empty track under every section, the full sections and the
   * recharging fill on top, then the dash jump window's cyan over the whole arc (REQ-HUD-02).
   *
   * @param consumer The vertex consumer of the GUI mesh.
   */
  @Override
  public void buildVertices(VertexConsumer consumer) {
    ArcGeometry arc = geometry;
    if (arc == null) {
      return;
    }
    float outer = (float) (arc.outerRadius() * pixelsPerS);
    float track = (float) (arc.trackThickness() * pixelsPerS);
    float fill = (float) (arc.thickness(fillFactor) * pixelsPerS);
    float windowInner = (float) (arc.windowRadius(false, windowBlend) * pixelsPerS);
    float windowOuter = (float) (arc.windowRadius(true, windowBlend) * pixelsPerS);
    int trackColor = ArcColors.withOpacity(ArcColors.TRACK, opacity);
    int fullColor = ArcColors.withOpacity(ArcColors.FULL, opacity);
    int rechargeColor = ArcColors.withOpacity(ArcColors.RECHARGING, opacity);
    int windowColor = ArcColors.withOpacity(ArcColors.DASH_JUMP_WINDOW, opacity * windowBlend);
    for (int section = 0; section < arc.sections(); section++) {
      double start = arc.startDegrees(section);
      double end = arc.endDegrees(section);
      band(consumer, start, end, outer - track, outer, trackColor);
      double filled = ArcGeometry.sectionFill(section, stamina);
      if (fill > 0 && filled >= 1) {
        band(consumer, start, end, outer - fill, outer, fullColor);
      } else if (fill > 0 && filled > 0) {
        // The recharging section fills from its left end.
        band(consumer, start, start + (end - start) * filled, outer - fill, outer, rechargeColor);
      }
      if (windowBlend > 0) {
        band(consumer, start, end, windowInner, windowOuter, windowColor);
      }
    }
  }

  // One band from angle a0 to a1 (degrees from straight down) and radius r0 to r1, with a one
  // screen pixel fade outside each edge.
  private void band(VertexConsumer consumer, double a0, double a1, float r0, float r1, int color) {
    int clear = color & 0x00FFFFFF;
    int quads = Math.max(1, (int) Math.ceil((a1 - a0) * QUADS_PER_DEGREE));
    double step = (a1 - a0) / quads;
    for (int q = 0; q < quads; q++) {
      double t0 = a0 + q * step;
      double t1 = t0 + step;
      quad(consumer, t0, t1, r0, r1, color, color, color, color);
      quad(consumer, t0, t1, r1, r1 + feather, color, clear, clear, color);
      quad(consumer, t0, t1, r0 - feather, r0, clear, color, color, clear);
    }
    // The radial ends fade across one screen pixel measured at the band's middle.
    double ends = Math.toDegrees(feather / ((r0 + r1) / 2));
    quad(consumer, a0 - ends, a0, r0, r1, clear, clear, color, color);
    quad(consumer, a1, a1 + ends, r0, r1, color, color, clear, clear);
  }

  // A quad in vanilla's winding (inner start, outer start, outer end, inner end): the GUI pipeline
  // culls back faces.
  private void quad(
      VertexConsumer consumer,
      double t0,
      double t1,
      float inner,
      float outer,
      int innerStart,
      int outerStart,
      int outerEnd,
      int innerEnd) {
    float s0 = (float) Math.sin(Math.toRadians(t0));
    float c0 = (float) Math.cos(Math.toRadians(t0));
    float s1 = (float) Math.sin(Math.toRadians(t1));
    float c1 = (float) Math.cos(Math.toRadians(t1));
    vertex(consumer, centerX + inner * s0, centerY + inner * c0, innerStart);
    vertex(consumer, centerX + outer * s0, centerY + outer * c0, outerStart);
    vertex(consumer, centerX + outer * s1, centerY + outer * c1, outerEnd);
    vertex(consumer, centerX + inner * s1, centerY + inner * c1, innerEnd);
  }

  // The pose applied by hand: VertexConsumer.addVertexWith2DPose allocates a Vector2f per vertex.
  private void vertex(VertexConsumer consumer, float x, float y, int color) {
    float px = pose.m00() * x + pose.m10() * y + pose.m20();
    float py = pose.m01() * x + pose.m11() * y + pose.m21();
    consumer.addVertex(px, py, 0f).setColor(color);
  }

  /**
   * Gives the GUI pipeline, which takes position and color quads.
   *
   * @return {@link RenderPipelines#GUI}.
   */
  @Override
  public RenderPipeline pipeline() {
    return RenderPipelines.GUI;
  }

  /**
   * Gives the texture setup: the arc has none.
   *
   * @return {@link TextureSetup#noTexture()}.
   */
  @Override
  public TextureSetup textureSetup() {
    return TextureSetup.noTexture();
  }

  /**
   * Gives the scissor area: the arc is never clipped.
   *
   * @return Null.
   */
  @Override
  public @Nullable ScreenRectangle scissorArea() {
    return null;
  }

  /**
   * Gives the screen area the arc may cover, in any state.
   *
   * @return The bounds, or null before the first {@link #place}, which makes the GUI skip it.
   */
  @Override
  public @Nullable ScreenRectangle bounds() {
    return bounds;
  }
}
