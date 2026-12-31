package megascan;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Checks every area against {@link Rules} and writes the result as a web page, a table for a spreadsheet, and text. */
final class Report {
    /** Two spots closer together than this count as one. */
    private static final int APART = 800;
    private static final int STEP = 2;

    private record Spot(long seed, int x, int y, int z, boolean natural) {
    }

    private static final class Tally {
        int naturalAreas, shapedAreas;
        long naturalSpots, shapedSpots;
        /** Areas with a shaped spot when wish k is ignored. */
        int[] without;
        final List<Spot> spots = new ArrayList<>();
    }

    private static final String[] LAND = {"Deep sea (over 25 blocks)", "Shallow sea", "Beach and shore", "Plains and meadow", "Forest and jungle",
            "Desert, savanna and badlands", "Snow and ice (land)", "Bare hills and peaks", "Swamp and other"};

    private final boolean world;
    private final int scale, planned;
    private final Tally[] tallies = new Tally[Rules.ALL.size()];
    private final long[] land = new long[LAND.length];
    private final long[] above = new long[4];
    private long cells;
    private int areas;

    Report(boolean world, int scale, int planned) {
        this.world = world;
        this.scale = scale;
        this.planned = planned;
        for (int k = 0; k < tallies.length; k++) {
            tallies[k] = new Tally();
            tallies[k].without = new int[Rules.ALL.get(k).wishes().size()];
        }
    }

    void add(Scan.Square square, Terrain t) {
        areas++;
        Shape s = new Shape(t);
        int m = Scan.MARGIN / Terrain.CELL, end = t.n - m;
        for (int z = m; z < end; z++) for (int x = m; x < end; x++) count(t.biome[z * t.n + x], t.h[z * t.n + x]);
        // the rules are independent of each other, but share the maps in Shape, so they run one after another
        for (int k = 0; k < tallies.length; k++) check(Rules.ALL.get(k), tallies[k], s, square, m, end);
    }

    private void check(Rules.Rule rule, Tally tally, Shape s, Scan.Square square, int m, int end) {
        int all = rule.all(), wishes = rule.wishes().size();
        boolean[] seen = new boolean[all + 1];
        // 0 = no, 1 = with shaped ground, 2 = as it is
        byte[] fits = new byte[s.n * s.n];
        for (int z = m; z < end; z += STEP) {
            for (int x = m; x < end; x += STEP) {
                int i = z * s.n + x;
                for (int d = 0; d < (rule.faces() ? Shape.DIRECTIONS : 1) && fits[i] < 2; d++) {
                    int got = rule.test().at(s, i, d, true);
                    seen[got] = true;
                    if (got == all) fits[i] = (byte) (rule.test().at(s, i, d, false) == all ? 2 : 1);
                }
            }
        }
        List<Spot> natural = spots(fits, 2, s, square), shaped = spots(fits, 1, s, square);
        if (!natural.isEmpty()) tally.naturalAreas++;
        if (!shaped.isEmpty()) tally.shapedAreas++;
        tally.naturalSpots += natural.size();
        tally.shapedSpots += shaped.size();
        for (int w = 0; w < wishes; w++) {
            if (seen[all] || seen[all & ~(1 << w)]) tally.without[w]++;
        }
        tally.spots.addAll(natural);
        for (Spot spot : shaped) if (natural.stream().noneMatch(o -> near(o, spot))) tally.spots.add(spot);
    }

    /** One spot per place, in the middle of the land that fits rather than at its edge. */
    private static List<Spot> spots(byte[] fits, int least, Shape s, Scan.Square square) {
        int n = s.n, w = n + 1, r = 6;
        int[] sum = new int[w * w];
        List<int[]> found = new ArrayList<>();
        for (int z = 0; z < n; z++)
            for (int x = 0, row = 0; x < n; x++) {
                if (fits[z * n + x] >= least) {
                    row++;
                    found.add(new int[]{z * n + x, 0});
                }
                sum[(z + 1) * w + x + 1] = sum[z * w + x + 1] + row;
            }
        for (int[] f : found) {
            int z0 = Math.max(0, f[0] / n - r), z1 = Math.min(n, f[0] / n + r + 1), x0 = Math.max(0, f[0] % n - r), x1 = Math.min(n, f[0] % n + r + 1);
            f[1] = sum[z1 * w + x1] - sum[z0 * w + x1] - sum[z1 * w + x0] + sum[z0 * w + x0];
        }
        found.sort((a, b) -> b[1] - a[1]);
        List<Spot> out = new ArrayList<>();
        for (int[] f : found) {
            Spot spot = new Spot(square.seed(), s.t.x0 + f[0] % n * Terrain.CELL + 4, s.height(f[0]) + 63, s.t.z0 + f[0] / n * Terrain.CELL + 4, fits[f[0]] == 2);
            if (out.stream().noneMatch(o -> near(o, spot))) out.add(spot);
        }
        return out;
    }

    private static boolean near(Spot a, Spot b) {
        return a.seed == b.seed && Math.hypot(a.x - b.x, a.z - b.z) < APART;
    }

