package com.github.xandergos.terraindiffusionmc.underkingdom;

import net.minecraft.nbt.CompoundTag;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.IntBinaryOperator;

/**
 * The master plan of a Great Kingdom: everything around and beneath the walled city. It is a pure function of a few
 * numbers (centre, plaza level, city radius, gate side, world floor, seed), so every chunk and every later session works
 * from the same plan without reading other chunks. It holds the shape of the carved outer cavern (ground, roof, edge),
 * the roads, and the list of buildings, each of which is generated on its own when a chunk first needs it.
 *
 * <p>Local coordinates: {@code v} runs from the city toward the great gate, {@code u} to the right of it.</p>
 */
final class GPlan implements com.github.xandergos.terraindiffusionmc.continuity.BegunKingdom {
    static final int[] DX = {0, 1, 0, -1}, DZ = {-1, 0, 1, 0};
    /** Depth the plaza needs above the world floor for the forge and the dungeon. */
    static final int LOWER_DEPTH = 46;
    /** No part of a kingdom is farther from its centre than this. */
    static final int REACH = 780;
    /** Highest layer of the sea. */
    static final int SEA = 62;

    final int cx, cz, F, Rc, gate, minY;
    /** Saved like {@link KModel#hall}: 0 for a kingdom in a natural cavern, or 1 and how far the road goes down outside. */
    final int hall;
    /** Centre and half size of the city piece's box. */
    final int boxX, boxZ, cityBox;
    final long seed;
    /** Radius of the outer wall. */
    final int Rw;
    /** Roof of the outer cavern above the plaza. */
    static final int ROOF = 84;
    /** Walkway of the outer wall above the plaza. */
    static final int WALK = 34;

    /** Middle of the quarry, the military base, the two villages, and the lane level they share with the avenue and the back road. */
    static final int QUARRY_U = -235, QUARRY_V = -215, BASE_U = 190, BASE_V = 190, NEAR_U = -148, NEAR_V = 190, FAR_U = 170, FAR_V = -215;
    /** Lane between the avenue, the depot and the tavern row just inside the inner gate. */
    static final int GATE_LANE = 352;
    static final int QUARRY_R = 74;

    /** Floor of the great forge below the plaza (0 when there is no room), and the dungeon levels under it. */
    final int forgeFloor, levels, levelHeight;
    /** Rock between the plaza and the lowest level anything may be dug to. */
    final int avail;
    /** Radius of the forge hall and its centre west of the plaza, under the royal vault. */
    static final int FORGE_R = 54, FORGE_WEST = 16;
    final int quarryFloor;
    /** The way in from the sea, or null for a kingdom under dry land. */
    final GRiver river;

    final List<GPart> parts = new ArrayList<>();
    /** The measured cavern the city stands in; null for a plan read from a tile saved before it was kept there. */
    KModel model;
    private final int salt;
    private IntBinaryOperator surface;
    private final Map<Long, Integer> roof = new ConcurrentHashMap<>();
    private final List<double[]> pads = new ArrayList<>();
    final List<double[]> roads = new ArrayList<>();

    GPlan(int cx, int cz, int F, int Rc, int gate, int minY, int boxX, int boxZ, int cityBox, long seed, IntBinaryOperator surface, int[] savedRiver, int hall) {
        this.hall = hall;
        this.boxX = boxX;
        this.boxZ = boxZ;
        this.cityBox = cityBox;
        this.cx = cx;
        this.cz = cz;
        this.F = F;
        this.Rc = Rc;
        this.gate = gate;
        this.minY = minY;
        this.seed = seed;
        this.surface = surface;
        this.salt = (int) (seed ^ seed >>> 32);
        this.Rw = 480;
        avail = F - (minY + 7);
        if (hall > 0) {
            // the forge comes before the dungeon: what is left below it is shared out between the levels
            levels = avail >= 95 ? 3 : 2;
            levelHeight = avail >= 78 ? 10 : 8;
            forgeFloor = -Math.min(62, avail - 3 - levels * levelHeight);
        } else if (avail >= LOWER_DEPTH - 7) {
            boolean deep = avail >= 78;
            levels = deep ? Math.min(3, (avail - 65) / 10) : 1;
            levelHeight = deep ? 10 : 8;
            forgeFloor = deep ? -62 : -(avail - 3 - levelHeight);
        } else forgeFloor = levels = levelHeight = 0;
        // whole terraces, and only depths at which the stair that winds down comes out at the bottom
        quarryFloor = hall > 0 ? avail >= 104 ? -104 : -56 : Math.max(-104, -avail);
        river = savedRiver == null ? GRiver.find(this) : GRiver.load(this, savedRiver);
        layout();
    }

    static GPlan of(KGen g, int gate, int minY, IntBinaryOperator surface) {
        GPlan p = new GPlan(g.cx, g.cz, g.F, g.Rc, gate, minY, g.m.cx, g.m.cz, KPiece.boxRadius(g.m), g.seed, surface, null, g.m.hall);
        p.model = g.m;
        return p;
    }

    void save(CompoundTag t) {
        t.putIntArray("plan", new int[]{cx, cz, F, Rc, gate, minY, boxX, boxZ, cityBox, hall});
        t.putLong("seed", seed);
        t.putIntArray("river", GRiver.save(river));
        if (model != null) {
            // whichever tile an update leaves behind, the city can still be built as it was planned
            CompoundTag m = new CompoundTag();
            model.save(m);
            t.put("city", m);
        }
    }

