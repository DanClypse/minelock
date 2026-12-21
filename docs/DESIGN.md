# MineLock design

How MineLock is built to meet `docs/SPEC.md`. Class and method names are Mojang's, from the decompiled Minecraft 26.1.2 sources (unobfuscated), Fabric Loader 0.20.1 and the MixinExtras 0.5.5 that Fabric Loader nests. Numbers come from `docs/PARITY.md` through the conversion rules in [Movement model](#movement-model).

## Overview

The client predicts every move: when a key is pressed, the movement core decides the action, changes the player's velocity at once and sends a small action payload to the server. The server runs the same core in lockstep with the client's ticks, accepts or refuses each action, spends stamina and resets fall distance, and corrects the client when they disagree. Vanilla still moves the player through blocks, checks movement and syncs positions to other players: MineLock changes velocity, gravity and friction through narrow hooks inside vanilla's `travel`. The camera, crosshair and stamina arc are client only.

```mermaid
flowchart LR
  subgraph client [Client]
    keys[keys] --> controller[ClientMovementController]
    controller --> core[MovementCore]
    core --> travel[vanilla travel hooks]
    core --> arc[StaminaArc]
    camera[ShoulderCamera] --> pick[crosshair pick]
  end
  subgraph server [Server]
    validator[ActionValidator] --> core2[MovementCore]
    validator --> effects[stamina, fall distance, sounds]
    envelope[SpeedEnvelope]
  end
  controller -->|action payload| validator
  travel -->|vanilla move packets| envelope
  validator -->|settings, correction| controller
```

## Ground truth

What MineLock relies on in Minecraft 26.1.2, confirmed in the decompiled sources.

### Player movement and input

- `KeyboardInput.tick` builds a new `Input` record each tick from the key mappings: `forward`, `backward`, `left`, `right`, `jump`, `shift`, `sprint`. The sprint flag reads `options.keySprint.isDown()`.
- `LocalPlayer.tick` calls `super.tick` (which runs `aiStep`), then sends `ServerboundPlayerInputPacket` when the `Input` changed, then `sendPosition` (the move packet).
- `LocalPlayer.aiStep` calls `input.tick()`, computes `crouching`, scales input by `Attributes.SNEAKING_SPEED` in `modifyInput`, runs the sprint logic (`canStartSprinting`, `shouldStopRunSprinting`, both private and both requiring `hasForwardImpulse`), starts elytra flight when `input.keyPresses.jump()` is pressed, not held over from the last tick, not on a climbable, and `Player.tryToStartFallFlying()` succeeds (then it sends `ServerboundPlayerCommandPacket` `START_FALL_FLYING`, which the server answers with its own `tryToStartFallFlying`), and ends with `super.aiStep()`.
- `LivingEntity.aiStep` jumps through `jumpFromGround` when jumping on the ground with `noJumpDelay` at 0 (it sets `noJumpDelay` to 10), then calls `travel(Vec3)`.
- `Player.travel` handles swimming and creative flight, then `LivingEntity.travel` dispatches to `travelInFluid`, `travelFallFlying` or the private `travelInAir`.
- `travelInAir` takes `friction = blockFriction * 0.91` (1.0 in the air, 0.546 on most blocks), calls the private `handleRelativeFrictionAndCalculateMovement`, which calls `moveRelative(getFrictionInfluencedSpeed(blockFriction), input)` and `move` and returns `getDeltaMovement()`, applies `getEffectiveGravity()`, and ends with one of two `setDeltaMovement(double, double, double)` calls: `(x, y, z)` when `shouldDiscardFriction()`, else `(x * friction, y * 0.98, z * friction)`. Before either call, `getDeltaMovement()` still holds the horizontal speed before friction. `getFrictionInfluencedSpeed` (private) is `speed * 0.216 / f³` on the ground and `getFlyingSpeed()` in the air, which `Player` overrides to 0.02, or 0.026 when sprinting.
- `LivingEntity.aiStep` calls `travel` only while `canSimulateMovement()`, which is `isLocalInstanceAuthoritative()`. `Player.isClientAuthoritative()` is true, so on the server a player never runs `travel`; on the client only the local player does (`Player.isLocalPlayer()`).
- `LivingEntity.jumpFromGround` sets vertical speed to `max(getJumpPower(), vy)` (0.42 by default) and, when sprinting, adds 0.2 in the facing direction through `addDeltaMovement`.
- Attributes for the player: `MOVEMENT_SPEED` 0.1, `JUMP_STRENGTH` 0.42, `GRAVITY` 0.08, `STEP_HEIGHT` 0.6, `SNEAKING_SPEED` 0.3, `FALL_DAMAGE_MULTIPLIER`, `SAFE_FALL_DISTANCE`, all synced to the client. Sprinting adds a modifier of +0.3 `ADD_MULTIPLIED_TOTAL` to `MOVEMENT_SPEED`.

### Collision, step and pose

- `Entity.move` collides with step up to `STEP_HEIGHT`, applies `maybeBackOffFromEdge` (which stops at edges while `Player.isStayingOnGroundSurface()`, that is while the shift key is down), then `checkFallDamage`, which adds falling distance and resets it on the ground.
- `Entity.moveRelative` and `getInputVector` turn input into velocity. Queries: `CollisionGetter.noCollision`, `getBlockCollisions`, `findFreePosition`, and `VoxelShape.closestPointTo`.
- `Player.updatePlayerPose` takes `getDesiredPose`, which is `CROUCHING` while `isShiftKeyDown`. Sizes come from `Avatar`: standing 0.6 by 1.8, crouching 1.5 high, swimming 0.6 by 0.6.

### Server movement checks

- `ServerGamePacketListenerImpl.handleMovePlayer` refuses a move ("moved too quickly") when the squared distance minus the squared expected velocity exceeds 100 per packet (300 while fall flying), except for the singleplayer owner or when the game rule allows it. It moves the server player with `MoverType.PLAYER` and refuses a result more than 0.0625 squared away from the client's ("moved wrongly"; the comparison sets the vertical difference to 0, so only the horizontal one counts) unless the player is in creative or spectator mode or in the grace after an impulse (`applyPostImpulseGraceTime`).
- When the player leaves the ground upward it calls `player.jumpFromGround()` (for hunger), and `resetFallDistance()` whenever the player moves upward. It trusts the client's `onGround` flag (`setOnGroundWithMovement`), then calls `doCheckFallDamage`.
- `tick()` runs `player.doTick()` and kicks a player who floats with no block around for more than `getMaximumFlyingTicks` (80 at gravity 0.08), counting while the vertical move is above -0.03125.
- `teleport(...)` sends `ClientboundPlayerPositionPacket` and waits for its acknowledgement.
- `handleClientTickEnd(ServerboundClientTickEndPacket)`: the client sends one at the end of every `Minecraft.tick` while the game is not paused.
- `ServerPlayer.checkMovementStatistics` adds 0.1 exhaustion per meter sprinted on the ground; `ServerPlayer.jumpFromGround` adds 0.2 when sprinting, 0.05 otherwise. `Player.causeFallDamage` returns false while the player may fly.
- `PlayerList.respawn` creates a new `ServerPlayer` on death and on leaving the End; `ServerPlayer.restoreFrom` copies data from the old one.

### Camera and crosshair

- `Camera.update` calls `alignWithEntity(partialTicks)`, which, when detached, calls `move(-getMaxZoom(distance), 0, 0)`; `move(forwards, up, right)` takes all three axes. `getMaxZoom` (private) clips 8 jittered rays with `ClipContext.Block.VISUAL`.
- `CameraType` is `FIRST_PERSON`, `THIRD_PERSON_BACK`, `THIRD_PERSON_FRONT`; `Minecraft.handleKeybinds` calls `options.getCameraType().cycle()`.
- `Camera.tickFov` uses `AbstractClientPlayer.getFieldOfViewModifier`, which widens the view by the ratio of `MOVEMENT_SPEED` to walking speed, so sprinting widens it.
- `Minecraft.pick` sets `hitResult` from `LocalPlayer.raycastHitResult(float, Entity)`, which calls the private static `pick`: a block clip and `ProjectileUtil.getEntityHitResult`, both from the eye along the view vector, limited by the block and entity interaction ranges.
- `MultiPlayerGameMode.useItem` sends `ServerboundUseItemPacket(hand, sequence, yRot, xRot)`, and the server uses that rotation.
- `LivingEntityRenderer.submit` draws a body as translucent (color `654311423`, about 15% alpha) when `isBodyVisible(state)` is false and the entity is not invisible to the player.

