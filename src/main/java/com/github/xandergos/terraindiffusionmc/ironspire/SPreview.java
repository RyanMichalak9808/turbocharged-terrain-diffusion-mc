package com.github.xandergos.terraindiffusionmc.ironspire;

import com.github.xandergos.terraindiffusionmc.underkingdom.KBlocks;
import it.unimi.dsi.fastutil.longs.Long2IntMap;
import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.IntStream;

/**
 * Checks an Ironspire without a game, on level ground, for each of the four directions its gate can have: walks it with a
 * player's size from outside the gate (no jumping) to every floor and every soldier, and looks at every step of every
 * stair and at both sides of every door. Prints counts and the places that are wrong. {@code ./gradlew ironspirePreview}
 * with {@code -PsArgs="<outDir>"} also writes pictures.
 */
public final class SPreview {
    private static final int R = 184, LOW = SPlan.BOTTOM - 4, HIGH = SPlan.TOP + 6, W = 2 * R + 1, H = HIGH - LOW + 1;
    /** Half the width of a player (a little less than 0.3, because spots lie beside the middle of a doorway one block wide), and its height. */
    private static final double HALF = 0.25, TALL = 1.8;

    private static short[] world;
    private static BlockState[] states;
    private static List<AABB>[] shapes;
    private static SPlan p;

    private static int at(int x, int y, int z) {
        return (x + R) * W * H + (z + R) * H + y - LOW;
    }

    private static boolean in(int x, int y, int z) {
        return Math.abs(x) <= R && Math.abs(z) <= R && y >= LOW && y <= HIGH;
    }

    private static int block(int x, int y, int z) {
        return in(x, y, z) ? world[at(x, y, z)] : y <= 0 ? 1 : 0;
    }

    public static void main(String[] a) throws Exception {
        net.minecraft.SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        int bad = 0;
        for (int gate = 0; gate < 4; gate++) {
            p = new SPlan(0, 0, 0, gate, -64, 4242);
            long t = System.nanoTime();
            SCanvas c = SBuilt.draw(p);
            t = (System.nanoTime() - t) / 1_000_000;
            List<String> wrong = new ArrayList<>();
            load(c, wrong);
            steps(c, wrong);
            doors(wrong);
            walk(c, wrong);
            Map<String, Integer> kinds = new TreeMap<>();
            for (String w : wrong) kinds.merge(w.split(":")[0], 1, Integer::sum);
            Map<String, Integer> who = new TreeMap<>();
            for (SCanvas.Being b : c.beings) who.merge(b.group().startsWith("L") ? "tower" : b.group(), 1, Integer::sum);
            System.out.println("gate " + gate + ": " + c.map.size() + " blocks drawn in " + t + " ms, " + c.steps.size() + " steps, people " + who + ", problems " + (kinds.isEmpty() ? "none" : kinds));
            Map<String, Integer> shown = new TreeMap<>();
            for (String w : wrong) if (shown.merge(w.split(":")[0], 1, Integer::sum) <= (gate == 0 ? 12 : 3)) System.out.println("   " + w);
            bad += wrong.size();
            if (gate == 0 && a.length > 0) pictures(new File(a[0]));
        }
        System.out.println(bad == 0 ? "Ironspire is sound in all four directions." : bad + " problems.");
        System.exit(bad == 0 ? 0 : 1);
    }

