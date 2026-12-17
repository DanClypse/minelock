---
paths:
  - '**/*.java'
  - '**/src/**/resources/**'
  - 'docs/**'
---

# MineLock domain rules

MineLock brings the movement tech of Valve's game Deadlock to Minecraft, designed around an over the shoulder third person camera. It is an unofficial fan project, not affiliated with or endorsed by Valve.

## Scope

MineLock covers Deadlock's universal movement tech: what every hero can do, without items, hero abilities or map objects. Reference: https://deadlock.wiki/Universal_Tech and the wiki pages it links for each technique. Deadlock is in development and changes often: confirm the current behavior of each technique before designing it.

Now:

- Walking and sprinting, and how they relate to Minecraft's sprint and hunger.
- Stamina: the shared meter that dashes and other actions spend, its regeneration, and its HUD display.
- Dashing: ground dash, strafe dashing, dash jumping, dash sliding, short dash crouch cancelling, air dash and instant air dash.
- Jumping, including midair jumps (count from Deadlock's base, configurable).
- Crouching, sliding (flat and slopes) and crouch gliding.
- Mantling onto ledges in front of and behind the player, mantle glide, superglide and glide wall jumps.
- Wall jumping, corner boosts, edge boosts and fast climbing.
- Air strafing and bunnyhopping (raw and slide bunnyhopping).

Later, not now: ziplines, ropes, jump pads, runes, heavy melee and its cancels, anything from items or heroes, NeoForge and Forge.

## Research and Valve's terms

In the block below, "I" and "me" mean the project owner, and `DEADLOCK_DIR` and `DEADLOCK_DATA_FILES` are values in `CLAUDE.local.md` (treat a missing value as "no"). The block is kept word for word.

Valve's Steam Subscriber Agreement (section 2.G) does not allow reverse engineering, decompiling, disassembling or deriving source code from Deadlock without Valve's written consent. Therefore:

- Never decompile, disassemble, patch or debug Deadlock's executables or libraries. Never read or attach to the memory of the running game. Never modify any file in `DEADLOCK_DIR`. Never automate input in Deadlock.
- Allowed sources: the Deadlock wiki, Valve's patch notes, public guides and videos, screenshots and recordings that I capture, and measurements that I take in the game (you write the measurement steps; the wiki notes that `cl_showpos 1` shows speed, in Source units, where 39.37 units are one meter).
- Only if `DEADLOCK_DATA_FILES` is yes: read, without changing them, Deadlock's data files (never executables or libraries) with an open-source viewer to look up numeric movement parameters. Record each value with the file it came from. Copy nothing else.
- Screenshots and recordings of Deadlock stay in `.local/reference/`, which Git ignores; never commit them, and refer to them in docs only by what they show.
- Never put Valve's code, assets (models, textures, sounds, icons, fonts) or wiki text into the repository or the mod. Values are written as facts with their source; behavior is implemented from its description, in our own code.
- Parity means the same feel and proportions in Minecraft's world, not identical numbers: the design defines how distances, speeds and times convert (player height against hero height, ticks against seconds) and applies that conversion everywhere.

Deadlock has no official map tools and no Workshop, and custom maps need unofficial toolkits plus changes to the game's own files. Valve's Steam Subscriber Agreement, section 4.C, also forbids scripts, bots, macros and other non-human-controlled systems from interacting with its content. So: automate everything around the game, never the playing.

- Allowed: config files you write for me to run with `exec`, named `minelock_*.cfg`, placed only in `game\citadel\cfg` under `DEADLOCK_DIR`. Creating them is the one change allowed under `DEADLOCK_DIR`. They may contain console commands that set up a scenario (map, hero, position, view angle, cheat settings, overlays, logging) and binds that run those commands when I press a key. List every file you created in `CLAUDE.local.md` so they can be removed.
- Allowed: the launch options `-console -condebug`, which I set in Steam, so the console's output lands in `console.log`, which you may read.
- Allowed: reading my recordings and screenshots, and the console log, with your own tools (ffmpeg, OCR, image analysis), outside the game.
- Allowed: a key logger of our own (`tools/parity/keys.ps1`) that I start outside the game while I measure. It only listens: it timestamps my presses and releases of the movement keys, the keypad keys and the recording hotkeys, and writes them under `.local/`. It never sends, blocks or changes a key, logs no other keys, and never reads the game's memory or files.
- Not allowed: anything that presses keys, moves the mouse or plays for me in Deadlock, inside or outside the game. That includes computer use, AutoHotkey-style tools, and in-game aliases or binds that chain movement inputs (`+jump`, `+forward`, dash, crouch). I perform every movement by hand. Computer use stays allowed for Minecraft, Prism, OBS and your own tools.
- Not allowed: installing maps or other addons in Deadlock, or editing any existing file under `DEADLOCK_DIR` (`gameinfo.gi` included). A custom map comes back only as a question issue for me, if a measurement cannot be done any other way.

Anything this block does not clearly allow: stop and ask the project owner.

## Camera and controls

- The over the shoulder third person camera is the primary way to play: shoulder offset, shoulder swap key, distance, collision with blocks, smoothing that never hides the player's intent, and a crosshair whose target (block or entity) matches what the player hits, with reach still measured from the player's eyes. When the camera is close, the player model fades so it never blocks the view.
- First person stays fully playable with every mechanic.
- The camera fits into Minecraft's perspective cycle and can be turned off in favor of another camera mod.
- Controls: Deadlock's default keys where they do not break Minecraft's own (from the wiki, or ask the project owner), all rebindable in Minecraft's controls screen, with hold or toggle options. The spec lists every conflict with a vanilla default and its resolution.
- Feedback for every action through sound, particles and camera motion, each with its own toggle. Sounds are our own or vanilla, never Valve's.

## Multiplayer and configuration

- Mechanics work when MineLock is installed on both client and server. On a vanilla server, the client turns MineLock's mechanics off and plays normally. A vanilla client on a MineLock server plays normally.
- Client and server agree on settings at login; the server's values win for anything that affects gameplay, and the server can lock any of them.
- One config file per side, a config screen built without dependencies, and defaults that match Deadlock after conversion.
- Accessibility: options to reduce camera motion, field of view changes and screen shake; a stamina meter readable without relying on color.

## Interface parity

Visual parity of the interface matters as much as movement parity. Research it as thoroughly as movement: the wiki's pages on stamina and the HUD, patch notes that changed them, the project owner's captures, and what can be measured from them.

The owner's captures in `.local/reference/` are the design reference for MineLock's interface: study every image there before designing or changing any HUD element, measure geometry, colors and timing from them, and cite them in docs only by what they show. Files there that do not exist on another computer are asked for, never guessed.

- **The stamina arc.** An upside down arc under the crosshair, one section per point of maximum stamina. Document every state and transition: full, spending, recharging (how a section refills), depleted, an action such as a dash jump available (the arc flashes blue), changes of maximum stamina, fading and hiding. For each: geometry relative to the crosshair (arc angle, radius, thickness, gaps, position), colors and opacity (sampled from captures), timings of fills, flashes and fades, and the source of each value.
- **Everything else movement shows.** Every other interface element that reacts to universal movement tech (crosshair changes, indicators for air jumps, dash charges, mantle or wall jump availability, numbers next to the arc) gets the same treatment. Item, hero and combat interface is listed as later.
- **In Minecraft.** Drawn through the game's GUI render API with our own shapes or textures; scales with the GUI scale setting and window size; stays centered under the crosshair in first person and in the over the shoulder camera; readable on bright and dark scenes; never covers vanilla HUD elements, or moves them only by a documented rule. Where Minecraft forces a difference (pixel scale, GUI scale steps), the spec names it and the closest match chosen.
- **Ask** the project owner for captures of any state the wiki does not confirm, with exact instructions for what to record.

## Defining the mod (spec, design, roadmap)

Follow the `roadmap` skill. The spec PR and the design PR each merge before the next step; their merge is the owner's approval. MineLock adds:

1. **Prior art.** Search Modrinth, CurseForge and GitHub (forks too) for Deadlock style or similar movement mods (dashes, air jumps, sliding, mantling, wall jumps, parkour) and over the shoulder camera mods on Fabric 26.1.2. Verify by reading version listings, not titles; aggregator sites are hints only. Report a short table. Decision on file: continue if different (one cohesive, dependency free set of Deadlock movement tech, designed around an over the shoulder camera). A mod that does the same thing, or any doubt: stop and ask.
2. **Parity research** before the spec, in `docs/PARITY.md` (part of the spec PR), following the block above. Movement: for each mechanic, its behavior in Deadlock, its values in Deadlock units and converted to Minecraft units and ticks, the source of each value, a confidence (measured, documented, estimated), and the tolerance MineLock must meet. Interface: every element of "Interface parity", researched as thoroughly.
3. **Spec.** One requirement group per mechanic in scope, plus camera, controls, multiplayer and configuration; acceptance criteria with numbers from `docs/PARITY.md`. A config matrix (key, side: server, client or both, default, range, whether the server can lock it, GUI page). Mockups for the HUD in every state, the camera framing and the config screen: our own drawings or renders, never Deadlock screenshots.
4. **Design.**
   - Ground truth in the decompiled 26.1.2 sources with class and method names: player movement and input, collision and step logic, pose changes, the server's movement checks, camera and crosshair targeting, keybinding storage, custom payloads, HUD rendering. Every hook is a vanilla extension point or a mixin; list each one.
   - The movement model: a state machine of movement states, the order of effects within a tick, how continuous Deadlock values map onto 20 ticks per second, client prediction and server reconciliation.
   - Risks, each mapped to a test: desync and rubber banding; exploits through modified clients (infinite stamina, dash spam, wall climb); interaction with vanilla states (elytra, swimming, riding, ladders, powder snow, creative flight, sneaking at edges); fall damage; other movement or camera mods.
   - Budgets: server time per player per tick, client frame time for the camera, packet size and rate, zero allocations in the tick path.
   - Compatibility: other camera mods (such as Shoulder Surfing Reloaded) and movement mods are detected through the loader; MineLock steps aside or documents the conflict, and never depends on them.
5. **Roadmap.** Milestone 1, the walking skeleton: the mod loads on the Fabric dev client, a dev dedicated server and a production like Prism run, with CI and a release, and one mechanic end to end: stamina plus the ground dash, with input, client prediction, server validation, the stamina arc in all its states, and a multiplayer test. Milestone 2: the over the shoulder camera. The remaining mechanics follow in the order the design's dependencies dictate.

## Feel feedback

When the owner reports how a mechanic feels, turn each point into an issue (bug or task) before changing values, and update `docs/PARITY.md` in the same PR as the change.
