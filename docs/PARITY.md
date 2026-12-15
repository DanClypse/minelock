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
| D   | Deadlock data files, read with an open source viewer: not read yet (no viewer installed); values marked "D pending" are to be confirmed there                                                                                                                                                                                                                                                                                                                                                                                                                   |

Confidence: **measured** (from C or V, by pixel or frame count), **documented** (W or H), **derived** (computed from documented values), **estimated** (no source states it; a reasoned default).

## Unit conversion

- Length: 1 m is 39.37 Source units (u). MineLock uses `k` blocks per meter, `k = 1.8 / hero height in m`, so a hero and a Minecraft player have the same proportions. Hero height is not documented (measurement M-01, or D); until then `k = 1.0` (estimated: a hero close to 1.8 m tall). Every converted value below uses `k = 1.0` and scales linearly with `k`.
- Time: seconds stay seconds. Deadlock simulates at 64 ticks per second (W, Dashing: 28 ticks are 0.44 s); Minecraft at 20. Ticks are `round(seconds x 20)`, so any time is matched to within 25 ms and the tolerance for times is 1 tick.
- Speed: blocks per tick = `k x m/s / 20`. Acceleration: blocks per tick squared = `k x m/s² / 400`.
- Default tolerances unless a row says otherwise: distances and speeds within 5%, times within 1 tick.
- Vanilla Minecraft figures in the tables are for comparison only; the design confirms them in the 26.1.2 sources.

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

Behavior: sprinting is automatic (no key); it stops while firing and for 3 s after taking damage. Speeds ramp up and down through the acceleration factor (reading it as a Source style accelerate value is estimated, D pending). W, Sprinting also describes the sprint bonus as reached in two steps (an instant part, then a slower climb); H gives only the 1.6 m/s total, which MineLock uses.

Conflict for the spec: at `k = 1` a hero walks 1.58 times as fast as a vanilla player. The spec decides how this relates to Minecraft's sprint and hunger.

### Stamina

| Value                           | Deadlock                                                                                       | Minecraft (k = 1) | Source, confidence            |
| ------------------------------- | ---------------------------------------------------------------------------------------------- | ----------------- | ----------------------------- |
| Maximum stamina                 | 3 (32 of 44 heroes; range 2 to 4)                                                              | 3                 | H, documented                 |
| Time to refill one point        | 4.5 s (36 of 44 heroes)                                                                        | 90 ticks          | H, documented                 |
| Measured refill time            | 4.6 s per section, linear                                                                      | 92 ticks          | V2, measured (within 3% of H) |
| Delay before refill starts      | none; refill continues through actions                                                         | 0 ticks           | V2, measured                  |
| Points refilling at once        | one, the lowest empty one                                                                      | one               | V2, C2, measured              |
| Ground dash, air dash, air jump | 1                                                                                              | 1                 | W, documented                 |
| Dash jump                       | 2 in total (1 for the dash, 1 for the jump)                                                    | 2                 | W, documented                 |
| Down dash                       | 0.5                                                                                            | 0.5               | W, documented                 |
| Wall jump                       | 0 for the first in the air, 0.5 for each further one before landing; not possible at 0 stamina | same              | W, documented                 |
| Jump, slide, mantle, bunnyhop   | 0                                                                                              | 0                 | W, documented                 |

Stamina is fractional: a dash with 1.98 points leaves 0.98, shown as one partly refilled section (V2).

### Dashing

| Value                             | Deadlock                             | Minecraft (k = 1) | Source, confidence          |
| --------------------------------- | ------------------------------------ | ----------------- | --------------------------- |
| Ground dash distance              | 10 m (all heroes)                    | 10 blocks         | H, documented               |
| Ground dash duration              | 0.68 s (middle group; 0.62 and 0.72) | 14 ticks          | H, W, documented            |
| Ground dash speed                 | 14.7 m/s (579 u/s peak)              | 0.735 b/t         | H, W, documented            |
| Air dash distance                 | 8 m                                  | 8 blocks          | H, documented               |
| Air dash duration                 | 0.47 s (0.43 and 0.51)               | 9 ticks           | H, W, documented            |
| Air dash speed                    | 17 m/s                               | 0.85 b/t          | H, documented               |
| Air dash speed cap along velocity | about 700 u/s (17.8 m/s)             | 0.89 b/t          | W, documented (approximate) |
| Air dashes per airtime            | 1 (down dash counted apart, also 1)  | 1                 | W, documented               |
| Down dash double tap window       | 0.44 s                               | 9 ticks           | W, documented               |

