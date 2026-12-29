package com.github.xandergos.terraindiffusionmc.underkingdom;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The great gate: two garrison towers with the passage between them, the control room over it, the drawbridge in front and
 * the walled yard with the second gate behind. The shapes of everything that moves are worked out here, one by one for every
 * step of its way, so that what stands at the start and what {@link KGate} moves later are the same thing.
 */
final class GGate {
    /** Walkway of the ring wall, floor of the battlements over the passage, middle line of the towers, distance of the second gate. */
    static final int W = GWall.W, DECK = GWall.DECK, BATTLEMENTS = 50, TOWER_U = 27, INNER = 58;

    /** What the levers of the control room move. */
    static final int BRIDGE = 0, OUTER = 1, SECOND = 2, DOOR = 3, LAST = 4, PARTS = 5;
    /** Steps between open (0) and closed. */
    static final int[] STEPS = {24, 16, 16, 8, 14};
    /**
     * Hinge of the drawbridge, against the face of the gate, and its length: it spans the whole moat. It is made of two leaves of
     * the same length that fold up against the gate, or it would be taller than the gate when it is up.
     */
    static final int HINGE = 13, SPAN = GPlan.MOAT_OUT + 18 - HINGE;
    /** Where the levers and the two buttons stand on the desk of the control room: {@code v} and the first {@code u}, three blocks apart. */
    static final int DESK_V = 13, DESK_U = -9;

    /** Height of the launchers in the side walls, at the chest of whoever walks by. */
    static final int LAUNCH = 2;

    private GGate() {
    }

    // ---- what moves ----

    /** Highest open block of a passage at a point of its width. */
    static int crest(int u, int spring) {
        int y = 1;
        while (GCanvas.arch(u, y, 7, spring)) y++;
        return y;
    }

    /** The blocks of a moving part at one step of its way, by {u, y, v} in the frame of the gate. */
    static Map<Long, String> shape(GCanvas c, int part, int step) {
        Map<Long, String> out = new LinkedHashMap<>();
        switch (part) {
            case BRIDGE -> {
                // the inner leaf rises on its hinge, the outer one folds down in front of it and its end glides back over the moat
                double a = step * Math.PI / 2 / STEPS[BRIDGE], leaf = SPAN / 2.0, jv = leaf * Math.cos(a), jy = leaf * Math.sin(a);
                for (int k = 0; k <= 4 * SPAN; k++) {
                    double r = k / 4.0;
                    boolean outer = r > leaf;
                    double along = outer ? 2 * jv - (SPAN - r) * Math.cos(a) : r * Math.cos(a), up = outer ? (SPAN - r) * Math.sin(a) : r * Math.sin(a);
                    int v = HINGE + (int) Math.round(along) + (outer && step > STEPS[BRIDGE] / 2 ? 1 : 0), y = (int) Math.round(up), n = (int) r;
                    for (int u = -7; u <= 7; u++) {
                        int au = Math.abs(u);
                        out.putIfAbsent(KMap.pack(u, y, v), au == 7 || n == 0 || n >= SPAN - 1 ? "waxed_oxidized_cut_copper" : au == 5 && n % 6 == 3 ? "waxed_copper_bulb[lit=true,powered=false]"
                                : n % 4 == 0 ? "crimson_hyphae[axis=" + c.axis('u') + "]" : "crimson_planks");
                    }
                }
                // the chains from the wheels on the posts to the joint between the leaves
                double ev = HINGE + 1 + jv, dv = ev - HINGE - 1, dy = WHEEL - jy, len = Math.max(1, Math.max(Math.abs(dv), Math.abs(dy)));
                for (int s = -8; s <= 8; s += 16) for (int i = 0; i <= len; i++) {
                    int v = HINGE + 1 + (int) Math.round(dv * i / len), y = WHEEL - (int) Math.round(dy * i / len);
                    if (y > 0) out.put(KMap.pack(s, y, v), "iron_chain[axis=" + (i % 2 == 0 || dv < 2 ? 'y' : c.axis('v')) + "]");
                }
            }
            case DOOR -> {
                double a = (1 - step / (double) STEPS[DOOR]) * Math.PI / 2;
                for (int s = -1; s <= 1; s += 2) for (int k = 2; k <= 16; k++) for (int t = 0; t <= 1; t++) {
                    double r = k / 2.0;
                    int u = (int) Math.round(8 - r * Math.cos(a) + t * Math.sin(a)), v = (int) Math.round(-12 - r * Math.sin(a) - t * Math.cos(a));
                    for (int y = 1; y <= 22; y++) {
                        boolean band = y % 5 == 1 || k <= 2 || k >= 15;
                        out.put(KMap.pack(s * u, y, v), band ? "waxed_oxidized_cut_copper" : k % 6 == 0 && y % 5 == 3 ? "waxed_chiseled_copper" : "dark_oak_planks");
                    }
                }
            }
            default -> {
                int spring = part == LAST ? 12 : 14, v = part == OUTER ? 8 : part == SECOND ? -8 : -INNER - 1, low = 1 + STEPS[part] - step;
                for (int u = -7; u <= 7; u++) for (int y = low; y <= crest(u, spring); y++) {
                    String m = y == low && (u & 1) == 0 ? "lightning_rod[facing=down]" : y > low && ((u & 1) == 0 || (y - low) % 3 == 0) ? "waxed_oxidized_copper_grate"
                            : c.axis('u') == 'x' ? "iron_bars[east=true,west=true]" : "iron_bars[north=true,south=true]";
                    out.put(KMap.pack(u, y, v), m);
                }
            }
        }
        return out;
    }

    private static void still(GCanvas c, int part) {
        shape(c, part, 0).forEach((k, m) -> c.b(KMap.ux(k), KMap.uy(k), KMap.uz(k), m));
    }

    // ---- the gatehouse ----

