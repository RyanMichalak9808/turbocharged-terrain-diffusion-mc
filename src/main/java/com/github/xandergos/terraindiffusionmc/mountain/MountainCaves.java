package com.github.xandergos.terraindiffusionmc.mountain;

import com.github.xandergos.terraindiffusionmc.underlands.UnderlandsLayout;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.IntBinaryOperator;

/**
 * Themed rooms inside mountains: crystal caverns, waterfall lakes and magma caves, in the
 * rock between sea level and the summit, where the plain cave tiers used to be all there was.
 *
 * <p>This class only plans the rooms and carves them into the cave field, as a Java step after
 * Turbine and the mining strata, so the Turbine kernel and its ONNX graph are unchanged and both back
 * ends agree. It uses no Minecraft classes; {@link MountainCaveDecor} places the blocks. Everything a
 * room contains is worked out here from the seed and the terrain, so each chunk can build its own
 * share without looking at its neighbours.</p>
 *
 * <p>Rooms sit on a {@value #CELL}-block grid, up to {@value #MAX_STACK} above each other in tall
 * mountains. A room has a domed roof over a nearly flat floor, needs {@value #COVER} blocks of rock
 * above it, and gets tunnels to the nearest natural caves and, where the surface is in reach, one that
 * opens to daylight.</p>
 */
public final class MountainCaves {
    /** Room grid in blocks. */
    public static final int CELL = 160;
    static final int MAX_STACK = 3;
    /** Rock kept between a room's roof and the lowest surface above it. */
    static final int COVER = 14;
    /** A room's centre stays this far inside its cell. */
    private static final int INSET = 34;
    /** Thickness of the rock kept under a room. */
    private static final int FLOOR = 12;
    /** Longest tunnel from a room's wall. */
    private static final int MAX_TUNNEL = 64;
    /** Lowest room floor: above sea level, so no aquifer, river or lake can reach it. */
    private static final int ABOVE_SEA = 4;
    static final int MIN_HEIGHT = 15;
    static final float MIN_RADIUS = 15, MAX_RADIUS = 34;
    /** Farthest anything of a room reaches from its cell. */
    static final int REACH = (int) (MAX_RADIUS * 1.25f) + MAX_TUNNEL + 12 - INSET;
    private static final float FAR = 10f;

    public enum Theme { CRYSTAL, WATERFALL, MAGMA }

    /** A tapering crystal from its root (inside the rock) along a unit direction. */
    public record Crystal(float x, float y, float z, float dx, float dy, float dz, float length, float radius, int palette) {
        /** How far along the axis a point lies (0..length) when it is inside the crystal, or -1. */
        float along(float px, float py, float pz) {
            float vx = px - x, vy = py - y, vz = pz - z;
            float t = vx * dx + vy * dy + vz * dz;
            if (t < 0 || t > length) return -1;
            float ox = vx - dx * t, oy = vy - dy * t, oz = vz - dz * t;
            float r = radiusAt(t);
            return ox * ox + oy * oy + oz * oz <= r * r ? t : -1;
        }

        float radiusAt(float t) {
            float taper = length * 0.55f;
            return t < taper ? radius : Math.max(0.6f, radius * (length - t) / (length - taper));
        }

        float axisDistance(float px, float py, float pz) {
            float vx = px - x, vy = py - y, vz = pz - z;
            float t = vx * dx + vy * dy + vz * dz;
            float ox = vx - dx * t, oy = vy - dy * t, oz = vz - dz * t;
            return (float) Math.sqrt(ox * ox + oy * oy + oz * oz);
        }
    }

    /** One tunnel: path points and radius. {@code daylight} tunnels open onto the mountainside. */
    public record Tunnel(float[] x, float[] y, float[] z, float radius, boolean daylight) {
    }

    /** One planned room. */
    public static final class Room {
        public final Theme theme;
        /** Centre column, and Y of the lowest air blocks (the block below is floor). */
        public final int x, z, floorY;
        public final float radiusX, radiusZ, height;
        final float phase1, phase2;
        final long seed;
        /** Lake or lava pool (waterfall and magma rooms): centre, mean radius, depth, Y of the top liquid block. */
        final float lakeX, lakeZ, lakeRadius, lakeDepth;
        final int lakeY;
        /** Waterfall or lava fall columns, {x, z}. */
        final int[][] falls;
        final Crystal[] crystals;
        final Tunnel[] tunnels;
        final int minX, maxX, minZ, maxZ;               // the room itself
        final int allMinX, allMaxX, allMinZ, allMaxZ;   // with its tunnels
        final int minY, maxY;

