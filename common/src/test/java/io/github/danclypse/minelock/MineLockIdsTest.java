package io.github.danclypse.minelock;

import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class MineLockIdsTest {
  // Fabric Loader rejects mod ids outside this pattern.
  @Test
  void modIdIsValidForFabric() {
    assertTrue(MineLockIds.MOD_ID.matches("[a-z][a-z0-9_-]{1,63}"));
  }
}
