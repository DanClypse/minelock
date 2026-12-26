package io.github.danclypse.minelock.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import java.util.List;
import org.junit.jupiter.api.Test;

class ConfigTest {
  // AC-114: the defaults of the config matrix.
  @Test
  void defaultsMatchTheMatrix() {
    Config server = Config.defaults(ConfigSide.SERVER);
    assertTrue(server.get(ConfigKeys.ENABLED));
    assertEquals(0.635, server.get(ConfigKeys.SPEED_SCALE));
    assertEquals(1, server.get(ConfigKeys.AIR_JUMPS));
    assertEquals("moves", server.get(ConfigKeys.FALL_DAMAGE));
    assertEquals(3, server.get(ConfigKeys.STAMINA_MAX));
    assertEquals(4.5, server.get(ConfigKeys.STAMINA_SECONDS_PER_POINT));
    assertEquals(0.5, server.get(ConfigKeys.STAMINA_COST_WALL_JUMP));
    assertEquals(List.of(), server.get(ConfigKeys.LOCKS));
    Config client = Config.defaults(ConfigSide.CLIENT);
    assertTrue(client.get(ConfigKeys.CAMERA_ENABLED));
    assertEquals("right", client.get(ConfigKeys.CAMERA_SIDE));
    assertEquals(2, client.get(ConfigKeys.CAMERA_SMOOTHING));
    assertFalse(client.get(ConfigKeys.HUD_FADE_WHEN_FULL));
    assertEquals(5.0, client.get(ConfigKeys.HUD_FADE_DELAY_SECONDS));
  }

  // AC-114: a hand edited value outside its range is clamped and reported.
  @Test
  void outOfRangeValuesAreClampedAndReported() {
    ConfigLoad load =
        ConfigJson.read(
            ConfigSide.SERVER,
            """
            {"stamina.max": 12, "speedScale": 0.1, "airJumps": 2.5, "stamina.cost.dash": -1}
            """);
    Config config = load.config();
    assertEquals(10, config.get(ConfigKeys.STAMINA_MAX));
    assertEquals(0.3, config.get(ConfigKeys.SPEED_SCALE));
    assertEquals(3, config.get(ConfigKeys.AIR_JUMPS));
    assertEquals(0.0, config.get(ConfigKeys.STAMINA_COST_DASH));
    assertTrue(hasIssue(load, "stamina.max: 12 is outside 1 to 10, using 10"));
    assertTrue(hasIssue(load, "speedScale: 0.1 is outside 0.3 to 1.5, using 0.3"));
    assertTrue(hasIssue(load, "airJumps: 2.5 is not a whole number, using 3"));
    assertTrue(hasIssue(load, "stamina.cost.dash: -1 is outside 0.0 to 3.0, using 0.0"));
    assertFalse(load.malformed());
  }

  // AC-114: values of the wrong type take the default and are reported.
  @Test
  void wrongTypesTakeTheDefault() {
    ConfigLoad load =
        ConfigJson.read(
            ConfigSide.CLIENT,
            """
            {"camera.enabled": "yes", "camera.side": "up", "camera.offset": "far",
             "camera.smoothing": null}
            """);
    Config config = load.config();
    assertTrue(config.get(ConfigKeys.CAMERA_ENABLED));
    assertEquals("right", config.get(ConfigKeys.CAMERA_SIDE));
    assertEquals(0.9, config.get(ConfigKeys.CAMERA_OFFSET));
    assertEquals(2, config.get(ConfigKeys.CAMERA_SMOOTHING));
    assertTrue(hasIssue(load, "camera.side: \"up\" is not one of [left, right], using right"));
    assertEquals(
        "missing keys, using their defaults: camera.distance, camera.smoothing, hud.arcScale,"
            + " hud.arcOutline, hud.fadeWhenFull, hud.showNumber, fx.sounds, fx.particles,"
            + " fx.cameraMotion, a11y.shapeCues, a11y.reduceCameraMotion, a11y.reduceShake,"
            + " a11y.noFovChange, controls.offerDeadlockLayout, hud.fadeDelaySeconds",
        load.issues().get(load.issues().size() - 1));
  }

  // Design, Config files: an unknown key is kept and logged.
  @Test
  void unknownKeysAreKeptAndReported() {
    ConfigLoad load =
        ConfigJson.read(ConfigSide.CLIENT, "{\"hud.arcScale\": 1.5, \"future.key\": [1, 2]}");
    assertEquals(1.5, load.config().get(ConfigKeys.HUD_ARC_SCALE));
    assertEquals(JsonParser.parseString("[1, 2]"), load.config().unknownKeys().get("future.key"));
    assertTrue(hasIssue(load, "future.key: unknown key, kept as it is"));
    String written = ConfigJson.write(load.config());
    assertTrue(written.contains("\"future.key\""), written);
  }

  // The server's locks keep only lockable client keys, once each.
  @Test
  void locksKeepOnlyClientKeys() {
    ConfigLoad load =
        ConfigJson.read(
            ConfigSide.SERVER,
            "{\"locks\": [\"camera.side\", \"stamina.max\", \"camera.side\", 3, \"hud.arcScale\"]}");
    assertEquals(List.of("camera.side", "hud.arcScale"), load.config().get(ConfigKeys.LOCKS));
    assertTrue(hasIssue(load, "locks: \"stamina.max\" is not a lockable client key, left out"));
    assertTrue(hasIssue(load, "locks: 3 is not a lockable client key, left out"));
  }

  // A file that is not a JSON object gives the defaults and is marked malformed.
  @Test
  void malformedTextGivesTheDefaults() {
    for (String text : List.of("{\"enabled\": ", "[1, 2]", "")) {
      ConfigLoad load = ConfigJson.read(ConfigSide.SERVER, text);
      assertTrue(load.malformed(), text);
      assertEquals(Config.defaults(ConfigSide.SERVER), load.config(), text);
      assertEquals(1, load.issues().size(), text);
    }
  }

  // Writing then reading gives the same config with no issues, for both sides.
  @Test
  void roundTrip() {
    ConfigLoad edited =
        ConfigJson.read(
            ConfigSide.SERVER,
            """
            {"enabled": false, "speedScale": 0.8, "airJumps": 4, "fallDamage": "none",
             "stamina.max": 5, "locks": ["camera.enabled"], "other": {"a": 1}}
            """);
    for (Config config :
        List.of(
            edited.config(),
            Config.defaults(ConfigSide.SERVER),
            Config.defaults(ConfigSide.CLIENT))) {
      ConfigLoad again = ConfigJson.read(config.side(), ConfigJson.write(config));
      assertEquals(config, again.config());
      boolean onlyUnknown =
          again.issues().stream().allMatch(issue -> issue.endsWith("unknown key, kept as it is"));
      assertTrue(onlyUnknown, again.issues().toString());
    }
    assertEquals(4, edited.config().get(ConfigKeys.AIR_JUMPS));
    assertEquals("none", edited.config().get(ConfigKeys.FALL_DAMAGE));
  }

  // Keys of the other side are refused instead of reading a missing value.
  @Test
  void otherSideKeysAreRefused() {
    Config client = Config.defaults(ConfigSide.CLIENT);
    assertThrows(IllegalArgumentException.class, () -> client.get(ConfigKeys.STAMINA_MAX));
  }

  private static boolean hasIssue(ConfigLoad load, String issue) {
    return load.issues().contains(issue);
  }
}
