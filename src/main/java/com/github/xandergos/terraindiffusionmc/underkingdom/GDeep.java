package com.github.xandergos.terraindiffusionmc.underkingdom;

/**
 * What is under the kingdom besides the forge and the dungeon: the tombs of the kings, the cargo lift, the water hall below
 * the cistern, the assassins' den. It also keeps the list of everything underground that has to be hidden: around each of
 * those rooms {@link GGround} fills the natural caves with uneven rock, so nobody who walks the second cave layer meets a wall.
 */
final class GDeep {
    /** The lift in the forge's frame: right of the stair, at the end of a passage from the hall. */
    static final int LIFT_U = 30;

    static int liftV(GPlan p) {
        return GForge.head(p) - 4;
    }

    private GDeep() {
    }

    /** Asks for natural rock around a room, given in the plan's local coordinates turned by {@code rot} round (cu, cv). */
    static void hide(GPlan p, int cu, int cv, int rot, int u0, int v0, int u1, int v1, int y0, int y1) {
        GPart a = GPart.local(p, "", cu, cv, rot, u0, v0, u1, v1, false, null);
        p.hidden.add(new double[]{a.x0, a.z0, a.x1, a.z1, y0, y1, 0});
    }

    private static void hideForge(GPlan p, int u0, int v0, int u1, int v1, int y0, int y1) {
        int x = p.cx - GPlan.FORGE_WEST, z = p.cz;
        hide(p, p.u(x, z), p.v(x, z), p.west(), u0, v0, u1, v1, p.forgeFloor + y0, p.forgeFloor + y1);
    }

    static void layout(GPlan p) {
        if (p.lower()) {
            int fx = p.cx - GPlan.FORGE_WEST, r = GPlan.FORGE_R + 4, D = -p.forgeFloor, low = p.dungeonFloor(p.levels - 1) - p.forgeFloor, level = GForge.level(p), liftV = liftV(p);
            p.hidden.add(new double[]{fx, p.cz, fx, p.cz, p.forgeFloor - 3, -14, r});
            hideForge(p, -52, -52, 52, 52, low - 1, -2);
            // the stair, in slices that follow it up
            for (int v = GPlan.FORGE_R; v < GForge.head(p) - 12; v += 12) hideForge(p, -8, v, 8, v + 12, GForge.step(v, level) - 3, Math.min(D - 6, GForge.step(v + 12, level) + 13));
            int from = p.dungeonFloor(p.levels - 1), to = p.quarryFloor, fu = p.u(fx, p.cz), fv = p.v(fx, p.cz);
            hide(p, 0, 0, 0, fu - 4, GPlan.QUARRY_V - 4, fu + 4, fv - 52, Math.min(from, to) - 2, Math.max(from, to) + 6);
            hide(p, 0, 0, 0, GPlan.QUARRY_U + GPlan.QUARRY_R, GPlan.QUARRY_V - 4, fu + 4, GPlan.QUARRY_V + 4, to - 2, to + 6);
            // lift and its passage
            GForge.part(p, "forge lift", LIFT_U - 8, liftV - 9, LIFT_U + 8, liftV + 12, true, c -> lift(c, D, liftV));
            GForge.part(p, "lift passage", LIFT_U - 10, 36, LIFT_U + 10, liftV - 5, false, c -> passage(c, liftV));
            hideForge(p, LIFT_U - 7, liftV - 7, LIFT_U + 7, liftV + 7, -2, D - 5);
            hideForge(p, LIFT_U - 5, 50, LIFT_U + 5, liftV, -2, 9);
            hideForge(p, LIFT_U - 10, liftV - HALL - 3, LIFT_U + 10, liftV - 5, -2, 13);
            int fr = p.west(), lu = fu + GPlan.DX[0] + GMason.r(fr, LIFT_U, liftV)[0], lv = fv + GMason.r(fr, LIFT_U, liftV)[1];
            p.lifts.add(new int[]{p.x(lu, lv), p.z(lu, lv), 0, p.forgeFloor, 3});
            tombs(p, low);
        }
        int floor = p.dig(18);
        if (floor <= -16) {
            int u = GAqueduct.start(p) - 10;
            // level ground before the door of its stair, wherever the land rises
            p.add(GPart.local(p, "water hall yard", u, GAqueduct.SIDE + 24, 0, 9, 10, true, c -> {
                for (int a = -4; a <= 4; a++) for (int b = 1; b <= 10; b++) c.b(a, 0, b, "@yard");
            }));
            p.add(GPart.local(p, "water hall", u, GAqueduct.SIDE, 0, -22, -18, 22, 27, false, c -> waterHall(c, floor)));
            hide(p, u, GAqueduct.SIDE, 0, -20, -16, 20, 16, floor - 2, floor + 9);
            p.add(GPart.local(p, "assassins' den", DEN_U, DEN_V, 0, -20, -20, 20, 16, false, c -> den(c, p.dig(16))));
            hide(p, DEN_U, DEN_V, 0, -18, -18, 18, 14, p.dig(16) - 2, p.dig(16) + 7);
        }
    }

