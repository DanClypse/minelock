---
name: mod-testing
description: How MineLock is tested before every pull request. Use when writing or running tests, choosing which test levels a change needs, running the dev client or server, testing the built jar in Prism Launcher or a dedicated server, building the movement course, capturing HUD screenshots, or writing the Verify line and evidence comment of a PR.
---

# Mod testing

Machine values (Prism folder and executable, account profile, whether Prism may be closed, JDK, `TEST_BASE`, `EULA_FOR_TEST_SERVERS`, `COMPUTER_USE`) are in `CLAUDE.local.md`. This file refers to them by name. A value that is missing there counts as "no": ask the owner before a step that needs it.

## Rules for every PR

- Every unit carries its tests in the same PR. A bug fix adds a test that fails without the fix.
- Tests name what they cover in a comment: `// AC-12` for an acceptance criterion of `docs/SPEC.md`, `// RISK-03` for a risk of `docs/DESIGN.md`.
- A new game test passes five runs in a row before the PR is opened.
- Never claim a result you did not see.

## Test levels

Run every level the change can affect, lowest first. CI runs the headless ones; the rest run locally before the PR.

| Level | What                                          | Where                                                                             |
| ----- | --------------------------------------------- | --------------------------------------------------------------------------------- |
| 1     | Unit tests (JUnit)                            | `common/src/test`, `fabric/src/test` (`ShippedJarTest`), in `./gradlew check`, CI |
| 2     | Server game tests                             | `fabric/src/gametest`, `./gradlew :fabric:runGameTest`, in `check`, CI headless   |
| 3     | Client game tests, including screenshot tests | `fabric/src/gametest`, `./gradlew :fabric:runClientGameTest`, local               |
| 4     | Dev client and dev server boot                | `./gradlew :fabric:runClient`, `:fabric:runServer`                                |
| 5     | Built jar in a production like run            | the jar from `./gradlew build`                                                    |
| 6     | Clean Prism Launcher instance                 | `PORT-minelock-<n>` clone                                                         |
| 7     | Copy of the owner's instance                  | only if `TEST_BASE` is `copy:<name>`                                              |
| 8     | Local dedicated server                        | only if `EULA_FOR_TEST_SERVERS` is yes                                            |

Game tests belong to the test mod `minelock-test` (`fabric/src/gametest`, its own `fabric.mod.json`), which uses Fabric API from the test only `gametest` source set; `ShippedJarTest` fails if the shipped jar gains a dependency, a nested jar or a test class. Server tests use Fabric's `@GameTest` (`structure` names a template in `gametest/structure/`; the default is an empty 8 by 8 area). `MixinTargets` loads every target of MineLock's mixin configs; `SetupGameTest` and `ClientSetupGameTest` run it per side.

## Movement core (level 1)

The movement core in `common` is pure and deterministic: state and input in, next state out. Test it tick by tick without Minecraft. Parity tests check each mechanic against its row in `docs/PARITY.md`, within that row's tolerance, and cite the row.

## World tests (level 2)

Server game tests on small built structures, one set per mechanic: ledges of each height, walls, corners, slopes, gaps, low ceilings. Test what must not happen as well: mantling onto blocks the player cannot stand on, dashing through walls, actions with no stamina left. Structures are our own and live with the game tests.

## Movement course

One test structure with a station per mechanic (a sign at each names the mechanic and the expected result), loadable in the dev client and in a Prism instance without adding a runtime dependency. The design says where it lives and how it is placed. Every feel test uses it.

A feel test ends with a short checklist for the owner in a PR comment: one line per station touched, what to do and what should happen, with the numbers from `docs/PARITY.md`.

## Interface (level 3)

- Client game tests capture the HUD in each state of the stamina arc and every other movement indicator, at several GUI scales (1 to 4 and auto) and window sizes, and compare them with reviewed reference images of our own with `assertScreenshotEquals`. References live in `fabric/src/gametest/resources/templates/` and must be fully opaque; a missing one is written there on the first run and needs the owner's review before it is committed. Screenshots of a run land in `fabric/build/run/clientGameTest/screenshots/`.
- Every interface PR gets a side by side checklist for the owner in a PR comment: each state, what to compare against their Deadlock captures (geometry, colors, timing), and where in the course to trigger it.

