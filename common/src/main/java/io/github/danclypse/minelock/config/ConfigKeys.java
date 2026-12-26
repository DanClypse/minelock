package io.github.danclypse.minelock.config;

import static io.github.danclypse.minelock.config.ConfigSide.CLIENT;
import static io.github.danclypse.minelock.config.ConfigSide.SERVER;

import java.util.List;
import java.util.Optional;

/**
 * Every config key, as in the spec's config matrix (docs/SPEC.md, Config matrix), with each side's
 * keys in the order its file lists them.
 *
 * <p>Names, defaults and ranges are contracts and match the matrix; {@code ConfigKeysTest} reads
 * the matrix and fails when they differ.
 */
public final class ConfigKeys {
  /** Whether MineLock's mechanics are on for players on this server. */
  public static final ConfigKey.Bool ENABLED = serverBool("enabled", true);

  /** Scale from Deadlock's distances and speeds to Minecraft's, the {@code s} of the design. */
  public static final ConfigKey.Decimal SPEED_SCALE =
      new ConfigKey.Decimal("speedScale", SERVER, 0.635, 0.3, 1.5, false);

  /** Air jumps per airtime. */
  public static final ConfigKey.Int AIR_JUMPS =
      new ConfigKey.Int("airJumps", SERVER, 1, 0, 5, false);

  /** Air dashes per airtime. */
  public static final ConfigKey.Int AIR_DASHES =
      new ConfigKey.Int("airDashes", SERVER, 1, 0, 5, false);

  /** Fall damage rule: measured from the last move, vanilla's, or none. */
  public static final ConfigKey.Choice FALL_DAMAGE =
      new ConfigKey.Choice(
          "fallDamage", SERVER, "moves", List.of("moves", "vanilla", "none"), false);

  /** Whether sprinting costs hunger as in vanilla. */
  public static final ConfigKey.Bool SPRINT_HUNGER = serverBool("sprintHunger", true);

  /** Whether the ground and air dash are on. */
  public static final ConfigKey.Bool MECHANICS_DASH = serverBool("mechanics.dash", true);

  /** Whether the dash jump is on. */
  public static final ConfigKey.Bool MECHANICS_DASH_JUMP = serverBool("mechanics.dashJump", true);

  /** Whether the down dash is on. */
  public static final ConfigKey.Bool MECHANICS_DOWN_DASH = serverBool("mechanics.downDash", true);

  /** Whether air jumps are on. */
  public static final ConfigKey.Bool MECHANICS_AIR_JUMP = serverBool("mechanics.airJump", true);

  /** Whether sliding is on. */
  public static final ConfigKey.Bool MECHANICS_SLIDE = serverBool("mechanics.slide", true);

  /** Whether mantling is on. */
  public static final ConfigKey.Bool MECHANICS_MANTLE = serverBool("mechanics.mantle", true);

  /** Whether wall jumps are on. */
  public static final ConfigKey.Bool MECHANICS_WALL_JUMP = serverBool("mechanics.wallJump", true);

  /** Whether air strafing is on. */
  public static final ConfigKey.Bool MECHANICS_AIR_STRAFE = serverBool("mechanics.airStrafe", true);

  /** Maximum stamina, in points. */
  public static final ConfigKey.Int STAMINA_MAX =
      new ConfigKey.Int("stamina.max", SERVER, 3, 1, 10, false);

  /** Time to refill one point of stamina, in seconds. */
  public static final ConfigKey.Decimal STAMINA_SECONDS_PER_POINT =
      new ConfigKey.Decimal("stamina.secondsPerPoint", SERVER, 4.5, 0.5, 30.0, false);

  /** Stamina a dash costs, in points. */
  public static final ConfigKey.Decimal STAMINA_COST_DASH = cost("stamina.cost.dash", 1.0);

  /** Stamina an air jump costs, in points. */
  public static final ConfigKey.Decimal STAMINA_COST_AIR_JUMP = cost("stamina.cost.airJump", 1.0);