    // ---- the cargo lift ----

    /**
     * A shaft nine blocks wide between the forge yard and the level of the forge, with a cab at both ends. The cabs hang still:
     * ringing the bell in one takes whoever stands there to the other ({@link KDeeds}).
     */
    private static void lift(GCanvas c, int D, int liftV) {
        c = c.shift(LIFT_U, 0, liftV, 0);
        for (int u = -7; u <= 7; u++) for (int v = -7; v <= 7; v++) {
            int m = Math.max(Math.abs(u), Math.abs(v));
            for (int y = -3; y < D; y++) {
                if (m <= 4 && y > 0) c.e(u, y, v);
                else c.b(u, y, v, y % 12 == 6 && m >= 5 ? "waxed_cut_copper" : m == 5 && y % 12 == 0 && Math.min(Math.abs(u), Math.abs(v)) == 0 ? "shroomlight" : "@black");
            }
            for (int y = D; y <= D + 9; y++) c.b(u, y, v, y == D ? "@floor" : "minecraft:air");
        }
        for (int s = -1; s <= 1; s += 2) for (int t = -1; t <= 1; t += 2) {
            for (int y = 1; y < D + 13; y++) c.b(4 * s, y, 4 * t, y % 8 == 0 ? "waxed_copper_block" : "polished_basalt[axis=y]");
            for (int y = 7; y < D; y++) c.b(3 * s, y, 3 * t, "iron_chain[axis=y]");
            c.beam(5 * s, D + 1, 5 * t, 5 * s, D + 13, 5 * t, "stripped_dark_oak_log");
        }
        for (int[] e : new int[][]{{0, 6}, {D, 7}}) cab(c, e[0], e[1]);
        // the way out at the bottom, toward the hall
        for (int v = -9; v <= -5; v++) for (int u = -4; u <= 4; u++) for (int y = 1; y <= 9; y++) {
            if (y < 9 && Math.abs(u) < 4) c.e(u, y, v);
            else c.b(u, y, v, y == 9 ? "waxed_cut_copper" : y == 5 ? "shroomlight" : "polished_basalt[axis=y]");
        }
        // headframe: a roof of copper over the winding wheel
        for (int u = -6; u <= 6; u++) for (int v = -6; v <= 6; v++) {
            int m = Math.max(Math.abs(u), Math.abs(v));
            c.b(u, D + 14 + (6 - m), v, m == 0 ? "waxed_copper_block" : "waxed_weathered_cut_copper");
            if (m == 5 || m == 6) c.b(u, D + 13, v, "dark_oak_planks");
        }
        for (int a = 0; a < 16; a++) {
            int u = (int) Math.round(Math.cos(a * Math.PI / 8) * 2.6), y = (int) Math.round(Math.sin(a * Math.PI / 8) * 2.6);
            c.b(u, D + 12 + y, 0, "waxed_oxidized_cut_copper");
        }
        c.beam(0, D + 12, -5, 0, D + 12, 5, "stripped_dark_oak_log");
        // a grille round the top, open toward the stair house and toward the middle of the yard
        for (int u = -7; u <= 7; u++) for (int v = -7; v <= 7; v++) {
            int m = Math.max(Math.abs(u), Math.abs(v));
            if (m != 7 || u < 0 && Math.abs(v) <= 2 || v < 0 && Math.abs(u) <= 2) continue;
            boolean post = (u + v) % 4 == 0 && (Math.abs(u) == 7 && Math.abs(v) == 7 || u % 4 == 3 || v % 4 == 3);
            for (int y = 1; y <= 3; y++) c.b(u, D + y, v, post ? "polished_blackstone_bricks" : "iron_bars");
            if (post) c.lamp(u, D + 4, v, false, false);
        }
        for (int o = -3; o <= 3; o++) for (int y = 1; y <= 6; y++) if (Math.abs(o) == 3 || y == 6) {
            String m = y == 6 ? "polished_blackstone_bricks" : y == 5 ? "waxed_cut_copper" : "polished_blackstone";
            c.b(-7, D + y, o, m);
            c.b(o, D + y, -7, m);
        }
        // a bell on a post beside each gate calls the cab for whoever stands there
        for (int k = 0; k < 2; k++) {
            int u = k == 0 ? -8 : -4, v = k == 0 ? -4 : -8;
            c.b(u, D, v, "polished_blackstone");
            c.b(u, D + 1, v, "chiseled_polished_blackstone");
            c.b(u, D + 2, v, "bell[attachment=floor,facing=" + c.dir(k == 0 ? 3 : 2) + ",powered=false]");
        }
        c.sign(-8, D + 3, 3, 3, "CARGO LIFT|to the great forge|ring the bell");
        c.sign(3, D + 3, -8, 2, "CARGO LIFT|to the great forge|ring the bell");
    }

