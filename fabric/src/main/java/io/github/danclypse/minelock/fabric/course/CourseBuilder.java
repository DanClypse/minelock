package io.github.danclypse.minelock.fabric.course;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StandingSignBlock;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.RotationSegment;

/**
 * Builds the movement course in a level: a floor, cleared space above it, and one station per
 * mechanic with a start line and a sign.
 *
 * <p>Server thread only. Positions are given in local coordinates (see {@link CourseStation}) and
 * turned into world positions by {@link #at}. The course covers {@code right} {@value #MIN_RIGHT}
 * to {@value #MAX_RIGHT}, {@code ahead} {@value #MIN_AHEAD} to {@value #MAX_AHEAD} and {@code up} 0
 * (the floor) to {@value #CLEAR_HEIGHT}.
 *
 * @see "docs/DESIGN.md#course"
 */
public final class CourseBuilder {
  /**
   * Ground dash run: 20 rows, so a dash of 6.35 blocks (AC-16) and the slowdown after it (AC-17)
   * both end on the floor. The dash from the middle of the start line ends on {@link
   * #DASH_END_ROW}.
   */
  public static final CourseStation DASH =
      new CourseStation(
          "dash",
          0,
          20,
          List.of("Ground dash", "Dash from the", "lime line: stop", "on the yellow row"));

  /** Dash into a wall: 3 free rows between the start line and a wall 3 blocks high (AC-19). */
  public static final CourseStation DASH_WALL =
      new CourseStation(
          "dash_wall",
          5,
          5,
          List.of("Dash into wall", "Dash from the", "lime line: stop", "at the wall"));

  /** Every station, in the order they stand from left to right. */
  public static final List<CourseStation> STATIONS = List.of(DASH, DASH_WALL);

  /**
   * Row of the dash run marked in yellow: a ground dash from the middle of the start line travels
   * 6.35 blocks (AC-16) and ends 6.85 blocks ahead, inside this row.
   */
  public static final int DASH_END_ROW = 6;

  /** Row of the wall at the wall station: 3 free rows after the start line (AC-19). */
  public static final int WALL_ROW = 4;

  /** Height of the wall in blocks: above the step height and a ground jump. */
  public static final int WALL_HEIGHT = 3;

  /** Leftmost column of the course, where the signs stand. */
  public static final int MIN_RIGHT = -1;

  /** Rightmost column of the course. */
  public static final int MAX_RIGHT = 8;

  /** First row of the course, behind the start lines. */
  public static final int MIN_AHEAD = -2;

  /** Last row of the course. */
  public static final int MAX_AHEAD = 19;

  /** Highest row of cleared space above the floor. */
  public static final int CLEAR_HEIGHT = 4;

  // Set blocks without neighbor updates, so signs and walls stay as placed.
  private static final int FLAGS = Block.UPDATE_CLIENTS;

  private CourseBuilder() {}

  /**
   * Gives the course origin for a player standing at {@code feet} and facing {@code forward}: the
   * block under their feet, two blocks ahead, shifted so the dash run is centered on them.
   *
   * @param feet Block position of the player's feet.
   * @param forward Horizontal direction the course runs in.
   * @return The world position of local (0, 0, 0).
   */
  public static BlockPos originFor(BlockPos feet, Direction forward) {
    return at(feet.below(), forward, -1, 0, 2);
  }

  /**
   * Turns local course coordinates into a world position.
   *
   * @param origin World position of local (0, 0, 0).
   * @param forward Horizontal direction the course runs in.
   * @param right Blocks to the right of {@code forward}.
   * @param up Blocks above the floor.
   * @param ahead Blocks along {@code forward}.
   * @return The world position.
   */
  public static BlockPos at(BlockPos origin, Direction forward, int right, int up, int ahead) {
    return origin.relative(forward, ahead).relative(forward.getClockWise(), right).above(up);
  }

  /**
   * Builds the course, replacing every block in its bounds.
   *
   * @param level Level to build in, on the server thread.
   * @param origin World position of local (0, 0, 0), on the floor.
   * @param forward Horizontal direction the course runs in.
   */
  public static void build(ServerLevel level, BlockPos origin, Direction forward) {
    // A smooth stone pad with clear air above it.
    for (int right = MIN_RIGHT; right <= MAX_RIGHT; right++) {
      for (int ahead = MIN_AHEAD; ahead <= MAX_AHEAD; ahead++) {
        set(level, origin, forward, right, 0, ahead, Blocks.SMOOTH_STONE.defaultBlockState());
        for (int up = 1; up <= CLEAR_HEIGHT; up++) {
          set(level, origin, forward, right, up, ahead, Blocks.AIR.defaultBlockState());
        }
      }
    }
    for (CourseStation station : STATIONS) {
      run(level, origin, forward, station);
      sign(level, origin, forward, station);
    }
    // The dash's expected end row, and the wall of the wall station.
    row(level, origin, forward, DASH, DASH_END_ROW, Blocks.YELLOW_CONCRETE.defaultBlockState());
    for (int up = 1; up <= WALL_HEIGHT; up++) {
      for (int column = 0; column < 3; column++) {
        set(
            level,
            origin,
            forward,
            DASH_WALL.right() + column,
            up,
            WALL_ROW,
            Blocks.STONE_BRICKS.defaultBlockState());
      }
    }
  }

  // Start line in lime, then rows alternating white and light grey so distances can be counted.
  private static void run(
      ServerLevel level, BlockPos origin, Direction forward, CourseStation station) {
    row(level, origin, forward, station, 0, Blocks.LIME_CONCRETE.defaultBlockState());
    for (int ahead = 1; ahead < station.length(); ahead++) {
      BlockState floor =
          ahead % 2 == 0
              ? Blocks.LIGHT_GRAY_CONCRETE.defaultBlockState()
              : Blocks.WHITE_CONCRETE.defaultBlockState();
      row(level, origin, forward, station, ahead, floor);
    }
  }

  private static void row(
      ServerLevel level,
      BlockPos origin,
      Direction forward,
      CourseStation station,
      int ahead,
      BlockState state) {
    for (int column = 0; column < 3; column++) {
      set(level, origin, forward, station.right() + column, 0, ahead, state);
    }
  }

  // A standing sign left of the start line, its text facing back toward a player walking up.
  private static void sign(
      ServerLevel level, BlockPos origin, Direction forward, CourseStation station) {
    BlockPos pos = at(origin, forward, station.right() - 1, 1, 0);
    BlockState state =
        Blocks.OAK_SIGN
            .defaultBlockState()
            .setValue(
                StandingSignBlock.ROTATION,
                RotationSegment.convertToSegment(forward.getOpposite()));
    level.setBlock(pos, state, FLAGS);
    if (level.getBlockEntity(pos) instanceof SignBlockEntity sign) {
      SignText text = new SignText();
      for (int line = 0; line < CourseStation.SIGN_LINES; line++) {
        text =
            text.setMessage(
                line,
                Component.translatableWithFallback(
                    station.signKey(line), station.lines().get(line)));
      }
      sign.setText(text, true);
    }
  }

  private static void set(
      ServerLevel level,
      BlockPos origin,
      Direction forward,
      int right,
      int up,
      int ahead,
      BlockState state) {
    level.setBlock(at(origin, forward, right, up, ahead), state, FLAGS);
  }
}