        Room(Theme theme, int x, int z, int floorY, float radiusX, float radiusZ, float height, float phase1, float phase2, long seed,
             float lakeX, float lakeZ, float lakeRadius, float lakeDepth, int[][] falls, Crystal[] crystals, Tunnel[] tunnels) {
            this.theme = theme;
            this.x = x;
            this.z = z;
            this.floorY = floorY;
            this.radiusX = radiusX;
            this.radiusZ = radiusZ;
            this.height = height;
            this.phase1 = phase1;
            this.phase2 = phase2;
            this.seed = seed;
            this.lakeX = lakeX;
            this.lakeZ = lakeZ;
            this.lakeRadius = lakeRadius;
            this.lakeDepth = lakeDepth;
            this.lakeY = floorY - 2;
            this.falls = falls;
            this.crystals = crystals;
            this.tunnels = tunnels;
            int rx = (int) Math.ceil(radiusX * 1.22f) + 4, rz = (int) Math.ceil(radiusZ * 1.22f) + 4;
            minX = x - rx;
            maxX = x + rx;
            minZ = z - rz;
            maxZ = z + rz;
            float ax0 = minX, ax1 = maxX, az0 = minZ, az1 = maxZ, y0 = floorY - 12, y1 = floorY + height + 12;
            for (Tunnel t : tunnels) {
                for (int i = 0; i < t.x().length; i++) {
                    float r = t.radius() + 10;
                    ax0 = Math.min(ax0, t.x()[i] - r);
                    ax1 = Math.max(ax1, t.x()[i] + r);
                    az0 = Math.min(az0, t.z()[i] - r);
                    az1 = Math.max(az1, t.z()[i] + r);
                    y0 = Math.min(y0, t.y()[i] - r);
                    y1 = Math.max(y1, t.y()[i] + r);
                }
            }
            allMinX = (int) Math.floor(ax0);
            allMaxX = (int) Math.ceil(ax1);
            allMinZ = (int) Math.floor(az0);
            allMaxZ = (int) Math.ceil(az1);
            minY = (int) Math.floor(y0);
            maxY = (int) Math.ceil(y1);
        }

        /** Horizontal distance from the centre over the room's outline radius in that direction. */
        float spread(float px, float pz) {
            float dx = (px - x) / radiusX, dz = (pz - z) / radiusZ;
            float h = (float) Math.sqrt(dx * dx + dz * dz);
            if (h < 0.6f) return h; // the outline only matters near the walls
            float a = (float) Math.atan2(dz, dx);
            float f = 1 + 0.13f * (float) Math.sin(3 * a + phase1) + 0.07f * (float) Math.sin(5 * a + phase2);
            return h / f;
        }

        /** Blocks from a point to the room's edge: negative inside. */
        float distance(float px, float py, float pz) {
            float floor = floorY + 0.8f * (float) (Math.sin(px * 0.21f + phase1) + Math.sin(pz * 0.19f + phase2)) - py;
            if (floor > 14) return floor;
            float h = spread(px, pz), v = Math.max(0, py - floorY) / height;
            float dome = ((float) Math.sqrt(h * h + v * v) - 1) * Math.min(height, Math.min(radiusX, radiusZ));
            return Math.max(dome, floor);
        }

        /** Distance from the lake's centre over the lake's outline radius in that direction. */
        float lakeSpread(float px, float pz) {
            float dx = px - lakeX, dz = pz - lakeZ;
            float h = (float) Math.sqrt(dx * dx + dz * dz);
            float a = (float) Math.atan2(dz, dx);
            return h / (lakeRadius * (1 + 0.14f * (float) Math.sin(2 * a + phase2) + 0.06f * (float) Math.sin(5 * a + phase1)));
        }

        boolean hasLake() {
            return lakeRadius > 0;
        }

        public String describe() {
            boolean light = false;
            for (Tunnel t : tunnels) light |= t.daylight();
            return String.format(java.util.Locale.ROOT, "%s at %d %d %d, %dx%d, %d high, %d tunnels%s", theme.name().toLowerCase(java.util.Locale.ROOT),
                    x, floorY, z, Math.round(radiusX * 2), Math.round(radiusZ * 2), Math.round(height), tunnels.length,
                    light ? " (one to daylight)" : "");
        }

