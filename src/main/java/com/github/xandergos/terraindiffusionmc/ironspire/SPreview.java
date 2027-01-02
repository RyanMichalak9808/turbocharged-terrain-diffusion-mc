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
 * with {@code -PsArgs="0 2"} looks at those gate directions only, {@code stairs} leaves out the walk.
 */
public final class SPreview {
    private static final int R = 560, LOW = SPlan.BOTTOM - 6, HIGH = 470, SIDE = 2 * R / 16 + 1, TALLS = (HIGH - LOW) / 16 + 1;
    /** Half the width of a player (a little less than 0.3, because spots lie beside the middle of a doorway one block wide), and its height. */
    private static final double HALF = 0.25, TALL = 1.8;

    /** Cubes of 16 blocks; where nothing is drawn there is stone up to the ground and air above it. */
    static short[][] world;
    static BlockState[] states;
    private static List<AABB>[] shapes;
    /** 0 nothing in the way, 1 a whole block, 2 something else. */
    private static byte[] plain;
    static SPlan p;
    private static final List<int[]> STEPS = new ArrayList<>();
    private static final Map<String, int[]> GOALS = new java.util.LinkedHashMap<>();
    private static final List<SCanvas.Being> BEINGS = new ArrayList<>();
    static long drawn;

    private static boolean in(int x, int y, int z) {
        return Math.abs(x) < R && Math.abs(z) < R && y >= LOW && y < HIGH;
    }

    static int block(int x, int y, int z) {
        if (!in(x, y, z)) return y <= 0 ? 1 : 0;
        int a = x + R, b = y - LOW, c = z + R;
        short[] s = world[((a >> 4) * SIDE + (c >> 4)) * TALLS + (b >> 4)];
        return s == null ? y <= 0 ? 1 : 0 : s[(a & 15) << 8 | (c & 15) << 4 | b & 15];
    }

    private static void set(int x, int y, int z, int id) {
        int a = x + R, b = y - LOW, c = z + R, i = ((a >> 4) * SIDE + (c >> 4)) * TALLS + (b >> 4);
        short[] s = world[i];
        if (s == null) {
            s = world[i] = new short[4096];
            for (int k = 0; k < 16; k++) if (LOW + (b >> 4 << 4) + k <= 0) for (int j = k; j < 4096; j += 16) s[j] = 1;
        }
        s[(a & 15) << 8 | (c & 15) << 4 | b & 15] = (short) id;
    }

    public static void main(String[] a) throws Exception {
        net.minecraft.SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        List<String> args = new ArrayList<>(List.of(String.join(" ", a).split(" ")));
        args.removeIf(String::isBlank);
        boolean walk = !args.remove("stairs");
        int turns = args.remove("low") ? 2 : 3, bad = 0;
        for (int gate = 0; gate < 4; gate++) {
            if (!args.isEmpty() && !args.contains(Integer.toString(gate))) continue;
            List<String> wrong = new ArrayList<>();
            long t = System.nanoTime();
            load(new SPlan(0, 0, 0, gate, -64, turns, 4242), wrong);
            t = (System.nanoTime() - t) / 1_000_000;
            steps(wrong);
            doors(wrong);
            if (walk) walk(wrong);
            Map<String, Integer> kinds = new TreeMap<>();
            for (String w : wrong) kinds.merge(w.split(":")[0], 1, Integer::sum);
            Map<String, Integer> who = new TreeMap<>();
            for (SCanvas.Being b : BEINGS) who.merge(b.group().startsWith("L") ? "tower" : b.group(), 1, Integer::sum);
            System.out.println("gate " + gate + ": " + drawn + " blocks drawn in " + t + " ms, " + STEPS.size() + " steps, people " + who + ", problems " + (kinds.isEmpty() ? "none" : kinds));
            Map<String, Integer> shown = new TreeMap<>();
            for (String w : wrong) if (shown.merge(w.split(":")[0], 1, Integer::sum) <= 14) System.out.println("   " + w);
            bad += wrong.size();
        }
        System.out.println(bad == 0 ? "Ironspire is sound." : bad + " problems.");
        System.exit(bad == 0 ? 0 : 1);
    }

