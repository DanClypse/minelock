# Parity with Deadlock

What MineLock matches, in Deadlock's numbers and in Minecraft's, with the source and confidence of each value. The spec's acceptance criteria take their numbers from here. Behavior is described in our own words; no Valve text, code or assets are copied (see `.claude/rules/minelock.md`).

## Sources

| Id  | Source                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                          |
| --- | --------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| W   | deadlock.wiki pages, read 2026-12-15 at these revisions: Stamina 248022, Walking 95057, Sprinting 218814, Dashing 248428, Strafe Dashing 148630, Dash Jumping 245312, Dash Sliding 148632, Short Dash Crouch Cancelling 148633, Instant Air Dash 148634, Jumping 78567, Crouching 83995, Sliding 209474, Crouch Gliding 58455, Mantling 83993, Mantle Glide 83994, Superglide 53988, Glide Wall Jump 53993, Wall Jumping 180651, Corner Boost 228145, Edge Boost 58442, Fast Climb 58441, Air Strafing 58443, Raw Bunnyhopping 58452, Slide Bunnyhopping 248429 |
| H   | deadlock.wiki `Data:HeroData.json`, revision 246697 (2026-11-30): per hero movement values; 44 selectable heroes                                                                                                                                                                                                                                                                                                                                                                                                                                                |
| C1  | Owner capture: stamina arc and crosshair, full stamina, 3 sections, native 1440p crop                                                                                                                                                                                                                                                                                                                                                                                                                                                                           |
| C2  | Owner captures: arc recharging (yellow section), arc during the dash jump window (cyan), heroes with 2 and 4 sections (low resolution)                                                                                                                                                                                                                                                                                                                                                                                                                          |
| V1  | Owner recording: one ground dash, 3440x1440, about 61 frames per second, with a faster stamina refill enabled in the sandbox (refill timing from it is not used)                                                                                                                                                                                                                                                                                                                                                                                                |
| V2  | Owner recording: a hero with 3 stamina and no stamina items (4.5 s per bar in H) spends all stamina and tries to dash while empty, 3440x1440, about 61 frames per second, normal refill                                                                                                                                                                                                                                                                                                                                                                         |
| C3  | Owner screenshots: the same spot in the sandbox at field of view 90 and 75, 3440x1440, hero standing, view close to level                                                                                                                                                                                                                                                                                                                                                                                                                                       |
| D   | Deadlock data files in `game/citadel/pak01_dir.vpk`, read 2026-12-15 with Source 2 Viewer CLI 21.2 (MIT): `scripts/abilities.vdata_c` (CRC 002ef57f37; the jump, dash, slide and mantle abilities), `scripts/heroes.vdata_c` (CRC 009e7589bb; the base hero). Only numbers are recorded, described in our own words                                                                                                                                                                                                                                             |
| R   | A fan compilation of hero heights (2026), read from the official character reference sheets on deadlock.wiki: 44 heroes, unofficial and approximate; and a fan made lineup image of the heroes to scale, used only to check that the heights agree                                                                                                                                                                                                                                                                                                              |
| M10 | Owner recording for [#10](https://github.com/DanClypse/minelock/issues/10), 2026-12-17: Kelvin at station 1 (below); 5 jumps with an air dash at the top, 5 dash jumps and 5 ground dashes, no keys held after each move; 3440x1440 at 60 frames per second with `cl_showpos 1`, read frame by frame with `tools/parity` (3283 of 3419 frames readable). Speeds are the overlay's. Vertical motion comes from the camera's height, which follows the hero's (a parabola fits it within 0.4 u), so horizontal speed in the air is derived from both              |

Confidence: **measured** (from C, V or M, by pixel or frame count), **documented** (W, H or D), **derived** (computed from documented values), **estimated** (no source states it; a reasoned default, linked to the issue that measures it).

## Unit conversion

- Length: 1 m is 39.37 Source units (u). MineLock uses `k` blocks per meter, `k = 1.8 / hero height in m`, so a hero and a Minecraft player have the same proportions. Heroes are 1.84 m tall at the median (half of them between 1.72 and 1.92 m; 1.54 to 2.16 m apart from the two small heroes), which gives `k = 0.978` (R, documented, unofficial). MineLock uses `k = 1.0`: it is within 2.2% of the median, inside the 5% tolerance, keeps meters and blocks interchangeable, and matches one hero exactly (Kelvin, 1.80 m, the same height as a Minecraft player). Every converted value below uses `k = 1.0`. Heights in R are model heights; the collision height is in none of the sources (estimated from the model heights, [#9](https://github.com/DanClypse/minelock/issues/9)).
- D sets a step height of 24 u (0.61 m) and a collision radius of 28 u (0.71 m) only on two heroes; the base hero's values are not in the data files. Vanilla's step height is 0.6 blocks.
- Time: seconds stay seconds. Deadlock simulates at 64 ticks per second (W, Dashing: 28 ticks are 0.44 s); Minecraft at 20. Ticks are `round(seconds x 20)`, so any time is matched to within 25 ms and the tolerance for times is 1 tick.
- Speed: blocks per tick = `k x m/s / 20`. Acceleration: blocks per tick squared = `k x m/s² / 400`.
- Default tolerances unless a row says otherwise: distances and speeds within 5%, times within 1 tick.
- Speed scale: the spec keeps vanilla's walking and sprinting speeds and scales every other horizontal speed and distance by `s = 4.317 / 6.8 = 0.635` (vanilla walk over Deadlock walk), while vertical speeds keep their ratio to vanilla's jump. The Minecraft columns below are before this scale (`s = 1`); the spec gives the scaled numbers.
- Vanilla Minecraft figures in the tables are for comparison only; the design confirms them in the 26.1.2 sources.

## Measurement stations

Spots in Deadlock's sandbox where the owner's measurements start, each set up by `tools/parity/cfg/minelock_station_<n>.cfg` (feet position and view, from `getpos_exact` in the console log).

| Station | Map                 | Position (u) and view (degrees)                 | Geometry                                                                                           | Source           |
| ------- | ------------------- | ----------------------------------------------- | -------------------------------------------------------------------------------------------------- | ---------------- |
| 1       | `new_player_basics` | 1812.66, -1100.91, 0.06; pitch 2.38, yaw 179.41 | flat open ground along the view for at least 21 m; the ground is about 8 u (0.2 m) lower 25 m away | console log, M10 |

## Movement

### Walking and sprinting

| Value                       | Deadlock                                  | Minecraft (k = 1)   | Source, confidence |
| --------------------------- | ----------------------------------------- | ------------------- | ------------------ |
| Walk speed                  | 6.8 m/s (median; heroes range 6.2 to 8.2) | 0.34 b/t (6.8 b/s)  | H, documented      |
| Acceleration factor         | 4 per second (same for all heroes)        | 4 per second        | H, documented      |
| Sprint bonus                | +1.6 m/s (29 of 44 heroes)                | +0.08 b/t           | H, W, documented   |
| Sprint speed (walk + bonus) | 8.4 m/s                                   | 0.42 b/t (8.4 b/s)  | derived            |
| Crouch walk speed           | 4.75 m/s                                  | 0.2375 b/t          | H, W, documented   |
| Sprint lockout after damage | 3 s                                       | 60 ticks            | W, documented      |
| Vanilla walk and sprint     |                                           | 4.317 and 5.612 b/s | comparison         |

Behavior: sprinting is automatic (no key); it stops while firing and for 3 s after taking damage. Speeds ramp up and down through the acceleration factor (reading it as a Source style accelerate value is estimated; D does not say). W, Sprinting also describes the sprint bonus as reached in two steps (an instant part, then a slower climb); H gives only the 1.6 m/s total, which MineLock uses.

Conflict for the spec: at `k = 1` a hero walks 1.58 times as fast as a vanilla player. The spec decides how this relates to Minecraft's sprint and hunger.

### Stamina

| Value                           | Deadlock                                                                                       | Minecraft (k = 1) | Source, confidence            |
| ------------------------------- | ---------------------------------------------------------------------------------------------- | ----------------- | ----------------------------- |
| Maximum stamina                 | 3 (32 of 44 heroes; range 2 to 4)                                                              | 3                 | H, documented                 |
| Time to refill one point        | 4.5 s (36 of 44 heroes)                                                                        | 90 ticks          | H, documented                 |
| Measured refill time            | 4.6 s per section, linear                                                                      | 92 ticks          | V2, measured (within 3% of H) |
| Delay before refill starts      | none; refill continues through dashes and failed attempts                                      | 0 ticks           | V2, measured                  |
| Refill slowed by wall jumps     | 25% slower for 5 s after each wall jump; repeated wall jumps stack                             | 100 ticks         | D (jump ability), documented  |
| Points refilling at once        | one, the lowest empty one                                                                      | one               | V2, C2, measured              |
| Ground dash, air dash, air jump | 1                                                                                              | 1                 | W, documented                 |
| Dash jump                       | 2 in total (1 for the dash, 1 for the jump)                                                    | 2                 | W, documented                 |
| Down dash                       | 0.5                                                                                            | 0.5               | W, documented                 |
| Wall jump                       | 0 for the first in the air, 0.5 for each further one before landing; not possible at 0 stamina | same              | W, documented                 |
| Jump, slide, mantle, bunnyhop   | 0                                                                                              | 0                 | W, documented                 |

Stamina is fractional: a dash with 1.98 points leaves 0.98, shown as one partly refilled section (V2).

### Dashing

| Value                             | Deadlock                                                                                                                                                                                                                           | Minecraft (k = 1)                            | Source, confidence                                                  |
| --------------------------------- | ---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | -------------------------------------------- | ------------------------------------------------------------------- |
| Ground dash distance              | 10 m (all heroes)                                                                                                                                                                                                                  | 10 blocks                                    | H, documented                                                       |
| Ground dash duration              | 0.68 s (middle group; 0.62 and 0.72)                                                                                                                                                                                               | 14 ticks                                     | H, W, documented                                                    |
| Ground dash speed                 | 14.7 m/s, constant along the dash. Kelvin: 546.80 u/s (13.89 m/s), constant for 0.70 s, which is 10 m over 0.72 s (the slow group)                                                                                                 | 0.735 b/t (Kelvin 0.694)                     | H, D (base hero), documented; W gives a 579 u/s peak; M10, measured |
| Air dash distance                 | 8 m. Kelvin from the top of a jump: 5.6 m while holding altitude, 8.7 m to the landing                                                                                                                                             | 8 blocks (Kelvin 5.6 while holding altitude) | H, documented; M10, measured                                        |
| Air dash duration                 | 0.47 s (0.43 and 0.51). Kelvin holds altitude for 0.46 s                                                                                                                                                                           | 9 ticks                                      | H, W, documented; M10, measured                                     |
| Air dash speed                    | 17 m/s. Kelvin from the top of a jump (almost no horizontal speed): 502 u/s (12.76 m/s) at once, falling to 461 u/s (11.71 m/s) by the end of the hold, about the rate of the air drag below                                       | 0.85 b/t (Kelvin 0.638 to 0.586)             | H, documented; M10, measured                                        |
| Air dash speed cap along velocity | about 700 u/s (17.8 m/s)                                                                                                                                                                                                           | 0.89 b/t                                     | W, documented (approximate)                                         |
| Air dashes per airtime            | 1 (down dash counted apart, also 1)                                                                                                                                                                                                | 1                                            | W, documented                                                       |
| Down dash double tap window       | 0.44 s                                                                                                                                                                                                                             | 9 ticks                                      | W, documented                                                       |
| Air dash end speed                | D: 20% of the dash's added speed is kept. M10 shows no drop when the hold ends: the speed carries on, less air drag                                                                                                                | same                                         | D (dash ability), documented; contradicted by M10, measured         |
| Air control during an air dash    | 40% lower                                                                                                                                                                                                                          | same                                         | D (dash ability), documented                                        |
| Drag right after a dash           | extra drag for 0.1 s                                                                                                                                                                                                               | 2 ticks                                      | D (dash ability), documented; strength 4.0, unit unclear            |
| Air drag by speed                 | proportional to speed: 0.21 per second from 17.8 to 14.4 m/s (a steady 135.6 u/s², 3.44 m/s²), 0.24 per second from 11.6 to 10.9 m/s. No drag free band below 12 m/s was seen, unlike D's band (none below 12 m/s, full at 14 m/s) | 1.05% to 1.2% of the speed per tick          | M10, measured; below 10.9 m/s estimated as the same                 |
| Dash duration (generic)           | 0.6 s                                                                                                                                                                                                                              | 12 ticks                                     | D (dash ability); unclear, H's per hero 0.68 s is used              |

Behavior: a ground dash replaces the current velocity with a fixed one in the input direction (any angle) and ends at walking speed. An air dash adds to the current velocity, holds altitude for its duration, and is limited by the speed cap only along the current direction of travel, so dashing at an angle (strafe dash) keeps more speed. Double tapping crouch in the air dashes downward. Crouching during a ground dash turns it into a slide (dash slide); a short crouch cancels the dash early (short dash crouch cancel). Dashing right after a jump (instant air dash) skips the slowdown at the end of a dash. The ground dash covers its distance at a constant rate (D, base hero; M10). An air dash from rest sets the horizontal speed, which then slows only by air drag, and the hero keeps it when the hold ends (M10). The down dash's speed is not measured yet ([#10](https://github.com/DanClypse/minelock/issues/10)).

### Dash jumping

| Value                         | Deadlock                                                                                                                                              | Minecraft (k = 1)                       | Source, confidence                                                                            |
| ----------------------------- | ----------------------------------------------------------------------------------------------------------------------------------------------------- | --------------------------------------- | --------------------------------------------------------------------------------------------- |
| Window opens after dash start | 0.3 s (0.29 s measured)                                                                                                                               | 6 ticks                                 | D (jump ability), W, documented; V1, V2, measured                                             |
| Window length                 | 0.25 s (closes 0.55 s after the dash starts)                                                                                                          | 5 ticks                                 | D (jump ability), V1, V2; W also gives 0.2 s (Dashing), which D and the recordings contradict |
| Speed after a dash jump       | 813 u/s (20.65 m/s), set, not added. M10: 804 to 812 u/s in total at takeoff, of which 703 u/s (17.86 m/s) is horizontal, so W's figure is the total  | 1.03 b/t in total; 0.893 b/t horizontal | W, documented; M10, measured                                                                  |
| Vertical speed                | 425 u/s (10.80 m/s); M10 gives 420 u/s from the height and gravity                                                                                    | 0.540 b/t                               | D (jump ability), documented; M10, measured                                                   |
| Height                        | 110 u (2.78 m)                                                                                                                                        | 2.78 blocks                             | M10, measured (109.5 to 109.7 u in 5 runs); 112 u from 425 u/s and the gravity below          |
| Distance                      | 19 m (D, from where is not said). Kelvin with no keys held after takeoff: 16.6 m from takeoff to landing in 1.02 s, 21.0 m from the start of the dash | 16.6 blocks from takeoff                | D (jump ability), documented; M10, measured                                                   |

Behavior: only a ground dash opens the window, and it stays open after leaving the ground. A jump outside the window gets a speed limit of 250 u/s (6.35 m/s, 0.318 b/t; D, meaning inferred). A coyote dash jump does not use the air jump. Jumping before the window locks the dash jump out for that dash. The window is shown only when the jump is affordable: with less than 1 point left after the dash, V2 shows no cyan flash.

### Jumping

| Value                                    | Deadlock                                                                                                | Minecraft (k = 1) | Source, confidence                                                          |
| ---------------------------------------- | ------------------------------------------------------------------------------------------------------- | ----------------- | --------------------------------------------------------------------------- |
| Ground jump speed                        | 300 u/s (7.62 m/s)                                                                                      | 0.381 b/t         | D (jump ability), documented; W gives 295 u/s                               |
| Ground jump height                       | W: 45 u (1.14 m). Kelvin: 53.7 u (1.36 m), close to what 300 u/s gives under the gravity below (55.9 u) | 1.36 blocks       | W, documented; M10, measured                                                |
| Gravity                                  | 805 u/s² (20.4 m/s²); W's jump height would imply 1000 u/s²                                             | 0.0511 b/t²       | M10, measured (804 to 807 u/s² in 5 dash jumps); gravity itself is not in D |
| Air jumps per airtime                    | 1                                                                                                       | 1                 | W, documented                                                               |
| Air jump speed                           | 75% of the ground jump: 225 u/s (5.72 m/s)                                                              | 0.286 b/t         | D (jump ability), documented                                                |
| Air jump height                          | about 31 u (0.80 m)                                                                                     | 0.80 blocks       | derived from 225 u/s and the measured gravity                               |
| Time between jumps                       | 0.15 s                                                                                                  | 3 ticks           | D (jump ability), documented                                                |
| Jump after leaving a ledge (coyote time) | 0.15 s                                                                                                  | 3 ticks           | D (jump ability), documented                                                |
| Failed air jump penalty                  | strong air drag on the next ground jumps, worst after 3, reset after 0.5 s on the ground                | 10 ticks          | D (jump ability), documented                                                |
| Vanilla jump height                      |                                                                                                         | 1.25 blocks       | comparison                                                                  |

### Crouching and sliding

| Value                                          | Deadlock                                                                  | Minecraft (k = 1)   | Source, confidence                                            |
| ---------------------------------------------- | ------------------------------------------------------------------------- | ------------------- | ------------------------------------------------------------- |
| Crouch slows to                                | 4.8 m/s, almost at once                                                   | 0.24 b/t            | W, documented                                                 |
| Speed needed to slide on flat ground           | 350 u/s (8.89 m/s); any speed on a slope                                  | 0.445 b/t           | W, documented                                                 |
| Low friction phase, from walk or sprint        | 0.6 s                                                                     | 12 ticks            | W, documented                                                 |
| From landing or mantling                       | 0.75 s                                                                    | 15 ticks            | W, documented                                                 |
| From a ground dash                             | 1.0 s                                                                     | 20 ticks            | W, documented                                                 |
| After leaving a slope                          | timer set to 0.6 s                                                        | 12 ticks            | W, documented                                                 |
| Slide bunnyhop: shortest slide without penalty | 0.5 s (the first slide is exempt)                                         | 10 ticks            | W, documented                                                 |
| Slide ends below                               | 170 u/s (4.32 m/s)                                                        | 0.216 b/t           | D (slide ability), documented                                 |
| Time between slides                            | 0.85 s                                                                    | 17 ticks            | D (slide ability); meaning inferred                           |
| Dash slide speed                               | 650 u/s (16.51 m/s), from 0.3 s into the dash                             | 0.826 b/t           | D (slide ability), documented                                 |
| Friction on flat ground                        | 0.8; 0.05 during the low friction phase; 0.175 for 1 s after a dash slide | design converts     | D (slide ability), documented; Source style factors, inferred |
| Friction on slopes                             | 0.15 downhill; 1.0 to 1.5 uphill; a slope starts at 8°                    | design converts     | D (slide ability), documented                                 |
| Acceleration downhill                          | 500 u/s² at 5° to 850 u/s² at 45° (12.7 to 21.6 m/s²)                     | 0.032 to 0.054 b/t² | D (slide ability), documented                                 |
| Speed limit for that acceleration              | 1200 to 1500 u/s (30.5 to 38.1 m/s)                                       | 1.52 to 1.91 b/t    | D (slide ability), documented                                 |
| Jump out of a slide after it ends              | 0.25 s                                                                    | 5 ticks             | D (slide ability), documented                                 |
| Air drag after a slide jump                    | 2.0 for 0.5 s                                                             | 10 ticks            | D (slide ability); unit unclear                               |
| Standing up from a slide                       | busy for 0.35 s                                                           | 7 ticks             | D (slide ability), documented                                 |

Behavior: crouching above the threshold slides instead of crouching; a slide gains speed downhill and ends when released or stopped. Holding crouch in the air stores a slide for the landing (slide storage); holding crouch before leaving the ground prevents sliding (crouch storage). Repeated short slides above the threshold make a crouch glide. W, Crouch Gliding gives the threshold as 376 u/s, which disagrees with itself (it also says 10 m/s) and with Sliding; D gives 350 u/s, which MineLock uses.

### Mantling

| Value                       | Deadlock                                                                                                                                                                                                            | Minecraft (k = 1)                                                  | Source, confidence                                                                        |
| --------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | ------------------------------------------------------------------ | ----------------------------------------------------------------------------------------- |
| Shortest ledge depth        | 6 u (0.15 m)                                                                                                                                                                                                        | 0.15 blocks                                                        | W, documented                                                                             |
| Climb time by ledge height  | 32 to 64 u: 0.2 s; 64 to 96 u: 0.3 s; 96 to 128 u: 0.4 s; 128 to 160 u: 0.5 s                                                                                                                                       | 0.81 to 1.63 b: 4 ticks; to 2.44 b: 6; to 3.25 b: 8; to 4.06 b: 10 | W, documented                                                                             |
| Height bands in the data    | four overlapping bands, up to 64, 32 to 96, 64 to 128 and 96 to 160 u, with climb times 0.3, 0.4 and 0.5 s for the upper three (the lowest gives none, so W's 0.2 s stands) and 0.2 s of forward motion on one band | 160 u is 4.06 blocks                                               | D (mantle ability), documented                                                            |
| Reach limit                 | 212 u (5.38 m); the wiki does not say whether height or distance                                                                                                                                                    | 5.38 blocks                                                        | W, documented, unclear; estimated, [#13](https://github.com/DanClypse/minelock/issues/13) |
| Reach from the ledge's edge | not in W or D                                                                                                                                                                                                       | 0.6 blocks from the collision box                                  | estimated, [#13](https://github.com/DanClypse/minelock/issues/13)                         |
| Mantle glide exit speed     | about 550 u/s (13.97 m/s)                                                                                                                                                                                           | 0.70 b/t                                                           | W, documented                                                                             |

Behavior: forward and jump near a ledge (or jump held) pulls the hero onto it; the hero cannot act during the climb and ends on the ground. Holding crouch as the mantle ends gives a mantle glide; jumping as soon as the hero can act carries that speed into the air (superglide), and next to a wall it becomes a wall jump (glide wall jump). Mantling on the ground costs no stamina.

### Wall jumping

| Value                     | Deadlock                                                                                       | Minecraft (k = 1)  | Source, confidence                                                |
| ------------------------- | ---------------------------------------------------------------------------------------------- | ------------------ | ----------------------------------------------------------------- |
| Fatigue after a wall jump | 1.25 s to recover full power, renewed by each wall jump in it                                  | 25 ticks           | W, D (jump ability), documented                                   |
| Upward speed              | 525 u/s (13.34 m/s) at full power                                                              | 0.667 b/t          | D (jump ability), documented                                      |
| Outward speed             | 225 to 310 u/s (5.72 to 7.87 m/s)                                                              | 0.286 to 0.394 b/t | D (jump ability), documented                                      |
| Sideways speed            | at most 100 u/s (2.54 m/s); less as speed along the wall rises from 250 to 550 u/s, none above | 0.127 b/t          | D (jump ability), documented                                      |
| Sideways input ignored    | 0.95 s after a wall jump                                                                       | 19 ticks           | D (jump ability), documented                                      |
| Power during fatigue      | at least 20% of full                                                                           | same               | D (jump ability), documented                                      |
| Detection distance        | not in D                                                                                       | 0.5 blocks         | estimated, [#12](https://github.com/DanClypse/minelock/issues/12) |

Behavior: only in the air, near a wall, and not counted as an air jump. Holding toward the wall gives a steep jump with a fixed vector; holding away gives a flatter, longer one. A wall jump during fatigue launches weaker; landing clears fatigue. The launch direction comes from the closest point of the collision shape on the wall, which is what makes corner boosts (more height off edges, corners and curved surfaces) and edge boosts (a late jump off a vertical edge keeps more forward speed) work. Wall jumps add strong air drag. Fast climb: a wall jump while holding forward and jump reaches a mantle.

### Air strafing and bunnyhopping

| Value                                   | Deadlock            | Minecraft (k = 1)                                   | Source, confidence                                                |
| --------------------------------------- | ------------------- | --------------------------------------------------- | ----------------------------------------------------------------- |
| Air strafe weakens above                | 450 u/s (11.43 m/s) | 0.57 b/t                                            | W, documented                                                     |
| Raw bunnyhop beats slide bunnyhop below | 900 u/s (22.86 m/s) | 1.14 b/t                                            | W, documented                                                     |
| Air acceleration values                 | not in D            | none chosen; the spec only orders the gains (AC-69) | estimated, [#11](https://github.com/DanClypse/minelock/issues/11) |

Behavior: turning the view while holding a side key in the air bends the path and adds a little speed, less than in older Source games. Jumping on landing keeps speed without stamina (raw bunnyhop); jumping out of a slide and landing in a slide does the same more easily (slide bunnyhop).

## Interface

All interface values are measured from C1, V1 and V2 at 1440 pixels of screen height (S), so fractions of S apply at any resolution.

### Crosshair (reference for the arc)

| Value                              | Pixels at 1440p | Fraction of S |
| ---------------------------------- | --------------- | ------------- |
| Center to the tip of each arm      | 34              | 0.0236        |
| Arm length, gap from center, width | 21, 13, 3       |               |
| Center dot                         | about 5         |               |

### Stamina arc geometry

| Value                                 | Measured at 1440p             | Fraction of S  | Relative                                                                                                |
| ------------------------------------- | ----------------------------- | -------------- | ------------------------------------------------------------------------------------------------------- |
| Radius to the middle of the band      | 67.5 px                       | 0.0469         | 1.99 times the crosshair arm reach                                                                      |
| Inner and outer radius                | 62.3 and 72.8 px              | 0.0433, 0.0506 |                                                                                                         |
| Band thickness                        | 10.5 px                       | 0.0073         | 0.156 of the radius                                                                                     |
| Arc center below the crosshair center | 12 px                         | 0.0083         | 0.18 of the radius (same in every capture)                                                              |
| Sections (3 stamina)                  | 3 of 33.25° each, gaps of 3°  |                | total about 106°, symmetric around straight down                                                        |
| Sections (2 stamina)                  | about 39° each, gap about 10° |                | total about 88° (C2, low resolution, estimated, [#14](https://github.com/DanClypse/minelock/issues/14)) |
| Sections (4 stamina)                  | not measurable in C2          |                | estimated: the 106° span shared with 3° gaps, [#14](https://github.com/DanClypse/minelock/issues/14)    |
| Ends and gaps                         | straight radial cuts          |                |                                                                                                         |

### Colors

Sampled from flat areas of V1 and V2; the same values appear over dark and light backgrounds, so full, recharging and window colors are opaque.

| State                        | RGB                        | Hex       | Notes                                                           |
| ---------------------------- | -------------------------- | --------- | --------------------------------------------------------------- |
| Full section                 | 176, 172, 171              | `#B0ACAB` | light grey                                                      |
| Recharging part of a section | 179, 162, 30               | `#B3A21E` | yellow                                                          |
| Dash jump window             | 68, 173, 172               | `#44ADAC` | cyan, whole arc                                                 |
| Empty track                  | black at about 30% opacity |           | thin band along the outer edge, about 40% of the full thickness |
| Failed action flash          | 165, 47, 34                | `#A52F22` | red, over the empty part of the arc                             |

### States and transitions

| State or event                     | What the arc does                                                                                                                                                                          | Timing                                                                                               | Source                                                                                                               |
| ---------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------ | ---------------------------------------------------------------------------------------------------- | -------------------------------------------------------------------------------------------------------------------- |
| Full                               | All sections light grey, full thickness.                                                                                                                                                   | steady                                                                                               | C1, V1                                                                                                               |
| Spending (dash)                    | On the press, every section collapses to the thin empty track. The sections still full regrow from the outer edge inward, overshoot to about 1.2 times the normal thickness, then settle.  | collapse in 1 frame; regrow 0.18 s; settled at 0.195 s                                               | V1, V2                                                                                                               |
| Recharging                         | The lowest empty section fills linearly from its left end, in yellow; the part not yet filled shows the empty track. Fractional stamina left after spending moves into the lowest section. | 4.6 s per section                                                                                    | V2, C2                                                                                                               |
| Section completes                  | The filled section turns light grey and the next one starts.                                                                                                                               | at once                                                                                              | V2                                                                                                                   |
| Dash jump window                   | The whole arc, empty part included, turns cyan and is drawn about 1.25 times thicker; at the end it darkens over 2 frames and returns to its stamina state.                                | opens 0.29 s after the dash, lasts 0.25 s                                                            | V1, V2                                                                                                               |
| Depleted                           | Empty track everywhere, with the yellow refill on the lowest section.                                                                                                                      | until refilled                                                                                       | V2                                                                                                                   |
| Failed action (not enough stamina) | The empty part of the arc flashes red and fades, while the whole arc shakes sideways. A second failed attempt repeats the flash and shows the label below.                                 | red holds about 0.05 s, gone by 0.09 s; shake of plus or minus 3 px (0.002 S) for about 0.25 s       | V2                                                                                                                   |
| Out of stamina label               | Italic white "OUT OF STAMINA" on a red box, centered under the crosshair; it appears brighter for its first 0.1 s, then stays.                                                             | box 204 by 42 px (0.142 S by 0.029 S), centered 0.327 S below the crosshair; seen for at least 1.3 s | V2; duration estimated at 1.5 s after the last failed action, [#16](https://github.com/DanClypse/minelock/issues/16) |
| Maximum stamina changes            | not captured                                                                                                                                                                               | estimated: redraws at the new count at once                                                          | estimated, [#14](https://github.com/DanClypse/minelock/issues/14)                                                    |
| Fading or hiding                   | not seen: the arc stays visible in every capture, full or not                                                                                                                              | estimated: never fades                                                                               | C1, C2, V1, V2; estimated, [#15](https://github.com/DanClypse/minelock/issues/15)                                    |

The number under the arc in the captures is the weapon's ammunition, not stamina; MineLock has no equivalent and leaves that space empty.

### Other feedback tied to movement

From W: grey speed lines on sprinting heroes, a blue trail and dust while sliding, a dust ring at a wall jump. No other HUD element reacts to universal movement tech in the sources read. MineLock makes its own versions of these effects (`.claude/rules/minelock.md`, Camera and controls).

### Camera framing

From C3, two owner screenshots of the same spot at Deadlock field of view 90 and 75 (3440x1440, a 21:9 screen; hero standing, view close to level, over the right shoulder), measured by color segmentation of the hero's coat and hair. Positions are fractions of the screen height S from the crosshair.

| Value                                | Field of view 90                                                         | Field of view 75      | Source, confidence                                                                                                                      |
| ------------------------------------ | ------------------------------------------------------------------------ | --------------------- | --------------------------------------------------------------------------------------------------------------------------------------- |
| Hero's horizontal center (shoulders) | 0.26 S left (V2: 0.24 S)                                                 | 0.37 S left           | C3, V2, measured                                                                                                                        |
| Top of the hero's head               | 0.01 S above                                                             | 0.07 S above          | C3, measured                                                                                                                            |
| Width across shoulders and arms      | 0.20 S                                                                   | 0.25 S                | C3, measured; changes with the idle pose                                                                                                |
| Hero's feet                          | below the bottom edge                                                    | below the bottom edge | C3, measured                                                                                                                            |
| Scene growth from 90 to 75           | 1.34 times vertically; 1.24 to 1.37 horizontally across three wall lamps |                       | C3, measured                                                                                                                            |
| Stamina arc                          | the same size and place at both                                          |                       | C3, measured                                                                                                                            |
| Vertical field of view               | 73.7° (Minecraft's setting 74)                                           | 59.8° (setting 60)    | estimated: Deadlock's value read as horizontal at 4:3, as in other Source games; [#17](https://github.com/DanClypse/minelock/issues/17) |

A pure change of field of view would scale every offset from the crosshair by 1.30 between these settings. The scene grows a little more than that and unevenly from side to side, and the hero's offset grows by 1.42: Deadlock's camera also moves when the field of view changes, so the framing is recorded at both settings.

Minecraft's field of view setting is vertical (70° by default) and keeps the vertical view the same at every aspect ratio, so fractions of S compare directly at a matched vertical field of view. The camera's offset and distance in blocks are the design's to derive from these fractions.

### Where Minecraft forces a difference

The GUI draws in scaled pixels. At 1080p with GUI scale 3 the screen is 360 GUI pixels tall, so the band is 2.6 GUI pixels thick and the radius 16.9; at GUI scale 2 they are 3.9 and 25.3. The spec chooses how the arc keeps these proportions at each GUI scale (relative to the vanilla crosshair, 15 GUI pixels wide, as above: radius about two crosshair half widths).
