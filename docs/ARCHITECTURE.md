# Architecture

Start here to find your way around the code. Keep this file short and current: it describes the project as it is today.

## Modules

| Path                   | Purpose                                                                                                                                                                                                                                                                                                                                                                      |
| ---------------------- | ---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `common/`              | Loader independent logic as plain Java, with no Minecraft classes: ids, the movement core, the config model (`config`) and the stamina arc as numbers (`hud`: geometry, colors, animation), and the payload formats of the `minelock:m` channel (`net`). Its classes ship inside the Fabric jar.                                                                             |
| `fabric/`              | The Fabric mod: entrypoints (`src/main` for both sides, `src/client` for the client only), `fabric.mod.json` and mixin configs, mixins in `mixin` (client mixins in `src/client`), the payload buffer and packet type in `compat/mc`, the per connection session in `server`, and the movement course builder and `/minelock course` in `course`. Builds the jar that ships. |
| `fabric/src/gametest/` | The test mod `minelock-test`: server and client game tests, with Fabric API as a test only dependency. Never shipped.                                                                                                                                                                                                                                                        |
| `fabric/src/test/`     | JUnit tests of the shipped jar (`ShippedJarTest`).                                                                                                                                                                                                                                                                                                                           |
| `gradle.properties`    | Every Minecraft, loader, library and tool version, and `mod_version`.                                                                                                                                                                                                                                                                                                        |
| `scripts/gradle.mjs`   | Runs the Gradle wrapper for npm scripts and lint-staged on Windows and Unix.                                                                                                                                                                                                                                                                                                 |
| `scripts/`             | Project scripts run by npm and Git hooks.                                                                                                                                                                                                                                                                                                                                    |
| `tools/`               | Kit tooling: text style rules, ESLint plugin, kit tests (`tools/test/`).                                                                                                                                                                                                                                                                                                     |
| `tools/parity/`        | Deadlock measurement tools (dev only, never shipped): setup cfgs, overlay and stamina arc extraction from recordings. See `tools/parity/README.md`.                                                                                                                                                                                                                          |
| `.claude/`             | Instructions, skills and hooks for Claude Code.                                                                                                                                                                                                                                                                                                                              |

## Flows

Each flow is a Mermaid diagram with a table that maps its nodes to code. How to write one: `.claude/skills/diagrams/SKILL.md`.

- [Contribution flow](flows/contribution.md): issue to release.
- [Movement tick](flows/movement-tick.md): the order of effects in one client tick.
- [Action validation](flows/action-validation.md): how the server accepts or refuses a predicted action.
- [Session handshake](flows/session-handshake.md): how client and server agree on MineLock and its settings at login.
