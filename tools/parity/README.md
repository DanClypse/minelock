# Deadlock measurement tools

Developer tools that turn the owner's Deadlock recordings into the numbers in `docs/PARITY.md`. They are never shipped with the mod and players never need them. The rules for what may be automated around Deadlock are in `.claude/rules/minelock.md`: these tools set up scenarios and read recordings; the owner performs every movement by hand.

Requirements: Node.js, `ffmpeg` and `ffprobe` on `PATH`, and Courier New (`C:/Windows/Fonts/cour.ttf`), the font of Deadlock's `cl_showpos` overlay.

## Setup cfgs

`cfg/` holds the console scripts the owner copies to `game\citadel\cfg` under the Deadlock folder and runs with `exec`. They only set up scenarios (map, hero, position, view, cheats, overlay, logging); none contains a movement input.

| Cfg                        | What it does                                                                                 |
| -------------------------- | -------------------------------------------------------------------------------------------- |
| `minelock_setup.cfg`       | Cheats on, `cl_showpos 1`, default time scale and stamina, Kelvin (`selecthero hero_kelvin`) |
| `minelock_binds.cfg`       | Keypad binds by scancode: 0 setup, 1 to 9 stations, Enter logs the position, minus saves     |
| `minelock_unbind.cfg`      | Removes those binds                                                                          |
| `minelock_station_<n>.cfg` | Teleports to station n and turns off the noclip that the teleport turns on                   |
| `minelock_save.cfg`        | Logs the position (`getpos_exact`) for the station watcher below                             |
| `minelock_probe*.cfg`      | Capability probes of issue 18; their results are on that issue                               |

What the probes established:

- `map` must be its own step: commands after it in the same cfg run before the level loads and can leave the player without a hero. Loading a map can also skip hero selection; `selecthero hero_kelvin` recovers.
- `setpos_exact` and `setang_exact` work and hold still without input, but the teleport turns noclip on.
- `getpos_exact` logs the feet position as `setpos_exact x y z;setang_exact pitch yaw roll`.
- The `cl_showpos` overlay shows the camera position (third person, behind the hero), the view angles and the speed in Source units per second (39.37 units are one meter).
- `host_timescale` and `citadel_rapid_stamina_regen` take effect with cheats on.
- In-game demo playback does not apply the recorded snapshots, so captures are screen recordings (OBS) of live play.

## Stations

A station is a saved spot and view that a keypad key teleports to. Station 1 starts at a fixed spot on `new_player_basics`; stations 2 to 9 start empty. To move one:

1. Start the watcher: `node tools/parity/stations.mjs --deadlock <Deadlock folder>`. It reads `console.log` and writes only `minelock_station_<n>.cfg` files.
2. In game, press the station's key (keypad 1 to 9), walk to the spot and face the direction of the test.
3. Press keypad minus. The watcher writes that station's cfg and adds a row to `.local/parity/stations.csv`; the key works at once.

Saves go to the station last teleported to, station 1 when none was used since the watcher started. The stations a measurement used go in `docs/PARITY.md` as facts, with the row from `stations.csv` as the source.

## Capture

Record with OBS at 120 fps (60 at least), output resolution equal to the game's resolution, with `cl_showpos 1` visible and the console closed. Save each recording in `.local/reference/measurements/<issue>/`. Each measurement issue has its own checklist: which station, which move, how many repetitions.

## Key log

Start the key log before recording, in its own PowerShell window, and leave it running for the whole session:

```powershell
powershell -ExecutionPolicy Bypass -File tools/parity/keys.ps1
```

It only listens: it stamps the presses and releases of W, A, S, D, Space, both Shifts, both Ctrls, F13 and F15 (OBS's start and stop hotkeys), keypad 0 to 9, keypad minus and keypad Enter with the performance counter, writes them to `.local/parity/keys/keys-<date>-<time>.csv` as they happen, and passes every key on unchanged. No other key is stored. Stop it with Ctrl+C or by closing the window. `-SelfTest` checks it without logging.

One log can hold many recordings: each F13 press starts one and the next F15 press ends it. Extraction picks the recording whose length matches the video, takes its F13 press as time 0, then shifts every event by the median delay from a station key press to the teleport it causes on screen, so a key event lands on the frame where a teleport it caused would first show. Movement shows sooner, because the game predicts it on the client: jumps leave the ground 0.004 to 0.031 s before their aligned press (10 jumps at 120 fps), so key times are good to about 0.04 s, and durations are best measured from the video alone. A teleport is a camera jump farther than the overlay's speed allows between two readable frames, so hops between stations next to each other count too. The shift differs between recordings (0.03 to 0.08 s seen), so press a station key at least once per recording; with none, extraction warns and key times rest on the F13 press alone. Keys sent by software (macro keys, for instance) are marked `injected`.

## Extraction

```bash
node tools/parity/extract.mjs <video> [--out <dir>] [--min-speed 20] [--keys <key log>]
```

Writes to `.local/parity/<video name>/` unless `--out` is given. A recording without the overlay (made for the arc only) gets the arc columns alone.

- `frames.csv`: per frame, the overlay values (camera position, view angles, speed and the second speed value shown in parentheses, whose meaning is not confirmed yet), whether all three lines parsed, the lowest character match score, and the stamina arc's lit angles and colors.
- `runs.json`: each movement run (consecutive frames above `--min-speed`): start, duration, peak speeds, and the camera's horizontal travel and rise. The camera follows the hero only while its offset stays the same (same view angles, no crouch, slide or nearby wall), so hero positions, heights and reach come from `getpos_exact` (keypad Enter) and surveyed stations; the overlay gives speed and timing.
- `keys.csv` (with `--keys`): the recording's key events in video time; each run in `runs.json` also lists the events from one second before it to its end.
- `summary.json`: median, range, spread and count of each run measure, in units and in meters, and with `--keys`, which recording was used, the shift and the station delays it came from.

How it reads: ffmpeg decodes the overlay region and the arc region of every frame. Each overlay character cell is compared with Courier New glyphs rendered by ffmpeg's `drawtext` at the same size; a line counts only when it has the overlay's exact format, which rejects most misreads. The arc is sampled on a ring under the screen center and compared with the background just inside and outside it, so it reads best against plain backgrounds. Geometry constants come from the owner's 3440x1440 screenshots and scale with the frame height.

## OCR error

```bash
node tools/parity/label.mjs export <video> --count 10   # frames plus an empty labels.csv
node tools/parity/label.mjs score <dir>                 # after typing the values into labels.csv
```

`score` prints the field and character error rates and every mismatch. The rate goes into the PR or issue that reports a measurement.

## Tests

`npm run test:parity`. The end to end test renders an overlay into a compressed video and is skipped where ffmpeg or Courier New is missing.