    static GPlan load(CompoundTag t, IntBinaryOperator surface) {
        int[] p = t.getIntArray("plan").orElse(new int[9]);
        GPlan plan = new GPlan(p[0], p[1], p[2], p[3], p[4], p[5], p[6], p[7], p[8], t.getLongOr("seed", 0L), surface, t.getIntArray("river").orElse(null), p.length > 9 ? p[9] : 0);
        plan.model = t.getCompound("city").map(KModel::load).orElse(null);
        return plan;
    }

    long key() {
        return cx * 73856093L ^ cz * 19349663L ^ seed * 83492791L ^ F * 31L + gate;
    }

    /** Floor of a dungeon level, 0 the highest. */
    int dungeonFloor(int level) {
        return forgeFloor - 3 - (level + 1) * levelHeight;
    }

    boolean lower() {
        return forgeFloor < 0;
    }

    // ---- local frame ----

    int u(int x, int z) {
        int r = gate + 1 & 3;
        return (x - cx) * DX[r] + (z - cz) * DZ[r];
    }

    int v(int x, int z) {
        return (x - cx) * DX[gate] + (z - cz) * DZ[gate];
    }

    int x(int u, int v) {
        return cx + DX[gate + 1 & 3] * u + DX[gate] * v;
    }

    int z(int u, int v) {
        return cz + DZ[gate + 1 & 3] * u + DZ[gate] * v;
    }

    /** The axis (0 gate, 1 right, 2 back, 3 left) of the stair to the great forge. */
    int west() {
        return 3;
    }

    /** Floor for a room that should lie {@code want} below the plaza, or 0 where the world floor is too near for any room. */
    int dig(int want) {
        return avail < 22 ? 0 : -Math.min(want, avail - 4);
    }

    // ---- layout ----

    @Override
    public int centreX() {
        return cx;
    }

    @Override
    public int centreZ() {
        return cz;
    }

    @Override
    public int worldFloor() {
        return minY;
    }

    @Override
    public int plaza() {
        return F;
    }

    @Override
    public int top() {
        return Math.max(F + 140, river == null ? 0 : SEA + 40);
    }

    @Override
    public GPiece tile(net.minecraft.world.level.levelgen.structure.BoundingBox box) {
        return new GPiece(this, box);
    }

    @Override
    public KPiece city(int minY, int maxY) {
        return model == null ? null : new KPiece(model, seed, minY, maxY, this.minY);
    }

    @Override
    public int roofUnder(int x0, int z0, int size) {
        int high = Integer.MIN_VALUE;
        for (int x = x0; x <= x0 + size; x += 4) for (int z = z0; z <= z0 + size; z += 4) {
            if (Math.hypot(x - cx, z - cz) <= Rc + 8) high = Math.max(high, F + KDome.TOP + 6);
            else if (inside(x, z) > -4) high = Math.max(high, roof(x, z));
            else for (GPart part : parts) if (part.near(x, z, 6)) return Integer.MAX_VALUE;
        }
        return hall > 0 && high != Integer.MIN_VALUE ? high + CAP + 8 : high;
    }

    /** Whether anything of this kingdom reaches into an area. */
    @Override
    public boolean reaches(int x0, int z0, int size) {
        for (int x = x0; x <= x0 + size; x += 8) for (int z = z0; z <= z0 + size; z += 8) if (inside(x, z) > -14) return true;
        for (GPart p : parts) if (p.touches(x0, z0, x0 + size - 1, z0 + size - 1)) return true;
        return false;
    }

    /** Rooms under the ground whose outside natural rock hides: {x0, z0, x1, z1, y0, y1, radius or 0} in world coordinates. */
    final List<double[]> hidden = new ArrayList<>();
    /** Cargo lifts: {x, z of the cab's middle, floor of the upper cab, floor of the lower cab, half width}. */
    final List<int[]> lifts = new ArrayList<>();

    /** The gates that need a key: of the storehouses and of the dungeon's tunnel. */
    List<KLocks.Lock> locks() {
        List<KLocks.Lock> all = new ArrayList<>();
        GStores.lock(this, all);
        if (lower()) GDungeon.lock(this, all);
        return all;
    }

    /** Level ground under single homes, {u, v, radius}: too many to look through for every column, so they are also kept by cell. */
    final List<double[]> homes = new ArrayList<>();
    private static final int CELL = 32;
    private final Map<Long, List<double[]>> homeGrid = new java.util.HashMap<>();

    private static long cell(int u, int v) {
        return (long) Math.floorDiv(u, CELL) << 32 ^ Math.floorDiv(v, CELL) & 0xffffffffL;
    }

    private void pad(double u, double v, double r, double level) {
        pads.add(new double[]{u, v, r, level});
    }

    private void road(double u0, double v0, double u1, double v1, double half) {
        roads.add(new double[]{u0, v0, u1, v1, half});
    }

