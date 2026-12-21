package io.github.danclypse.minelock.core;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.management.ManagementFactory;
import org.junit.jupiter.api.Test;

class AllocationTest {
  // RISK-20: the stamina tick and spend allocate nothing.
  @Test
  void staminaTickAllocatesNothing() {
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
    for (int i = 0; i < ticks; i++) {
      core.tickStamina(state);
      if (i % 30 == 0) {
        core.spend(state, Action.DASH, false);
      }
    }
  }
}
