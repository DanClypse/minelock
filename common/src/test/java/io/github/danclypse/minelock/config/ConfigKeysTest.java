package io.github.danclypse.minelock.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** Checks every key against its row in the spec's config matrix, which is the contract. */
class ConfigKeysTest {
  private record Row(String side, String defaultValue, String range, String lock) {}

  // Keys are contracts: names, sides, defaults, ranges and locks match docs/SPEC.md.
  @Test
  void keysMatchTheSpecMatrix() throws IOException {
    Map<String, Row> matrix = readMatrix();
    List<String> names = new ArrayList<>();
    ConfigKeys.SERVER_KEYS.forEach(key -> names.add(key.name()));
    ConfigKeys.CLIENT_KEYS.forEach(key -> names.add(key.name()));
    assertEquals(List.copyOf(matrix.keySet()), names);
    for (ConfigSide side : ConfigSide.values()) {
      for (ConfigKey key : ConfigKeys.of(side)) {
        check(key, matrix.get(key.name()));
      }
    }
  }

  // Each name appears once per side, so lookups and files are unambiguous.
  @Test
  void namesAreUniqueAndFound() {
    for (ConfigSide side : ConfigSide.values()) {
      for (ConfigKey key : ConfigKeys.of(side)) {
        assertEquals(key, ConfigKeys.find(side, key.name()).orElseThrow());
        assertEquals(side, key.side());
      }
    }
    assertFalse(ConfigKeys.find(ConfigSide.CLIENT, "stamina.max").isPresent());
  }

  private static void check(ConfigKey key, Row row) {
    String name = key.name();
    assertEquals(row.side(), key.side().name().toLowerCase(java.util.Locale.ROOT), name);
    assertEquals(row.lock().equals("yes"), key.lockable(), name);
    String[] range = row.range().split(" ");
    switch (key) {
      case ConfigKey.Bool bool -> {
        assertEquals("true, false", row.range(), name);
        assertEquals(Boolean.parseBoolean(row.defaultValue()), bool.defaultValue(), name);
      }
      case ConfigKey.Int number -> {
        assertEquals(Integer.parseInt(firstWord(row.defaultValue())), number.defaultValue(), name);
        assertEquals(Integer.parseInt(range[0]), number.min(), name);
        assertEquals(Integer.parseInt(range[2]), number.max(), name);
      }
      case ConfigKey.Decimal number -> {
        assertEquals(
            Double.parseDouble(firstWord(row.defaultValue())), number.defaultValue(), name);
        assertEquals(Double.parseDouble(range[0]), number.min(), name);
        assertEquals(Double.parseDouble(range[2]), number.max(), name);
      }
      case ConfigKey.Choice choice -> {
        assertEquals(row.defaultValue(), choice.defaultValue(), name);
        assertEquals(Arrays.asList(row.range().split(", ")), choice.choices(), name);
      }
      case ConfigKey.KeyList list -> {
        assertEquals("empty", row.defaultValue(), name);
        assertEquals("client keys", row.range(), name);
        assertInstanceOf(List.class, list.defaultValue());
        assertTrue(list.defaultValue().isEmpty());
      }
    }
  }

  private static String firstWord(String text) {
    return text.split(" ")[0];
  }

  // Reads the table under "#### Config matrix". A cell such as `mechanics.dash`, `.dashJump`
  // names several keys: each `.name` continues the first key's prefix; full names stand alone.
  private static Map<String, Row> readMatrix() throws IOException {
    List<String> lines = Files.readAllLines(Path.of("..", "docs", "SPEC.md"));
    int start = lines.indexOf("#### Config matrix");
    assertTrue(start >= 0, "No config matrix in docs/SPEC.md");
    Map<String, Row> rows = new LinkedHashMap<>();
    boolean inTable = false;
    for (String line : lines.subList(start + 1, lines.size())) {
      if (!line.startsWith("|")) {
        if (inTable) {
          break;
        }
        continue;
      }
      inTable = true;
      String[] cells = line.split("\\|");
      String keys = cells[1].trim();
      if (!keys.startsWith("`")) {
        continue;
      }
      Row row = new Row(cells[2].trim(), cells[3].trim(), cells[4].trim(), cells[5].trim());
      String first = null;
      for (String cell : keys.split(", ")) {
        String keyName = cell.replace("`", "");
        if (keyName.startsWith(".")) {
          keyName = first.substring(0, first.lastIndexOf('.')) + keyName;
        } else if (first == null) {
          first = keyName;
        }
        rows.put(keyName, row);
      }
    }
    return rows;
  }
}
