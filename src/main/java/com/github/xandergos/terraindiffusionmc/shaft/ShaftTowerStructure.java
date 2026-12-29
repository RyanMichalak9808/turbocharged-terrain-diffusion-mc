package com.github.xandergos.terraindiffusionmc.shaft;

import com.github.xandergos.terraindiffusionmc.config.TerrainDiffusionConfig;
import com.github.xandergos.terraindiffusionmc.underkingdom.KSites;
import com.github.xandergos.terraindiffusionmc.underlands.MiningStrata;
import com.github.xandergos.terraindiffusionmc.underlands.UnderlandsLayout;
import com.github.xandergos.terraindiffusionmc.world.TerrainColumns;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

import java.util.Optional;
import java.util.TreeSet;

/**
 * {@code terrain-diffusion-mc:mineshaft_tower}: a 13x13 core shaft from a surface headframe down
 * to the deep underlands floor, with a switchback rail incline beside it.
 *
 * <p>The site needs dry land (3+ blocks above sea level) under the tower and along the incline,
 * and fairly even ground at the tower. Station decks sit at the four scale-aware stops, each
 * snapped to the nearest C0 landing of the stairway:</p>
 * <ul>
 *   <li>Surface Headframe: the surface at the tower centre;</li>
 *   <li>Upper Caverns: the floor of the tallest cavern above the mid-crust shelf (u below 0.42),
 *   from the real cave density of this column, or u 0.2 if there is none;</li>
 *   <li>Mid-Crust Shelf: the middle of the shelf (u 0.49), when the world has one;</li>
 *   <li>Deep Underlands Floor: the lowest cavern floor below the shelf, or just above the
 *   underlands floor buffer.</li>
 * </ul>
 */
public class ShaftTowerStructure extends Structure {
    public static final MapCodec<ShaftTowerStructure> CODEC = simpleCodec(ShaftTowerStructure::new);

    public ShaftTowerStructure(StructureSettings settings) {
        super(settings);
    }

    @Override
    public StructureType<?> type() {
        return ShaftRegistry.STRUCTURE_TYPE;
    }

    /** Sites come from the terrain, not the biome. */
    @Override
    public Optional<GenerationStub> findValidGenerationPoint(GenerationContext context) {
        return findGenerationPoint(context);
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        if (!com.github.xandergos.terraindiffusionmc.world.WorldStyle.shaftTowers()) return Optional.empty();
        // Spawn rate: the structure set offers one candidate per 44-chunk cell; this keeps only a
        // configurable fraction of them (shafts.tower_rate, default 0.25 = 4x rarer than 3.16.3).
        if (!keptByRate(context.seed(), context.chunkPos())) return Optional.empty();
        UnderlandsLayout ul = UnderlandsLayout.current();
        int cx = context.chunkPos().getMinBlockX() + 8, cz = context.chunkPos().getMinBlockZ() + 8;
        // An Underkingdom under the site: the mine ends in the rock over its roof (3.26.4; its shaft used to be cut open there).
        int kingdom = KSites.roofUnder(context.seed(), cx - 16, cz - 32, 80, context.heightAccessor().getMinY());
        if (kingdom == Integer.MAX_VALUE) return Optional.empty();
        Probe[] rock = new Probe[kingdom == Integer.MIN_VALUE ? 0 : 4];
        for (int i = 0; i < rock.length; i++) rock[i] = new NoiseProbe(context, cx + new int[]{-5, 20, 36, 50}[i], cz + 5);
        ShaftLayout layout = plan(cx, cz, ul, new NoiseProbe(context, cx, cz),
                new NoiseProbe(context, cx + ShaftLayout.DECK_DX, cz + ShaftLayout.DECK_DZ), kingdom, rock);
        if (layout == null) return Optional.empty();
        return Optional.of(new GenerationStub(new BlockPos(cx, layout.s0(), cz), builder -> {
            builder.addPiece(new ShaftTowerPiece(layout));
            builder.addPiece(new ShaftInclinePiece(layout));
        }));
    }

    /** Whether {@code shafts.tower_rate} keeps the candidate start at {@code start} (pure math, no world reads). */
    static boolean keptByRate(long seed, net.minecraft.world.level.ChunkPos start) {
        double rate = TerrainDiffusionConfig.shaftTowerRate();
        if (rate >= 1.0) return true;
        long h = seed ^ ((long) start.x() * 0x9E3779B97F4A7C15L) ^ ((long) start.z() * 0xC2B2AE3D27D4EB4FL) ^ 0x70E4A7L;
        h ^= h >>> 33; h *= 0xff51afd7ed558ccdL; h ^= h >>> 33;
        return ((h >>> 11) * 0x1.0p-53) < rate;
    }

    /** Air at a block of the real (cave-carved) terrain column. */
    interface Probe {
        boolean air(int y);

        int minY();
    }

    record NoiseProbe(NoiseColumn col, int minY) implements Probe {
        NoiseProbe(GenerationContext c, int x, int z) {
            this(c.chunkGenerator().getBaseColumn(x, z, c.heightAccessor(), c.randomState()), c.heightAccessor().getMinY());
        }

        @Override
        public boolean air(int y) {
            return col.getBlock(y).isAir();
        }
    }

    /** Solid rock that stays between the foot of a mine and an Underkingdom's roof. */
    static final int KINGDOM_ROCK = 10;