Behavior: a ground dash replaces the current velocity with a fixed one in the input direction (any angle) and ends at walking speed. An air dash adds to the current velocity, holds altitude for its duration, and is limited by the speed cap only along the current direction of travel, so dashing at an angle (strafe dash) keeps more speed. Double tapping crouch in the air dashes downward. Crouching during a ground dash turns it into a slide (dash slide); a short crouch cancels the dash early (short dash crouch cancel). Dashing right after a jump (instant air dash) skips the slowdown at the end of a dash. The speed curve inside a dash is not documented (D pending, M-02).

### Dash jumping

| Value                         | Deadlock                            | Minecraft (k = 1) | Source, confidence                                                                              |
| ----------------------------- | ----------------------------------- | ----------------- | ----------------------------------------------------------------------------------------------- |
| Window opens after dash start | 0.29 s measured; 0.3 s documented   | 6 ticks           | V1, V2, measured; W, documented                                                                 |
| Window length                 | 0.25 s measured                     | 5 ticks           | V1, V2, measured; W gives 0.25 s (Dash Jumping) and 0.2 s (Dashing), the measurement settles it |
| Speed after a dash jump       | 813 u/s (20.65 m/s), set, not added | 1.03 b/t          | W, documented                                                                                   |
| Vertical speed and height     | not documented                      | to measure        | M-02, D pending                                                                                 |

Behavior: only a ground dash opens the window, and it stays open after leaving the ground (a coyote dash jump does not use the air jump). Jumping before the window locks the dash jump out for that dash. The window is shown only when the jump is affordable: with less than 1 point left after the dash, V2 shows no cyan flash.

### Jumping

| Value                 | Deadlock             | Minecraft (k = 1) | Source, confidence |
| --------------------- | -------------------- | ----------------- | ------------------ |
| Ground jump speed     | 295 u/s (7.49 m/s)   | 0.375 b/t         | W, documented      |
| Ground jump height    | 45 u (1.14 m)        | 1.14 blocks       | W, documented      |
| Implied gravity       | 967 u/s² (24.6 m/s²) | 0.061 b/t²        | derived            |
| Air jumps per airtime | 1                    | 1                 | W, documented      |
| Air jump speed        | not documented       | to measure        | M-03, D pending    |
| Vanilla jump height   |                      | 1.25 blocks       | comparison         |

### Crouching and sliding

| Value                                          | Deadlock                                 | Minecraft (k = 1) | Source, confidence |
| ---------------------------------------------- | ---------------------------------------- | ----------------- | ------------------ |
| Crouch slows to                                | 4.8 m/s, almost at once                  | 0.24 b/t          | W, documented      |
| Speed needed to slide on flat ground           | 350 u/s (8.89 m/s); any speed on a slope | 0.445 b/t         | W, documented      |
| Low friction phase, from walk or sprint        | 0.6 s                                    | 12 ticks          | W, documented      |
| From landing or mantling                       | 0.75 s                                   | 15 ticks          | W, documented      |
| From a ground dash                             | 1.0 s                                    | 20 ticks          | W, documented      |
| After leaving a slope                          | timer set to 0.6 s                       | 12 ticks          | W, documented      |
| Slide bunnyhop: shortest slide without penalty | 0.5 s (the first slide is exempt)        | 10 ticks          | W, documented      |
| Friction values                                | not documented                           | to measure        | M-04, D pending    |

Behavior: crouching above the threshold slides instead of crouching; a slide gains speed downhill and ends when released or stopped. Holding crouch in the air stores a slide for the landing (slide storage); holding crouch before leaving the ground prevents sliding (crouch storage). Repeated short slides above the threshold make a crouch glide. W, Crouch Gliding gives the threshold as 376 u/s, which disagrees with itself (it also says 10 m/s) and with Sliding; MineLock uses 350 u/s.

