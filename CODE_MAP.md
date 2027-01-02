# Code map: Turbocharged Terrain Diffusion

Where things are and what to read for which change. Correct the lines your update touched; leave the rest alone.
Checked against 3.27.0. Main code: `src/main/java/com/github/xandergos/terraindiffusionmc/` (about 360 files, 73,000 lines), so read by task, not by folder.

## How a chunk is made
1. `pipeline/WorldPipeline` runs the diffusion models; `LocalTerrainProvider` turns the result into height and biome tiles (`OceanBathymetry`, `HighCanyons`, `biomev2/` and `continuity/Seam` work on the tile).
2. `world/TerrainDiffusionBiomeSource` hands biomes to the game.
3. `underlands/TurbineV3` fills the blocks: cave field (`Turbine`, `UnderlandsFields`), then surface and ores (`TurbineV3Materials`). Chunks with structures use the game's own fill instead.
4. Structures, then decoration through mixins: `UnderlandsDecorator`, `OceanDecorator`, trails.

## Read this for that change

| Change | Read first | Then, if needed |
|---|---|---|
| A setting | `config/SettingsCatalog`, `config/TerrainDiffusionConfig` (only the matching key), `src/main/resources/terrain-diffusion-mc.properties` | `config/ConfigPresets`, `src/client/.../TtdSettingsScreen` |
| Customize screen, per-world option | `world/WorldScaleSettingsState`, `world/WorldStyle`, `src/client/.../WorldScaleSettingsScreen` | `world/WorldScaleManager` |
| Which biome goes where | `biomev2/ClimateFit`, `biomev2/Zone`, the one classifier (Ocean, Arid, Lowland, Montane, Gap, Baseline) | `biomev2/TerrainContext` |
| Surface blocks, cliffs | `biomev2/LithologySurfacePass`, `biomev2/MountainErosion3D` | `biomev2/StructureChunkSurface` |
| Terralith, Biomes O' Plenty | `biomev2/ModdedBiomes`, `biomev2/ModLayout`, `ttd/modded_zone_biomes.json` | `biome_catalog.json` |
| Cave shape | `underlands/UnderlandsProgram`, `underlands/UnderlandsLayout` | `underlands/UnderlandsFields` |
| Ores | `underlands/LodeRules`, `underlands/UnderlandsMaterialRule` | `underlands/MiningStrata` |
| Cave openings, mountain rooms | `underlands/CaveEntrances`, `mountain/` | |
| Mineshaft towers | `shaft/ShaftLayout`, then the one piece | `shaft/ShaftEncounters` for guards |
| Oceans, harbors | `ocean/OceanBathymetry`; `ocean/harbor/HarborPlanner`, `HarborBuilder` | |
| Mountain gatehouses | `pass/PassPlanner`, `pass/PassPiece` | |
| Fortresses, bridges, trails | `overboost/OverboostPlanner`, `overboost/Blueprint`; trails: `SwitchbackPlanner`, `TrailStamper` | `.nbt` modules in `data/terrain-diffusion-mc/structure/overboost/` |
| Abyssal Vaults | `overboost/vault/VaultPlanner`, `VaultDecor` | |
| Underkingdom | see below | |
| Ironspire | see below | |
| Soldiers that stay dead, sides, who attacks whom | `garrison/Garrison`, `garrison/Side`, `garrison/Troops` | `mixin/GarrisonSidesMixin` |
| Other mods' structures near ours | `compat/structures/GuestStructures` | `mixin/GuestStructureMixin` |
| Voxy, Distant Horizons | `compat/voxy/VoxyLodFeeder`; `compat/dh/TtdLodGenerator` | |
| Explorer map | `explorer/ExplorerServer` (find the route), `assets/terrain-diffusion-mc/explorer/` | `compat/expeditions/ExpeditionsWonders` for wonder tags |
| JEI, JER pages | `src/client/.../client/jei/` | |
| Loot | `data/terrain-diffusion-mc/loot_table/` | |
| Old worlds, updates | `WORLD_SAFETY.md`, `continuity/` | `gradle/world-safety.gradle` |
| Slow or hanging chunks | `telemetry/WorldgenTelemetry`, `telemetry/InferenceTelemetry` output in the log | `pipeline/LocalTerrainProvider`, `twinscroll/VramBudgetManager` |