    private void count(int b, int h) {
        cells++;
        int k;
        if (h < 0) k = h < -25 ? 0 : 1;
        else if (b == 40 || b == 50 || b == 51) k = 2;
        else if (b == 1 || b == 2 || b == 29) k = 3;
        else if (b == 3 || b == 4 || b == 16 || b >= 31 && b <= 34) k = 6;
        else if (b >= 8 && b <= 15 || b >= 23 && b <= 25 || b == 30 || b == 37 || b == 21) k = 4;
        else if (b == 5 || b == 17 || b == 18 || b == 22 || b >= 26 && b <= 28) k = 5;
        else if (b == 19 || b == 20 || b == 35) k = 7;
        else k = 8;
        land[k]++;
        if (h >= 0) {
            above[0]++;
            if (h >= 100) above[1]++;
            if (h >= 200) above[2]++;
            if (h >= 300) above[3]++;
        }
    }

    // ---- numbers ----

    private static String f(String format, Object... a) {
        return String.format(Locale.ROOT, format, a);
    }

    private String percent(int hits) {
        return Math.round(100.0 * hits / areas) + "%";
    }

    /** 95% range of the true chance (Wilson score interval): few areas give a wide range. */
    private double[] range(int hits) {
        double z = 1.96, n = areas, p = hits / n, d = 1 + z * z / n;
        double mid = (p + z * z / (2 * n)) / d, half = z * Math.sqrt(p * (1 - p) / n + z * z / (4 * n * n)) / d;
        return new double[]{hits == 0 ? 0 : Math.max(0, mid - half), hits == areas ? 1 : Math.min(1, mid + half)};
    }

    private String rangeText(int hits) {
        double[] r = range(hits);
        return Math.round(r[0] * 100) + " to " + Math.round(r[1] * 100) + "%";
    }

    /** The wish that costs the most areas: leaving it out helps the most. */
    private String blocker(int k) {
        Tally t = tallies[k];
        int best = 0;
        for (int w = 1; w < t.without.length; w++) if (t.without[w] > t.without[best]) best = w;
        if (t.shapedAreas == areas) return "nothing";
        if (t.without[best] == t.shapedAreas) return "several at once";
        return Rules.ALL.get(k).wishes().get(best) + " (" + percent(t.without[best]) + " without it)";
    }

    private List<Spot> bestSpots(int k, int most) {
        List<Spot> list = new ArrayList<>(tallies[k].spots);
        list.sort((a, b) -> a.natural != b.natural ? (a.natural ? -1 : 1) : world ? Double.compare(Math.hypot(a.x, a.z), Math.hypot(b.x, b.z)) : 0);
        List<Spot> out = new ArrayList<>();
        for (Spot s : list) if (out.size() < most && out.stream().noneMatch(o -> near(o, s))) out.add(s);
        return out;
    }

    String file() {
        return path("html").toAbsolutePath().normalize().toString();
    }

    private Path path(String type) {
        return Path.of(System.getProperty("megascan.dir", "."), world ? "my-world." + type : "megastructure-odds." + type);
    }

    String text() {
        StringBuilder b = new StringBuilder();
        b.append(f("Scale %d, %d areas of %,d x %,d blocks%n%n", scale, areas, Scan.AREA, Scan.AREA));
        b.append(f("%-22s %-14s %-20s%n", "", "fits as it is", "with shaped ground"));
        for (int k = 0; k < tallies.length; k++) {
            Tally t = tallies[k];
            b.append(world ? f("%-22s %-14s %-20s%n", Rules.ALL.get(k).name(), t.naturalSpots + " spots", t.shapedSpots + " spots")
                    : f("%-22s %-14s %-20s%n", Rules.ALL.get(k).name(), percent(t.naturalAreas), percent(t.shapedAreas)));
        }
        return b.append(System.lineSeparator()).toString();
    }

