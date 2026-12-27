# Minecraft 26.2 build

`./gradlew build -Pmc=26.2` (plus `-PuseCpu=true` or `-PuseCuda=true`) builds the same mod for Minecraft 26.2. Without `-Pmc` you get 26.3. The jar lands in `build/mc26.2/libs/` and runs on 26.2 only.

Releases are one jar for both versions. `tools/package-release.py` builds each variant for 26.3 and for 26.2 and merges the two with `tools/merge_versions.py`: files that are identical are stored once, and the ones that differ go into two small nested mods, `terrain-diffusion-mc-mc26_3` and `terrain-diffusion-mc-mc26_2`. Fabric Loader only loads the one for the running game. `tools/check-merged-jar.py` boots a real server on both versions with the result.

How it works (`gradle/mc-26.2.gradle`):

- `src/` is the source for both versions. A file in `mc26.2/java/` replaces the file with the same path in `src/main/java/`. Files listed in `mc26.2/removed.txt` are left out.
- The world generation JSON (noise settings, density functions, loot tables) is written once, in 26.3 format, and converted while building. Never edit a 26.2 copy.
- `mc26.2/ported-from.sha256` records which 26.3 version of each replaced file the 26.2 copy was made from. If one changes in `src/`, the 26.2 build stops and names it: bring the same change into the 26.2 copy, then run `./gradlew mc262Accept -Pmc=26.2`.

Small API differences belong in `compat/mc/McCompat.java`, which exists once per version, so that the rest of the code stays shared.