## Multiplayer

- A dev dedicated server with MineLock and a MineLock client: all mechanics work, no rubber banding at normal latency. Check with added latency when feasible (a local proxy or OS tool, noted in the evidence comment).
- A vanilla server and a MineLock client: MineLock turns its mechanics off cleanly and the client plays normally.
- A MineLock server and a vanilla client: the client joins and plays normally.

## Prism Launcher (levels 6 and 7)

1. Use only instances you create, named `PORT-minelock-<n>` (next free `n`). Never change the owner's own instances or worlds.
2. `TEST_BASE` clean: create a new instance for Minecraft 26.1.2 with Fabric Loader at the version in `gradle.properties`. `TEST_BASE` `copy:<name>`: copy that instance's folder to a new `PORT-minelock-<n>` folder and change only the copy.
3. Put the built jar (and nothing else from the build) into the instance's `mods` folder. Fabric API must not be there: MineLock runs without it.
4. Prism ignores command line launches while its window is open. Close it first only if `CLAUDE.local.md` allows it; otherwise ask the owner to close it.
5. Launch from the command line with the Prism executable from `CLAUDE.local.md`: `--launch <instance id>` and, if set, `--profile <account profile>`. Confirm the flags with `--help` for the installed version.
6. Read `logs/latest.log` in the instance for the load line, errors and mixin failures.
7. Screens the command line cannot reach (Prism dialogs, the game itself) need computer use, only if `COMPUTER_USE` is yes and only for Minecraft, Prism, OBS and our own tools, never Deadlock. Otherwise ask the owner to do the step.
8. Leave the clone in place for the owner's feel tests; delete clones only when the owner asks.

## Dedicated server (level 8)

Only if `EULA_FOR_TEST_SERVERS` is yes: a server folder under `run/` or `.local/`, never committed, started with the JDK from `CLAUDE.local.md`, `eula.txt` set to true for that test server only, the built jar in its `mods` folder.

## Deadlock measurements

Parity values that no source gives are measured in Deadlock by the owner, by hand, under the rules in `.claude/rules/minelock.md` (Research and Valve's terms). Automate everything around the game, never the playing.

1. Each measurement is a `question` issue assigned to the owner, naming the value it decides and its current estimate.
2. Setup is a `minelock_*.cfg` that the owner runs with `exec`: it sets the hero, cheats, position (`setpos`), view (`setang`) and overlays, and may bind keys to those setup commands. Loading the map is a step of its own, since commands after `map` in the same cfg run before the level loads. `tools/parity/README.md` lists the cfgs and what the probes established. Never a bind or alias that performs movement. Cfgs live only in `game\citadel\cfg` under `DEADLOCK_DIR`, and each one created is listed in `CLAUDE.local.md`.
3. The issue gets a numbered checklist: which cfg to run, which move to do by hand, how many repetitions, and where to save the recording or screenshots (`.local/reference/measurements/<issue>/`).
4. With the launch options `-console -condebug` (set by the owner in Steam), console output lands in `console.log`; read it, never write it.
5. Key timing comes from `tools/parity/keys.ps1`, which the owner starts before recording; it logs only the movement keys, the keypad keys and the recording hotkeys, and the start hotkey ties the log to the video's first frame.
6. Recordings, screenshots, the key log and the console log are read outside the game with our own tools (`tools/parity/`, ffmpeg, OCR, image analysis). Raw captures and per frame data stay in `.local/`; only summarized values (median, spread, number of runs) go into `docs/PARITY.md`, as "measured", citing the issue.
7. A measurement that lands is processed the same day: one PR per issue updates `docs/PARITY.md` and the spec's values, and the issue is closed with the numbers in a comment.

## Evidence

- The PR's `Verify:` line names the levels that ran and passed, such as `Verify: levels 1, 2, 4 passed; level 6 not run (no UI change)`.
- The commands and their results go in a PR comment, one line each: the command, then passed or failed with counts.