    @SuppressWarnings("unchecked")
    private static void load(SCanvas c, List<String> wrong) {
        world = new short[W * W * H];
        int n = c.palette.size() + 2;
        states = new BlockState[n];
        shapes = new List[n];
        states[0] = Blocks.AIR.defaultBlockState();
        states[1] = Blocks.STONE.defaultBlockState();
        for (int i = 2; i < n; i++) {
            String s = c.palette.get(i - 2), why = KBlocks.check(s);
            if (why != null) wrong.add("bad block: " + s + " " + why);
            states[i] = KBlocks.state(s);
        }
        for (int i = 0; i < n; i++) shapes[i] = states[i].getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).toAabbs();
        for (int x = -R; x <= R; x++) for (int z = -R; z <= R; z++) for (int y = LOW; y <= 0; y++) world[at(x, y, z)] = 1;
        List<int[]> legs = new ArrayList<>();
        for (Long2IntMap.Entry e : c.map.long2IntEntrySet()) {
            long k = e.getLongKey();
            int x = (int) (k >>> 38) - (1 << 25), z = (int) (k >>> 12 & 0x3FFFFFFL) - (1 << 25), y = (int) (k & 0xFFF) - 2048, v = e.getIntValue();
            if (!in(x, y, z)) {
                wrong.add("outside: " + x + " " + y + " " + z);
                continue;
            }
            world[at(x, y, z)] = (short) ((v & SCanvas.ID) + 2);
            if ((v & SCanvas.DOWN) != 0) legs.add(new int[]{x, y, z, (v & SCanvas.ID) + 2});
        }
        for (int[] l : legs) for (int y = l[1] - 1; y > LOW && states[block(l[0], y, l[2])].isAir(); y--) world[at(l[0], y, l[2])] = (short) l[3];
        // the grilles in the tower open when a level is cleared
        for (int l = 0; l < SPlan.LEVELS; l++) for (int u = 2; u <= 3; u++) for (int y = 2; y <= 4; y++) {
            BlockPos q = p.at(u, SPlan.floor(l) + y, SPlan.WELL_V + 1);
            if (!states[block(q.getX(), q.getY(), q.getZ())].is(Blocks.IRON_BARS)) wrong.add("grille: missing at level " + l + " " + name(q.getX(), q.getY(), q.getZ()));
            world[at(q.getX(), q.getY(), q.getZ())] = 0;
        }
    }

    private static boolean open(int i) {
        return shapes[i].isEmpty() || states[i].getBlock() instanceof net.minecraft.world.level.block.DoorBlock;
    }

    private static String name(int x, int y, int z) {
        return "u " + p.u(x, z) + " y " + y + " v " + p.v(x, z) + " (" + net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(states[block(x, y, z)].getBlock()).getPath() + ")";
    }

    private static void steps(SCanvas c, List<String> wrong) {
        for (int[] s : c.steps) {
            int x = s[0], y = s[1], z = s[2], dx = SPlan.DX[s[3]], dz = SPlan.DZ[s[3]];
            BlockState st = states[block(x, y, z)];
            if (!(st.getBlock() instanceof StairBlock)) {
                wrong.add("step gone: " + name(x, y, z));
                continue;
            }
            if (!st.getValue(StairBlock.FACING).getName().equals(SPlan.DIRS[s[3]]) || st.getValue(StairBlock.HALF) != net.minecraft.world.level.block.state.properties.Half.BOTTOM) wrong.add("step turned wrong: " + name(x, y, z));
            for (int k = 1; k <= 2; k++) if (!open(block(x, y + k, z))) wrong.add("no headroom: " + name(x, y + k, z));
            if (!open(block(x - dx, y + 1, z - dz)) || !open(block(x - dx, y + 2, z - dz)) && !lowStep(x - dx, y, z - dz)) wrong.add("foot of step blocked: " + name(x - dx, y + 1, z - dz));
            if (!open(block(x + dx, y + 2, z + dz)) || !open(block(x + dx, y + 3, z + dz))) wrong.add("head of step blocked: " + name(x + dx, y + 2, z + dz));
            if (support(x - dx, y, z - dz) < 0) wrong.add("nothing before step: " + name(x - dx, y - 1, z - dz));
            if (shapes[block(x + dx, y, z + dz)].isEmpty() && shapes[block(x + dx, y + 1, z + dz)].isEmpty()) wrong.add("nothing after step: " + name(x + dx, y, z + dz));
            if (shapes[block(x, y - 1, z)].isEmpty()) wrong.add("step hangs in the air: " + name(x, y, z));
        }
    }

    private static boolean lowStep(int x, int y, int z) {
        return states[block(x, y, z)].isAir();
    }

    /** 0 when a player stands at this height or a step lower, else -1. */
    private static int support(int x, int y, int z) {
        return shapes[block(x, y - 1, z)].isEmpty() && shapes[block(x, y, z)].isEmpty() ? -1 : 0;
    }

    private static void doors(List<String> wrong) {
        for (int x = -R + 1; x < R; x++) for (int z = -R + 1; z < R; z++) for (int y = LOW + 1; y < HIGH - 2; y++) {
            BlockState st = states[world[at(x, y, z)]];
            if (!(st.getBlock() instanceof net.minecraft.world.level.block.DoorBlock) || st.getValue(net.minecraft.world.level.block.DoorBlock.HALF) != net.minecraft.world.level.block.state.properties.DoubleBlockHalf.LOWER) continue;
            int dx = st.getValue(net.minecraft.world.level.block.DoorBlock.FACING).getStepX(), dz = st.getValue(net.minecraft.world.level.block.DoorBlock.FACING).getStepZ();
            for (int s = -1; s <= 1; s += 2) {
                int nx = x + s * dx, nz = z + s * dz;
                if (!open(block(nx, y, nz)) || !open(block(nx, y + 1, nz))) wrong.add("door blocked: " + name(nx, y, nz));
                if (!states[block(nx, y - 1, nz)].isCollisionShapeFullBlock(EmptyBlockGetter.INSTANCE, BlockPos.ZERO)) wrong.add("no flat floor at door: " + name(nx, y - 1, nz));
            }
            if (states[block(x, y - 1, z)].isAir()) wrong.add("door without floor: " + name(x, y, z));
        }
    }

    // ---- walking: spots in the middle of quarter blocks, feet height in sixteenths ----

    private static boolean fits(double x, double y, double z, double x1, double z1) {
        double e = 1e-4, lx = Math.min(x, x1) - HALF + e, hx = Math.max(x, x1) + HALF - e, lz = Math.min(z, z1) - HALF + e, hz = Math.max(z, z1) + HALF - e;
        for (int i = (int) Math.floor(lx); i <= Math.floor(hx); i++) for (int k = (int) Math.floor(lz); k <= Math.floor(hz); k++) for (int j = (int) Math.floor(y) - 1; j <= Math.floor(y + TALL - e); j++) {
            int b = block(i, j, k);
            if (b == 0 || open(b)) continue;
            for (AABB s : shapes[b]) if (i + s.maxX > lx && i + s.minX < hx && k + s.maxZ > lz && k + s.minZ < hz && j + s.maxY > y + e && j + s.minY < y + TALL - e) return false;
        }
        return true;
    }

    /** The highest floor under a player no higher than {@code y}, looking down {@code depth}; NaN when there is none. */
    private static double floor(double x, double y, double z, double depth) {
        double best = Double.NaN, e = 1e-4;
        for (int i = (int) Math.floor(x - HALF + e); i <= Math.floor(x + HALF - e); i++) for (int k = (int) Math.floor(z - HALF + e); k <= Math.floor(z + HALF - e); k++) for (int j = (int) Math.floor(y); j >= Math.floor(y - depth) - 1; j--) {
            int b = block(i, j, k);
            if (b == 0 || open(b)) continue;
            for (AABB s : shapes[b]) if (i + s.maxX > x - HALF + e && i + s.minX < x + HALF - e && k + s.maxZ > z - HALF + e && k + s.minZ < z + HALF - e && j + s.maxY <= y + e && j + s.maxY >= y - depth - e && !(best >= j + s.maxY)) best = j + s.maxY;
        }
        return best;
    }

    private static long spot(int qx, int qz, double y) {
        return (long) (qx + 2048) << 32 | (long) (qz + 2048) << 16 | Math.round((y - LOW) * 16);
    }

    private static void walk(SCanvas c, List<String> wrong) {
        BlockPos start = p.at(0, 1, SWall.GATE_OUT + 4);
        LongOpenHashSet seen = new LongOpenHashSet(1 << 21);
        LongArrayFIFOQueue queue = new LongArrayFIFOQueue();
        long first = spot(start.getX() * 2, start.getZ() * 2, 1);
        seen.add(first);
        queue.enqueue(first);
        while (!queue.isEmpty()) {
            long s = queue.dequeueLong();
            int qx = (int) (s >>> 32) - 2048, qz = (int) (s >>> 16 & 0xFFFF) - 2048;
            double y = (s & 0xFFFF) / 16.0 + LOW, x = qx / 2.0 + 0.25, z = qz / 2.0 + 0.25;
            for (int d = 0; d < 4; d++) {
                int nx = qx + SPlan.DX[d], nz = qz + SPlan.DZ[d];
                double wx = nx / 2.0 + 0.25, wz = nz / 2.0 + 0.25;
                if (Math.abs(wx) > R - 2 || Math.abs(wz) > R - 2) continue;
                double f = floor(wx, y + 0.6, wz, 1.2);
                // what is walked down has to be walkable up again
                for (int tries = 0; tries < 3 && !Double.isNaN(f); tries++) {
                    double top = Math.max(f, y);
                    if (Math.abs(f - y) <= 0.6 && fits(x, top, z, wx, wz) && fits(wx, f, wz, wx, wz)) {
                        long k = spot(nx, nz, f);
                        if (seen.add(k)) queue.enqueue(k);
                        break;
                    }
                    f = floor(wx, f - 0.01, wz, y + 0.6 - f < 1.2 ? 1.2 - (y + 0.6 - f) : 0);
                }
            }
        }
        for (Map.Entry<String, int[]> g : c.goals.entrySet()) {
            int[] q = g.getValue();
            if (!reached(seen, q[0], q[1], q[2], 1)) wrong.add("not reached: " + g.getKey() + " " + name(q[0], q[1], q[2]));
        }
        for (SCanvas.Being b : c.beings) {
            if (shapes[block(b.x(), b.y(), b.z())].stream().anyMatch(s -> s.maxY > 0.1) || !open(block(b.x(), b.y() + 1, b.z())) || shapes[block(b.x(), b.y() - 1, b.z())].isEmpty()) wrong.add("nobody can stand here: " + b.kind() + " " + name(b.x(), b.y(), b.z()));
            else if (!b.group().equals("prison") && !b.group().equals("pens") && !reached(seen, b.x(), b.y(), b.z(), 2)) wrong.add("soldier out of reach: " + b.kind() + " " + b.group() + " " + name(b.x(), b.y(), b.z()));
        }
        int stairs = 0;
        for (int[] s : c.steps) {
            boolean ok = false;
            for (int i = 0; i < 2; i++) for (int k = 0; k < 2; k++) ok |= seen.contains(spot(s[0] * 2 + i, s[2] * 2 + k, s[1] + 1)) || seen.contains(spot(s[0] * 2 + i, s[2] * 2 + k, s[1] + 0.5));
            if (!ok) {
                stairs++;
                wrong.add("step never walked on: " + name(s[0], s[1], s[2]));
            }
        }
        System.out.println("   walked on " + seen.size() + " spots, " + (c.steps.size() - stairs) + " of " + c.steps.size() + " steps");
    }

    private static boolean reached(LongOpenHashSet seen, int x, int y, int z, int reach) {
        for (int i = -2 * reach; i <= 2 * reach + 1; i++) for (int k = -2 * reach; k <= 2 * reach + 1; k++) for (int h = -8; h <= 16; h++) if (seen.contains(spot(x * 2 + i, z * 2 + k, y + h / 16.0))) return true;
        return false;
    }

    // ---- pictures ----

    private static void pictures(File dir) throws Exception {
        dir.mkdirs();
        view(new File(dir, "ironspire.png"), 1300, 1000, 0, 55, 0, 3.0, 35, 28, null);
        view(new File(dir, "tower.png"), 900, 1200, 0, 78, 0, 6.2, 30, 15, null);
        view(new File(dir, "section.png"), 1200, 1300, 0, 50, -7, 5.6, 0, 8, new int[]{0, -7});
        view(new File(dir, "pits.png"), 1300, 800, 0, -10, -12, 5.0, 0, 30, new int[]{0, -12});
        view(new File(dir, "stairs.png"), 800, 1000, 0, 30, -7, 22, 20, 20, new int[]{0, -5});
        view(new File(dir, "gate.png"), 1200, 800, 0, 12, 150, 12, 25, 18, null);
    }

    /** A parallel view from the gate's side: turned by {@code yaw}, looking down by {@code pitch}; {@code cut} leaves out what lies in front of a v. */
    private static void view(File to, int w, int h, double cu, double cy, double cv, double scale, double yaw, double pitch, int[] cut) throws Exception {
        double a = Math.toRadians(yaw), b = Math.toRadians(pitch);
        double[] right = {Math.cos(a), 0, -Math.sin(a)}, look = {-Math.sin(a) * Math.cos(b), -Math.sin(b), -Math.cos(a) * Math.cos(b)};
        double[] up = {-Math.sin(a) * Math.sin(b), Math.cos(b), -Math.cos(a) * Math.sin(b)};
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        IntStream.range(0, h).parallel().forEach(j -> {
            for (int i = 0; i < w; i++) {
                double s = (i - w / 2.0) / scale, t = (h / 2.0 - j) / scale;
                double[] o = new double[3];
                for (int k = 0; k < 3; k++) o[k] = (k == 0 ? cu : k == 1 ? cy : cv) + right[k] * s + up[k] * t - look[k] * 420;
                img.setRGB(i, j, ray(o, look, cut));
            }
        });
        ImageIO.write(img, "png", to);
    }

    private static int ray(double[] o, double[] d, int[] cut) {
        double t = 0;
        int side = 1;
        int[] c = new int[3], st = new int[3];
        double[] next = new double[3], dt = new double[3];
        for (int k = 0; k < 3; k++) {
            c[k] = (int) Math.floor(o[k] + 0.5);
            st[k] = d[k] > 0 ? 1 : -1;
            dt[k] = Math.abs(1 / d[k]);
            next[k] = ((st[k] > 0 ? c[k] + 0.5 : c[k] - 0.5) - o[k]) / d[k];
            if (d[k] == 0) next[k] = 1e9;
        }
        while (t < 1000) {
            if (Math.abs(c[0]) < R && Math.abs(c[2]) < R && c[1] > LOW && c[1] < HIGH && (cut == null || c[2] <= cut[1])) {
                int b = block(p.x(c[0], c[2]), c[1], p.z(c[0], c[2]));
                if (b != 0 && !states[b].isAir()) {
                    int col = states[b].getMapColor(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).col;
                    if (b == 1) col = c[1] == 0 ? 0x6B5D4A : 0x4A4A50;
                    double f = side == 1 ? 1.25 : side == 0 ? 0.75 : 1.0;
                    if (states[b].getLightEmission() > 9) f = 1.6;
                    f *= 1.15;
                    int r = (int) Math.min(255, (col >> 16 & 255) * f + 12), g = (int) Math.min(255, (col >> 8 & 255) * f + 12), l = (int) Math.min(255, (col & 255) * f + 14);
                    return r << 16 | g << 8 | l;
                }
            }
            side = next[0] < next[1] ? next[0] < next[2] ? 0 : 2 : next[1] < next[2] ? 1 : 2;
            t = next[side];
            next[side] += dt[side];
            c[side] += st[side];
        }
        return 0xBFD0E0;
    }
}
