package com.github.xandergos.terraindiffusionmc.underlands;

import java.util.function.IntBinaryOperator;

/**
 * Scale-aware mining strata (3.10.0, "Deep Shafts"): a Java step on the Turbine v3 cave field that
 * runs right after Turbine (GPU or Java) and before the surface entrances, so both back ends get the
 * same result and the Turbine kernel and its ONNX graph stay unchanged.
 *
 * <p>Everything is placed by normalized depth so it scales with the world: {@code u} is 0 at the
 * underlands ceiling ({@link UnderlandsLayout#topY()}) and 1 at their floor, {@code h} is 0 at sea
 * level and 1 at the scale's tallest peaks ({@link UnderlandsLayout#peakY()}).</p>
 * <ul>
 *   <li><b>Upper crust shelf</b>: no caves from {@code seaLevel - 16} down to the underlands
 *   ceiling, so there is solid stone and deepslate for branch mining under most land
 *   (y 47 to about -37 at scale 3). Entrances, ravines and shafts still cut through it.</li>
 *   <li><b>Mid-crust shelf</b>: a solid slab at {@code u} 0.42-0.56 that divides the upper and the
 *   deep underlands. Left out where the underlands are under 140 blocks tall (scales 1 and 2).</li>
 *   <li><b>Cavern overhangs and grottos</b>: in the bands {@code u} 0.18-0.34 and 0.66-0.82 the
 *   cavern walls get a stratified wave: every 16 blocks a rock ledge juts out over a recess, and
 *   in some regions the recesses deepen into lookout grottos.</li>
 *   <li><b>Tectonic ravines</b>: long, warped 2D ridged-noise gorges 5-14 blocks wide, V-shaped,
 *   open to the sky, never deeper than 12 blocks above the underlands ceiling and kept away from
 *   the sea and lakes.</li>
 * </ul>
 * <p>The block decisions for ravine wall seams and alpine mountain-core ores live here too
 * ({@link #ravineSeam}, {@link #alpineOre}) so the material rule and offline tools share them.</p>
 */
public final class MiningStrata {
    /** Which parts are on. {@code ravines} scales how much land has ravines (1 = default, 0 = off). */
    public record Options(boolean upperShelf, boolean midShelf, boolean overhangs, double ravines, boolean alpineOres) {
        public static final Options ALL = new Options(true, true, true, 1.0, true);

        boolean any() {
            return upperShelf || midShelf || overhangs || ravines > 0 || alpineOres;
        }
    }

    /** Underlands shorter than this get no mid-crust shelf (scales 1 and 2). */
    public static final int MID_SHELF_MIN_HEIGHT = 140;
    public static final float MID_TOP_U = 0.42f, MID_BOTTOM_U = 0.56f;
    static final float[][] OVERHANG_BANDS = {{0.18f, 0.34f}, {0.66f, 0.82f}};
    /** Ravine floors stay at least this far above the underlands ceiling. */
    public static final int RAVINE_CLEARANCE = 12;

    private static volatile MiningStrata current;

    final long seed;
    final UnderlandsLayout layout;
    final Options options;
    private final IntBinaryOperator surface;
    final int upperTop, upperBottom;
    final boolean hasMid;
    final float midTop, midBottom;
    final int peakY;
    private final float ravineWavelength;
    /**
     * Share of alpine seam blocks that are ore. Bigger worlds have taller (bulkier) peaks, so the
     * share drops with the scale to keep ore per chunk in line with the 3.8.5 rebalance.
     */
    private final float alpineChance;

    public MiningStrata(long seed, UnderlandsLayout layout, Options options, IntBinaryOperator surface) {
        this.seed = seed;
        this.layout = layout;
        this.options = options;
        this.surface = surface;
        this.upperTop = layout.seaLevel() - 16;
        this.upperBottom = layout.topY() + 4;
        int h = layout.underlandsHeight();
        this.hasMid = options.midShelf() && h >= MID_SHELF_MIN_HEIGHT;
        this.midTop = layout.topY() - MID_TOP_U * h;
        this.midBottom = layout.topY() - MID_BOTTOM_U * h;
        this.peakY = layout.peakY();
        this.ravineWavelength = 300f + 50f * layout.scale();
        this.alpineChance = 0.04f * Math.min(1f, 3f / layout.scale());
    }

    public static void configure(MiningStrata strata) {
        current = strata != null && strata.options.any() ? strata : null;
    }

    /** The strata of the loaded world, or null when all parts are off or no world is loaded. */
    public static MiningStrata current() {
        return current;
    }

    public UnderlandsLayout layout() {
        return layout;
    }

    public Options options() {
        return options;
    }

    /** Normalized underlands depth: 0 at the ceiling, 1 at the floor. */
    public float u(float y) {
        return (layout.topY() - y) / Math.max(1f, layout.underlandsHeight());
    }

