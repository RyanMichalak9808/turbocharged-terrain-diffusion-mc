package com.github.xandergos.terraindiffusionmc.underkingdom;

import java.util.ArrayDeque;
import java.util.HashSet;

/**
 * Offline walkability check: a flood fill of player positions over a generated {@link KCanvas}. Surfaces are tracked in half
 * blocks (slabs and stairs are half steps), a player climbs at most one block (two half steps), falls at most three and
 * needs two free blocks above the surface. Doors are passable, lava and bars are not.
 */
final class KWalk {
    final KCanvas c;
    final KModel m;
    final HashSet<Long> seen = new HashSet<>();
    final ArrayDeque<long[]> queue = new ArrayDeque<>();
    final int cx, cz, F, rad;

    KWalk(KCanvas c, KModel m, KGen g) {
        this.c = c;
        this.m = m;
        this.cx = g.cx;
        this.cz = g.cz;
        this.F = g.F;
        this.rad = g.Rc + 8;
    }

    /** Block string at a position: planned first, otherwise natural (air or rock). */
    String at(int x, int y, int z) {
        String p = c.planned(x, y, z);
        if (p != null) return p;
        return c.naturalAir(x, y, z) ? "minecraft:air" : "minecraft:stone";
    }

    static String bare(String s) {
        s = KBlocks.block(s);
        int i = s.indexOf('[');
        String n = i < 0 ? s : s.substring(0, i);
        return n.startsWith("minecraft:") ? n.substring(10) : n;
    }

    boolean passable(int x, int y, int z) {
        String s = at(x, y, z);
        String n = bare(s);
        if (s.endsWith("#secret")) return true;  // hidden doors the player opens
        if (n.equals("air") || n.equals("water") || n.equals("lantern") || n.equals("lightning_rod")) return true;
        if (n.endsWith("_door") || n.endsWith("_banner") || n.equals("ladder")) return true;
        if (n.endsWith("carpet") || n.equals("wheat") || n.equals("carrots") || n.equals("potatoes") || n.equals("beetroots")
                || n.equals("glow_lichen") || n.equals("spore_blossom") || n.equals("hanging_roots") || n.equals("cave_vines")
                || n.equals("cave_vines_plant") || n.equals("big_dripleaf_stem") || n.equals("small_dripleaf")) return true;
        if (n.equals("iron_chain") || n.equals("chain") || n.endsWith("_pressure_plate")) return true;
        return false;
    }

    /** Surface top in half blocks of the block at y, or -1 when it cannot be stood on. */
    int top(int x, int y, int z) {
        String s = at(x, y, z);
        String n = bare(s);
        if (passable(x, y, z)) return NONE;
        if (n.equals("lava") || n.equals("magma_block") || n.equals("campfire") || n.contains("fence") || n.endsWith("_wall") || n.equals("iron_bars")
                || n.endsWith("glass_pane") || n.contains("trapdoor") || n.equals("cactus") || n.contains("leaves") && false) return NONE;
        if (n.endsWith("_slab")) {
            if (s.contains("type=bottom")) return 2 * y + 1;
            return 2 * y + 2;
        }
        if (n.endsWith("_stairs")) return s.contains("half=top") ? 2 * y + 2 : 2 * y + 1;
        return 2 * y + 2;
    }

    static final int NONE = Integer.MIN_VALUE;

    static long key(int x, int z, int hs) {
        return ((long) (x + 100000) << 40) ^ ((long) (z + 100000) << 20) ^ (hs + 4096);
    }

    boolean clear(int x, int y, int z) {
        return passable(x, y, z) && passable(x, y + 1, z);
    }

    void add(int x, int z, int hs) {
        if (seen.add(key(x, z, hs))) queue.add(new long[]{x, z, hs});
    }

    void run(int sx, int sz, int sy) {
        add(sx, sz, 2 * sy);
        drain();
    }

