package com.github.xandergos.terraindiffusionmc.underkingdom;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * The lamplighter: when a building is finished he walks through it and hangs a light wherever somebody would still stand in
 * the dark. He works block light out the way the game does, but only from what the building itself holds, so that the result
 * never depends on what is built next to it. In rooms he takes a torch on a wall or a lantern from a low ceiling, in yards
 * and streets a lamp let into the paving.
 */
final class GLight {
    /** How bright a room has to be at the feet of whoever stands in it, on open ground, and where the light is blue. */
    private static final int ROOM = 8, YARD = 7, DIM = 4;
    private static final int LIMIT = 9_000_000;

    private static final byte NONE = 0, AIR = 1, THIN = 2, FULL = 3;

    private GLight() {
    }

    /** What the lamplighter does in a building of this name: 0 nothing, 1 rooms only, 2 the open ground as well, 3 blue and dim, 4 rooms but only on walls, 5 rooms and open decks. */
    private static int way(String name) {
        return switch (name) {
            case "ballista", "crystals", "dome crystals", "glow vines", "golden sun", "world tree", "wilds", "sprout", "king", "guardian", "dragon", "deep root", "river", "river bend", "river mouth", "brazier", "lamp", "lane lamp", "path lamp", "base lamp", "base ground",
                 "aqueduct", "aqueduct spring", "island", "island light", "forge colossus", "quarry colossus", "giant anvil", "cart track", "viaduct", "viaduct bend", "forge lift", "lift passage", "port", "water hall" -> 0;
            case "dungeon", "assassins' den", "royal tombs", "dungeon stair" -> 3;
            case "great gate" -> 4;
            case "training yard", "archery range", "base road", "stable yard", "siege yard", "beast pens", "forge yard", "smelting yard", "food yard", "stone yard", "water hall yard", "village square", "village streets", "night market",
                 "quarry camp", "royal gardens", "deep farms", "forge armory", "depot", "rail stop" -> 2;
            case "base tower", "wall tower", "great watchtower", "watchtower", "command keep", "hanging tower", "hanging garden", "mage tower", "royal bank", "sky stair", "inn", "tavern", "townhouse" -> 5;
            default -> 1;
        };
    }

    static void part(GCanvas c, String name) {
        int way = way(name);
        if (way != 0) work(c, way, name.startsWith("wall arc") ? 6 : way == 3 ? DIM : ROOM);
    }

    static void city(KCanvas c) {
        work(c, 5, ROOM);
    }

    /** Block light of a block, warm or blue. */
    static int glow(String n) {
        if (n.startsWith("minecraft:")) n = n.substring(10);
        if (n.contains("soul_lantern") || n.startsWith("soul_fire") || n.startsWith("soul_campfire") || n.startsWith("soul_torch") || n.startsWith("soul_wall")) return 10;
        if (n.contains("copper_bulb[")) return !n.contains("lit=true") ? 0 : n.contains("oxidized") ? 4 : n.contains("weathered") ? 8 : n.contains("exposed") ? 12 : 15;
        if (n.contains("lantern") || n.contains("froglight") || n.startsWith("shroomlight") || n.startsWith("lava") || n.startsWith("glowstone") || n.startsWith("jack") || n.startsWith("campfire") || n.startsWith("fire") || n.startsWith("beacon")) return 15;
        if (n.contains("redstone") && n.contains("torch")) return 7;
        if (n.contains("berries=true") || n.contains("torch") || n.startsWith("end_rod")) return 14;
        if (n.contains("furnace") && n.contains("lit=true") || n.contains("smoker") && n.contains("lit=true")) return 13;
        if (n.contains("candle") && n.contains("lit=true")) {
            int k = n.indexOf("candles=");
            return k < 0 ? 3 : 3 * (n.charAt(k + 8) - '0');
        }
        if (n.startsWith("magma")) return 3;
        if (n.startsWith("amethyst_cluster")) return 5;
        if (n.startsWith("crying")) return 10;
        return 0;
    }

