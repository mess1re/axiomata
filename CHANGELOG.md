# Changelog

## 0.1.0-beta.11.fix.1

- Fixed conflicts with Flerovium and Netherstorm.

## 0.1.0-beta.11

Use Axiomata beta.11 with Siegeworks beta.12. Siegeworks beta.11 requires Axiomata beta.10.

### Added

- Optional Diegesis integration for the drawing table.
- Client and server toggles for structural cracks.
- Server blacklist for blueprints.
- Projectile ricochets and configurable impact materials.
- API for block damage permissions and impact reactions.

### Changed

- Redesigned the drawing table and its menu.
- Updated inkwell models and the rope icon.
- Reworked shield penetration, armour wear and impact knockback.
- Reworked muzzle smoke, volley smoke and impact particles.
- Improved rendering performance for damaged blocks.

### Fixed

- Drawing tables keep unfinished drawings when a blueprint is disabled.
- Construction previews update when a player gains or loses permission to build.
- Protected blocks now ignore projectile callbacks and fire from denied hits.
- Drawing tables refresh their plans on data pack reload and hide disabled blueprints.
- Grounded structures no longer count against a nearby platform's load limit.
- Blueprint placement sometimes failed when the menu closed.
- Players lost momentum when jumping off moving structures.
- Hits on block edges left misaligned craters.
- Fine fragments damaged nearby blocks.
- Incorrect recipe category for the construction hammer.

### Compatibility

- Update Axiomata on both client and server.
- Removed the old projectile damage and shield helpers.

## 0.1.0-beta.10

### Added

- Fabric builds for Minecraft 1.20.1 and 1.21.1.
- Item assembly from drawn blueprints.

### Changed

- Reworked projectile impacts, armour and secondary fragments, with separate physical and HP damage settings and target-specific structure damage profiles.
- New smoke animations and variants.
- Improved construction progress display and reduced collision-query work for large models.

### Fixed

- Hybrid-server compatibility issues on Mohist and Arclight.
- Construction state synchronization on NeoForge.
- Projectile reference-speed overrides from physics profiles.
- Player support on moving structures and native entity collisions during structure movement.
- Interaction reach attributes and published runtime dependencies on Fabric.

### Compatibility

- Projectile profile fields changed: use `directHit` and material properties in place of the former `entity` and `shock` settings. Add-ons using the ballistics API or custom profiles need updating.

## 0.1.0-beta.9

### Added

- `BlueprintEvents.BUILT` fires when a blow finishes a build, with the result, its blueprint and who struck the blow. `ConstructionWork.strike` takes the worker; the hammer passes the player.
- `BlueprintEvents.WORK` quotes the work of each hammer blow on the server, so a listener can make building faster or slower without changing what a stage costs. Fractional progress is saved, and work stops at the stage boundary: surplus never builds the next stage before it is paid for.
- `BlueprintEvents.STAGE_BUILT` names the worker and the stage built, and whether it was built for the first time; the furthest stage ever built is saved, even after the build is taken apart. Integrations that reward progress use `firstCompletion`.
- `BlueprintEvents.PLACEMENT_CHECK` can refuse the final pose of a build placed in the world, before the entity is added or the blueprint used up. `ConstructionDeployer.deploy` takes the worker who places it; players always do.
- `StructureTerrainCollision.clampMotionAt` sweeps a move from a proposed pose without moving the structure, with its supported loads, for planning routes on the server.
- Blueprints can be renamed: `aliases` in the blueprint file lists its former IDs, and blueprint items, drawing tables and unfinished builds saved with them read as the renamed blueprint. `BlueprintDefinitions.canonicalId` gives the current ID for a saved one.
- Structures carry the structures resting on them, including whole stacks, and turn them with their support.
- `StructurePlacement.findOnTop` finds a pose on another structure's solid geometry, lowered from the aimed height so a higher part does not take it; `StructurePlacement.isClear` checks a proposed pose against blocks, the world border, other structures and unfinished sites. `StructureTerrainCollision.clampMotion`, `clampYaw` and `canOccupy` check full geometry against terrain and other structures.
- Blueprints place builds on other finished machines and structures using Axiomata collision geometry, which carry them through construction and reloads. `ConstructionTarget.pick` finds the aimed block or structure surface, for blueprints and other deployment items alike; `ConstructionDeployer.deploy` takes it.
- `CollidableStructure.supportContactGroups()` adds contact-only footing, e.g. the wheel box a machine stands on or a climb-through ladder: it places and carries the load without becoming an obstacle.
- `CollidableStructure.walkStepHeight()` lets walkers climb a structure's own steps when they are taller than a vanilla step.
- Clients learn the progress of every build from Axiomata. `UnderConstruction.constructionStatus()` and `isFullyBuilt()` work on both sides without synchronized fields in the result.
- `ConstructionGeometry` makes the built sections of an unfinished build solid and its built ladders climbable, and tells whether a bone stands yet, e.g. for a rope between two sections.
- `ConstructionGeoRenderer` draws unfinished GeckoLib results. Only a player holding a construction hammer sees the sections still to come and the stage sign. `stageSignHeight` raises the sign over a model taller than its hitbox.
- The Build Sections Blockbench plugin exports the construction markup (File → Export → Construction Markup) and assigns sections to groups too, for bones without cubes.
- `UnderConstruction.acceptsSupport` lets a result refuse blocks it cannot be built on, and `mayWork` decides who may build or take it apart.
- Rope, a shared building material, in the `c:ropes` item tag. Recipes and blueprints can take any rope through `#c:ropes`.
- `BuildProgress.workDone()` gives the share of a build's hammer work done. `MaterialAllocation`, which takes several materials from one inventory the way stages pay for themselves, moved to the public `blueprint.api.construction` package.
- An unfinished result carries no one, and taking a finished one apart sets its riders down. It ignores everything but the construction hammer, does not move on its own (a structure carrying it still does) and keeps its progress in its own save data. Destroyed, it leaves a quarter of what its built stages took and half of what was paid for the stage under way.