### Keys

- `KeyMapping.ALL` holds every mapping by name; `KeyMapping.Category.register(Identifier)` is public.
- `Options.keyMappings` is a public final array built in a field initializer; the `Options` constructor calls `load()` last, and `load` and `save` store `key_<name>`. Sneak (`keyShift`) is a `ToggleKeyMapping` on key 340 (Left Shift); sprint (`keySprint`) is one on 341 (Left Ctrl), toggled by the `toggleSprint` option.
- `KeyboardHandler.keyPress` calls `KeyMapping.set(key, true)` and then `KeyMapping.click(key)` on every press, and `MouseHandler` does the same for buttons, so `consumeClick()` counts each press in Hold and Toggle mode alike; with Toggle, `ToggleKeyMapping.setDown` flips `isDown()` on each press. Nothing in vanilla consumes `keySprint` clicks (`KeyboardInput.tick` reads only `isDown()`), and `ToggleKeyMapping.release` calls `reset()`, which leaves `clickCount` alone, so presses nobody consumes pile up.
- `KeyMapping.isDefault()` compares the key with `getDefaultKey()`. `KeyBindsScreen` changes a key with `setKey`, then `KeyMapping.resetMapping()` rebuilds the lookup by key, and `Options.save()` writes `key_<name>`.

### Custom payloads

- `ServerboundCustomPayloadPacket.STREAM_CODEC` and `ClientboundCustomPayloadPacket.GAMEPLAY_STREAM_CODEC` use `CustomPacketPayload.codec(fallback, [BrandPayload])`. Unknown ids go to the fallback `DiscardedPayload.codec(id, max)`, with a limit of 32767 bytes serverbound and 1048576 clientbound. The dispatch asks the fallback again for every packet it encodes or decodes, so H-18 returns one shared codec and allocates nothing per packet.
- `ServerGamePacketListenerImpl.handleCustomPayload` is empty and does not switch threads; `handleMovePlayer` and `handleClientTickEnd` switch with `PacketUtils.ensureRunningOnSameThread(packet, this, player.level())`. `ClientCommonPacketListenerImpl.handleCustomPayload` drops a `DiscardedPayload` silently, otherwise switches to the main thread and calls `ClientPacketListener.handleCustomPayload(CustomPacketPayload)`, which logs an unknown payload. `PacketUtils.ensureRunningOnSameThread` schedules a packet on the main thread in arrival order.
- Without Fabric API nothing registers payload types, language files or sounds for mods.

### HUD rendering

- `Gui.extractRenderState(GuiGraphicsExtractor, DeltaTracker)` calls `extractCrosshair`, which draws only when `getCameraType().isFirstPerson()`, then `extractHotbarAndDecorations`.
- `GuiGraphicsExtractor` keeps its `guiRenderState` private. A `GuiElementRenderState` supplies `buildVertices(VertexConsumer)`, `pipeline()`, `textureSetup()`, `scissorArea()` and `bounds()`; `ColoredRectangleRenderState` shows the pattern: `addVertexWith2DPose(pose, x, y).setColor(...)` with float coordinates, `RenderPipelines.GUI`, `TextureSetup.noTexture()`.
- `GuiRenderState.addGuiElement` drops an element whose `bounds()` is null. `GuiRenderer.addElementToMesh` calls `buildVertices` on the render thread for each frame's elements. `RenderPipelines.GUI` takes `POSITION_COLOR` quads, culls back faces and has no antialiasing: a quad drawn with the opposite winding to `ColoredRectangleRenderState`'s (top left, bottom left, bottom right, top right) does not show. `VertexConsumer.addVertexWith2DPose` allocates a `Vector2f` per vertex.
- `Gui.extractCrosshair` draws the 15 pixel crosshair at `(guiWidth - 15) / 2` and, with the attack indicator on the crosshair, its 16 by 4 bar from 9 to 13 GUI pixels below the crosshair's center, or the 16 by 16 full indicator sprite, both from one local `y = guiHeight() / 2 - 7 + 16`.
- `Minecraft.getWindow()` gives `getHeight()` in screen pixels and `getGuiScale()`; a GUI pixel is `getGuiScale()` screen pixels.

### Resources, screens and commands

- `Minecraft`'s constructor builds `new PackRepository(clientPackSource, downloadedPacks, directoryPacks)`. `Pack`'s public constructor takes a `PackLocationInfo`, a `Pack.ResourcesSupplier`, a `Pack.Metadata` and a `PackSelectionConfig`; `PackRepository.rebuildSelected` adds every required pack to the selection. A `RepositorySource` adds packs through `loadPacks(Consumer<Pack>)`; `Pack.readMetaAndCreate(PackLocationInfo, ResourcesSupplier, PackType, PackSelectionConfig)` with `required` true is always selected. `PathPackResources` serves a folder or a jar path.
- `OptionsScreen.init` fills a `GridLayout.RowHelper` before `layout.addToContents(gridLayout)`.
- `Minecraft.onGameLoadFinished` runs once per game start: `buildInitialScreens` passes a list to the private `addInitialScreens(List<Function<Runnable, Screen>>)`, which adds the accessibility onboarding and ban notices; each function gets the `Runnable` that shows the next screen, and the last leads to the `TitleScreen` or to quick play. `onGameLoadFinished` shows the first screen, then calls `options.save()`.
- `Commands(CommandSelection, CommandBuildContext)` builds the private `dispatcher` in its constructor.

## Hooks

Every place MineLock enters Minecraft. Order of preference: an entrypoint or public API, then an attribute modifier, then the smallest MixinExtras mixin; one mixin class per feature, every injection `required`. Side: C client, S server, B both.

