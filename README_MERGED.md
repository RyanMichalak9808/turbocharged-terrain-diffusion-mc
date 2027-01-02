# Terrain Diffusion (TTD)

**AI-powered procedural world generation for Minecraft 26.3.**  
Built on the SIGGRAPH 2026 *InfiniteDiffusion* research by `xandergos`, this edition expands the original surface-only generator into a full-world engine—adding deep **Twinscroll** underground caverns, **Turbine v2** GPU/CPU terrain acceleration, **Overboost** ruins and **Abyssal Vaults**, Distant Horizons cavern LODs, and an in-game **Escape Config Menu** with hardware presets.

## [Hardware Requirements](#hardware-requirements-read-first) • [What's New vs. Original Terrain Diffusion](#whats-new-vs-original-terrain-diffusion) • [Speed Benchmarks](#how-much-faster-is-it) • [Quick Start](#quick-start) • [World Scale](#choosing-a-world-scale) • [In-Game Menu & Presets](#in-game-config-menu--presets) • [Commands](#commands) • [Full Config Reference](#full-configuration-reference) • [Recent Updates](#recent-updates) • [Downloads](#downloads) • [Features in Depth](#features-in-depth)

---

## Recent Updates

This README is kept short on version history. **Every release, with its fixes and settings, is in [CHANGELOG.md](CHANGELOG.md).** The current version is **3.28.0 (The Ring of Ironspire)**. The headline additions since 3.5.4:

* **3.28.0 The Ring of Ironspire:** the fortress rebuilt at full size, with a tower 456 blocks high in a ring wall 1,000 across, full of halls, caverns, armories and an army of hundreds, and packs of riders outside that hunt you down. At world scale 3 and up, new Underkingdoms lie in the deeper caves.
* **3.27.0 Ironspire:** a black tower fortress to conquer, with an army of 156, ten guarded levels, the White Sorcerer and a treasury. The Underkingdom gets guards who leave you alone until you provoke them, and the Fallen King, who carries a crown worth having.
* **3.26.9 Clear Road:** pregeneration no longer hangs where new land meets land made before an update.
* **3.26.8 Common Ground:** your world survives updates. Land you already have stays as it is, new land is fitted to it in height and biome, and buildings and kingdoms at the edge are not cut in half.
* **3.26.7 No Gaps Behind:** Voxy's far terrain keeps up when you fly fast, so there are no more square holes behind you, and it fills in much sooner after joining.
* **3.26.6 Few and Far Between:** Underkingdoms are five times rarer, each player may claim one of the eight royal suits in each kingdom, new stories about the great warriors who wore them, and a bow, a crossbow and a shield among the legendary weapons.
* **3.26.5 Lamps and Legends:** light in every room, yard, street and stair of the Underkingdom, a bigger keep with 40 furnished rooms and a map wall, a military base with a proper hospital, 139 bunk beds and a supply room, eight legendary weapons with powers of their own in the royal vault, homes and gardens hanging from the cavern's roof, ballistas on the outer wall, and a drawbridge that spans the whole moat.
* **3.26.4 Bars and Barbs:** wither bolts in the great gate's arrow traps, barred stone windows in its control room, a stair from the rear gate's wall walk to the ground, a high vault instead of a rock face over the entrance, and mineshafts that end above a kingdom instead of being cut off by it.
* **3.26.3 Crystal Skies:** glowing crystals instead of lamps in the cave roof over the keep, street lamps along every lane of the kingdom, no lava running down hillsides or fortress walls, pass walls that end inside the mountain and stand far apart, and no villages against a fortress or at the edge of a canyon.
* **3.26.2 Order in the Realm:** biomes follow altitude and climate, canyons only in the high country, level Overboost compounds, a great gate with moving drawbridge, portcullises and arrow traps, a grand stair to the throne, far more houses, locked storehouses, and less memory waste.
* **3.26.1 Solid Ground:** the forge stairs are open in every kingdom, a mountain of rock with ore around the quarry, no sculk or ancient cities in a kingdom, a proper end for the aqueduct, and furnished wall towers.
* **3.26.0 Pillars of the Deep:** the kingdom becomes a fortress hewn from the rock: a wall half as wide again with towers up to the cavern roof, a lava moat, a river from the sea, a railway, royal gardens with a world tree, a night market, a bigger base, royal tombs and a vault that locks behind you.
* **3.25.1 Two Worlds, One Jar:** the same jar runs on Minecraft 26.2 and 26.3.
* **3.25.0 The Great Kingdom:** the Underkingdom becomes a kingdom four times as wide: a great forge with named weapons, a dungeon, an outer wall and gate, an avenue of kings, a military base, villages, slums, an inn and a deep quarry.
* **3.24.0 Prospector's Notes:** ore depth page in JEI, TTD's chests in Just Enough Resources.
* **3.23.0 Compass and Chart:** compass mods search without freezing the server, waypoints for Xaero's Minimap and JourneyMap, BlueMap markers, no villages from structure mods on cliffs.
* **3.22.0 Hollow Peaks:** crystal caverns, underground waterfalls and magma caves inside the mountains, small finds, mineshaft lights.
* **3.21.0 Crown and Keys:** Underkingdom throne hall, royal vault, districts, people and city lighting, plus a chat warning when the memory limit is low for the world scale (Fair Warning).
* **3.20.1 Rain Check:** hot, rainy land gets jungles again in "Biome mods replace" worlds.
* **3.20.0 Two Worlds:** the first release for Minecraft 26.2 as well as 26.3.
* **3.19.0 Raise the Rafters:** a fuller Underkingdom keep whose mounts and chimneys reach the cavern roof.
* **3.18.1 Straight to CPU:** the CPU build is faster and keeps its models loaded (about 3 GB more RAM).
* **3.18.0 Your Biomes, Your Way:** Biome Layout choice for Terralith and Biomes O' Plenty.
* **3.17.1 No Nagging:** no more "experimental settings" warning.
* **3.17.0 Guest Biomes:** optional support for Terralith, Biomes O' Plenty and several structure mods.
* **3.16.x:** per-world switches on **Create World > Customize** for Mountain Erosion, Mining strata vs Classic caves and Mineshaft Towers (3.16.0, 3.16.1); more Ancient Cities (3.16.2, 3.16.10); a scrolling Customize screen (3.16.3); better Underkingdom and harbor loot (3.16.4, 3.16.6, 3.16.14); freeze, spawn hang and slowdown fixes (3.16.7 to 3.16.11); faster generation (3.16.12, 3.16.13); no more ravines (3.16.14).
* **3.15.0 Weathered Rock:** no deepslate on mountain tops, worn gullies, subtler ledges.
* **3.14.x Underkingdom:** an underground city carved into huge underlands caverns, with palace turrets, spires and drydock slips.
* **3.13.0 Fjords and Passes:** drowned glacial valleys, mountain pass gatehouses, 18 more biome zones.
* **3.12.0 Deep Water:** ocean geography (shelves, trenches, ridges, atolls, sea stacks, salt marshes), Bastion Harbor and Sea-Gate Citadel, fleet graveyards.
* **3.11.0 Many Biomes:** Biome Classifier V2 (62 zones) and 3D mountain erosion in Turbine v3, `/td-zone`.
* **3.10.0 Deep Shafts:** mining strata and mineshaft towers with guards, Hoist Bells and a rail incline.
* **3.9.x:** per-world Compress Biomes, Scrunch Factor and Compress World; `/td-explore-bonus` wonder layer.
* **3.8.x:** Turbine v3 fused material pass (the only Turbine engine now), modular Abyssal Vaults, heap fixes.
* **3.7.0:** the in-game settings menu and presets.
* **3.6.0:** Turbine v2 GPU terrain fill, vault rate setting, detailed world generation logging.