  /** Stamina a dash jump costs, in points. */
  public static final ConfigKey.Decimal STAMINA_COST_DASH_JUMP = cost("stamina.cost.dashJump", 1.0);

  /** Stamina a down dash costs, in points. */
  public static final ConfigKey.Decimal STAMINA_COST_DOWN_DASH = cost("stamina.cost.downDash", 0.5);

  /** Stamina a wall jump costs, in points. */
  public static final ConfigKey.Decimal STAMINA_COST_WALL_JUMP = cost("stamina.cost.wallJump", 0.5);

  /** Whether players in creative mode never run out of stamina. */
  public static final ConfigKey.Bool STAMINA_CREATIVE_UNLIMITED =
      serverBool("stamina.creativeUnlimited", true);

  /** Client keys the server forces on every client. */
  public static final ConfigKey.KeyList LOCKS = new ConfigKey.KeyList("locks", SERVER);

  /** Whether the over the shoulder camera is in the perspective cycle. */
  public static final ConfigKey.Bool CAMERA_ENABLED = clientBool("camera.enabled", true, true);

  /** The shoulder the camera looks over. */
  public static final ConfigKey.Choice CAMERA_SIDE =
      new ConfigKey.Choice("camera.side", CLIENT, "right", List.of("left", "right"), true);

  /** Sideways offset of the camera from the player's center, in blocks (pending #17). */
  public static final ConfigKey.Decimal CAMERA_OFFSET =
      new ConfigKey.Decimal("camera.offset", CLIENT, 0.9, 0.0, 2.0, true);

  /** Distance of the camera behind the player, in blocks (pending #17). */
  public static final ConfigKey.Decimal CAMERA_DISTANCE =
      new ConfigKey.Decimal("camera.distance", CLIENT, 2.3, 1.0, 6.0, true);

  /** Camera smoothing, in ticks; 0 turns it off. */
  public static final ConfigKey.Int CAMERA_SMOOTHING =
      new ConfigKey.Int("camera.smoothing", CLIENT, 2, 0, 3, true);

  /** Scale of the stamina arc against its size in the spec. */
  public static final ConfigKey.Decimal HUD_ARC_SCALE =
      new ConfigKey.Decimal("hud.arcScale", CLIENT, 1.0, 0.5, 2.0, true);

  /** Whether the arc has its dark outline. */
  public static final ConfigKey.Bool HUD_ARC_OUTLINE = clientBool("hud.arcOutline", true, true);

  /** Whether the arc fades out after a while at full stamina. */
  public static final ConfigKey.Bool HUD_FADE_WHEN_FULL =
      clientBool("hud.fadeWhenFull", false, true);

  /** Whether the stamina number shows next to the arc. */
  public static final ConfigKey.Bool HUD_SHOW_NUMBER = clientBool("hud.showNumber", false, true);

  /** Whether actions play sounds. */
  public static final ConfigKey.Bool FX_SOUNDS = clientBool("fx.sounds", true, true);

  /** Whether actions show particles. */
  public static final ConfigKey.Bool FX_PARTICLES = clientBool("fx.particles", true, true);

  /** Whether actions move the camera. */
  public static final ConfigKey.Bool FX_CAMERA_MOTION = clientBool("fx.cameraMotion", true, true);

  /** Whether HUD states differ by shape as well as color. */
  public static final ConfigKey.Bool A11Y_SHAPE_CUES = clientBool("a11y.shapeCues", false, true);

  /** Whether camera motion is reduced to a quarter. */
  public static final ConfigKey.Bool A11Y_REDUCE_CAMERA_MOTION =
      clientBool("a11y.reduceCameraMotion", false, true);

  /** Whether the arc does not shake on a failed action. */
  public static final ConfigKey.Bool A11Y_REDUCE_SHAKE =
      clientBool("a11y.reduceShake", false, true);

  /** Whether no MineLock action changes the field of view. */
  public static final ConfigKey.Bool A11Y_NO_FOV_CHANGE =
      clientBool("a11y.noFovChange", false, true);