    @SuppressWarnings("unchecked")
    static void load(SPlan plan, List<String> wrong) {
        p = plan;
        world = new short[SIDE * SIDE * TALLS][];
        STEPS.clear();
        GOALS.clear();
        BEINGS.clear();
        drawn = 0;
        List<BlockState> all = new ArrayList<>(List.of(Blocks.AIR.defaultBlockState(), Blocks.STONE.defaultBlockState()));
        Map<String, Integer> ids = new java.util.HashMap<>();
        Map<String, int[]> area = new java.util.HashMap<>();
        for (SBuilt.Part q : SBuilt.get(p).parts) {
            SCanvas c = q.canvas(p);
            int[] map = new int[c.palette.size()];
            for (int i = 0; i < map.length; i++) {
                String s = c.palette.get(i);
                Integer id = ids.get(s);
                if (id == null) {
                    String why = KBlocks.check(s);
                    if (why != null) wrong.add("bad block: " + s + " " + why);
                    int tag = s.indexOf("#loot/");
                    if (tag > 0 && SPreview.class.getResource("/data/terrain-diffusion-mc/loot_table/ironspire/" + s.substring(tag + 6) + ".json") == null) wrong.add("no such loot: " + s);
                    all.add(KBlocks.state(s));
                    ids.put(s, id = all.size() - 1);
                }
                map[i] = id;
            }
            int out = 0;
            for (Long2IntMap.Entry e : c.map.long2IntEntrySet()) {
                long k = e.getLongKey();
                int x = (int) (k >>> 38) - (1 << 25), z = (int) (k >>> 12 & 0x3FFFFFFL) - (1 << 25), y = (int) (k & 0xFFF) - 2048;
                if (!in(x, y, z)) {
                    wrong.add("outside: " + q.name + " " + x + " " + y + " " + z);
                    continue;
                }
                int u = p.u(x, z), v = p.v(x, z);
                if (u < q.u0 || u > q.u1 || v < q.v0 || v > q.v1) out++;
                set(x, y, z, map[e.getIntValue() & SCanvas.ID]);
                drawn++;
            }
            if (out > 0) wrong.add("beyond its area: " + q.name + " " + out + " blocks");
            STEPS.addAll(c.steps);
            GOALS.putAll(c.goals);
            BEINGS.addAll(c.beings);
        }
        states = all.toArray(new BlockState[0]);
        shapes = new List[states.length];
        plain = new byte[states.length];
        for (int i = 0; i < states.length; i++) {
            shapes[i] = states[i].getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).toAabbs();
            plain[i] = (byte) (open(i) ? 0 : states[i].isCollisionShapeFullBlock(EmptyBlockGetter.INSTANCE, BlockPos.ZERO) ? 1 : 2);
        }
    }

    /** The grilles in the tower open when a level is cleared. */
    private static void grilles(List<String> wrong) {
        for (int l = 0; l < SPlan.LEVELS; l++) for (int u = 2; u <= 3; u++) for (int y = 2; y <= 4; y++) {
            BlockPos q = p.at(u, p.floor(l) + y, SPlan.WELL_V + 1);
            if (!states[block(q.getX(), q.getY(), q.getZ())].is(Blocks.IRON_BARS)) wrong.add("grille: missing at level " + l + " " + name(q.getX(), q.getY(), q.getZ()));
            set(q.getX(), q.getY(), q.getZ(), 0);
        }
    }

    private static boolean open(int i) {
        return shapes[i].isEmpty() || states[i].getBlock() instanceof net.minecraft.world.level.block.DoorBlock;
    }

    private static String name(int x, int y, int z) {
        return "u " + p.u(x, z) + " y " + y + " v " + p.v(x, z) + " (" + net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(states[block(x, y, z)].getBlock()).getPath() + ")";
    }

    private static void steps(List<String> wrong) {
        grilles(wrong);
        for (int[] s : STEPS) {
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
        for (int i = 0; i < world.length; i++) if (world[i] != null) for (int j = 0; j < 4096; j++) {
            if (!(states[world[i][j]].getBlock() instanceof net.minecraft.world.level.block.DoorBlock)) continue;
            int x = (i / TALLS / SIDE) * 16 + (j >> 8) - R, z = (i / TALLS % SIDE) * 16 + (j >> 4 & 15) - R, y = (i % TALLS) * 16 + (j & 15) + LOW;
            BlockState st = states[world[i][j]];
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
            if (plain[b] == 0) continue;
            if (plain[b] == 1) {
                if (j + 1 > y + e && j < y + TALL - e) return false;
                continue;
            }
            for (AABB s : shapes[b]) if (i + s.maxX > lx && i + s.minX < hx && k + s.maxZ > lz && k + s.minZ < hz && j + s.maxY > y + e && j + s.minY < y + TALL - e) return false;
        }
        return true;
    }

    /** The highest floor under a player no higher than {@code y}, looking down {@code depth}; NaN when there is none. */
    private static double floor(double x, double y, double z, double depth) {
        double best = Double.NaN, e = 1e-4;
        for (int i = (int) Math.floor(x - HALF + e); i <= Math.floor(x + HALF - e); i++) for (int k = (int) Math.floor(z - HALF + e); k <= Math.floor(z + HALF - e); k++) for (int j = (int) Math.floor(y); j >= Math.floor(y - depth) - 1; j--) {
            int b = block(i, j, k);
            if (plain[b] == 0) continue;
            if (plain[b] == 1) {
                if (j + 1 <= y + e && j + 1 >= y - depth - e && !(best >= j + 1)) best = j + 1;
                continue;
            }
            for (AABB s : shapes[b]) if (i + s.maxX > x - HALF + e && i + s.minX < x + HALF - e && k + s.maxZ > z - HALF + e && k + s.minZ < z + HALF - e && j + s.maxY <= y + e && j + s.maxY >= y - depth - e && !(best >= j + s.maxY)) best = j + s.maxY;
        }
        return best;
    }

    private static long spot(int qx, int qz, double y) {
        return (long) (qx + 2048) << 32 | (long) (qz + 2048) << 16 | Math.round((y - LOW) * 16);
    }

    private static void walk(List<String> wrong) {
        BlockPos start = p.at(0, 1, SWall.GATE_OUT + 6);
        LongOpenHashSet seen = new LongOpenHashSet(1 << 24);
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
        for (Map.Entry<String, int[]> g : GOALS.entrySet()) {
            int[] q = g.getValue();
            if (!reached(seen, q[0], q[1], q[2], 1)) wrong.add("not reached: " + g.getKey() + " " + name(q[0], q[1], q[2]));
        }
        for (SCanvas.Being b : BEINGS) {
            if (shapes[block(b.x(), b.y(), b.z())].stream().anyMatch(s -> s.maxY > 0.1) || !open(block(b.x(), b.y() + 1, b.z())) || shapes[block(b.x(), b.y() - 1, b.z())].isEmpty()) wrong.add("nobody can stand here: " + b.kind() + " " + name(b.x(), b.y(), b.z()));
            else if (!b.group().equals("prison") && !b.group().equals("pens") && !b.kind().equals("stand") && !reached(seen, b.x(), b.y(), b.z(), 2)) wrong.add("soldier out of reach: " + b.kind() + " " + b.group() + " " + name(b.x(), b.y(), b.z()));
        }
        int stairs = 0;
        for (int[] s : STEPS) {
            boolean ok = false;
            for (int i = 0; i < 2; i++) for (int k = 0; k < 2; k++) ok |= seen.contains(spot(s[0] * 2 + i, s[2] * 2 + k, s[1] + 1)) || seen.contains(spot(s[0] * 2 + i, s[2] * 2 + k, s[1] + 0.5));
            if (!ok) {
                stairs++;
                wrong.add("step never walked on: " + name(s[0], s[1], s[2]));
            }
        }
        System.out.println("   walked on " + seen.size() + " spots, " + (STEPS.size() - stairs) + " of " + STEPS.size() + " steps");
    }

    private static boolean reached(LongOpenHashSet seen, int x, int y, int z, int reach) {
        for (int i = -2 * reach; i <= 2 * reach + 1; i++) for (int k = -2 * reach; k <= 2 * reach + 1; k++) for (int h = -8; h <= 16; h++) if (seen.contains(spot(x * 2 + i, z * 2 + k, y + h / 16.0))) return true;
        return false;
    }
}
