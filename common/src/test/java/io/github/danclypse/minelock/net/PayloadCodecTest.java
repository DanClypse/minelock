package io.github.danclypse.minelock.net;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.danclypse.minelock.config.Config;
import io.github.danclypse.minelock.config.ConfigJson;
import io.github.danclypse.minelock.config.ConfigKey;
import io.github.danclypse.minelock.config.ConfigKeys;
import io.github.danclypse.minelock.config.ConfigSide;
import io.github.danclypse.minelock.core.MovementMode;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class PayloadCodecTest {
  // Bytes a custom payload packet adds to the body: the packet id (1) and the channel name
  // "minelock:m" as a string (a length byte and 10 characters).
  private static final int PACKET_AND_CHANNEL = 12;

  private static final Config SERVER =
      ConfigJson.read(
              ConfigSide.SERVER,
              """
              {"enabled": false, "speedScale": 0.8, "airJumps": 4, "fallDamage": "vanilla",
               "stamina.secondsPerPoint": 6.25, "locks": ["camera.side", "hud.arcScale"]}
              """)
          .config();

  // REQ-MP-01: each payload reads back equal to what was written.
  @Test
  void roundTrips() throws MalformedPayloadException {
    Map<String, Object> locked = new LinkedHashMap<>();
    locked.put("camera.side", "left");
    locked.put("hud.arcScale", 1.5);
    List<MineLockPayload> payloads =
        List.of(
            new MineLockPayload.Hello(PayloadCodec.PROTOCOL),
            new MineLockPayload.Settings(PayloadCodec.PROTOCOL, SERVER, locked),
            new MineLockPayload.Settings(
                PayloadCodec.PROTOCOL, Config.defaults(ConfigSide.SERVER), Map.of()),
            new MineLockPayload.ActionPayload(123_456, ActionCode.DASH, 40_000, 5),
            new MineLockPayload.ActionPayload(0, ActionCode.MANTLE_END, 0, 0),
            new MineLockPayload.Correction(77, 1.4375, MovementMode.DASH, 6, 0.6, -0.8));
    for (MineLockPayload payload : payloads) {
      assertEquals(payload, read(write(payload)), payload.toString());
    }
  }

  // AC-124: the action payload is under 64 bytes in all; the design's table gives the rest.
  @Test
  void sizes() {
    int action =
        write(new MineLockPayload.ActionPayload(Integer.MAX_VALUE, ActionCode.DASH, 65535, 7))
            .length;
    assertEquals(10, action);
    assertTrue(action + PACKET_AND_CHANNEL < 64);
    assertEquals(2, write(new MineLockPayload.Hello(PayloadCodec.PROTOCOL)).length);
    int correction =
        write(new MineLockPayload.Correction(100_000, 3, MovementMode.GROUND, 0, 0, 0)).length;
    assertEquals(30, correction);
    int settings =
        write(
                new MineLockPayload.Settings(
                    PayloadCodec.PROTOCOL, Config.defaults(ConfigSide.SERVER), Map.of()))
            .length;
    assertEquals(74, settings);
  }

  // Yaw goes in 1/65536 turns: any angle maps into 0 to 65535 and back within half a unit.
  @Test
  void yawUnits() {
    assertEquals(0, MineLockPayload.ActionPayload.yawUnits(0));
    assertEquals(16384, MineLockPayload.ActionPayload.yawUnits(90));
    assertEquals(49152, MineLockPayload.ActionPayload.yawUnits(-90));
    assertEquals(0, MineLockPayload.ActionPayload.yawUnits(360));
    var action =
        new MineLockPayload.ActionPayload(
            0, ActionCode.DASH, MineLockPayload.ActionPayload.yawUnits(123.4), 0);
    assertEquals(123.4, action.yawDegrees(), 360.0 / 65536);
  }

  // Design, Errors: bytes that are not a payload are refused, never with another exception.
  @Test
  void malformedBytesAreRefused() {
    byte[] action = write(new MineLockPayload.ActionPayload(5, ActionCode.DASH, 1, 0));
    List<byte[]> bad =
        List.of(
            new byte[0],
            new byte[] {9},
            Arrays.copyOf(action, action.length - 1),
            Arrays.copyOf(action, action.length + 1),
            new byte[] {2, 5, 99, 0, 0, 0},
            new byte[] {2, 5, 0, 0, 0, 8},
            new byte[] {0, (byte) 0xFF, (byte) 0xFF, (byte) 0xFF, (byte) 0xFF, (byte) 0xFF},
            new byte[] {
              3, 1, 64, 0, 0, 0, 0, 0, 0, 0, 7, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0
            },
            new byte[PayloadCodec.MAX_BYTES + 1]);
    for (byte[] bytes : bad) {
      assertThrows(
          MalformedPayloadException.class,
          () -> read(bytes),
          () -> "accepted " + Arrays.toString(Arrays.copyOf(bytes, Math.min(bytes.length, 12))));
    }
  }

  // A lock count above the number of client keys is refused before anything is sized by it.
  @Test
  void hugeLockCountIsRefused() {
    byte[] settings =
        write(
            new MineLockPayload.Settings(
                PayloadCodec.PROTOCOL, Config.defaults(ConfigSide.SERVER), Map.of()));
    byte[] bytes = Arrays.copyOf(settings, settings.length + 4);
    // Replace the lock count of 0, the last byte, with the varint of Integer.MAX_VALUE.
    byte[] count = {(byte) 0xFF, (byte) 0xFF, (byte) 0xFF, (byte) 0xFF, 0x07};
    System.arraycopy(count, 0, bytes, settings.length - 1, count.length);
    assertThrows(MalformedPayloadException.class, () -> read(bytes));
  }

  // A settings payload with a value out of its key's range is refused.
  @Test
  void settingsOutOfRangeAreRefused() {
    byte[] settings =
        write(
            new MineLockPayload.Settings(
                PayloadCodec.PROTOCOL, Config.defaults(ConfigSide.SERVER), Map.of()));
    // Byte 11 is airJumps (after type, protocol, enabled and 8 bytes of speedScale): make it 9.
    byte[] tooMany = settings.clone();
    tooMany[11] = 9;
    assertThrows(MalformedPayloadException.class, () -> read(tooMany));
    // Byte 2 is enabled, a byte that must be 0 or 1.
    byte[] badBool = settings.clone();
    badBool[2] = 2;
    assertThrows(MalformedPayloadException.class, () -> read(badBool));
  }

  // Settings check their locks: each locked key needs a value it accepts.
  @Test
  void settingsCheckLocks() {
    assertThrows(
        IllegalArgumentException.class,
        () -> new MineLockPayload.Settings(PayloadCodec.PROTOCOL, SERVER, Map.of()));
    assertThrows(
        IllegalArgumentException.class,
        () ->
            new MineLockPayload.Settings(
                PayloadCodec.PROTOCOL, Config.defaults(ConfigSide.CLIENT), Map.of()));
    assertThrows(
        IllegalArgumentException.class,
        () ->
            new MineLockPayload.Settings(
                PayloadCodec.PROTOCOL,
                Config.defaults(ConfigSide.SERVER),
                Map.of("camera.side", "left")));
  }

  // AC-112, AC-113: the server's settings carry each locked key at its matrix default (#87), and
  // the client takes those values over its own while keeping the rest.
  @Test
  void settingsLockClientKeys() {
    MineLockPayload.Settings settings = MineLockPayload.Settings.of(SERVER);
    assertEquals(PayloadCodec.PROTOCOL, settings.protocol());
    assertEquals(Map.of("camera.side", "right", "hud.arcScale", 1.0), settings.locked());
    Map<String, Object> own = new LinkedHashMap<>();
    for (ConfigKey key : ConfigKeys.CLIENT_KEYS) {
      own.put(key.name(), Config.defaults(ConfigSide.CLIENT).value(key));
    }
    own.put("camera.side", "left");
    own.put("hud.arcScale", 1.5);
    own.put("hud.showNumber", true);
    Config used = settings.lock(Config.of(ConfigSide.CLIENT, own));
    assertEquals("right", used.get(ConfigKeys.CAMERA_SIDE));
    assertEquals(1.0, used.get(ConfigKeys.HUD_ARC_SCALE));
    assertTrue(used.get(ConfigKeys.HUD_SHOW_NUMBER));
    Config defaults = Config.defaults(ConfigSide.CLIENT);
    assertSame(
        defaults, MineLockPayload.Settings.of(Config.defaults(ConfigSide.SERVER)).lock(defaults));
    assertThrows(IllegalArgumentException.class, () -> settings.lock(SERVER));
  }

  private static byte[] write(MineLockPayload payload) {
    TestBytes out = new TestBytes();
    PayloadCodec.write(payload, out);
    return out.toArray();
  }

  private static MineLockPayload read(byte[] bytes) throws MalformedPayloadException {
    return PayloadCodec.read(TestBytes.of(bytes));
  }
}