    private static void cab(GCanvas c, int y, int h) {
        for (int u = -3; u <= 3; u++) for (int v = -3; v <= 3; v++) {
            int m = Math.max(Math.abs(u), Math.abs(v));
            c.b(u, y, v, m == 3 ? "waxed_cut_copper" : "spruce_planks");
            if (m == 3 && Math.abs(u) == 3 && Math.abs(v) == 3) c.beam(u, y + 1, v, u, y + h - 1, v, "stripped_dark_oak_log");
            c.b(u, y + h, v, m == 3 ? "waxed_cut_copper" : "waxed_copper_grate");
            // railings, open on the two sides cargo moves through
            if (m == 3 && Math.abs(u) != 3 && v > 0) c.b(u, y + 1, v, "dark_oak_fence");
        }
        c.b(2, y + h - 1, 2, "lantern[hanging=true]");
        c.b(-2, y + h - 1, 2, "lantern[hanging=true]");
        c.b(2, y + 1, 1, "bell[attachment=floor,facing=" + c.dir(0) + ",powered=false]");
        c.b(-2, y + 1, 2, "barrel[facing=up,open=false]#loot/barrel");
        c.b(-1, y + 1, 2, "raw_iron_block");
        c.b(-2, y + 2, 2, "barrel[facing=up,open=false]#plain");
    }

    /** Length of the loading hall before the lower cab. */
    private static final int HALL = 20;

    /** From the lift to the forge: a wide loading hall before the cab, then a vaulted way for ore carts that opens into the forge. */
    private static void passage(GCanvas c, int liftV) {
        int end = liftV - 5, from = end - HALL;
        for (int v = 36; v <= end; v++) for (int o = -10; o <= 10; o++) for (int y = -2; y <= 12; y++) {
            int u = LIFT_U + o, ao = Math.abs(o);
            if (Math.hypot(u, v) <= GPlan.FORGE_R) continue;
            boolean room = v >= from && v < end - 2, mouth = v < GPlan.FORGE_R - 2;
            int half = room ? 8 : 4, high = room ? 10 : 7;
            // the shaft keeps its own wall
            if (v >= end - 2 && ao <= 7) continue;
            boolean in = y > 0 && ao <= half && y <= high - Math.max(0, ao - half + 2);
            if (in) c.e(u, y, v);
            else if (v >= from - 2 || ao <= 6 && y <= 9) {
                boolean lamp = y == 4 && ao == half + 1 && v % 6 == 0;
                c.b(u, y, v, y == 0 && ao <= half ? ao == half ? "waxed_cut_copper" : "polished_blackstone_bricks" : lamp ? "shroomlight" : mouth ? "polished_blackstone" : "@black");
            }
        }
        for (int v = GPlan.FORGE_R; v < end - 4; v++) {
            c.b(LIFT_U - 1, 0, v, "gravel");
            c.b(LIFT_U - 1, 1, v, "rail[shape=" + (c.axis('v') == 'z' ? "north_south" : "east_west") + "]");
        }
        for (int s = -1; s <= 1; s += 2) for (int v = from + 3; v <= end - 6; v += 5) GMason.goods(c, LIFT_U + (s > 0 ? 6 : -8), 1, v, v % 2 == 0 ? 1 : 7);
        for (int v = from + 5; v < end - 3; v += 8) for (int s = -1; s <= 1; s += 2) {
            c.chain(LIFT_U + 4 * s, 9, 10, v);
            c.lamp(LIFT_U + 4 * s, 8, v, false, true);
        }
    }

