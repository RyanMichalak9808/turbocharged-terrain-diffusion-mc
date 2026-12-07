"""Isometric render of an Underkingdom .vox dump (see KVox.java), coloured from the client jar's block textures.

    python kr.py <dump.vox> <textures/block dir> <out.png> [--scale N] [--rot 0..3] [--crop x0 z0 x1 z1] [--ymin Y] [--ymax Y] [--title T]

crop is in blocks relative to the dump's own origin x0/z0 shifted so the plaza centre is 0,0 only if --centre is given.
"""
import os
import struct
import sys

import numpy as np
from PIL import Image, ImageDraw

sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "overboost"))
from vault_render import tex_colour, SKIP  # noqa: E402

LIGHT = {"shroomlight": 1.55, "lantern": 1.6, "magma_block": 1.5, "campfire": 1.6, "soul_campfire": 1.4, "ochre_froglight": 1.5,
         "verdant_froglight": 1.5, "pearlescent_froglight": 1.5, "sea_lantern": 1.5, "glowstone": 1.5, "soul_lantern": 1.4,
         "copper_bulb": 1.3, "waxed_copper_bulb": 1.3, "lava": 1.6, "torch": 1.5, "glow_lichen": 1.2, "crying_obsidian": 1.25,
         "copper_lantern": 1.6, "gilded_blackstone": 1.15, "jack_o_lantern": 1.5}
FIXED = {"water": (46, 100, 200), "lava": (235, 115, 25), "magma_block": (200, 80, 20), "shroomlight": (240, 150, 70),
         "lantern": (240, 170, 70), "campfire": (230, 120, 40), "tinted_glass": (60, 50, 70), "glass_pane": (170, 200, 215),
         "iron_bars": (95, 98, 105), "iron_chain": (70, 75, 90), "chain": (70, 75, 90), "moss_block": (70, 110, 40),
         "air": (0, 0, 0)}


def read_vox(path):
    data = open(path, "rb").read()
    off = 0

    def i32():
        nonlocal off
        v = struct.unpack_from(">i", data, off)[0]
        off += 4
        return v

    assert i32() == 0x54544456
    w, h, d, x0, y0, z0, n = (i32() for _ in range(7))
    names = []
    for _ in range(n):
        ln = struct.unpack_from(">H", data, off)[0]
        off += 2
        names.append(data[off:off + ln].decode())
        off += ln
        i32()
    ids = np.frombuffer(data, dtype=">i2", count=w * h * d, offset=off).reshape(h, d, w)
    return names, ids.astype(np.int32), (x0, y0, z0)


def colours(names, tex):
    rgb = np.zeros((len(names), 3), np.float32)
    lum = np.ones(len(names), np.float32)
    air = np.zeros(len(names), bool)
    for i, n in enumerate(names):
        n = n.replace("waxed_", "")
        base = n.split(":")[-1]
        if base in SKIP:
            air[i] = True
            continue
        c = FIXED.get(base) or tex_colour(tex, n) or (128, 128, 128)
        rgb[i] = c
        lum[i] = LIGHT.get(base, 1.0)
    return rgb, lum, air


def plan(vox, tex, out, px=6, ymax=None):
    """Top-down plan: the highest block, darker the lower it is; ymax cuts everything above (e.g. the causeways)."""
    names, ids, (x0, y0, z0) = read_vox(vox)
    rgb, lum, air = colours(names, tex)
    solid = ~air[ids]
    if ymax is not None:
        solid[(np.arange(solid.shape[0]) + y0) > ymax] = False
    Y, Z, X = solid.shape
    top = np.where(solid.any(0), Y - 1 - np.argmax(solid[::-1], axis=0), -1)
    img = np.zeros((Z, X, 3), np.float32)
    zz, xx = np.mgrid[0:Z, 0:X]
    sel = top >= 0
    c = rgb[ids[np.clip(top, 0, Y - 1), zz, xx]]
    g = lum[ids[np.clip(top, 0, Y - 1), zz, xx]]
    shade = np.clip(0.55 + top / max(1, Y) * 0.7, 0, 1.2)[..., None]
    img = np.where(sel[..., None], np.minimum(255, c * shade * np.where(g[..., None] > 1.01, 1.3, 1)), 12)
    im = Image.fromarray(img.astype(np.uint8)).resize((X * px, Z * px), Image.NEAREST)
    im.save(out)
    print("wrote", out, im.size)