| Id   | Side | Target                                                                                                              | Kind                                                      | Purpose                                                                                                       | REQ                          |
| ---- | ---- | ------------------------------------------------------------------------------------------------------------------- | --------------------------------------------------------- | ------------------------------------------------------------------------------------------------------------- | ---------------------------- |
| H-01 | B    | `ModInitializer.onInitialize` in `MineLockFabric`                                                                   | entrypoint                                                | load server config, payload codec, course command                                                             | REQ-CFG-01                   |
| H-02 | C    | `ClientModInitializer.onInitializeClient` in `MineLockFabricClient`                                                 | entrypoint                                                | load client config, key category                                                                              | REQ-CFG-01                   |
| H-03 | C    | `modmenu` entrypoint (`ModMenuApi`, compile only)                                                                   | optional entrypoint                                       | config screen from Mod Menu                                                                                   | AC-115                       |
| H-04 | S    | `AttributeInstance.addOrUpdateTransientModifier` on `SNEAKING_SPEED`                                                | attribute modifier                                        | crouch at 70% of walking (+0.4 `ADD_VALUE`)                                                                   | AC-06                        |
| H-05 | S    | `AttributeInstance.addOrUpdateTransientModifier` on `FALL_DAMAGE_MULTIPLIER`                                        | attribute modifier                                        | `fallDamage` `none` (-1 `ADD_MULTIPLIED_TOTAL`)                                                               | AC-40                        |
| H-06 | S    | `ServerPlayer.resetFallDistance`, `ServerGamePacketListenerImpl.teleport`, `ServerLevel.playSound`, `sendParticles` | public API                                                | air dash fall reset, corrections, feedback for other players                                                  | AC-39, AC-110, AC-103        |
| H-07 | B    | `FabricLoader.isModLoaded`                                                                                          | loader API                                                | detect camera and movement mods                                                                               | AC-97                        |
| H-08 | C    | `LocalPlayer.aiStep`, before the call to `super.aiStep()`                                                           | `@Inject`                                                 | run `ClientMovementController` after input, sprint and elytra logic, before physics; drain sprint key presses | REQ-DASH-01 and all movement |
| H-09 | C    | `KeyboardInput.tick`, `keySprint.isDown()`                                                                          | `@ModifyExpressionValue`                                  | automatic sprint while mechanics are on; vanilla's sprint otherwise                                           | AC-01, AC-108                |
| H-10 | C    | `LocalPlayer.canStartSprinting`, `shouldStopRunSprinting`                                                           | `@ModifyReturnValue`                                      | sprint in any direction of input                                                                              | AC-01                        |
| H-11 | B    | `LivingEntity.travel`, head                                                                                         | `@Inject`                                                 | apply set velocities (dash, mantle path, slope push) for the tick                                             | REQ-DASH-01, REQ-MANTLE-01   |
| H-12 | B    | `LivingEntity.handleRelativeFrictionAndCalculateMovement`, `getFrictionInfluencedSpeed` result                      | `@ModifyExpressionValue`                                  | input acceleration: air strafe, none during a dash or mantle, low during a slide                              | REQ-AIR-01, REQ-SLIDE-02     |
| H-13 | B    | `LivingEntity.travelInAir`, both final `setDeltaMovement(double, double, double)` calls                             | `@WrapOperation`                                          | MineLock horizontal decay: air drag, slide friction, constant dash                                            | AC-127, AC-44                |
| H-14 | B    | `LivingEntity.getEffectiveGravity`                                                                                  | `@ModifyReturnValue`                                      | no gravity while an air dash holds altitude or during a mantle                                                | AC-20, AC-52                 |
| H-15 | B    | `LivingEntity.jumpFromGround`, `addDeltaMovement`                                                                   | `@WrapOperation`                                          | drop the sprint jump boost while mechanics are on (D-06)                                                      | AC-70                        |
| H-16 | B    | `Player.isStayingOnGroundSurface`                                                                                   | `@ModifyReturnValue`                                      | no edge stop while sliding, on the client and in the server's re-run of the move                              | REQ-SLIDE-02                 |
| H-17 | S    | `ServerPlayer.checkMovementStatistics`, `causeFoodExhaustion`                                                       | `@WrapOperation`                                          | `sprintHunger` false                                                                                          | AC-05                        |
| H-18 | B    | `DiscardedPayload.codec(Identifier, int)`, head                                                                     | `@Inject` cancellable                                     | return MineLock's codec for `minelock:m`                                                                      | REQ-MP-01                    |
| H-19 | S    | `ServerGamePacketListenerImpl.handleCustomPayload`, head                                                            | `@Inject`                                                 | dispatch MineLock payloads on the server thread                                                               | AC-110                       |
| H-20 | C    | `ClientPacketListener.handleCustomPayload(CustomPacketPayload)`, head                                               | `@Inject` cancellable                                     | dispatch MineLock payloads on the client                                                                      | AC-112                       |
| H-21 | S    | `ServerGamePacketListenerImpl.handleClientTickEnd`, tail                                                            | `@Inject`                                                 | advance the server's copy of the client's tick                                                                | AC-111                       |
| H-22 | S    | `ServerGamePacketListenerImpl.handleMovePlayer`, after the move is accepted                                         | `@Inject`                                                 | speed envelope                                                                                                | AC-110                       |
| H-23 | C    | `ClientPacketListener.handleLogin`, tail                                                                            | `@Inject`                                                 | send hello                                                                                                    | AC-108                       |
| H-24 | C    | `Minecraft.handleKeybinds`, `CameraType.cycle()`                                                                    | `@WrapOperation`                                          | over the shoulder in the perspective cycle                                                                    | AC-96                        |
| H-25 | C    | `Camera.alignWithEntity`, `move(...)`                                                                               | `@WrapOperation`                                          | shoulder offset, collision and smoothing                                                                      | AC-90 to AC-92, AC-95        |
| H-26 | C    | `LocalPlayer.raycastHitResult`                                                                                      | `@WrapMethod`                                             | crosshair target from the eyes toward the aim point                                                           | AC-93                        |
| H-27 | C    | `MultiPlayerGameMode.useItem`, `ServerboundUseItemPacket` rotation                                                  | `@ModifyArgs`                                             | thrown items go toward the aim point                                                                          | AC-93                        |
| H-28 | C    | `LivingEntityRenderer.submit`, `isBodyVisible(state)`                                                               | `@ModifyExpressionValue`                                  | fade the player when the camera is close                                                                      | AC-94                        |
| H-29 | C    | `AbstractClientPlayer.getFieldOfViewModifier`, `MOVEMENT_SPEED` value                                               | `@ModifyExpressionValue`                                  | no FOV change from automatic sprint or MineLock moves                                                         | AC-129, AC-119               |
| H-30 | C    | `Gui.extractCrosshair`, `isFirstPerson()`                                                                           | `@ModifyExpressionValue`                                  | draw the crosshair in the shoulder view                                                                       | AC-76                        |
| H-31 | C    | `Gui.extractRenderState`, after `extractCrosshair`                                                                  | `@Inject`                                                 | draw the arc and the failed action label                                                                      | REQ-HUD-01 to REQ-HUD-04     |
| H-32 | C    | `GuiGraphicsExtractor.guiRenderState`                                                                               | `@Accessor`                                               | add the arc's render element                                                                                  | AC-73                        |
| H-33 | C    | `Options.load`, head                                                                                                | `@Inject` with an `@Mutable` `@Accessor` on `keyMappings` | append `key.minelock.swap_shoulder` before vanilla reads saved keys                                           | AC-101                       |
| H-34 | C    | `Minecraft.<init>`, the `PackRepository` constructor's sources                                                      | `@ModifyArg`                                              | required built in resource pack (language, sounds)                                                            | AC-125                       |
| H-35 | C    | `OptionsScreen.init`, before `layout.addToContents`                                                                 | `@Inject` with `@Local RowHelper`                         | config screen button                                                                                          | AC-115                       |
| H-36 | S    | `Commands.<init>`, tail                                                                                             | `@Inject`                                                 | `/minelock course`                                                                                            | D-16                         |
| H-37 | S    | `ServerGamePacketListenerImpl.aboveGroundTickCount`                                                                 | `@Accessor`                                               | reset the floating count when an air action is accepted                                                       | AC-24, AC-36                 |
| H-38 | S    | `PlayerList.respawn`, tail; `ServerPlayer.teleport(TeleportTransition)` to another level, tail                      | `@Inject`                                                 | restart the session's state and send a correction                                                             | AC-07, AC-110                |
| H-39 | C    | `LocalPlayer.aiStep`, the call to `Player.tryToStartFallFlying()`                                                   | `@WrapOperation`                                          | no elytra flight while the jump press is an air jump or a wall jump                                           | AC-132                       |
| H-40 | C    | `Gui.extractCrosshair`, the store of the attack indicator's `y`                                                     | `@ModifyVariable`                                         | move the attack indicator below the arc while it would touch it                                               | AC-136                       |
| H-41 | C    | `Minecraft.addInitialScreens`, return                                                                               | `@Inject`                                                 | the key layout offer before the title screen                                                                  | AC-99                        |

Hooks H-11 to H-15 sit in common code but act only on a player whose movement is predicted, the local player (`Player.isLocalPlayer()`); server players never run `travel`, so they run no MineLock velocity code (D-01). H-13 takes the horizontal speed before friction from `getDeltaMovement()` and replaces the decay; the vertical argument passes through. H-15 also sees the server's own `jumpFromGround` call in `handleMovePlayer`, where it only changes the server's `getDeltaMovement()`, the expected distance of the speed check. H-16 acts on both sides: `handleMovePlayer` re-runs each move with `MoverType.PLAYER`, which `Player.maybeBackOffFromEdge` covers, and the server knows the shift key from `handlePlayerInput`, so on the server H-16 answers from its copy of the client's state, and a slide goes over an edge on both sides. The test mod `minelock-test` adds one test only mixin: a latency injector on `Connection.send` for RISK-01.

## Modules