Everything after 3.17.0 was renumbered on 2026-12-27 so that no number is skipped. If you have an older download, see [About the version numbers](CHANGELOG.md#about-the-version-numbers).

Several sections below were written for 3.6 to 3.8 and are kept as they are. Where a later release changed something, a **Note (3.16.2)** says so.

---

## Hardware Requirements (Read First)

> **1. A Dedicated GPU Is Strongly Recommended**  
> Terrain Diffusion runs neural networks in real time to generate terrain. **Without a dedicated GPU, chunk generation cannot run fast at all.** CPU-only mode works as a fallback (and Turbine v2 makes CPU terrain fill much faster than before), but flying, exploring, or pre-generating worlds without a GPU will still be severely bottlenecked by diffusion inference.

> **2. Allocate More Than 4 GB of RAM (`6 GB – 12 GB` Recommended)**  
> **Do not leave Minecraft at its default 2 GB–4 GB RAM allocation.** Between tall Scale 2–6 worlds, parallel chunk workers, and ~2.5 GB of diffusion model data, 4 GB leaves almost no headroom and can cause heavy garbage-collection stutters or crashes. Set your launcher to **`-Xmx6G` through `-Xmx12G`** (while leaving at least 4–6 GB of free system RAM for Windows/Linux and native GPU buffers).

| Component | Minimum | Recommended | Notes |
| :--- | :--- | :--- | :--- |
| **GPU / VRAM** | Dedicated GPU with **2+ GB VRAM** *(CPU fallback works, very slow)* | **NVIDIA GPU (CUDA)** or **Windows DirectML GPU** with **4–8+ GB VRAM** | `-cuda` build requires CUDA/cuDNN (`CUDA_INSTALL.md`); `-windows` build works out of the box |
| **Minecraft RAM (`-Xmx`)** | **4 GB** *(tight; requires `gameplay` preset)* | **6 GB – 12 GB** | Avoid setting `-Xmx` above ~12 GB on 16–24 GB PCs so native ONNX/CUDA memory isn't starved |
| **Minecraft & Loader** | **Minecraft 26.3** + **Fabric Loader 0.20.1+** | Same + **Fabric API** & **C2ME** | Fabric API is required; C2ME is strongly recommended for multi-threaded chunk speed |
| **Java** | **Java 25** | **Java 25** | Older Java versions fail to initialize native ONNX/CUDA libraries |
| **Storage** | **~3 GB** free | SSD with **5+ GB** free | Models download automatically on your first online launch |

**NOTE:** This build is GTX 10__ Compatible. This was designed with a GTX1070 in mind. Newer cards can also run this but will not be fully efficient (see development plans down below)
**ALSO NOTE:** You can run this mod with no graphics card, however it will be very slow.

---

## Downloads

The current version on `master` is **3.28.0 for Minecraft 26.3 and 26.2** (Fabric Loader 0.20.1+, Fabric API, **Java 25**). **The same jar works on both Minecraft versions.** The CUDA build still uses ONNX Runtime 1.18.0 (CUDA 12 + cuDNN 8), so it works on older NVIDIA cards such as the GTX 1070.

| Build | Jar | Setup |
|-------|-----|-------|
| **CUDA** (NVIDIA) | `terrain-diffusion-mc-3.28.0-cuda+26.2-26.3.jar` | CUDA 12.x + **cuDNN 8.9.7**, see [CUDA_INSTALL.md](CUDA_INSTALL.md) |
| **Windows** (DirectML, any modern GPU) | [`terrain-diffusion-mc-3.28.0-windows+26.2-26.3.jar`](https://github.com/RyanMichalak9808/terrain-diffusion-mc/raw/master/releases/3.28.0/26.2-26.3/terrain-diffusion-mc-3.28.0-windows%2B26.2-26.3.jar) | None |
| **CPU** (any machine, slower) | `terrain-diffusion-mc-3.28.0-cpu+26.2-26.3.jar` | None |

On Windows, download [`get-3.28.0-cuda-jar.bat`](https://github.com/RyanMichalak9808/terrain-diffusion-mc/raw/master/releases/3.28.0/26.2-26.3/cuda/get-3.28.0-cuda-jar.bat) (or [`get-3.28.0-cpu-jar.bat`](https://github.com/RyanMichalak9808/terrain-diffusion-mc/raw/master/releases/3.28.0/26.2-26.3/cpu/get-3.28.0-cpu-jar.bat)) and double-click it. It downloads the jar's parts from [`releases/3.28.0/26.2-26.3/`](releases/3.28.0/26.2-26.3/), joins them and checks the result. You can also build a jar yourself with `./gradlew build` (Java 25); that one is for Minecraft 26.3 only, or for 26.2 only with `-Pmc=26.2`. Put the jar in your Minecraft `mods/` folder.

Every earlier build is kept in [`releases/archived releases/`](releases/archived%20releases/); see [`releases/README.md`](releases/README.md).

The older 1.21.11 jars (mod 2.2.0) can still be downloaded from [`releases/archived releases/before-3.12/`](releases/archived%20releases/before-3.12/) and on the [v2.2.1 release page](https://github.com/RyanMichalak9808/terrain-diffusion-mc/releases/tag/v2.2.1); their source is on the `cudnn-8.9-backup` branch.

### ✅ Tested: GTX 1070 + CUDA build

The `-cuda` jar has been tested and works on a **GTX 1070** (Windows, NVIDIA driver 581.42). Chunky pre-generation at radius 500 took about 30–60 seconds. Setup that worked:

1. **CUDA 12.9**: in the installer choose *Custom*, select only **CUDA → Runtime** (with everything under it), and uncheck everything else, including the driver components.
2. **cuDNN 8.9.7 for CUDA 12.x** (Windows zip from the [cuDNN archive](https://developer.nvidia.com/rdp/cudnn-archive)). Copy the DLLs from its `bin` folder into `C:\Program Files\NVIDIA GPU Computing Toolkit\CUDA\v12.9\bin`. cuDNN 9 alone does **not** work with this build.
3. Make sure `C:\Program Files\NVIDIA GPU Computing Toolkit\CUDA\v12.9\bin` is on your PATH, then restart your PC.

To check that everything is found, run this in PowerShell. All lines should print `OK`:

```powershell
foreach ($d in 'cudart64_12.dll','cublas64_12.dll','cublasLt64_12.dll','cufft64_11.dll','cudnn64_8.dll','cudnn_ops_infer64_8.dll','cudnn_cnn_infer64_8.dll') { $p = (Get-Command $d -ErrorAction SilentlyContinue).Source; if ($p) { "OK       $d  ->  $p" } else { "MISSING  $d" } }
```

If the log shows `LoadLibrary failed with error 126`, one of those files is missing from PATH. If the error names `zlibwapi.dll`, copy `dll_x64\zlibwapi.dll` from [zlib123dllx64.zip](http://www.winimage.com/zLibDll/zlib123dllx64.zip) into the same `bin` folder.

Tip: with 8 GB of VRAM, setting `inference.offload_models=false` in `config/terrain-diffusion-mc.properties` keeps all models on the GPU for faster generation.

## Which version should I use?

Three builds are available on the [Releases](https://github.com/RyanMichalak9808/terrain-diffusion-mc/tree/master/releases) page:

**The CPU build is slow unless you are on MacOS.**

| Build                     | Supports                    | Setup required                          |
|---------------------------| --------------------------- | --------------------------------------- |
| **Windows** (recommended) | Windows with any modern GPU | None                                    |
| **CUDA**                  | NVIDIA GPUs                 | [CUDA + cuDNN install](CUDA_INSTALL.md) |
| **CPU**                   | Everything else             | None                                    |

> **Mac users:** the CPU build automatically uses CoreML for hardware acceleration on Apple Silicon. No extra setup is needed.

Use the `-cuda` build only if you are on Linux, or have an NVIDIA GPU and prefer CUDA (may improve performance).

---

## What's New vs. Original Terrain Diffusion

If you are coming from the original `xandergos/terrain-diffusion-mc` release, here is everything added in this version:

* **Twinscroll Underground Engine:** Adds massive, multi-level subterranean caverns (**the Underlands**) beneath the diffusion surface world instead of plain vanilla caves.
* **Turbine v1 & Turbine v2 Acceleration:**
  * **Turbine v1** moved cave density generation onto the GPU.
  * **Turbine v2** replaces Minecraft's slow block-by-block `noise fill` and aquifer loops with a vectorized `turbine_v2.onnx` kernel (`uint8` block IDs), O(1) whole-section skips for uniform stone/water/sky sections, direct `PalettedContainer` storage writes, and zero-allocation pinned batch buffers—while automatically falling back to vanilla fill near villages (~6% of chunks) so structures sit cleanly on the ground.
* **Overboost Structures & Abyssal Vaults:** Adds 44 custom Overboost ruin, bridge, temple, and underground structure modules with A* trail routing, plus deep **Abyssal Vault** deepslate halls on cavern floors with full-footprint stability checks, foundations, cleared doorsteps, and configurable spawn rates (`underlands.abyssal_vault_rate`).
* **VRAM Budget & GPU Concurrency Gate:** Adds explicit VRAM caps (`inference.diffusion.vram_limit_mb`, `inference.turbine.vram_limit_mb`, `inference.total_vram_ceiling_mb`) and `inference.gpu_concurrency` so diffusion and Turbine never stack memory spikes on top of shaders or Distant Horizons.
* **Distant Horizons Underlands LOD Carving:** Optional `distant_horizons.include_underlands=true` carves coarse `4×8` cavern air pockets into Distant Horizons LOD rock so deep caverns are not drawn as solid walls past render distance.
* **In-Game Escape Menu, Presets & `/td-config`:** Hit `Esc` → `TTD Config` in singleplayer—or as a multiplayer operator—to switch presets (`Gameplay`, `Pregen`, `Low-VRAM`, `Server`) and live-reload settings without restarting. Includes tab-completed `/td-config` commands for vanilla clients.
> **Note (3.16.2):** Turbine v1 and v2 were folded into a single **Turbine v3** engine in 3.8.3 and 3.8.7 (see the [CHANGELOG](CHANGELOG.md)). The v1/v2 descriptions here and the `twinscroll.turbine.version` setting describe the 3.6 era. Everything v2 does (GPU block fill, section skips, pinned buffers) is still in Turbine v3, which adds a fused material pass and the mining strata. The abyssal vault is now assembled from 32 modules in 8 palettes (3.8.1).

* **Live Worldgen & GPU Telemetry:** Logs 60-second `Worldgen summary` and inference diagnostics to `latest.log` (chunks/sec, per-step CPU work vs. wait time, GC pauses, allocation rate in MB/s, and `nvidia-smi` VRAM/load/temp metrics).

---

## How Much Faster Is It?

Vanilla's per-block noise and aquifer loop was previously the #1 CPU bottleneck on tall Terrain Diffusion columns (2,000+ blocks high at Scale 3–6). **Turbine v2** eliminates that bottleneck on both GPU and CPU:

| Pipeline Metric | Before (Vanilla Fill / v1) | Now (Turbine v2) | Improvement |
| :--- | :---: | :---: | :--- |
| **Terrain Fill CPU Time (GPU Kernel)** | `14.9 – 19.2 ms` / chunk | **`~2.0 ms` / chunk** | **7.5× – 9.6× faster** *(up to 89% less CPU time)* |
| **Terrain Fill CPU Time (CPU Kernel)** | `14.9 – 19.2 ms` / chunk | **`~4.0 – 4.1 ms` / chunk** | **3.6× – 4.8× faster** *(79% less CPU time)* |
| **Overall Worldgen CPU per Chunk** | Baseline (100%) | **~67% of baseline** | **~33% faster overall** across all worldgen stages |
| **Pregen Throughput (with C2ME + GPU)** | ~50 – 66 chunks/sec | **200+ chunks/sec** | **3× – 4× higher world pregen speed** |
| **Batch Heap Allocations** | Per-chunk array churn | **0 bytes/batch** *(pinned buffers)* | Eliminates young-gen GC spikes during fast flight/pregen |

---

## Quick Start

1. **Install dependencies:** Install **Fabric Loader 0.20.1+** for **Minecraft 26.3** and place **Fabric API** + the **Terrain Diffusion** `.jar` into your `mods/` folder *(add **C2ME** for best chunk speeds)*.
2. **Allocate RAM:** Set your launcher JVM memory to **`-Xmx6G` – `-Xmx10G`** (more than 4 GB is strongly recommended).
3. **Download models (first launch):** Launch the game once while online. TTD automatically downloads ~2.5 GB of terrain models into `.minecraft/terrain-diffusion-models/`.
4. **Create a world:** Go to **Singleplayer → Create New World → World**, set **World Type** to **Terrain Diffusion**, and click **Customize** to choose your **World Scale** (`2` or `3` is recommended).
5. **Scout your world:** TTD automatically finds dry land near `(0, 0)`. Run `/td-explore` in-game to open the interactive terrain and climate map in your browser.

---

## Exploring the World

The mod includes a built-in terrain explorer web UI. Run the `/td-explore` command in-game; it will print a clickable link (e.g. `http://localhost:19801`) that opens an interactive map in your browser. Click the map on the left to open a "detailed view". Click the detailed view to get coordinates in the bottom left. You can also filter for certain climates.

Use the explorer to scout continents, mountains, islands, and other interesting terrain before venturing out in Minecraft.

---

## Choosing a World Scale

Click **Customize** on the **Terrain Diffusion** world type during world creation to pick a **World Scale (`1`–`6`)**. Scale sets how many real-world meters each Minecraft block represents and adjusts maximum world height:

| Scale | Resolution | Max World Height | Best For | Hardware Impact |
| :--- | :---: | :---: | :--- | :--- |
| **`1`** | 30 m / block | Compact | Fast exploration on entry-level GPUs | Higher GPU diffusion rate, lowest CPU column height |
| **`2`** | **15 m / block** | **Standard+ (Recommended)** | **Balanced survival & realistic mountains** | **Best overall balance of scale, detail, and FPS/CPS** |
| **`3`** | **10 m / block** | **Tall (Recommended)** | **Epic peaks & deep Underlands caverns** | Moderate CPU load; great on modern 6+ core CPUs |
| **`4`–`5`** | 6–7.5 m / block | Very Tall | Massive builds & Distant Horizons vistas | High CPU & RAM usage per chunk (`8+ GB` RAM recommended) |
| **`6`** | 5 m / block | **~2,496 blocks tall** | Extreme 1:5 expeditions & massive caverns | Very heavy CPU/RAM load; best pre-generated with `pregen` preset |

> **Note (3.16.2):** The heights above are the original 3.6 wording. Exact numbers: `min_y` is -64 at scale 1, -144 at scale 2, -304 at scale 4 and -464 at scale 6, and scale 6 reaches Y 2031 (the 26.3 maximum). The Customize screen also holds the per-world settings listed under [Per-World Settings](#per-world-settings).

> **Important:** World Scale is locked at world creation. Avoid switching `twinscroll.turbine.version` (`1` ↔ `2`) on an existing world to prevent chunk border seams.

---

### Per-World Settings

For Terrain Diffusion worlds, click **Customize** in world creation and set:

- `World Scale` (`1..6`)
- `Compress World` (on/off, off by default) and `World Compression` (scale divided by a whole number: keeps the heights of your scale but draws the terrain narrower, so slopes get that many times steeper; recommended is the choice closest to 1.5x)
- `Compress Biomes` (on/off, off by default)
- `Scrunch Factor` (`1..6` in steps of 0.5; follows the recommendation for the scale until you move it, the `R` button puts it back)

All three are saved with the world when it is created and never change afterwards. Worlds made before 3.9.0 load with biome compression off, so they look exactly as before.

**Biome compression** shrinks biome patches so a small area holds more biomes: the climate (temperature, rainfall, seasons) and the biome noise are read at `position x factor`, so every biome is `factor` times narrower and about `factor²` times as many fit in the same area. Elevation, rivers, coasts and mountains still come from the real position, so heights and slopes are exactly what the world scale gives (it does **not** make mountains steeper). Temperature is corrected from the borrowed climate's elevation to the local one, so peaks stay snowy and valleys stay warm. The cost: past the recommendation biomes turn patchy and stop following the land (a desert patch next to a jungle on the same hillside).

Recommended scrunch factor per scale: 1 -> 1.5, 2 -> 3, 3 -> 3.5, 4 -> 4, 5 -> 4.5, 6 -> 5.

Dedicated servers: the scale comes from `level-type=terrain-diffusion-mc:terrain_diffusion_scale_N`, world compression from `worldgen.compress_world` and `worldgen.world_compression`, and biome compression from `worldgen.compress_biomes` and `worldgen.biome_scrunch` (`0` = recommended for the scale) in `config/terrain-diffusion-mc.properties`. Both are read only when the world is first created. `/td-status` shows what the loaded world uses.

The world scale also affects:

- how many real-world meters each block represents (`scale=1` => `30m/block`, `scale=2` => `15m/block`, etc.)
- world max height for newly created worlds (assumes tallest point is 10000 real-world meters)
- 2 is recommended for a good balance of scale and playability. Use 1 for smaller, more compressed worlds.
- Lower values put more stress on the GPU (Terrain Diffusion runs more often), while higher values put more stress on the CPU (larger world height). Most modern GPUs will be bottlenecked by the CPU around scale 2 or 3.

For the later per-world switches (3.16.x), also on **Create World > Customize** and stored in the world save:

- **Mountain Erosion** on/off: off gives smooth heightmap mountains (no overhangs, couloirs, arches or karst sinkholes).
- **Caves: Mining strata or Classic:** Mining strata is the strip-mining friendly layout (solid crust shelves, alpine ores, cliff scaffolding; no ravines since 3.16.14). Classic is the plain Turbine caverns.
- **Mineshaft Towers** yes/no: the elevators work with either cave style.
- **Biome Layout** (3.18.0): "TTD + mods blended" puts Terralith and Biomes O' Plenty biomes inside matching TTD zones; "Biome mods replace" lets those mods place all biomes on TTD terrain.
- Dedicated servers set the defaults for new worlds with `erosion.enabled`, `caves.mining_strata`, `shafts.towers` and `biomes.mod_layout`.

See [CHANGELOG.md](CHANGELOG.md) (3.9.0 onward) for details.

---

## In-Game Config Menu & Presets

You do not need to edit config files by hand:

1. Press **`Esc`** in-game and click **`TTD Config`** *(available in singleplayer, and in multiplayer for server operators)*.
2. Choose a **Preset** at the top—modified rows highlight automatically so you can preview changes.
3. Click **Save & Apply** to write `config/terrain-diffusion-mc.properties` and hot-reload GPU/Turbine sessions immediately.

> **Note (3.16.2):** In the 3.7.0 and later builds the Escape-menu button is labelled **TTD Settings**, and the presets are named Pre-generate, Gameplay and Showcase (single player) and Server: Live, Server: Pregen and Server: No GPU (dedicated server). A fresh install picks the one that fits the machine. `/td-config preset <name>|auto` also works. If the preset names in the tables below differ from your build, the in-game list is the one that counts.

Presets only adjust performance, batching, and VRAM limits—they never overwrite personal world preferences like `underlands.abyssal_vault_rate` or `distant_horizons.include_underlands`.

### Singleplayer / Client Presets
| Preset | Best For | VRAM Ceiling | GPU Concurrency | Batch Size |
| :--- | :--- | :---: | :---: | :---: |
| **`gameplay`** *(Default)* | Everyday play, exploration, and **Iris / Solas shaders** | `3072 MB` | `1` (serialized) | `4` |
| **`pregen`** | Fast background pre-generation (**Chunky** / **Distant Horizons**) | `4608 MB` | `2` (parallel) | `16` |
| **`low-vram`** | 4–6 GB GPUs or heavy shaderpacks needing extra graphics VRAM | `1792 MB` | `1` (serialized) | `2` |
| **`cpu-only`** | Emergency fallback without a GPU *(slow diffusion; uses fast Java v2 fill)* | `0 MB` | `0` (CPU) | `4` |
| **`legacy-v1`** | Continuing older 3.5.x worlds that used vanilla terrain fill | `3072 MB` | `1` | `4` |

### Dedicated Server Presets
Dedicated servers run no client shaders or rendering, so server presets allocate more VRAM for faster multiplayer chunk streaming:

| Preset | Best For | VRAM Ceiling | GPU Concurrency | Batch Size |
| :--- | :--- | :---: | :---: | :---: |
| **`server-live`** *(Server Default)* | Live multiplayer server with a GPU | `6144 MB` | `2` (parallel) | `4` |
| **`server-pregen`** | Dedicated server running Chunky / DH pregen with no players online | `6656 MB` | `2` (parallel) | `16` |
| **`server-cpu`** *(CPU Host Default)* | Headless VPS or dedicated server without a GPU | `0 MB` | `0` (CPU) | `4` |

---

## Features in Depth

The sections below were written when each feature shipped and are kept close to the original wording. Newer features (3.9 to 3.16) are described in [CHANGELOG.md](CHANGELOG.md).

### Underlands and ore motherlodes (3.1.0)

The underground is generated by one small piece of math that runs on your GPU. It's written as a weightless FP32 ONNX graph that runs on the same CUDA / ONNX Runtime 1.18 setup as the terrain model, so nothing new is installed. On machines without CUDA, an identical Java version runs instead. Both give bit-identical worlds (`./gradlew underlandsKernelCheck -PuseCpu=true` checks this). A GPU self-test at world load switches to Java if they ever disagree.

- **Deeper worlds:** `min_y` is -64 at scale 1, -144 at scale 2, -304 at scale 4 and -464 at scale 6. On a dedicated server, pick the scale with `level-type=terrain-diffusion-mc:terrain_diffusion_scale_N`.
- **Caves (3.2.0, after JJThunder To The Max's idea, nothing copied):** caves are sized by how much rock is above them, not by height. There are none right under the surface; deeper they grow from small to medium to large, blending smoothly. Region by region they are either rounded caverns or stacked horizontal galleries like rock layers, and some regions stay solid so cave systems come in clusters. Under enough rock they open into the underlands: the giant band at the bottom of the world, with a floor that follows the land above, islands and arches, and the hollow insides of tall mountains. The underlands have lava rivers, lush, dripstone and deep dark grottos, and natural lighting. Vanilla carvers (worm caves and canyons) are off by default. Ocean floors keep a solid roof, and a solid buffer stays above bedrock.
- **Surface cave entrances (3.5.3):** about one in three 128x128 block areas of dry land has a way down from the surface: a sloped tunnel that opens on a hillside and runs into the hill, or a funnel-shaped sinkhole (short open ravines were removed in 3.16.14). Each one is aimed at the first real cave below it and ends in a small chamber if there is none in reach. None open on beaches, under rivers or under the sea. Frequency: `caves.entrances` (1 default, 0 off, up to 2.5). They are a separate Java step after Turbine, so the GPU kernel is unchanged and GPU and CPU worlds stay identical. `/td-entrances <x> <z> <radius> [render]` lists them and can render each one to `ttd-slices/`.
- **Ore motherlodes:** rare 40 to 80 block deposits that follow the terrain. Diamonds concentrate under big mountain ranges, with coal and emerald inside mountains and iron and copper higher up. Each lode is framed by calcite, tuff or smooth basalt with glow lichen. Vanilla's small ore blobs are reduced (`ores.vanilla_blobs`).
- **Abyssal Vaults:** simple deepslate halls on cavern floors (first version).
- **Debug commands (operators):** `/td-slice x|z <at> <from> <to>` renders a cross-section PNG to `ttd-slices/`. `/td-scan <x> <z> <radius>` counts caves and ores and checks roofs and floors. `/td-peak <x> <z> <radius>` finds high ground from the coarse map.

The cave layout is a clean-room design inspired by the look of JJThunder To The Max. No files or values from that pack are used.

### Regions, travel and structures (3.3.0)

- **Provinces:** the world is split into three large provinces with soft borders. **Wildwood** is wetter and
  favours dark forest, old-growth taiga and birch, swamps and pale gardens. **Heartland** is warmer and drier
  open country with plains, meadows, savanna and flower forests. **Highlands** is cooler and favours windswept
  hills, groves, taiga, cherry groves and badlands. Climate still decides what can grow where; provinces tilt it.
- **Scale-aware biomes:** biome patterns now grow with the world scale (tuned at scale 2), so a scale-6 world is
  a true zoom of a scale-2 one instead of hopping biomes three times as often. Rare biomes (cherry groves, pale
  gardens, flower patches) come in larger, fewer patches, and biome borders interleave instead of running straight.
- **Dirt paths:** walking on shovel-made dirt paths is 30% faster (also for the horse you ride).
- **Fast rails:** minecarts with a player reach 24 blocks/s on long straight, level track and slow to vanilla
  speed before curves, slopes and track ends. Both boosts are server-side and work with an unmodded client.
- **Seed fix:** a startup race could make a whole session generate seed-0 terrain, so chunks from different
  sessions of one world did not match. Fixed.
- Settings: `worldgen.provinces`, `worldgen.scale_aware_biomes`, `travel.dirt_path_speed_boost`,
  `travel.minecart_max_speed` in `config/terrain-diffusion-mc.properties`.
- Operator test tools: `/td-regions` (biome map and patch stats), `/td-blocks` (count blocks around a point),
  `/td-traveltest` (dirt path and minecart self-tests).
- Pair it with **Vast Structures 1.0.5** from td-vanilla-structures for vanilla structures tuned to this terrain.

### TwinScroll and Turbine (3.4.0)

TTD's own GPU models live under one engine, **TwinScroll**, separate from the three terrain diffusion models. TwinScroll places each of its models on the GPU (device, CUDA memory arena growth, DirectML fallback) with the `twinscroll.*` settings, on the same pinned ONNX Runtime 1.18 / cuDNN 8.9.7 stack. It has two channels:

- **Turbine** (`turbine_v1.onnx` when this was written; today a single Turbine v3 engine, see the notes above): the cave and ore motherlode graph from 3.1.0, renamed. Settings are `twinscroll.turbine.backend`, `.gpu_batch`, `.batch_window_us` and `.gpu_min_points`. The old `underlands.*` names still work in existing config files.
- **Overboost** (`overboost_v1.onnx`): the mega-structure model, see below.

### Telemetry (3.5.4)

`latest.log` now says where generation time goes. Each `finished generating region` line ends with its time split into model time (base, decoder, coarse) and CPU time, and every 60 s (or 100 tiles) during generation an `Inference summary` line gives region-cache hits, tiles rebuilt from already computed windows vs fresh inference, model time per window, model switches caused by `inference.offload_models=true`, queue and chunk-worker waits, Turbine totals, heap, and on NVIDIA cards VRAM, GPU load, temperature and power (from `nvidia-smi`). Settings: `telemetry.enabled`, `telemetry.summary_seconds`, `telemetry.summary_tiles`, `telemetry.gpu_query`.

### Overboost mega-structures and switchback trails (3.5.0)

Mountains, gorges and the underlands get big organic structures of 20 to 40+ modules, laid out by a small AI model that reads the terrain, and every surface one is linked to the valley below by a switchback trail.

- **Themes:** the terrain picks one per site. A gorge with rims on both sides gets a **Massive Valley Bridge** (spans, piers down to the valley floor, end towers, plazas). A summit gets a **High-Peak Mountain Temple** (shrine on top, terraces, halls, a grand stairway down to a gatehouse). A cliff gets a **Cliffside Winter Fortress** (curtain walls, towers, halls, courtyards and a keep on the highest ground). A quarter of sites look underground instead and build an **Underlands Ruin** on the floor of the tallest cavern below (broken, mossy, lit by shroomlights). Flat land and open water get nothing.
- **The model:** a 1.76M-parameter FP32 conditional U-Net (7 MB, `overboost_v1.onnx`) takes the 128x128 block elevation patch, the theme and a latent field seeded from the world seed and chunk, and outputs a 16x16 grid of modules (type, rotation, floor level). It runs on the GPU through TwinScroll with the CUDA arena settings and stays resident, or on ONNX Runtime's CPU provider (about 5 ms per structure). A fixed probe batch checks the session at load. Java then repairs the blueprint: exactly one gatehouse facing out, one connected compound, stairs between floors one level apart. Same seed, same structures.
- **Foundations:** modules are placed with `terrain_adaptation: none`. The `terrain-diffusion-mc:foundation` structure processor carries each module's bottom layer down to solid rock, so cliff walls and bridge piers stand on masonry instead of floating. Data packs can use it too: `{"processor_type": "terrain-diffusion-mc:foundation", "blocks": ["minecraft:stone_bricks"], "max_depth": 160}`.
- **Switchback trails (CPU, no AI):** the trailhead is the lowest gentle, dry ground 150 to 400 blocks out. A* on a 4x4-block grid with 16 directions refuses moves steeper than the grade ceiling, makes moves near it exponentially expensive and charges for every turn, so on steep ground it follows the contours and turns back in hairpins on its own. The route is smoothed with a Catmull-Rom spline, cut into the hillside with 5 blocks of headroom, filled and walled with stone bricks where it crosses a drop, and paved with `dirt_path` (so the dirt path speed boost applies), with cobblestone slabs on half steps so you never have to jump and gravel and cobblestone at the hairpins. Each chunk paves only its own piece, so the trail is seamless whichever way you come from.
- Settings (all `twinscroll.overboost.*`): `enabled`, `backend` (auto, gpu, cpu), `underlands_share`, `min_modules`, `bridge_min_depth`, `peak_min_prominence`, `cliff_min_step`, `trails`, `trail_min_radius`, `trail_max_radius`, `trail_grid`, `trail_max_grade`, `trail_slope_penalty`, `trail_turn_penalty`. Sites sit on a 40-chunk grid (`data/terrain-diffusion-mc/worldgen/structure_set/overboost.json`).
- `/locate structure terrain-diffusion-mc:overboost_mountain_temple` (or `_cliffside_fortress`, `_valley_bridge`, `_underlands_ruin`) finds them. Operator tools: `/td-overboost status | find <theme|any> <x> <z> <radius> | site <x> <z> | trail <x> <z> <name> | render <x> <z> <name> | dump <x> <z> <name>` (outputs in `ttd-dumps/`).
- Everything is server-side with vanilla blocks; an unmodded client sees it all. The training pipeline, module builder and renderers are in `tools/overboost/`.
- Status: checked on a headless scale-2 server (CPU): all four themes are found and planned (20 to 55 modules each) and trails of 420 to 760 blocks connect with real hairpins. Not yet seen in game, on a GPU, or at scales 4 and 6. Generating structures with chunks still needs that check.

### Distant Horizons (optional, 3.4.0)

With [Distant Horizons](https://modrinth.com/mod/distanthorizons) 3.3.x installed, far-away LODs are built straight from the terrain model instead of by generating real chunks: stone, a biome surface layer, sea water (ice on frozen water) and air. DH is never required: without it TTD runs exactly as before.

- `distant_horizons.enabled=true` (default). Set it to `false` and TTD registers nothing with DH and starts no LOD threads, so DH generates LODs its own (much slower) way.
- `distant_horizons.threads=2`: the most background threads building LODs at once. Each can hold one terrain tile in the inference queue, so a small number leaves the GPU to the chunks around players.
- `distant_horizons.include_underlands=false` (3.5.4): set to true to cut coarse underlands cavern air (4 blocks across, 8 down) into the LODs, so deep caverns are not drawn as solid rock past render distance. Costs one extra cave-field pass per LOD. DH keeps LODs it already built, so use a new world or clear its data to see it on covered terrain.
- Works on dedicated servers (DH sends the LODs to DH clients; vanilla clients are unaffected) and in single player. On a server, `/dh pregen start minecraft:overworld <x> <z> <radius>` builds LODs ahead of time.
- `/td-status` shows the bridge state and how many LODs were built.
- Distant terrain only: caves, structures, trees and flowers are not in the LODs.

The bridge is ported from [Terrain Diffusion Horizons](https://github.com/LMaxRouterCN/terrain-diffusion-horizons) by LMaxRouterCN (MPL-2.0). The ported files in `compat/dh/` keep the MPL-2.0 license; see [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).

### Voxy (optional, 3.5.2)

With [Voxy](https://modrinth.com/mod/voxy) 0.2.20+ installed, TTD fills Voxy's far LODs straight from the terrain model, ring by ring around each player, so distant mountains and coastlines show up without flying there or pregenerating chunks. Each LOD is the land shape and surface only: stone, a biome surface layer, sea water (ice on frozen water). Caves, trees, Overboost structures and trails are not in it, and no Turbine or Overboost work is done for it.

- **Where it works:** Voxy is a client-side mod, so this works when Voxy runs in the same game as the world: **single player** and the **host of a LAN world**. On a dedicated server nothing happens (Voxy is not on the server, and vanilla clients are unaffected), unless a server-side Voxy add-on gives Voxy a store on the server. That case should work but is untested. Players joining a dedicated server with Voxy only see chunks they have loaded, as usual.
- **Real chunks win:** a chunk Voxy already holds (one you have seen, or an LOD from an earlier session) is skipped, and chunks you load later replace the LOD.
- `voxy.enabled=true` (default). `false` registers nothing and starts no threads.
- `voxy.threads=2`: background threads building LODs. Tiles are queued behind real chunk generation.
- `voxy.radius=128`: how far out, in chunks, LODs are filled (16 to 1024). It starts just past the server view distance.
- `/td-status` and `/td-voxy status` show what was written. `/td-voxy render <x> <z> <radius>` saves a top-down picture of what Voxy holds to `ttd-dumps/`. `/td-voxy replan` re-checks every column.
- If Voxy changes its internals and the bridge fails 32 times in a row, it stops and logs why; Voxy keeps working normally.
- VRAM: Voxy's LOD meshes and TTD's CUDA models share the GPU. On an 8 GB card keep `inference.offload_models=true` (the default) and lower Voxy's render distance if the driver starts paging during fast flight.

The bridge calls Voxy's ingest API at runtime only. Voxy (All Rights Reserved) is never bundled and none of its code is copied.

### Later features (3.9 to 3.24)

Short summaries. Settings and details are in [CHANGELOG.md](CHANGELOG.md).

- **Compress Biomes / Compress World (3.9.x):** per-world Customize options, see [Per-World Settings](#per-world-settings).
- **Deep Shafts (3.10.0):** mining strata in the underlands and mineshaft towers with guards, Hoist Bells and a rail incline. Operator tool `/td-shaft`.
- **Many Biomes (3.11.0):** Biome Classifier V2 with 62 zones on vanilla base biomes, plus 3D mountain erosion in Turbine v3. `/td-zone` shows the zone at a point.
- **Deep Water (3.12.0):** continental shelves, trenches, ridges, seamounts, atolls, sea stacks, barrier islands, salt marshes, kelp forests, vent fields, icebergs and sea caves. Fortified harbors (Bastion Harbor, Sea-Gate Citadel) and fleet graveyards. `/td-ocean` for operators.
- **Fjords and Passes (3.13.0):** fjords on cold coasts, Mountain Pass Gatehouses at ridge saddles, 18 gap-filling biome zones, multi-arm saguaros.
- **Underkingdom (3.14.x):** an underground city in huge caverns with districts, docks, causeways, a palace and spires.
- **Weathered Rock (3.15.0):** stone-coloured peaks, worn gullies, subtler ledges.
- **Pick Your Style (3.16.0/3.16.1):** per-world Mountain Erosion, cave style and Mineshaft Towers switches.
- **Ancient Depths (3.16.2, corrected in 3.16.10):** the deep dark gets priority in the bottom of the underlands and at the height where Ancient Cities start, so they are more common.
- **Guest Biomes and Biome Layout (3.17.0, 3.18.0):** optional support for Terralith, Biomes O' Plenty and structure mods, see [Per-World Settings](#per-world-settings).
- **Minecraft 26.2 (3.20.0):** every release since then runs on both. Since 3.25.1 it is one jar for both; before that, each version had its own.
- **Crown and Keys (3.21.0):** a throne hall, a royal vault with keys, districts, villagers, guards and lighting in the Underkingdom.
- **Low memory warning (3.21.0):** operators and the single-player owner are told when `-Xmx` is low for the world scale. `telemetry.low_memory_warning`.
- **Hollow Peaks (3.22.0):** crystal caverns, underground waterfalls and magma caves inside mountains, small finds, mineshaft lights. `caves.mountain_rooms`, `caves.small_finds`, `/td-rooms`.
- **Compass and Chart (3.23.0):** support for compass mods, Xaero's Minimap, JourneyMap, BlueMap and more structure mods.
- **Prospector's Notes (3.24.0):** ore depth page in JEI, TTD's chests in Just Enough Resources.
- **The Great Kingdom (3.25.0):** the Underkingdom becomes a kingdom four times as wide, with a great forge and dungeon below, an outer wall, an avenue of kings, a military base, villages, an inn and a deep quarry.
- **Pillars of the Deep (3.26.0):** a wider outer wall with pillar towers and a lava moat, a river entrance from the sea, a railway, a walled depot and food compound, royal gardens, a mage tower, royal tombs, advancements and titles. `kingdoms.titles`.

---

## Commands

All operator commands work from the server console, the Escape GUI, or chat on **100% vanilla clients** (no client mod required for `/td-config`):

| Command | Permission | Description |
| :--- | :---: | :--- |
| `/td-explore` | All players | Launches the local browser map (`http://localhost:19801`) to scout continents, peaks, and climates. |
| `/td-config preset <name>` | Operator | Applies a preset (`gameplay`, `pregen`, `low-vram`, `server-live`, etc.) and reloads live. |
| `/td-config list [prefix]` | Operator | Lists active settings in chat (click any key to edit). |
| `/td-config get <key>` | Operator | Shows the current value, default value, and valid range for a key. |
| `/td-config set <key> <value>` | Operator | Updates a setting, saves `terrain-diffusion-mc.properties`, and reloads automatically. |
| `/td-config reset <key>` | Operator | Resets a setting to its default value and reloads. |
| `/td-reload` | Operator | Reloads `config/terrain-diffusion-mc.properties` and rebuilds Turbine sessions live. |
| `/td-scan` | Operator | Audits generated chunks to verify block, cave, ore, and lava distributions. |

**More operator and debug tools** (from the 3.1 to 3.16 releases, all server-side):

| Command | Description |
| :--- | :--- |
| `/td-status` | Shows the active inference backend (CUDA, DirectML, CoreML or CPU), the loaded world's settings and the Distant Horizons / Voxy bridge state. |
| `/td-slice x\|z <at> <from> <to>` | Renders a cross-section PNG to `ttd-slices/`. |
| `/td-peak <x> <z> <radius>` | Finds high ground from the coarse map. |
| `/td-regions`, `/td-blocks`, `/td-traveltest` | Biome and province map, block counts around a point, dirt path and minecart self-tests. |
| `/td-entrances <x> <z> <radius> [render]` | Lists surface cave entrances and can render each one. |
| `/td-overboost status \| find \| site \| trail \| render \| dump` | Overboost structure and trail tools (outputs in `ttd-dumps/`). |
| `/td-voxy status \| render \| replan` | Voxy bridge status and a top-down render of what Voxy holds. |
| `/td-shaft`, `/td-zone`, `/td-ocean`, `/td-explore-bonus` | Mineshaft tower tests, biome zone lookup, ocean features, and the wonder layer on the explorer. |
| `/locate structure terrain-diffusion-mc:<id>` | Finds Overboost sites (`overboost_mountain_temple`, `_cliffside_fortress`, `_valley_bridge`, `_underlands_ruin`), `pass_gatehouse` and `fleet_graveyard`. |

---

## Companion Mods & Tips

* **C2ME:** Strongly recommended. Feeds parallel chunk requests into Turbine v2's batch coalescer to unlock 200+ chunks/sec pregen.
* **Distant Horizons:** Enable `distant_horizons.include_underlands=true` in the Escape menu (or via `/td-config`) so distant LODs carve out underground cavern pockets instead of rendering solid rock walls. *(Requires a new world or deleting existing `DistantHorizons.sqlite` LOD data to update already-cached areas.)*
* **Intercooler:** Works seamlessly for shrinking TTD worlds on disk. Keep Intercooler's hot compression at level `2` during Chunky pregen, and use `coldCompressionLevel=16` with `coldStripLight=true` when compacting tall Scale 5–6 worlds.
* **Shaders (Iris / Sodium):** Use the default **`gameplay`** preset (`inference.gpu_concurrency=1`) so TTD leaves ample GPU compute and VRAM headroom for shaders.

---

## Full Configuration Reference

Settings are stored in `config/terrain-diffusion-mc.properties` and can be edited live via the Escape menu or `/td-config`.

<details>
<summary><strong>Click to expand all configuration keys</strong></summary>

### Inference & VRAM Budget
| Key | Default | Values / Range | Description |
| :--- | :---: | :---: | :--- |
| `inference.device` | `auto` | `auto`, `gpu`, `cpu` | Inference backend (`auto` uses CUDA/DirectML when available, else CPU). |
| `inference.offload_models` | `true` | `true` / `false` | Unloads inactive diffusion stages between passes to save VRAM (`false` is faster when VRAM is plentiful). |
| `inference.diffusion.vram_limit_mb` | `1536` | `0` – `16384` | Reserved VRAM budget (MB) for the terrain diffusion models. |
| `inference.turbine.vram_limit_mb` | `1024` | `0` – `16384` | Hard CUDA `gpu_mem_limit` (MB) for Turbine and Overboost sessions. |
| `inference.total_vram_ceiling_mb` | `3072` | `0` – `24576` | Combined VRAM cap (MB); automatically scales down diffusion/turbine caps if their sum exceeds this ceiling. |
| `inference.gpu_concurrency` | `1` | `0`, `1`, `2` | `1` = only one GPU model runs at a time (shader-safe); `2` = concurrent diffusion + turbine (best for pregen/servers); `0` = ungated. |
| `inference.cuda.cudnn_conv_algo_search` | `HEURISTIC` | `HEURISTIC`, `EXHAUSTIVE`, `DEFAULT` | cuDNN convolution algorithm strategy for Turbine sessions. |
| `inference.cuda.arena_extend_strategy` | `kSameAsRequested` | `kSameAsRequested`, `kNextPowerOfTwo` | ONNX Runtime CUDA allocator growth behavior. |
| `inference.cuda.enable_cuda_graph` | `false` | `true` / `false` | Experimental CUDA graph replay toggle (off by default on ORT 1.18). |

### Turbine Terrain Engine
| Key | Default | Values / Range | Description |
| :--- | :---: | :---: | :--- |
| `twinscroll.turbine.version` | `2` | `1`, `2` | `2` = fast vectorized Turbine v2 fill; `1` = legacy 3.5.x vanilla fill. |
| `twinscroll.turbine.v2_kernel` | `auto` | `auto`, `gpu`, `onnx-cpu`, `java` | Execution kernel for Turbine v2 block/section generation. |
| `twinscroll.turbine.v2_batch` | `4` | `1` – `32` | Chunks per GPU batch (`4` for low-latency gameplay, `8`–`16` for headless pregen). |
| `twinscroll.turbine.v2_window_us` | `1000` | `100` – `20000` | Microseconds to wait for C2ME worker threads to fill a batch before dispatching. |

### Structures & Distant Horizons
| Key | Default | Values / Range | Description |
| :--- | :---: | :---: | :--- |
| `underlands.abyssal_vault_rate` | `1.0` | `0.0` – `20.0` | Spawn attempt multiplier for Abyssal Vaults (`1.0` ≈ 1 try per 56 Underlands chunks; `0` disables). |
| `distant_horizons.include_underlands` | `false` | `true` / `false` | Carves coarse `4×8` cavern air pockets into Distant Horizons LOD rock. |

### Telemetry & Diagnostics
| Key | Default | Values / Range | Description |
| :--- | :---: | :---: | :--- |
| `telemetry.enabled` | `true` | `true` / `false` | Logs periodic inference and worldgen performance summaries to `latest.log`. |
| `telemetry.summary_seconds` | `60` | `5` – `600` | Interval (seconds) between `Worldgen summary` log lines during active generation. |
| `telemetry.summary_tiles` | `100` | `10` – `5000` | Tile interval for inference telemetry summaries. |
| `telemetry.gpu_query` | `true` | `true` / `false` | Queries NVIDIA VRAM, load, temperature, and power via `nvidia-smi` (no extra native libraries loaded). |
| `telemetry.slow_chunk_ms` | `3000` | `100` – `30000` | Logs a diagnostic warning identifying work vs. wait bottlenecks if a chunk step exceeds this threshold. |
| `telemetry.gc_pause_warn_ms` | `500` | `50` – `10000` | Logs heap before/after whenever a JVM garbage collection pause exceeds this duration. |
| `telemetry.log_structures` | `true` | `true` / `false` | Logs coordinates to `latest.log` whenever an Abyssal Vault is built. |

</details>

<details>
<summary><strong>Extra keys and the default config file (added from the main README)</strong></summary>

Other settings you may see (caves, bridges, spawn search, explorer, and the 3.9 to 3.16 world options):

Or edit `config/terrain-diffusion-mc.properties` (created automatically on first launch):

```
# Terrain Diffusion MC configuration

# Inference device: "cpu", "gpu", or "auto" (try GPU first then fall back to CPU).
# "gpu" uses DirectML on the -windows build, or CUDA on the -cuda build.
# GPU builds default to "gpu" so startup fails loudly if no GPU is detected.
# CPU build defaults to "auto": uses CoreML on macOS, otherwise CPU.
inference.device=gpu

# Offload inactive models from VRAM between pipeline stages.
# Keeps peak VRAM to ~1.5-2 GB. Set to false if you have ~2.5+ GB free for slightly
# faster generation.
inference.offload_models=true

# Validate SHA-256 for pre-existing files in .minecraft/terrain-diffusion-models.
# Set to false if you want to provide custom models/config files without hash checks.
validate_model=true

# Port for the local terrain explorer web UI (/td-explore).
explorer.port=19801

# Spawn search: coarse-pixel region sizes for finding a land spawn near (0, 0).
# Starts at initial_size x initial_size and expands by 8 each step up to max_size x max_size.
# Each coarse pixel covers a large area (hundreds of blocks), so 16–128 is typically sufficient.
spawn_search.initial_size=16
spawn_search.max_size=128

# CPU threads for the biome classifier. 0 = all logical CPUs except one.
worldgen.worker_threads=0

# Caves. The underlands cave field, cut into the terrain by the
# terrain-diffusion-mc:cave_density density function. Off = no noise caves at all.
caves.noise_caves=true
# Surface entrances (sloped tunnels and sinkholes) down into the first cave tier.
# 1 = default, 0 = off, up to 2.5. Only affects chunks generated after the change.
caves.entrances=1.0
# Vanilla carvers (worm caves, canyons, other mods' carvers). Off by default; the three
# settings below (ported from Terrain Diffusion Plus by Derek Vawdrey, MIT) only matter when on.
caves.vanilla_carvers=false
# Move carver altitudes (vanilla caves and canyons, and other mods' carvers) up into the
# taller world so caves fill the mountains instead of a band near bedrock. No effect at scale 1.
caves.lift_carvers=true
# Raise a lifted carver's spawn chance by the factor its range grew, so caves stay as common.
caves.density_compensation=true
# Run every carver band whose authored top is above sea level to the top of the world.
caves.reach_summits=true

# Distant Horizons bridge (only does anything when Distant Horizons is installed).
distant_horizons.enabled=true
distant_horizons.threads=2
# Voxy bridge (single player / LAN host, only does anything when Voxy is installed).
voxy.enabled=true
voxy.threads=2
voxy.radius=128

# TwinScroll (TTD's own GPU models) and its Turbine channel (caves and ores).
twinscroll.device_id=0
twinscroll.arena_extend_strategy=kSameAsRequested
twinscroll.turbine.backend=auto
```

More keys added in later releases (see [CHANGELOG.md](CHANGELOG.md) for each): `worldgen.provinces`, `worldgen.scale_aware_biomes`, `worldgen.compress_world`, `worldgen.world_compression`, `worldgen.compress_biomes`, `worldgen.biome_scrunch`, `travel.dirt_path_speed_boost`, `travel.minecart_max_speed`, `ores.vanilla_blobs`, `erosion.enabled`, `erosion.overhang_strength`, `erosion.couloirs`, `caves.mining_strata`, `shafts.towers`, `strata.mid_shelf`, `oceans.fjords`, `passes.enabled`, `passes.min_distance`, `twinscroll.overboost.*`. Dedicated servers choose the world scale with `level-type=terrain-diffusion-mc:terrain_diffusion_scale_N`.

</details>

---

## Troubleshooting

* **Chunk generation is extremely slow:** Check `latest.log` to confirm TTD is using your GPU (`inference.device=gpu` or `auto` with CUDA/DirectML active). CPU-only inference is an emergency fallback and cannot generate terrain quickly.
* **`IllegalStateException: Failed to load terrain-diffusion models` / Out of Memory:** Increase Minecraft's RAM allocation above 4 GB (`-Xmx6G` to `-Xmx10G`), while keeping several gigabytes of physical system RAM unallocated for ONNX Runtime's native buffers (~2.5 GB).
* **`A dynamic link library (DLL) initialization routine failed`:** Update your launcher's Java runtime to **Java 25**.
* **`LoadLibrary failed with error 126` (CUDA build):** CUDA or cuDNN libraries are missing from your system `PATH`. Follow [`CUDA_INSTALL.md`](CUDA_INSTALL.md) or use the `-windows` DirectML build.
* **`LoadLibrary failed with error 126` mentions `zlibwapi.dll`:** copy `dll_x64\zlibwapi.dll` from [zlib123dllx64.zip](http://www.winimage.com/zLibDll/zlib123dllx64.zip) into the CUDA `bin` folder (see the tested GTX 1070 setup above).
* **Mac:** the CPU build uses CoreML on Apple Silicon automatically, no extra setup.
* **Distant Horizons shows solid rock underground after enabling `include_underlands`:** Delete the world's `DistantHorizons.sqlite` cache (or test on a new world) so DH rebuilds LODs with cavern pockets carved out.

---

## Credits

The terrain comes from **Terrain Diffusion** by **xandergos** (MIT), a SIGGRAPH 2026 research project. This fork also builds on `terrain-diffusion-plus` by **derekvawdrey** (MIT: caves and the biome catalog) and `terrain-diffusion-horizons` by **LMaxRouterCN** (MPL-2.0: the Distant Horizons bridge, files in `compat/dh/` keep that license). The cave layout is a clean-room design inspired by the look of JJThunder To The Max; no files or values from that pack are used. See [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md) and [AI_DISCLAIMER.md](AI_DISCLAIMER.md).

---

## Building from Source

An internet connection is required during the build to fetch the pinned model manifest metadata from Hugging Face.

The `-windows` build requires `libs/onnxruntime-dml.jar`, which is provided as part of the repo. See [Building onnxruntime with DirectML](#building-onnxruntime-with-directml) to build from source. 

Build for Windows (DirectML):
```
./gradlew build -PuseDml=true
```

Build for CUDA:
```
./gradlew build -PuseCuda=true
```

Build for CPU (also handles macOS/CoreML automatically):
```
./gradlew build -PuseCpu=true
```

Build all:
```
./gradlew buildAll
```

### Building onnxruntime with DirectML

**Requirements**

- [Windows 10 SDK (10.0.17134.0)](https://developer.microsoft.com/en-us/windows/downloads/sdk-archive/index-legacy) — for Windows 10 version 1803 or newer
- Visual Studio 2017 toolchain — install *Desktop development with C++* from the VS Installer
- Visual Studio 2022 toolchain — same as above
- Python 3.10+: [https://python.org/](https://python.org/)
- CMake 3.28 or higher

Keep both VS toolchains up to date. Full details at the [ONNX Runtime build docs](https://onnxruntime.ai/docs/build/inferencing.html) and the [DirectML EP requirements](https://onnxruntime.ai/docs/execution-providers/DirectML-ExecutionProvider.html#build).

**Steps**

Run all commands from the **Developer Command Prompt for VS 2022**.

```
git clone --recursive https://github.com/Microsoft/onnxruntime.git
cd onnxruntime
.\build.bat --config RelWithDebInfo --build_shared_lib --parallel --compile_no_warning_as_error --skip_submodule_sync --use_dml --build_java --build
```

The built jar appears in `java/build/`. Rename it to `onnxruntime-dml.jar` and place it in `libs/` in this repository.

### Note For Mod Developers

While modifying the AI terrain itself is quite complex, the integration with Minecraft biomes is extremely simple. The model outputs elevation + 4 climate variables, and this is converted to Minecraft biomes with hand-written rules. This is the most immediate way to improve the quality of the terrain and is relatively easy, but takes time to get realistic. The entire biome classifier is [only 250 lines](https://github.com/xandergos/terrain-diffusion-mc/blob/master/src/main/java/com/github/xandergos/terraindiffusionmc/pipeline/BiomeClassifier.java).

The terrain diversity far outpaces the biome diversity and there's a real opportunity to close that gap. I'm hoping someone goes crazy with it.

---

## License

* Licensed under the **MIT License** — see [`LICENSE.txt`](LICENSE.txt) for details.

## AI disclaimer
The changes in this fork were made by AI. I used an AI coding assistant (Claude Code) to write the code, models, structures and documentation for Turbocharged Terrain Diffusion 3.x. I guided it, set the goals and decide what goes in. I'm not a professional modder, and most of the code here was written by the AI, not by me.

I don't make any money from this. There are no ads, paid tiers, donations or monetized downloads. It's free, and I'm sharing it because I wanted really good mods to play with and figured others might too.

A few honest notes:

 - Expect bugs. This is a beta, and much of it has only been tested on a cloud server, not in real play. Back up your worlds and report problems.
 - Credit where it's due. The terrain itself comes from `Terrain Diffusion` by **xandergos** (MIT), a real research project accepted to SIGGRAPH 2026. This fork also builds on `terrain-diffusion-plus` by **derekvawdrey** (MIT) and `terrain-diffusion-horizons` by **LMaxRouterCN** (MPL-2.0). See **THIRD_PARTY_NOTICES.md**.
 - No copied assets. Other mods were used only as inspiration. Structures, models and code in this fork are original or come from openly licensed sources that are credited.
 - Not official. This fork isn't affiliated with or endorsed by the original authors or by Mojang/Microsoft.
 - If you're the author of something referenced here and want changes, contact me and I'll sort it out.

## Development Plans

I am planning on developing this mod more. However, I will primarily be focusing on maintaining and improving GPU builds. I will at some point in the future split the mod into 2 versions. One for newer graphics cards to utilize newer developments, one for older graphics cards (like the GTX 10__ series) because I have an older graphics card. I will try and help people who are on Apple but I do not have an Apple computer and I don't like Apple's closed garden marketing scheme, so support will be limited.
