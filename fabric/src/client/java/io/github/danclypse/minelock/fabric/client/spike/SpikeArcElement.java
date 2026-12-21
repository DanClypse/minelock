package io.github.danclypse.minelock.fabric.client.spike;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.lang.management.ManagementFactory;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import org.joml.Matrix3x2f;
import org.joml.Matrix3x2fc;
import org.jspecify.annotations.Nullable;

/**
 * The stamina arc as one reused GUI element: quads with float coordinates on {@link
 * RenderPipelines#GUI}. Geometry from AC-73 and AC-74; throwaway.
 */
public final class SpikeArcElement implements GuiElementRenderState {
  /** The one instance, added every frame. */
  public static final SpikeArcElement INSTANCE = new SpikeArcElement();

  /** Stamina to draw, in points of 3. */
  public static volatile double stamina = 1.6;

  /** Quads per section. */
  public static volatile int quadsPerSection = 24;

  /** Width of the alpha fade on each edge, in GUI pixels; 0 for hard edges. */
  public static volatile float feather;

  /** Frames measured, time spent and bytes allocated in buildVertices and in extract. */
  public static long frames;

  /** Nanoseconds in buildVertices since the last reset. */
  public static long buildNanos;

  /** Nanoseconds in extract since the last reset. */
  public static long extractNanos;

  /** Bytes allocated in buildVertices and extract since the last reset. */
  public static long allocatedBytes;

  private static final com.sun.management.ThreadMXBean THREADS =
      (com.sun.management.ThreadMXBean) ManagementFactory.getThreadMXBean();
  private static final float RADIUS_S = 0.0469f;
  private static final float BAND_S = 0.0073f;
  private static final float OFFSET_S = 0.0083f;
  private static final float SECTION = 33.25f;
  private static final float GAP = 3f;
  private static final int FULL = 0xFFB0ACAB;
  private static final int FILL = 0xFFB3A21E;
  private static final int TRACK = 0x4D000000;

  private final Matrix3x2f pose = new Matrix3x2f();
  private float radius;
  private float band;
  private float centerX;
  private float centerY;
  private int lastWidth = -1;
  private int lastHeight = -1;
  private int lastScreenHeight = -1;
  private @Nullable ScreenRectangle bounds;

  private SpikeArcElement() {}

  /**
   * Places the arc under the crosshair for this frame.
   *
   * @param guiWidth The GUI width in GUI pixels.
   * @param guiHeight The GUI height in GUI pixels.
   * @param currentPose The extractor's pose.
   * @param screenHeight The window height in screen pixels.
   * @param guiScale The GUI scale.
   */
  public void place(
      int guiWidth, int guiHeight, Matrix3x2fc currentPose, int screenHeight, int guiScale) {
    long start = System.nanoTime();
    long bytes = THREADS.getCurrentThreadAllocatedBytes();
    pose.set(currentPose);
    if (guiWidth != lastWidth || guiHeight != lastHeight || screenHeight != lastScreenHeight) {
      // Sizes are fractions of the screen height, turned into GUI pixels.
      float s = (float) screenHeight / guiScale;
      radius = RADIUS_S * s;
      band = BAND_S * s;
      // Vanilla draws the 15 pixel crosshair at half of w less 15, so its center sits 7.5 further.
      float crossX = (guiWidth - 15) / 2 + 7.5f;
      float crossY = (guiHeight - 15) / 2 + 7.5f;
      centerX = crossX;
      centerY = crossY + OFFSET_S * s;
      int outer = (int) Math.ceil(radius + band);
      bounds =
          new ScreenRectangle(
                  (int) Math.floor(centerX - outer),
                  (int) Math.floor(centerY - outer),
                  2 * outer + 1,
                  2 * outer + 1)
              .transformMaxBounds(pose);
      lastWidth = guiWidth;
      lastHeight = guiHeight;
      lastScreenHeight = screenHeight;
    }
    extractNanos += System.nanoTime() - start;
    allocatedBytes += THREADS.getCurrentThreadAllocatedBytes() - bytes;
  }