    /** Local frame: origin in the middle of the gate passage, forward is out of the kingdom. */
    static void gate(GCanvas c) {
        for (int u = -GWall.GATE_U; u <= GWall.GATE_U; u++) for (int v = -13; v <= 13; v++) {
            for (int y = -6; y <= 0; y++) c.b(u, y, v, y == 0 ? "@floor" : y < -3 ? "reinforced_deepslate" : "@rough");
            // the heart of the wall goes on under the gate as deep as everywhere else
            if (Math.abs(Math.hypot(u, c.p.Rw + v) - c.p.Rw) <= GWall.CORE) for (int y = GWall.p0(c); y < -6; y++) c.b(u, y, v, "reinforced_deepslate");
        }
        // curtain between the ring wall and the twin towers, with the walkway passing through
        for (int s = -1; s <= 1; s += 2) for (int u = 42; u <= GWall.GATE_U; u++) for (int v = -9; v <= 9; v++) {
            double d = Math.hypot(u, c.p.Rw + v) - c.p.Rw;
            for (int y = 1; y <= W; y++) if (d >= GWall.IN - 1 && d <= GWall.OUT + 1) c.b(s * u, y, v, Math.abs(d) <= GWall.CORE && y < W - 1 ? "reinforced_deepslate" : y == 16 || y == 31 ? "polished_tuff" : "@wall");
            if (d >= GWall.IN - 2 && d <= GWall.OUT + 3) {
                c.b(s * u, W, v, "polished_deepslate");
                for (int y = W + 1; y <= W + 5; y++) c.e(s * u, y, v);
                if (d > GWall.OUT + 1.5) {
                    c.b(s * u, W + 1, v, "deepslate_bricks");
                    if (u % 5 < 3) c.b(s * u, W + 2, v, "deepslate_bricks");
                } else if (d < GWall.IN - 0.9) c.b(s * u, W + 1, v, "deepslate_brick_wall");
            }
        }
        body(c);
        for (int s = -1; s <= 1; s += 2) tower(c, s * TOWER_U, s);
        control(c);
        bridge(c);
        for (int part = BRIDGE; part <= DOOR; part++) still(c, part);
        sun(c);
        for (int s = -1; s <= 1; s += 2) for (int o = -1; o <= 1; o += 2) GWall.standard(c, s * TOWER_U + o * 6, 46, 19, 1, s * o < 0);
    }

    /** The block between the towers: the passage with the launchers of the arrow traps in its walls and vault, and the battlements on top. */
    private static void body(GCanvas c) {
        int t = BATTLEMENTS;
        for (int u = -13; u <= 13; u++) for (int v = -11; v <= 11; v++) for (int y = 1; y <= t; y++) {
            int au = Math.abs(u), av = Math.abs(v);
            boolean passage = GCanvas.arch(u, y - 1, 7, 14), frame = !passage && GCanvas.arch(u, y - 1, 9, 14);
            // a stepped recess round the arch on the outer face; the great door closes flush with the inner one
            if (passage || v == 11 && frame) {
                c.e(u, y, v);
                continue;
            }
            boolean light = au == 8 && Math.floorMod(v, 4) == 0 && (y >= 6 && y <= 8 || y == 13 || y == 14);
            boolean flood = v == -11 && (au == 11 && y > 2 && y < 27 && y % 6 >= 2 || y >= 25 && y <= 26 && au <= 8 && au % 3 == 1);
            boolean core = av <= 9 && au >= 10 && au <= 12 && y < W - 1;
            c.b(u, y, v, light || flood ? "shroomlight" : au == 8 && y == LAUNCH && av <= 6 && (v & 1) == 0 ? "dispenser[facing=" + c.dir(u > 0 ? 3 : 1) + ",triggered=false]"
                    : core ? "reinforced_deepslate" : frame && av >= 9 ? (Math.floorMod(y + au, 4) == 0 ? "gilded_blackstone" : "polished_blackstone_bricks") : y == 31 || y == t - 1 ? "polished_tuff" : "@wall");
        }
        // the launchers in the vault, and a shaft with a glass lid through which the control room looks down between the portcullises
        for (int u = -6; u <= 6; u += 2) for (int v = -6; v <= 6; v += 2) c.b(u, crest(u, 14) + 1, v, "dispenser[facing=down,triggered=false]");
        for (int u = -4; u <= 4; u++) for (int v = -4; v <= 4; v++) for (int y = crest(u, 14) + 1; y < W; y++) {
            int m = Math.max(Math.abs(u), Math.abs(v));
            if (m <= 3) c.e(u, y, v);
            else if (y > crest(u, 14) + 1) c.b(u, y, v, (u == 0 || v == 0) && y % 3 == 0 ? "shroomlight" : "polished_blackstone_bricks");
        }
        // lanterns along both walls of the passage
        for (int s = -1; s <= 1; s += 2) for (int v = -10; v <= 10; v += 4) c.lamp(7 * s, 12, v, false, true);
        for (int s = -1; s <= 1; s += 2) for (int v = -10; v <= 10; v += 4) c.b(7 * s, 13, v, "polished_blackstone_brick_wall");
        // the battlements
        for (int u = -13; u <= 13; u++) for (int v = -13; v <= 13; v++) {
            c.b(u, t, v, "@floor");
            if (Math.abs(v) >= 12) c.b(u, t - 1, v, Math.abs(v) == 13 ? P.slab("deepslate_bricks", true) : "deepslate_bricks");
            for (int y = t + 1; y <= t + 4; y++) c.e(u, y, v);
            if (Math.abs(v) == 13) {
                c.b(u, t + 1, v, "deepslate_bricks");
                if (Math.floorMod(u, 4) < 2) {
                    c.b(u, t + 2, v, "deepslate_bricks");
                    c.b(u, t + 3, v, "polished_blackstone_brick_slab[type=bottom]");
                } else if (Math.floorMod(u, 4) == 2) c.lamp(u, t + 2, v, true, false);
            }
        }
        GWall.bowl(c, 0, t + 3, 0, 4.4, 8);
        c.ring(0, t + 1, t + 1, 0, -1, 3, "@black");
    }