    void drain() {
        int[] dx = {1, -1, 0, 0}, dz = {0, 0, 1, -1};
        while (!queue.isEmpty()) {
            long[] s = queue.poll();
            int x = (int) s[0], z = (int) s[1], hs = (int) s[2];
            int feet = Math.floorDiv(hs + 1, 2);
            // ladders: from a cell beside (or on) one to the floors at its top
            for (int d = -1; d < 4; d++) {
                int lx = d < 0 ? x : x + dx[d], lz = d < 0 ? z : z + dz[d];
                if (at(lx, feet - 1, lz).endsWith("#secret") && bare(at(lx, feet - 2, lz)).equals("ladder")) climbDown(lx, feet - 2, lz);
                if (!bare(at(lx, feet, lz)).equals("ladder")) continue;
                int yt = feet;
                while (bare(at(lx, yt + 1, lz)).equals("ladder")) yt++;
                climbDown(lx, feet, lz);
                for (int e = 0; e < 4; e++) for (int fy = feet; fy <= yt + 1; fy++) {
                    int tp = top(lx + dx[e], fy - 1, lz + dz[e]);
                    if (tp != NONE && clear(lx + dx[e], Math.floorDiv(tp + 1, 2), lz + dz[e])) add(lx + dx[e], lz + dz[e], tp);
                }
            }
            for (int d = 0; d < 4; d++) {
                int nx = x + dx[d], nz = z + dz[d];
                if (Math.hypot(nx - cx, nz - cz) > rad) continue;
                for (int y = feet + 1; y >= feet - 4; y--) {
                    int tp = top(nx, y - 0 - 1 + 0, nz);
                    // candidate: standing on block (y-1); feet cell y (and y+1 for headroom)
                    int by = y - 1;
                    tp = top(nx, by, nz);
                    if (tp == NONE) continue;
                    int nhs = tp;
                    if (nhs - hs > 2 || hs - nhs > 8) continue;
                    int fy = Math.floorDiv(nhs + 1, 2);
                    if (!clear(nx, fy, nz) || !passable(nx, fy + 2, nz) && false) continue;
                    if (nhs - hs > 0 && !passable(x, feet + 2, z)) continue;
                    if (nhs - hs > 0 && (nhs & 1) == 0 && false) continue;
                    add(nx, nz, nhs);
                    break;
                }
            }
        }
    }

    /** From a ladder cell to the floor under the ladder. */
    void climbDown(int x, int y, int z) {
        while (bare(at(x, y - 1, z)).equals("ladder")) y--;
        int tp = top(x, y - 1, z);
        if (tp != NONE) add(x, z, tp);
    }

    boolean reached(int x, int z, int feetY) {
        for (int h = 2 * feetY - 1; h <= 2 * feetY + 1; h++) if (seen.contains(key(x, z, h))) return true;
        return false;
    }

    /** ASCII side view along +x through z = cz + dz (debug): rows from y1 down to y0. */
    void slice(KGen g, int dz, int r0, int r1, int y0, int y1) {
        for (int y = y1; y >= y0; y--) {
            StringBuilder sb = new StringBuilder(String.format("%4d ", y - g.F));
            for (int r = r0; r <= r1; r++) {
                int x = g.cx + r, z = g.cz + dz;
                boolean rch = reached(x, z, y);
                char ch = passable(x, y, z) ? (rch ? 'o' : '.') : (top(x, y, z) == NONE ? 'x' : '#');
                sb.append(ch);
            }
            System.out.println(sb);
        }
    }