  @Override
  public void buildVertices(VertexConsumer consumer) {
    long start = System.nanoTime();
    long bytes = THREADS.getCurrentThreadAllocatedBytes();
    float outer = radius + band / 2;
    float inner = radius - band / 2;
    float trackInner = outer - 0.4f * band;
    float left = -(3 * SECTION + 2 * GAP) / 2;
    for (int i = 0; i < 3; i++) {
      float a0 = left + i * (SECTION + GAP);
      float a1 = a0 + SECTION;
      double filled = Math.min(1.0, Math.max(0.0, stamina - i));
      // Empty track under every section, then the full or filling part on top.
      band(consumer, a0, a1, trackInner, outer, TRACK);
      if (filled >= 1.0) {
        band(consumer, a0, a1, inner, outer, FULL);
      } else if (filled > 0) {
        band(consumer, a0, a0 + (float) (SECTION * filled), inner, outer, FILL);
      }
    }
    frames++;
    buildNanos += System.nanoTime() - start;
    allocatedBytes += THREADS.getCurrentThreadAllocatedBytes() - bytes;
  }

  private void band(VertexConsumer consumer, float a0, float a1, float r0, float r1, int color) {
    int quads = Math.max(1, Math.round(quadsPerSection * (a1 - a0) / SECTION));
    float step = (a1 - a0) / quads;
    for (int q = 0; q < quads; q++) {
      double t0 = Math.toRadians(a0 + q * step);
      double t1 = Math.toRadians(a0 + (q + 1) * step);
      float s0 = (float) Math.sin(t0);
      float c0 = (float) Math.cos(t0);
      float s1 = (float) Math.sin(t1);
      float c1 = (float) Math.cos(t1);
      // Same winding as vanilla's rectangles: the GUI pipeline culls back faces.
      vertex(consumer, centerX + r0 * s0, centerY + r0 * c0, color);
      vertex(consumer, centerX + r1 * s0, centerY + r1 * c0, color);
      vertex(consumer, centerX + r1 * s1, centerY + r1 * c1, color);
      vertex(consumer, centerX + r0 * s1, centerY + r0 * c1, color);
      if (feather > 0) {
        // Fade the alpha to 0 across one screen pixel outside each curved edge.
        int clear = color & 0x00FFFFFF;
        float o = r1 + feather;
        float i = r0 - feather;
        vertex(consumer, centerX + r1 * s0, centerY + r1 * c0, color);
        vertex(consumer, centerX + o * s0, centerY + o * c0, clear);
        vertex(consumer, centerX + o * s1, centerY + o * c1, clear);
        vertex(consumer, centerX + r1 * s1, centerY + r1 * c1, color);
        vertex(consumer, centerX + i * s0, centerY + i * c0, clear);
        vertex(consumer, centerX + r0 * s0, centerY + r0 * c0, color);
        vertex(consumer, centerX + r0 * s1, centerY + r0 * c1, color);
        vertex(consumer, centerX + i * s1, centerY + i * c1, clear);
      }
    }
  }

  // The pose applied by hand: addVertexWith2DPose allocates a Vector2f per vertex.
  private void vertex(VertexConsumer consumer, float x, float y, int color) {
    float px = pose.m00() * x + pose.m10() * y + pose.m20();
    float py = pose.m01() * x + pose.m11() * y + pose.m21();
    consumer.addVertex(px, py, 0f).setColor(color);
  }

  @Override
  public RenderPipeline pipeline() {
    return RenderPipelines.GUI;
  }

  @Override
  public TextureSetup textureSetup() {
    return TextureSetup.noTexture();
  }

  @Override
  public @Nullable ScreenRectangle scissorArea() {
    return null;
  }

  @Override
  public @Nullable ScreenRectangle bounds() {
    return bounds;
  }

  /** Clears the measurements. */
  public static void resetStats() {
    frames = 0;
    buildNanos = 0;
    extractNanos = 0;
    allocatedBytes = 0;
  }
}