## Underkingdom (`underkingdom/`, 78 files, 19,000 lines: the biggest part)
Files starting with K are the city, files starting with G are everything around it. One file is roughly one building.
- Always first: `GPlan` (where each part stands) for the grounds; `KGen` and `KModel` for the city.
- Shared tools: `GCanvas` and `KCanvas` (drawing), `GMason` (halls, compounds, cellars), `GLight` (adds light by itself).
- Gate `GGate` (building) and `KGate` (levers, traps). Wall `GWall`. Base `GBase`. Forge `GForge`. Dungeon `GDungeon`. River `GRiver`. Rail `GRail`. Roof `GCeiling`. Keep `KPalace`, `KRooms`, `KDecor`, `KRoyal`. Houses `KHouses`, `GHomes`, `GTowns`, `GTaverns`, `GHanging`.
- Rules in play: `KVault` and `KLocks` (keys), `KClaims` (royal suits), `KLegend` (weapons), `KDeeds` (titles, lift, map), `KGuard` (unbreakable gate), `KWatch` (guards, posts, provoking), `KFallen` (Fallen King, crown).
- Where kingdoms spawn: `KSites`, `KSampler`, `data/.../structure_set/underkingdom.json`.
- Check offline: `GPreview` (grounds), `KPreview` (city), `tools/underkingdom/` (real chunks).

## Ironspire (`ironspire/`)
- Building, locked by world safety: `SPlan` (measures; `turns` 0 is the fortress of 3.27), `SWall` (ring, rooms, gatehouse), `SGrounds` (yards, domes, vents, roads), `SDeep` (caverns, vaults, laboratory), `SShell` (outside of the tower), `STower` (its halls), `SStair`, drawn by `SCanvas`, split into lazily drawn parts by `SBuilt`, set by `SGround`.
- `src/frozen/.../ironspire/*V1`: the small fortress as 3.27 built it, for old plans and half-made ones.
- Where it stands: `SSites` (search, saved results), `SPlacement` (own 26.2 copy), `SStructure` and `STiles`.
- Rules in play: `SHold` (army posts), `SWar` (levels, grilles, bells, conquest), `SHunt` (mounted packs: patrols, hunting, trails), `SSorcerer` (boss), `SKeys` (keys, treasury door, staff).
- Check offline: `./gradlew ironspirePreview -PuseCpu=true -PsArgs="0 2"` walks every step in those gate directions (none named: all four; `low`: the lower tower of scale 1).

## Key couplings
Only follow one of these if the signature, contract, config key or data format on the left changes.
- **Called by Vast Structures, by name:** `LocalTerrainProvider.beginFarLookup`, `endFarLookup`, `lowPriority`; `TerrainColumns.surfaceY`; `WorldScaleManager.getCurrentScale`. Renaming one only logs a warning there, then wonder searches get slow or wrong. Check its `TerrainDiffusionCompat`.
- **Calls into Vast Structures, by name:** `TrailheadCamps` -> `ExplorerCampFeature.placeAtTrailhead`; `ExpeditionsWonders` -> `WonderSitesApi`.
- **Reads Intercooler's files:** `continuity/LandMap` parses the `.linear` header itself. A header change there needs a change here.
- **World generation threads:** `LocalTerrainProvider`, `TurbineV3`, `UnderlandsDecorator`, all structure pieces. They must not touch `ServerLevel` chunks. Index workers (`KSites`, `HarborSites`, `PassSites`) run on their own low-priority threads.
- **Server thread:** `ShaftEncounters`, `KGate`, `KVault`, `KLocks`, `KDeeds`. A terrain request from here freezes the game until the tile is done.
- **`UnderlandsProgram`:** feeds both the graphics card and the Java version; run `underlandsKernelCheck`.
- **`UnderlandsLayout` or `GPlan`:** 30 to 40 files build on each. Changing a method or constant there means a grep for it.
- **Release file names and `SHA256SUMS`:** the pregeneration script downloads by them.

## Two Minecraft versions
`src/` is 26.3. `mc26.2/java/` holds 33 copies for 26.2, mostly mixins, `underlands/` material and density classes, and `biomev2/ModLayoutRule`. If you edit a file that has a copy, port the change. Data files are only ever edited in 26.3 form.

## No need to reread
- `pipeline/FastNoiseLite`, `EDMScheduler`, `LaplacianUtils`, `SyntheticMapFactory`, `explorer/Colormaps`, `infinitetensor/`: fixed maths, ported once.
- `pipeline/OnnxModel`, `libs/`, `CUDA_INSTALL.md`: locked, the build fails if they change.
- `biome/` and `pipeline/BiomeClassifier`: the older rule engine. It still runs for the explorer map and for worlds from before 3.11, but new biome rules go in `biomev2/`.
- `releases/`: gigabytes of jars. Leave it out of every search.
- `CHANGELOG.md`, `README.md`: only the top part when writing a release.
