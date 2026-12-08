"""Convert a block box from a Minecraft region folder into the .vox dump kr.py reads (natural rock dropped).

    python mca2vox.py <region dir> <x0> <z0> <x1> <z1> <y0> <y1> <out.vox>
"""
import gzip, struct, sys, zlib, os
import numpy as np

NATURAL = {"stone", "deepslate", "tuff", "granite", "diorite", "andesite", "dirt", "gravel", "calcite", "cobbled_deepslate_x", "bedrock",
           "coal_ore", "iron_ore", "copper_ore", "gold_ore", "redstone_ore", "lapis_ore", "diamond_ore", "emerald_ore",
           "deepslate_coal_ore", "deepslate_iron_ore", "deepslate_copper_ore", "deepslate_gold_ore", "deepslate_redstone_ore",
           "deepslate_lapis_ore", "deepslate_diamond_ore", "deepslate_emerald_ore", "dripstone_block", "pointed_dripstone",
           "smooth_basalt", "basalt", "amethyst_block", "budding_amethyst", "moss_block", "moss_carpet", "glow_lichen", "cave_air",
           "void_air", "grass_block", "sand", "sandstone", "clay", "mud", "rooted_dirt", "coarse_dirt", "podzol", "mycelium", "snow_block",
           "powder_snow", "cave_vines", "cave_vines_plant", "short_grass", "tall_grass", "vine", "big_dripleaf", "big_dripleaf_stem", "small_dripleaf", "hanging_roots", "fern", "large_fern", "seagrass", "tall_seagrass", "kelp", "kelp_plant", "dead_bush", "brown_mushroom", "red_mushroom", "spore_blossom_x", "ice", "packed_ice", "red_sand", "terracotta", "water_natural"}


def nbt(buf):
    pos = 0

    def rd(t):
        nonlocal pos
        if t == 1: v = struct.unpack_from(">b", buf, pos)[0]; pos += 1; return v
        if t == 2: v = struct.unpack_from(">h", buf, pos)[0]; pos += 2; return v
        if t == 3: v = struct.unpack_from(">i", buf, pos)[0]; pos += 4; return v
        if t == 4: v = struct.unpack_from(">q", buf, pos)[0]; pos += 8; return v
        if t == 5: v = struct.unpack_from(">f", buf, pos)[0]; pos += 4; return v
        if t == 6: v = struct.unpack_from(">d", buf, pos)[0]; pos += 8; return v
        if t == 7:
            n = struct.unpack_from(">i", buf, pos)[0]; pos += 4; v = buf[pos:pos + n]; pos += n; return v
        if t == 8:
            n = struct.unpack_from(">H", buf, pos)[0]; pos += 2; v = buf[pos:pos + n].decode(); pos += n; return v
        if t == 9:
            it = buf[pos]; pos += 1; n = struct.unpack_from(">i", buf, pos)[0]; pos += 4
            return [rd(it) for _ in range(n)]
        if t == 10:
            d = {}
            while True:
                tt = buf[pos]; pos += 1
                if tt == 0: return d
                n = struct.unpack_from(">H", buf, pos)[0]; pos += 2; k = buf[pos:pos + n].decode(); pos += n
                d[k] = rd(tt)
        if t == 11:
            n = struct.unpack_from(">i", buf, pos)[0]; pos += 4; v = list(struct.unpack_from(">%di" % n, buf, pos)); pos += 4 * n; return v
        if t == 12:
            n = struct.unpack_from(">i", buf, pos)[0]; pos += 4; v = np.frombuffer(buf, ">i8", n, pos).astype(np.int64); pos += 8 * n; return v
    assert buf[0] == 10
    pos = 3
    return rd(10)


def chunk(dirp, cx, cz):
    rx, rz = cx >> 5, cz >> 5
    p = os.path.join(dirp, f"r.{rx}.{rz}.mca")
    if not os.path.exists(p): return None
    with open(p, "rb") as f:
        f.seek(4 * ((cx & 31) + (cz & 31) * 32)); e = f.read(4)
        off = int.from_bytes(e[:3], "big"); 
        if off == 0: return None
        f.seek(off * 4096); ln = struct.unpack(">i", f.read(4))[0]; comp = f.read(1)[0]; data = f.read(ln - 1)
    data = zlib.decompress(data) if comp == 2 else gzip.decompress(data) if comp == 1 else data
    return nbt(data)


def main():
    d, x0, z0, x1, z1, y0, y1, out = sys.argv[1], *map(int, sys.argv[2:8]), sys.argv[8]
    names = ["air"]; idx = {"air": 0}
    W, D, H = x1 - x0 + 1, z1 - z0 + 1, y1 - y0 + 1
    ids = np.zeros((H, D, W), np.int16)
    got = 0
    for cx in range(x0 >> 4, (x1 >> 4) + 1):
        for cz in range(z0 >> 4, (z1 >> 4) + 1):
            c = chunk(d, cx, cz)
            if not c: continue
            got += 1
            for s in c.get("sections", []):
                sy = s["Y"]
                bs = s.get("block_states")
                if not bs: continue
                pal = [(p if isinstance(p, str) else (p.get("") or p.get("id") or p.get("Name") or p.get("name"))).split(":")[-1] for p in bs["palette"]]
                n = len(pal)
                if n == 1: arr = np.zeros(4096, np.int64)
                else:
                    bits = max(4, (n - 1).bit_length()); per = 64 // bits
                    data = bs["data"].astype(np.uint64)
                    arr = np.zeros(4096, np.int64)
                    for i in range(4096):
                        arr[i] = (int(data[i // per]) >> ((i % per) * bits)) & ((1 << bits) - 1)
                mp = np.zeros(n, np.int16)
                for k, nm in enumerate(pal):
                    if nm in NATURAL or nm == "air": mp[k] = 0
                    else:
                        if nm not in idx: idx[nm] = len(names); names.append(nm)
                        mp[k] = idx[nm]
                blk = mp[arr].reshape(16, 16, 16)  # y, z, x
                for yy in range(16):
                    Y = sy * 16 + yy
                    if Y < y0 or Y > y1: continue
                    for zz in range(16):
                        Z = cz * 16 + zz
                        if Z < z0 or Z > z1: continue
                        for xx in range(16):
                            X = cx * 16 + xx
                            if X < x0 or X > x1: continue
                            ids[Y - y0, Z - z0, X - x0] = blk[yy, zz, xx]
    print("chunks read", got, "palette", len(names))
    with open(out, "wb") as f:
        f.write(struct.pack(">iiiiiii", 0x54544456, W, H, D, x0, y0, z0)[0:0])
        f.write(struct.pack(">i", 0x54544456)); f.write(struct.pack(">iiiiii", W, H, D, x0, y0, z0)); f.write(struct.pack(">i", len(names)))
        for n in names:
            b = n.encode(); f.write(struct.pack(">H", len(b))); f.write(b); f.write(struct.pack(">i", -1 if n == "air" else 0x808080))
        f.write(ids.astype(">i2").tobytes())

main()
