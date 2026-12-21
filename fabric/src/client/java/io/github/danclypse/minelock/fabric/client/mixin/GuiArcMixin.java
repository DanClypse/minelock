package io.github.danclypse.minelock.fabric.client.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.platform.Window;
import io.github.danclypse.minelock.fabric.client.hud.StaminaArc;
import io.github.danclypse.minelock.fabric.client.movement.MineLockClientConnection;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The stamina arc in vanilla's HUD, while the connection's mechanics are on. H-31 adds it after the
 * crosshair; H-40 moves the attack indicator below it while the indicator would touch it.
 */
@Mixin(Gui.class)
abstract class GuiArcMixin {
  @Shadow @Final private Minecraft minecraft;

  // H-31: after the crosshair, inside vanilla's check that the GUI is not hidden.
  @Inject(
      method = "extractRenderState",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/client/gui/Gui;extractCrosshair(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/client/DeltaTracker;)V",
              shift = At.Shift.AFTER))
  private void minelock$arc(GuiGraphicsExtractor graphics, DeltaTracker delta, CallbackInfo ci) {
    StaminaArc arc = minelock$shownArc();
    if (arc != null) {
      Window window = minecraft.getWindow();
      arc.extract(
          graphics,
          ((GuiGraphicsExtractorAccessor) graphics).minelock$guiRenderState(),
          window.getHeight(),
          window.getGuiScale());
    }
  }

  // H-40: the row both of vanilla's attack indicator sprites are drawn from.
  @ModifyVariable(method = "extractCrosshair", at = @At("STORE"), name = "y")
  private int minelock$attackIndicatorY(
      int y,
      GuiGraphicsExtractor graphics,
      @Local(name = "renderMaxAttackIndicator") boolean fullSprite) {
    StaminaArc arc = minelock$shownArc();
    if (arc == null) {
      return y;
    }
    Window window = minecraft.getWindow();
    return arc.attackIndicatorY(
        y,
        fullSprite,
        graphics.guiWidth(),
        graphics.guiHeight(),
        window.getHeight(),
        window.getGuiScale());
  }

  @Unique
  private @Nullable StaminaArc minelock$shownArc() {
    if (!(minecraft.getConnection() instanceof MineLockClientConnection connection)) {
      return null;
    }
    var session = connection.minelock$session();
    return session.mechanicsOn() ? session.arc() : null;
  }
}
