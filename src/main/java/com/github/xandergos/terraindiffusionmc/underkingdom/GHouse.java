package com.github.xandergos.terraindiffusionmc.underkingdom;

/** Simple buildings with a pitched roof for the villages, the slums, the inn and the military base: a shell in one of several styles, plus small furnishings. */
final class GHouse {
    /** Materials of a building: corner posts and beams (a log), infill, roof (planks, bricks or tiles with stairs), floors, foundation. */
    record Style(String post, String wall, String roof, String floor, String base) {
    }

    static final Style TIMBER = new Style("stripped_dark_oak_log", "calcite", "dark_oak_planks", "spruce_planks", "cobbled_deepslate");
    static final Style BRICK = new Style("stripped_spruce_log", "mud_bricks", "deepslate_tiles", "spruce_planks", "cobbled_deepslate");
    static final Style STONE = new Style("polished_basalt", "@tuff", "waxed_oxidized_cut_copper", "dark_oak_planks", "deepslate_bricks");
    static final Style ARMY = new Style("dark_oak_log", "@wall", "deepslate_tiles", "dark_oak_planks", "@rough");
    static final Style SHACK = new Style("spruce_log", "@shanty", "spruce_planks", "@plank", "@rubble");
    static final Style[] VILLAGE = {TIMBER, BRICK, STONE};

    private GHouse() {
    }

    /**
     * Walls, floors, windows and a roof with its ridge along v. The inside reaches from -w+1 to w-1 and -d+1 to d-1; storeys are
     * {@code fh} high and their floors lie at multiples of it. The door is in the middle of the front (v = d).
     */
    static void shell(GCanvas c, int w, int d, int floors, int fh, Style s, boolean door) {
        int eaves = floors * fh;
        for (int u = -w; u <= w; u++) for (int v = -d; v <= d; v++) {
            c.leg(u, 0, v, s.base);
            boolean side = Math.abs(u) == w, end = Math.abs(v) == d;
            c.b(u, 0, v, side || end ? s.base : s.floor);
            int rise = w + 1 - Math.abs(u);
            for (int y = 1; y < eaves + (end ? rise : 0); y++) {
                if (!side && !end) {
                    c.b(u, y, v, y % fh == 0 && y < eaves ? s.floor : "minecraft:air");
                    continue;
                }
                boolean corner = side && end, beam = y % fh == 0 && y <= eaves;
                boolean post = corner || end && (Math.abs(u) == w / 2 && w > 4) || side && Math.floorMod(v + d, 6) == 0;
                int k = side ? Math.floorMod(v + d, 6) : Math.abs(u) * 2 - w, h = y % fh;
                boolean window = !corner && !post && (h == 2 || h == 3 && fh > 4) && y < eaves && (side ? k == 3 || k == 4 : w <= 4 ? Math.abs(u) == 2 : Math.abs(Math.abs(u) - w / 2) == 2);
                if (y > eaves && end) window = Math.abs(u) <= 0 && y == eaves + 2 && w > 3;
                c.b(u, y, v, beam ? s.post + "[axis=" + c.axis(side && !corner ? 'v' : 'u') + "]" : post ? s.post + "[axis=y]" : window ? "glass_pane" : y == 1 ? s.base : s.wall);
            }
            if (!side && !end) for (int y = eaves; y < eaves + rise; y++) c.e(u, y, v);
        }
        // roof
        for (int u = -w - 1; u <= w + 1; u++) for (int v = -d - 1; v <= d + 1; v++) {
            int y = eaves + w + 1 - Math.abs(u);
            if (u == 0) c.b(u, y, v, P.slab(s.roof, false));
            else c.stair(u, y - 1, v, s.roof, u < 0 ? 1 : 3, false);
            if (u != 0 && Math.abs(u) <= w && Math.abs(v) <= d) c.b(u, y - 2, v, Math.abs(v) == d ? s.wall : P.slab(s.floor.charAt(0) == '@' ? "spruce_planks" : s.floor, true));
            if (u == 0) c.b(u, y - 1, v, s.post + "[axis=" + c.axis('v') + "]");
        }
        if (door) {
            c.b(0, 1, d, "minecraft:air");
            c.door(0, 1, d, s == SHACK ? "spruce" : "dark_oak", 2);
            c.b(0, 3, d, s.post + "[axis=" + c.axis('u') + "]");
            for (int y = 1; y <= 2; y++) for (int k = 1; k <= 2; k++) c.e(0, y, d + k);
            c.leg(0, 0, d + 1, s.base);
            c.b(0, 0, d + 1, "polished_tuff");
            c.b(1, 3, d + 1, "lantern[hanging=false]");
            c.b(1, 2, d + 1, "dark_oak_fence");
            c.b(1, 1, d + 1, "dark_oak_fence");
            c.leg(1, 0, d + 1, s.base);
            c.b(1, 0, d + 1, "polished_tuff");
        }
    }

