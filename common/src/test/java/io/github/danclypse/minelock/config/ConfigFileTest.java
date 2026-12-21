package io.github.danclypse.minelock.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ConfigFileTest {
  // AC-114: a first start writes each side's file with the defaults.
  @Test
  void firstStartWritesTheDefaults(@TempDir Path dir) throws IOException {
    for (ConfigSide side : ConfigSide.values()) {
      ConfigLoad load = ConfigFile.load(dir.resolve("config"), side);
      assertEquals(Config.defaults(side), load.config());
      assertTrue(load.issues().isEmpty(), load.issues().toString());
      Path file = dir.resolve("config").resolve(side.fileName());
      assertEquals(ConfigJson.write(Config.defaults(side)), Files.readString(file));
    }
    assertTrue(Files.exists(dir.resolve("config/minelock-server.json")));
    assertTrue(Files.exists(dir.resolve("config/minelock-client.json")));
  }

  // AC-114: a clamped value is written back, with the keys the file was missing.
  @Test
  void fileWithIssuesIsWrittenBack(@TempDir Path dir) throws IOException {
    Path file = dir.resolve(ConfigSide.SERVER.fileName());
    Files.writeString(file, "{\"stamina.max\": 99}");
    ConfigLoad load = ConfigFile.load(dir, ConfigSide.SERVER);
    assertEquals(10, load.config().get(ConfigKeys.STAMINA_MAX));
    assertEquals(ConfigJson.write(load.config()), Files.readString(file));
    ConfigLoad again = ConfigFile.load(dir, ConfigSide.SERVER);
    assertTrue(again.issues().isEmpty(), again.issues().toString());
  }

  // A file that is fine is left exactly as written, spacing included.
  @Test
  void fileWithoutIssuesIsLeftAlone(@TempDir Path dir) throws IOException {
    Path file = dir.resolve(ConfigSide.CLIENT.fileName());
    String text = ConfigJson.write(Config.defaults(ConfigSide.CLIENT)).replace("  ", "    ");
    Files.writeString(file, text);
    ConfigFile.load(dir, ConfigSide.CLIENT);
    assertEquals(text, Files.readString(file));
  }

  // A malformed file is never overwritten, so the player's edit is not lost.
  @Test
  void malformedFileIsKept(@TempDir Path dir) throws IOException {
    Path file = dir.resolve(ConfigSide.SERVER.fileName());
    Files.writeString(file, "{\"stamina.max\": 4,");
    ConfigLoad load = ConfigFile.load(dir, ConfigSide.SERVER);
    assertTrue(load.malformed());
    assertEquals(3, load.config().get(ConfigKeys.STAMINA_MAX));
    assertEquals("{\"stamina.max\": 4,", Files.readString(file));
  }
}