    /** Normalized height: 0 at sea level, 1 at this scale's tallest peaks. */
    public float h(float y) {
        return (y - layout.seaLevel()) / Math.max(1f, peakY - layout.seaLevel());
    }

    public boolean hasMidShelf() {
        return hasMid;
    }

    public float midTop() {
        return midTop;
    }

    public float midBottom() {
        return midBottom;
    }

    // ------------------------------------------------------------------------------------------
    // Cave field

    /**
     * Applies the strata to the cave channel ({@code cave}, negative = air, about 1/8 per block)
     * for {@code n} points. Points of one column should be consecutive (as in a chunk volume) so
     * the column values are computed once.
     */
    public void apply(int n, int[] bx, float[] y, int[] bz, float[] surf, float[] cave) {
        int lastX = Integer.MIN_VALUE, lastZ = Integer.MIN_VALUE;
        float lastS = Float.NaN;
        Ravine rav = null;
        float ledgeAmp = 0, grotto = 0;
        for (int i = 0; i < n; i++) {
            float py = y[i], c = cave[i];
            if (bx[i] != lastX || bz[i] != lastZ || surf[i] != lastS) {
                lastX = bx[i];
                lastZ = bz[i];
                lastS = surf[i];
                rav = options.ravines() > 0 ? ravine(lastX, lastZ, lastS) : null;
                if (options.overhangs()) {
                    ledgeAmp = 0.6f + 0.4f * noise2(seed ^ 0x4C454447L, lastX / 70f, lastZ / 70f);
                    grotto = noise2(seed ^ 0x47524F54L, lastX / 110f, lastZ / 110f);
                }
            }
            if (options.overhangs()) c = overhang(c, py, ledgeAmp, grotto);
            if (options.upperShelf()) {
                float d = Math.min(py - upperBottom, upperTop - py);
                if (d >= -1) c = Math.max(c, (d + 1) / 8f);
            }
            if (hasMid) {
                float d = Math.min(py - midBottom, midTop - py);
                if (d >= -1) c = Math.max(c, (d + 1) / 8f);
            }
            if (rav != null) c = Math.min(c, Math.max(-1.5f, rav.density(py, lastS)));
            cave[i] = c;
        }
    }

    /**
     * Stratified wall wave: near cavern walls (|cave| small), alternate ledges and recesses every 16
     * blocks (the cave field is sampled every 8 blocks, so the wave peaks on every other corner).
     */
    private float overhang(float c, float y, float amp, float grotto) {
        float u = u(y);
        float band = 0;
        for (float[] b : OVERHANG_BANDS) {
            if (u > b[0] && u < b[1]) {
                float edge = Math.min(u - b[0], b[1] - u) / 0.03f;
                band = Math.max(band, Math.min(1f, edge));
            }
        }
        if (band <= 0) return c;
        float wall = 1f - smooth((Math.abs(c) - 0.05f) / 0.4f);
        if (wall <= 0) return c;
        float wave = (float) Math.cos(Math.PI * y / 8.0);
        float k = band * wall * amp;
        if (wave > 0) return c + 0.34f * k * wave;                 // ledge juts out
        float deepen = grotto > 0.25f ? 1.7f : 1f;                 // lookout grotto
        return c + 0.22f * k * wave * deepen;                      // recess under it
    }

    /** One column's ravine, or null when there is none nearby. */
    public Ravine ravine(int x, int z, float surf) {
        if (options.ravines() <= 0) return null;
        int sea = layout.seaLevel();
        if (surf < sea + 6) return null;
        float freq = (float) Math.min(2.5, options.ravines());
        // Regions with ravines: about a third of the land at 1x.
        float t0 = 0.48f - 0.16f * freq;
        float m = noise2(seed ^ 0x52454749L, x / (ravineWavelength * 2.4f), z / (ravineWavelength * 2.4f));
        float region = smooth((m - t0) / 0.18f);
        if (region <= 0) return null;
        float n = ridge(x, z);
        float gx = (ridge(x + 2, z) - ridge(x - 2, z)) / 4f;
        float gz = (ridge(x, z + 2) - ridge(x, z - 2)) / 4f;
        float g = (float) Math.sqrt(gx * gx + gz * gz);
        float dist = Math.abs(n) / Math.max(g, 1e-5f);
        float halfW = 2.5f + 4.5f * (0.5f + 0.5f * noise2(seed ^ 0x57494454L, x / 90f, z / 90f));
        if (dist > halfW + 16) return null;
        // Keep away from the sea, rivers and lakes so nothing drains into a gorge.
        int coast = Math.min(Math.min(surface.applyAsInt(x + 20, z), surface.applyAsInt(x - 20, z)),
                Math.min(surface.applyAsInt(x, z + 20), surface.applyAsInt(x, z - 20)));
        float coastFade = smooth((coast - (sea + 4)) / 8f);
        float strength = region * coastFade;
        if (strength <= 0.02f) return null;
        float floorMin = layout.topY() + RAVINE_CLEARANCE;
        float depthFrac = 0.55f + 0.45f * noise2(seed ^ 0x44455054L, x / 160f, z / 160f);
        float floor = surf - Math.max(0, surf - floorMin) * depthFrac * (float) Math.sqrt(strength);
        floor = Math.max(floor, floorMin);
        if (surf - floor < 6) return null;
        return new Ravine(dist, halfW * (0.5f + 0.5f * strength), floor);
    }