    /** Whether a block keeps light out. */
    static boolean opaque(String n) {
        return !(n.equals("air") || n.contains("glass") || n.contains("lantern[") || n.contains("fire") || n.contains("chain") || n.contains("wall") || n.contains("fence") || n.contains("slab[type=b") || n.contains("slab[type=t")
                || n.contains("stairs") || n.contains("torch") || n.contains("vine") || n.contains("bars") || n.contains("grate") || n.contains("water") || n.contains("rod") || n.contains("candle") || n.contains("cluster") || n.contains("ladder")
                || n.contains("carpet") || n.contains("door") || n.contains("rail") || n.contains("leaves") || n.contains("shelf[") || n.contains("chest") || n.contains("spawner") || n.contains("scaffold") || n.contains("head") || n.contains("skull") || n.contains("pot[") || n.contains("bed[")
                || n.contains("grass") || n.contains("mushroom") && !n.contains("block") && !n.contains("stem") || n.contains("fern") || n.contains("anvil") || n.contains("cauldron") || n.contains("lava") || n.contains("wheat") || n.contains("sign") || n.contains("button") || n.contains("lever") || n.contains("roots") || n.contains("fungus") || n.contains("grindstone") || n.contains("bell") || n.contains("banner") || n.contains("lectern") || n.contains("stonecutter") || n.contains("campfire"));
    }

    /** Whether light goes through a block. */
    private static boolean thin(String n) {
        return !opaque(n.startsWith("minecraft:") ? n.substring(10) : n);
    }

    /** Whether a person can be in the same place. */
    private static boolean free(String n) {
        return n.equals("minecraft:air") || n.equals("air") || n.contains("carpet") || n.contains("torch") || n.contains("button") || n.contains("sign");
    }

    private static boolean paving(String n) {
        if (n.indexOf('#') >= 0 || n.indexOf('[') >= 0) return false;
        for (String s : new String[]{"deepslate", "tuff", "blackstone", "gravel", "cobblestone", "stone_bricks", "andesite", "planks", "mud", "brick", "stone"}) if (n.contains(s)) return !n.contains("reinforced") && !n.contains("gilded") && !n.contains("glass") && !n.contains("redstone");
        return false;
    }

    /** Whether a torch holds on to a block. */
    private static boolean holds(String n) {
        return paving(n) || n.contains("log[") || n.contains("wood") || n.contains("basalt") || n.contains("terracotta") || n.contains("copper") && !n.contains("[") || n.contains("wool") || n.contains("quartz");
    }