    /**
     * A row of narrow twin windows, one pair every five blocks: 1 for an opening, 2 for its pointed top (left), 3 (right), 4 for the
     * stone post between the two, 0 for the wall. {@code k} is the height above the floor.
     */
    static int lancet(int u, int k) {
        int o = Math.floorMod(u + 2, 5) - 2;
        if (Math.abs(o) > 1 || k < 2 || k > 6) return 0;
        return o == 0 ? 4 : k < 6 ? 1 : o < 0 ? 2 : 3;
    }

    /** One block of a window; {@code along} is the direction (0 or 1) in which the row runs, {@code outer} the layer with the bars. */
    private static void pane(GCanvas c, int u, int y, int v, int kind, int along, boolean outer) {
        if (kind == 2 || kind == 3) c.stair(u, y, v, "polished_blackstone_bricks", kind == 2 ? along + 2 & 3 : along, true);
        else c.b(u, y, v, kind == 4 ? "polished_blackstone_bricks" : outer ? "iron_bars" : "minecraft:air");
    }

    /**
     * The control room over the passage. Its front half is a bay of stone that hangs out over the road, with barred lancet windows in
     * walls two blocks thick and gratings under foot to look and shoot down through, and in it the desk whose levers move the drawbridge, the portcullises and the door and whose buttons set off the traps.
     */
    private static void control(GCanvas c) {
        int top = BATTLEMENTS - 3;
        for (int u = -13; u <= 13; u++) for (int v = -8; v <= 8; v++) for (int y = W; y <= top; y++) {
            boolean lid = Math.abs(u) <= 3 && Math.abs(v) <= 3;
            if (y > W) c.e(u, y, v);
            else c.b(u, y, v, lid ? Math.max(Math.abs(u), Math.abs(v)) == 3 ? "polished_blackstone_bricks" : u == 0 || v == 0 ? "waxed_oxidized_cut_copper" : "waxed_oxidized_copper_grate" : "@floor");
        }
        // the bay over the road: outer wall with bars, inner wall with the open embrasures of the windows
        for (int u = -11; u <= 11; u++) for (int v = 9; v <= 15; v++) {
            int au = Math.abs(u);
            boolean front = v >= 14, side = au >= 10, shell = v == 15 || au == 11, hole = v == 12 && au <= 8 && u % 4 != 0;
            c.b(u, W - 1, v, v < 12 ? "@wall" : hole ? "minecraft:air" : "polished_blackstone_bricks");
            c.b(u, W, v, hole ? "waxed_oxidized_copper_grate" : v == 12 || v == DESK_V || front ? "polished_blackstone_bricks" : "@floor");
            for (int y = W + 1; y <= W + 8; y++) {
                int k = y - W, window = front && au < 10 ? lancet(u, k) : side && v >= 11 && v <= 13 ? lancet(v - 12, k) : 0;
                boolean wall = front || side && v >= 10 || au == 11;
                if (window != 0) pane(c, u, y, v, window, front ? 1 : 0, shell);
                else c.b(u, y, v, !wall ? "minecraft:air" : k == 1 || k == 8 ? "polished_tuff" : k == 7 && shell ? "chiseled_deepslate" : shell && (au == 11 || au == 8 || au == 2) ? "polished_blackstone_bricks" : "@wall");
            }
            c.b(u, W + 9, v, "@floor");
            if (v > 11) c.b(u, W + 10, v, shell ? "polished_blackstone_brick_slab[type=bottom]" : "@wall");
        }
        // beams under the ceiling of the bay, and a lantern on every second one
        for (int u = -8; u <= 8; u += 4) {
            c.beam(u, W + 8, 9, u, W + 8, 13, "stripped_dark_oak_log");
            if (u % 8 == 0) c.lamp(u, W + 7, 11, false, true);
        }
        // corbels under the bay
        for (int s = -1; s <= 1; s += 2) for (int k = 0; k <= 3; k++) for (int v = 12; v <= 14 - k; v++) c.b(10 * s, W - 2 - k, v, "polished_blackstone_bricks");
        // the back wall has the same barred windows, over the yard
        for (int u = -11; u <= 11; u++) for (int y = W + 1; y <= W + 8; y++) for (int v = -11; v <= -9; v++) {
            int k = y - W, window = Math.abs(u) < 10 ? lancet(u, k) : 0;
            if (window != 0) pane(c, u, y, v, window, 1, v == -11);
            else c.b(u, y, v, k == 1 || k == 8 ? "polished_tuff" : Math.floorMod(u, 5) == 2 && v < -9 ? "polished_blackstone_bricks" : "@wall");
        }
        // the desk
        String[] label = {"DRAWBRIDGE", "OUTER|PORTCULLIS", "INNER|PORTCULLIS", "GREAT DOOR", "REAR GATE|PORTCULLIS", "TRAP|arrows from|above", "TRAP|arrows from|the sides"};
        for (int k = 0; k < label.length; k++) {
            int u = DESK_U + 3 * k;
            c.b(u, W + 1, DESK_V, k < PARTS ? "waxed_cut_copper" : "redstone_lamp[lit=false]");
            c.b(u, W + 2, DESK_V, k < PARTS ? "lever[face=floor,facing=" + c.dir(0) + ",powered=false]" : "polished_blackstone_button[face=floor,facing=" + c.dir(0) + ",powered=false]");
            c.sign(u, W + 1, DESK_V - 1, 2, label[k]);
            if (k > 0) for (int o = 1; o <= 2; o++) c.b(u - o, W + 1, DESK_V, "dark_oak_slab[type=top]");
        }
        // the windlasses at both ends of the room: drums of oak with chains that go down into the walls
        for (int s = -1; s <= 1; s += 2) {
            c.beam(10 * s, W + 3, 4, 10 * s, W + 3, 7, "stripped_dark_oak_log");
            for (int v = 3; v <= 8; v += 5) for (int y = 1; y <= 3; y++) c.b(10 * s, W + y, v, "polished_blackstone_brick_wall");
            for (int v = 5; v <= 6; v++) c.chain(10 * s, W + 1, W + 2, v);
            c.rack(5 * s, W + 3, -8, 0, "crossbow,arrow,bow");
            c.rack(9 * s, W + 3, -8, 0, "iron_sword,shield,iron_spear");
            for (int u = 5; u <= 9; u += 4) c.b(s * u, W + 3, -9, "polished_blackstone_bricks");
            c.b(12 * s, W + 1, -6, "barrel[facing=up,open=false]#loot/barrel");
            c.b(12 * s, W + 1, -5, "barrel[facing=up,open=false]#plain");
            c.stair(6 * s, W + 1, 7, "dark_oak_planks", 2, false);
            c.b(12 * s, W + 1, 7, "bell[attachment=floor,facing=" + c.dir(0) + ",powered=false]");
            for (int v = -6; v <= 6; v += 6) {
                c.chain(6 * s, top - 2, top, v);
                c.lamp(6 * s, top - 3, v, false, true);
                c.chain(11 * s, top - 2, top, v);
                c.lamp(11 * s, top - 3, v, false, true);
            }
        }
        c.box(-2, W + 1, -7, 2, W + 1, -6, "dark_oak_slab[type=top]");
        c.b(0, W + 2, -6, "candle[candles=3,lit=true]");
        c.b(-2, W + 2, -7, "potted_blue_orchid");
        c.chest(4, W + 1, -7, 0, "watch");
        c.being(5, W + 1, 0, "city_guard");
    }