    /** Runs the check and prints a short report. */
    static void report(KCanvas c, KModel m, KGen g) {
        KWalk w = new KWalk(c, m, g);
        w.run(g.cx + g.rp + 2, g.cz + 1, g.F + 1);
        System.out.println("   walk: " + w.seen.size() + " reachable standing spots from the east avenue");
        int doors = 0, doorsOk = 0, farm = 0, farmOk = 0;
        int[] cnt = new int[4];
        int[] blockedDoors = new int[1];
        c.map.forEach((k, v) -> {
            String n = c.palette.get(v & KCanvas.IDMASK);
            int x = KMap.ux(k), y = KMap.uy(k), z = KMap.uz(k);
            if (n.startsWith("spruce_door") && n.contains("half=lower")) {
                cnt[0]++;
                if (w.reached(x, z, y)) cnt[1]++;
                // 3.16.14: the cells just inside and just outside the door must be free (no stairs, chests or beds in the way)
                int f = n.contains("facing=east") ? 1 : n.contains("facing=south") ? 2 : n.contains("facing=west") ? 3 : 0;
                int ox = f == 1 ? 1 : f == 3 ? -1 : 0, oz = f == 2 ? 1 : f == 0 ? -1 : 0;
                boolean in = w.passable(x - ox, y, z - oz) && w.passable(x - ox, y + 1, z - oz);
                boolean out = w.passable(x + ox, y, z + oz) && w.passable(x + ox, y + 1, z + oz);
                if (!in || !out) {
                    blockedDoors[0]++;
                    if (blockedDoors[0] <= 5) System.out.println("   walk: blocked door at " + x + "," + y + "," + z + " f=" + f
                            + " inside=" + w.at(x - ox, y, z - oz) + " outside=" + w.at(x + ox, y, z + oz));
                }
            }
            if (n.startsWith("farmland")) {
                cnt[2]++;
                if (w.reached(x, z, y + 1)) cnt[3]++;
            }
        });
        doors = cnt[0];
        doorsOk = cnt[1];
        farm = cnt[2];
        farmOk = cnt[3];
        System.out.println("   walk: house doors reached " + doorsOk + "/" + doors + ", farmland reached " + farmOk + "/" + farm
                + ", doorways blocked " + blockedDoors[0]);
        // palace floors and the first four rings of the districts
        for (int lvl = 0; lvl < 3; lvl++) {
            int base = lvl == 0 ? g.G1 : lvl == 1 ? g.G2 : g.G3;
            int ok = 0, tot = 0;
            for (int k = 0; k < 16; k++) {
                double th = k * Math.PI / 8 + 0.1;
                double rr = (g.well + (lvl == 0 ? g.a1 : g.a3)) / 2.0 + 2;
                int x = g.cx + (int) Math.round(Math.cos(th) * rr), z = g.cz + (int) Math.round(Math.sin(th) * rr);
                tot++;
                if (w.reached(x, z, g.F + base + 1)) ok++;
            }
            System.out.println("   walk: palace level " + lvl + " (y+" + base + ") reached at " + ok + "/" + tot + " ring points");
        }
        System.out.println("   decor: " + g.decor.summary());
        int[] lootAll = new int[16], lootOk = new int[16];
        c.map.forEach((k, v) -> {
            if (!bare(c.palette.get(v & KCanvas.IDMASK)).equals("chest")) return;
            int x = KMap.ux(k), y = KMap.uy(k), z = KMap.uz(k), b = Math.min(15, Math.max(0, (y - g.F) / 4));
            lootAll[b]++;
            for (int d = 0; d < 4; d++) for (int e = -2; e <= 1; e++) if (w.reached(x + (d == 0 ? 1 : d == 1 ? -1 : 0), z + (d == 2 ? 1 : d == 3 ? -1 : 0), y + e)) {
                lootOk[b]++;
                return;
            }
            if (y > g.F + g.G1 && !c.palette.get(v & KCanvas.IDMASK).contains("#stock")) System.out.println("   walk: chest out of reach at " + (x - g.cx) + "," + (y - g.F) + "," + (z - g.cz) + " radius " + (int) Math.hypot(x - g.cx, z - g.cz));
        });
        int[] near = new int[3];
        for (int u = -g.rp; u <= g.rp; u++) for (int v = -g.rp; v <= g.rp; v++) for (int l = 0; l < 3; l++) {
            int a = l == 0 ? g.a1 : g.a3;
            double rho = KShape.oct(u, v);
            if (rho > g.well + 0.5 && rho <= a && w.reached(g.cx + u, g.cz + v, g.F + new int[]{g.G1, g.G2, g.G3}[l] + 1)) near[l]++;
        }
        System.out.println("   walk: reached floor cells in the keep (first hall, second hall, attic) " + java.util.Arrays.toString(near) + ", well " + g.well + " a1 " + g.a1 + " a3 " + g.a3);
        System.out.println("   walk: chests by height band (4 blocks) " + java.util.Arrays.toString(lootAll) + ", within reach " + java.util.Arrays.toString(lootOk)
                + " (G1 " + g.G1 + " G2 " + g.G2 + " G3 " + g.G3 + ")");
        // the marked places: the key, the ledger and the throne chest must be in reach, the royal vault only once its door is open
        StringBuilder tagged = new StringBuilder();
        int[] door = KRoyal.door(g);
        c.map.forEach((k, v) -> {
            String n = c.palette.get(v & KCanvas.IDMASK);
            int i = n.indexOf('#');
            if (i < 0 || n.endsWith("#secret") || n.endsWith("#plain")) return;
            int x = KMap.ux(k), y = KMap.uy(k), z = KMap.uz(k);
            boolean ok = false;
            for (int d = 0; d < 4; d++) for (int e = -2; e <= 1; e++) ok |= w.reached(x + (d == 0 ? 1 : d == 1 ? -1 : 0), z + (d == 2 ? 1 : d == 3 ? -1 : 0), y + e);
            if (ok && (n.contains("#stock") || n.contains("#rack") || n.contains("#sign") || n.contains("#history:shelf"))) return;
            if (n.contains("#rack") || n.contains("#sign") || n.contains("#stock") && g.rad(x, z) > g.wallIn) return;
            tagged.append(n.substring(i)).append(ok ? " yes, " : " NO, ");
        });
        System.out.println("   walk: door of the vault reached " + w.reached(door[3] + 1, door[2] + 1, door[1]) + "; " + tagged);
        // second flood from the first palace hall (all hall floor cells): does it join the plaza, the bridges and the upper tier?
        KWalk h = new KWalk(c, m, g);
        int hallA = Math.max(g.a1, g.a3);
        for (int u = -hallA; u <= hallA; u++) for (int v = -hallA; v <= hallA; v++) {
            double rho = KShape.oct(u, v);
            if (rho < g.well + 4 || rho > g.a3 - 5) continue;
            int x = g.cx + u, z = g.cz + v, y = g.F + g.G2;
            if (h.top(x, y, z) != NONE && h.clear(x, y + 1, z)) h.add(x, z, h.top(x, y, z));
        }
        int hallSeeds = h.queue.size();
        h.drain();
        int joined = 0;
        for (long k : h.seen) if (w.seen.contains(k)) joined++;
        int[] hb = new int[12];
        java.util.Arrays.fill(hb, Integer.MIN_VALUE);
        for (long k : h.seen) {
            int hs = (int) ((k & 0xFFFFF) - 4096);
            int zz = (int) (((k >> 20) & 0xFFFFF) - 100000), xx = (int) ((k >> 40) - 100000);
            int b = (int) Math.min(11, Math.hypot(xx - g.cx, zz - g.cz) / 8);
            hb[b] = Math.max(hb[b], Math.floorDiv(hs, 2) - g.F);
        }
        if (System.getenv("KSLICE") != null) { w.slice(g, 0, 0, 44, g.F + 14, g.F + 40); }
        System.out.println("   walk: hall flood " + hallSeeds + " seeds -> " + h.seen.size() + " spots, shared with the plaza flood " + joined + "; highest by distance band " + java.util.Arrays.toString(hb));
        // highest reached spot per distance band from the centre (shows where the Sun Stair and the bridges stop)
        int[] maxByR = new int[12];
        java.util.Arrays.fill(maxByR, Integer.MIN_VALUE);
        for (long k : w.seen) {
            int hs = (int) ((k & 0xFFFFF) - 4096);
            int zz = (int) (((k >> 20) & 0xFFFFF) - 100000), xx = (int) ((k >> 40) - 100000);
            int b = (int) Math.min(11, Math.hypot(xx - g.cx, zz - g.cz) / 8);
            maxByR[b] = Math.max(maxByR[b], Math.floorDiv(hs, 2) - g.F);
        }
        System.out.println("   walk: highest reached height above the plaza by 8-block distance band " + java.util.Arrays.toString(maxByR));
        // bridges: any reached spot above street level + 4 on a spoke
        int[] byLevel = new int[12];
        for (long k : w.seen) {
            int hs = (int) ((k & 0xFFFFF) - 4096);
            int lv = Math.max(0, Math.min(11, (Math.floorDiv(hs, 2) - g.F) / 8));
            byLevel[lv]++;
        }
        System.out.println("   walk: reached spots by height band (8 blocks each, from the plaza) " + java.util.Arrays.toString(byLevel));
    }
}