    /**
     * The tower plan at a site, or null when the site is unsuitable. {@code kingdom} is the top of an Underkingdom's cavern below
     * (or {@link Integer#MIN_VALUE}) and {@code rock} some columns along the incline, looked at only then.
     */
    static ShaftLayout plan(int cx, int cz, UnderlandsLayout ul, Probe probe, Probe deck, int kingdom, Probe[] rock) {
        int sea = ul.seaLevel();
        TerrainColumns.Cursor cur = new TerrainColumns.Cursor();
        int s0 = cur.surfaceY(cx, cz);
        if (s0 < sea + 3) return null;
        int lo = Integer.MAX_VALUE, hi = Integer.MIN_VALUE;
        for (int dx = -6; dx <= 6; dx += 6) {
            for (int dz = -6; dz <= 6; dz += 6) {
                int s = cur.surfaceY(cx + dx, cz + dz);
                lo = Math.min(lo, s);
                hi = Math.max(hi, s);
            }
        }
        if (lo < sea + 3 || hi - lo > 10) return null;
        for (int dx = 8; dx <= ShaftInclinePiece.X1 + 2; dx += 8) {
            for (int dz = 2; dz <= 7; dz += 5) {
                if (cur.surfaceY(cx + dx, cz + dz) < sea + 2) return null;
            }
        }
        MiningStrata strata = MiningStrata.current();
        int h = ul.underlandsHeight();
        boolean hasMid = strata != null && strata.hasMidShelf();
        float midTop = hasMid ? strata.midTop() : ul.topY() - MiningStrata.MID_TOP_U * h;
        float midBottom = hasMid ? strata.midBottom() : ul.topY() - MiningStrata.MID_BOTTOM_U * h;

        // Upper caverns: the tallest air run whose floor is between the shelf and the underlands ceiling.
        int upper = tallestFloor(probe, Math.round(midTop) + 2, ul.topY() + 8);
        if (upper == Integer.MIN_VALUE) upper = Math.round(ul.topY() - 0.2f * h);
        // Deep floor: the lowest air run (6+ tall) below the shelf.
        int deep = lowestFloor(probe, ul.floorY() - 4, Math.round(midBottom) - 2);
        if (deep == Integer.MIN_VALUE) deep = ul.floorY() + 2;
        deep = Math.max(deep, probe.minY() + 8);

        int c = ShaftLayout.CYCLE;
        int jBot = Math.max(2, Math.floorDiv(s0 - deep, c));
        int limit = kingdom == Integer.MIN_VALUE ? kingdom : kingdom + KINGDOM_ROCK - 2;
        if (kingdom != Integer.MIN_VALUE) {
            // The lowest landing over the roof that stands on rock and not in a cavern open to the kingdom.
            jBot = Math.min(jBot, Math.floorDiv(s0 - kingdom - KINGDOM_ROCK, c));
            while (jBot >= 2 && !onRock(s0 - c * jBot, probe, deck, rock)) jBot--;
            if (jBot < 2) return null;
        }
        int bottom = s0 - c * jBot;
        TreeSet<Integer> stations = new TreeSet<>();
        stations.add(0);
        if (upper > bottom) stations.add(Math.max(1, Math.min(jBot - 1, Math.round((s0 - upper) / (float) c))));
        if (hasMid && midBottom > bottom) stations.add(Math.max(1, Math.min(jBot - 1, Math.round((s0 - (midTop + midBottom) / 2f) / c))));
        stations.add(jBot);
        // Cavern exits: C0 landings whose outside balcony opens into cavern air AND has a floor
        // within ladder reach below it. In a huge cavern a balcony with nothing under it was a
        // useless platform (3.14.4), so those landings stay closed.
        TreeSet<Integer> exits = new TreeSet<>();
        for (int j = 1; j <= jBot; j++) {
            int y = s0 - c * j;
            if (stations.contains(j) || !deck.air(y + 1) || !deck.air(y + 2) || !deck.air(y + 3)) continue;
            int drop = 0;
            while (drop <= ShaftInclinePiece.MAX_LADDER && deck.air(y - drop)) drop++;
            if (y - drop <= limit) continue;
            if (drop <= ShaftInclinePiece.MAX_LADDER) exits.add(j);
        }
        TreeSet<Integer> floors = new TreeSet<>(stations);
        for (int j = 2; j < jBot; j += 2) floors.add(j);
        return new ShaftLayout(cx, cz, s0, jBot,
                floors.stream().mapToInt(Integer::intValue).toArray(),
                stations.stream().mapToInt(Integer::intValue).toArray(),
                exits.stream().mapToInt(Integer::intValue).toArray(), limit);
    }

    /** Whether the eight blocks under a landing are rock everywhere along the tower and its incline. */
    private static boolean onRock(int landing, Probe probe, Probe deck, Probe[] rock) {
        for (int y = landing - 9; y <= landing - 2; y++) {
            if (probe.air(y) || deck.air(y)) return false;
            for (Probe r : rock) if (r.air(y)) return false;
        }
        return true;
    }

    /** Floor Y (the solid block) under the tallest air run whose floor lies in [lo, hi], or MIN_VALUE. */
    static int tallestFloor(Probe probe, int lo, int hi) {
        int best = Integer.MIN_VALUE, bestRun = 0;
        for (int y = lo; y <= hi; y++) {
            if (probe.air(y) || !probe.air(y + 1)) continue;
            int top = y + 1;
            while (top < hi + 200 && probe.air(top + 1)) top++;
            int run = top - y;
            if (run > bestRun && run >= 6) {
                bestRun = run;
                best = y;
            }
        }
        return best;
    }

    /** Floor Y under the lowest air run (6+ tall) whose floor lies in [lo, hi], or MIN_VALUE. */
    static int lowestFloor(Probe probe, int lo, int hi) {
        for (int y = lo; y <= hi; y++) {
            if (probe.air(y) || !probe.air(y + 1)) continue;
            int top = y + 1;
            while (top < y + 7 && probe.air(top + 1)) top++;
            if (top - y >= 6) return y;
        }
        return Integer.MIN_VALUE;
    }
}