        /** The mouth of the daylight tunnel, or null. */
        public int[] mouth() {
            for (Tunnel t : tunnels) {
                int n = t.x().length - 1;
                if (t.daylight()) return new int[]{Math.round(t.x()[n]), Math.round(t.y()[n]), Math.round(t.z()[n])};
            }
            return null;
        }
    }

    /** Whether something else owns an area (block box minX, minZ, maxX, maxZ), so no room may be put there. */
    @FunctionalInterface
    public interface Blocked {
        boolean test(int minX, int minZ, int maxX, int maxZ);
    }

    /** The cave field before the rooms: negative is air. */
    @FunctionalInterface
    public interface Field {
        float at(int x, float y, int z);
    }

    /** Whether a column stands on volcanic rock. */
    @FunctionalInterface
    public interface Volcanic {
        boolean test(int x, int z);
    }

    private static final Room[] NONE = new Room[0];
    private static volatile MountainCaves current;

    private final long seed;
    private final UnderlandsLayout layout;
    private final double chance;
    private final IntBinaryOperator surface;
    private final Field field;
    private final Volcanic volcanic;
    private final Blocked blocked;
    private final ConcurrentHashMap<Long, Room[]> cells = new ConcurrentHashMap<>();

    /** @param frequency {@code caves.mountain_rooms}: 1 is the default, 0 is off */
    public MountainCaves(long seed, UnderlandsLayout layout, double frequency, IntBinaryOperator surface, Field field,
                         Volcanic volcanic, Blocked blocked) {
        this.seed = seed ^ 0x6D6F_756E_7461_696EL; // "mountain"
        this.layout = layout;
        this.chance = Math.max(0, Math.min(1, 0.8 * frequency));
        this.surface = surface;
        this.field = field;
        this.volcanic = volcanic;
        this.blocked = blocked;
    }

    public static void configure(MountainCaves caves) {
        current = caves;
    }

    /** The rooms of the loaded world, or null when off or before a world is loaded. */
    public static MountainCaves current() {
        return current;
    }

    // ------------------------------------------------------------------------------------------
    // Carving

    /** Carves the rooms into {@code cave} (negative = air) for {@code n} points. */
    public void carve(int n, int[] bx, float[] y, int[] bz, float[] surf, float[] cave) {
        if (n == 0) return;
        int x0 = Integer.MAX_VALUE, x1 = Integer.MIN_VALUE, z0 = Integer.MAX_VALUE, z1 = Integer.MIN_VALUE;
        float top = -Float.MAX_VALUE;
        for (int i = 0; i < n; i++) {
            x0 = Math.min(x0, bx[i]);
            x1 = Math.max(x1, bx[i]);
            z0 = Math.min(z0, bz[i]);
            z1 = Math.max(z1, bz[i]);
            top = Math.max(top, y[i]);
        }
        if (top < layout.seaLevel() - 10) return;
        List<Room> near = near(x0, z0, x1, z1);
        if (near.isEmpty()) return;
        int sea = layout.seaLevel();
        for (int i = 0; i < n; i++) {
            float py = y[i];
            if (surf[i] < sea + 2) continue;
            // First a floor under every room, where a natural cave runs below it.
            for (Room r : near) {
                if (py > r.floorY + 2 || py < r.floorY - FLOOR || bx[i] < r.minX || bx[i] > r.maxX || bz[i] < r.minZ || bz[i] > r.maxZ) continue;
                if (r.spread(bx[i], bz[i]) < 1.05f) cave[i] = Math.max(cave[i], Math.min(r.floorY - py, py - r.floorY + FLOOR) / 8f);
            }
            float d = FAR;
            for (Room r : near) {
                if (py < r.minY || py > r.maxY || bx[i] < r.allMinX || bx[i] > r.allMaxX || bz[i] < r.allMinZ || bz[i] > r.allMaxZ) continue;
                d = Math.min(d, density(r, bx[i], py, bz[i]));
            }
            if (d < FAR) cave[i] = Math.min(cave[i], Math.max(-1.5f, Math.min(1.5f, d)));
        }
    }