    private void layout() {
        int in = Rc + 8;
        road(0, in, 0, Rw + 150, 10);
        road(in, 0, 128, 0, 5);
        road(0, -in, 0, -392, 5);
        road(-in, 0, -106, 0, 5);
        // lanes: to the base and the near village, the depot and the taverns, the quarry and the far village
        road(0, BASE_V, BASE_U - 94, BASE_V, 4);
        road(0, NEAR_V, NEAR_U + 58, NEAR_V, 4);
        road(NEAR_U - 58, NEAR_V, GStores.FOOD_U, NEAR_V, 3);
        road(GStores.FOOD_U, NEAR_V, GStores.FOOD_U, GStores.FOOD_V + 38, 3);
        road(0, GATE_LANE, -64, GATE_LANE, 4);
        road(0, GATE_LANE, 168, GATE_LANE, 4);
        road(0, QUARRY_V, QUARRY_U + QUARRY_R + 6, QUARRY_V, 5);
        road(0, FAR_V, FAR_U - 58, FAR_V, 4);
        road(FAR_U + 58, FAR_V, GHalls.MAGE_U, FAR_V, 3);
        road(GHalls.MAGE_U, FAR_V, GHalls.MAGE_U, GHalls.MAGE_V - 24, 3);
        road(0, GHalls.CRAFT_V, GHalls.CRAFT_U - 44, GHalls.CRAFT_V, 4);
        road(0, GHalls.CRAFT_V, -20, GHalls.CRAFT_V, 4);
        road(GHalls.CRAFT_U + 44, GHalls.CRAFT_V, 216, -366, 3);
        // paths between the quarters, so that nobody has to go back to the plaza to get anywhere
        road(128, 0, GHalls.MAGE_U - 24, -72, 3);
        road(GHalls.MAGE_U, GHalls.MAGE_V + 24, 318, 40, 3);
        road(318, 40, 288, 190, 3);
        road(BASE_U + 40, BASE_V + 96, 168, GATE_LANE - 8, 3);
        road(NEAR_U, NEAR_V + 56, -120, 306, 3);
        road(-120, 306, -40, GATE_LANE - 4, 3);
        road(NEAR_U + 6, NEAR_V - 56, -132, 50, 3);
        road(GStores.FOOD_U, NEAR_V, -250, 330, 3);
        road(-250, 330, -166, 372, 3);
        road(GStores.FOOD_U - 2, GStores.FOOD_V - 40, -352, -60, 3);
        road(-352, -60, QUARRY_U - 78, QUARRY_V + 82, 3);
        road(FAR_U, FAR_V - 56, GHalls.CRAFT_U + 44, GHalls.CRAFT_V + 8, 3);
        road(FAR_U + 40, FAR_V + 44, GHalls.MAGE_U - 22, GHalls.MAGE_V - 12, 3);
        road(QUARRY_U + QUARRY_R + 40, QUARRY_V - 30, -100, GHalls.CRAFT_V + 22, 3);
        // a crooked lane through the slums, and the street round the people's hall
        road(GHalls.MAGE_U + 18, GHalls.MAGE_V - 18, 352, -178, 2.5);
        road(352, -178, 306, -240, 2.5);
        road(306, -240, 318, -292, 2.5);
        road(318, -292, 246, -318, 2.5);
        road(246, -318, 216, -366, 2.5);
        for (int s = -1; s <= 1; s += 2) road(-8, GHalls.CRAFT_V + 23 * s, -94, GHalls.CRAFT_V + 23 * s, 3);
        road(-94, GHalls.CRAFT_V - 23, -94, GHalls.CRAFT_V + 23, 3);
        // the patrol's round behind the outer wall
        for (int k = 0; k < 36; k++) {
            double a = k * Math.PI / 18, b = (k + 1) * Math.PI / 18, r = Rw - 24;
            if (k != 0 && k != 35) road(Math.sin(a) * r, Math.cos(a) * r, Math.sin(b) * r, Math.cos(b) * r, 2.5);
        }
        pad(BASE_U, BASE_V, 152, 0);
        pad(NEAR_U, NEAR_V, 56, 0);
        pad(FAR_U, FAR_V, 56, 0);
        pad(QUARRY_U, QUARRY_V, GQuarry.RING + 6, 0);
        pad(-112, QUARRY_V, 34, 0);
        pad(-160, 0, 74, 0);
        pad(GStores.SMELT_U, GRail.SMELT_V, 42, 0);
        road(GStores.SMELT_U, GRail.SMELT_V + 30, GStores.SMELT_U, NEAR_V, 3);
        pad(GStores.FOOD_U, GStores.FOOD_V, 54, 0);
        pad(-110, GATE_LANE, 60, 0);
        pad(90, GATE_LANE, 40, 0);
        pad(130, GATE_LANE, 44, 0);
        pad(60, GATE_LANE + 34, 34, 0);
        pad(62, GATE_LANE - 17, 20, 0);
        pad(GAqueduct.start(this) - 10, GAqueduct.SIDE, 20, 0);
        pad(GAqueduct.start(this) - 10, GAqueduct.SIDE + 30, 14, 0);
        pad(GGardens.U, GGardens.V, GGardens.R + 4, 0);
        pad(0, GHalls.MARKET_V, 36, 0);
        pad(GHalls.BANK_U, GHalls.MARKET_V, 26, 0);
        pad(GHalls.CRAFT_U, GHalls.CRAFT_V, 60, 0);
        pad(-54, GHalls.CRAFT_V, 66, 0);
        pad(GHalls.MAGE_U, GHalls.MAGE_V, 30, 0);
        if (river != null) {
            pad(river.side * GRiver.PORT_U, GRiver.PORT_V, GRiver.PORT_R + 12, 0);
            road(0, GRiver.PORT_V - 4, river.side * (GRiver.PORT_U - 28), GRiver.PORT_V - 4, 4);
        }
        for (int[] g : GCeiling.GROUPS) pad(g[0], g[1], 16, 0);
        GCeiling.layout(this);
        GWall.layout(this);
        GAvenue.layout(this);
        GAqueduct.layout(this);
        GQuarry.layout(this);
        GBase.layout(this);
        GTowns.layout(this);
        if (lower()) {
            GForge.layout(this);
            GDungeon.layout(this);
        }
        GDeep.layout(this);
        GStores.layout(this);
        GRail.layout(this);
        GHalls.layout(this);
        GGardens.layout(this);
        if (river != null) river.layout(this);
        GHomes.layout(this);
        for (double[] h : homes) {
            int k = (int) h[2] + 14;
            for (int a = Math.floorDiv((int) h[0] - k, CELL); a <= Math.floorDiv((int) h[0] + k, CELL); a++) for (int b = Math.floorDiv((int) h[1] - k, CELL); b <= Math.floorDiv((int) h[1] + k, CELL); b++) {
                homeGrid.computeIfAbsent(cell(a * CELL, b * CELL), z -> new ArrayList<>()).add(h);
            }
        }
        GBase.lamps(this);
        GHomes.paths(this);
        GWilds.layout(this);
    }