    // ---- the garrison towers ----

    /**
     * One of the twin towers: 35 blocks across, bastion below and pillar of the cavern above. A guard room, a mess, the armory, two
     * floors of bunks, the way to the battlements and the fighting deck lie round the stair, which is level with each of them.
     */
    private static void tower(GCanvas c, int cu, int s) {
        double R = 17, core = 5.4;
        int low = 400;
        for (int u = -17; u <= 17; u++) for (int v = -17; v <= 17; v++) if (Math.hypot(u, v) <= 17) low = Math.min(low, c.roof(cu + u, v));
        int top = Math.max(DECK + 5, low - 6);
        // the stair is level with the floors on the side of the passage, where the doors to the control room and the battlements are
        double turn = s > 0 ? 0.5 : 0;
        for (int u = -25; u <= 25; u++) for (int v = -25; v <= 25; v++) {
            double d = Math.hypot(u, v), a = Math.atan2(v, u);
            if (d > 24.5) continue;
            int roof = c.roof(cu + u, v);
            boolean reached = false;
            double f = a * 8 / Math.PI, rib = Math.abs(f - Math.rint(f)) * d;
            if (d > R - 2 && d <= R - 1) for (int y = GWall.p0(c); y < -6; y++) c.b(cu + u, y, v, "reinforced_deepslate");
            for (int y = -6; y <= Math.max(roof, top + 1); y++) {
                double out = R + 4 * Math.max(0, 1 - Math.max(0, y) / 18.0) + (rib < 1.4 && y < DECK - 4 ? 1.3 : 0) + (y > DECK + 6 ? GWall.flare(roof - y) + 1.6 * (c.p.n2((c.x(cu + u, v) + y) / 4.0, (c.z(cu + u, v) - y) / 4.0, 151) - 0.5) : 0);
                if (d > out) continue;
                // never into the passage, its frame or the control room
                if (Math.abs(cu + u) <= 9 && y >= 1 && y < 30 || Math.abs(cu + u) <= 7 || Math.abs(cu + u) <= 13 && Math.abs(v) <= 11 && y >= 1 && y <= BATTLEMENTS) continue;
                reached = y >= roof - 1;
                int storey = y - GWall.storey(y);
                boolean shell = d > R - 3, wallCore = d > core && d <= core + 1.3;
                if (!shell && y > 0 && y <= top) {
                    boolean way = storey >= 1 && storey <= 3 && GWall.landing(u, v, turn) && y < top - 3;
                    if (wallCore && !way) c.b(cu + u, y, v, storey == 0 ? "polished_tuff" : "@wall");
                    else if (d > core && storey == 0 && y < top - 4 && y != W) c.b(cu + u, y, v, "@floor");
                    else c.e(cu + u, y, v);
                    continue;
                }
                boolean door = v < 0 && y >= 1 && GCanvas.arch(u, y - 1, 1.6, 3);
                boolean pass = y > W && y < W + 7 && GCanvas.arch(v, y - W - 1, 1.4, 2);
                boolean rear = v < 0 && y > W && y < W + 7 && GCanvas.arch(u, y - W - 1, 1.4, 2);
                boolean deck = y > DECK && y < DECK + 6 && GCanvas.arch(u, y - DECK - 1, 1.1, 2);
                boolean roofway = u * s < 0 && y > BATTLEMENTS && y < BATTLEMENTS + 6 && GCanvas.arch(v, y - BATTLEMENTS - 1, 1.4, 2);
                double slit = a * 6 / Math.PI + 0.5;
                boolean window = y > 8 && y < Math.min(top - 2, roof - 4) && storey >= 3 && storey <= 6 && Math.abs(slit - Math.rint(slit)) < 0.06;
                if (y <= top && (door || pass || rear || deck || roofway)) c.e(cu + u, y, v);
                else if (window) {
                    c.b(cu + u, y, v, d > R - 1.6 ? (v < 0 ? "orange_stained_glass" : "light_blue_stained_glass") : v < 0 ? "shroomlight" : "sea_lantern");
                } else c.b(cu + u, y, v, y == 0 ? "@floor" : y < 0 || y <= DECK && d > R - 2 && d <= R - 1 ? "reinforced_deepslate" : y > top + 1 && d > R - 1 ? "@wild" : rib < 1.4 && y < DECK - 4 && d > R - 1 ? "polished_blackstone_bricks" : y % 24 == 23 ? "polished_tuff" : y % 24 == 22 ? "chiseled_deepslate" : "@wall");
            }
            if (reached) c.up(c.x(cu + u, v), c.y(Math.max(roof, top + 1)), c.z(cu + u, v), "deepslate");
        }
        int last = DECK + (top - 6 - DECK) / 8 * 8;
        c.ring(cu, 1, top - 1, 0, -1, 1.1, "polished_blackstone_bricks");
        GWall.stairwell(c, cu, core, last, turn);
        GWall.landing(c, cu, 0, core, W, turn);
        // the walkway level is one open floor round the stair: here the ways from the wall, the control room and the inner yard meet
        c.ring(cu, W, W, 0, core, R - 3, "@floor");
        c.ring(cu, W - 1, W - 1, 0, core + 1.3, R - 3, "deepslate_bricks");
        // the wall round the stair stands on that floor like on every other one, with its doorway where the stair is level
        c.ring(cu, W + 1, W + 5, 0, core + 1.3, R - 3, "minecraft:air");
        GWall.landing(c, cu, 0, core, DECK, turn);
        if (last > DECK) GWall.landing(c, cu, 0, core, last, turn);
        GWall.shifted(c, cu, 0, k -> {
            double in = core + 1.3, out = R - 3;
            for (int y = 0; y < top - 5; y = GWall.storey(y + 10)) {
                int h = Math.min(y == 0 ? 10 : 8, top + 1 - y), way = -s;
                java.util.function.BiPredicate<Integer, Integer> free = (u, v) -> !(u * way > 0 && Math.abs(v) <= 2 || v < 0 && Math.abs(u) <= 2);
                switch (y) {
                    case 0 -> GWall.quarters(k, y, in, out, GWall.GUARD, h, s + 1, free);
                    case 10, BATTLEMENTS -> GWall.quarters(k, y, in, out, y == 10 ? 2 : 3, h, s + 1, free);
                    case 18 -> armory(k, y, h);
                    case 26, 42 -> bunks(k, y, in, out, h, y == 26 ? "red" : "blue");
                    case W -> {
                        for (int a = 0; a < 8; a++) {
                            int u = (int) Math.round(Math.cos((a + 0.5) * Math.PI / 4) * 10.5), v = (int) Math.round(Math.sin((a + 0.5) * Math.PI / 4) * 10.5);
                            k.chain(u, y + 6, y + 7, v);
                            k.lamp(u, y + 5, v, false, true);
                        }
                    }
                    case DECK -> GWall.quarters(k, y, in, out, 4, h, s + 1, (u, v) -> Math.abs(u) > 2 && free.test(u, v));
                    default -> bunks(k, y, in, out, h, "green");
                }
            }
            GWall.fighting(k, R, DECK, 14);
        });
    }

