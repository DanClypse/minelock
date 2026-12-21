package io.github.danclypse.minelock.fabric.course;

import com.mojang.brigadier.CommandDispatcher;
import io.github.danclypse.minelock.MineLockIds;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;

/**
 * The {@code /minelock course} command: builds the movement course in front of whoever runs it.
 *
 * <p>Needs operator level 2. Registered by H-36 when vanilla builds its command dispatcher.
 */
public final class CourseCommand {
  /** The subcommand name, a contract: {@code /minelock course}. */
  public static final String COURSE = "course";

  /** Translation key of the message sent after the course is built. */
  public static final String BUILT_KEY = "minelock.course.built";

  /** English text of {@link #BUILT_KEY}, shown where the translation is missing. */
  public static final String BUILT_TEXT = "Built the MineLock movement course";

  private CourseCommand() {}

  /**
   * Adds {@code /minelock course} to a command dispatcher.
   *
   * @param dispatcher The server's command dispatcher.
   */
  public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
    // The requirement sits on the subcommand: Brigadier keeps the first requirement of a merged
    // literal, so one on the root would apply to every later subcommand.
    dispatcher.register(
        Commands.literal(MineLockIds.MOD_ID)
            .then(
                Commands.literal(COURSE)
                    .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                    .executes(context -> build(context.getSource()))));
  }

  // Builds the course facing the way the source looks, two blocks ahead of its feet.
  private static int build(CommandSourceStack source) {
    Direction forward = Direction.fromYRot(source.getRotation().y);
    BlockPos origin = CourseBuilder.originFor(BlockPos.containing(source.getPosition()), forward);
    CourseBuilder.build(source.getLevel(), origin, forward);
    source.sendSuccess(() -> Component.translatableWithFallback(BUILT_KEY, BUILT_TEXT), true);
    return 1;
  }
}