    private static float density(Room r, float x, float y, float z) {
        float best = FAR * 8;
        if (x >= r.minX && x <= r.maxX && z >= r.minZ && z <= r.maxZ) best = r.distance(x, y, z);
        for (Tunnel t : r.tunnels) {
            for (int i = 0; i + 1 < t.x().length; i++) {
                float ax = t.x()[i], ay = t.y()[i], az = t.z()[i];
                float dx = t.x()[i + 1] - ax, dy = t.y()[i + 1] - ay, dz = t.z()[i + 1] - az;
                float u = ((x - ax) * dx + (y - ay) * dy + (z - az) * dz) / (dx * dx + dy * dy + dz * dz);
                u = Math.max(0, Math.min(1, u));
                float cx = ax + dx * u - x, cy = (ay + dy * u - y) * 1.2f, cz = az + dz * u - z;
                best = Math.min(best, (float) Math.sqrt(cx * cx + cy * cy + cz * cz) - t.radius());
            }
        }
        return best / 8f;
    }

    /** Rooms whose bounds (with tunnels) touch the box. */
    public List<Room> near(int x0, int z0, int x1, int z1) {
        List<Room> out = new ArrayList<>(4);
        for (int cz = Math.floorDiv(z0 - REACH, CELL); cz <= Math.floorDiv(z1 + REACH, CELL); cz++) {
            for (int cx = Math.floorDiv(x0 - REACH, CELL); cx <= Math.floorDiv(x1 + REACH, CELL); cx++) {
                for (Room r : cell(cx, cz)) {
                    if (r.allMaxX >= x0 && r.allMinX <= x1 && r.allMaxZ >= z0 && r.allMinZ <= z1) out.add(r);
                }
            }
        }
        return out;
    }

    // ------------------------------------------------------------------------------------------
    // Planning

    /** The rooms of one grid cell. The same for the same seed and terrain, whichever thread asks. */
    public Room[] cell(int cx, int cz) {
        long key = ((long) cx << 32) ^ (cz & 0xFFFFFFFFL);
        Room[] r = cells.get(key);
        if (r == null) {
            r = plan(cx, cz);
            if (cells.size() > 65536) cells.clear();
            cells.put(key, r);
        }
        return r;
    }

    private Room[] plan(int cx, int cz) {
        Rng cellRng = new Rng(seed, cx, cz, 0);
        if (cellRng.next() >= chance) return NONE;
        int low = layout.seaLevel() + ABOVE_SEA;
        int mx = cx * CELL + CELL / 2, mz = cz * CELL + CELL / 2;
        // Lowlands and sea: one lookup and done.
        int tallest = surface.applyAsInt(mx, mz);
        if (tallest < low) return NONE;
        for (int d = 0; d < 4; d++) {
            tallest = Math.max(tallest, surface.applyAsInt(mx + (d & 1) * 80 - 40, mz + (d >> 1) * 80 - 40));
        }
        int span = tallest - COVER - low;
        if (span < MIN_HEIGHT) return NONE;
        int stack = Math.min(MAX_STACK, 1 + span / 110);
        List<Room> out = new ArrayList<>(stack);
        for (int k = 0; k < stack; k++) {
            Room r = planRoom(new Rng(seed, cx, cz, 1 + k), cx, cz, low + span * k / stack, low + span * (k + 1) / stack);
            if (r != null) out.add(r);
        }
        return out.isEmpty() ? NONE : out.toArray(new Room[0]);
    }

