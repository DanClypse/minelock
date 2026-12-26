# MineLock specification

MineLock is for Minecraft players who want to move the way heroes move in Deadlock: dash, dash jump, slide, mantle, wall jump and air strafe, paid for with a stamina meter shown as an arc under the crosshair. It brings Deadlock's universal movement tech to Minecraft 26.1.2 on Fabric as one mod with no other mods required, designed for an over the shoulder third person camera and fully playable in first person. Numbers come from `docs/PARITY.md`, converted to Minecraft as the Clarifications below choose.

Units: blocks (b), ticks (t, 20 per second), b/t for speed. "Airtime" is the time from leaving the ground to landing. Every number cites its row in `docs/PARITY.md` and meets that row's tolerance unless an AC says otherwise. "Pending #N" marks an estimated default that the measurement in issue N may change.

## Requirements

### Walking and sprinting

#### REQ-MOVE-01: Walking and automatic sprinting

> Walking and sprinting, and how they relate to Minecraft's sprint and hunger.

Players walk at vanilla speed and sprint automatically, without a key, at vanilla sprint speed. Sprinting drains hunger as vanilla sprinting does.

- AC-01: Given a player on flat ground with more than 6 food points, when they hold a movement key for 40 ticks, then they move at vanilla sprint speed (5.61 b/s) in any direction of input, with no sprint key pressed.
- AC-02: Given a sprinting player, when they take damage from a mob or another player, then they move at vanilla walking speed (4.32 b/s) for 60 ticks, then sprint again.
- AC-03: Given a sprinting player, when they use an item (eat, drink, draw a bow, raise a shield), then they stop sprinting until they stop using it.
- AC-04: Given a player with 6 food points or fewer, when they move, then they walk and never sprint, as in vanilla.
- AC-05: Given a player who sprints 100 blocks, then they gain the same exhaustion as a vanilla player sprinting 100 blocks (10.0, within 1%).
- AC-129: Given a player who starts or stops sprinting, then the field of view does not change.
- AC-06: Given a crouching player on flat ground, when they move, then they move at 70% of walking speed (3.02 b/s; PARITY, crouch walk 4.75 against walk 6.8) and stop at block edges as vanilla sneaking does.

### Stamina

#### REQ-STAM-01: The stamina meter

> Stamina: the shared meter that dashes and other actions spend, its regeneration, and its HUD display.

Each player has 3 stamina points that refill continuously; dashes, air jumps and some wall jumps spend them.

- AC-07: Given a player who joins, then they have 3 stamina points of 3 (PARITY, Stamina, maximum).
- AC-08: Given a player with 0 stamina, when 90 ticks pass, then they have 1 point; after 270 ticks, 3 points (PARITY, 4.5 s per point; tolerance 1 tick per point).
- AC-09: Given a player whose stamina is refilling, when they dash or fail an action, then the refill continues without a pause (PARITY, delay before refill: none).
- AC-10: Given a player at 1.98 points, when they spend 1, then they have 0.98 points: stamina is fractional, never rounded.
- AC-11: Given a player, when they wall jump, then their refill rate is 25% lower for 100 ticks; two wall jumps within those 100 ticks make it 50% lower until the first expires (PARITY, refill slowed by wall jumps).
- AC-12: Given a player in creative or spectator mode, then stamina never decreases (server option `stamina.creativeUnlimited`, default on).

#### REQ-STAM-02: Costs

The cost of each action, in points:

| Action                                | Cost                                         |
| ------------------------------------- | -------------------------------------------- |
| Ground dash, air dash, air jump       | 1                                            |
| Dash jump                             | 1 on top of the dash (2 in all)              |
| Down dash                             | 0.5                                          |
| Wall jump                             | 0 for the first in an airtime, then 0.5 each |
| Jump, slide, mantle, bunnyhop, crouch | 0                                            |

- AC-13: Given a player with at least the cost of an action, when they perform it, then their stamina drops by exactly that cost on the tick the action starts.
- AC-14: Given a player with less stamina than an action costs, when they try it, then the action does not happen, stamina does not change, and the failed action feedback of REQ-HUD-04 plays.
- AC-15: Given an airborne player with 0 stamina, when they try a first wall jump, then it does not happen (PARITY, wall jump not possible at 0 stamina).

### Dashing

#### REQ-DASH-01: Ground dash

> Dashing: ground dash, strafe dashing, dash jumping, dash sliding, short dash crouch cancelling, air dash and instant air dash.

On the ground, the dash key moves the player a fixed distance in the direction of movement input at a constant speed.