def render(vox, tex, out, scale=6, rot=0, crop=None, ymin=None, ymax=None, title=None):
    names, ids, (x0, y0, z0) = read_vox(vox)
    rgb, lum, air = colours(names, tex)
    solid = ~air[ids]
    col = rgb[ids]
    lm = lum[ids]
    if ymax is not None:
        solid[(np.arange(solid.shape[0]) + y0) > ymax] = False
    if ymin is not None:
        solid[(np.arange(solid.shape[0]) + y0) < ymin] = False
    if crop:
        X0, Z0, X1, Z1 = crop
        mask = np.zeros(solid.shape[1:], bool)
        mask[max(0, Z0 - z0):max(0, Z1 - z0), max(0, X0 - x0):max(0, X1 - x0)] = True
        solid &= mask[None]
        ys = np.nonzero(solid.any((1, 2)))[0]
        zs = np.nonzero(solid.any((0, 2)))[0]
        xs = np.nonzero(solid.any((0, 1)))[0]
        sl = (slice(ys.min(), ys.max() + 1), slice(zs.min(), zs.max() + 1), slice(xs.min(), xs.max() + 1))
        solid, col, lm = solid[sl], col[sl], lm[sl]
    for _ in range(rot):
        solid = np.rot90(solid, 1, axes=(1, 2))
        col = np.rot90(col, 1, axes=(1, 2))
        lm = np.rot90(lm, 1, axes=(1, 2))
    Y, Z, X = solid.shape
    a = scale
    W = int((X + Z) * a) + 4 * a
    H = int((X + Z) * a * 0.5 + Y * a) + 4 * a
    img = Image.new("RGB", (W, H), (14, 15, 20))
    d = ImageDraw.Draw(img)
    ox, oy = Z * a, Y * a + 2 * a

    def P(x, y, z):
        return (ox + (x - z) * a, oy + (x + z) * a * 0.5 - y * a)

    pad = np.zeros((Y + 1, Z + 1, X + 1), bool)
    pad[:Y, :Z, :X] = solid
    top = solid & ~pad[1:, :Z, :X]
    south = solid & ~pad[:Y, 1:, :X]
    east = solid & ~pad[:Y, :Z, 1:]
    vis = top | south | east
    ys, zs, xs = np.nonzero(vis)
    order = np.lexsort((ys, xs + zs))
    rng = np.random.default_rng(7)
    noise = rng.uniform(0.9, 1.1, len(order))
    for n, k in enumerate(order):
        y, z, x = int(ys[k]), int(zs[k]), int(xs[k])
        c = col[y, z, x] * noise[n]
        glow = lm[y, z, x]
        # depth haze: darker the lower it is, so the ground reads as ground
        shade = 0.62 + 0.38 * min(1.0, y / max(1, Y * 0.85))
        base = c * shade
        if glow > 1.01:
            base = np.minimum(255, c * glow + 25)
        if top[y, z, x]:
            d.polygon([P(x, y + 1, z), P(x + 1, y + 1, z), P(x + 1, y + 1, z + 1), P(x, y + 1, z + 1)], fill=tuple(int(v) for v in np.minimum(255, base * 1.12)))
        if south[y, z, x]:
            d.polygon([P(x, y, z + 1), P(x + 1, y, z + 1), P(x + 1, y + 1, z + 1), P(x, y + 1, z + 1)], fill=tuple(int(v) for v in np.minimum(255, base * 0.78)))
        if east[y, z, x]:
            d.polygon([P(x + 1, y, z), P(x + 1, y, z + 1), P(x + 1, y + 1, z + 1), P(x + 1, y + 1, z)], fill=tuple(int(v) for v in np.minimum(255, base * 0.58)))
    if title:
        d.text((10, 8), title, fill=(235, 235, 235))
    img.save(out)
    print("wrote", out, img.size)


if __name__ == "__main__":
    args = sys.argv[1:]
    opts = {}
    pos = []
    i = 0
    while i < len(args):
        if args[i].startswith("--"):
            k = args[i][2:]
            if k == "crop":
                opts["crop"] = tuple(int(v) for v in args[i + 1:i + 5])
                i += 5
            elif k == "title":
                opts["title"] = args[i + 1]
                i += 2
            else:
                opts[k] = int(args[i + 1])
                i += 2
        else:
            pos.append(args[i])
            i += 1
    if "plan" in opts:
        plan(pos[0], pos[1], pos[2], px=opts["plan"], ymax=opts.get("ymax"))
    else:
        render(pos[0], pos[1], pos[2], **opts)
