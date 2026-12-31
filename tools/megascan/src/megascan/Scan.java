package megascan;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.SplittableRandom;

/**
 * Makes terrain with the mod's AI models, without Minecraft, and counts the places where each megastructure fits.
 *
 * <pre>
 * Scan odds  &lt;scale&gt; &lt;areas&gt;           random areas of random worlds
 * Scan world &lt;scale&gt; &lt;seed&gt; &lt;rings&gt;    one world around 0,0: rings 1 = 4 areas, 2 = 16, 3 = 36
 * </pre>
 */
public final class Scan {
    /** One area is 5,120 x 5,120 blocks; the margin lets a spot near the edge see the land beside it. */
    static final int AREA = 5120, MARGIN = 256;

    record Square(long seed, int x, int z) {
    }

    /** Area number k is the same place on every PC, so results can be compared and a stopped scan carries on. */
    static Square random(int k) {
        SplittableRandom r = new SplittableRandom(0x4D45474153434E31L + k);
        return new Square(r.nextLong(), r.nextInt(-30, 30) * 512, r.nextInt(-30, 30) * 512);
    }

    static String time(double seconds) {
        long m = Math.round(seconds / 60);
        return m < 1 ? "under a minute" : m < 60 ? m + " min" : String.format(Locale.ROOT, "%d h %02d min", m / 60, m % 60);
    }

    public static void main(String[] args) {
        try {
            run(args);
            // the models run on background threads that would keep the window open
            Runtime.getRuntime().halt(0);
        } catch (Throwable e) {
            org.slf4j.LoggerFactory.getLogger(Scan.class).error("The scan failed", e);
            Throwable cause = e;
            while (cause.getCause() != null) cause = cause.getCause();
            System.out.println("   Reason: " + cause);
            Runtime.getRuntime().halt(1);
        }
    }

    private static void run(String[] args) throws Exception {
        boolean world = args[0].equals("world");
        int scale = Integer.parseInt(args[1]);
        List<Square> squares = new ArrayList<>();
        if (world) {
            int rings = Integer.parseInt(args[3]);
            for (int z = -rings; z < rings; z++)
                for (int x = -rings; x < rings; x++) squares.add(new Square(Long.parseLong(args[2]), x * AREA, z * AREA));
            // the middle first, so a scan that is stopped early still covers the land around 0,0
            squares.sort(java.util.Comparator.comparingDouble(s -> Math.hypot(s.x + AREA / 2.0, s.z + AREA / 2.0)));
        } else {
            for (int k = 0; k < Integer.parseInt(args[2]); k++) squares.add(random(k));
        }
        Report report = new Report(world, scale, squares.size());
        int size = AREA + 2 * MARGIN;
        boolean ready = false;
        double spent = 0;
        int made = 0;
        for (int k = 0; k < squares.size(); k++) {
            Square s = squares.get(k);
            int x0 = s.x - MARGIN, z0 = s.z - MARGIN;
            Path file = Terrain.file(scale, s.seed, x0, z0);
            Terrain t;
            if (Files.exists(file)) {
                t = Terrain.read(file, x0, z0);
            } else {
                if (!ready) {
                    System.out.println("Starting the AI models (the first time takes a few minutes)...");
                    Terrain.setup(scale);
                    ready = true;
                }
                long start = System.nanoTime();
                String name = "Area " + (k + 1) + " of " + squares.size();
                double perArea = made > 0 ? spent / made : 0;
                int left = squares.size() - k;
                t = Terrain.load(s.seed, x0, z0, size, (done, all) -> {
                    double now = (System.nanoTime() - start) / 1e9;
                    double area = perArea > 0 ? perArea : now * all / done;
                    // the first tiles also start up the coarse map, so a guess made from them would be far too long
                    String guess = perArea > 0 || done * 5 >= all ? ", about " + time(Math.max(0, area * left - now)) + " left in total" : "";
                    System.out.printf("\r%s: %d%%%s      ", name, done * 100 / all, guess);
                    System.out.flush();
                });
                spent += (System.nanoTime() - start) / 1e9;
                made++;
                t.save(file);
                System.out.printf("\r%s: done in %s                                   %n", name, time((System.nanoTime() - start) / 1e9));
            }
            report.add(s, t);
            report.write();
        }
        System.out.println();
        System.out.print(report.text());
        System.out.println("Full report: " + report.file());
    }
}