    /** Footpaths from the doors of the homes, {u0, v0, u1, v1, half width}, by cell like the homes. */
    final List<double[]> paths = new ArrayList<>();
    private final Map<Long, List<double[]>> pathGrid = new java.util.HashMap<>();

    void path(double[] s) {
        paths.add(s);
        int k = 7;
        for (int a = Math.floorDiv((int) Math.min(s[0], s[2]) - k, CELL); a <= Math.floorDiv((int) Math.max(s[0], s[2]) + k, CELL); a++) for (int b = Math.floorDiv((int) Math.min(s[1], s[3]) - k, CELL); b <= Math.floorDiv((int) Math.max(s[1], s[3]) + k, CELL); b++) {
            pathGrid.computeIfAbsent(cell(a * CELL, b * CELL), z -> new ArrayList<>()).add(s);
        }
    }

    /** Distance to the edge of the nearest footpath, negative on it; only exact close by. */
    double path(int u, int v) {
        double best = 1e9;
        List<double[]> near = pathGrid.get(cell(u, v));
        if (near != null) for (double[] s : near) best = Math.min(best, segment(u, v, s) - s[4]);
        return best;
    }

    /** Receives a street lamp: its place and the direction (one of the four) in which the lane lies. */
    interface LampAt {
        void lamp(int u, int v, int to);
    }

    /** Blocks between two street lamps along a lane; they stand on its two sides in turn. */
    private static final int LAMP_STEP = 8;

    /** Calls {@code at} for every street lamp along the lanes, and on both sides of the avenue, whose bowls of soul fire give little light. */
    void lamps(LampAt at) {
        java.util.Set<Long> taken = new java.util.HashSet<>();
        for (double[] s : roads) {
            boolean wide = s[4] > 6;
            double len = Math.hypot(s[2] - s[0], s[3] - s[1]), du = (s[2] - s[0]) / len, dv = (s[3] - s[1]) / len;
            int k = 0;
            for (double t = 4; t < len; t += LAMP_STEP, k++) {
                // where one side of the lane is built up, the lamp goes to the other; the avenue has them in pairs
                for (int e = 0; e < 2; e++) {
                    int side = (k + e) % 2 == 0 ? 1 : -1;
                    double o = (s[4] + 1.6) * side;
                    int u = (int) Math.round(s[0] + du * t - dv * o), v = (int) Math.round(s[1] + dv * t + du * o);
                    double tu = dv * side, tv = -du * side;
                    int to = Math.abs(tu) > Math.abs(tv) ? tu > 0 ? 1 : 3 : tv > 0 ? 0 : 2;
                    if (!lampFits(u, v) || !taken.add((long) Math.floorDiv(u, 4) << 32 ^ Math.floorDiv(v, 4) & 0xffffffffL)) continue;
                    at.lamp(u, v, to);
                    if (!wide) break;
                }
            }
        }
    }

    private boolean lampFits(int u, int v) {
        if (road(u, v) <= 0.5 || Math.hypot(u, v) <= Rc + 14 || Math.abs(ground(x(u, v), z(u, v)) - F) > 2) return false;
        for (GPart p : parts) if ((p.ground || p.name.endsWith("gate")) && p.near(x(u, v), z(u, v), 2)) return false;
        return true;
    }

    void add(GPart part) {
        parts.add(part);
    }

    // ---- the rock round the quarry ----

    /** How far the rock round the quarry is solid beyond its rim and below its floor; past that it ends unevenly in the natural caves. */
    static final int MASSIF = 64, MASSIF_DEEP = 26;

