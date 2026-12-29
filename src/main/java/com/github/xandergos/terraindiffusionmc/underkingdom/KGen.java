package com.github.xandergos.terraindiffusionmc.underkingdom;

import java.util.Random;

/**
 * The Underkingdom generator: turns a measured cavern ({@link KModel}) into a city on a {@link KCanvas}. Deterministic
 * for a given model and seed. Everything adapts to the cavern: the vertical unit comes from the roof height, the city
 * radius from the open floor, the perimeter from the real walls when they are in reach, and the foundations from the
 * measured floor.
 */
public final class KGen {
    final KModel m;
    final KCanvas c;
    final Random rnd;
    final long seed;
    final int F, cx, cz;

    /** City radius, vertical unit (story height) and the floors of the palace and the wall galleries. */
    final int Rc, S, G1, G2, G3;
    /** Palace top apothem, lower tier apothem, atrium radius, plaza radius. */
    final int a3, a1, well, rp;
    /** Wall: inner face radius, thickness. */
    final int wallIn, wallT;
    final boolean lava;
    final boolean pillarMode;
    /** Canal radii, or 0 when there is no room for one. */
    int canalIn, canalOut;
    /** Natural walls within reach (no free-standing back wall needed behind the gallery). */
    boolean naturalWall;
    KDecor decor;
    KDistricts districts;
    KRoyal royal;
    /** Where the key to the royal vault is hidden, or null for the attic. */
    String keyPlace;

    private KGen(KModel m, long seed) {
        this.m = m;
        this.seed = seed;
        this.c = new KCanvas(m);
        this.rnd = new Random(seed ^ 0x6B1D2A3Fcafe1234L);
        this.F = m.f;
        int shift = m.pillarR > 0 ? (int) Math.ceil(Math.hypot(m.pillarX - m.cx, m.pillarZ - m.cz)) : 99;
        this.pillarMode = m.pillarR > 0 && shift <= 12;
        this.cx = pillarMode ? m.pillarX : m.cx;
        this.cz = pillarMode ? m.pillarZ : m.cz;
        this.Rc = Math.max(30, Math.min(84, m.r0 - 4 - (pillarMode ? shift : 0)));
        int hb = Math.min(m.ceilCentre, Math.max(m.ceilLow, 58));
        double k = Rc / 84.0;
        this.well = (int) Math.max(6, Math.min(11, Math.round(10 * k)));
        this.wallT = (int) Math.max(12, Math.min(18, Math.round(Rc * 0.2)));
        this.wallIn = Rc - wallT;
        int unit = Math.max(11, Math.min(16, (hb - 22) / 3));
        // rather a storey a little lower than a keep too narrow for rooms: the stair to the throne hall needs a block for every step
        if (!pillarMode && Rc >= 54) unit = Math.max(11, Math.min(unit, wallIn - 4 - KRooms.least(well)));
        this.S = unit;
        this.G1 = S + 6;
        this.G2 = 2 * S + 6;
        this.G3 = 3 * S + 6;
        int aTop = (int) Math.max(14, Math.min(29, Math.round(30 * k)));
        // high floors need a wider keep, or the stair to the throne hall has no room
        while (Rc >= 56 && aTop < 24 && !KDecor.stairFits(aTop, S)) aTop++;
        // the plaza keeps its size however far the keep reaches over it, and so does everything around it
        this.rp = (pillarMode ? Math.max(aTop, Math.min(30, m.pillarR + 5)) : aTop) + 8;
        if (pillarMode) {
            // pillar-anchored spire: the tiers step DOWN toward the crown and the lowest one wraps the rock column
            this.a1 = Math.max(aTop, Math.min(30, m.pillarR + 5));
            this.a3 = Math.max(10, a1 - 8);
        } else {
            // the upper tier reaches as far over the plaza as the stair to the throne hall leaves room for
            this.a3 = Math.max(aTop, Math.min(aTop + 11, wallIn - S - 3));
            this.a1 = Math.max(aTop - 5, Math.min(rp - 2, a3 - 1));
        }
        this.lava = (seed & 1) == 0;
    }

    public static KCanvas generate(KModel m, long seed) {
        KGen g = new KGen(m, seed);
        g.build();
        return g.c;
    }

    /** What {@link KHouses} placed, for the offline preview. */
    String housesSummary = "";

    static KGen of(KModel m, long seed) {
        return new KGen(m, seed);
    }

    void build() {
        int cw = (int) Math.max(4, Math.min(6, Math.round(6 * Rc / 84.0)));
        canalOut = wallIn - 5;
        canalIn = canalOut - cw;
        if (canalIn < rp + 12) canalIn = canalOut = 0;
        new KGround(this).run();
        new KWall(this).run();
        new KBridge(this).run();
        KCity city = new KCity(this);
        city.run();
        new KFarm(this, city).run();
        districts = new KDistricts(this, city);
        districts.run();
        keyPlace = districts.keyPlace;
        new KHouses(this, city).run();
        new KPalace(this).run();
        decor = new KDecor(this);
        decor.run();
        royal = new KRoyal(this);
        royal.run();
        if (System.getenv("DARK") == null) GLight.city(c);
    }

    // ---- shared helpers ----

    /** Polar radius from the city centre. */
    double rad(int x, int z) {
        return Math.hypot(x - cx + 0.0, z - cz + 0.0);
    }

    float h3(int x, int y, int z, int salt) {
        return KShape.hash(x, y, z, salt);
    }

    /** Masonry by height: wet at the bottom (cobbled deepslate, deepslate bricks, cracked), mixed in the middle, dry above. */
    String masonry(int h, int x, int z) {
        float r = h3(x, h, z, 1);
        double t = h / (double) G3;
        if (h <= 2) return r < 0.34 ? "cracked_deepslate_bricks" : r < 0.62 ? "cobbled_deepslate" : "deepslate_bricks";
        if (t < 0.30) return r < 0.12 ? "cracked_deepslate_bricks" : r < 0.35 ? "tuff_bricks" : "deepslate_bricks";
        if (t < 0.62) return r < 0.2 ? "deepslate_bricks" : r < 0.75 ? "tuff_bricks" : "polished_tuff";
        return r < 0.25 ? "deepslate_tiles" : r < 0.8 ? "polished_tuff" : "smooth_basalt";
    }

    /** Roof copper: oxidises with height of the roof layer (low = oxidized/old, high = weathered). */
    String copperStairs(int tier, int facing, boolean top) {
        String base = tier <= 0 ? "waxed_oxidized_cut_copper" : tier == 1 ? "waxed_weathered_cut_copper" : "waxed_exposed_cut_copper";
        return base.replace("_cut_copper", "_cut_copper") + "_stairs[facing=" + P.DIRS[facing & 3] + ",half=" + (top ? "top" : "bottom") + ",shape=straight]";
    }

    static int floorDiv(int a, int b) {
        return Math.floorDiv(a, b);
    }
}
