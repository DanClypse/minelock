# Movement tick

The order of effects in one client tick while MineLock's mechanics are on: input, the action decision, vanilla's jump, then vanilla's `travel` with MineLock's hooks. Entry point: `LocalPlayer.tick`. Hook ids are those in `docs/DESIGN.md`.

```mermaid
flowchart TD
  start([LocalPlayer.tick]) --> inputTick[KeyboardInput.tick]
  inputTick --> sprint[vanilla sprint and elytra logic]
  sprint --> suspended{vanilla state owns movement?}
  suspended -->|yes| vanillaTravel[vanilla travel only]
  suspended -->|no| controller[ClientMovementController.tick]
  controller --> decide{action allowed?}
  decide -->|yes| apply[set velocity, queue action payload]
  decide -->|no| failed[failed action feedback]
  apply --> jumpFromGround[vanilla jumpFromGround]
  failed --> jumpFromGround
  jumpFromGround --> travelHead[travel head: set velocities]
  travelHead --> moveRelative[moveRelative with MineLock acceleration]
  moveRelative --> move[Entity.move: collide, step]
  move --> decay[gravity, then MineLock decay]
  decay --> sendPosition[sendPosition, tick end packet]
  vanillaTravel --> sendPosition
  sendPosition --> done([tick ends])
```

| Node           | Code                                                                                                                                                      |
| -------------- | --------------------------------------------------------------------------------------------------------------------------------------------------------- |
| inputTick      | `KeyboardInput.tick`, H-09 sets the sprint flag                                                                                                           |
| sprint         | `LocalPlayer.aiStep`: `canStartSprinting`, `shouldStopRunSprinting` (H-10), `tryToStartFallFlying` only when the jump press is no wall or air jump (H-39) |
| suspended      | `MovementCore` `Suspended` state: elytra, fluids, riding, climbables, creative flight                                                                     |
| controller     | H-08, before `super.aiStep()` in `LocalPlayer.aiStep`                                                                                                     |
| decide         | `MovementCore`: state, timers, stamina, counters, `WorldProbe` queries                                                                                    |
| apply          | `ClientMovementController`: velocity, sounds, particles, `minelock:m` action payload                                                                      |
| failed         | `StaminaArc` failed action state, label                                                                                                                   |
| jumpFromGround | `LivingEntity.jumpFromGround`, H-15 removes the sprint boost                                                                                              |
| travelHead     | `LivingEntity.travel`, H-11                                                                                                                               |
| moveRelative   | `LivingEntity.handleRelativeFrictionAndCalculateMovement`, H-12 on `getFrictionInfluencedSpeed`                                                           |
| move           | `Entity.move`, vanilla collision and step; H-16 while sliding                                                                                             |
| decay          | H-14 `getEffectiveGravity`, H-13 both final `setDeltaMovement` calls of `travelInAir`                                                                     |
| sendPosition   | `LocalPlayer.sendPosition`, then `ServerboundClientTickEndPacket` from `Minecraft.tick`                                                                   |