    private static void work(KCanvas c, int way, int want) {
        if (c.map.size() < 60) return;
        int x0 = c.minX - 1, y0 = c.minY - 1, z0 = c.minZ - 1, w = c.maxX - x0 + 2, d = c.maxZ - z0 + 2, h = c.maxY - y0 + 2, up = w * d;
        if ((long) up * h > LIMIT) return;
        int n = c.palette.size(), size = up * h;
        byte[] kind = new byte[n];
        int[] glow = new int[n];
        boolean[] free = new boolean[n], holds = new boolean[n], pave = new boolean[n];
        for (int i = 0; i < n; i++) {
            String s = c.palette.get(i);
            free[i] = free(s);
            kind[i] = s.endsWith("air") ? AIR : thin(s) ? THIN : FULL;
            glow[i] = glow(s);
            holds[i] = kind[i] == FULL && holds(s);
            pave[i] = kind[i] == FULL && paving(s);
        }
        int[] at = new int[size];
        byte[] light = new byte[size];
        int[][] of = new int[16][64];
        int[] count = new int[16];
        java.util.BitSet fixed = new java.util.BitSet();
        List<int[]> cages = new ArrayList<>();
        c.map.forEach((key, val) -> {
            int id = val & KCanvas.IDMASK, i = (KMap.uy(key) - y0) * up + (KMap.uz(key) - z0) * w + KMap.ux(key) - x0;
            at[i] = id + 1;
            if (id != val) fixed.set(i);
            if (glow[id] > 0) push(of, count, glow[id], i, light);
            if (c.palette.get(id).startsWith("spawner")) cages.add(new int[]{KMap.ux(key), KMap.uy(key), KMap.uz(key)});
        });
        // beside what is built there is rock below the ground of the cavern and air above it
        byte[] open = new byte[size];
        GPlan p = (way == 2 || way == 5) && c instanceof GCanvas g ? g.p : null;
        for (int z = 0; z < d; z++) for (int x = 0; x < w; x++) {
            boolean town = p == null && way == 5;
            int low = p == null ? 0 : p.carved(x + x0, z + z0) ? p.ground(x + x0, z + z0) : Integer.MAX_VALUE;
            for (int y = 0; y < h; y++) {
                int i = y * up + z * w + x;
                open[i] = at[i] == 0 ? town ? c.naturalAir(x + x0, y + y0, z + z0) ? AIR : FULL : p == null ? NONE : y + y0 > low ? AIR : FULL : kind[at[i] - 1];
            }
        }
        spread(of, count, light, open, w, up, size);
        // where somebody can stand: on a floor of the building, in air that the builder cleared, or in the open on its paving
        int[] spots = new int[1024];
        int found = 0;
        for (int i = up; i < size - 3 * up; i++) {
            if (at[i] == 0 || light[i + up] >= want) continue;
            int f = at[i] - 1;
            if (free[f] || open[i] != FULL && !c.palette.get(f).contains("slab") && !c.palette.get(f).contains("stairs")) continue;
            boolean room = at[i + up] != 0 && at[i + 2 * up] != 0 && free[at[i + up] - 1] && free[at[i + 2 * up] - 1];
            boolean yard = (way == 2 || way == 5 && deck(at, pave, i, w, up)) && pave[f] && (at[i + up] == 0 || free[at[i + up] - 1]) && (at[i + 2 * up] == 0 || free[at[i + 2 * up] - 1]) && open[i + up] != FULL;
            if (!room && !yard) continue;
            if (!room && light[i + up] >= YARD) continue;
            int x = i % w + x0, z = i / w % d + z0, y = i / up + y0;
            boolean cage = false;
            for (int[] a : cages) if (Math.abs(a[0] - x) + Math.abs(a[1] - y) + Math.abs(a[2] - z) < 14) cage = true;
            if (cage) continue;
            if (found == spots.length) spots = Arrays.copyOf(spots, found * 2);
            spots[found++] = i;
        }
        String torch = way == 3 ? "soul_wall_torch" : "wall_torch", lantern = way == 3 ? "soul_lantern[hanging=true]" : "lantern[hanging=true]";
        int shine = way == 3 ? 10 : 14, reach = shine - want - 1;
        byte[] dark = new byte[size];
        for (int k = 0; k < found; k++) dark[spots[k]] = 1;
        int[] step = {-w, 1, w, -1};
        for (int k = 0; k < found; k++) {
            int s = spots[k];
            if (light[s + up] >= want) continue;
            int sx = s % w, sz = s / w % d, best = -1, how = 0;
            double score = 0;
            for (int a = -4; a <= 4; a++) for (int b = -4; b <= 4; b++) {
                int x = sx + a, z = sz + b;
                if (Math.abs(a) + Math.abs(b) > 6 || x < 1 || z < 1 || x >= w - 1 || z >= d - 1) continue;
                int f = s + b * w + a;
                if (at[f] == 0 || free[at[f] - 1]) continue;
                boolean clear = true;
                for (int q = 1; q <= 2; q++) if (at[f + q * up] == 0 || kind[at[f + q * up] - 1] != AIR) clear = false;
                double gain = 0;
                int torchAt = -1, facing = 0;
                if (clear) for (int q = 3; q >= 2 && torchAt < 0; q--) {
                    int t = f + q * up;
                    if (t >= size || at[t] == 0 || kind[at[t] - 1] != AIR) continue;
                    for (int r = 0; r < 4; r++) if (at[t + step[r]] != 0 && holds[at[t + step[r]] - 1]) {
                        torchAt = t;
                        facing = r + 2 & 3;
                        break;
                    }
                }
                int lamp = -1;
                if (clear && way != 4) for (int q = 3; q <= 6; q++) {
                    int t = f + q * up;
                    if (t + up >= size || at[t] == 0 || kind[at[t] - 1] != AIR) break;
                    if (at[t + up] != 0 && open[t + up] == FULL) {
                        lamp = t;
                        break;
                    }
                }
                boolean bulb = pave[at[f] - 1] && !fixed.get(f) && (at[f + up] == 0 || kind[at[f + up] - 1] == AIR) && open[f + up] != FULL && way != 3;
                if (torchAt < 0 && lamp < 0 && !bulb) continue;
                int r = reach - 1;
                for (int u = -r; u <= r; u++) for (int v = -r + Math.abs(u); v <= r - Math.abs(u); v++) {
                    int g = f + v * w + u;
                    if (x + u >= 0 && x + u < w && z + v >= 0 && z + v < d && dark[g] != 0 && light[g + up] < want) gain += 1;
                }
                double take = gain - 0.05 * (Math.abs(a) + Math.abs(b)) + (torchAt >= 0 ? gain * 0.5 : lamp >= 0 ? gain * 0.35 : 0);
                // lights keep to a pattern where they can
                if (Math.floorMod(x + x0, 4) == 0) take += gain * 0.04;
                if (Math.floorMod(z + z0, 4) == 0) take += gain * 0.04;
                if (take <= score || gain == 0) continue;
                score = take;
                best = torchAt >= 0 ? torchAt : lamp >= 0 ? lamp : f;
                how = torchAt >= 0 ? facing : lamp >= 0 ? 4 : 5;
            }
            if (best < 0) continue;
            String m = how < 4 ? torch + "[facing=" + P.DIRS[how] + "]" : how == 4 ? lantern : "waxed_copper_bulb[lit=true,powered=false]";
            c.set(best % w + x0, best / up + y0, best / w % d + z0, m);
            int l = how < 4 ? shine : how == 4 && way == 3 ? 10 : 15;
            Arrays.fill(count, 0);
            push(of, count, l, best, light);
            if (how != 5) open[best] = THIN;
            at[best] = 0;
            spread(of, count, light, open, w, up, size);
        }
    }

