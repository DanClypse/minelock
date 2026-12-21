package io.github.danclypse.minelock.fabric.client.mixin;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** H-32 for spike 54: the extractor's render state. */
@Mixin(GuiGraphicsExtractor.class)
public interface SpikeGuiGraphicsAccessor {
  /**
   * Gives the render state the extractor fills.
   *
   * @return The GUI render state of this frame.
   */
  @Accessor("guiRenderState")
  GuiRenderState minelock$guiRenderState();
}