    private Room planRoom(Rng r, int cx, int cz, int lowY, int highY) {
        int x = cx * CELL + INSET + (int) (r.next() * (CELL - 2 * INSET));
        int z = cz * CELL + INSET + (int) (r.next() * (CELL - 2 * INSET));
        float size = 17 + 1.5f * layout.scale() + r.next() * 11;
        float squash = 0.8f + 0.4f * r.next();
        // Shrink until the rock above is thick enough everywhere over the room.
        int roof = 0;
        while (size >= MIN_RADIUS) {
            int m = surface.applyAsInt(x, z);
            for (int d = 0; d < 8 && m > lowY; d++) {
                double a = d * Math.PI / 4;
                m = Math.min(m, surface.applyAsInt(x + (int) Math.round(Math.cos(a) * size * 1.1), z + (int) Math.round(Math.sin(a) * size * 1.1)));
            }
            roof = Math.min(m - COVER, highY + 20);
            if (roof - lowY >= Math.max(MIN_HEIGHT, size * 0.7f)) break;
            size -= 4;
        }
        if (size < MIN_RADIUS) return null;
        float height = Math.min(Math.min(roof - lowY, 44), size * (0.75f + 0.4f * r.next()));
        height = Math.max(MIN_HEIGHT, height);
        int slack = (int) (roof - lowY - height);
        float low = r.next();
        int floorY = lowY + (int) (slack * low * low);
        float rx = Math.min(MAX_RADIUS, size * (float) Math.sqrt(squash)), rz = Math.min(MAX_RADIUS, size / (float) Math.sqrt(squash));
        // Not inside a hollow mountain or a cavern that is already there: count the rock in the middle.
        int air = 0;
        for (int i = 0; i < 9; i++) {
            if (field.at(x + (i % 3 - 1) * 10, floorY + height * 0.4f, z + (i / 3 - 1) * 10) < 0) air++;
        }
        if (air > 5) return null;
        // Nor over one: a few holes in the floor are filled when it is carved, a missing floor is not.
        air = 0;
        for (int i = 0; i < 9; i++) {
            if (field.at(x + Math.round((i % 3 - 1) * size * 0.55f), floorY - 5, z + Math.round((i / 3 - 1) * size * 0.55f)) < 0) air++;
        }
        if (air > 3) return null;
        int pad = (int) (size * 1.25f) + 4;
        if (blocked.test(x - pad, z - pad, x + pad, z + pad)) return null;

        float pick = r.next();
        Theme theme = volcanic.test(x, z)
                ? pick < 0.65f ? Theme.MAGMA : pick < 0.85f ? Theme.CRYSTAL : Theme.WATERFALL
                : pick < 0.38f ? Theme.CRYSTAL : pick < 0.74f ? Theme.WATERFALL : Theme.MAGMA;
        float phase1 = r.next() * 6.283f, phase2 = r.next() * 6.283f;
        long roomSeed = r.nextLong();
        float inner = Math.min(rx, rz);
        float lakeR = 0, lakeD = 0, lakeX = x, lakeZ = z;
        int[][] falls = new int[0][];
        if (theme != Theme.CRYSTAL) {
            float a = r.next() * 6.283f, off = inner * 0.12f * r.next();
            lakeX = x + (float) Math.cos(a) * off;
            lakeZ = z + (float) Math.sin(a) * off;
            lakeR = inner * (theme == Theme.WATERFALL ? 0.5f : 0.42f);
            lakeD = theme == Theme.WATERFALL ? 3 + r.next() * 3 : 2 + r.next() * 2;
            falls = planFalls(r, theme, lakeX, lakeZ, lakeR);
        }
        Room bare = new Room(theme, x, z, floorY, rx, rz, height, phase1, phase2, roomSeed, lakeX, lakeZ, lakeR, lakeD, falls,
                new Crystal[0], new Tunnel[0]);
        Tunnel[] tunnels = planTunnels(r, bare);
        Crystal[] crystals = theme == Theme.CRYSTAL ? planCrystals(r, bare, tunnels) : bare.crystals;
        return new Room(theme, x, z, floorY, rx, rz, height, phase1, phase2, roomSeed, lakeX, lakeZ, lakeR, lakeD, falls, crystals, tunnels);
    }

    /** Curtains of falling water (or a couple of narrow lava falls) that land inside the lake. */
    private static int[][] planFalls(Rng r, Theme theme, float lakeX, float lakeZ, float lakeR) {
        java.util.LinkedHashSet<Long> cells = new java.util.LinkedHashSet<>();
        int count = theme == Theme.WATERFALL ? 2 + (int) (r.next() * 2.5f) : 1 + (int) (r.next() * 2);
        float a0 = r.next() * 6.283f;
        for (int k = 0; k < count; k++) {
            float a = a0 + k * 6.283f / count + (r.next() - 0.5f) * 0.6f;
            float dist = lakeR * (0.35f + 0.22f * r.next());
            float fx = lakeX + (float) Math.cos(a) * dist, fz = lakeZ + (float) Math.sin(a) * dist;
            int half = theme == Theme.WATERFALL ? 1 + (int) (r.next() * 2) : 0;
            float tx = -(float) Math.sin(a), tz = (float) Math.cos(a);
            for (float w = -half; w <= half; w += 0.5f) {
                int bx = Math.round(fx + tx * w), bz = Math.round(fz + tz * w);
                cells.add(((long) bx << 32) ^ (bz & 0xFFFFFFFFL));
            }
        }
        int[][] out = new int[cells.size()][];
        int i = 0;
        for (long c : cells) out[i++] = new int[]{(int) (c >> 32), (int) c};
        return out;
    }