### Mantling

| Value                      | Deadlock                                                                      | Minecraft (k = 1)                                                  | Source, confidence           |
| -------------------------- | ----------------------------------------------------------------------------- | ------------------------------------------------------------------ | ---------------------------- |
| Shortest ledge depth       | 6 u (0.15 m)                                                                  | 0.15 blocks                                                        | W, documented                |
| Climb time by ledge height | 32 to 64 u: 0.2 s; 64 to 96 u: 0.3 s; 96 to 128 u: 0.4 s; 128 to 160 u: 0.5 s | 0.81 to 1.63 b: 4 ticks; to 2.44 b: 6; to 3.25 b: 8; to 4.06 b: 10 | W, documented                |
| Reach limit                | 212 u (5.38 m); the wiki does not say whether height or distance              | 5.38 blocks                                                        | W, documented, unclear; M-05 |
| Mantle glide exit speed    | about 550 u/s (13.97 m/s)                                                     | 0.70 b/t                                                           | W, documented                |

Behavior: forward and jump near a ledge (or jump held) pulls the hero onto it; the hero cannot act during the climb and ends on the ground. Holding crouch as the mantle ends gives a mantle glide; jumping as soon as the hero can act carries that speed into the air (superglide), and next to a wall it becomes a wall jump (glide wall jump). Mantling on the ground costs no stamina.

### Wall jumping

| Value                     | Deadlock                                | Minecraft (k = 1) | Source, confidence |
| ------------------------- | --------------------------------------- | ----------------- | ------------------ |
| Fatigue after a wall jump | 1.25 s, renewed by each wall jump in it | 25 ticks          | W, documented      |
| Launch velocities         | not documented                          | to measure        | M-06, D pending    |
| Detection distance        | not documented                          | to measure        | M-06, D pending    |

Behavior: only in the air, near a wall, and not counted as an air jump. Holding toward the wall gives a steep jump with a fixed vector; holding away gives a flatter, longer one. A wall jump during fatigue launches weaker; landing clears fatigue. The launch direction comes from the closest point of the collision shape on the wall, which is what makes corner boosts (more height off edges, corners and curved surfaces) and edge boosts (a late jump off a vertical edge keeps more forward speed) work. Wall jumps add strong air drag. Fast climb: a wall jump while holding forward and jump reaches a mantle.

### Air strafing and bunnyhopping

| Value                                   | Deadlock            | Minecraft (k = 1) | Source, confidence |
| --------------------------------------- | ------------------- | ----------------- | ------------------ |
| Air strafe weakens above                | 450 u/s (11.43 m/s) | 0.57 b/t          | W, documented      |
| Raw bunnyhop beats slide bunnyhop below | 900 u/s (22.86 m/s) | 1.14 b/t          | W, documented      |
| Air acceleration values                 | not documented      | to measure        | D pending          |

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

| Value                                 | Measured at 1440p             | Fraction of S  | Relative                                         |
| ------------------------------------- | ----------------------------- | -------------- | ------------------------------------------------ |
| Radius to the middle of the band      | 67.5 px                       | 0.0469         | 1.99 times the crosshair arm reach               |
| Inner and outer radius                | 62.3 and 72.8 px              | 0.0433, 0.0506 |                                                  |
| Band thickness                        | 10.5 px                       | 0.0073         | 0.156 of the radius                              |
| Arc center below the crosshair center | 12 px                         | 0.0083         | 0.18 of the radius (same in every capture)       |
| Sections (3 stamina)                  | 3 of 33.25° each, gaps of 3°  |                | total about 106°, symmetric around straight down |
| Sections (2 stamina)                  | about 39° each, gap about 10° |                | total about 88° (C2, low resolution, estimated)  |
| Sections (4 stamina)                  | not measurable in C2          |                | M-07                                             |
| Ends and gaps                         | straight radial cuts          |                |                                                  |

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