    // ---- the tombs of the kings ----

    /** Whether the rock under the dungeon is thick enough for the tombs; otherwise they lie beside its lowest level. */
    static boolean tombsBelow(GPlan p) {
        return p.lower() && p.avail + p.dungeonFloor(p.levels - 1) >= 21;
    }

    private static void tombs(GPlan p, int low) {
        if (tombsBelow(p)) {
            int floor = low - 15;
            GForge.part(p, "royal tombs", -38, -20, 38, 24, false, c -> {
                catacomb(c.shift(0, floor, 0, 0));
                c.shift(0, -floor, 0, 0);
                c.ring(30, floor + 1, low, 15, -1, 5.4, "@black");
                c.ring(30, floor + 1, low, 15, 1.3, 4.5, "minecraft:air");
                c.spiral(30, 15, 1.3, 4.5, floor, low, 7.5, 0.75, "polished_blackstone_bricks");
                c.ring(30, floor + 1, low + 3, 15, -1, 1.3, "polished_blackstone_bricks");
                for (int y = 1; y <= 3; y++) for (int o = -1; o <= 1; o++) for (int k = 4; k <= 6; k++) c.e(30 + o, floor + y, 15 - k);
                for (int k = 0; k < 16; k++) {
                    int u = 30 + (int) Math.round(Math.cos(k * Math.PI / 8) * 5.2), v = 15 + (int) Math.round(Math.sin(k * Math.PI / 8) * 5.2);
                    if (Math.abs(u - 30) > 1) c.b(u, low + 1, v, "polished_blackstone_brick_wall");
                }
            });
            hideForge(p, -36, -18, 36, 22, floor - 2, low);
        } else {
            // beside the lowest level, away from the quarry: through the wall of the end room
            GForge.part(p, "royal tombs", 50, -20, 132, 20, false, c -> {
                catacomb(c.shift(93, low, 0, 0));
                c.shift(-93, 0, 0, 0);
                for (int u = 50; u <= 58; u++) for (int v = 12; v <= 18; v++) for (int y = 0; y <= 5; y++) {
                    boolean in = Math.abs(v - 15) <= 1 && y > 0 && y <= 3;
                    if (in) c.e(u, y, v);
                    else if (u >= 53 && u < 57) c.b(u, y, v, "@black");
                }
            });
            hideForge(p, 53, -20, 132, 20, low - 3, low + 11);
        }
    }

