"""Measures how common each ore is at each height, for the ore depth page in JEI.

Generate a test world per world scale with the default settings and no other worldgen mods, stop the
server, then run:

    pip install numpy nbtlib
    python3 tools/ore-profile.py <region folder> [<region folder> ...]

One region folder per world scale. This rewrites src/client/resources/assets/terrain-diffusion-mc/ore_profile.json,
which holds, for each world floor and ore, the ores per 1,000 blocks of rock in steps of 8 blocks,
without motherlodes.
"""
import collections
import glob
import io
import json
import os
import struct
import sys
import zlib

import nbtlib
import numpy as np

ORES = ["coal", "iron", "copper", "gold", "lapis", "redstone", "diamond", "emerald"]
ROCK = {"stone", "deepslate", "tuff", "granite", "diorite", "andesite", "calcite", "dripstone_block"}
STEP = 8
# A step with less rock than this in the whole sample says nothing reliable, so it takes no part.
MIN_ROCK = 20_000
# More of one ore than this in a 16x16x8 piece is a motherlode. Those are rare and huge, so a single one
# would outweigh every ordinary vein in the sample; the piece is left out for that ore.
MOTHERLODE = 40
OUT = os.path.join(os.path.dirname(__file__), "..", "src/client/resources/assets/terrain-diffusion-mc/ore_profile.json")


def kind(name):
    """Index into ORES, len(ORES) for plain rock, -1 for anything else."""
    name = name.split("[")[0].replace("minecraft:", "")
    if name in ROCK:
        return len(ORES)
    if name.startswith("raw_") and name.endswith("_block"):
        ore = name[4:-6]
    elif name.endswith("_ore"):
        ore = name[:-4].replace("deepslate_", "")
    else:
        return -1
    return ORES.index(ore) if ore in ORES else -1


def chunks(folder):
    for path in sorted(glob.glob(os.path.join(folder, "r.*.mca"))):
        with open(path, "rb") as f:
            head = f.read(4096)
            for i in range(len(head) // 4):
                sector = struct.unpack_from(">I", head, i * 4)[0] >> 8
                if not sector:
                    continue
                f.seek(sector * 4096)
                length, compression = struct.unpack(">IB", f.read(5))
                if compression != 2:
                    continue
                raw = zlib.decompress(f.read(length - 1))
                if b"minecraft:full" in raw:
                    yield nbtlib.File.parse(io.BytesIO(raw))


def measure(folder):
    # Per height: how many of each ore, and how much rock (ores included) that was counted in.
    found = collections.defaultdict(lambda: np.zeros((2, len(ORES)), dtype=np.int64))
    rock = collections.Counter()
    seen, floor = 0, None
    for chunk in chunks(folder):
        seen += 1
        floor = int(chunk["yPos"]) * 16
        for section in chunk["sections"]:
            states = section.get("block_states")
            if not states:
                continue
            kinds = np.array([kind(str(e) if isinstance(e, nbtlib.String)
                                   else str(e.get("Name", e.get("", e.get("name", ""))))) for e in states["palette"]])
            if kinds.max() < 0:
                continue
            if "data" in states:
                data = np.array(states["data"], dtype=np.int64).astype(np.uint64)
                bits = max(4, (len(kinds) - 1).bit_length())
                shifts = (np.arange(64 // bits) * bits).astype(np.uint64)
                index = ((data[:, None] >> shifts) & np.uint64((1 << bits) - 1)).reshape(-1)[:4096].astype(int)
                blocks = kinds[index]
            else:
                blocks = np.repeat(kinds[:1], 4096)
            y = int(section["Y"]) * 16
            for part, layer in enumerate(blocks.reshape(16 // STEP, -1)):
                count = np.bincount(layer[layer >= 0], minlength=len(ORES) + 1)
                ordinary = count[:-1] <= MOTHERLODE
                found[y + part * STEP] += np.array([count[:-1], np.full(len(ORES), count.sum())]) * ordinary
                rock[y + part * STEP] += int(count.sum())
    levels = {y for y, amount in rock.items() if amount >= MIN_ROCK}
    result = {ore: [] for ore in ORES}
    for y in range(floor, max(levels) + STEP, STEP):
        # Averaged with the steps above and below, so the last bit of chance doesn't show as jagged edges.
        ores, blocks = sum(found[n] for n in (y - STEP, y, y + STEP))
        for i, ore in enumerate(ORES):
            result[ore].append(round(1000 * int(ores[i]) / int(blocks[i]), 3) if y in levels and blocks[i] else 0)
    print(f"{folder}: {seen} chunks, floor {floor}, rock up to {max(levels) + STEP}")
    return floor, {ore: v for ore, v in result.items() if any(v)}


if __name__ == "__main__":
    if len(sys.argv) < 2:
        sys.exit(__doc__)
    worlds = dict(measure(folder) for folder in sys.argv[1:])
    os.makedirs(os.path.dirname(OUT), exist_ok=True)
    with open(OUT, "w") as f:
        json.dump({"step": STEP, "worlds": {str(k): worlds[k] for k in sorted(worlds, reverse=True)}}, f, separators=(",", ":"))
        f.write("\n")
