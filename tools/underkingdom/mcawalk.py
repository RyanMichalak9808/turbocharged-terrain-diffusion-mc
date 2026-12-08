"""Flood fill of walkable standing spots over real world chunks (mirrors KWalk): python mcawalk.py <region dir> <cx> <cz> <radius> <y0> <y1> <startx> <starty> <startz>"""
import sys, collections
import numpy as np
sys.argv_save = sys.argv
import os
src = open(os.path.join(os.path.dirname(os.path.abspath(__file__)), "mca2vox.py")).read().rsplit("main()", 1)[0]
exec(src)
PASS = {"air", "cave_air", "water", "lantern", "lightning_rod", "wheat", "carrots", "potatoes", "beetroots", "glow_lichen", "spore_blossom", "hanging_roots",
        "cave_vines", "cave_vines_plant", "short_grass", "tall_grass", "vine", "fern", "iron_chain", "chain", "moss_carpet", "sculk_vein", "small_dripleaf",
        "cobweb_x", "azalea_x", "torch", "wall_torch", "rail", "powered_rail", "seagrass", "tall_seagrass", "kelp", "kelp_plant", "dead_bush", "pointed_dripstone_x"}
BAD = ("fence", "_wall", "iron_bars", "glass_pane", "trapdoor", "lava", "magma_block", "campfire", "cactus", "cobweb", "pointed_dripstone", "sweet_berry", "fire", "scaffolding_x")


def load(dirp, cx0, cz0, rad, y0, y1):
    x0, z0, x1, z1 = cx0 - rad, cz0 - rad, cx0 + rad, cz0 + rad
    W, D, H = x1 - x0 + 1, z1 - z0 + 1, y1 - y0 + 1
    names = ["air"]; idx = {"air": 0}
    ids = np.zeros((H, D, W), np.int16)
    for cx in range(x0 >> 4, (x1 >> 4) + 1):
        for cz in range(z0 >> 4, (z1 >> 4) + 1):
            c = chunk(dirp, cx, cz)
            if not c: continue
            for s in c.get("sections", []):
                sy = s["Y"]; bs = s.get("block_states")
                if not bs: continue
                pal = [(p if isinstance(p, str) else (p.get("") or p.get("id"))).split(":")[-1] for p in bs["palette"]]
                n = len(pal)
                if n == 1: arr = np.zeros(4096, np.int64)
                else:
                    bits = max(4, (n - 1).bit_length()); per = 64 // bits
                    data = bs["data"].astype(np.uint64); arr = np.zeros(4096, np.int64)
                    for i in range(4096): arr[i] = (int(data[i // per]) >> ((i % per) * bits)) & ((1 << bits) - 1)
                mp = np.zeros(n, np.int16)
                for k, nm in enumerate(pal):
                    if nm not in idx: idx[nm] = len(names); names.append(nm)
                    mp[k] = idx[nm]
                blk = mp[arr].reshape(16, 16, 16)
                for yy in range(16):
                    Y = sy * 16 + yy
                    if Y < y0 or Y > y1: continue
                    xs0 = max(x0, cx * 16); xs1 = min(x1, cx * 16 + 15); zs0 = max(z0, cz * 16); zs1 = min(z1, cz * 16 + 15)
                    if xs0 > xs1 or zs0 > zs1: continue
                    ids[Y - y0, zs0 - z0:zs1 - z0 + 1, xs0 - x0:xs1 - x0 + 1] = blk[yy, zs0 - cz * 16:zs1 - cz * 16 + 1, xs0 - cx * 16:xs1 - cx * 16 + 1]
    return names, ids, (x0, y0, z0)


def main2():
    a = sys.argv_save
    d, cx, cz, rad, y0, y1, sx, sy, sz = a[1], *map(int, a[2:10])
    names, ids, (x0, Y0, z0) = load(d, cx, cz, rad, y0, y1)
    # per-name class: 0 passable, 1 solid-standable full, 2 half, 3 solid non-standable
    cls = []
    for n in names:
        if n in PASS or n.endswith("carpet") or n.endswith("_door") or n.endswith("_pressure_plate"): cls.append(0)
        elif any(b in n for b in BAD): cls.append(3)
        elif n.endswith("_slab") or n.endswith("_stairs"): cls.append(2)
        else: cls.append(1)
    cls = np.array(cls, np.int8)[ids]
    H, D, W = cls.shape
    def passable(x, y, z):
        i, j, k = y - Y0, z - z0, x - x0
        return 0 <= i < H and 0 <= j < D and 0 <= k < W and cls[i, j, k] == 0
    def top(x, y, z):
        i, j, k = y - Y0, z - z0, x - x0
        if not (0 <= i < H and 0 <= j < D and 0 <= k < W): return None
        c = cls[i, j, k]
        return None if c in (0, 3) else (2 * y + 1 if c == 2 else 2 * y + 2)
    seen = {(sx, sz, 2 * sy)}; q = collections.deque(seen)
    while q:
        x, z, hs = q.popleft(); feet = (hs + 1) // 2
        for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            nx, nz = x + dx, z + dz
            for y in range(feet + 1, feet - 5, -1):
                tp = top(nx, y - 1, nz)
                if tp is None: continue
                if tp - hs > 2 or hs - tp > 8: continue
                fy = (tp + 1) // 2
                if not (passable(nx, fy, nz) and passable(nx, fy + 1, nz)): continue
                if tp - hs > 0 and not passable(x, feet + 2, z): continue
                s = (nx, nz, tp)
                if s not in seen: seen.add(s); q.append(s)
                break
    print("reachable spots", len(seen))
    by = collections.Counter((hs // 2 - sy) // 8 for _, _, hs in seen)
    print("by height band (8 blocks above start)", sorted(by.items()))
    # doors
    names_i = {n: i for i, n in enumerate(names)}
    doors = [(x0 + k, Y0 + i, z0 + j) for i, j, k in zip(*np.nonzero(np.isin(ids, [names_i[n] for n in names if n == "spruce_door"])))] if "spruce_door" in names_i else []
    ok = sum(1 for x, y, z in doors if any((x, z, h) in seen for h in (2 * y - 1, 2 * y, 2 * y + 1)))
    print("spruce_door blocks reached", ok, "of", len(doors), "(counts both halves)")
    far = max(seen, key=lambda s: (s[0] - sx) ** 2 + (s[1] - sz) ** 2)
    print("farthest reached", far)
    return seen


if __name__ == "__main__" and len(sys.argv_save) > 5:
    main2()
