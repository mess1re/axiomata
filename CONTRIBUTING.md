# Contributing to Axiomata

Pull requests are welcome. If you need a new hook for your mod, it helps to see the
code you’d like to write against it. A few lines showing where you need control and
what information you’re missing are enough to start the discussion.

## Code style

Use four spaces and explicit imports. Keep formatting changes local to the code you touch.

For public APIs, document the assumptions a caller could easily get wrong. In
[`CollidableStructure`](src/main/java/me/mss1r/axiomata/collision/CollidableStructure.java),
for example, callers need to know that `previousCollisionGroups()` represents the
previous tick. Returning a live list of animated parts can break movement on a deck.

When adding an optional feature to an interface that other mods implement, prefer
a default method that preserves their current behavior. For a breaking change,
include a migration example in the PR.

## Cross-version changes

Stonecutter keeps 1.21.1 active in Git. Edit the shared files under `src` and keep
version guards around the Minecraft calls that differ. The commented-out 1.20.1 branches
are still compiled for that target.

For loader-specific calls from shared code, check
[`AxiomataPlatform`](src/main/java/me/mss1r/axiomata/platform/AxiomataPlatform.java)
first. Each `@ExpectPlatform` method has a matching `AxiomataPlatformImpl` method
in Fabric, Forge and NeoForge.

## Testing

Run `./gradlew build` with JDK 21 to build all four targets. Gradle uses a Java 17
toolchain for 1.20.1.

- The common unit tests skip collision tests, `BlueprintItemUseTest` and
  `UnderConstructionInitializationTest`. Run `./gradlew :test-runtime:test` to
  exercise those against the assembled NeoForge jar with mixins applied.
- Fabric server tests run separately from `build`. To cover both Minecraft versions,
  run `./gradlew :fabric:1.20.1:runGameTest :fabric:1.21.1:runGameTest`.

For fixes you tested in-game, include the steps to reproduce the bug and the
Minecraft version and loader you tested on.
