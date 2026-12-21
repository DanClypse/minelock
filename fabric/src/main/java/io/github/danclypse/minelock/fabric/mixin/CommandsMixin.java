package io.github.danclypse.minelock.fabric.mixin;

import io.github.danclypse.minelock.fabric.course.CourseCommand;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.Commands;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** H-36: registers MineLock's commands once vanilla has built its dispatcher. */
@Mixin(Commands.class)
abstract class CommandsMixin {
  @Inject(method = "<init>", at = @At("TAIL"))
  private void minelock$registerCommands(
      Commands.CommandSelection selection, CommandBuildContext context, CallbackInfo ci) {
    CourseCommand.register(((Commands) (Object) this).getDispatcher());
  }
}