### Changed

- Hammer blows land on the active section by the construction markup without any code in the result, including results without collision geometry, whose markup is placed by their position and yaw. Any item in `axiomata:construction_hammers` builds, not only Axiomata's hammer.
- Stacks of resting structures cost far less per tick, and neighbour queries are indexed by chunk column.
- Structures that keep vanilla box movement (`movesByGeometry()` false) collide with other structures' surfaces, and a load never pushes away the structure that carries it.

### Removed

- Builds that end early (`minStages`), starter items (`starter`) and stage `adds`, with `ConstructionStarters`, `BuildProgress.endHere` and `UnderConstruction.applyBuiltData`. A build is finished when every stage stands; results of variable size belong to item recipes. Blueprint files that use these fields no longer load.

### Fixed

- A build asked for its collision while its entity is still being constructed, as Moonrise does, no longer crashes.
- A structure sliding along a floor is no longer stopped by the edge of a tile it only touches.

## 0.1.0-beta.8

### Added

- Shared artillery APIs: projectile flight and aiming, multipart collisions, penetration, block damage and debris.
- Projectile and block-material profiles, datapack reloads and profile synchronization.
- Artillery particles and smoke textures, with scalable muzzle plumes for large guns.
- Manual and automated loading stages with item consumption, tool wear and cancellation.
- The `axiomata:quality_cost_exempt` item tag excludes fixed-count components from blueprint quality costs.
- Contact impacts share an energy budget across struck blocks and nearby surface damage.

### Changed

- Tagged construction materials show their tag name instead of the name of the currently displayed item. Untranslated tags show their ID.
- Paper and ink remain in the drawing table when its screen is closed.

### Fixed

- Unfinished drawings reappear when the table is reopened. Replacing or spoiling paper clears the previous drawing.

## 0.1.0-beta.7

### Notes

- The blueprint definition and construction APIs changed; mods built against 0.1.0-beta.6 need to be rebuilt.
- Builds placed in the world need `result.entity`, and that entity must support construction. The entity is no longer guessed from the item, and blueprints no longer place blocks.
- Construction markup is now one file, `data/<namespace>/construction/<model>.json`, which the server sends to clients. Files in `assets/<namespace>/construction` are no longer read; export the markup again.

### Added

- Blueprint format 3: each stage lists its own materials, by item ID or item tag (`#minecraft:planks`); the build menu shows a tag as "any of …" and cycles through its items. A stage that is undone gives back the items paid for it; `returns` sets what a tag gives back once the stage stands. Files in the old format with lettered ingredients still load.
- Builds can start from a starter item instead of a drawn blueprint, and builds with a minimum stage can be finished early by sneak-attacking with the construction hammer.
- Mistakes in blueprint files are logged with the pack, the field and the reason; a broken override falls back to the file beneath it.
- Warnings at server start and reload for blueprints that players cannot obtain or that use fields with no effect.

### Changed

- Datapack blueprints override the ones inside mod jars on every loader, including NeoForge.

### Fixed

- A stage's materials are taken together, so an item material and a tag material can no longer be paid with the same stack.
- A hammer blow counts only when it lands on the highlighted section, including the gaps between its parts.

## 0.1.0-beta.6

### Fixed

- Fixed a crash on startup with Forge 1.20.1 when OptiFine is installed, or when Forge is older than 47.3.

## 0.1.0-beta.5

### Added

- A clickable update notice when entering a world, shown once per game launch. Disable it with `updates.showNotice` in the client config.
- Client and server configs now include `configVersion = 1`. Missing settings are added while valid existing values are kept; deleting the configs is not needed.

### Changed

- Construction hammer strikes now use wooden impact sounds.

## 0.1.0-beta.4

### Added

- `BlueprintUsedEvent.placed()` returns the construction site a player placed in the world, so integrations can tell who started building it.

## 0.1.0-beta.3

### Fixed

- Fixed the Drawing Table screen not opening on NeoForge 1.21.1.

## 0.1.0-beta.2

### Fixed

- Fixed a client crash on NeoForge 1.21.1 caused by an incompatible renderer mixin signature.

## 0.1.0-beta.1

### Added

- Initial public beta of the blueprint construction and model-based collision systems.
- Forge 1.20.1 and NeoForge 1.21.1 builds.