| Module                           | Responsibility                                                                                                                                                                             | Depends on                    |
| -------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------ | ----------------------------- |
| `common` `core`                  | `MovementCore`: states, timers, stamina, action rules and the velocity math, on plain doubles. No Minecraft class.                                                                         | nothing                       |
| `common` `core.validate`         | `ActionValidator` and `SpeedEnvelope`: the server's lockstep checks                                                                                                                        | `core`                        |
| `common` `config`                | config model, defaults, ranges, clamping, locks, JSON mapping                                                                                                                              | Gson (shipped with Minecraft) |
| `common` `net`                   | payload formats: encode and decode on a byte buffer interface                                                                                                                              | `core`, `config`              |
| `common` `hud`                   | arc geometry and state animation (angles, radii, colors, timings), as numbers                                                                                                              | `core`                        |
| `common` `camera`                | shoulder offset by FOV, smoothing filter                                                                                                                                                   | nothing                       |
| `common` `platform`              | interfaces the core calls for world queries (`WorldProbe`: ground, wall, ledge, slope)                                                                                                     | nothing                       |
| `fabric` main `compat/mc`        | adapters from Minecraft to `common`: `WorldProbe` on `CollisionGetter`, buffers on `FriendlyByteBuf`, attribute modifiers                                                                  | Minecraft, `common`           |
| `fabric` main `server`           | session per connection, validation, stamina spend, fall reset, attributes, sounds and particles for other players                                                                          | `compat/mc`, `core.validate`  |
| `fabric` main `course`           | builds the movement course; used by `/minelock course` and the game tests                                                                                                                  | Minecraft                     |
| `fabric` main `mixin`            | H-11 to H-19, H-21, H-22, H-36 to H-38                                                                                                                                                     | `server`, `compat/mc`         |
| `fabric` client `movement`       | `MineLockClientSession` per connection (handshake, settings, mechanics on or off); `ClientMovementController`: keys to core, prediction, payloads, corrections, local sounds and particles | `core`, `net`, `compat/mc`    |
| `fabric` client `camera`         | `ShoulderCamera`: cycle, offset, collision, smoothing, aim point, fade                                                                                                                     | `common` `camera`             |
| `fabric` client `hud`            | `StaminaArc` render element, failed action label, layout against vanilla HUD                                                                                                               | `common` `hud`                |
| `fabric` client `config`, `keys` | config screen, Mod Menu entry, the shoulder swap key and the key layout offer                                                                                                              | `config`                      |
| `fabric` client `mixin`          | H-08 to H-10, H-20, H-23 to H-35, H-39 to H-41                                                                                                                                             | the client packages           |
| `fabric` `gametest`              | `minelock-test`: server and client game tests, latency injector, screenshots                                                                                                               | Fabric API (test only)        |

`common` compiles against Gson as `compileOnly` and has no other dependency, so `MovementCore` and `ActionValidator` run in plain JUnit tests and later loaders reuse them.

## Data

### Per player state

`MovementState` is one mutable object per player, allocated at join and reused every tick: state id, ticks in state, stamina (double), wall jump slow timers (2), air jumps and air dashes used, down dash used, coyote ticks, jump gap ticks, low friction ticks and the slide's start kind, wall jump fatigue ticks and sideways lock ticks, fluid grace ticks, dash direction and tick, last client tick. The client keeps it on `ClientMovementController`; the server keeps a copy for each MineLock session. On respawn and on a change of dimension (H-38), the server restarts its copy (full stamina, counters cleared, state from the ground under the player) and sends a correction, and the client restarts from it, whichever player objects the game rebuilt. The session (handshake, settings, client tick count) lives on the connection and survives.

### Config files

`config/minelock-client.json` and `config/minelock-server.json`, keys as in the spec's config matrix, written with Gson on first start. A missing key takes its default, a value out of range is clamped and logged, an unknown key is kept and logged. The server's `locks` lists client keys it forces.

### Payloads

One channel, `minelock:m`, protocol version 1. Each payload starts with a type byte.

| Type | Name       | Direction | Fields                                                                                                                                                                      | Size                  |
| ---- | ---------- | --------- | --------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | --------------------- |
| 0    | hello      | both      | protocol (varint); a server answers a hello at another protocol with its own; this layout never changes                                                                     | 14 bytes in all       |
| 1    | settings   | S to C    | protocol, every server key and locked client key, in a fixed order                                                                                                          | 86 bytes in all, once |
| 2    | action     | C to S    | client tick (varint), action (byte: every action, and every slide or mantle start and end), direction yaw (short, 1/65536 turns), flags (byte: crouch, jump, sideways sign) | 22 bytes in all       |
| 3    | correction | S to C    | client tick (varint), stamina (double), state id (byte: ground or dash), dash tick (varint), dash direction x and z (doubles); later states add fields with a new protocol  | about 42 bytes, rare  |

"In all" counts the packet id and the channel name (12 bytes); the settings size is for a server with no locks, and each lock adds its key index and value. Moves, poses and positions stay in vanilla packets.

### Contracts

Breaking when changed (`!` in the commit): the config keys and their meaning, the channel name and payload layouts (a change raises the protocol number), the key mapping id `key.minelock.swap_shoulder` and the category `minelock:minelock`, the translation keys under `minelock.`, and the command `/minelock course`.

## Runtime

### Threads

Movement runs on the client's main thread inside `LocalPlayer.tick` and on the server thread. Payloads arrive on the network thread: H-19 schedules them with `PacketUtils.ensureRunningOnSameThread(packet, this, player.level())`, the same call and executor as vanilla's move and tick end packets, which keeps them in arrival order with those packets from the same client. On the client, `ClientCommonPacketListenerImpl.handleCustomPayload` moves to the main thread before H-20 runs. Rendering reads `MovementState` through values the tick copies into a small render snapshot, so a frame never sees a half updated state.

### Session and handshake

