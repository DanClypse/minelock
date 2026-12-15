---
paths:
  - '**/*.java'
  - '**/src/**/resources/**'
  - '**/*.gradle*'
  - 'gradle.properties'
---

# Minecraft engineering rules

Target: Minecraft 26.1.2 on Fabric. NeoForge and Forge come later; keep the code ready for them, but do not build them until a milestone plans it. Since 26.1, Minecraft ships unobfuscated with Mojang names and needs Java 25.

## Verify, never invent

- Every class, method, field, event, packet, registry and version used is confirmed in the target's decompiled sources (Loom `genSources`) or official docs before it is written down or coded.
- Check toolchain and dependency versions live (Fabric meta, Maven, Gradle and plugin release pages) at the start of each milestone.

## Layout for loaders and updates

- `common`: loader independent logic (movement core, config model, packet formats, HUD layout math). The movement core imports no Minecraft class.
- One module per loader (`fabric` now). Loader differences sit behind small platform interfaces in `common`.
- Volatile vanilla APIs (rendering, GUI, input, networking codecs) sit behind adapters in one `compat/mc` package per module, so a version update touches only those.
- Ids (mod id, payload ids, key mapping ids, config keys, sound ids) are constants in one place.

## No runtime dependencies

- Players install only the loader and MineLock. Fabric API is not allowed at runtime. Build, development and test tools that never ship in the jar are allowed.
- The built jar's `fabric.mod.json` depends only on `minecraft`, `fabricloader` and `java`; a test fails if it gains another.
- Use Fabric Loader entrypoints and mixins, and vanilla systems: custom payloads, key mappings, config files, screens.

## Hooks into the game, in this order

1. A loader entrypoint.
2. A vanilla extension point or data driven mechanism.
3. A minimal mixin: MixinExtras injectors first, never `@Overwrite`, target confirmed in source, `required` in development. One mixin class per feature, isolated, so NeoForge and Forge can replace it with their own events.

## Sides and threads

- Client classes never load on a dedicated server: client code lives in client source sets or packages that only client entrypoints reach.
- World changes run on the server thread; packet handlers schedule their work onto it.

## Server authority

The client predicts movement for responsiveness. The server owns stamina, charges and cooldowns, validates every movement action against them and the world, and corrects the client when they disagree.

## Rendering

Only through the game's render API of the target version; no direct OpenGL calls. From 26.2, players can choose a Vulkan backend, so direct OpenGL breaks for them.

## Stable contracts

Config keys, packet formats, key mapping ids and public API are contracts. Changing one is a breaking change (`!`), with a migration when existing configs could break. Dropping a Minecraft or loader version is breaking too.

## Build

- Gradle, from the official Fabric template, in the `common` plus loader modules layout. Java 25 toolchain.
- Every Minecraft, loader, library and tool version lives only in `gradle.properties` or the Gradle version catalog.
- The version is `mod_version` in `gradle.properties`, written only by release-please (between `# x-release-please-start-version` and `# x-release-please-end`). The jar name carries the game version as build metadata: `minelock-fabric-<version>+mc26.1.2.jar`.
- Spotless formats Java; Prettier formats Markdown, JSON and YAML. `npm run check:project` runs `./gradlew check`.

## Licensing

Respect the license of everything read, reused or bundled, and credit its authors. Never copy code from another mod unless its license allows it and it is credited. Assets we did not create need a license that allows their use.

## New loaders and versions

Adding NeoForge or Forge, or updating to a later Minecraft version, is its own milestone, planned when the user asks for it: read the loader's or version's porting notes, then follow the design's adapter boundaries.