| State or event                     | What the arc does                                                                                                                                                                          | Timing                                                                                               | Source |
| ---------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------ | ---------------------------------------------------------------------------------------------------- | ------ |
| Full                               | All sections light grey, full thickness.                                                                                                                                                   | steady                                                                                               | C1, V1 |
| Spending (dash)                    | On the press, every section collapses to the thin empty track. The sections still full regrow from the outer edge inward, overshoot to about 1.2 times the normal thickness, then settle.  | collapse in 1 frame; regrow 0.18 s; settled at 0.195 s                                               | V1, V2 |
| Recharging                         | The lowest empty section fills linearly from its left end, in yellow; the part not yet filled shows the empty track. Fractional stamina left after spending moves into the lowest section. | 4.6 s per section                                                                                    | V2, C2 |
| Section completes                  | The filled section turns light grey and the next one starts.                                                                                                                               | at once                                                                                              | V2     |
| Dash jump window                   | The whole arc, empty part included, turns cyan and is drawn about 1.25 times thicker; at the end it darkens over 2 frames and returns to its stamina state.                                | opens 0.29 s after the dash, lasts 0.25 s                                                            | V1, V2 |
| Depleted                           | Empty track everywhere, with the yellow refill on the lowest section.                                                                                                                      | until refilled                                                                                       | V2     |
| Failed action (not enough stamina) | The empty part of the arc flashes red and fades, while the whole arc shakes sideways. A second failed attempt repeats the flash and shows the label below.                                 | red holds about 0.05 s, gone by 0.09 s; shake of plus or minus 3 px (0.002 S) for about 0.25 s       | V2     |
| Out of stamina label               | Italic white "OUT OF STAMINA" on a red box, centered under the crosshair; it appears brighter for its first 0.1 s, then stays.                                                             | box 204 by 42 px (0.142 S by 0.029 S), centered 0.327 S below the crosshair; seen for at least 1.3 s | V2     |
| Maximum stamina changes            | not captured                                                                                                                                                                               |                                                                                                      | M-07   |
| Fading or hiding                   | not seen: the arc stays visible in every capture, full or not                                                                                                                              |                                                                                                      | M-08   |

The number under the arc in the captures is the weapon's ammunition, not stamina; MineLock has no equivalent and leaves that space empty.

### Other feedback tied to movement

From W: grey speed lines on sprinting heroes, a blue trail and dust while sliding, a dust ring at a wall jump. No other HUD element reacts to universal movement tech in the sources read. MineLock makes its own versions of these effects (`.claude/rules/minelock.md`, Camera and controls).

### Where Minecraft forces a difference

The GUI draws in scaled pixels. At 1080p with GUI scale 3 the screen is 360 GUI pixels tall, so the band is 2.6 GUI pixels thick and the radius 16.9; at GUI scale 2 they are 3.9 and 25.3. The spec chooses how the arc keeps these proportions at each GUI scale (relative to the vanilla crosshair, 15 GUI pixels wide, as above: radius about two crosshair half widths).

## Measurements to take

Values above marked "to measure" or "D pending". Each is answered by the data files (D) when a viewer is approved, or by these steps in Deadlock's sandbox, recorded at 60 frames per second or more with `cl_showpos 1` on (speed in u/s, position in u).

- **M-01 Hero height.** Stand against a wall with a ledge whose height is known from `cl_showpos` (stand on it and read z). Find the lowest ledge that blocks walking and the height where the hero's head reaches; or read the hull height from D.
- **M-02 Dash and dash jump curves.** Ground dash on flat ground, then a dash jump: record from 0.2 s before the press to landing. Read speed and z from the overlay frame by frame.
- **M-03 Air jump.** Jump, then air jump at the apex; read z at the first apex, at the air jump and at the second apex.
- **M-04 Slide.** Sprint, dash slide and hold crouch on flat ground until stopped; read speed each frame.
- **M-05 Mantle reach.** Mantle onto ledges of rising height and from rising distance; note the highest and farthest that work.
- **M-06 Wall jump.** Jump at a flat wall, wall jump holding toward it, then repeat holding away; read speed and z for 1 s after each.
- **M-07 Arc for 2 and 4 stamina, and a change of maximum stamina.** Full screen 1440p screenshots with 2 and 4 stamina, full; a recording while an item or buff raises maximum stamina.
- **M-08 Arc visibility.** A 20 s recording standing still with full stamina, to see whether the arc fades.