    /** Double chests in straight rows on both sides of the stair, each row for one kind of thing, with what is in them on the wall above. */
    static void armory(GCanvas c, int y, int h) {
        String[] loot = {"armory_bows", "armory_swords", "armory_armor", "armory_food"};
        String[] show = {"bow,arrow,crossbow", "iron_sword,iron_axe,iron_sword", "iron_helmet,iron_chestplate,iron_boots", "cooked_beef,bread,cooked_porkchop"};
        String[] name = {"BOWS|and arrows", "SWORDS|and axes", "ARMOR", "FOOD"};
        for (int s = -1; s <= 1; s += 2) {
            for (int u = -8; u <= 8; u++) for (int k = 1; k <= 3; k++) c.b(u, y + k, 10 * s, k == 3 ? u % 4 == 0 ? "lantern[hanging=false]" : "polished_blackstone_brick_slab[type=bottom]" : "polished_blackstone_bricks");
            for (int side = 0; side < 2; side++) {
                int v = side == 0 ? 9 * s : 11 * s, faces = side == 0 == s > 0 ? 2 : 0, n = side == 0 ? 4 : 3, kind = (s > 0 ? 0 : 2) + side;
                for (int k = 0; k < n; k++) {
                    int u = k * 3 - (n == 4 ? 5 : 4), left = faces == 2 ? u + 1 : u;
                    // the left half is the one from which the other lies clockwise
                    c.chest2(faces == 2 ? left : u, y + 1, v, faces, loot[kind]);
                    c.rack(u + (k & 1), y + 2, v, faces, show[kind]);
                }
                c.sign(n == 4 ? 0 + (side == 0 ? 6 : 5) + 1 : 6, y + 2, v, faces, name[kind]);
            }
        }
        for (int s = -1; s <= 1; s += 2) {
            for (int t = -1; t <= 1; t += 2) {
                c.being(12 * s, y + 1, 4 * t, "stand:iron:" + c.yaw(s > 0 ? 3 : 1));
                c.chain(11 * s, y + h - 2, y + h - 1, 3 * t);
                c.lamp(11 * s, y + h - 3, 3 * t, false, true);
                c.lamp(5 * s, y + h - 1, 9 * t, false, true);
            }
        }
    }

