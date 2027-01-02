# Turbocharged Terrain Diffusion (TTD)

Fabric mod for Minecraft 26.2 and 26.3, Java 25, no mappings. Version: `mod_version` in `gradle.properties`.

## Build and test
- 26.3: `./gradlew build -PuseCpu=true`. 26.2: the same with `-Pmc=26.2`. Variants: `-PuseCpu=true`, `-PuseCuda=true`, none = Windows DirectML.
- 26.2 stops on a changed file: port the change to its copy in `mc26.2/java/`, then `./gradlew mc262Accept -Pmc=26.2`. See `mc26.2/README.md`.
- Server: `./gradlew runServer -PuseCpu=true` (`-PwithVoxy=true`, `-PwithDh=true`). World type: `terrain-diffusion-mc:terrain_diffusion_scale_<1-6>`; a wrong one silently gives normal terrain.
- Cave kernel, ONNX against Java: `./gradlew underlandsKernelCheck -PuseCpu=true`. Kingdom: `./gradlew underkingdomPreview`.
- Release: `python3 tools/package-release.py`, then `tools/check-merged-jar.py`.
- `releases/` is huge: leave it out of worktrees.
- Colab T4 (`google-colab-cli`): run `colab sessions` before starting a runtime and reuse one that is running. Always `colab stop -s <name>` when a run ends, also after a failure, then check `colab sessions` is empty.

## Don't read or search
- Search with `rg <word> .`: it skips everything in `.ignore`. `grep -r` and `find` do not, so give those a folder such as `src`.
- Never open whole: `releases/` (gigabytes), `libs/`, `CHANGELOG.md` and `releases/README.md` (top part only), `README_MERGED.md`, `README_IN_PROGRESS.md`, `licenses/`, `biome_catalog.json`, `ore_profile.json`, `FastNoiseLite.java`.
- Send build and server output to a file, then read the last 50 lines or search it for `ERROR` and `Caused by:`.

## Checks in every build
- `gradle/gpu-guardrail.gradle`: hashes of `libs/`, `OnnxModel.java`, `CUDA_INSTALL.md`.
- `gradle/world-safety.gradle`: structure blueprints, heights, names, kingdom grid. What to do when it stops: `WORLD_SAFETY.md`.

## Where things are
Read `CODE_MAP.md` first: which files to open for which change, key couplings, and what not to reread.

## Traps
- On a worldgen worker, never ask `ServerLevel` for chunks or structures, and never wait for `ChunkMap.read`: both deadlock. Use the region, or `continuity/SavedChunks`.
- `ChunkGenerator.getMinY()` is -464 at every scale; use the level's real bottom.
- Structure `.nbt` files need a DataVersion from before 26.x, or they load empty.
- Underlands interpolation stays 4x8x4; `cell_size_y` 4 hangs at scale 6.
- Ore changes make `ore_profile.json` stale: run `tools/ore-profile.py`.
- Two runs of the same build differ slightly in cave decoration: compare with a control run.
