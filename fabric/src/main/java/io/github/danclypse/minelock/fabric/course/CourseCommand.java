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

  private CourseCommand() {}

  /**
   * Adds {@code /minelock course} to a command dispatcher.
   *
   * @param dispatcher The server's command dispatcher.
   */
  public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
    dispatcher.register(
        Commands.literal(MineLockIds.MOD_ID)
            .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
            .then(Commands.literal(COURSE).executes(context -> build(context.getSource()))));
  }

  // Builds the course facing the way the source looks, two blocks ahead of its feet.
  private static int build(CommandSourceStack source) {
    Direction forward = Direction.fromYRot(source.getRotation().y);
    BlockPos origin = CourseBuilder.originFor(BlockPos.containing(source.getPosition()), forward);
    CourseBuilder.build(source.getLevel(), origin, forward);
    source.sendSuccess(() -> Component.translatable(BUILT_KEY), true);
    return 1;
  }
}