    private Crystal[] planCrystals(Rng r, Room room, Tunnel[] tunnels) {
        List<Crystal> out = new ArrayList<>();
        float inner = Math.min(room.radiusX, room.radiusZ);
        int groups = 6 + Math.round(inner * 0.32f);
        for (int g = 0; g < groups; g++) {
            boolean ceiling = g > 0 && r.next() < 0.36f;
            boolean giant = g == 0;
            float a = r.next() * 6.283f, u = giant ? 0.25f * r.next() : 0.3f + 0.6f * (float) Math.sqrt(r.next());
            float gx = room.x + (float) Math.cos(a) * u * room.radiusX * 0.85f;
            float gz = room.z + (float) Math.sin(a) * u * room.radiusZ * 0.85f;
            int members = giant ? 5 : 2 + (int) (r.next() * 3);
            int palette = (int) (r.next() * 4);
            for (int m = 0; m < members; m++) {
                float bx = gx + (r.next() - 0.5f) * 3, bz = gz + (r.next() - 0.5f) * 3;
                float h = room.spread(bx, bz);
                if (h > 0.95f) continue;
                float roof = room.height * (float) Math.sqrt(1 - h * h);
                float by = ceiling ? room.floorY + roof + 3 : room.floorY - 3;
                if (roof < 8) continue;
                float tilt = (giant ? 0.12f : 0.2f) + r.next() * (giant ? 0.35f : 0.55f), heading = m * 6.283f / members + r.next() * 1.2f;
                float sin = (float) Math.sin(tilt);
                float dx = sin * (float) Math.cos(heading), dz = sin * (float) Math.sin(heading);
                float dy = (float) Math.cos(tilt) * (ceiling ? -1 : 1);
                float len = 3 + Math.min(roof * (giant ? 0.75f : 0.5f), (giant ? 13 : 5) + r.next() * (giant ? 10 : 8));
                float radius = giant ? 1.7f + r.next() * 0.9f : 0.95f + r.next() * 0.75f;
                // The root must be rock, or the crystal would float over a cave that joins the room here.
                if (field.at(Math.round(bx), by, Math.round(bz)) <= 0.05f || inTunnel(tunnels, bx, by, bz)) continue;
                out.add(new Crystal(bx, by, bz, dx, dy, dz, len, radius, palette));
            }
        }
        return out.toArray(new Crystal[0]);
    }

    private static boolean inTunnel(Tunnel[] tunnels, float x, float y, float z) {
        for (Tunnel t : tunnels) {
            for (int i = 0; i < t.x().length; i++) {
                if (Math.hypot(t.x()[i] - x, t.z()[i] - z) < t.radius() + 3 && Math.abs(t.y()[i] - y) < t.radius() + 4) return true;
            }
        }
        return false;
    }