    void write() throws IOException {
        StringBuilder csv = new StringBuilder("structure,areas,areas_natural,areas_shaped,spots_natural,spots_shaped,biggest_blocker\n");
        StringBuilder rows = new StringBuilder(), spots = new StringBuilder(), wishes = new StringBuilder(), ground = new StringBuilder();
        for (int k = 0; k < tallies.length; k++) {
            Tally t = tallies[k];
            Rules.Rule r = Rules.ALL.get(k);
            csv.append(f("%s,%d,%d,%d,%d,%d,\"%s\"%n", r.name(), areas, t.naturalAreas, t.shapedAreas, t.naturalSpots, t.shapedSpots, blocker(k)));
            String name = f("<td><b>%s</b><small>%s</small></td>", r.name(), r.place());
            if (world) {
                rows.append(f("<tr>%s<td>%d</td><td>%d</td></tr>%n", name, t.naturalSpots, t.shapedSpots));
            } else {
                double near = range(t.shapedAreas)[0];
                rows.append(f("<tr>%s<td>%s<small>%s</small></td><td><i style=\"width:%d%%\"></i>%s<small>%s</small></td><td>%.1f</td><td>%s</td><td>%s</td></tr>%n", name,
                        percent(t.naturalAreas), rangeText(t.naturalAreas), Math.round(100.0 * t.shapedAreas / areas), percent(t.shapedAreas),
                        rangeText(t.shapedAreas), t.shapedSpots / (double) areas, surely(near), blocker(k)));
                StringBuilder w = new StringBuilder();
                for (int q = 0; q < t.without.length; q++) w.append(f("<li>without \"%s\": %s</li>", r.wishes().get(q), percent(t.without[q])));
                wishes.append(f("<h3>%s: %s</h3><ul>%s</ul>%n", r.name(), percent(t.shapedAreas), w));
            }
            StringBuilder list = new StringBuilder();
            for (Spot s : bestSpots(k, world ? 5 : 2)) {
                list.append(f("<li><code>/tp @s %d %d %d</code> %s%s</li>", s.x, Math.max(s.y, 63) + 40, s.z, s.natural ? "fits as it is" : "needs shaping",
                        world ? "" : " <small>seed " + s.seed + "</small>"));
            }
            spots.append(f("<h3>%s</h3><ul>%s</ul>%n", r.name(), list.isEmpty() ? "<li>none found</li>" : list));
        }
        for (int k = 0; k < LAND.length; k++) ground.append(f("<tr><td>%s</td><td><i style=\"width:%.0f%%\"></i>%.1f%%</td></tr>%n", LAND[k], 100.0 * land[k] / cells, 100.0 * land[k] / cells));
        String heights = f("Of the dry land, %.0f%% is 100 blocks or more above the sea, %.1f%% is over 200 and %.1f%% is over 300.",
                100.0 * above[1] / Math.max(1, above[0]), 100.0 * above[2] / Math.max(1, above[0]), 100.0 * above[3] / Math.max(1, above[0]));
        String head = world ? "<tr><th>Megastructure</th><th>Spots that fit as they are</th><th>Spots with shaped ground</th></tr>"
                : "<tr><th>Megastructure</th><th>Fits as it is</th><th>With shaped ground</th><th>Spots per area</th><th>Within 10,000 blocks</th><th>What stops it most</th></tr>";
        String page = f("""
                <!DOCTYPE html><html lang="en"><meta charset="utf-8"><title>%1$s</title><style>
                body{font:16px/1.5 system-ui,sans-serif;max-width:1050px;margin:32px auto;padding:0 20px;background:#14171c;color:#e4e7eb}
                h1{margin-bottom:4px}h2{margin-top:36px}h3{margin:18px 0 2px}ul{margin:0}small{display:block;color:#98a2b0;font-size:13px}li small{display:inline}
                table{border-collapse:collapse;width:100%%}th{text-align:left;color:#98a2b0;font-weight:600}td,th{padding:8px 10px;border-bottom:1px solid #2b313a;vertical-align:top}
                i{display:block;height:6px;background:#4c9be8;border-radius:3px;margin-bottom:4px}code{background:#232830;padding:1px 6px;border-radius:4px}
                </style><h1>%1$s</h1><p>World scale %2$d. %3$d of %4$d areas checked, each %5$,d x %5$,d blocks%6$s.</p><table>%7$s%8$s</table>
                """, world ? "Megastructure spots in your world" : "Megastructure odds", scale, areas, planned, Scan.AREA, world ? " around 0,0" : " in random worlds", head, rows)
                + "<p>\"Fits as it is\" needs no change to the land. \"With shaped ground\" lets the builder level the site, raise a cliff or carve a valley. "
                + (world ? "Spots closer than 800 blocks to each other count as one.</p>"
                : "The small range under a chance is where the true number should lie (95% sure); more areas make it narrower. \"Within 10,000 blocks\" is the careful "
                + "guess (the low end of that range) for at least one spot that far to each side of 0,0, if the land there varies like random areas do. Checks look at the surface only; caves are not part of this.</p>")
                + "<h2>" + (world ? "Where to look" : "Examples to look at") + "</h2>" + (world ? "" : "<p>Make a world with the seed and scale " + scale + " to see the spot.</p>") + spots
                + (world ? "" : "<h2>What each wish costs</h2><p>The chance (with shaped ground) if one wish is dropped.</p>" + wishes)
                + "<h2>What the land is made of</h2><p>" + heights + "</p><table>" + ground + "</table></html>";
        put("html", page);
        put("csv", csv.toString());
    }

    /** Chance of at least one spot in the 16 areas within about 10,000 blocks. */
    private static String surely(double p) {
        double c = 1 - Math.pow(1 - p, 16);
        return p == 0 ? "unsure" : c > 0.99 ? "over 99%" : "at least " + Math.round(c * 100) + "%";
    }

    private void put(String type, String text) throws IOException {
        try {
            Files.writeString(path(type), text);
        } catch (IOException e) {
            // a table that is open in Excel cannot be replaced; the next area tries again
            System.out.println("Could not write " + path(type).getFileName() + " (is it open?)");
        }
    }
}