- AC-16: Given a standing player on flat ground, when they press dash while holding any movement key or pair of keys, then they travel 6.35 blocks in that direction over 14 ticks at a constant speed, whatever their speed before (PARITY, ground dash 10 m, 0.68 s, times `s`).
- AC-17: Given a dashing player, when the dash ends, then a player holding a movement key moves at walking speed, and a player holding none keeps the dash's speed on that tick and then slows by vanilla's ground friction, with no drop to walking speed (PARITY, ground friction, no key held: measured with no drop at the end; MineLock keeps vanilla's ground acceleration and friction, as the Clarifications choose; [#21](https://github.com/DanClypse/minelock/issues/21)).
- AC-18: Given a player on the ground or in the air with no movement key held and no horizontal speed, when they press dash, then no dash happens, stamina does not change and no failed action feedback plays (PARITY, dashing behavior: a dash needs a direction).
- AC-19: Given a dash toward a wall 3 blocks away, then the player stops at the wall and never passes through or into blocks.

#### REQ-DASH-02: Air dash and strafe dash

In the air, a dash adds speed to the current velocity, holds altitude, and is limited along the current direction of travel.

- AC-20: Given an airborne player moving forward at 0.067 b/t or slower, when they dash forward, then their horizontal speed becomes 0.406 b/t in the dash direction and then slows only by the drag of REQ-AIR-03; over the 9 ticks of the dash they travel 3.5 blocks and their height changes by less than 0.05 blocks (PARITY, air dash measured on Kelvin from 76 to 86 u/s forward: 12.78 m/s, times `s`; Kelvin holds altitude for 0.55 to 0.60 s, longer than any documented duration, so the hold's length and whether the dash adds speed or sets it are pending [#10](https://github.com/DanClypse/minelock/issues/10)).
- AC-21: Given an airborne player already moving at 0.56 b/t or faster, when they dash in their direction of travel, then their speed along that direction does not rise above 0.564 b/t (PARITY, speed cap about 700 u/s, times `s`).
- AC-22: Given the same player, when they dash at 50° to their direction of travel, then their total horizontal speed after the dash is higher than after a dash straight ahead (strafe dash).
- AC-23: Given the air dash of AC-20, when it ends, then the player keeps the speed they have, with no drop at the end, and from then on slows only by the drag of REQ-AIR-03 (PARITY, air dash end speed, measured). An air dash from a moving start ends the same way (pending [#10](https://github.com/DanClypse/minelock/issues/10)).
- AC-24: Given an airborne player who has air dashed, when they press dash again before landing, then nothing happens (one air dash per airtime; server option `airDashes`, default 1).

#### REQ-DASH-03: Down dash

- AC-25: Given an airborne player, when they press crouch twice within 9 ticks, then they dash straight down for 0.5 points, once per airtime, apart from the air dash limit, with no movement key needed. At the top of a jump their vertical speed is set to 0.714 b/t downward (1.7 times vanilla's jump), and from then on they fall under gravity until they land (PARITY, down dash speed: 510 u/s measured at the top of a jump, against the jump's 300 u/s). Pressed while rising or falling, the starting speed is pending [#10](https://github.com/DanClypse/minelock/issues/10).

#### REQ-DASH-04: Dash jump

A jump inside a window during a ground dash launches far and high for one more point.

- AC-26: Given a ground dash, when the player jumps on ticks 6 through 10 after the dash starts (5 ticks), then their horizontal speed is set to 0.567 b/t in the dash direction and their vertical speed to 0.595 b/t (1.417 times vanilla's jump), and 1 more point is spent (PARITY, window 0.3 to 0.55 s; 703 u/s horizontal, measured, times `s`; 425 against 300 u/s).
- AC-27: Given a ground dash, when the player jumps before tick 6, then it is a normal jump, and no dash jump is possible for the rest of that dash.
- AC-28: Given a ground dash that leaves the ground at a ledge, when the player jumps inside the window, then it is a dash jump and does not use the air jump.
- AC-29: Given a dash jump on flat ground, then the player's apex is 2.33 blocks above the start, within 5%.
- AC-126: Given a dash jump on flat ground with no keys held after takeoff, then the player lands 8.4 blocks from the takeoff point, within 10%: the launch speed of AC-26 over 16 ticks of airtime, less the drag of REQ-AIR-03 (PARITY, dash jump distance; Deadlock's 16.6 m from takeoff, times `s`, is 10.5 blocks, because its weaker gravity keeps the hero in the air 1.02 s against vanilla gravity's 16 ticks).

#### REQ-DASH-05: Dash slide and short dash crouch cancel

- AC-30: Given a ground dash, when the player holds crouch from tick 6 of the dash, then the dash becomes a slide at 0.524 b/t that follows the slide rules of REQ-SLIDE-02, with a low friction phase of 20 ticks, for no more stamina (PARITY, dash slide 650 u/s from 0.3 s, times `s`).
- AC-31: Given a ground dash, when the player taps crouch for less than 4 ticks before tick 6, then the dash ends on that tick and the player keeps walking speed (short dash crouch cancel; 1 point in all).

#### REQ-DASH-06: Instant air dash

- AC-32: Given a player who jumps and dashes within 2 ticks of leaving the ground, then the dash ends without the slowdown of AC-17: the player keeps the dash's speed, less only the air drag of REQ-AIR-03.

### Jumping

#### REQ-JUMP-01: Ground and air jumps

> Jumping, including midair jumps (count from Deadlock's base, configurable).

The ground jump is vanilla's. Each airtime allows one air jump, which launches far faster than the ground jump.

- AC-33: Given a player on the ground, when they jump, then they rise 1.25 blocks, as in vanilla.
- AC-34: Given an airborne player, when they press jump, then their vertical speed is set to 0.707 b/t upward whether they were rising or falling, they reach 3.18 blocks above that point, and 1 point is spent (PARITY, air jump speed: 505 u/s measured, against the jump's 300 u/s, times vanilla's 0.42; [#22](https://github.com/DanClypse/minelock/issues/22)).
- AC-35: Given a player who has used their air jumps, when they press jump in the air away from walls, then nothing happens and the failed action feedback plays, unless they wear an elytra (AC-132).
- AC-36: Given the server option `airJumps` set to 0 to 5, then each airtime allows that many air jumps (default 1).
- AC-37: Given a player who walks off a ledge, when they press jump within 3 ticks, then they make a ground jump, not an air jump (PARITY, coyote time 0.15 s).
- AC-38: Given a player who just jumped, when they press jump again within 3 ticks, then nothing happens (PARITY, time between jumps 0.15 s).

#### REQ-JUMP-02: Fall damage

- AC-39: Given a player who falls, then fall damage is vanilla's, with the fall measured from the last of: leaving the ground, an air jump, an air dash, a wall jump or a mantle.
- AC-40: Given the server option `fallDamage`, then `moves` (default) behaves as AC-39, `vanilla` measures falls as vanilla does, and `none` removes fall damage.

### Crouching and sliding

#### REQ-SLIDE-01: Crouch

> Crouching, sliding (flat and slopes) and crouch gliding.

- AC-41: Given a player moving faster than 3.05 b/s below the slide threshold, when they crouch, then within 2 ticks they move at 3.05 b/s (PARITY, crouch slows to 4.8 m/s, times `s`).

#### REQ-SLIDE-02: Slide

Crouching at sprint speed or faster, or on a slope, slides along the ground with low friction for a short time.

- AC-42: Given a sprinting player on flat ground (5.61 b/s), when they crouch, then they slide: their speed falls more slowly than a walking player's on release of all keys, and their pose is crouched.
- AC-43: Given a player slower than 5.5 b/s on flat ground, when they crouch, then they crouch and do not slide.
- AC-44: Given a slide on flat ground with no movement key held, then it loses 1.24% of its speed per tick for 12 ticks after a slide from walking or sprinting, 0.94% per tick for 15 ticks after landing or mantling, and 3.4% per tick for 20 ticks after a dash slide; after that, 15% per tick until it ends (AC-45); each rate within 10%, whatever MineLock's ground friction is (PARITY, sliding, friction on flat ground: measured after a landing, a dash slide and a slide started by pressing crouch again, and the walking and sprinting rate taken as the last one's, which also lasts 0.6 s; [#26](https://github.com/DanClypse/minelock/issues/26)).
- AC-45: Given a slide whose speed falls below 2.74 b/s, then the slide ends and the player crouches (PARITY, slide ends below 170 u/s, times `s`).
- AC-46: Given a player sliding down a slope, then their horizontal speed gains 0.0202 b/t² on a 5° slope up to 0.0343 b/t² on a 45° slope, read linearly by angle, and loses 3.0% per tick to downhill friction, up to 0.967 to 1.209 b/t; on a 33.5° slope, a slide from 0.1 b/t reaches 0.47 to 0.52 b/t after 20 ticks (PARITY, acceleration downhill and friction on slopes, times `s`: D's values, which Kelvin's slides down a 33.5° staircase match within 2%; [#32](https://github.com/DanClypse/minelock/issues/32)). A slope is a run of stairs, slabs or other steps that descends in the direction of travel; its angle is the run's average.
- AC-134: Given a player on a slope moving down it at any speed, when they crouch, then they slide; given a player at rest on a slope or moving up it slower than 5.5 b/s, when they crouch, then they crouch, stop as on flat ground and stay in place, with no slide down (PARITY, speed needed to slide: Kelvin slid from 43 u/s moving down, and stayed put crouching at rest or walking up; [#32](https://github.com/DanClypse/minelock/issues/32)).
- AC-135: Given a slide moving up a slope, then it loses 18.5% of its speed per tick on an 8° slope up to 26.5% on a 45° slope, read linearly by angle, in place of any low friction phase, until it ends below 2.74 b/s (AC-45); on a 33.5° slope, 22% to 25% per tick (PARITY, friction on slopes: 1.0 to 1.5 times ground friction uphill; Kelvin's slides up a 33.5° staircase lost 5.0 to 5.8 of the speed per second from a ground dash and from a dash slide alike; [#32](https://github.com/DanClypse/minelock/issues/32)).
- AC-47: Given a slide that leaves a slope onto flat ground, then a low friction phase of 12 ticks starts at the rate after landing in AC-44 (0.94% per tick), then 15% per tick (PARITY, after leaving a slope: measured 0.61 to 0.63 s at the landing's rate; [#32](https://github.com/DanClypse/minelock/issues/32)).
- AC-48: Given a slide, when the player releases crouch, then the slide ends within 1 tick.
- AC-49: Given an airborne player holding crouch, when they land faster than 5.5 b/s, then they slide on the landing tick with the horizontal speed they landed with (slide storage; PARITY, sliding behavior, measured).
- AC-50: Given a player who ended a slide by releasing crouch, when they press crouch again on the next tick while faster than 5.5 b/s, then they slide on that tick: there is no wait between slides (PARITY, time between slides: a new slide started 50 to 70 ms after one ended; [#26](https://github.com/DanClypse/minelock/issues/26)).

#### REQ-SLIDE-03: Crouch glide

Pressing crouch again right after a slide ends starts a new slide at the speed the player has. On flat ground, tapping crouch this way keeps less speed than holding it, as in Deadlock.

- AC-51: Given a slide that ended when the player released crouch, when they press crouch again while faster than 5.5 b/s, then a new slide starts at their current speed with no speed gained, with its own low friction phase of 12 ticks at the rate of a slide from walking or sprinting in AC-44 (PARITY, sliding behavior: 0.6 s at 0.25 of the speed per second after a re-press; [#26](https://github.com/DanClypse/minelock/issues/26)).

### Mantling

#### REQ-MANTLE-01: Mantle

> Mantling onto ledges in front of and behind the player, mantle glide, superglide and glide wall jumps.

Moving toward a ledge and pressing or holding jump pulls the player onto it.

- AC-52: Given a player with a ledge in the direction of their movement input whose top is 0.81 to 4.06 blocks above their feet and has room to stand or crouch, when they press jump or hold it, then they end standing on the ledge after 4, 6, 8 or 10 ticks for tops up to 1.63, 2.44, 3.25 and 4.06 blocks (PARITY, climb time by ledge height).
- AC-53: Given the same ledge behind the player (they face away and hold the back key), then the mantle happens the same way.
- AC-54: Given a ledge top the player cannot stand on (fence top, a gap under 1.5 blocks of height, liquid, a block they cannot collide with), then no mantle happens.
- AC-55: Given a ledge whose edge is farther than 0.6 blocks from the player's collision box, then no mantle happens (pending [#13](https://github.com/DanClypse/minelock/issues/13)).
- AC-56: Given a mantling player, then no other movement action happens until the mantle ends, and a mantle costs no stamina.

#### REQ-MANTLE-02: Mantle glide, superglide and glide wall jump

- AC-57: Given a mantle, when the player holds crouch as it ends, then they leave it sliding at 0.443 b/t (mantle glide; PARITY 550 u/s, times `s`).
- AC-58: Given a mantle glide, when the player jumps on the first tick they can act, then they keep the glide's horizontal speed in the air (superglide).
- AC-59: Given a superglide next to a wall, when the player jumps, then it is a wall jump that keeps the glide's speed along the wall (glide wall jump).

### Wall jumping

#### REQ-WALL-01: Wall jump

> Wall jumping, corner boosts, edge boosts and fast climbing.

In the air near a wall, jump pushes off the wall. The push depends on the input direction and on how many wall jumps came before it.

- AC-60: Given an airborne player within reach of a wall (0.5 blocks, pending [#12](https://github.com/DanClypse/minelock/issues/12)), when they press jump holding toward the wall, then their vertical speed is set to 0.735 b/t (1.75 times vanilla's jump) and their speed away from the wall to 0.181 b/t (PARITY, wall jump 525 and 225 u/s).
- AC-61: Given the same, holding away from the wall, then the speed away from the wall is 0.250 b/t (PARITY, 310 u/s, times `s`).
- AC-62: Given a wall jump, then sideways speed along the wall is at most 0.081 b/t, and none when the player moved along the wall faster than 0.444 b/t before it; sideways input does nothing for 19 ticks (PARITY, sideways speed and input).
- AC-63: Given a second wall jump within 25 ticks of the first, then it launches weaker, never below 20% of full power; landing restores full power (PARITY, fatigue 1.25 s).
- AC-64: Given a wall jump, then it does not count toward the air jump limit.

#### REQ-WALL-02: Corner and edge boosts

- AC-65: Given an airborne player next to the outer vertical edge of a block, when they wall jump, then the push points from the closest point of the block to the closest point of the player's collision box, not along a face of the block (corner boost).
- AC-66: Given a player moving past a block's outer vertical edge, when they wall jump as they pass it, then they keep more of their forward speed than a wall jump off the middle of a face at the same speed (edge boost).

#### REQ-WALL-03: Fast climb

- AC-67: Given a player facing a wall whose top is within mantle reach of a wall jump's apex, when they hold forward and jump through a wall jump, then they mantle onto the top without releasing jump.

### Air strafing and bunnyhopping

#### REQ-AIR-01: Air strafing

> Air strafing and bunnyhopping (raw and slide bunnyhopping).

- AC-68: Given an airborne player at 0.30 b/t, when they hold a side key and turn toward it, then their path bends toward the view and their speed rises.
- AC-69: Given the same at 0.45 b/t, then the speed gained per tick is lower than at 0.30 b/t (PARITY, air strafe weakens above 450 u/s; 0.363 b/t; values pending [#11](https://github.com/DanClypse/minelock/issues/11)).

#### REQ-AIR-03: Speed in the air

While MineLock's mechanics are on, airborne players keep their horizontal speed far better than vanilla's air friction allows.

- AC-127: Given an airborne player with no keys held, then they lose between 0.95% and 1.15% of their horizontal speed per tick (vanilla loses about 9%; PARITY, air drag by speed, measured 0.200 to 0.215 of the speed per second with no key held, which is 1.0% to 1.07% per tick).
- AC-128: Given airborne players at 0.35 and 0.55 b/t with no keys held, then each loses a fraction of its speed per tick within the range of AC-127: there is no drag free band and no extra drag at high speed (PARITY, measured from 10.9 to 18.0 m/s, times `s`).

#### REQ-AIR-02: Bunnyhopping

- AC-70: Given a player landing at 0.5 b/t, when they jump on the landing tick, then they leave the ground with at least 98% of their landing speed (raw bunnyhop).
- AC-71: Given a sliding player, when they jump holding crouch and land, then they slide again on landing, keeping their speed (slide bunnyhop).
- AC-72: Given a slide bunnyhop whose slide lasted less than 10 ticks, except the first in a chain, then the jump loses up to 0.081 b/t of horizontal speed (PARITY, slide bunnyhop penalty).

### Vanilla movement states

#### REQ-STATE-01: Elytra, fluids, climbables and other vanilla states

> Elytra flight should only commence once a player has exhausted all available air jumps. Fluids should have a small grace period before MineLock movement is re-enabled. Ladders, vines and other climbables should reset the air-jump counter as Deadlock's ropes do.

In vanilla's own movement states MineLock steps aside and the player moves as in vanilla; the elytra waits for the air jumps, and climbables give them back.

- AC-130: Given a player gliding with an elytra, in water or lava, riding, on a ladder, vine, scaffolding or other climbable, flying in creative mode, in spectator mode, sleeping, in powder snow, levitating or in a riptide, then they move as in vanilla: no MineLock action starts, MineLock changes no speed, gravity or friction, and stamina keeps refilling.
- AC-131: Given a player who leaves water or lava, then MineLock's actions and air drag stay off until 10 ticks after their last tick in the fluid (fluid grace, a feel value tuned in play), and an airtime that starts in that time keeps every air jump and the air dash.
- AC-132: Given an airborne player wearing an elytra, away from walls, when they press jump while an air jump is possible (one left and enough stamina), then they air jump and no flight starts; when no air jump is possible, then elytra flight starts as in vanilla and no failed action feedback plays. With `airJumps` 0, the first press starts flight. Within reach of a wall, the press is a wall jump (AC-60).
- AC-133: Given an airborne player who has used their air jumps, when they climb a ladder, vine, scaffolding or other climbable, then their air jumps are restored, as Deadlock's ropes do; the air dash, the down dash and wall jump fatigue are not (PARITY, ropes: air jumps restored after a rope, measured; the air dash not measured).

### Stamina arc and movement interface

The arc's look and timing come from `docs/PARITY.md`, Interface. Mockups: [docs/mockups/hud-states.svg](mockups/hud-states.svg).

#### REQ-HUD-01: Arc geometry

> The stamina arc. An upside down arc under the crosshair, one section per point of maximum stamina.

The arc keeps Deadlock's proportions to the screen: its sizes are fractions of the screen height, the same at every GUI scale and aspect ratio, as Deadlock draws it. Minecraft's crosshair keeps its own size (15 GUI pixels), so the arc's size against it changes with the GUI scale.

- AC-73: Given any GUI scale (1 to 4 and auto) and window size from 854x480 to 3840x2160, then the arc's center is 0.0007 screen heights below the crosshair center, its middle radius is 0.0536 screen heights and its band 0.0077 screen heights thick, each within one screen pixel, and it is drawn at the screen's real pixel resolution, smoothly, not snapped to the GUI pixel grid (PARITY, stamina arc geometry).
- AC-74: Given 3 points of maximum stamina, then the arc has 3 sections of 28.5° with 3.1° gaps, 91.6° in all, symmetric around straight down, with straight radial ends.
- AC-75: Given any count from 1 to 10 points, then the sections share the 91.6° span, with 3.1° gaps up to 4 points and 2.2° gaps from 5: 2 sections of 44.2°, 4 of 20.6°, 5 of 16.6°, 7 of 11.2° (PARITY, stamina arc geometry; measured for 2, 3, 4, 5 and 7).
- AC-76: Given first person or the over the shoulder camera, then the arc stays centered under the crosshair.
- AC-77: Given the client option `hud.arcScale` from 0.5 to 2.0, then every size above scales by it.

#### REQ-HUD-02: Arc states

| State             | Look                                                                                                                                       | Timing                                                                      |
| ----------------- | ------------------------------------------------------------------------------------------------------------------------------------------ | --------------------------------------------------------------------------- |
| Full              | sections light grey `#B0ACAB`, full thickness                                                                                              | steady                                                                      |
| Spending          | every section collapses to the empty track, then the full ones regrow from the outer edge, overshoot to 1.2 times the thickness and settle | collapse in 1 frame; regrow 180 ms; settled at 195 ms                       |
| Recharging        | the lowest empty section fills from its left end in yellow `#B3A21E`; the rest of it shows the empty track                                 | as stamina refills                                                          |
| Section completes | the section turns light grey and the next starts                                                                                           | at once                                                                     |
| Depleted          | empty track everywhere, yellow fill on the lowest section                                                                                  | until refilled                                                              |
| Dash jump window  | the whole arc turns cyan `#44ADAC` and is drawn 1.2 times as thick, grown inward, then darkens over 33 ms back to its stamina state        | ticks 6 through 10 of a ground dash, only when 1 point is left for the jump |
| Empty track       | black at 30% opacity, along the outer 40% of the band                                                                                      | always under the sections                                                   |

- AC-78: Given each state above, when a client game test captures the HUD, then it matches the reviewed reference image for that state at GUI scales 1 to 4.
- AC-79: Given a dash with less than 1 point left after it, then the arc does not turn cyan.
- AC-80: Given the spending animation, then its timings hold within one frame at 60 frames per second.
- AC-81: Given a change of maximum stamina, then the sections redraw at the new count at once, keeping the current fractional stamina, cut to the new maximum when that is lower (PARITY, maximum stamina changes). Refill does not count past the maximum, unlike Deadlock's: MineLock's maximum is a server setting that players do not raise in play.
- AC-82: Given full stamina for any length of time, then the arc stays visible (PARITY, fading or hiding: none, measured; [#15](https://github.com/DanClypse/minelock/issues/15)). With the client option `hud.fadeWhenFull` on (default off), it fades out over 300 ms once stamina is full and `hud.fadeDelaySeconds` (default 5) have passed since stamina was last spent, or since joining when none was. Stamina that is still refilling keeps it visible. Spending stamina or a failed action shows it again at once and restarts the wait.

#### REQ-HUD-03: Readable on any scene and without color

- AC-83: Given a white scene (snow at noon) and a black scene (a cave without light), then every section state stays distinguishable in the reference captures; the client option `hud.arcOutline` (default on) draws a dark edge, 0.5 GUI pixels wide at 40% opacity, around each section.
- AC-84: Given the client option `a11y.shapeCues` (default off), then the recharging fill is drawn at 60% thickness and the failed action flash with a dashed outline, so no state differs from the next only by color; the dash jump window already differs by thickness.
- AC-85: Given the client option `hud.showNumber` (default off), then the current stamina shows as a number with one decimal under the arc.

#### REQ-HUD-04: Failed action feedback

- AC-86: Given a failed action (AC-14, AC-35), then the empty part of the arc flashes red `#A52F22` for 50 ms and fades by 90 ms, and the whole arc shakes sideways by 0.002 screen heights, alternating every frame or two, for 250 ms (PARITY, failed action).
- AC-87: Given a failed action, then a label in the player's language ("No stamina" in English) shows in white italic on a translucent red box, 0.142 by 0.029 screen heights, centered 0.327 screen heights below the crosshair, brighter for its first 100 ms, for 1.5 s after the last failed action (pending [#16](https://github.com/DanClypse/minelock/issues/16)).
- AC-88: Given the label's position would overlap the hotbar, health, hunger, armor, air or mount bars, the held item name or action bar text, then it moves up to the first position clear of them by 2 GUI pixels.

#### REQ-HUD-05: Vanilla HUD

- AC-89: Given any state, then no MineLock element covers a vanilla HUD element, and no vanilla element moves except as AC-136 says.
- AC-136: Given vanilla's attack indicator on the crosshair, when it would touch the arc, then it is drawn centered under the crosshair with its top 1 GUI pixel below the lowest point the arc reaches in any state; when it would not touch the arc, it stays in vanilla's place.

### Camera

Mockup: [docs/mockups/camera-framing.svg](mockups/camera-framing.svg).

#### REQ-CAM-01: Over the shoulder camera

> The over the shoulder third person camera is the primary way to play: shoulder offset, shoulder swap key, distance, collision with blocks, smoothing that never hides the player's intent, and a crosshair whose target (block or entity) matches what the player hits, with reach still measured from the player's eyes. When the camera is close, the player model fades so it never blocks the view.

- AC-90: Given the over the shoulder camera at 3440x1440, Minecraft's field of view at 74, standing on flat ground with a level view, then the player model's shoulders are centered 0.26 screen heights left of the crosshair and the top of its head is 0.01 above it; at field of view 60, 0.37 left and 0.07 above; each within 0.03 screen heights (PARITY, camera framing, Deadlock 90 and 75; pending [#17](https://github.com/DanClypse/minelock/issues/17)).
- AC-91: Given the shoulder swap key, then the player moves to the other side of the crosshair by the same offset within 6 ticks.
- AC-92: Given a block between the player's eyes and the camera's target position, then the camera stays in front of the block and never shows the inside of a block.
- AC-93: Given the crosshair over a block or entity within reach of the player's eyes, then the block outline and the attack or use target are what a ray from the player's eyes toward the point under the crosshair hits first; reach is measured from the eyes.
- AC-94: Given the camera within 0.8 blocks of the player model, then the model fades to at most 30% opacity.
- AC-95: Given turning or movement, then the camera follows with smoothing of at most 3 ticks of lag, and the crosshair always shows where an action will go.

#### REQ-CAM-02: Perspective cycle and other cameras

> The camera fits into Minecraft's perspective cycle and can be turned off in favor of another camera mod.

- AC-96: Given the perspective key (F5), then the cycle is first person, over the shoulder, third person back, third person front.
- AC-97: Given the client option `camera.enabled` off, or another camera mod detected (such as Shoulder Surfing Reloaded), then the over the shoulder camera is not in the cycle and MineLock leaves the camera alone.

#### REQ-CAM-03: First person

> First person stays fully playable with every mechanic.

- AC-98: Given first person, then every AC of the movement requirements passes, and the arc is centered under the crosshair.

### Controls

#### REQ-CTRL-01: Keys

> Controls: Deadlock's default keys where they do not break Minecraft's own, all rebindable in Minecraft's controls screen, with hold or toggle options.

Dash is vanilla's sprint key and crouch is vanilla's sneak key, so MineLock adds no movement key of its own and none conflicts with vanilla's defaults. While mechanics are on, sprinting is automatic and the sprint key dashes; on a server without MineLock it sprints, as in vanilla. Deadlock's positions (dash on Left Shift, crouch on Left Ctrl) are vanilla's two keys swapped, which MineLock offers and never forces.

| Action                                       | Vanilla default | Deadlock layout | Key              | Notes                                                     |
| -------------------------------------------- | --------------- | --------------- | ---------------- | --------------------------------------------------------- |
| Dash                                         | Left Ctrl       | Left Shift      | vanilla's sprint | sprints on a server without MineLock; sprint is automatic |
| Crouch, slide, down dash (double tap), sneak | Left Shift      | Left Ctrl       | vanilla's sneak  | hold or toggle: vanilla's Sneak option                    |
| Jump, air jump, wall jump, mantle            | Space           | Space           | vanilla's jump   |                                                           |
| Swap shoulder                                | O               | O               | MineLock's own   |                                                           |
| Perspective                                  | F5              | F5              | vanilla's        | over the shoulder joins the cycle                         |

- AC-99: Given a start of the game with vanilla's sprint on Left Ctrl and sneak on Left Shift and the client option `controls.offerDeadlockLayout` on, when the title screen first shows, then a screen offers Deadlock's layout with three buttons: "Swap" puts sprint (dash) on Left Shift and sneak (crouch) on Left Ctrl, with no conflict in the controls screen, and turns `controls.offerDeadlockLayout` off; "Keep vanilla keys" leaves the keys and offers again at the next start; "Don't show again" leaves the keys and turns `controls.offerDeadlockLayout` off. Given either key bound elsewhere, or the option off, then no offer shows.
  The offer, in the player's language (English shown):

```text
+------------------------------------------------------------+
|                   Deadlock's key layout                    |
|                                                            |
|   MineLock dashes with Sprint (Left Ctrl) and crouches     |
|   with Sneak (Left Shift). Deadlock puts dash on Left      |
|   Shift and crouch on Left Ctrl. Swap the two keys?        |
|   You can change them later in Controls.                   |
|                                                            |
|  [ Swap ]   [ Keep vanilla keys ]   [ Don't show again ]   |
+------------------------------------------------------------+
```

- AC-100: Given the config screen's restore button, then sprint (dash) returns to Left Ctrl and sneak (crouch) to Left Shift, with no conflict.
- AC-101: Given any MineLock action, then its key is rebindable in Minecraft's controls screen and the binding persists across restarts: dash and crouch through vanilla's sprint and sneak keys, the shoulder swap through MineLock's own.
- AC-102: Given vanilla's Sneak set to Toggle, then crouch and slide toggle too.
- AC-137: Given vanilla's Sprint set to Toggle and mechanics on, then each press of the sprint key dashes once, as with Hold.

### Feedback

#### REQ-FX-01: Sound, particles and camera motion

> Feedback for every action through sound, particles and camera motion, each with its own toggle. Sounds are our own or vanilla, never Valve's.

- AC-103: Given each action (ground dash, air dash, down dash, dash jump, air jump, slide start and loop, mantle, wall jump, landing from a slide), then it plays a vanilla or MineLock sound, heard by nearby players too.
- AC-104: Given sprinting, sliding, a dash and a wall jump, then particles show them: light speed streaks while sprinting, a dust trail while sliding, a trail during a dash, a dust ring at the wall.
- AC-105: Given a ground dash, then the camera lags behind the player by up to 0.2 s and catches up, and a slide lowers the camera smoothly to crouched eye height.
- AC-106: Given the client options `fx.sounds`, `fx.particles` and `fx.cameraMotion`, then each turns its kind of feedback off for that player alone.

### Multiplayer

#### REQ-MP-01: Server and client

> Mechanics work when MineLock is installed on both client and server. On a vanilla server, the client turns MineLock's mechanics off and plays normally. A vanilla client on a MineLock server plays normally.

- AC-107: Given a MineLock client on a MineLock server, then every movement AC passes, and other players see the moves.
- AC-108: Given a MineLock client on a server without MineLock, then within 20 ticks of joining no MineLock movement mechanic or arc is active, the dash key sprints, the over the shoulder camera stays available, and the player is never kicked for movement.
- AC-109: Given a vanilla client on a MineLock server, then it joins and plays as on a vanilla server.
- AC-110: Given a client that sends a dash with too little stamina, more air jumps than allowed, or a dash during a cooldown, then the server refuses it and corrects the client's position and stamina within 2 ticks.
- AC-111: Given a round trip time of 100 ms, then a ground dash, a dash jump and a wall jump on flat ground cause no visible correction.

#### REQ-MP-02: Settings agreement

> Client and server agree on settings at login; the server's values win for anything that affects gameplay, and the server can lock any of them.

- AC-112: Given a server and a client with different gameplay values, then at login the client uses the server's values for every key with side "server" in the config matrix.
- AC-113: Given a server that locks a client key, then the client uses the server's value and the config screen shows the option as locked.

### Configuration

#### REQ-CFG-01: Config files and screen

> One config file per side, a config screen built without dependencies, and defaults that match Deadlock after conversion.

- AC-114: Given a first start, then the client writes `config/minelock-client.json` and the server `config/minelock-server.json` with the defaults below, and a hand edited value outside its range is clamped to the range and reported in the log.
- AC-115: Given Mod Menu absent, then the config screen opens from a button in Minecraft's Options screen; given Mod Menu present, from its list too. The screen needs no other mod.
- AC-116: Given the config screen, then it has the pages Gameplay, Stamina, Camera, Interface, Feedback, Controls and Accessibility (mockup: [docs/mockups/config-screen.svg](mockups/config-screen.svg)).

#### Config matrix

Keys are contracts: renaming or removing one is a breaking change. "Lock" says whether a server can force the value on clients.

| Key                                                                                                    | Side   | Default                                                                     | Range                | Lock | Page          |
| ------------------------------------------------------------------------------------------------------ | ------ | --------------------------------------------------------------------------- | -------------------- | ---- | ------------- |
| `enabled`                                                                                              | server | true                                                                        | true, false          | n/a  | Gameplay      |
| `speedScale`                                                                                           | server | 0.635                                                                       | 0.3 to 1.5           | n/a  | Gameplay      |
| `airJumps`                                                                                             | server | 1                                                                           | 0 to 5               | n/a  | Gameplay      |
| `airDashes`                                                                                            | server | 1                                                                           | 0 to 5               | n/a  | Gameplay      |
| `fallDamage`                                                                                           | server | moves                                                                       | moves, vanilla, none | n/a  | Gameplay      |
| `sprintHunger`                                                                                         | server | true                                                                        | true, false          | n/a  | Gameplay      |
| `mechanics.dash`, `.dashJump`, `.downDash`, `.airJump`, `.slide`, `.mantle`, `.wallJump`, `.airStrafe` | server | true                                                                        | true, false          | n/a  | Gameplay      |
| `stamina.max`                                                                                          | server | 3                                                                           | 1 to 10              | n/a  | Stamina       |
| `stamina.secondsPerPoint`                                                                              | server | 4.5                                                                         | 0.5 to 30            | n/a  | Stamina       |
| `stamina.cost.dash`, `.airJump`, `.dashJump`                                                           | server | 1.0                                                                         | 0 to 3               | n/a  | Stamina       |
| `stamina.cost.downDash`, `.wallJump`                                                                   | server | 0.5                                                                         | 0 to 3               | n/a  | Stamina       |
| `stamina.creativeUnlimited`                                                                            | server | true                                                                        | true, false          | n/a  | Stamina       |
| `locks`                                                                                                | server | empty                                                                       | client keys          | n/a  | n/a           |
| `camera.enabled`                                                                                       | client | true                                                                        | true, false          | yes  | Camera        |
| `camera.side`                                                                                          | client | right                                                                       | left, right          | yes  | Camera        |
| `camera.offset`                                                                                        | client | 0.9 blocks (pending [#17](https://github.com/DanClypse/minelock/issues/17)) | 0 to 2 blocks        | yes  | Camera        |
| `camera.distance`                                                                                      | client | 2.3 blocks (pending [#17](https://github.com/DanClypse/minelock/issues/17)) | 1 to 6 blocks        | yes  | Camera        |
| `camera.smoothing`                                                                                     | client | 2 ticks                                                                     | 0 to 3 ticks         | yes  | Camera        |
| `hud.arcScale`                                                                                         | client | 1.0                                                                         | 0.5 to 2.0           | yes  | Interface     |
| `hud.arcOutline`                                                                                       | client | true                                                                        | true, false          | yes  | Interface     |
| `hud.fadeWhenFull`                                                                                     | client | false                                                                       | true, false          | yes  | Interface     |
| `hud.showNumber`                                                                                       | client | false                                                                       | true, false          | yes  | Interface     |
| `fx.sounds`, `fx.particles`, `fx.cameraMotion`                                                         | client | true                                                                        | true, false          | yes  | Feedback      |
| `a11y.shapeCues`                                                                                       | client | false                                                                       | true, false          | yes  | Accessibility |
| `a11y.reduceCameraMotion`                                                                              | client | false                                                                       | true, false          | yes  | Accessibility |
| `a11y.reduceShake`                                                                                     | client | false                                                                       | true, false          | yes  | Accessibility |
| `a11y.noFovChange`                                                                                     | client | false                                                                       | true, false          | yes  | Accessibility |
| `controls.offerDeadlockLayout`                                                                         | client | true                                                                        | true, false          | no   | Controls      |
| `hud.fadeDelaySeconds`                                                                                 | client | 5.0                                                                         | 0 to 60              | yes  | Interface     |

The Controls page lists the keys MineLock uses, the restore button of AC-100 and `controls.offerDeadlockLayout`.

### Accessibility

#### REQ-A11Y-01: Motion and color

> Accessibility: options to reduce camera motion, field of view changes and screen shake; a stamina meter readable without relying on color.

- AC-117: Given `a11y.reduceCameraMotion`, then the camera motion of AC-105 is at most a quarter as large.
- AC-118: Given `a11y.reduceShake`, then the arc does not shake on a failed action (the red flash and label stay).
- AC-119: Given `a11y.noFovChange`, then no MineLock action changes the field of view, whatever vanilla's FOV effects slider says.
- AC-120: Given `a11y.shapeCues`, then the recharging fill and the failed action flash differ from their neighbors by shape (AC-84).

## Non-functional requirements

### REQ-NFR-01: No other mods

- AC-121: Given the shipped jar, then its `fabric.mod.json` depends only on `minecraft` 26.1.2, `fabricloader` and `java` 25, and it holds no nested jars or test classes.

### REQ-NFR-02: Cost

- AC-122: Given a server with 20 players moving and dashing, then MineLock adds at most 0.05 ms of server time per player per tick on average.
- AC-123: Given the client, then MineLock's HUD and camera add at most 0.2 ms per frame at 3440x1440.
- AC-124: Given a player moving, then MineLock sends at most 1 packet per tick per player, each under 64 bytes, and none while standing still.

### REQ-NFR-03: Language

- AC-125: Given any text MineLock shows, then it comes from a translation key, with English provided.

## Clarifications

| Phrase                       | Readings                                                                    | Chosen                                                                                                                                                                                                                                                                                                                           |
| ---------------------------- | --------------------------------------------------------------------------- | -------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Hero size against the player | hero heights vary from 1.54 to 2.16 m                                       | 1 block per meter for lengths and heights (PARITY, unit conversion; median hero 1.84 m)                                                                                                                                                                                                                                          |
| Walking and sprinting speeds | Deadlock's (6.8 and 8.4 b/s) or vanilla's (4.32 and 5.61 b/s)               | vanilla's, chosen by the owner. Every other horizontal speed and distance is Deadlock's times `s = 0.635` (vanilla walk over Deadlock walk), server option `speedScale`; times stay Deadlock's                                                                                                                                   |
| Vertical motion              | Deadlock's gravity and jump, or vanilla's                                   | vanilla's gravity and jump (1.25 blocks, so one block steps work); other vertical speeds keep their ratio to Deadlock's jump of 300 u/s                                                                                                                                                                                          |
| Ground acceleration          | Deadlock's factor 4, or vanilla's                                           | vanilla's, matching vanilla speeds                                                                                                                                                                                                                                                                                               |
| Hunger                       | none, vanilla sprint drain, or a cost per dash                              | vanilla sprint drain, sprint blocked at 6 food points (3 shanks) or less, as vanilla; dashes cost stamina only, chosen by the owner                                                                                                                                                                                              |
| Key layout                   | vanilla positions or Deadlock's                                             | dash on vanilla's sprint key and crouch on vanilla's sneak key, chosen by the owner; Deadlock's positions (dash on Shift, crouch on Ctrl) are offered at each start while both keys sit on vanilla's defaults, until the player swaps them or picks "Don't show again" (AC-99); keys a player changed are never touched          |
| Layout offer                 | a chat message or a screen with buttons                                     | a screen over the title screen, so the owner's three choices are buttons; it shows before any world loads                                                                                                                                                                                                                        |
| Fall damage                  | none, vanilla, or measured from the last move                               | measured from the last air jump, wall jump or mantle, chosen by the owner; the air dash also resets it because it holds altitude (MineLock's choice)                                                                                                                                                                             |
| Crouch speed                 | vanilla sneaking (1.30 b/s) or Deadlock's crouch walk                       | Deadlock's, 70% of walking (3.02 b/s), on the sneak key; edge stopping stays vanilla's (AC-06)                                                                                                                                                                                                                                   |
| Sprint direction             | forward only (vanilla) or any direction                                     | any direction: Deadlock's sprint is passive                                                                                                                                                                                                                                                                                      |
| Firing stops sprint          | attacking or using items                                                    | using items (bows, food, shields); melee attacks do not                                                                                                                                                                                                                                                                          |
| Slide threshold              | 350 u/s times `s` is 5.64 b/s, just above vanilla sprint (5.61)             | 5.5 b/s, so a sprint can slide on flat ground, as the wiki's slide from a run describes                                                                                                                                                                                                                                          |
| Slopes                       | Minecraft has no sloped blocks                                              | a run of stairs, slabs or other steps descending in the direction of travel                                                                                                                                                                                                                                                      |
| Mantling behind the player   | facing away from the ledge                                                  | moving toward the ledge with the back key while facing away (AC-53)                                                                                                                                                                                                                                                              |
| Hero values                  | per hero groups                                                             | the middle group and the median hero (ground dash 0.68 s, air dash 0.47 s). Measured values come from Kelvin, in the slow group (ground dash 0.72 s), and are used as measured: AC-20, AC-26 and AC-126 may sit about 5% below the median hero                                                                                   |
| Sprint bonus                 | the wiki's two step ramp or the data's 1.6 m/s                              | replaced by vanilla sprint speed                                                                                                                                                                                                                                                                                                 |
| Out of stamina label         | Deadlock's wording                                                          | our own wording, "No stamina"                                                                                                                                                                                                                                                                                                    |
| Arc size                     | fixed fraction of the screen (Deadlock) or relative to the crosshair        | a fixed fraction of the screen height, as Deadlock draws it at every resolution and aspect ratio, chosen by the owner ([#82](https://github.com/DanClypse/minelock/issues/82)); `hud.arcScale` scales it. Minecraft's crosshair keeps its size                                                                                   |
| Fade delay                   | seconds since stamina was last spent, or seconds at full stamina            | seconds since the last spend, as the owner asked, but never before the meter is full, so a refilling section is never hidden; with a delay shorter than the refill, the arc fades as soon as the meter is full (AC-82)                                                                                                           |
| Attack indicator             | vanilla's place, which the arc meets at the largest GUI scale, or moved     | moved below the arc only while it would touch it, chosen by the owner (AC-136)                                                                                                                                                                                                                                                   |
| Field of view                | Deadlock's setting against Minecraft's                                      | Deadlock's 90 is Minecraft's 74 and 75 is 60 (both vertical), reading Deadlock's value as horizontal at 4:3; read at the screen's own 21:9 shape, 90 would be about 45° vertical (pending [#17](https://github.com/DanClypse/minelock/issues/17)). The camera's place changes with the field of view, as Deadlock's does (AC-90) |
| Sprint and field of view     | vanilla widens the view while sprinting                                     | MineLock's automatic sprint does not change the field of view (AC-129); other vanilla effects follow vanilla's FOV effects slider                                                                                                                                                                                                |
| Arc outline                  | Deadlock draws none                                                         | a dark edge by default, for snow and sky; can be turned off                                                                                                                                                                                                                                                                      |
| Failed air jump drag penalty | in the data, units unclear                                                  | left out; see Non-goals                                                                                                                                                                                                                                                                                                          |
| Elytra and air jumps         | vanilla starts flight on the first jump in the air, or air jumps come first | air jumps first, then flight, chosen by the owner (AC-132)                                                                                                                                                                                                                                                                       |
| Fluids                       | swimming only, or any contact with water or lava                            | in water or lava as vanilla counts it (the player's feet in the fluid), with 10 ticks of grace after leaving, chosen by the owner; the length is a feel value with no config key (AC-131)                                                                                                                                        |
| Climbables                   | Deadlock's ropes against Minecraft's climbable blocks                       | vanilla's climbable blocks (ladders, vines, scaffolding and the others vanilla climbs) restore air jumps as ropes do, chosen by the owner; climbing itself stays vanilla (AC-133)                                                                                                                                                |
| Air jump speed               | the data's 75% of the ground jump (225 u/s) or the measured 505 u/s         | the measured 505 u/s, chosen by the owner ([#22](https://github.com/DanClypse/minelock/issues/22)). With vanilla fall damage measured from the air jump (AC-39), an air jump at the top of a ground jump falls 4.43 blocks and costs 1 damage; at the top of a dash jump, 5.51 blocks and 2 damage                               |

## Non-goals

- Ziplines, ropes, jump pads, runes, heavy melee and its cancels, and anything from items or heroes.
- NeoForge and Forge.
- Per hero values: MineLock has one set of values.
- Deadlock's penalty on ground jumps after failed air jumps, until its units are known.
- Item, hero and combat interface (ammunition, abilities, health bars).
- Any Valve asset, sound, text or code.

## Prior art

Checked 2026-12-15 on Modrinth (version listings), GitHub (repositories and forks) and CurseForge.

| Product                   | Does                                                                | Differs                                                                                            |
| ------------------------- | ------------------------------------------------------------------- | -------------------------------------------------------------------------------------------------- |
| Momentum                  | parkour states: slide, prone, wall slide, hang, climb, vault, dodge | needs Fabric API and Player Animation Library; no stamina, air jumps or Deadlock mantle; no camera |
| Enhanced Movement         | double jump, directional dash, ledge grab                           | needs Fabric API; no stamina, slide, wall jump, air strafe or camera                               |
| Mobility Modifications    | dash, wall jump, climb, crawl, paid with hunger                     | needs Fabric API, all rights reserved; no stamina arc, slide or air jump                           |
| Minehop                   | Counter-Strike style air strafing and bunnyhopping                  | needs Fabric API, all rights reserved; strafing only                                               |
| Wall-Jump TXF             | wall cling and jump, double jump, speed boost                       | no stamina, dash, slide or mantle                                                                  |
| CoffeeG's Double Jump     | double jump, leap, wall bounce                                      | needs FokusAPI; no stamina, slide or mantle                                                        |
| Ninja Moves               | rolls, climbing, wall jumps, wall runs                              | no stamina or dashes                                                                               |
| PEAKcraft                 | stamina, wall climb, slide, mantle                                  | NeoForge 1.21.1; based on another game                                                             |
| Shoulder Surfing Reloaded | over the shoulder camera                                            | camera only, needs Fabric API and Forge Config API Port; MineLock steps aside when it is present   |

No mod brings Deadlock's movement set, with its stamina arc, without dependencies.

## Glossary

- **Airtime**: the time from leaving the ground to landing.
- **Arc**: the stamina meter under the crosshair, one section per point.
- **b/t**: blocks per tick; 1 b/t is 20 blocks per second.
- **Dash jump window**: ticks 6 through 10 of a ground dash (0.30 to 0.55 s), when a jump becomes a dash jump.
- **Low friction phase**: the first ticks of a slide, before friction rises.
- **Mantle**: climbing onto a ledge by moving toward it and jumping.
- **`s`**: the speed scale, 0.635 by default: vanilla walking speed over Deadlock's.
- **Screen height**: the window's height in pixels; HUD sizes from Deadlock are given as fractions of it.
- **Stamina point**: one section of the arc; actions cost whole or half points.
- **u**: a Deadlock distance unit; 39.37 u are 1 m.