    /** Warped ridge noise; the gorge runs where it crosses zero. */
    private float ridge(int x, int z) {
        float wx = x + 70f * noise2(seed ^ 0x57415250L, x / 240f, z / 240f);
        float wz = z + 70f * noise2(seed ^ 0x5741525AL, x / 240f, z / 240f);
        return noise2(seed ^ 0x52494447L, wx / ravineWavelength, wz / ravineWavelength);
    }

    /** A ravine at one column: distance (blocks) to its center line, half width at the top, floor Y. */
    public record Ravine(float dist, float halfWidth, float floor) {
        /** Half width at height {@code y}: full at the surface, about half at the floor (V-shaped). */
        float halfAt(float y, float surf) {
            float f = Math.max(0f, Math.min(1f, (y - floor) / Math.max(1f, surf - floor)));
            return halfWidth * (0.45f + 0.55f * f);
        }

        /** Signed density: negative inside the gorge. */
        float density(float y, float surf) {
            return Math.max(dist - halfAt(y, surf), floor - y) / 8f;
        }

        /** Blocks from the gorge wall into the rock (negative inside the gorge). */
        public float wallDepth(float y, float surf) {
            return dist - halfAt(y, surf);
        }
    }

    // ------------------------------------------------------------------------------------------
    // Ores

    /** Ores of the strata seams, mapped to blocks by the material rule. */
    public enum SeamOre { COAL, IRON, COPPER, GOLD, REDSTONE, LAPIS, EMERALD }

    /**
     * Exposed wall seams along a ravine: thin horizontal bands every 9 blocks in the first two
     * blocks of rock behind the gorge walls, 6% of those blocks ore. Coal and iron high up, iron and
     * copper near sea level, gold, redstone and lapis in the deepslate. Never diamonds or emeralds.
     */
    public SeamOre ravineSeam(Ravine r, int x, int y, int z, float surf) {
        if (r == null || y > surf - 3 || y < r.floor() - 1) return null;
        float wall = r.wallDepth(y, surf);
        if (wall <= 0 || wall > 2.2f) return null;
        int band = Math.floorMod(y + (int) (LodeRules.hash01(seed ^ 0xBA4DL, x >> 5, 0, z >> 5) * 9), 9);
        if (band > 1) return null;
        float rr = LodeRules.hash01(seed ^ 0x5EA4L, x, y, z);
        if (rr >= 0.06f) return null;
        float k = rr / 0.06f;
        if (y > layout.seaLevel()) return k < 0.6f ? SeamOre.COAL : SeamOre.IRON;
        if (y >= 0) return k < 0.45f ? SeamOre.IRON : k < 0.8f ? SeamOre.COPPER : SeamOre.COAL;
        return k < 0.4f ? SeamOre.IRON : k < 0.65f ? SeamOre.GOLD : k < 0.9f ? SeamOre.REDSTONE : SeamOre.LAPIS;
    }

    /** Horizontal rock cover needed around a block for alpine core seams. */
    public static final int ALPINE_COVER = 18;

    /**
     * Whether a column can hold alpine core ores at all: its surface stands above {@code h} 0.30.
     */
    public boolean alpineColumn(float surf) {
        return options.alpineOres() && h(surf) > 0.30f + ALPINE_COVER / (float) Math.max(1, peakY - layout.seaLevel());
    }

    /**
     * The lowest surface {@value #ALPINE_COVER} blocks away in eight directions: a block below it has
     * at least that much rock around it horizontally.
     */
    public int coverSurface(int x, int z) {
        int c = ALPINE_COVER, d = Math.round(ALPINE_COVER * 0.7071f);
        int m = Math.min(Math.min(surface.applyAsInt(x + c, z), surface.applyAsInt(x - c, z)),
                Math.min(surface.applyAsInt(x, z + c), surface.applyAsInt(x, z - c)));
        m = Math.min(m, Math.min(Math.min(surface.applyAsInt(x + d, z + d), surface.applyAsInt(x - d, z - d)),
                Math.min(surface.applyAsInt(x + d, z - d), surface.applyAsInt(x - d, z + d))));
        return m;
    }