    /** Whether the quarry's massif fills a point of the natural caves (y above the plaza). */
    boolean massif(int x, int y, int z) {
        double d = Math.hypot(u(x, z) - QUARRY_U, v(x, z) - QUARRY_V) - QUARRY_R - MASSIF, dy = quarryFloor - MASSIF_DEEP - y;
        if (d <= 0 && dy <= 0) return true;
        d = Math.hypot(Math.max(0, d), Math.max(0, dy) * 1.4);
        return d <= MASSIF_EDGE && d < MASSIF_EDGE * GGround.n3(x / 23.0, y / 15.0, z / 23.0, this, 193) + 7 * (GGround.n3(x / 6.0, y / 5.0, z / 6.0, this, 194) - 0.5);
    }

    static final int MASSIF_EDGE = 34;

    /** What the massif is made of where a cave was: deepslate with lenses of other stone and veins of ore worth digging for. */
    String vein(int x, int y, int z) {
        if (GGround.n3(x / 3.0, y / 2.6, z / 3.0, this, 195) > 0.785) {
            float t = h(Math.floorDiv(x, 10), Math.floorDiv(y, 8), Math.floorDiv(z, 10), 196);
            String ore = t < 0.27 ? "iron" : t < 0.45 ? "copper" : t < 0.54 ? "coal" : t < 0.64 ? "gold" : t < 0.78 ? "redstone" : t < 0.86 ? "lapis" : t < 0.885 ? "diamond" : null;
            if (ore != null) return "deepslate_" + ore + "_ore";
        }
        float n = GGround.n3(x / 14.0, y / 8.0, z / 14.0, this, 197);
        return n > 0.72 ? "tuff" : n < 0.2 ? "smooth_basalt" : "deepslate";
    }

    // ---- shape of the outer cavern ----

    float n2(double x, double z, int s) {
        int xi = (int) Math.floor(x), zi = (int) Math.floor(z);
        float fx = (float) (x - xi), fz = (float) (z - zi);
        fx = fx * fx * (3 - 2 * fx);
        fz = fz * fz * (3 - 2 * fz);
        float a = KShape.hash(xi, s, zi, salt), b = KShape.hash(xi + 1, s, zi, salt);
        float c = KShape.hash(xi, s, zi + 1, salt), d = KShape.hash(xi + 1, s, zi + 1, salt);
        return (a + (b - a) * fx) * (1 - fz) + (c + (d - c) * fx) * fz;
    }

    float h(int x, int y, int z, int s) {
        return KShape.hash(x, y, z, salt + s);
    }

    /** Blocks from the edge of the carved cavern, positive inside. */
    double inside(int x, int z) {
        double dx = x - cx, dz = z - cz, r = Math.sqrt(dx * dx + dz * dz);
        double rough = 14 * (n2(x / 26.0, z / 26.0, 11) - 0.5) + 6 * (n2(x / 9.0, z / 9.0, 12) - 0.5);
        int u = u(x, z), v = v(x, z);
        double e = Rw + MOAT_OUT + 16 + bulge(u, v) + rough - r;
        if (v > 0) {
            e = Math.max(e, 46 + rough - Math.hypot(u, v - (Rw + 96)));
            // the way in is a high vault that narrows slowly toward its mouth in the caves
            double t = Math.min(1, (v - Rw - 96) / (double) (way() - 96));
            if (t > 0) e = Math.max(e, 46 - 18 * t + rough * 0.7 - Math.hypot(u, Math.max(0, v - Rw - way())));
            if (river != null && v > Rw - 10) e = Math.max(e, Math.max(GRiver.PORT_R + rough - Math.hypot(u - river.side * GRiver.PORT_U, v - GRiver.PORT_V),
                    15 + rough * 0.4 - segment(u, v, new double[]{0, Rw + 100, river.side * GRiver.PORT_U, GRiver.PORT_V})));
        }
        return e;
    }

    /** Whether the pass that shapes the ground has anything to do in this column. */
    boolean carved(int x, int z) {
        double dx = x - cx, dz = z - cz, r2 = dx * dx + dz * dz;
        return r2 > (Rc + 1.0) * (Rc + 1.0) && inside(x, z) > 0;
    }

    /** Distance to a road's edge (negative on it). */
    double road(int u, int v) {
        double best = 1e9;
        for (double[] s : roads) best = Math.min(best, segment(u, v, s) - s[4]);
        return best;
    }

    static double segment(double u, double v, double[] s) {
        double du = s[2] - s[0], dv = s[3] - s[1], l = du * du + dv * dv;
        double t = l == 0 ? 0 : Math.max(0, Math.min(1, ((u - s[0]) * du + (v - s[1]) * dv) / l));
        return Math.hypot(u - s[0] - t * du, v - s[1] - t * dv);
    }

    private static double ease(double t) {
        t = Math.max(0, Math.min(1, t));
        return t * t * (3 - 2 * t);
    }

    /** How far below the plaza the quarry goes at a point, 0 outside it: terraces on the side of the city, one sheer face opposite. */
    int pit(int u, int v) {
        double a = u - QUARRY_U, b = v - QUARRY_V, r = Math.hypot(a, b);
        if (r > QUARRY_R + 3) return 0;
        double edge = QUARRY_R + 3 * (n2(u / 7.0, v / 7.0, 13) - 0.5) * terraced(a, b) - r;
        if (edge <= 0) return 0;
        double width = 0.35 + 4.4 * terraced(a, b);
        return Math.min(-quarryFloor, TERRACE * (1 + (int) (edge / width)));
    }

