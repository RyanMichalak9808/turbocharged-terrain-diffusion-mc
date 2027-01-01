# Turbocharged Terrain Diffusion (TTD)

Fabric mod for Minecraft 26.2 and 26.3, Java 25, no mappings. Version: `mod_version` in `gradle.properties`.

## Build and test
- 26.3: `./gradlew build -PuseCpu=true`. 26.2: the same with `-Pmc=26.2`. Variants: `-PuseCpu=true`, `-PuseCuda=true`, none = Windows DirectML.
- 26.2 stops on a changed file: port the change to its copy in `mc26.2/java/`, then `./gradlew mc262Accept -Pmc=26.2`. See `mc26.2/README.md`.
- Server: `./gradlew runServer -PuseCpu=true` (`-PwithVoxy=true`, `-PwithDh=true`). World type: `terrain-diffusion-mc:terrain_diffusion_scale_<1-6>`; a wrong one silently gives normal terrain.
- Cave kernel, ONNX against Java: `./gradlew underlandsKernelCheck -PuseCpu=true`. Kingdom: `./gradlew underkingdomPreview`.
- Release: `python3 tools/package-release.py`, then `tools/check-merged-jar.py`.
- `releases/` is huge: leave it out of searches and worktrees.

## Checks in every build
- `gradle/gpu-guardrail.gradle`: hashes of `libs/`, `OnnxModel.java`, `CUDA_INSTALL.md`.
- `gradle/world-safety.gradle`: structure blueprints, heights, names, kingdom grid. What to do when it stops: `WORLD_SAFETY.md`.

## Code map (`src/main/java/com/github/xandergos/terraindiffusionmc/`)
- `pipeline/`: diffusion model, terrain tiles (`LocalTerrainProvider`). `twinscroll/`: ONNX sessions.
- `underlands/`: Turbine v3 block fill, caves, ores. `mountain/`, `shaft/`: cave rooms, mineshaft towers. `biomev2/`: biomes, surface, erosion. `ocean/`, `pass/`: seas, harbors, gatehouses.
- `underkingdom/`: K* = city, G* = grounds. `overboost/`: mega-structures, trails, vaults.
- `continuity/`: old worlds after an update. `world/`: per-world options. `compat/`: other mods, `compat/mc/McCompat.java` = version differences.
- `config/SettingsCatalog.java`: every setting must be listed here.

## Traps
- On a worldgen worker, never ask `ServerLevel` for chunks or structures, and never wait for `ChunkMap.read`: both deadlock. Use the region, or `continuity/SavedChunks`.
- `ChunkGenerator.getMinY()` is -464 at every scale; use the level's real bottom.
- Structure `.nbt` files need a DataVersion from before 26.x, or they load empty.
- Underlands interpolation stays 4x8x4; `cell_size_y` 4 hangs at scale 6.
- Ore changes make `ore_profile.json` stale: run `tools/ore-profile.py`.
- Two runs of the same build differ slightly in cave decoration: compare with a control run.