    /**
     * Alpine mountain-core seams: thin tilted sheets of iron and copper (emerald high up, gold in the
     * deep core) inside thick peaks, at {@code h} above 0.30 with more than {@value #ALPINE_COVER}
     * blocks of rock around the block in every direction. About 4% of seam blocks are ore (less above
     * scale 3); gold only 60+ blocks into the core, emeralds only high up.
     *
     * @param cover {@link #coverSurface} of the column
     */
    public SeamOre alpineOre(int x, int y, int z, float surf, int cover) {
        if (!options.alpineOres()) return null;
        if (h(y) <= 0.30f || y > cover - 2 || surf - y <= ALPINE_COVER) return null;
        float rr = LodeRules.hash01(seed ^ 0xA1B5L, x, y, z);
        if (rr >= alpineChance) return null;
        float sheet = noise3(seed ^ 0x5EEA4L, x / 30f + y / 45f, y / 14f, z / 30f - y / 60f);
        if (Math.abs(sheet) > 0.07f) return null;
        if (noise3(seed ^ 0x5E6AL, x / 90f, y / 70f, z / 90f) < -0.15f) return null;
        float k = rr / alpineChance;
        float core = Math.min(cover, surf) - y;
        if (core > 60 && h(y) < 0.5f && k < 0.12f) return SeamOre.GOLD;
        if (h(y) > 0.45f && k > 0.985f) return SeamOre.EMERALD;
        return k < 0.6f ? SeamOre.IRON : SeamOre.COPPER;
    }

    // ------------------------------------------------------------------------------------------
    // Noise

    /** 2D gradient noise in about [-1, 1]. */
    static float noise2(long seed, float x, float z) {
        int x0 = (int) Math.floor(x), z0 = (int) Math.floor(z);
        float fx = x - x0, fz = z - z0;
        float n00 = grad2(seed, x0, z0, fx, fz);
        float n10 = grad2(seed, x0 + 1, z0, fx - 1, fz);
        float n01 = grad2(seed, x0, z0 + 1, fx, fz - 1);
        float n11 = grad2(seed, x0 + 1, z0 + 1, fx - 1, fz - 1);
        float u = fade(fx), v = fade(fz);
        float a = n00 + u * (n10 - n00), b = n01 + u * (n11 - n01);
        return Math.max(-1f, Math.min(1f, (a + v * (b - a)) * 1.414f));
    }

    private static float grad2(long seed, int ix, int iz, float dx, float dz) {
        long h = UnderlandsSeed.mix(seed ^ (ix * 0x9E3779B97F4A7C15L) ^ (iz * 0xC2B2AE3D27D4EB4FL));
        double a = (h >>> 11) * 0x1.0p-53 * Math.PI * 2;
        return (float) (Math.cos(a) * dx + Math.sin(a) * dz);
    }

    /** 3D gradient noise in about [-1, 1]. */
    static float noise3(long seed, float x, float y, float z) {
        int x0 = (int) Math.floor(x), y0 = (int) Math.floor(y), z0 = (int) Math.floor(z);
        float fx = x - x0, fy = y - y0, fz = z - z0;
        float u = fade(fx), v = fade(fy), w = fade(fz);
        float r = 0;
        for (int c = 0; c < 8; c++) {
            int ox = c & 1, oy = (c >> 1) & 1, oz = (c >> 2) & 1;
            float g = grad3(seed, x0 + ox, y0 + oy, z0 + oz, fx - ox, fy - oy, fz - oz);
            float wt = (ox == 1 ? u : 1 - u) * (oy == 1 ? v : 1 - v) * (oz == 1 ? w : 1 - w);
            r += g * wt;
        }
        return Math.max(-1f, Math.min(1f, r * 1.15f));
    }

    private static float grad3(long seed, int ix, int iy, int iz, float dx, float dy, float dz) {
        long h = UnderlandsSeed.mix(seed ^ (ix * 0x9E3779B97F4A7C15L) ^ (iy * 0xD6E8FEB86659FD93L) ^ (iz * 0xC2B2AE3D27D4EB4FL));
        switch ((int) (h >>> 60) % 12) {
            case 0: return dx + dy;
            case 1: return -dx + dy;
            case 2: return dx - dy;
            case 3: return -dx - dy;
            case 4: return dx + dz;
            case 5: return -dx + dz;
            case 6: return dx - dz;
            case 7: return -dx - dz;
            case 8: return dy + dz;
            case 9: return -dy + dz;
            case 10: return dy - dz;
            default: return -dy - dz;
        }
    }

    private static float fade(float t) {
        return t * t * t * (t * (t * 6 - 15) + 10);
    }

    static float smooth(float t) {
        t = Math.max(0, Math.min(1, t));
        return t * t * (3 - 2 * t);
    }
}