    static final int TERRACE = 8;

    /** 0 along the sheer face of the quarry, 1 on the terraced side. */
    static double terraced(double a, double b) {
        double off = Math.abs(Math.atan2(b, a) + Math.PI * 0.75);
        off = Math.min(off, 2 * Math.PI - off);
        return ease((off - 1.15) / 0.75);
    }

    /** Rock of the quarry walls, in beds with ore seams. */
    String bed(int x, int y, int z) {
        double w = y + 5 * n2(x / 30.0, z / 30.0, 14);
        int k = Math.floorMod((int) Math.floor(w / 5), 9);
        float r = h(x, y, z, 15);
        if (r < 0.018) return "deepslate_iron_ore";
        if (r < 0.034) return "deepslate_copper_ore";
        if (r < 0.042) return "deepslate_coal_ore";
        if (r < 0.045) return "deepslate_gold_ore";
        return switch (k) {
            case 0, 4 -> "tuff";
            case 1 -> r < 0.6 ? "polished_deepslate" : "deepslate";
            case 2, 7 -> "deepslate";
            case 3 -> r < 0.8 ? "calcite" : "diorite";
            case 5 -> r < 0.5 ? "cobbled_deepslate" : "deepslate";
            case 6 -> r < 0.7 ? "granite" : "tuff";
            default -> r < 0.7 ? "smooth_basalt" : "tuff";
        };
    }

    /** Ground level (Y of the top solid block). */
    int ground(int x, int z) {
        int u = u(x, z), v = v(x, z);
        if (u < 0 && v < 0) {
            int pit = pit(u, v);
            if (pit > 0) return F - pit;
        }
        double r = Math.hypot(u, v);
        double hill = 13 * (n2(x / 62.0, z / 62.0, 1) - 0.42) + 4 * (n2(x / 19.0, z / 19.0, 2) - 0.5);
        double flat = ease((Rc + 44 - r) / 24);
        // level on both banks of the moat, or its lava would run out over the lower side
        flat = Math.max(flat, ease(((r > Rw ? MOAT_OUT + 24 + bulge(u, v) : 26) - Math.abs(r - Rw)) / 14));
        flat = Math.max(flat, ease((12 - road(u, v)) / 12));
        for (double[] p : pads) flat = Math.max(flat, ease((p[2] + 14 - Math.hypot(u - p[0], v - p[1])) / 14));
        List<double[]> near = homeGrid.get(cell(u, v));
        if (near != null) for (double[] p : near) flat = Math.max(flat, ease((p[2] + 14 - Math.hypot(u - p[0], v - p[1])) / 14));
        // the avenue with its kings
        if (v > 0 && Math.abs(u) < 60) flat = Math.max(flat, ease((60 - Math.abs(u)) / 20.0));
        double g = hill * (1 - flat) - descent(u, v);
        // the moat in front of the wall, with lava in it
        double m = r - Rw - bulge(u, v);
        double bank = MOAT_IN - sill(u, v);
        if (m > bank && m < MOAT_OUT) g -= 9 * ease(Math.min(m - bank, MOAT_OUT - m) / 4);
        return Math.max(minY + 6, F + (int) Math.round(g));
    }

    /** Where the vault before the great gate begins to close, as a distance from the outer wall, and the height of its roof there. */
    static final int MOUTH = 190, MOUTH_ROOF = 48;

    /** The same for a kingdom in its own hall, whose road needs more way to come down to the caves, and where it starts to. */
    static final int LOW_MOUTH = 234, LOW_START = 122;

    /** The most the road may go down. */
    static final int MAX_DESCENT = 50;

    /** Rock that is kept between such a hall and the upper cave level. */
    static final int CAP = 11;

    int way() {
        return hall > 0 ? LOW_MOUTH : MOUTH;
    }

    /** How far below the plaza the road in front of the great gate has come down at a point. */
    double descent(int u, int v) {
        if (hall <= 1 || v <= Rw + LOW_START) return 0;
        double t = Math.min(1, (v - Rw - LOW_START) / (double) (LOW_MOUTH - LOW_START - 4));
        // the quay of a kingdom under the sea stays level
        double side = river == null ? 1 : ease((GRiver.PORT_U - GRiver.PORT_R - 12 - u * river.side) / 7.0);
        return (hall - 1) * t * side;
    }

    /** Level of the plaza and, in turn, how much rock there is under it, for a kingdom on the lower cave level. */
    static int lowPlaza(int minY) {
        return Math.min(minY + 7 + 105, lowerTop(minY) - 22);
    }

    /** Top of the lower cave level: the underside of the solid layer that parts it from the upper one. */
    static int lowerTop(int minY) {
        var l = com.github.xandergos.terraindiffusionmc.underlands.UnderlandsLayout.of((-64 - minY) / 80 + 1, minY);
        return (int) Math.floor(l.topY() - com.github.xandergos.terraindiffusionmc.underlands.MiningStrata.MID_BOTTOM_U * l.underlandsHeight());
    }

