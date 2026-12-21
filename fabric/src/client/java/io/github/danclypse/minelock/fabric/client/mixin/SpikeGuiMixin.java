package io.github.danclypse.minelock.fabric.client.mixin;

import io.github.danclypse.minelock.fabric.client.spike.SpikeArcElement;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** H-31 for spike 54: add the arc after the crosshair. */
@Mixin(Gui.class)
abstract class SpikeGuiMixin {
  @Inject(
      method = "extractRenderState",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/client/gui/Gui;extractCrosshair(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/client/DeltaTracker;)V",
              shift = At.Shift.AFTER))
  private void minelock$arc(GuiGraphicsExtractor graphics, DeltaTracker delta, CallbackInfo ci) {
    var window = net.minecraft.client.Minecraft.getInstance().getWindow();
    SpikeArcElement.INSTANCE.place(
        graphics.guiWidth(),
        graphics.guiHeight(),
        graphics.pose(),
        window.getHeight(),
        window.getGuiScale());
    ((SpikeGuiGraphicsAccessor) graphics)
        .minelock$guiRenderState()
        .addGuiElement(SpikeArcElement.INSTANCE);
  }
}