    /** Bunk beds in rows on both sides of the stair, with a barrel and a light between every two. */
    static void bunks(GCanvas c, int y, double in, double out, int h, String colour) {
        for (int s = -1; s <= 1; s += 2) for (int u = -12; u <= 12; u += 2) {
            boolean outer = Math.hypot(Math.abs(u) + 0.5, 12.5) < out, far = Math.hypot(Math.abs(u) + 0.5, 9.5) < out;
            // heads to the wall where the room is deep, along the sides elsewhere
            int head = outer ? 12 : far ? 9 : 6;
            if (!outer && !far && Math.hypot(Math.abs(u) + 0.5, 6.5) >= out) continue;
            c.bunk(u, y + 1, (head - 1) * s, s > 0 ? 0 : 2, colour);
            if (u % 4 == 0) {
                c.b(u + 1, y + 1, head * s, "barrel[facing=up,open=false]#" + (u % 8 == 0 ? "loot/barrel" : "plain"));
                c.b(u + 1, y + 2, head * s, "candle[candles=2,lit=true]");
            }
        }
        for (int s = -1; s <= 1; s += 2) for (int t = -1; t <= 1; t += 2) {
            c.lamp(4 * s, y + h - 1, 9 * t, false, true);
            c.lamp(11 * s, y + h - 1, 2 * t, false, true);
        }
    }

    // ---- the second gate ----

    /**
     * The inner gate and the yard before it: whoever forces the great gate stands between walls as high as the ring wall, under
     * walkways on both sides, before a second passage. Same origin as the great gate.
     */
    static void inner(GCanvas c) {
        for (int s = -1; s <= 1; s += 2) for (int v = -INNER; v <= -14; v++) for (int o = -3; o <= 3; o++) {
            int u = s * (27 + o), k = Math.floorMod(v, 8);
            if (Math.hypot(27 + o - TOWER_U, v) < 17) continue;
            boolean pier = k < 2;
            c.leg(u, 0, v, "@rough");
            for (int y = 0; y <= W; y++) {
                boolean slit = !pier && k == 5 && (o == -3 || o == 3) && (y > 7 && y < 12 || y > 19 && y < 24);
                boolean niche = !pier && o == -3 && y > 3 && y < 28 && GCanvas.arch(k - 4.5, y - 4, 2.6, 18);
                boolean flood = !pier && o == -2 && (k == 4 || k == 5) && (y >= 6 && y <= 9 || y >= 16 && y <= 19);
                if (niche && !slit) continue;
                c.b(u, y, v, slit || flood ? "shroomlight" : y == W ? "@floor" : y == 16 || y == 31 ? "polished_tuff" : y < 4 ? "@rough" : "@wall");
            }
            for (int y = 1; y <= 4; y++) c.e(u, W + y, v);
            if (Math.abs(o) == 3) {
                c.b(u, W + 1, v, "deepslate_bricks");
                if (o == -3 && k % 4 < 2) c.b(u, W + 2, v, "deepslate_bricks");
                if (k % 4 == 0) c.lamp(u, W + (o == -3 ? 3 : 2), v, false, false);
            }
        }
        // the yard: paving with lights let into it and tall lamps, so that nobody crosses it in the dark
        for (int v = -INNER + 6; v <= -14; v++) for (int u = -23; u <= 23; u++) {
            boolean inlay = Math.floorMod(v, 6) == 2 && (Math.abs(u) == 12 || Math.abs(u) == 20);
            if (Math.abs(u) > 10 || inlay) c.b(u, 0, v, inlay ? "ochre_froglight[axis=y]" : (Math.floorDiv(u, 4) + Math.floorDiv(v, 4) & 1) == 0 ? "polished_deepslate" : "@floor");
        }
        for (int s = -1; s <= 1; s += 2) for (int v = -46; v <= -24; v += 11) {
            for (int y = 1; y <= 9; y++) c.b(15 * s, y, v, y == 1 ? "chiseled_polished_blackstone" : "polished_blackstone_brick_wall");
            c.box(15 * s - 1, 10, v, 15 * s + 1, 10, v, "waxed_cut_copper");
            c.b(15 * s, 11, v, "shroomlight");
            for (int o = -1; o <= 1; o += 2) c.lamp(15 * s + o, 9, v, false, true);
        }
        int H = 50, roof = 42;
        for (int u = -31; u <= 31; u++) for (int v = -INNER - 11; v <= -INNER + 9; v++) {
            int w = v + INNER + 1, au = Math.abs(u);
            double d = Math.hypot(au - 20, w);
            boolean tower = d <= 9.4, body = au <= 20 && Math.abs(w) <= 6, wing = au > 20 && Math.abs(w) <= 4;
            if (!tower && !body && !wing) continue;
            c.leg(u, 0, v, "@rough");
            int h = tower ? H : wing ? W : roof;
            for (int y = 0; y <= h; y++) {
                boolean way = y > 0 && GCanvas.arch(u, y - 1, 7, 12);
                boolean frame = !way && y > 0 && GCanvas.arch(u, y - 1, 9, 12) && Math.abs(w) == 6;
                boolean hall = !tower && body && y > W && y < roof - 1 && Math.abs(w) <= 4;
                boolean inside = tower && d < 6.8 && y > 0 && y < h && y != W && !(au < 11 && y < 26);
                // through at the walkway level, and out of the towers onto the roof over the passage
                boolean pass = y > W && y < W + 5 && Math.abs(w) <= 1 && au > 8 || tower && y > roof && y < roof + 5 && Math.abs(w) <= 1 && au < 20;
                if (way || hall || inside || pass) {
                    c.e(u, y, v);
                    continue;
                }
                boolean slit = tower && y % 12 >= 4 && y % 12 <= 7 && (Math.abs(au - 20) < 1) && d > 7;
                boolean flood = body && !tower && Math.abs(w) == 6 && (au == 10 && y > 2 && y < 26 && y % 6 >= 2 || y >= 23 && y <= 24 && au % 3 == 1);
                int window = body && !tower && Math.abs(w) >= 5 ? lancet(u, y - W) : 0;
                if (window != 0) pane(c, u, y, v, window, 1, Math.abs(w) == 6);
                else c.b(u, y, v, y == 0 ? "@floor" : flood ? "shroomlight" : frame ? "polished_blackstone_bricks" : slit ? "shroomlight" : y == W ? "@floor" : y == 31 || y == h - 1 ? "polished_tuff" : y % 16 == 14 && tower ? "chiseled_deepslate" : "@wall");
            }
            boolean rim = tower ? d > 8.2 : body && Math.abs(w) == 6 || wing && (Math.abs(w) == 4 && !(w > 0 && au >= 25 && au <= 29) || au == 31 && Math.abs(w) > 1);
            for (int y = h + 1; y <= h + 4; y++) if (!(tower && y > h) || d <= 9.4) c.e(u, y, v);
            if (rim) {
                c.b(u, h + 1, v, "deepslate_bricks");
                if ((u + v & 3) < 2) c.b(u, h + 2, v, "polished_blackstone_brick_slab[type=bottom]");
                else if ((u + v & 7) == 2) c.lamp(u, h + 2, v, false, false);
            }
        }
        for (int s = -1; s <= 1; s += 2) {
            int tu = s * 20, tv = -INNER - 1;
            // level with the walkway and the roof on the side of the passage
            double turn = s > 0 ? 0.5 : 0;
            for (int y = 1; y <= 4; y++) for (int o = -1; o <= 1; o++) for (int k = 6; k <= 10; k++) c.e(tu + o, y, tv - k);
            c.ring(tu, 1, H - 1, tv, -1, 1.1, "polished_blackstone_bricks");
            c.spiral(tu, tv, 1.1, 5, 0, W, W / 4.0, turn, "polished_tuff");
            c.ring(tu, W, W, tv, 5, 6.8, "@floor");
            GWall.landing(c, tu, tv, 6.8, W, turn);
            c.spiral(tu, tv, 1.1, 5, W, H, 8, turn, "polished_tuff");
            c.ring(tu, roof, roof, tv, 5, 6.8, "@floor");
            GWall.sector(c, tu, tv, 1.1, 6.8, H, turn, 0.52);
            c.ring(tu, H, H, tv, 5, 7, "@floor");
            for (int y = 9; y < H - 3; y += 9) if (Math.abs(y - W) > 3) {
                c.b(tu, y + 1, tv + 2, "polished_blackstone_brick_slab[type=top]");
                c.lamp(tu, y, tv + 2, false, true);
            }
            for (int o = 0; o < 4; o++) {
                int bu = tu + (o < 2 ? 5 : -5), bv = tv + (o % 2 == 0 ? 6 : -6);
                c.b(bu, H, bv, "polished_blackstone_bricks");
                c.b(bu, H + 1, bv, "chiseled_polished_blackstone");
                c.soulFire(bu, H + 2, bv);
            }
            GWall.standard(c, tu, 44, tv + 10, 1, s > 0);
            c.b(9 * s, 1, -INNER + 7, "polished_blackstone_brick_wall");
            c.lamp(9 * s, 2, -INNER + 7, false, false);
            // open leaves on the side of the kingdom, folded back
            for (int v = -INNER - 14; v <= -INNER - 8; v++) for (int y = 1; y <= 14; y++) c.b(9 * s, y, v, y % 5 == 0 ? "waxed_oxidized_cut_copper" : "dark_oak_planks");
            for (int v = -5; v <= 5; v += 5) {
                c.b(7 * s, 11, tv + v, "polished_blackstone_brick_wall");
                c.lamp(7 * s, 10, tv + v, false, true);
            }
        }
        still(c, LAST);
        for (int s = -1; s <= 1; s += 2) turret(c, s);
        // a guard hall over the passage, open to both walkways, and its fighting roof
        for (int s = -1; s <= 1; s += 2) {
            c.lamp(s * 4, roof - 2, -INNER - 1, false, true);
            c.lamp(s * 8, roof - 2, -INNER - 1, false, true);
            c.b(s * 7, W + 1, -INNER + 3, "polished_blackstone");
            c.rack(s * 7, W + 2, -INNER + 3, 2, "iron_sword,iron_spear,crossbow");
            c.b(s * 7, W + 1, -INNER - 5, "polished_blackstone");
            c.rack(s * 7, W + 2, -INNER - 5, 0, "bow,arrow,shield");
        }
        c.box(-2, W + 1, -INNER + 1, 2, W + 1, -INNER + 1, "dark_oak_slab[type=top]");
        c.b(0, W + 2, -INNER + 1, "candle[candles=3,lit=true]");
        c.chest(0, W + 1, -INNER - 5, 0, "watch");
    }

