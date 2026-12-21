package io.github.danclypse.minelock.fabric.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.danclypse.minelock.fabric.spike.SpikeState;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Spike 52: the design's hooks H-11 to H-15 on {@link LivingEntity}; throwaway. */
@Mixin(LivingEntity.class)
abstract class SpikeTravelMixin {
  private boolean minelock$predicted() {
    return (Object) this instanceof Player player && player.isLocalPlayer();
  }

  // H-11: set velocity for the tick at the head of travel.
  @Inject(method = "travel", at = @At("HEAD"))
  private void minelock$setVelocity(Vec3 input, CallbackInfo ci) {
    SpikeState.dashThisTick = false;
    SpikeState.gravityOffThisTick = false;
    if (!minelock$predicted()) {
      return;
    }
    LivingEntity self = (LivingEntity) (Object) this;
    if (SpikeState.dashTicks > 0) {
      SpikeState.dashTicks--;
      SpikeState.dashThisTick = true;
      Vec3 v = self.getDeltaMovement();
      self.setDeltaMovement(SpikeState.dashX, v.y, SpikeState.dashZ);
    }
    if (SpikeState.gravityOffTicks > 0) {
      SpikeState.gravityOffTicks--;
      SpikeState.gravityOffThisTick = true;
    }
  }

  // H-12: no input acceleration during a set velocity.
  @ModifyExpressionValue(
      method = "handleRelativeFrictionAndCalculateMovement",
      at =
          @At(
              value = "INVOKE",
              target = "Lnet/minecraft/world/entity/LivingEntity;getFrictionInfluencedSpeed(F)F"))
  private float minelock$inputAcceleration(float original) {
    return minelock$predicted() && SpikeState.dashThisTick ? 0.0F : original;
  }

  // H-13: horizontal decay, read from the unscaled movement that travelInAir holds.
  @WrapOperation(
      method = "travelInAir",
      at =
          @At(
              value = "INVOKE",
              target = "Lnet/minecraft/world/entity/LivingEntity;setDeltaMovement(DDD)V"))
  private void minelock$decay(
      LivingEntity self, double x, double y, double z, Operation<Void> original) {
    if (minelock$predicted()) {
      Vec3 moved = self.getDeltaMovement();
      if (SpikeState.dashThisTick) {
        original.call(self, moved.x, y, moved.z);
        return;
      }
      if (SpikeState.airDrag && !self.onGround()) {
        original.call(self, moved.x * SpikeState.AIR_DRAG, y, moved.z * SpikeState.AIR_DRAG);
        return;
      }
    }
    original.call(self, x, y, z);
  }

  // H-14: gravity off while an air dash holds altitude.
  @ModifyReturnValue(method = "getEffectiveGravity", at = @At("RETURN"))
  private double minelock$gravity(double original) {
    return minelock$predicted() && SpikeState.gravityOffThisTick ? 0.0 : original;
  }

  // H-15: drop vanilla's sprint jump boost.
  @WrapOperation(
      method = "jumpFromGround",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/world/entity/LivingEntity;addDeltaMovement(Lnet/minecraft/world/phys/Vec3;)V"))
  private void minelock$sprintBoost(LivingEntity self, Vec3 delta, Operation<Void> original) {
    if (minelock$predicted() && SpikeState.noSprintBoost) {
      return;
    }
    original.call(self, delta);
  }
}
