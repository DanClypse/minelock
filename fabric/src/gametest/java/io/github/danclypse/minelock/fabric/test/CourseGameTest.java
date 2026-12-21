package io.github.danclypse.minelock.fabric.test;

import io.github.danclypse.minelock.MineLockIds;
import io.github.danclypse.minelock.fabric.course.CourseBuilder;
import io.github.danclypse.minelock.fabric.course.CourseCommand;
import io.github.danclypse.minelock.fabric.course.CourseStation;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StandingSignBlock;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Server game tests for the movement course: its geometry and its command (design D-16). */
public final class CourseGameTest {
  // The course runs east, so its right is south and both stay inside the test structure.
  private static final Direction FORWARD = Direction.EAST;

  // Structure position of local (0, 0, 0): 2 rows behind the start lines and 1 sign column fit.
  private static final BlockPos ORIGIN = new BlockPos(3, 1, 2);

  /** Creates the test class; the game test framework calls this. */
  public CourseGameTest() {}

  /**
   * Builds the course and checks the dash run: a lime start line, a floor long enough for the dash
   * and the slowdown after it, and the yellow row where the dash ends.
   *
   * @param helper The game test helper.
   */
  @GameTest(structure = "minelock-test:course")
  public void dashRun(GameTestHelper helper) {
    build(helper);
    CourseStation dash = CourseBuilder.DASH;
    // AC-16: a dash of 6.35 blocks from the middle of the start line ends 6.85 blocks ahead.
    int endRow = (int) Math.floor(0.5 + 6.35);
    // AC-17: at 0.4536 b/t and vanilla's ground friction (0.546 per tick) the player slides about
    // 1 more block, so the floor must reach at least 2 rows past the end row.
    int lastRow = endRow + 2;
    for (int column = 0; column < 3; column++) {
      int right = dash.right() + column;
      assertBlock(helper, Blocks.LIME_CONCRETE, right, 0, 0);
      assertBlock(helper, Blocks.YELLOW_CONCRETE, right, 0, endRow);
      for (int ahead = 1; ahead <= lastRow; ahead++) {
        assertSolid(helper, right, 0, ahead);
        for (int up = 1; up <= 3; up++) {
          assertBlock(helper, Blocks.AIR, right, up, ahead);
        }
      }
    }
    assertSign(helper, dash);
    helper.succeed();
  }

  /**
   * Builds the course and checks the wall station: 3 free rows after the start line, then a wall
   * the player can neither step nor jump onto.
   *
   * @param helper The game test helper.
   */
  @GameTest(structure = "minelock-test:course")
  public void dashWall(GameTestHelper helper) {
    build(helper);
    CourseStation station = CourseBuilder.DASH_WALL;
    for (int column = 0; column < 3; column++) {
      int right = station.right() + column;
      assertBlock(helper, Blocks.LIME_CONCRETE, right, 0, 0);
      // AC-19: a wall 3 blocks away.
      for (int ahead = 1; ahead <= 3; ahead++) {
        assertSolid(helper, right, 0, ahead);
        assertBlock(helper, Blocks.AIR, right, 1, ahead);
        assertBlock(helper, Blocks.AIR, right, 2, ahead);
      }
      // Higher than vanilla's 1.25 block jump and 0.6 block step.
      for (int up = 1; up <= 3; up++) {
        assertBlock(helper, Blocks.STONE_BRICKS, right, up, 4);
      }
    }
    assertSign(helper, station);
    helper.succeed();
  }

  /**
   * Checks that H-36 registered {@code /minelock course}.
   *
   * @param helper The game test helper.
   */
  @GameTest
  public void commandIsRegistered(GameTestHelper helper) {
    var root = helper.getLevel().getServer().getCommands().getDispatcher().getRoot();
    var minelock = root.getChild(MineLockIds.MOD_ID);
    helper.assertTrue(minelock != null, "/minelock is not registered");
    helper.assertTrue(
        minelock.getChild(CourseCommand.COURSE) != null, "/minelock course is not registered");
    helper.succeed();
  }

  private static void build(GameTestHelper helper) {
    CourseBuilder.build(helper.getLevel(), helper.absolutePos(ORIGIN), FORWARD);
  }

  private static BlockPos local(int right, int up, int ahead) {
    return CourseBuilder.at(ORIGIN, FORWARD, right, up, ahead);
  }

  private static void assertBlock(
      GameTestHelper helper, Block block, int right, int up, int ahead) {
    helper.assertBlockPresent(block, local(right, up, ahead));
  }

  private static void assertSolid(GameTestHelper helper, int right, int up, int ahead) {
    BlockPos pos = local(right, up, ahead);
    BlockState state = helper.getBlockState(pos);
    helper.assertTrue(
        state.isCollisionShapeFullBlock(helper.getLevel(), helper.absolutePos(pos)),
        "No floor at " + pos);
  }

  // The sign stands left of the start line, text toward a player walking up (facing west here),
  // and every line is a translation key of the station.
  private static void assertSign(GameTestHelper helper, CourseStation station) {
    BlockPos pos = local(station.right() - 1, 1, 0);
    helper.assertBlockPresent(Blocks.OAK_SIGN, pos);
    helper.assertTrue(
        helper.getBlockState(pos).getValue(StandingSignBlock.ROTATION) == 4,
        "Sign does not face west at " + pos);
    SignBlockEntity sign = helper.getBlockEntity(pos, SignBlockEntity.class);
    for (int line = 0; line < CourseStation.SIGN_LINES; line++) {
      var contents = sign.getFrontText().getMessage(line, false).getContents();
      helper.assertTrue(
          contents instanceof TranslatableContents translatable
              && translatable.getKey().equals(station.signKey(line)),
          "Sign line " + line + " of " + station.id() + " is not its translation key");
    }
  }
}
