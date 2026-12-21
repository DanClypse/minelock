package io.github.danclypse.minelock.core;

import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.danclypse.minelock.platform.WorldProbe;
import java.lang.management.ManagementFactory;
import org.junit.jupiter.api.Test;

class AllocationTest {
  // RISK-20: the movement tick allocates nothing, with dashes starting and ending.
  @Test
  void movementTickAllocatesNothing() {
    com.sun.management.ThreadMXBean threads =
        (com.sun.management.ThreadMXBean) ManagementFactory.getThreadMXBean();
    MovementCore core = new MovementCore(StaminaRules.DEFAULTS);
    MovementState state = new MovementState();
    core.join(state);
    // Warm up so the JIT has compiled the path before it is measured.
    run(core, state, 200_000);
    long before = threads.getCurrentThreadAllocatedBytes();
    run(core, state, 1_000_000);
    long allocated = threads.getCurrentThreadAllocatedBytes() - before;
    // A single object would be at least 16 bytes; the margin covers the counter's own calls.
    assertTrue(allocated < 1024, "allocated " + allocated + " bytes over 1,000,000 ticks");
  }

  private static void run(MovementCore core, MovementState state, int ticks) {
    TickInput input = new TickInput();
    WorldProbe ground = () -> true;
    input.forward = 1;
    input.groundSpeed = 0.156;
    for (int i = 0; i < ticks; i++) {
      input.yawDegrees = i % 360;
      input.dashPressed = i % 30 == 0;
      core.tick(state, input, ground);
    }
  }
}