    /** One tunnel to daylight where the surface is in reach, and up to two into natural caves. */
    private Tunnel[] planTunnels(Rng r, Room room) {
        List<Tunnel> out = new ArrayList<>(3);
        float radius = 3.4f + 0.2f * layout.scale();
        float a0 = r.next() * 6.283f;
        float y0 = room.floorY + radius * 0.75f;
        int sea = layout.seaLevel();
        // Daylight: level if the mountainside is near, else climbing up to about 30 degrees to reach it.
        for (float climb = 0; climb < 0.6f && out.isEmpty(); climb += 0.28f) {
            float bestA = 0, bestLen = Float.MAX_VALUE;
            for (int h = 0; h < 12; h++) {
                float a = a0 + h * 6.283f / 12, edge = edge(room, a);
                for (float d = 8; d <= MAX_TUNNEL && d < bestLen; d += 6) {
                    int px = room.x + Math.round((float) Math.cos(a) * (edge + d)), pz = room.z + Math.round((float) Math.sin(a) * (edge + d));
                    int s = surface.applyAsInt(px, pz);
                    if (s >= y0 + climb * d - 1) continue;
                    if (s >= sea + 2) {
                        bestLen = d;
                        bestA = a;
                    }
                    break;
                }
            }
            if (bestLen <= MAX_TUNNEL) out.add(tunnel(r, room, bestA, bestLen + 3, y0, climb * (bestLen + 3), radius, true));
        }
        // Natural caves: headings (away from the daylight tunnel) whose far end is open air in the cave field.
        for (int h = 0; h < 10 && out.size() < 3; h++) {
            float a = a0 + 0.3f + h * 6.283f / 10, edge = edge(room, a);
            if (tooClose(out, room, a)) continue;
            float rise = (r.next() - 0.5f) * 0.5f;
            for (float d = 10; d <= 46; d += 6) {
                int px = room.x + Math.round((float) Math.cos(a) * (edge + d)), pz = room.z + Math.round((float) Math.sin(a) * (edge + d));
                float py = Math.max(sea + 3 + radius, y0 + rise * d);
                if (field.at(px, py, pz) < -0.12f) {
                    out.add(tunnel(r, room, a, d + 2, y0, py - y0, radius, false));
                    break;
                }
            }
        }
        if (out.isEmpty()) longWayOut(r, room, a0, y0, radius, out);
        return out.toArray(new Tunnel[0]);
    }

    /** A room with no way in yet: looks further and at more slopes for the nearest natural cave. */
    private void longWayOut(Rng r, Room room, float a0, float y0, float radius, List<Tunnel> out) {
        float lowest = layout.seaLevel() + 3 + radius;
        for (float d = 10; d <= MAX_TUNNEL; d += 6) {
            for (int h = 0; h < 12; h++) {
                float a = a0 + h * 6.283f / 12, edge = edge(room, a);
                int px = room.x + Math.round((float) Math.cos(a) * (edge + d)), pz = room.z + Math.round((float) Math.sin(a) * (edge + d));
                for (int k = 0; k < 5; k++) {
                    float py = Math.max(lowest, y0 + d * 0.3f * (k % 2 == 0 ? k / 2 : -(k / 2 + 1)));
                    if (field.at(px, py, pz) < -0.05f) {
                        out.add(tunnel(r, room, a, d + 3, y0, py - y0, radius, false));
                        return;
                    }
                }
            }
        }
    }

    private static boolean tooClose(List<Tunnel> tunnels, Room room, float a) {
        for (Tunnel t : tunnels) {
            int n = t.x().length - 1;
            double b = Math.atan2(t.z()[n] - room.z, t.x()[n] - room.x);
            double d = Math.abs(Math.IEEEremainder(a - b, Math.PI * 2));
            if (d < 1.0) return true;
        }
        return false;
    }

    private static float edge(Room room, float a) {
        float c = (float) Math.cos(a) / room.radiusX, s = (float) Math.sin(a) / room.radiusZ;
        return 0.92f / (float) Math.sqrt(c * c + s * s);
    }

    private static Tunnel tunnel(Rng r, Room room, float a, float length, float y0, float rise, float radius, boolean daylight) {
        int n = 7;
        float[] x = new float[n], y = new float[n], z = new float[n];
        float start = edge(room, a) * 0.8f, end = edge(room, a) + length;
        float bend = (r.next() - 0.5f) * 0.3f * length;
        float cos = (float) Math.cos(a), sin = (float) Math.sin(a);
        for (int i = 0; i < n; i++) {
            float t = i / (float) (n - 1), d = start + (end - start) * t;
            float side = bend * (float) Math.sin(Math.PI * t);
            x[i] = room.x + cos * d - sin * side;
            z[i] = room.z + sin * d + cos * side;
            y[i] = y0 + rise * t;
        }
        return new Tunnel(x, y, z, radius, daylight);
    }

    /** Small counter-based generator: same values for the same seed, cell and slot on every machine. */
    static final class Rng {
        private long state;

        Rng(long seed, int cx, int cz, int slot) {
            state = mix(seed ^ mix(((long) cx << 32) ^ (cz & 0xFFFFFFFFL)) ^ (slot * 0xD6E8FEB86659FD93L));
        }

        long nextLong() {
            state += 0x9E3779B97F4A7C15L;
            return mix(state);
        }

        float next() {
            return (nextLong() >>> 40) / (float) (1L << 24);
        }

        static long mix(long z) {
            z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
            z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
            return z ^ (z >>> 31);
        }
    }
}
