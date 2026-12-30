# Worlds must survive updates

Updating the mod must never break land that already exists: chunks on disk stay as they are, new chunks beside them line
up, and nothing half built is left torn. Every change has to keep to this.

## What the game does by itself

`continuity/WorldHistory` runs when an overworld loads and compares the mods, the terrain settings and a hash of the
terrain code with what the world remembers (`data/terrain-diffusion-mc/world_history.dat`). When something changed it
notes which chunks exist. From then on:

| Changed | What happens |
|---|---|
| Terrain code, terrain settings, biome mods | `Seam` compares the edge of the old land with today's terrain. Where they differ, new land starts at the old height and fades to its own over 112 blocks; the old biomes run on a little way. Where they agree nothing is touched. |
| Any mod | A structure that nobody had started, from any mod, is not placed where it would reach into old land. |
| Kingdoms | One that lies across the edge is finished from the plan saved in the old land (`OldKingdoms`). One the old land does not know is not begun where the edge would cut it. |

You do not have to raise a number for this: the hash comes from `gradle/world-safety.gradle`. If terrain code moves to a
new file or folder, add it to `terrainFiles` there.

## What the build checks

`gradle/world-safety.lock` holds what released worlds depend on. `worldSafetyCheck` runs with every build and stops it when
something there changed:

- **blueprint** – a structure is saved as the numbers of its plan and built by the current code. If the code changes, one
  that is half generated would be finished with other walls. Run `python3 tools/freeze-structure.py <name>`: it keeps the
  released code in `src/frozen/java` for the pieces old worlds have, and gives new ones a new piece id. Then
  `./gradlew worldSafetyAccept`. If the lock already holds an unreleased version, accepting is enough.
- **height** – the floor and height of a dimension are part of every saved chunk. Do not change them; add a new dimension
  type and world preset.
- **name** – ids of structures, pieces, biomes, loot tables and saved data. Keep them registered even when unused.
- **grid** – where kingdoms are looked for. Leave it, or keep the old grid for kingdoms already begun.

Not checked, so think of it: settings keep their keys and meaning (or are migrated); saved data gets new fields with
defaults, never changed ones; Overboost buildings are saved as templates, so a changed template needs a new file name.

## Limits

The fitting covers the surface; inside old land, everything that asks for heights gets the ground that is really there. Caves are cut by the code of the day, so if cave code changes, a tunnel can end at the edge
of old land.

## How to test

Generate a small world with the released jar, copy it, load the copy with the new jar and generate next to the old land.
The log says for each stretch of edge how many spots match, and whether anything was fitted.