    /** Whether a place is part of a wide floor in the open, not the top of a wall. */
    private static boolean deck(int[] at, boolean[] pave, int i, int w, int up) {
        int n = 0;
        for (int a = -1; a <= 1; a++) for (int b = -w; b <= w; b += w) if (i + a + b >= 0 && at[i + a + b] != 0 && pave[at[i + a + b] - 1] && (at[i + a + b + up] == 0)) n++;
        return n >= 7;
    }

    private static void push(int[][] of, int[] count, int l, int i, byte[] light) {
        if (light[i] >= l) return;
        light[i] = (byte) l;
        if (count[l] == of[l].length) of[l] = Arrays.copyOf(of[l], count[l] * 2);
        of[l][count[l]++] = i;
    }

    private static void spread(int[][] of, int[] count, byte[] light, byte[] open, int w, int up, int size) {
        int[] step = {1, -1, w, -w, up, -up};
        for (int l = 15; l > 1; l--) for (int k = 0; k < count[l]; k++) {
            int i = of[l][k];
            if (light[i] != l) continue;
            for (int s : step) {
                int t = i + s;
                if (t >= 0 && t < size && open[t] != FULL && open[t] != NONE && light[t] < l - 1) push(of, count, l - 1, t, light);
            }
        }
    }
}