    /**
     * Highest block of the rock that shuts a hall off from the caves above, or {@link Integer#MIN_VALUE} where none is wanted. It
     * follows the roof a little outside the hall, so that it has the same thickness over the steep edge.
     */
    int cap(int x, int z) {
        double e = inside(x, z);
        if (hall == 0 || e < -CAP) return Integer.MIN_VALUE;
        double top = roof(x, z);
        if (e < 14) {
            int g = ground(x, z);
            double k = Math.min(1, (e + CAP) / (14.0 + CAP));
            top = Math.max(top, g + (KDome.raise(cx, cz, gate, x, z, ROOF + 6) + F - g) * Math.sqrt(1 - (1 - k) * (1 - k)));
        }
        return (int) Math.round(top + CAP + 9 * (n2(x / 21.0, z / 21.0, 9) - 0.5) + 3 * (n2(x / 6.0, z / 6.0, 10) - 0.5));
    }

    /** Lava level of the moat above the plaza, and its two edges as distances from the middle of the wall. */
    static final int LAVA = -5, MOAT_IN = 9, MOAT_OUT = 46;

    /** How much farther out the moat runs in front of the great gate, so that it goes round the gate's towers and not under them. */
    static double bulge(int u, int v) {
        return v > 0 ? 16 * ease((76 - Math.abs(u)) / 24.0) : 0;
    }

    /** How much nearer the moat comes between the gate's towers: under the drawbridge it reaches the foot of the gate itself. */
    static double sill(int u, int v) {
        return v > 0 ? 17 * ease((14 - Math.abs(u)) / 4.0) : 0;
    }

    /** Whether a point is in the moat, so that everything open below {@link #LAVA} there is lava. */
    boolean moat(int x, int z) {
        double m = Math.hypot(x - cx, z - cz) - Rw - bulge(u(x, z), v(x, z));
        return m > MOAT_IN - sill(u(x, z), v(x, z)) && m < MOAT_OUT && ground(x, z) < F + LAVA;
    }

    /** Lowest surface around a point of a 16 block grid, minus the rock that has to stay over the cavern. */
    private int roofLimit(int gx, int gz) {
        long k = (long) gx << 32 ^ gz & 0xFFFFFFFFL;
        Integer v = roof.get(k);
        if (v == null) {
            int x = gx * 16, z = gz * 16;
            int s = surface.applyAsInt(x, z);
            for (int d = 0; d < 4; d++) s = Math.min(s, surface.applyAsInt(x + DX[d] * 8, z + DZ[d] * 8));
            roof.put(k, v = s - 18);
        }
        return v;
    }

    /** The natural surface at a point, or a little below it: the bed of the sea where there is water. */
    int land(int x, int z) {
        int gx = Math.floorDiv(x, 16), gz = Math.floorDiv(z, 16);
        return 18 + Math.min(Math.min(roofLimit(gx, gz), roofLimit(gx + 1, gz)), Math.min(roofLimit(gx, gz + 1), roofLimit(gx + 1, gz + 1)));
    }

    int surface(int x, int z) {
        return surface.applyAsInt(x, z);
    }

    /** Roof level (Y of the highest air block) before any natural cavern above it. */
    int roof(int x, int z) {
        double up = ROOF + 18 * (n2(x / 55.0, z / 55.0, 3) - 0.5) + 7 * (n2(x / 17.0, z / 17.0, 4) - 0.5) + 3 * (n2(x / 6.0, z / 6.0, 5) - 0.5);
        // over the way in it comes down evenly, or a sheer face of rock would stand right over the entrance
        double way = ease((v(x, z) - Rw - 96) / (double) (way() - 96));
        up += (MOUTH_ROOF + 9 * (n2(x / 14.0, z / 14.0, 6) - 0.5) - up) * way;
        if (hall > 0) up -= descent(u(x, z), v(x, z));
        int gx = Math.floorDiv(x, 16), gz = Math.floorDiv(z, 16);
        double fx = (x - gx * 16) / 16.0, fz = (z - gz * 16) / 16.0;
        double lim = (roofLimit(gx, gz) * (1 - fx) + roofLimit(gx + 1, gz) * fx) * (1 - fz)
                + (roofLimit(gx, gz + 1) * (1 - fx) + roofLimit(gx + 1, gz + 1) * fx) * fz;
        double y = Math.min(F + KDome.raise(cx, cz, gate, x, z, up), lim);
        double e = inside(x, z);
        int g = ground(x, z);
        // the rock comes down steeply at the very edge: what hung in the view of the wall's towers has been cut away
        if (e < 14) {
            double k = Math.max(0, e) / 14;
            y = g + (y - g) * Math.sqrt(1 - (1 - k) * (1 - k));
        }
        return (int) Math.floor(y);
    }

    /** A light set into the paving. */
    private static final String BULB = "waxed_copper_bulb[lit=true,powered=false]";