    /** A straight stair along the left wall from storey to storey. */
    static void stair(GCanvas c, int w, int d, int from, int fh, String wood) {
        for (int k = 1; k <= fh; k++) {
            int v = -d + 1 + k, y = from + k;
            c.stair(-w + 1, y, v, wood, 0, false);
            for (int h = from + 1; h < y; h++) c.b(-w + 1, h, v, wood);
            for (int h = 1; h <= 3; h++) c.e(-w + 1, y + h, v);
        }
        for (int v = -d + 2; v < -d + 1 + fh; v++) c.b(-w + 2, from + fh + 1, v, "dark_oak_fence");
    }

    /** A dwelling with everything that belongs in it. */
    static void dwelling(GCanvas c, int w, int d, int floors, Style s, int seed, String loot, String folk) {
        shell(c, w, d, floors, 4, s, true);
        for (int f = 0; f < floors; f++) {
            int y = f * 4;
            if (f + 1 < floors) {
                c.ladder(-w + 1, y + 1, y + 4, -d + 1, 1);
            }
            if (f == floors - 1) {
                c.bed(w - 1, y + 1, -d + 2, 2, seed % 3 == 0 ? "red" : seed % 3 == 1 ? "blue" : "brown");
                if (loot == null) c.barrel(w - 1, y + 1, d - 1, null);
                else c.chest(w - 1, y + 1, d - 1, 3, loot);
            }
            if (f == 0) {
                c.b(w - 1, 1, 0, "crafting_table");
                c.b(-w + 1, 1, d - 1, seed % 2 == 0 ? "furnace[facing=" + c.dir(1) + ",lit=true]" : "smoker[facing=" + c.dir(1) + ",lit=true]");
                if (w > 3) {
                    c.b(-1, 1, -d + 1, "bookshelf");
                    c.barrel(1, 1, -d + 1, "barrel");
                }
            }
            c.lamp(0, y + 3, 0, false, true);
            if (f == floors - 1) c.b(0, y + 4, 0, s.post + "[axis=" + c.axis('u') + "]");
        }
        if (folk != null) c.being(0, 1, 0, folk);
    }

    /** A lamp post. */
    static void lampPost(GCanvas c, int u, int v, boolean soul) {
        int g = c.ground(u, v);
        c.b(u, g + 1, v, "polished_blackstone_brick_wall");
        for (int y = 2; y <= 4; y++) c.b(u, g + y, v, "dark_oak_fence");
        c.lamp(u, g + 5, v, soul, false);
    }

    /** One stall of a stable: open toward +v, hay and a trough; {@code beast} may be null. */
    static void stall(GCanvas c, int u, int v, int face, String beast) {
        int f = face == 0 ? 1 : -1;
        for (int a = 0; a <= 3; a++) for (int b = 0; b <= 4; b++) {
            c.b(u + a, 0, v - b * f, "@hay");
            if (a == 0) for (int y = 1; y <= 2; y++) c.b(u, y, v - b * f, y == 1 ? "spruce_planks" : "spruce_fence");
        }
        for (int a = 1; a <= 3; a++) c.b(u + a, 1, v, a == 2 ? "spruce_fence_gate[facing=" + c.dir(face) + "]" : "spruce_fence");
        c.b(u + 1, 1, v - 4 * f, "hay_block[axis=y]");
        c.b(u + 3, 1, v - 4 * f, "water_cauldron[level=3]");
        if (beast != null) c.being(u + 2, 1, v - 2 * f, beast);
    }
}
