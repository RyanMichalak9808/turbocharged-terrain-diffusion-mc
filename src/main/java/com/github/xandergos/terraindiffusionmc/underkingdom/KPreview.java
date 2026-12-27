package com.github.xandergos.terraindiffusionmc.underkingdom;

import com.github.xandergos.terraindiffusionmc.underlands.MiningStrata;
import com.github.xandergos.terraindiffusionmc.underlands.Turbine;
import com.github.xandergos.terraindiffusionmc.underlands.UnderlandsLayout;
import com.github.xandergos.terraindiffusionmc.underlands.UnderlandsProgram;
import com.github.xandergos.terraindiffusionmc.underlands.UnderlandsSeed;

import java.nio.file.Files;
import java.nio.file.Path;

/** Offline preview: measure real cavern sites in the underlands field and write images and block dumps (no Minecraft needed). */
public final class KPreview {
    private KPreview() {
    }

    static KSampler.Field field(UnderlandsSeed seed, MiningStrata strata) {
        return (n, x, y, z, surf, out) -> {
            float[] fx = new float[n], fz = new float[n];
            for (int i = 0; i < n; i++) {
                fx[i] = Math.floorMod(x[i], UnderlandsProgram.WRAP);
                fz[i] = Math.floorMod(z[i], UnderlandsProgram.WRAP);
            }
            float[][] o = new float[4][n];
            Turbine.evaluateJava(seed, n, fx, y, fz, surf, o);
            if (strata != null) strata.apply(n, x, y, z, surf, o[0]);
            System.arraycopy(o[0], 0, out, 0, n);
        };
    }

    private static boolean booted;

    static void checkBlocks(KCanvas canvas) {
        try {
            if (!booted) {
                net.minecraft.SharedConstants.tryDetectVersion();
                net.minecraft.server.Bootstrap.bootStrap();
                booted = true;
            }
            int bad = 0;
            for (String s : canvas.palette) {
                if (s.equals("minecraft:air")) continue;
                String e = KBlocks.check(s);
                if (e != null) {
                    System.out.println("   BAD BLOCK " + s + ": " + e);
                    bad++;
                }
            }
            System.out.println("   block check: " + canvas.palette.size() + " palette entries, " + bad + " bad");
        } catch (Throwable t) {
            System.out.println("   block check skipped: " + t);
        }
    }

    public static void main(String[] args) throws Exception {
        Path dir = Path.of(args[0]);
        Files.createDirectories(dir);
        int scale = args.length > 1 ? Integer.parseInt(args[1]) : 3;
        int count = args.length > 2 ? Integer.parseInt(args[2]) : 6;
        UnderlandsLayout layout = UnderlandsLayout.of(scale, UnderlandsLayout.minYForScale(scale));
        UnderlandsSeed seed = new UnderlandsSeed(12345L, layout, true);
        int surface = 110;
        MiningStrata strata = new MiningStrata(12345L, layout, MiningStrata.Options.ALL, (x, z) -> surface);
        KSampler.Field f = field(seed, strata);
        int found = 0;
        for (int i = 0; i < count * 6 && found < count; i++) {
            int sx = 20000 + (i % 6) * 640 + 8, sz = 31000 + (i / 6) * 640 + 8;
            long t0 = System.nanoTime();
            KModel m = KSampler.find(f, (x, z) -> surface, sx, sz, layout.floorY(), layout.topY());
            double secs = (System.nanoTime() - t0) / 1e9;
            if (m == null) {
                System.out.printf("site %d (%d,%d): none (%.1fs)%n", i, sx, sz, secs);
                continue;
            }
            found++;
            System.out.printf("site %d (%d,%d): centre %d,%d f=%d r0=%d ceilMed=%d ceilMin=%d pillar=%s rays(mid)=%s (%.1fs)%n", i, sx, sz,
                    m.cx, m.cz, m.f, m.r0, m.ceilMed, m.ceilMin, m.pillarR > 0 ? m.pillarX + "," + m.pillarZ + " r" + m.pillarR : "none",
                    java.util.Arrays.toString(java.util.stream.IntStream.range(0, 16).map(r -> m.ray[r * 3 + 1]).toArray()), secs);
            if (System.getenv("KPILLAR") != null) {
                // synthetic pillar for the spire variant: a rock column near the centre
                int px = m.cx + 7, pz = m.cz - 5, pr = 6;
                for (int x = px - pr; x <= px + pr; x++) for (int z = pz - pr; z <= pz + pr; z++) {
                    if (Math.hypot(x - px, z - pz) > pr) continue;
                    int gx = (x - (m.cx - m.half)) >> 1, gz = (z - (m.cz - m.half)) >> 1;
                    m.floor[gz * m.half + gx] = KModel.CLOSED;
                }
                m.pillarX = px;
                m.pillarZ = pz;
                m.pillarR = pr;
            }
            KImages.model(m, dir.resolve("model_s" + scale + "_" + i + ".png"));
            long t1 = System.nanoTime();
            KGen gen = KGen.of(m, 12345L + i);
            gen.build();
            KCanvas canvas = gen.c;
            System.out.printf("   generated %d blocks, %d palette entries in %.1fs%n", canvas.map.size(), canvas.palette.size(), (System.nanoTime() - t1) / 1e9);
            System.out.println("   " + gen.housesSummary);
            checkBlocks(canvas);
            KWalk.report(canvas, m, gen);
            System.out.println("   city: " + gen.districts.summary() + "; " + gen.royal.summary());
            KVox.write(canvas, dir.resolve("kingdom_s" + scale + "_" + i + ".vox"));
        }
    }
}