    /** Middle of the stair turrets beside the rear gate. */
    static final int TURRET_U = 37;

    /**
     * A stair turret at the outer end of the rear gate: the door of the gate's tower leads across the end of the walkway into it,
     * and its stair goes down to a door at the ground on the side of the kingdom.
     */
    private static void turret(GCanvas c, int s) {
        int cu = s * TURRET_U, cv = -INNER - 1, top = W + 7;
        double R = 6.3, well = 4.3;
        for (int u = -8; u <= 8; u++) for (int v = -8; v <= 8; v++) {
            double d = Math.hypot(u, v), f = Math.atan2(v, u) * 4 / Math.PI;
            boolean rib = Math.abs(f - Math.rint(f)) * d < 0.9, inWing = Math.abs(cu + u) <= 31;
            if (d > R + 1.3 || inWing) continue;
            if (d <= R) c.leg(cu + u, 0, cv + v, "@rough");
            for (int y = 0; y <= top; y++) {
                boolean corbel = y >= top - 1;
                if (d > R + (corbel ? 1.3 : y < 5 ? 0.7 : 0)) continue;
                boolean below = v < 0 && y >= 1 && GCanvas.arch(u, y - 1, 1.4, 2), above = u * s < 0 && y > W && GCanvas.arch(v, y - W - 1, 1.4, 2);
                if (y > 0 && y < top && (d <= well || below || above)) {
                    c.e(cu + u, y, cv + v);
                    continue;
                }
                // narrow slits with a light in the back of them
                boolean slit = d > well && Math.abs(v) < 0.5 && u * s > 0 && y % 9 >= 4 && y % 9 <= 6 && y < W - 1;
                c.b(cu + u, y, cv + v, y == 0 || y == top ? "@floor" : slit ? d > R - 1 ? "iron_bars" : "shroomlight" : y == 16 || y == 31 || corbel ? "polished_tuff" : rib && d > R - 1 ? "polished_blackstone_bricks" : y < 5 ? "@rough" : "@wall");
            }
            if (d > R - 0.1) {
                c.b(cu + u, top + 1, cv + v, "deepslate_bricks");
                if (rib) {
                    c.b(cu + u, top + 2, cv + v, "deepslate_bricks");
                    c.b(cu + u, top + 3, cv + v, "polished_blackstone_brick_slab[type=bottom]");
                }
            }
        }
        // from the door at the ground (behind) up to the one at the walkway (toward the gate), level with both
        double foot = 0.75, turns = s > 0 ? 3.75 : 4.25;
        c.ring(cu, 1, top - 1, cv, -1, 1.1, "polished_blackstone_bricks");
        c.spiral(cu, cv, 1.1, well, 0, W, W / turns, foot, "polished_tuff");
        GWall.landing(c, cu, cv, well, W, s > 0 ? 0.5 : 0);
        for (int v = -1; v <= 1; v++) for (int u = 31; u <= 33; u++) {
            c.b(s * u, W, cv + v, "@floor");
            for (int y = 1; y <= 3; y++) c.e(s * u, W + y, cv + v);
        }
        c.lamp(cu, top - 1, cv + 2, false, true);
        c.lamp(cu, top - 1, cv - 2, false, true);
        for (int o = -1; o <= 1; o += 2) c.lamp(cu + 2 * o, 5, cv - 7, false, false);
        for (int o = -1; o <= 1; o += 2) c.b(cu + 2 * o, 4, cv - 7, "polished_blackstone_brick_wall");
        GWall.bowl(c, cu, top + 3, cv, 3.2, 4);
        c.ring(cu, top + 1, top + 2, cv, -1, 1.5, "@black");
    }