    /** The chamber where the dead kings lie: a nave with a tomb for each statue on the avenue, his weapon over the lid, soul fire between them. */
    private static void catacomb(GCanvas c) {
        int H = 9;
        for (int u = -38; u <= 38; u++) for (int v = -20; v <= 20; v++) for (int y = -2; y <= H + 2; y++) {
            int au = Math.abs(u), av = Math.abs(v), k = Math.floorMod(u + 36, 9);
            boolean nave = au <= 36 && av <= 7 && y > 0 && y <= H - Math.max(0, av - 4), niche = au <= 36 && av > 7 && av <= 17 && k != 0 && k != 8 && y > 0 && GCanvas.arch(k - 4.5, y - 1, 3.6, 4) && y <= 7;
            if (nave || niche) c.e(u, y, v);
            else c.b(u, y, v, y == 0 ? av <= 1 ? "polished_blackstone" : av == 2 ? "waxed_oxidized_cut_copper" : "polished_tuff" : y > 0 && y < H && c.rnd(u, y, v, 181) < 0.025 ? "bone_block[axis=y]" : y == 8 && av == 8 ? "chiseled_tuff_bricks" : "@tuff");
        }
        String[] blade = {"iron_sword", "iron_axe", "mace", "iron_spear", "trident"};
        for (int s = -1; s <= 1; s += 2) for (int n = 0; n < 8; n++) {
            int u = -36 + n * 9 + 4;
            // the sarcophagus: feet toward the nave, the king in stone on the lid
            c.box(u - 1, 1, 10 * s, u + 2, 1, 15 * s, "polished_blackstone");
            c.box(u, 2, 10 * s, u + 1, 2, 15 * s, "chiseled_polished_blackstone");
            c.box(u, 3, 11 * s, u + 1, 3, 13 * s, "polished_tuff_slab[type=bottom]");
            c.b(u, 3, 14 * s, "gold_block");
            c.b(u + 1, 3, 14 * s, "gold_block");
            c.rack(u, 4, 17 * s, s > 0 ? 2 : 0, blade[Math.floorMod(n * 2 + (s > 0 ? 1 : 0) + (s > 0 ? 0 : 2), 5)] + ",golden_helmet");
            c.b(u, 4, 18 * s, "polished_blackstone");
            for (int o = -1; o <= 1; o += 2) c.b(u + (o > 0 ? 3 : -2), 1, 16 * s, "candle[candles=" + (1 + (n + o & 1) * 2) + ",lit=true]");
            c.b(u + 3, 1, 9 * s, "decorated_pot[facing=" + c.dir(s > 0 ? 2 : 0) + "]");
            if (n % 3 == 1) c.chest(u - 2, 1, 13 * s, 1, "dungeon");
        }
        for (int u = -27; u <= 27; u += 9) for (int s = -1; s <= 1; s += 2) {
            if (u == 0) continue;
            c.b(u, 1, 5 * s, "chiseled_polished_blackstone");
            c.soulFire(u, 2, 5 * s);
        }
        // the first king at the end of the nave, under a sun of gold
        for (int v = -4; v <= 4; v++) for (int k = 0; k < 3; k++) c.box(-36, 1, v, -34 - k * 0, 1, v, "polished_blackstone_bricks");
        c.box(-36, 2, -1, -35, 5, 1, "@stat");
        c.box(-36, 6, -1, -35, 7, 1, "@armor");
        c.b(-35, 8, 0, "gold_block");
        c.box(-34, 2, 0, -34, 5, 0, "smooth_quartz");
        for (int s = -1; s <= 1; s += 2) c.soulFire(-34, 2, 3 * s);
        for (int u = -30; u <= 30; u += 10) {
            c.chain(u, H - 2, H, 0);
            c.lamp(u, H - 3, 0, true, true);
        }
        c.b(-31, 1, 0, "lectern[facing=" + c.dir(1) + ",has_book=true]#history:tombs");
    }

    // ---- the water hall ----

    /** Under the cistern: a pillared hall half full of water, where the aqueduct's stream is stored and led on to the city. */
    private static void waterHall(GCanvas c, int floor) {
        GMason.mouth(c, 0, 22);
        GMason.cellar(c, -18, -14, 18, 14, floor, 9, "@tuff");
        GMason.wayDown(c, 0, 22, floor, 14, "@tuff");
        for (int u = -18; u <= 18; u++) for (int v = -14; v <= 14; v++) {
            boolean walk = Math.abs(u) <= 2 || Math.abs(v) >= 13 || Math.abs(u) >= 17 || Math.abs(v + 6) <= 1;
            c.b(u, floor - 1, v, walk ? "tuff_bricks" : "prismarine_bricks");
            c.b(u, floor - 2, v, "@tuff");
            c.b(u, floor, v, walk ? "polished_tuff" : "water[level=0]");
            if (!walk && Math.floorMod(u, 7) == 3 && Math.floorMod(v, 7) == 3) c.b(u, floor - 1, v, "sea_lantern");
        }
        // the pillars stand in the water
        for (int u = -14; u <= 18; u += 8) for (int v = -10; v <= 14; v += 8) {
            c.b(u, floor, v, "tuff_bricks");
            c.b(u, floor + 1, v, "waxed_oxidized_cut_copper");
        }
        // the stream from above, and the barred culvert to the city
        for (int o = -1; o <= 1; o++) {
            for (int y = 1; y <= 3; y++) c.b(-19, floor + y, o - 6, "iron_bars");
            c.b(-18, floor, o - 6, "water[level=0]");
        }
        for (int s = -1; s <= 1; s += 2) {
            c.b(17 * s, floor + 1, 0, "waxed_copper_block");
            c.b(17 * s, floor + 2, 0, "waxed_copper_trapdoor[facing=" + c.dir(0) + ",half=bottom,open=false]");
            c.barrel(17 * s, floor + 1, 3, "barrel");
        }
    }

    // ---- the assassins' den ----

    static final int DEN_U = 262, DEN_V = -332;