    /** Ground cover of the outer cavern. */
    String cover(int x, int z) {
        int u = u(x, z), v = v(x, z);
        double rd = road(u, v);
        float a = h(x, 0, z, 21);
        double m = Math.hypot(u, v) - Rw - bulge(u, v);
        if (m > MOAT_IN + 0.5 - sill(u, v) && m < MOAT_OUT - 0.5) return a < 0.3 ? "blackstone" : a < 0.55 ? "smooth_basalt" : a < 0.8 ? "cobbled_deepslate" : a < 0.9 || !moat(x, z) ? "deepslate" : "magma_block";
        int pit = u < 0 && v < 0 ? pit(u, v) : 0;
        if (pit > 0) return pit == -quarryFloor ? (a < 0.4 ? "gravel" : a < 0.7 ? "cobbled_deepslate" : "tuff") : a < 0.2 ? "gravel" : bed(x, F - pit, z);
        if (rd <= 0) {
            if (v > Rc && Math.abs(u) <= 10) {
                int au = Math.abs(u);
                if (au == 10) return "polished_blackstone_bricks";
                if (au == 9 || au == 4) return Math.floorMod(v + (au == 9 ? 3 : 0), 6) == 0 ? BULB : "waxed_weathered_cut_copper";
                if (au <= 3) return Math.floorMod(v, 12) < 2 ? "gilded_blackstone" : (u + v & 1) == 0 ? "polished_deepslate" : "deepslate_tiles";
                return a < 0.1 ? "cracked_deepslate_tiles" : (Math.floorDiv(v, 3) + au & 1) == 0 ? "polished_tuff" : "tuff_bricks";
            }
            // the carts leave no room for lamp posts on the way to the quarry
            if (v < -120 && Math.abs(v - QUARRY_V) == 3 && u < -12 && Math.floorMod(u, 7) == 0) return BULB;
            return a < 0.4 ? "tuff_bricks" : a < 0.6 ? "polished_tuff" : a < 0.75 ? "cobbled_deepslate" : a < 0.9 ? "cracked_deepslate_bricks" : "gravel";
        }
        if (rd < 2 && a < 0.4) return "gravel";
        double path = path(u, v);
        if (path <= 0) return a < 0.35 ? "cobbled_deepslate" : a < 0.6 ? "tuff_bricks" : a < 0.8 ? "gravel" : "polished_tuff";
        // the way to the quarry is worn by carts: rubble that spreads wider the nearer the pit is
        if (v < -120 && u < -12 && Math.abs(v - QUARRY_V) < 9 + (-12 - u) * 0.13 && a < 0.8) return a < 0.35 ? "gravel" : a < 0.55 ? "cobbled_deepslate" : a < 0.7 ? "tuff" : "cracked_deepslate_bricks";
        if (m > 7) return a < 0.4 ? "blackstone" : a < 0.7 ? "cobbled_deepslate" : a < 0.92 ? "tuff" : "gravel";
        // bare rock that was hewn flat: broad beds of one stone, dressed blocks where the masons worked, rubble in between
        float n = n2(x / 27.0, z / 27.0, 7), k = n2(x / 11.0, z / 11.0, 8);
        if (k > 0.74) return a < 0.4 ? "gravel" : a < 0.75 ? "cobbled_deepslate" : "tuff";
        if (k < 0.2) return (Math.floorDiv(x, 3) + Math.floorDiv(z, 3) & 1) == 0 ? a < 0.8 ? "polished_deepslate" : "deepslate" : a < 0.8 ? "deepslate_tiles" : "cobbled_deepslate";
        String bed = n > 0.62 ? "blackstone" : n > 0.4 ? "deepslate" : n > 0.27 ? "tuff" : "smooth_basalt";
        return a < 0.76 ? bed : a < 0.88 ? "cobbled_deepslate" : a < 0.95 ? "deepslate" : "tuff";
    }

    /** Whether a home fits here; {@code all} also keeps clear of the shacks. */
    boolean open(int u, int v, double margin, boolean all) {
        double r = Math.hypot(u, v);
        if (r < Rc + 24 + margin || Math.abs(r - Rw) < 26 + margin && all || v > 0 && Math.abs(u) < 44 + margin) return false;
        for (double[] p : pads) if (Math.hypot(u - p[0], v - p[1]) < p[2] + margin * 0.6) return false;
        for (GPart p : parts) if (p.ground && (all || !p.name.equals("shack")) && p.near(x(u, v), z(u, v), margin)) return false;
        return true;
    }

    /** Bare ground: like {@link #wild}, but also the ring round the city wall and the yards that are kept clear of scenery. */
    boolean bare(int u, int v) {
        double r = Math.hypot(u, v);
        if (r < Rc + 8 || Math.abs(r - Rw) < 28 || v > 0 && Math.abs(u) < 14 || r < Rc + 30 && (Math.abs(u) < 9 || Math.abs(v) < 9)) return false;
        if (road(u, v) < 5 || path(u, v) < 2 || Math.hypot(u - QUARRY_U, v - QUARRY_V) < GQuarry.RING + 6) return false;
        for (GPart p : parts) {
            boolean stands = p.ground || p.name.equals("wilds") || p.name.equals("inner gate") || p.name.equals("quarry camp") || p.name.equals("village streets");
            if (stands && p.near(x(u, v), z(u, v), 2)) return false;
        }
        return true;
    }

    /** Whether loose scenery may stand here: off the roads and away from every building. */
    boolean wild(int u, int v, double margin) {
        double r = Math.hypot(u, v);
        if (r < Rc + 24 + margin || Math.abs(r - Rw) < 26 + margin) return false;
        if (v > 0 && Math.abs(u) < 44 && r > Rw - 80) return false;
        if (road(u, v) < 4 + margin || path(u, v) < margin) return false;
        for (double[] p : pads) if (Math.hypot(u - p[0], v - p[1]) < p[2] + margin) return false;
        for (GPart p : parts) if (p.ground && p.near(x(u, v), z(u, v), margin)) return false;
        return true;
    }
}