  /** Whether the game offers Deadlock's key layout while sprint and sneak sit on vanilla's keys. */
  public static final ConfigKey.Bool CONTROLS_OFFER_DEADLOCK_LAYOUT =
      clientBool("controls.offerDeadlockLayout", true, false);

  /**
   * Seconds without spending stamina before the arc fades, with {@link #HUD_FADE_WHEN_FULL} on; it
   * never fades before stamina is full (AC-82).
   */
  public static final ConfigKey.Decimal HUD_FADE_DELAY_SECONDS =
      new ConfigKey.Decimal("hud.fadeDelaySeconds", CLIENT, 5.0, 0.0, 60.0, true);

  /** The server's keys, in file order. */
  public static final List<ConfigKey> SERVER_KEYS =
      List.of(
          ENABLED,
          SPEED_SCALE,
          AIR_JUMPS,
          AIR_DASHES,
          FALL_DAMAGE,
          SPRINT_HUNGER,
          MECHANICS_DASH,
          MECHANICS_DASH_JUMP,
          MECHANICS_DOWN_DASH,
          MECHANICS_AIR_JUMP,
          MECHANICS_SLIDE,
          MECHANICS_MANTLE,
          MECHANICS_WALL_JUMP,
          MECHANICS_AIR_STRAFE,
          STAMINA_MAX,
          STAMINA_SECONDS_PER_POINT,
          STAMINA_COST_DASH,
          STAMINA_COST_AIR_JUMP,
          STAMINA_COST_DASH_JUMP,
          STAMINA_COST_DOWN_DASH,
          STAMINA_COST_WALL_JUMP,
          STAMINA_CREATIVE_UNLIMITED,
          LOCKS);

  /** The client's keys, in file order. */
  public static final List<ConfigKey> CLIENT_KEYS =
      List.of(
          CAMERA_ENABLED,
          CAMERA_SIDE,
          CAMERA_OFFSET,
          CAMERA_DISTANCE,
          CAMERA_SMOOTHING,
          HUD_ARC_SCALE,
          HUD_ARC_OUTLINE,
          HUD_FADE_WHEN_FULL,
          HUD_SHOW_NUMBER,
          FX_SOUNDS,
          FX_PARTICLES,
          FX_CAMERA_MOTION,
          A11Y_SHAPE_CUES,
          A11Y_REDUCE_CAMERA_MOTION,
          A11Y_REDUCE_SHAKE,
          A11Y_NO_FOV_CHANGE,
          CONTROLS_OFFER_DEADLOCK_LAYOUT,
          HUD_FADE_DELAY_SECONDS);

  private ConfigKeys() {}

  /**
   * Gives one side's keys.
   *
   * @param side The side.
   * @return The side's keys, in file order.
   */
  public static List<ConfigKey> of(ConfigSide side) {
    return side == SERVER ? SERVER_KEYS : CLIENT_KEYS;
  }

  /**
   * Looks up a key of one side by name.
   *
   * @param side The side.
   * @param name The key's name.
   * @return The key, or empty when the side has no key of that name.
   */
  public static Optional<ConfigKey> find(ConfigSide side, String name) {
    for (ConfigKey key : of(side)) {
      if (key.name().equals(name)) {
        return Optional.of(key);
      }
    }
    return Optional.empty();
  }

  private static ConfigKey.Bool serverBool(String name, boolean defaultValue) {
    return new ConfigKey.Bool(name, SERVER, defaultValue, false);
  }

  private static ConfigKey.Bool clientBool(String name, boolean defaultValue, boolean lockable) {
    return new ConfigKey.Bool(name, CLIENT, defaultValue, lockable);
  }

  // Every stamina cost accepts 0 to 3 points (config matrix).
  private static ConfigKey.Decimal cost(String name, double defaultValue) {
    return new ConfigKey.Decimal(name, SERVER, defaultValue, 0.0, 3.0, false);
  }
}