    /** A guild that is not on any map: under a shack in the slums, down a ladder behind the hearth. */
    private static void den(GCanvas c, int floor) {
        // the shack over it, no different from its neighbours
        for (int u = -4; u <= 4; u++) for (int v = -4; v <= 4; v++) {
            boolean shell = Math.abs(u) == 4 || Math.abs(v) == 4;
            c.leg(u, 0, v, "@rubble");
            c.b(u, 0, v, "@plank");
            for (int y = 1; y <= 4; y++) c.b(u, y, v, y == 4 ? "spruce_planks" : shell ? "@shanty" : "minecraft:air");
            if (c.rnd(u, 5, v, 95) < 0.7) c.b(u, 5, v, "spruce_slab[type=bottom]");
        }
        for (int y = 1; y <= 2; y++) c.e(0, y, 5);
        c.door(0, 1, 4, "spruce", 2);
        // where the ground lies lower than the floor: steps of rubble up to the door
        if (c.p.hall > 0) for (int u = -1; u <= 1; u++) for (int v = 5; v <= 9; v++) {
            int y = 5 - v;
            if (c.p.ground(c.p.x(DEN_U + u, DEN_V + v), c.p.z(DEN_U + u, DEN_V + v)) - c.p.F - 1 >= y) continue;
            c.leg(u, y, v, "@rubble");
            for (int k = 1; k <= 3; k++) c.e(u, y + k, v);
        }
        c.bed(-3, 1, 1, 2, "gray");
        c.barrel(3, 1, 3, "barrel");
        c.lamp(0, 3, 0, true, true);
        for (int u = -2; u <= 2; u++) for (int y = 1; y <= 3; y++) c.b(u, y, -2, u == 0 && y == 1 ? "campfire[lit=true,signal_fire=false,facing=" + c.dir(0) + "]" : "bricks");
        // behind the hearth: a gap at its side and a trapdoor under a rug
        c.b(3, 1, -2, "bookshelf");
        c.e(-3, 1, -2);
        c.e(-3, 2, -2);
        c.b(0, 0, -3, "spruce_trapdoor[facing=" + c.dir(0) + ",half=top,open=false]");
        c.b(0, 1, -3, "gray_carpet");
        for (int y = floor + 1; y < 0; y++) {
            for (int u = -1; u <= 1; u++) for (int v = -5; v <= -2; v++) c.b(u, y, v, "@rough");
            c.b(0, y, -3, "ladder[facing=" + c.dir(0) + ",waterlogged=false]");
        }
        GMason.cellar(c, -16, -16, 16, 12, floor, 5, "@black");
        for (int y = floor + 1; y <= floor + 7; y++) {
            c.b(0, y, -4, "polished_blackstone_bricks");
            c.b(0, y, -3, "ladder[facing=" + c.dir(0) + ",waterlogged=false]");
        }
        // black glass and soul light; a table with a map of the city, contracts, poisons, a training row
        for (int u = -12; u <= 12; u += 8) for (int v = -12; v <= 12; v += 8) for (int k = 0; k < 4; k++) c.lamp(u + GPlan.DX[k], floor + 4, v + GPlan.DZ[k], true, false);
        for (int u = -7; u <= -2; u++) for (int v = 4; v <= 7; v++) c.b(u, floor + 1, v, (u + v & 1) == 0 ? "black_wool" : "red_wool");
        c.b(-5, floor + 2, 5, "candle[candles=3,lit=true]");
        c.b(5, floor + 1, 6, "lectern[facing=" + c.dir(3) + ",has_book=true]#history:den");
        for (int u = 4; u <= 14; u += 2) c.b(u, floor + 1, -16, u % 4 == 0 ? "brewing_stand" : "potted_wither_rose");
        for (int v = 0; v <= 10; v += 5) {
            c.b(15, floor + 2, v, "target");
            c.b(15, floor + 1, v, "hay_block[axis=y]");
        }
        for (int v = -12; v <= 8; v += 5) {
            c.bed(-15, floor + 1, v, 2, "black");
            c.barrel(-16, floor + 1, v + 1, "barrel");
        }
        for (int u = -10; u <= 10; u += 4) if (u != -2 && u != 2) c.rack(u, floor + 3, 12, 2, u % 8 == 2 ? "iron_sword,crossbow,iron_sword" : "bow,ender_pearl,spectral_arrow");
        c.chest(8, floor + 1, 11, 2, "dungeon");
        c.chest(-8, floor + 1, 11, 2, "watch");
        c.b(12, floor + 1, 11, "crafting_table");
    }
}
