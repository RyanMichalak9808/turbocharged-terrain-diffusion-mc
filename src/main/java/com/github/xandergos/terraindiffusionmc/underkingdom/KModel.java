package com.github.xandergos.terraindiffusionmc.underkingdom;

/**
 * The cavern an Underkingdom is built in, as the planner measured it: a centre, a reference floor level {@code f},
 * a 2-block grid of floor and ceiling heights (relative to {@code f}), 16 radial wall distances at three heights
 * (the spec's 16-ray scan), the rock thickness behind the wall in 48 sectors, and the natural pillar near the
 * centre if there is one. It is saved inside the structure piece, so every chunk (and every later session) sees the
 * same cavern, and the generator never has to read terrain that may not exist yet.
 */
public final class KModel {
    /** Radius of the city that {@link KGen} builds for this cavern (blocks). */
    public int cityRadius() {
        return Math.max(30, Math.min(84, r0 - 4));
    }

    public static final int RAYS = 16, LEVELS = 3, SECTORS = 48;
    public static final byte CLOSED = -128;

    public int cx, cz;
    /** Y of the reference floor (the solid block); the plaza level. */
    public int f;
    /** Half size (blocks) of the stored grid; the grid covers [cx-half, cx+half). */
    public int half;
    /** Covered radius: 90% of the columns within it have air from f+1 to f+58. */
    public int r0;
    /** Floor / ceiling (Y of the solid block above), relative to f, one entry per 2x2 columns. CLOSED floor = rock. */
    public byte[] floor, ceil;
    /** Solid blocks below the floor before the next void, capped at 30 (how deep a canal may be cut). */
    public byte[] under;
    /** Radial wall distance (blocks) at f+12, f+28 and f+44 for 16 rays, ray-major. */
    public int[] ray = new int[RAYS * LEVELS];
    /** Rock thickness behind the wall at mid height in 48 sectors (blocks, capped at 40). */
    public int[] thick = new int[SECTORS];
    /** A natural floor-to-ceiling rock column near the centre (block coordinates and radius), or radius 0 for none. */
    public int pillarX, pillarZ, pillarR;
    /** Lowest ceiling above the grid disc and a typical one (relative to f). */
    public int ceilMin, ceilMed;
    /** Roof height (relative to f) at the centre and the 10th percentile over the city ring (the vertical budget). */
    public int ceilCentre, ceilLow;

    /** Side of the great gate (0 north, 1 east, 2 south): where the caves outside are widest. */
    public int gate;

    /**
     * 0 for a city in a natural cavern. Otherwise the kingdom dug its own hall on the lower cave level, and the road out of
     * the great gate goes down {@code hall - 1} blocks to the caves outside.
     */
    public int hall;

    /** The plan of the grounds around this cavern, kept by {@link KSites} so that not every chunk near a kingdom works it out again. */
    volatile GPlan grounds;

    public int side() {
        return half;
    }

    int cells() {
        return half;  // grid is (2*half/2) = half cells per axis
    }

    public static KModel blank(int cx, int cz, int f, int half) {
        KModel m = new KModel();
        m.cx = cx;
        m.cz = cz;
        m.f = f;
        m.half = half;
        m.floor = new byte[half * half];
        m.ceil = new byte[half * half];
        m.under = new byte[half * half];
        java.util.Arrays.fill(m.floor, CLOSED);
        return m;
    }

    private int idx(int x, int z) {
        int gx = (x - (cx - half)) >> 1, gz = (z - (cz - half)) >> 1;
        if (gx < 0 || gz < 0 || gx >= half || gz >= half) return -1;
        return gz * half + gx;
    }

    public boolean open(int x, int z) {
        int i = idx(x, z);
        return i >= 0 && floor[i] != CLOSED;
    }

    /** Absolute Y of the floor block at a column, or Integer.MIN_VALUE for rock. */
    public int floorY(int x, int z) {
        int i = idx(x, z);
        return i < 0 || floor[i] == CLOSED ? Integer.MIN_VALUE : f + floor[i];
    }

    public int underAt(int x, int z) {
        int i = idx(x, z);
        return i < 0 || floor[i] == CLOSED ? 0 : under[i];
    }

    /** Absolute Y of the lowest roof block at a column, or Integer.MAX_VALUE for rock. */
    public int ceilY(int x, int z) {
        int i = idx(x, z);
        return i < 0 || floor[i] == CLOSED ? Integer.MAX_VALUE : f + ceil[i];
    }

    /** Distance from the centre to the wall along an angle (radians), from the open mask, at least 0, at most max. */
    public double wallDistance(double angle, double max) {
        double dx = Math.cos(angle), dz = Math.sin(angle);
        double lastOpen = 0;
        int misses = 0;
        for (double d = 0; d <= max; d += 1.0) {
            if (open((int) Math.floor(cx + dx * d), (int) Math.floor(cz + dz * d))) {
                lastOpen = d;
                misses = 0;
            } else if (++misses > 3) break;
        }
        return lastOpen;
    }

    // ---- saved with the structure piece ----

    public void save(net.minecraft.nbt.CompoundTag t) {
        t.putInt("cx", cx);
        t.putInt("cz", cz);
        t.putInt("f", f);
        t.putInt("half", half);
        t.putInt("r0", r0);
        t.putByteArray("floor", floor);
        t.putByteArray("ceil", ceil);
        t.putByteArray("under", under);
        t.putIntArray("ray", ray);
        t.putIntArray("thick", thick);
        t.putIntArray("pillar", new int[]{pillarX, pillarZ, pillarR});
        t.putIntArray("stats", new int[]{ceilMin, ceilMed, ceilCentre, ceilLow, gate, hall});
    }

    public static KModel load(net.minecraft.nbt.CompoundTag t) {
        KModel m = new KModel();
        m.cx = t.getIntOr("cx", 0);
        m.cz = t.getIntOr("cz", 0);
        m.f = t.getIntOr("f", 0);
        m.half = t.getIntOr("half", 56);
        m.r0 = t.getIntOr("r0", 40);
        m.floor = t.getByteArray("floor").orElse(new byte[m.half * m.half]);
        m.ceil = t.getByteArray("ceil").orElse(new byte[m.half * m.half]);
        m.under = t.getByteArray("under").orElse(new byte[m.half * m.half]);
        int[] r = t.getIntArray("ray").orElse(new int[RAYS * LEVELS]);
        System.arraycopy(r, 0, m.ray, 0, Math.min(r.length, m.ray.length));
        int[] th = t.getIntArray("thick").orElse(new int[SECTORS]);
        System.arraycopy(th, 0, m.thick, 0, Math.min(th.length, m.thick.length));
        int[] p = t.getIntArray("pillar").orElse(new int[3]);
        m.pillarX = p.length > 0 ? p[0] : 0;
        m.pillarZ = p.length > 1 ? p[1] : 0;
        m.pillarR = p.length > 2 ? p[2] : 0;
        int[] st = t.getIntArray("stats").orElse(new int[4]);
        m.ceilMin = st.length > 0 ? st[0] : 58;
        m.ceilMed = st.length > 1 ? st[1] : 66;
        m.ceilCentre = st.length > 2 ? st[2] : 66;
        m.ceilLow = st.length > 3 ? st[3] : 60;
        m.gate = st.length > 4 ? st[4] : 0;
        m.hall = st.length > 5 ? st[5] : 0;
        return m;
    }
}