    // ---- the bridge ----

    /** Height of the wheels over which the chains of the drawbridge run. */
    static final int WHEEL = 26;

    /** The way over the moat: the drawbridge from the foot of the gate to the other bank, and the paved head of the road there. */
    private static void bridge(GCanvas c) {
        int end = HINGE + SPAN, far = end + 12;
        // the sill: the gate's floor runs on to the hinge, and below it the wall goes straight down into the lava
        for (int v = 10; v <= HINGE; v++) for (int u = -11; u <= 11; u++) {
            c.leg(u, -6, v, "@wall");
            for (int y = -6; y < 0; y++) c.b(u, y, v, "@wall");
            c.b(u, 0, v, "@floor");
        }
        for (int v = HINGE + 1; v <= end; v++) for (int u = -8; u <= 8; u++) for (int y = 0; y <= 5; y++) c.e(u, y, v);
        for (int v = end + 1; v <= far; v++) for (int u = -10; u <= 10; u++) {
            int au = Math.abs(u);
            c.leg(u, 0, v, "@wall");
            c.b(u, 0, v, au == 10 || v == end + 1 ? "polished_blackstone_bricks" : au == 9 ? "waxed_weathered_cut_copper" : au == 8 && v % 5 == 0 ? "ochre_froglight[axis=y]" : "@floor");
            for (int y = 1; y <= 5; y++) c.e(u, y, v);
            if (au < 10) continue;
            boolean post = (v - end) % 5 == 1;
            c.b(u, 1, v, post ? "chiseled_polished_blackstone" : "polished_blackstone_brick_wall");
            if (post) c.lamp(u, 2, v, false, false);
        }
        for (int s = -1; s <= 1; s += 2) {
            // jambs beside the raised bridge, flush with it and with the towers, so that nobody slips past
            for (int u = 8; u <= 12; u++) for (int v = 12; v <= HINGE + 1; v++) {
                if (u == 8 && v > 12) continue;
                c.leg(s * u, -6, v, "@wall");
                for (int y = -6; y <= WHEEL + 3; y++) c.b(s * u, y, v, y % 6 == 5 ? "polished_tuff" : u == 10 && v == HINGE + 1 && y > 0 && y % 6 == 2 ? "shroomlight" : "polished_blackstone_bricks");
            }
            for (int y = WHEEL - 1; y <= WHEEL + 1; y++) for (int v = HINGE; v <= HINGE + 2; v++) c.b(9 * s, y, v, y == WHEEL && v == HINGE + 1 ? "waxed_chiseled_copper" : "waxed_oxidized_cut_copper");
            for (int v : new int[]{end + 3, far}) {
                for (int y = 0; y <= 4; y++) c.ring(s * 15, y, y, v, -1, y == 0 ? 3.4 : 2.2, "@black");
                for (int u = -3; u <= 3; u++) for (int o = -3; o <= 3; o++) if (Math.hypot(u, o) <= 3.4) c.leg(s * 15 + u, 0, v + o, "@rough");
                GWall.bowl(c, s * 15, 5, v, 3.4, 4);
            }
        }
    }

    /** The kingdom's sun above the arch on both faces, in copper and glowing glass, below the windows of the control room. */
    private static void sun(GCanvas c) {
        for (int f = -12; f <= 12; f += 24) for (int u = -6; u <= 6; u++) for (int y = 25; y <= 32; y++) {
            double dy = y - 28.5, r = Math.hypot(u, dy), ray = Math.abs(Math.sin(Math.atan2(dy, u) * 6));
            String m = r <= 1.3 ? "sea_lantern" : r <= 2.2 ? "gold_block" : r <= 3 ? "waxed_copper_block" : r < 6.4 - 2.6 * ray && r > 3.4 ? "waxed_cut_copper" : null;
            if (m != null) c.b(u, y, f, m);
        }
    }
}
