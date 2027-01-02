# Terrain Diffusion Fabric Mod [[Modrinth]](https://modrinth.com/mod/terrain-diffusion)

#### UPDATE: The research behind this mod has been accepted to SIGGRAPH 2026, the world's premier graphics conference! That means the research was officially peer reviewed and recognized as a significant contribution to the field. Enjoy the mod!

This is a Minecraft Fabric mod integrating [Terrain Diffusion](https://github.com/xandergos/terrain-diffusion).

## Downloads for this fork (GTX 1070 / GTX 10-series compatible)

The current version on `master` is **3.27.0 for Minecraft 26.3 and 26.2** (Fabric Loader 0.20.1+, Fabric API, **Java 25**). **The same jar works on both Minecraft versions.** The CUDA build still uses ONNX Runtime 1.18.0 (CUDA 12 + cuDNN 8), so it works on older NVIDIA cards such as the GTX 1070.

| Build | Jar | Setup |
|-------|-----|-------|
| **CUDA** (NVIDIA) | `terrain-diffusion-mc-3.27.0-cuda+26.2-26.3.jar` | CUDA 12.x + **cuDNN 8.9.7**, see [CUDA_INSTALL.md](CUDA_INSTALL.md) |
| **Windows** (DirectML, any modern GPU) | [`terrain-diffusion-mc-3.27.0-windows+26.2-26.3.jar`](https://github.com/RyanMichalak9808/terrain-diffusion-mc/raw/master/releases/3.27.0/26.2-26.3/terrain-diffusion-mc-3.27.0-windows%2B26.2-26.3.jar) | None |
| **CPU** (any machine, slower) | `terrain-diffusion-mc-3.27.0-cpu+26.2-26.3.jar` | None |

On Windows, download [`get-3.27.0-cuda-jar.bat`](https://github.com/RyanMichalak9808/terrain-diffusion-mc/raw/master/releases/3.27.0/26.2-26.3/cuda/get-3.27.0-cuda-jar.bat) (or [`get-3.27.0-cpu-jar.bat`](https://github.com/RyanMichalak9808/terrain-diffusion-mc/raw/master/releases/3.27.0/26.2-26.3/cpu/get-3.27.0-cpu-jar.bat)) and double-click it. It downloads the jar's parts from [`releases/3.27.0/26.2-26.3/`](releases/3.27.0/26.2-26.3/), joins them and checks the result. You can also build a jar yourself with `./gradlew build` (Java 25); that one is for Minecraft 26.3 only, or for 26.2 only with `-Pmc=26.2`. Put the jar in your Minecraft `mods/` folder.

Every earlier build is kept in [`releases/archived releases/`](releases/archived%20releases/); see [`releases/README.md`](releases/README.md).

The older 1.21.11 jars (mod 2.2.0) can still be downloaded from [`releases/archived releases/before-3.12/`](releases/archived%20releases/before-3.12/) and on the [v2.2.1 release page](https://github.com/RyanMichalak9808/terrain-diffusion-mc/releases/tag/v2.2.1); their source is on the `cudnn-8.9-backup` branch.

## Version history

The short version. Every release with its fixes and settings is in [CHANGELOG.md](CHANGELOG.md), and the downloads are in [`releases/README.md`](releases/README.md).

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
* **3.5.x:** Overboost mega-structures and switchback trails (3.5.0), scale 6 fix (3.5.1), Voxy support (3.5.2), surface cave entrances (3.5.3), playtest fixes and telemetry (3.5.4).
* **3.0.0 to 3.4.0:** development versions, first released together as 3.5.0: the Minecraft 26.3 port (3.0.0), underlands and ore motherlodes (3.1.0), new cave styles (3.2.0), regions and travel (3.3.0), Distant Horizons support (3.4.0).

Everything after 3.17.0 was renumbered on 2026-12-27 so that no number is skipped. If you have an older download, see [About the version numbers](CHANGELOG.md#about-the-version-numbers).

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

Three builds are available on the [Releases](https://github.com/xandergos/terrain-diffusion-mc/releases) page:

**The CPU build is slow unless you are on MacOS.**

| Build                     | Supports                    | Setup required                          |
|---------------------------| --------------------------- | --------------------------------------- |
| **Windows** (recommended) | Windows with any modern GPU | None                                    |
| **CUDA**                  | NVIDIA GPUs                 | [CUDA + cuDNN install](CUDA_INSTALL.md) |
| **CPU**                   | Everything else             | None                                    |

> **Mac users:** the CPU build automatically uses CoreML for hardware acceleration on Apple Silicon. No extra setup is needed.

Use the `-cuda` build only if you are on Linux, or have an NVIDIA GPU and prefer CUDA (may improve performance).

## Underlands and ore motherlodes (3.1.0)

The underground is generated by one small piece of math that runs on your GPU. It's written as a weightless FP32 ONNX graph that runs on the same CUDA / ONNX Runtime 1.18 setup as the terrain model, so nothing new is installed. On machines without CUDA, an identical Java version runs instead. Both give bit-identical worlds (`./gradlew underlandsKernelCheck -PuseCpu=true` checks this). A GPU self-test at world load switches to Java if they ever disagree.

- **Deeper worlds:** `min_y` is -64 at scale 1, -144 at scale 2, -304 at scale 4 and -464 at scale 6. On a dedicated server, pick the scale with `level-type=terrain-diffusion-mc:terrain_diffusion_scale_N`.
- **Caves (3.2.0, after JJThunder To The Max's idea, nothing copied):** caves are sized by how much rock is above them, not by height. There are none right under the surface; deeper they grow from small to medium to large, blending smoothly. Region by region they are either rounded caverns or stacked horizontal galleries like rock layers, and some regions stay solid so cave systems come in clusters. Under enough rock they open into the underlands: the giant band at the bottom of the world, with a floor that follows the land above, islands and arches, and the hollow insides of tall mountains. The underlands have lava rivers, lush, dripstone and deep dark grottos, and natural lighting. Vanilla carvers (worm caves and canyons) are off by default. Ocean floors keep a solid roof, and a solid buffer stays above bedrock.
- **Surface cave entrances (3.5.3):** about one in three 128x128 block areas of dry land has a way down from the surface: a sloped tunnel that opens on a hillside and runs into the hill, or a funnel-shaped sinkhole (short open ravines were removed in 3.16.14). Each one is aimed at the first real cave below it and ends in a small chamber if there is none in reach. None open on beaches, under rivers or under the sea. Frequency: `caves.entrances` (1 default, 0 off, up to 2.5). They are a separate Java step after Turbine, so the GPU kernel is unchanged and GPU and CPU worlds stay identical. `/td-entrances <x> <z> <radius> [render]` lists them and can render each one to `ttd-slices/`.
- **Ore motherlodes:** rare 40 to 80 block deposits that follow the terrain. Diamonds concentrate under big mountain ranges, with coal and emerald inside mountains and iron and copper higher up. Each lode is framed by calcite, tuff or smooth basalt with glow lichen. Vanilla's small ore blobs are reduced (`ores.vanilla_blobs`).
- **Mountain rooms (3.22.0):** big rooms under the mountains in three kinds: crystal caverns, lakes under underground waterfalls, and magma caves with basalt columns. Tunnels join them to daylight or to natural caves where those are in reach. Small finds (old mining camps, fossils, lost explorers) lie around the mountain caves. `/td-rooms <x> <z> <radius>` lists the rooms near a spot.
- **Abyssal Vaults:** simple deepslate halls on cavern floors (first version).
- **Debug commands (operators):** `/td-slice x|z <at> <from> <to>` renders a cross-section PNG to `ttd-slices/`. `/td-scan <x> <z> <radius>` counts caves and ores and checks roofs and floors. `/td-peak <x> <z> <radius>` finds high ground from the coarse map.

The cave layout is a clean-room design inspired by the look of JJThunder To The Max. No files or values from that pack are used.

## Regions, travel and structures (3.3.0)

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

## TwinScroll and Turbine (3.4.0)

TTD's own GPU models live under one engine, **TwinScroll**, separate from the three terrain diffusion models. TwinScroll places each of its models on the GPU (device, CUDA memory arena growth, DirectML fallback) with the `twinscroll.*` settings, on the same pinned ONNX Runtime 1.18 / cuDNN 8.9.7 stack. It has two channels:

- **Turbine** (`turbine_v1.onnx`): the cave and ore motherlode graph from 3.1.0, renamed. Settings are `twinscroll.turbine.backend`, `.gpu_batch`, `.batch_window_us` and `.gpu_min_points`. The old `underlands.*` names still work in existing config files.
- **Overboost** (`overboost_v1.onnx`): the mega-structure model, see below.

## Telemetry (3.5.4)

`latest.log` now says where generation time goes. Each newly generated region gets one `generated region` line with its position, how many windows were computed, and its time split into model time (base, decoder, coarse) and CPU time. Regions rebuilt from terrain that was already computed are only counted in the summary, unless one took over a second. A region that is still not finished after 60 s gets a warning. Every 60 s (or 100 tiles) during generation an `Inference summary` line gives region-cache hits, tiles rebuilt from already computed windows vs fresh inference, model time per window, model switches caused by `inference.offload_models=true`, queue and chunk-worker waits, Turbine totals, heap, and on NVIDIA cards VRAM, GPU load, temperature and power (from `nvidia-smi`). Settings: `telemetry.enabled`, `telemetry.summary_seconds`, `telemetry.summary_tiles`, `telemetry.gpu_query`.

**Low memory warning (3.21.0):** taller worlds (higher scales) need more memory. If the memory limit (`-Xmx`) is low for the world's scale, operators and the single-player owner are told in chat when they join, and the log says so when the world opens. The recommended limits are 6 GB for scales 1 and 2 and 7 GB for scales 3 to 6 in single player, and 3 GB (scales 1 and 2), 4 GB (scales 3 to 5) or 5 GB (scale 6) on a dedicated server; extra mods need more on top. They come from measured memory per chunk plus an estimate of how many chunks a fast pre-generation run holds at once. Turn the chat message off with `telemetry.low_memory_warning=false`.

## Overboost mega-structures and switchback trails (3.5.0)

Mountains, gorges and the underlands get big organic structures of 20 to 40+ modules, laid out by a small AI model that reads the terrain, and every surface one is linked to the valley below by a switchback trail.

- **Themes:** the terrain picks one per site. A gorge with rims on both sides gets a **Massive Valley Bridge** (spans, piers down to the valley floor, end towers, plazas). A summit gets a **High-Peak Mountain Temple** (shrine on top, terraces, halls, a grand stairway down to a gatehouse). A cliff gets a **Cliffside Winter Fortress** (curtain walls, towers, halls, courtyards and a keep on the highest ground). A quarter of sites look underground instead and build an **Underlands Ruin** on the floor of the tallest cavern below (broken, mossy, lit by shroomlights). Flat land and open water get nothing.
- **The model:** a 1.76M-parameter FP32 conditional U-Net (7 MB, `overboost_v1.onnx`) takes the 128x128 block elevation patch, the theme and a latent field seeded from the world seed and chunk, and outputs a 16x16 grid of modules (type, rotation, floor level). It runs on the GPU through TwinScroll with the CUDA arena settings and stays resident, or on ONNX Runtime's CPU provider (about 5 ms per structure). A fixed probe batch checks the session at load. Java then repairs the blueprint: exactly one gatehouse facing out, one connected compound, stairs between floors one level apart. Same seed, same structures.
- **Foundations:** modules are placed with `terrain_adaptation: none`. The `terrain-diffusion-mc:foundation` structure processor carries each module's bottom layer down to solid rock, so cliff walls and bridge piers stand on masonry instead of floating. Data packs can use it too: `{"processor_type": "terrain-diffusion-mc:foundation", "blocks": ["minecraft:stone_bricks"], "max_depth": 160}`.
- **Switchback trails (CPU, no AI):** the trailhead is the lowest gentle, dry ground 150 to 400 blocks out. A* on a 4x4-block grid with 16 directions refuses moves steeper than the grade ceiling, makes moves near it exponentially expensive and charges for every turn, so on steep ground it follows the contours and turns back in hairpins on its own. The route is smoothed with a Catmull-Rom spline, cut into the hillside with 5 blocks of headroom, filled and walled with stone bricks where it crosses a drop, and paved with `dirt_path` (so the dirt path speed boost applies), with cobblestone slabs on half steps so you never have to jump and gravel and cobblestone at the hairpins. Each chunk paves only its own piece, so the trail is seamless whichever way you come from.
- Settings (all `twinscroll.overboost.*`): `enabled`, `backend` (auto, gpu, cpu), `underlands_share`, `min_modules`, `bridge_min_depth`, `peak_min_prominence`, `cliff_min_step`, `trails`, `trail_min_radius`, `trail_max_radius`, `trail_grid`, `trail_max_grade`, `trail_slope_penalty`, `trail_turn_penalty`. Sites sit on a 40-chunk grid (`data/terrain-diffusion-mc/worldgen/structure_set/overboost.json`).
- `/locate structure terrain-diffusion-mc:overboost_mountain_temple` (or `_cliffside_fortress`, `_valley_bridge`, `_underlands_ruin`) finds them. Operator tools: `/td-overboost status | find <theme|any> <x> <z> <radius> | site <x> <z> | trail <x> <z> <name> | render <x> <z> <name> | dump <x> <z> <name>` (outputs in `ttd-dumps/`).
- Everything is server-side with vanilla blocks; an unmodded client sees it all. The training pipeline, module builder and renderers are in `tools/overboost/`.
- Status: checked on a headless scale-2 server (CPU): all four themes are found and planned (20 to 55 modules each) and trails of 420 to 760 blocks connect with real hairpins. Not yet seen in game, on a GPU, or at scales 4 and 6. Generating structures with chunks still needs that check.

## Distant Horizons (optional, 3.4.0)

With [Distant Horizons](https://modrinth.com/mod/distanthorizons) 3.3.x installed, far-away LODs are built straight from the terrain model instead of by generating real chunks: stone, a biome surface layer, sea water (ice on frozen water) and air. DH is never required: without it TTD runs exactly as before.

- `distant_horizons.enabled=true` (default). Set it to `false` and TTD registers nothing with DH and starts no LOD threads, so DH generates LODs its own (much slower) way.
- `distant_horizons.threads=2`: the most background threads building LODs at once. Each can hold one terrain tile in the inference queue, so a small number leaves the GPU to the chunks around players.
- `distant_horizons.include_underlands=false` (3.5.4): set to true to cut coarse underlands cavern air (4 blocks across, 8 down) into the LODs, so deep caverns are not drawn as solid rock past render distance. Costs one extra cave-field pass per LOD. DH keeps LODs it already built, so use a new world or clear its data to see it on covered terrain.
- Works on dedicated servers (DH sends the LODs to DH clients; vanilla clients are unaffected) and in single player. On a server, `/dh pregen start minecraft:overworld <x> <z> <radius>` builds LODs ahead of time.
- `/td-status` shows the bridge state and how many LODs were built.
- Distant terrain only: caves, structures, trees and flowers are not in the LODs.

The bridge is ported from [Terrain Diffusion Horizons](https://github.com/LMaxRouterCN/terrain-diffusion-horizons) by LMaxRouterCN (MPL-2.0). The ported files in `compat/dh/` keep the MPL-2.0 license; see [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).

## Voxy (optional, 3.5.2)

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

## Biome and structure mods (optional)
TTD works alongside these Fabric mods for 26.3. None is required, and without them nothing changes.

**Choose how biome mods are used (3.18.0).** With Terralith and/or Biomes O' Plenty installed, **Create World > Customize > Biome Layout** decides it per world:

- **TTD + mods blended** (default): TTD's Biome Classifier V2 places the biomes, and the mods' biomes grow as patches inside the zones that suit them.
- **Biome mods replace**: the mods place the biomes. TTD's zones are not used; Terralith's biome table and Biomes O' Plenty's regions pick every biome from TTD's temperature, rainfall, height, slope and distance to the coast. Terrain, caves, rivers and structures are still TTD's.

On a dedicated server, set `biomes.mod_layout=true` before the world is created to get "Biome mods replace". The choice is saved with the world. Without a biome mod, "Biome mods replace" uses vanilla's own Overworld biome table.

| Mod | What happens with TTD | Players need it? |
|---|---|---|
| [Terralith](https://modrinth.com/mod/terralith) (mod jar + [Lithostitched](https://modrinth.com/mod/lithostitched)) | Blended: 29 of its biomes grow as patches inside matching zones. Replace: its whole Overworld biome table is used. Terralith's own surface blocks in both | No |
| [Biomes O' Plenty](https://modrinth.com/mod/biomes-o-plenty) (+ TerraBlender, GlitchCore) | Blended: 59 of its biomes grow as patches inside matching zones. Replace: its own biome regions are used | **Yes, every player** (it adds blocks) |
| [Repurposed Structures](https://modrinth.com/mod/repurposed-structures-fabric) (+ MidnightLib) | Its structures generate on TTD terrain as usual | No |
| [Dungeons and Taverns](https://modrinth.com/mod/dungeons-and-taverns) | Its structures generate on TTD terrain as usual | No |
| [Incendium](https://modrinth.com/mod/incendium) | Replaces the Nether (TTD does not touch the Nether) | No |
| [Nullscape](https://modrinth.com/mod/nullscape) | Replaces the End (TTD does not touch the End) | No |
| [Towns and Towers](https://modrinth.com/mod/towns-and-towers) (+ Cristel Lib) | Its villages, outposts and towers generate on TTD terrain, except where the ground is too steep | No |
| [ChoiceTheorem's Overhauled Village](https://modrinth.com/mod/ct-overhaul-village) (+ Lithostitched) | Its villages and outposts generate on TTD terrain, except where the ground is too steep | No |
| [Structory](https://modrinth.com/mod/structory) and [Structory: Towers](https://modrinth.com/mod/structory-towers) | Their ruins, boats and towers generate on TTD terrain, except where the ground is too steep | No |

- Only the biomes are borrowed: terrain and caves stay TTD's. In blended worlds the zone palettes stay too, and about half of each matching zone takes a modded biome (`biomes.modded_share=0.5`); `biomes.modded=false` turns it off. To change which biome goes where, copy `modded_zone_biomes.json` from the jar's `ttd/` folder to `config/terrain-diffusion-mc/` and edit it.
- Use the Terralith **mod**, not the datapack zip. Without Lithostitched, Terralith overrides the whole Overworld and TTD terrain is replaced.

**Steep ground.** Structure mods expect vanilla's gentle land, so on a mountainside a village would end up on stilts. Surface structures from other mods are skipped where the ground within 32 blocks of their start varies by more than `structures.modded_max_slope=40` blocks (`0` = no limit). `structures.modded_share=1.0` keeps that share of them (0.5 = half as many). Vanilla and TTD structures are not affected.

## Compass, map and recipe-viewer mods (optional)

| Mod | What TTD adds | Where it is installed |
|---|---|---|
| [Nature's Compass](https://modrinth.com/mod/natures-compass), [Explorer's Compass](https://modrinth.com/mod/explorers-compass) | Searches run in the background on TTD's fast coarse map and are confirmed on the real terrain, so the server doesn't freeze while a compass searches | Server and players, as those mods require |
| [Xaero's Minimap](https://modrinth.com/mod/xaeros-minimap) (+ World Map), [JourneyMap](https://modrinth.com/mod/journeymap) | **Send waypoint** in the terrain explorer (`/td-explore`): pick a spot, choose a player, and they get a chat message they can click to add it to their map. The maps themselves need nothing from TTD | Players only |
| [BlueMap](https://modrinth.com/plugin/bluemap) | The web map shows markers for TTD's own structures (harbors, passes, fortresses, temples, fleet graveyards, the Underkingdom) once their chunks have generated. `bluemap.markers=false` turns them off | Server |
| [Just Enough Items (JEI)](https://modrinth.com/mod/jei) | An **Ore depth** page for every ore: a chart of how common it is at each height in your world, measured in generated TTD worlds at the same world scale with default settings (motherlodes not counted). Press R on an ore block to open it | Player (with TTD installed too) |
| [Just Enough Resources (JER)](https://modrinth.com/mod/just-enough-resources-jer) | The chests of the Underkingdom and of the mountain camps on JER's dungeon loot page (four Underkingdom chests also hold the loot of one random vanilla chest, which JER lists separately). JER's own ore charts stop at vanilla's heights, so use TTD's Ore depth page for ores | Player (with TTD installed too), needs JEI |

All of it is optional and off when the mod isn't there. Players with no map mod get the coordinates in chat instead. TTD contains no code or files from these mods.

## Supported Minecraft versions

The `master` branch of this fork targets **Minecraft 26.3** (Fabric loader 0.20.1+, Fabric API 0.167.0+26.3) and, since 3.20.0, **Minecraft 26.2** (one jar for both since 3.25.1), and needs **Java 25**.
The CUDA build still uses ONNX Runtime 1.18.0 with **cuDNN 8.9.7**, unchanged from the 1.21.11 builds.
The old 1.21.11 code is kept on the `cudnn-8.9-backup` branch, and the 1.21.11 jars above are still built from it.

Changes in this fork's 26.3 version (3.0.0):

- Caves: vanilla-style cheese, spaghetti and noodle caves, plus carvers that are lifted to fit the taller terrain, and caves that can reach mountain summits (adapted from [Terrain Diffusion Plus](https://github.com/derekvawdrey/terrain-diffusion-plus)).
- Biomes: the Terrain Diffusion Plus biome catalog (`biome_catalog.json`), so structures such as villages, mansions and monuments find their biomes.
- Fast `/locate`: far searches use a cheap coarse-map estimate instead of generating full tiles.
- Height: world scale 6 now goes up to Y 2031 (the 26.3 maximum) instead of being cut off at 1024.
- `/td-status` shows which inference backend (CUDA, DirectML, CoreML or CPU) is active.
- The `/td-explore` web page only accepts requests from your own computer.

See [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md) for credits.

## Requirements

- Minecraft with [Fabric](https://fabricmc.net/) and the [Fabric API Mod](https://modrinth.com/mod/fabric-api) installed
- Windows with a GPU OR Linux with an NVIDIA GPU is strongly recommended. CPU inference works but is very slow.
- VRAM (GPU RAM) needed: 1.5GB
- RAM needed: 2.5GB (May need to increase Minecraft's RAM allocation)

## Usage

**If using CUDA build:** First see [CUDA_INSTALL.md](CUDA_INSTALL.md).

1. Download the mod jar from [Releases](https://github.com/xandergos/terrain-diffusion-mc/releases) for your Minecraft version and place it in your Minecraft `mods/` folder. Make sure the Minecraft version matches.
2. Launch Minecraft, at least once online to download the models (~2.5GB).
3. Create a world, and select the **Terrain Diffusion** world type. Click **Customize** to set the `World Scale` (see [Per-world settings](#per-world-settings) below).
4. The mod will search for a land spawn point near the world origin automatically. If the area around (0, 0) is entirely ocean, it may take a moment to find land. Use `/td-explore` (see below) to scout the world further.

## Exploring the World

The mod includes a built-in terrain explorer web UI. Run the `/td-explore` command in-game; it will print a clickable link (e.g. `http://localhost:19801`) that opens an interactive map in your browser. Click the map on the left to open a "detailed view". Click the detailed view to get coordinates in the bottom left. You can also filter for certain climates.

Use the explorer to scout continents, mountains, islands, and other interesting terrain before venturing out in Minecraft.

## Configuration

**In game (3.7.0):** press Escape and click **TTD Settings**. Every setting below is there, grouped by category, with a tooltip for each and quick presets (Pre-generate, Gameplay, Showcase in single player; Server: Live, Server: Pregen, Server: No GPU on a dedicated server). It works in single player, and on a TTD server for operators who have TTD installed. Players with a vanilla client, and the server console, use `/td-config` instead: a clickable chat menu, plus `/td-config set <key> <value>`, `/td-config reset <key>|all` and `/td-config preset <name>|auto`. A fresh install starts on the preset that fits the machine (Server: Live or Server: No GPU on a dedicated server, Gameplay in single player).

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
# Big rooms inside mountains: crystal caverns, waterfall lakes, magma caves. 0 = off, 1 = default.
caves.mountain_rooms=1.0
# Small finds in mountain caves (mining camps, fossils, lost explorers). 0 = off, 1 = default.
caves.small_finds=1.0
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

### Per-world settings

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

## Common Issues

**A dynamic link library (DLL) initialization routine failed**

This can happen for some older Java versions. Minecraft 26.x requires Java 25 or higher. The [latest Microsoft OpenJDK 25](https://learn.microsoft.com/en-us/java/openjdk/download) version is known to work.

**LoadLibrary failed with error 126** *(CUDA build only)*

This is typically due to an improper CUDA or cuDNN installation. See [CUDA_INSTALL.md](CUDA_INSTALL.md) for troubleshooting steps.

**java.lang.IllegalStateException: Failed to load terrain-diffusion models**

This typically indicates an "out of memory" error (the logs should show this as well).
Terrain Diffusion's models take up about 2.5GB of RAM, so make sure to allocate enough RAM to account for this.

**If your issue is still not resolved, please [raise it here](https://github.com/xandergos/terrain-diffusion-mc/issues/new).**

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

## Note For Mod Developers

While modifying the AI terrain itself is quite complex, the integration with Minecraft biomes is extremely simple. The model outputs elevation + 4 climate variables, and this is converted to Minecraft biomes with hand-written rules. This is the most immediate way to improve the quality of the terrain and is relatively easy, but takes time to get realistic. The entire biome classifier is [only 250 lines](https://github.com/xandergos/terrain-diffusion-mc/blob/master/src/main/java/com/github/xandergos/terraindiffusionmc/pipeline/BiomeClassifier.java).

The terrain diversity far outpaces the biome diversity and there's a real opportunity to close that gap. I'm hoping someone goes crazy with it.