See [Session handshake](flows/session-handshake.md). Mechanics are off from join until the server's settings arrive. A vanilla server drops the hello as a `DiscardedPayload`, so the client stays off, the sprint key (MineLock's dash key) sprints as in vanilla and the camera stays available (AC-108). A vanilla client never sends hello, so the server never marks it and treats it as vanilla (AC-109). A protocol mismatch leaves mechanics off and logs one line on each side: the server answers with a hello at its own protocol. A server whose `enabled` is false sends its settings, and the client keeps mechanics off. Locked client keys take their default from the config matrix ([#87](https://github.com/DanClypse/minelock/issues/87)). The client game tests play a vanilla server with the system property `minelock.test.disableServer`, which makes H-19 leave MineLock payloads to vanilla, and a vanilla client with `minelock.test.disableClient`, which stops H-23's hello.

### Keys

Dash is vanilla's `keySprint` and crouch is `keyShift` (spec, Controls); MineLock's only key mapping is the shoulder swap (H-33).

- Dash presses: H-08 drains every `keySprint` click on every tick, whatever the state (mechanics off, `Suspended`, a screen open), and treats one or more clicks in a tick as one dash press only while a dash may start. So Hold and Toggle sprint dash once per press (AC-137), and a press made while mechanics are off never fires a dash later.
- Sprint: while mechanics are on, H-09 reports the sprint key as held, which makes sprinting automatic, and H-10 lets it run in any direction; while they are off, H-09 leaves vanilla's value, so the key sprints (AC-108).
- Layout offer: H-41 appends the offer screen when `controls.offerDeadlockLayout` is on and both `keySprint.isDefault()` and `keyShift.isDefault()` hold, so it shows after vanilla's onboarding and notices and before the title screen or quick play (AC-99). "Swap" sets sprint to 340 and sneak to 341, calls `KeyMapping.resetMapping()` and `options.save()` (the load already saved), and writes the option off to `minelock-client.json`; "Don't show again" writes the option off; "Keep vanilla keys" changes nothing. The restore button of AC-100 sets both keys to `getDefaultKey()` the same way. The screen's text comes from translation keys in H-34's pack.
- Test switch: the system property `minelock.test.noLayoutOffer`, set in the client game test run, makes H-41 add nothing, so other client game tests reach the title screen; `KeyLayoutOfferGameTest` opens the offer itself and checks its condition and buttons.

### Prediction and reconciliation

See [Action validation](flows/action-validation.md).

1. The client decides an action in H-08, applies it, and sends the action payload with its tick number. Within one client tick, the action payload leaves before the move packet (`sendPosition`) and before `ServerboundClientTickEndPacket`.
2. The server's copy of the client's state advances one step per tick end packet (H-21): stamina refills and timers count in the client's ticks, so latency and jitter do not change what is allowed (AC-111).
3. On an action payload, `ActionValidator` checks it against the server copy at that client tick: state and timers allow it, stamina covers the cost, counters have room, and the world agrees (a collision query for ground, wall or ledge). Accepted: the server spends stamina, applies server effects and plays sounds and particles for other players. Refused: the server sends a correction with its copy and calls `teleport` to the last accepted position (AC-110).
4. On a correction, the client replaces its state with the snapshot and replays its own stored inputs from that client tick to now (at most 20 ticks of history), so timers and stamina match; position comes from vanilla's teleport.
5. `SpeedEnvelope` (H-22) adds up horizontal displacement above the ceiling the accepted actions allow: each accepted impulse raises the ceiling to its speed, which then decays by the state's drag, never below vanilla's sprint jump speed; in the air it also grows by the largest air strafe gain per tick (`a` of H-12), and on a slope slide it follows the slope's acceleration up to AC-46's limit. Each tick allows the ceiling times 1.05 plus 0.01 blocks, and the excess drains by 0.02 blocks per tick. Over 0.5 blocks of excess: correction and teleport. Every teleport, MineLock's or vanilla's, clears the excess. It pauses during the grace after an impulse, while riding, fall flying, in creative or spectator mode and after a riptide.
6. Floating: vanilla kicks a player who stays above the ground for 80 ticks without falling. Each accepted air dash, air jump, wall jump and mantle resets that count through H-37, so chains that `airJumps` and `airDashes` up to 5 allow never trip it, while a client that floats without accepted actions still does.
7. Tick budget: the count of tick end packets may run ahead of server ticks since join by at most 20; extra tick ends do not advance refill or timers.

### Errors

A malformed MineLock payload is dropped with one log line per session; the session continues. An exception inside a hook is caught at the hook's edge for the local player: the client turns mechanics off for the session, logs it and shows a chat line, and vanilla movement continues.

### Configuration

Each side loads its file at start (H-01, H-02). The server sends gameplay keys and locked client keys in the settings payload; the client uses them for the session and shows locked options as locked (AC-112, AC-113). Changing a server key in the file takes effect at the next login.

## Movement model

### Conversion

| Quantity          | Rule                                                                              | Source                  |
| ----------------- | --------------------------------------------------------------------------------- | ----------------------- |
| Length and height | 1 block per meter (`k = 1`); 39.37 u per meter                                    | PARITY, unit conversion |
| Horizontal speed  | Deadlock m/s times `s` (0.635, `speedScale`) divided by 20, in b/t                | spec, Clarifications    |
| Vertical speed    | Deadlock speed over Deadlock's jump of 300 u/s, times vanilla's 0.42 b/t          | spec, Clarifications    |
| Acceleration      | m/s² times `k` (or `s` for horizontal) divided by 400, in b/t²                    | PARITY                  |
| Time              | `round(seconds * 20)` ticks                                                       | PARITY                  |
| Rate per second   | a loss of `r` of the speed per second becomes a factor of `exp(-r / 20)` per tick | this design             |
| Gravity and jump  | vanilla's (0.08 b/t², drag 0.98, jump 0.42)                                       | spec, Clarifications    |

### Values per tick

| Value                                | Per tick                                                                                                                                        | From                |
| ------------------------------------ | ----------------------------------------------------------------------------------------------------------------------------------------------- | ------------------- |
| Ground dash                          | 0.4536 b/t, constant, 14 ticks (6.35 blocks)                                                                                                    | AC-16               |
| Air dash                             | 0.406 b/t, gravity off 9 ticks; cap along travel 0.564 b/t                                                                                      | AC-20, AC-21        |
| Down dash                            | 0.714 b/t down                                                                                                                                  | AC-25               |
| Dash jump                            | 0.567 b/t horizontal, 0.595 b/t up; window ticks 6 to 10                                                                                        | AC-26               |
| Dash slide                           | 0.524 b/t, low friction 20 ticks                                                                                                                | AC-30               |
| Air jump                             | 0.707 b/t up                                                                                                                                    | AC-34               |
| Wall jump                            | 0.735 b/t up; 0.181 b/t out (toward), 0.250 b/t (away); sideways at most 0.081 b/t                                                              | AC-60 to AC-62      |
| Mantle glide                         | 0.443 b/t                                                                                                                                       | AC-57               |
| Air drag                             | factor 0.989679 (1.03%)                                                                                                                         | AC-127              |
| Slide start, slide end, crouch speed | 0.275, 0.137, 0.1525 b/t                                                                                                                        | AC-43, AC-45, AC-41 |
| Slope acceleration, limit            | 0.0202 to 0.0343 b/t², 0.967 to 1.209 b/t                                                                                                       | AC-46               |
| Stamina refill                       | 1/90 point; slowed 25% per wall jump for 100 ticks                                                                                              | AC-08, AC-11        |
| Ground friction                      | vanilla's (`blockFriction * 0.91`, 0.546), also between slides and after a dash, pending [#31](https://github.com/DanClypse/minelock/issues/31) | AC-17               |

Slide friction is the measured loss per tick of AC-44 ([#26](https://github.com/DanClypse/minelock/issues/26)). H-13 applies it to horizontal speed in place of vanilla's ground friction while sliding, so it holds whatever MineLock's ground friction is. Each slide starts a low friction phase whose length and rate depend on how it started; after the phase it loses 15% per tick until it ends below 0.137 b/t (AC-45).

| Slide started by                                       | Low friction phase | Loss per tick in the phase | Factor per tick |
| ------------------------------------------------------ | ------------------ | -------------------------- | --------------- |
| Crouch from walking or sprinting, or a crouch re-press | 12 ticks           | 1.24%                      | 0.9876          |
| Landing or mantling (mantle glide)                     | 15 ticks           | 0.94%                      | 0.9906          |
| Dash slide                                             | 20 ticks           | 3.4%                       | 0.966           |
| Leaving a slope onto flat ground                       | timer set to 12    | 1.24%                      | 0.9876          |
| After the phase, on flat ground                        | none               | 15%                        | 0.85            |

On slopes, outside the low friction phase, the data's slope factors multiply Deadlock's measured ground friction of about 4.1 per second, as the flat factor does (0.8 times 4.1 gives the measured 3.28): downhill 0.15 gives 3.0% per tick, uphill 1.0 to 1.5 gives 18.5% to 26.5% per tick, on top of the slope acceleration of AC-46. These are derived, not measured.

A crouch re-press starts a new slide in the tick it is pressed when the player is above 0.275 b/t, at the speed they have, with no speed gained and no wait after the last slide (AC-50, AC-51). A landing slide keeps the horizontal speed the player landed with (AC-49). Tapping crouch therefore keeps less speed than holding it: each tick between a release and a re-press costs vanilla's ground friction.

Air strafing uses the Source air accelerate form through H-12: per tick, `add = min(a, w - v · wishdir)`, never negative, along the wish direction, with the gain halved above 0.363 b/t (AC-68, AC-69). `a` and `w` are chosen in the air strafe task from [#11](https://github.com/DanClypse/minelock/issues/11).

Fixed counts: coyote time 3 ticks, time between jumps 3 ticks, down dash double tap 9 ticks, no wait between slides, wall jump fatigue 25 ticks (a linear ramp from 20% to full power), sideways input lock after a wall jump 19 ticks, slide bunnyhop penalty for slides under 10 ticks, mantle climb 4, 6, 8 or 10 ticks by ledge height.

### States

```mermaid
stateDiagram-v2
  [*] --> Off
  Off --> Ground: settings received
  Ground --> Dash: dash key
  Ground --> Slide: crouch press above 0.275 b/t, also the tick after a release
  Ground --> Air: jump or leave ground
  Ground --> Mantle: jump at a ledge
  Dash --> Air: dash jump, ledge
  Dash --> Slide: crouch from tick 6
  Dash --> Ground: 14 ticks or crouch tap
  Slide --> Ground: below 0.137 b/t or release
  Slide --> Air: jump
  Air --> AirDash: dash key
  AirDash --> Air: 9 ticks
  Air --> Mantle: jump at a ledge
  Air --> Ground: land
  Air --> Slide: land holding crouch above 0.275 b/t, landing speed kept
  Mantle --> Ground: climb ends
  Mantle --> Slide: crouch held, mantle glide
  Ground --> Suspended: vanilla state
  Air --> Suspended: vanilla state
  Suspended --> Ground: vanilla state ends
```

`Ground` covers walking, automatic sprint and crouch; air jumps, the down dash and wall jumps are actions inside `Air`. `Suspended` means a vanilla state owns movement (AC-130): elytra flight, water or lava, riding, a climbable block, creative flight, spectator mode, sleeping, powder snow, levitation, a riptide. In `Suspended` MineLock changes no velocity, gravity or friction, starts no action, and stamina keeps refilling. On leaving it, the player is in `Air` or `Ground` with counters as they were, except:

- Elytra (AC-132): in the air, a jump press is a wall jump when a wall is in reach, else an air jump while one is possible (one left and enough stamina). Only when neither is possible does H-39 let vanilla's `tryToStartFallFlying` run, and then no failed action feedback plays. With `airJumps` 0 the first press starts flight.
- Fluids (AC-131): MineLock's actions and air drag stay off until 10 ticks after the last tick in water or lava (`isInWater` or `isInLava`; a feel constant with no config key). The air jumps and the air dash count from full when the grace ends, so an airtime that starts in the grace keeps them all.
- Climbables (AC-133): each tick on a climbable (`onClimbable`) restores the air jumps, as Deadlock's ropes do; the air dash, the down dash and wall jump fatigue stay as they were.

The server's copy applies the same rules from its own player (`ActionValidator` reads fluid, climbable and elytra state through `WorldProbe`), so an air jump during the fluid grace or with none restored is refused.

### Order of effects in a tick

See [Movement tick](flows/movement-tick.md). In short, on the client:

1. `KeyboardInput.tick` builds `Input` (H-09 sets sprint).
2. Vanilla sprint and elytra logic run (H-10); H-39 asks `MovementCore` whether this tick's jump press is a wall jump or an air jump, and only if not lets elytra flight start. The answer is kept for step 3.
3. H-08: the controller drains sprint key presses and reads key edges (dash, jump, crouch), advances timers and stamina by one tick, checks vanilla states, decides at most one action, sets the velocity it sets, and queues the action payload.
4. `LivingEntity.aiStep`: vanilla's ground jump (H-15 removes the sprint boost; a dash jump's higher vertical speed survives vanilla's `max`).
5. `travel`: H-11 applies set velocities; `moveRelative` with H-12's acceleration; `move` collides, steps and stops at walls; H-14 gravity; H-13 decay.
6. After `move`: landing resets counters; slide and mantle checks for the next tick.
7. `sendPosition`, then the tick end packet.

## Camera

- The shoulder view is a MineLock flag on top of `THIRD_PERSON_BACK`: H-24 makes the cycle first person, shoulder (back plus flag), back, front (AC-96). With `camera.enabled` off or another camera mod loaded, H-24 does nothing (AC-97).
- H-25 replaces the zoom move with an offset in camera axes: right `camera.offset`, back and up by field of view, linear between the two points AC-90 gives: back 2.3 and up 0.15 at FOV 74, back 2.11 and up 0.01 at FOV 60, from `2 tan(37°) = 1.507` and `2 tan(30°) = 1.155` of view height at the same framing. The shoulder swap eases the right offset over 6 ticks (AC-91).
- Collision: rays like `getMaxZoom`'s (`ClipContext.Block.VISUAL`) from the eye to the target, and the camera stops 0.1 blocks short of the first hit (AC-92).
- Smoothing applies to position only, never to rotation, so the crosshair always shows the aim (AC-95).
- Aim: H-26 casts from the camera along its view to find the aim point P (blocks and entities, up to the interaction range plus the camera distance), then casts from the eye toward P with vanilla's `ClipContext` and `ProjectileUtil.getEntityHitResult` and the eye's interaction ranges. The result is the outline and the target (AC-93). H-27 sends the eye to P rotation in `ServerboundUseItemPacket`. Bows and crossbows fire along the player's rotation; spike S-05 decides how they aim.
- Fade: H-28 reports the body as not visible when the camera is within 0.8 blocks, which draws it at about 15% alpha (AC-94).
- FOV: H-29 divides out the automatic sprint's speed modifier and MineLock's moves (AC-129, AC-119).

## Interface

- The arc is one `GuiElementRenderState` of our own (`StaminaArcElement`), reused every frame. It builds quads on `RenderPipelines.GUI` with float coordinates, in vanilla's winding, so it lands at the screen's real pixels and is not snapped to GUI pixels (AC-73). Each curved edge and each section end gets a fade from the band's color to transparent across one screen pixel (`1 / guiScale` GUI pixels), which smooths the edges that the GUI's lack of antialiasing leaves stepped. It applies the extractor's pose to each vertex itself and calls `addVertex`, so a frame allocates nothing, and it computes its bounds only when the GUI size changes. Section angles, colors and animation come from `common` `hud`, with radii, thickness and offset as fractions of the screen height; the element turns them into GUI pixels as `fraction * getHeight() / getGuiScale()` when the window or GUI scale changes (AC-73).
- H-40 moves vanilla's attack indicator when its bar or sprite would touch the arc: `y` becomes the first GUI pixel row at least 1 GUI pixel below the lowest point the arc reaches in any state (its outer edge straight down, thickened in the dash jump window), and stays vanilla's otherwise (AC-136). At the largest GUI scale, which Auto picks, the bar would cross the arc's sides.
- H-31 adds it after the crosshair, centered on the crosshair in first person and in the shoulder view (AC-76).
- The failed action label is text and a translucent box through `GuiGraphicsExtractor`; its position moves above the vanilla elements that AC-88 lists, measured from the same layout values `Gui` uses.
- Language: `assets/minelock/lang/en_us.json` and sounds load through the required built in pack of H-34 (AC-125). Milestone 1 plays vanilla sound events; MineLock's own sounds come with direct `SoundEvent` holders, which a vanilla client skips.

## Course

`/minelock course` (operator level 2) builds the movement course in front of the player with code: flat runs for dash and slide distances, ledges at each mantle band, walls for wall jumps, outer edges for corner and edge boosts, stair runs at slopes from 5° to 45°, and gaps for air jumps, with a sign at each station naming the mechanic and the expected result. The same builder places the course in game tests, so manual and automatic tests use the same geometry.

## Compatibility

- Detection only, through `FabricLoader.isModLoaded`; never a dependency, and nothing in `fabric.mod.json` but `fabricloader`, `minecraft` and `java` (AC-121). The mod ids to detect are confirmed from each mod's `fabric.mod.json` in the compatibility task.
- Camera mods (Shoulder Surfing Reloaded and others): MineLock leaves the camera, crosshair pick, fade and `useItem` hooks inactive and keeps the arc (AC-97).
- Movement mods (Momentum, Enhanced Movement, Mobility Modifications and others): MineLock logs a warning naming the mod; the README lists them as conflicting. Mixin conflicts surface at start because every injection is `required`.

## Decisions

### D-01: Client prediction with lockstep validation

Choice: the client predicts moves; the server validates actions against its own copy of the client's state, advanced by the client's tick end packets, and keeps a speed envelope that corrects past 0.5 blocks of excess. Because: AC-110 needs refusals and corrections within 2 ticks, AC-111 needs no corrections at 100 ms, and AC-122 needs about 0.05 ms per player. 0.5 blocks holds under AC-111: each move packet carries one client tick's displacement, so latency and jitter bunch packets without enlarging any, and an action payload arrives before the move it explains. Not used: a full server replay of movement (the server's world can differ from the client's, so a replay corrects honest players, and it costs far more than AC-122 allows).

### D-02: One payload channel without Fabric API

Choice: one channel `minelock:m` with a type byte, registered through H-18 and dispatched by H-19 and H-20. Because: AC-121 forbids dependencies, and AC-124 asks for small and rare packets. Not used: Fabric API's networking (a runtime dependency).

### D-03: Movement core in plain Java

Choice: `MovementCore` and `ActionValidator` in `common`, with world queries behind `WorldProbe`. Because: the client and the server must decide the same way (AC-110, AC-111), and unit tests then cover every movement AC without a game. Not used: logic inside mixins (untestable without a game, and duplicated on each side).

### D-04: Keep vanilla's travel and hook into it

Choice: MineLock changes velocity, acceleration, gravity and decay through H-11 to H-16 and leaves `move`, collision and step to vanilla. Because: walking, sprinting and the ground jump stay vanilla's (AC-01, AC-33), walls stop dashes (AC-19), and vanilla's server checks keep passing (AC-107, AC-109). Not used: replacing `travel` (breaks fluids, elytra and other mods).

### D-05: Conversion rules

Choice: the table under [Conversion](#conversion), applied to every value. Because: the spec's Clarifications fix `k`, `s` and vanilla gravity, and the parity rules ask for one conversion used everywhere (REQ-DASH-01 to REQ-AIR-03). Not used: per value tuning without a rule.

### D-06: No sprint jump boost while mechanics are on

Choice: H-15 removes the 0.2 b/t boost vanilla adds to a sprinting jump. Because: with automatic sprint and MineLock's low air drag, each bunnyhop would add 0.2 b/t without limit (RISK-17), far past the speeds the spec allows, such as AC-21's cap; AC-70's raw bunnyhop keeps the landing speed and needs no boost. Not used: capping speed after the boost (hides the cause and fights the air dash cap of AC-21).

### D-07: Vanilla states suspend MineLock; air jumps before the elytra

Choice: the `Suspended` state for elytra flight, fluids, riding, climbables, creative flight, spectator, sleeping, powder snow, levitation and riptide; in the air a jump press is a wall jump, then an air jump, and elytra flight only when neither is possible (H-39); a 10 tick fluid grace; climbables restore air jumps. Because: REQ-STATE-01 (AC-130 to AC-133), chosen by the owner, and vanilla's behavior in its own states (AC-107, AC-109). Not used: vanilla's order, where the first jump press in the air starts flight (the owner wants every air jump used first).

### D-08: Attributes for crouch speed and no fall damage

Choice: transient modifiers on `SNEAKING_SPEED` and `FALL_DAMAGE_MULTIPLIER`, applied by the server to MineLock players. Because: attributes sync to the client and need no mixin (AC-06, AC-40). Not used: scaling input in a mixin.

### D-09: Fall distance from the last move

Choice: vanilla already resets fall distance on every upward move (air jump, wall jump, mantle); the server adds a reset when it accepts an air dash. `vanilla` skips that reset, `none` is D-08. Because: AC-39 and AC-40. Not used: tracking a separate fall height (duplicates vanilla).

### D-10: The shoulder view inside vanilla's perspective cycle

Choice: a flag on `THIRD_PERSON_BACK` and H-24. Because: AC-96 orders the cycle and AC-97 needs a clean way out. Not used: a new `CameraType` value (an enum mixin, fragile against other mods).

### D-11: Two rays for the crosshair

Choice: the camera ray finds the aim point, the eye ray decides the target. Because: AC-93 wants the target under the crosshair with reach from the eyes. Not used: the camera ray alone (reach from the camera, and targets behind the player's shoulder).

### D-12: The arc as a custom GUI render element

Choice: `StaminaArcElement` with float vertices on `RenderPipelines.GUI`, one reused instance. Because: AC-73 needs smooth geometry at real resolution, and AC-123 and the allocation budget need no textures or new objects per frame. Not used: textures per state (pixel snapping, many files).

### D-13: A required built in resource pack

Choice: H-34 adds MineLock's jar resources as a required pack. Because: without Fabric API nothing loads mod language files (AC-125) or sounds (AC-103). Not used: hard coded English text (fails AC-125).

### D-14: Dash on the sprint key, with an offer of Deadlock's layout

Choice: dash reads vanilla's `keySprint` presses and crouch its `keyShift`; H-33 appends only `key.minelock.swap_shoulder`; H-41 offers to swap sprint and sneak at each start while both sit on vanilla's defaults. Because: AC-99 to AC-102, AC-108 and AC-137, chosen by the owner: no movement key of MineLock's conflicts with vanilla's, and on a server without MineLock the dash key is the sprint key. Not used: a dash key of MineLock's own (it conflicts with sneak or sprint wherever it goes); moving keys at first start without asking (changes a player's controls unasked).

### D-15: Gson config files and our own screen

Choice: the two JSON files, a screen built from vanilla widgets, H-35 and the optional Mod Menu entry. Because: AC-114 to AC-116 and AC-121. Not used: a config library (a dependency).

### D-16: The course in code

Choice: one builder for the command and the game tests. Because: the ACs with geometry (AC-29, AC-46, AC-52, AC-60, AC-65) need the same course in manual and automatic tests. Not used: a saved world or structure file (binary, drifts from the tests).

### D-17: Stamina and timers in client ticks

Choice: refill and timers advance per client tick on both sides. Because: AC-08's 90 ticks per point and AC-111's latency independence. Not used: server ticks (lag changes what is allowed).

### D-18: Slide friction as measured rates

Choice: the absolute losses per tick of AC-44, by how the slide started, applied by H-13 instead of ground friction while sliding; a re-press above the slide threshold starts a new slide at once. Because: AC-44, AC-45, AC-49 to AC-51, measured in [#26](https://github.com/DanClypse/minelock/issues/26). Not used: the data's factors times vanilla's ground friction (vanilla's 45% per tick would end every slide within a few ticks).

### D-19: Source style air acceleration

Choice: the clamped air accelerate form in H-12. Because: AC-68 and AC-69 describe its behavior (speed gained by turning, less at high speed). Not used: vanilla's fixed 0.02 (no air strafe).

### D-20: Automatic sprint without FOV change

Choice: H-09 and H-10 sprint in any direction of input; H-29 removes the sprint's FOV change. Because: AC-01 and AC-129. Not used: a sprint toggle (fails AC-01).

## Risks

| Id      | Scenario                                                                                                                    | Required behavior                                                                                                                                                                          | Test                                                                                                               |
| ------- | --------------------------------------------------------------------------------------------------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------ | ------------------------------------------------------------------------------------------------------------------ |
| RISK-01 | 100 ms round trip with jitter; the server sees actions late                                                                 | no correction for dash, dash jump, wall jump on flat ground                                                                                                                                | client game test `LatencyGameTest` with the latency injector, AC-111                                               |
| RISK-02 | modified client sends dashes with too little stamina                                                                        | refused, stamina and position corrected within 2 ticks                                                                                                                                     | `ActionValidatorTest`, client game test, AC-110                                                                    |
| RISK-03 | dash spam: actions faster than allowed, or a tick end flood to refill                                                       | cooldowns enforced; tick ends beyond the budget advance nothing                                                                                                                            | `ActionValidatorTest.tickBudget`                                                                                   |
| RISK-04 | wall climb: endless wall jumps up one wall                                                                                  | fatigue and costs apply on the server; a wall jump with no wall in reach is refused                                                                                                        | `ActionValidatorTest.wallJump`, client game test on the course                                                     |
| RISK-05 | fake ground: the client reports landing to reset air jumps                                                                  | counters reset only when a collision query finds ground under the player                                                                                                                   | `ActionValidatorTest.groundCheck`                                                                                  |
| RISK-06 | speed hack inside vanilla's 10 b/t limit                                                                                    | the envelope corrects more than 0.5 blocks of excess                                                                                                                                       | `SpeedEnvelopeTest`                                                                                                |
| RISK-07 | jump in the air with an elytra                                                                                              | a wall jump when a wall is in reach, else an air jump while one is possible; flight only when neither is, with no failed action feedback; `airJumps` 0 starts flight at once               | `MovementCoreTest.elytraOrder`, client game test `SuspendedStatesGameTest.elytra`                                  |
| RISK-08 | swimming, riding, ladders, powder snow, creative flight; leaving water upstream                                             | vanilla movement, no action, stamina refills; no MineLock action or air drag until 10 ticks after the last tick in a fluid, and an airtime from the grace keeps its air jumps and air dash | `MovementCoreTest.suspended`, `MovementCoreTest.fluidGrace`, client game test `SuspendedStatesGameTest.fluidGrace` |
| RISK-09 | sneaking at an edge; sliding to an edge                                                                                     | crouch stops at edges (AC-06); a slide goes over                                                                                                                                           | client game test `EdgeGameTest` on the course                                                                      |
| RISK-10 | fall damage modes                                                                                                           | AC-39 and AC-40 for each mode                                                                                                                                                              | client game test `FallDamageGameTest`                                                                              |
| RISK-11 | floating kick: air dash altitude hold, mantle, chained moves                                                                | no kick, with `airJumps` and `airDashes` at 5                                                                                                                                              | client game test `FloatingKickGameTest`                                                                            |
| RISK-12 | "moved too quickly" or "moved wrongly" from vanilla checks during dashes                                                    | no vanilla correction on the course                                                                                                                                                        | local dedicated server with a MineLock client, mod-testing level 8                                                 |
| RISK-13 | another camera mod is installed                                                                                             | MineLock leaves the camera alone, the arc stays                                                                                                                                            | `CompatTest` with a fake loader answer, AC-97                                                                      |
| RISK-14 | another movement mod changes the same methods                                                                               | start fails loudly or MineLock logs the conflict                                                                                                                                           | Prism run with each listed mod, mod-testing level 6                                                                |
| RISK-15 | MineLock client on a vanilla server                                                                                         | mechanics off within 20 ticks, the dash key sprints, no kick                                                                                                                               | client game test with `minelock.test.disableServer`, AC-108                                                        |
| RISK-16 | vanilla client on a MineLock server                                                                                         | joins and plays as vanilla                                                                                                                                                                 | local dedicated server with a vanilla Prism instance, level 8, AC-109                                              |
| RISK-17 | bunnyhops gain speed without limit                                                                                          | each landing jump keeps at most the landing speed                                                                                                                                          | `MovementCoreTest.bunnyhop`, AC-70                                                                                 |
| RISK-18 | the layout offer changes keys a player set                                                                                  | it shows only while sprint and sneak are both on vanilla's defaults; Swap moves only those two; the other buttons move none                                                                | client game test `KeyLayoutOfferGameTest`, AC-99                                                                   |
| RISK-19 | singleplayer pause or `/tick freeze`                                                                                        | no refill or timer advance without client ticks; no correction on resume                                                                                                                   | client game test `PauseGameTest`                                                                                   |
| RISK-20 | allocations in the tick or frame path cause stutter                                                                         | zero allocations per tick in core, validator and arc                                                                                                                                       | `AllocationTest` with `ThreadMXBean` allocation counters                                                           |
| RISK-21 | budgets exceeded with many players                                                                                          | AC-122 to AC-124                                                                                                                                                                           | `BudgetBenchmark` JUnit timing test, packet size test                                                              |
| RISK-22 | death, respawn or dimension change in the middle of a dash or slide                                                         | both sides restart from the server's correction with full stamina; no stale state                                                                                                          | client game test `RespawnGameTest`                                                                                 |
| RISK-23 | knockback or an explosion during a dash                                                                                     | the dash ends and the impulse wins; the envelope grace applies                                                                                                                             | client game test `KnockbackGameTest`                                                                               |
| RISK-24 | a hook throws                                                                                                               | mechanics off for the session, vanilla movement continues, a log and a chat line                                                                                                           | `MovementCoreTest.failSafe`, client game test                                                                      |
| RISK-25 | stairs end a slope slide because the player drops between steps                                                             | a slide survives up to 4 airborne ticks over drops of at most 0.6 blocks                                                                                                                   | client game test on the course's stair runs, AC-46                                                                 |
| RISK-26 | the crosshair target differs from what the player hits in the shoulder view                                                 | outline and hit match the eye ray                                                                                                                                                          | client game test `AimGameTest`, AC-93                                                                              |
| RISK-27 | the camera clips into blocks near walls                                                                                     | never inside a block                                                                                                                                                                       | client game test screenshots, AC-92                                                                                |
| RISK-28 | a crouch re-press on the tick after a release reaches the server as a slide start while its copy still counts the old slide | the slide end and the new start both apply in order; no correction                                                                                                                         | `ActionValidatorTest.slideRepress`, AC-50                                                                          |
| RISK-29 | the 0.5 block envelope corrects an honest player (air strafing, slope slides, jitter)                                       | no envelope correction on the course with 100 ms round trip and 20 ms jitter                                                                                                               | `SpeedEnvelopeTest.honestTraces` on recorded course traces, `LatencyGameTest`, AC-111                              |
| RISK-30 | climbing a ladder or vine in the middle of an airtime                                                                       | air jumps restored; air dash, down dash and wall jump fatigue unchanged; the server agrees                                                                                                 | `MovementCoreTest.climbableRestore`, client game test `SuspendedStatesGameTest.climbable`                          |
| RISK-31 | sprint key presses made while mechanics are off, suspended or in a screen pile up and fire dashes later                     | presses are drained every tick; only a press read while a dash may start dashes, once per press in Hold and Toggle                                                                         | client game test `DashKeyGameTest`, AC-137                                                                         |

The client game tests in this table run on a dedicated server context (`TestDedicatedServerContext`), so every move goes through `handleMovePlayer` and the payloads as in multiplayer.

## Budgets

| What                                  | Budget                                                                                         | REQ            |
| ------------------------------------- | ---------------------------------------------------------------------------------------------- | -------------- |
| Server time per player per tick       | about 0.01 ms steady; at most 0.2 ms on a tick with an action; average at most 0.05 ms         | AC-122         |
| Client time per frame, HUD and camera | arc about 0.05 ms, camera rays about 0.05 ms; at most 0.2 ms in all at 3440x1440               | AC-123         |
| Packets                               | at most 1 action payload per tick, 22 bytes; none at rest; settings about 90 bytes once        | AC-124         |
| Allocations                           | none per tick in `MovementCore`, `ActionValidator`, `SpeedEnvelope`; none per frame in the arc | AC-122, AC-123 |
| World queries                         | at most 8 collision queries per player per tick (ground, wall, ledge, slope)                   | AC-122         |

## Spikes

Each becomes a spike issue with a timebox when the roadmap is built; its findings replace the open question here.

- **S-01: payloads without Fabric API ([#53](https://github.com/DanClypse/minelock/issues/53)).** H-18's codec carries `minelock:m` both ways through vanilla's payload dispatch, and H-19 and H-20 receive every payload in order. A dev client and a dev dedicated server with only Fabric Loader and MineLock, and a client game test with Fabric API on a dedicated server, each sent 100 payloads, one per client tick while walking: the server handled each payload after the previous tick end and before that tick's move packet, all 100 echoes came back in order on the client's main thread, and no side logged an unknown payload. A payload of a type byte, a varint and 12 more bytes has a body of 25 bytes, 11 of them the channel name. A vanilla peer is not exercised here; the session handshake task covers it (AC-108, AC-109).
- **S-02: required built in pack ([#55](https://github.com/DanClypse/minelock/issues/55)).** H-34 appends a `RepositorySource` to the sources of `Minecraft`'s `PackRepository`. It gives one `Pack` built with its constructor: a `PackLocationInfo` with id `minelock_builtin` and `PackSource.BUILT_IN` (not the mod id: Fabric API, when installed, adds a pack of each mod's assets under the mod id, and `PackRepository` keeps one pack per id), a `PathPackResources.PathResourcesSupplier` on the mod's root path that holds `assets` (the jar in production, the resources folder in development), its own `Pack.Metadata` (compatible, no feature flags, no overlays), so the jar needs no `pack.mcmeta`, and `PackSelectionConfig(true, TOP, false)`. `PackRepository.rebuildSelected` adds every required pack, so it is always selected. In a clean Prism instance with only Fabric Loader 0.20.1 and MineLock on Minecraft 26.1.2, with no Fabric API, the resource manager reloads vanilla's pack and MineLock's, `Language` has MineLock's English keys, and an event from `assets/minelock/sounds.json` that names a vanilla sound file is in `SoundManager`, with no warning or error in the log. MineLock's own sound files are not exercised here; they load through the same pack.
- **S-03: arc render element ([#54](https://github.com/DanClypse/minelock/issues/54)).** A reused `GuiElementRenderState` with float quads on `RenderPipelines.GUI`, added by H-31 after the crosshair through H-32, draws the arc of AC-73 and AC-74 at GUI scales 1 to 4 in windows of 854x480, 1920x1080 and 3440x1440. Its edges step at screen pixels, never at GUI pixels; with hard edges they look jagged, and a one screen pixel alpha fade on the curved edges makes them smooth. Sized by screen height, it spans 0.079 to 0.083 screen heights across its ends in every capture, against Deadlock's 0.079 to 0.081, and its band is 0.0074 to 0.0076 screen heights thick straight down, against 0.0069 to 0.0074; at 854x480 the band is about 3.5 screen pixels thick and each 3° gap about 1.2 pixels wide. Building it costs 5.0 to 5.6 µs per frame at 24 quads per section, 8.3 to 10.2 µs with the fade and 15.9 to 18.9 µs at 48 quads with the fade; placing it costs 0.5 to 1.4 µs; none of these allocate (about 2400 frames each at 3440x1440, GUI scale 4). The budget of AC-123 leaves 50 µs for the arc.
- **S-04: travel hooks compose with vanilla ([#52](https://github.com/DanClypse/minelock/issues/52)).** On a flat dedicated server in survival, with a client that does not own the server, H-11 to H-15 move the player as the model asks and vanilla never corrects it. A set velocity of 0.4536 b/t for 14 ticks covers 6.350 blocks, keeps that speed on the next tick, then loses vanilla's ground friction (AC-16, AC-17); holding forward through it changes nothing, because H-12 gives the input no acceleration. The same dash toward a wall 3 blocks ahead stops at the wall (AC-19). H-13's air drag keeps 0.98968 of the speed per tick, against vanilla's 0.91 (AC-127). H-14 holds height to 0 blocks over 9 ticks (AC-20). H-15 removes the 0.2 b/t sprint boost. After every case the server's position equals the client's, and the server logs no "moved too quickly" or "moved wrongly": these speeds stay far below the 10 blocks per packet that the speed check allows.
- **S-05: projectiles in the shoulder view.** How should bows, crossbows and tridents aim at the crosshair's point? Timebox 1 day. Blocks only the camera milestone's aim task.
