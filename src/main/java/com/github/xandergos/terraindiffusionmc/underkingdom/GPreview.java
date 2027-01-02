package com.github.xandergos.terraindiffusionmc.underkingdom;

import com.github.xandergos.terraindiffusionmc.underlands.MiningStrata;
import com.github.xandergos.terraindiffusionmc.underlands.UnderlandsLayout;
import com.github.xandergos.terraindiffusionmc.underlands.UnderlandsSeed;

import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

/**
 * Offline check and pictures of a whole Great Kingdom, without a world: builds the plan, the city and every building into
 * one block array, reports overlaps, gaps and unknown blocks, and renders views with the game's textures and block light.
 *
 * <p>Arguments: output directory, directory with the client's block textures, world scale, site number, then views as
 * {@code name:u,y,v:u,y,v[:fov]} (camera and target in the plan's local coordinates).</p>
 */
public final class GPreview {
    private static final double AMB = System.getenv("AMB") == null ? 0.30 : Double.parseDouble(System.getenv("AMB"));
    static int W, H, D, X0, Y0, Z0;
    static short[] ids;
    static byte[] warm, cold;
    static final List<String> NAMES = new ArrayList<>();
    static final Map<String, Short> INDEX = new HashMap<>();
    /** Every spot the walk test reached. */
    static java.util.BitSet reached;

    private GPreview() {
    }

    static short id(String s) {
        s = KBlocks.block(s);
        if (s.startsWith("minecraft:")) s = s.substring(10);
        Short i = INDEX.get(s);
        if (i == null) {
            i = (short) NAMES.size();
            NAMES.add(s);
            INDEX.put(s, i);
        }
        return i;
    }

    static int at(int x, int y, int z) {
        return ((y - Y0) * D + z - Z0) * W + x - X0;
    }

    static boolean in(int x, int y, int z) {
        return x >= X0 && y >= Y0 && z >= Z0 && x < X0 + W && y < Y0 + H && z < Z0 + D;
    }

    public static void main(String[] a) throws Exception {
        Path dir = Path.of(a[0]);
        Files.createDirectories(dir);
        int scale = Integer.parseInt(a[2]), want = Integer.parseInt(a[3]);
        net.minecraft.SharedConstants.tryDetectVersion();
        net.minecraft.server.Bootstrap.bootStrap();
        UnderlandsLayout layout = UnderlandsLayout.of(scale, UnderlandsLayout.minYForScale(scale));
        int surface = System.getenv("SURF") == null ? 90 : Integer.parseInt(System.getenv("SURF"));
        KSampler.Field f = KPreview.field(new UnderlandsSeed(12345L, layout, true), new MiningStrata(12345L, layout, MiningStrata.Options.ALL, (x, z) -> surface));
        KModel m = null;
        for (int i = 0, n = 0; i < 60 && n <= want; i++) {
            KModel t = KSampler.find(f, (x, z) -> surface, 20008 + i % 6 * 640, 31008 + i / 6 * 640, layout.floorY(), layout.topY());
            if (System.getenv("LOW") != null) t = KSampler.hall(f, (x, z) -> surface, 20008 + i % 6 * 640, 31008 + i / 6 * 640, scale, layout.minY());
            if (t != null && n++ == want) m = t;
        }
        if (m == null) throw new IllegalStateException("no such site");
        if (System.getenv("GATE") != null) m.gate = Integer.parseInt(System.getenv("GATE"));
        long seed = 12345L ^ (m.cx * 31L + m.cz);
        KGen gen = KGen.of(m, seed);
        String only = System.getenv("ONLY");
        GPlan p = GPlan.of(gen, m.gate, layout.minY(), (x, z) -> surface);
        if (p.river != null) System.out.printf("river: side %d, a drop every %d blocks, %d runs, sea at %d,%d%n", p.river.side, p.river.step, p.river.runs.size(), p.river.seaU, p.river.seaV);
        System.out.printf("kingdom %d,%d F %d Rc %d Rw %d gate %s depth %d forge %d dungeon %d x %d quarry %d parts %d%n", p.cx, p.cz, p.F, p.Rc, p.Rw, P.DIRS[p.gate], p.F - p.minY,
                p.forgeFloor, p.levels, p.levelHeight, p.quarryFloor, p.parts.size());
        byte[] map = KDeeds.paint(p);
        int side = (int) Math.sqrt(map.length);
        BufferedImage drawn = new BufferedImage(side, side, BufferedImage.TYPE_INT_RGB);
        for (int i = 0; i < map.length; i++) drawn.setRGB(i % side, i / side, net.minecraft.world.level.material.MapColor.getColorFromPackedId(map[i]));
        javax.imageio.ImageIO.write(drawn, "png", dir.resolve("map.png").toFile());
        int R = p.Rw + 50;
        X0 = p.cx - R;
        Z0 = p.cz - R;
        Y0 = p.minY;
        int out = p.river == null ? p.hall > 0 ? 250 : 90 : 290;
        X0 -= p.gate == 3 ? out : 0;
        Z0 -= p.gate == 0 ? out : 0;
        W = 2 * R + 1 + ((p.gate & 1) == 1 ? out : 0);
        D = 2 * R + 1 + ((p.gate & 1) == 0 ? out : 0);
        H = Math.max(p.F + 140, p.river == null ? 0 : GPlan.SEA + 40) - Y0;
        ids = new short[W * D * H];
        id("air");
        short rock = id("deepslate"), tuff = id("tuff"), bed = id("bedrock");
        Arrays.fill(ids, rock);
        for (int x = X0; x < X0 + W; x++) for (int z = Z0; z < Z0 + D; z++) {
            for (int y = Y0; y < Y0 + 5; y++) ids[at(x, y, z)] = bed;
            if (surface < GPlan.SEA) for (int y = surface; y < Y0 + H; y++) ids[at(x, y, z)] = y > GPlan.SEA ? 0 : id("water[level=0]");
            if (p.carved(x, z)) {
                int g = p.ground(x, z), r = Math.min(p.roof(x, z), Y0 + H - 1);
                ids[at(x, g, z)] = id(p.cover(x, z));
                int b = GGround.wallBase(p, x, z, g);
                if (b < g - GGround.CRUST) for (int y = b; y < g; y++) ids[at(x, y, z)] = id(p.bed(x, y, z));
                for (int y = g + 1; y <= r; y++) ids[at(x, y, z)] = 0;
                if (p.moat(x, z)) for (int y = g + 1; y <= p.F + GPlan.LAVA; y++) ids[at(x, y, z)] = id("lava[level=0]");
            } else if (m.open(x, z) && Math.hypot(x - p.cx, z - p.cz) <= p.Rc + 1) {
                for (int y = m.floorY(x, z) + 1; y < Math.min(m.ceilY(x, z), Y0 + H); y++) ids[at(x, y, z)] = 0;
            }
        }
        long t0 = System.nanoTime(), slowest = 0;
        String slow = "";
        short[] owner = new short[ids.length];
        Map<String, int[]> clash = new java.util.TreeMap<>();
        Map<String, Integer> blocks = new java.util.TreeMap<>(), mobs = new java.util.TreeMap<>(), tags = new java.util.TreeMap<>();
        java.util.Set<String> faults = new java.util.HashSet<>();
        List<Object[]> goals = new ArrayList<>();
        for (int i = 0; i <= p.parts.size(); i++) {
            long t1 = System.nanoTime();
            KCanvas c;
            GPart part = null;
            if (i < p.parts.size()) {
                part = p.parts.get(i);
                if (part.name.equals(System.getenv("SKIP")) || only != null && !part.name.matches(only)) continue;
                GCanvas gc = new GCanvas(p);
                part.build.accept(gc);
                if (System.getenv("DARK") == null) GLight.part(gc, part.name);
                c = gc;
                if (gc.map.size() > 0 && (gc.minX < part.x0 || gc.maxX > part.x1 || gc.minZ < part.z0 || gc.maxZ > part.z1)) {
                    System.out.printf("OUTSIDE ITS AREA: %s %d,%d..%d,%d wrote %d,%d..%d,%d%n", part.name, part.x0, part.z0, part.x1, part.z1, gc.minX, gc.minZ, gc.maxX, gc.maxZ);
                }
            } else if (only != null && !"city".matches(only)) continue;
            else c = KGen.generate(m, seed);
            for (String s : c.palette) {
                String e = s.equals("minecraft:air") ? null : KBlocks.check(s);
                if (e == null) e = contents(s);
                if (e != null && faults.add(s)) System.out.println("BAD BLOCK " + s + ": " + e);
            }
            String name = part == null ? "city" : part.name;
            int me = i + 1;
            boolean[] solidId = new boolean[c.palette.size()];
            for (int k = 0; k < solidId.length; k++) {
                solidId[k] = !KBlocks.block(c.palette.get(k)).endsWith("air");
                String s = c.palette.get(k);
                if (s.contains("#loot") || s.contains("#spawner")) tags.merge(s.substring(s.indexOf('#')), 1, Integer::sum);
            }
            c.map.forEach((key, val) -> {
                int x = KMap.ux(key), y = KMap.uy(key), z = KMap.uz(key);
                if (!in(x, y, z)) return;
                int q = at(x, y, z), k = val & KCanvas.IDMASK;
                String nm = c.palette.get(k);
                if ((val & KCanvas.SOFT) != 0 && ids[q] != 0) return;
                if (owner[q] != 0 && owner[q] != me) {
                    String other = p.parts.get(owner[q] - 1).name;
                    boolean was = ids[q] != 0, is = solidId[k];
                    if (was != is || was && is) clash.computeIfAbsent(other + " / " + name, z0 -> new int[4])[was && !is ? 0 : was ? 1 : 2]++;
                }
                owner[q] = (short) me;
                ids[q] = id(nm);
                if (nm.contains("#loot") || nm.contains("_door[") && nm.contains("half=lower")) goals.add(new Object[]{name, x, y, z, nm.contains("#") ? nm.substring(nm.indexOf('#')) : "door", q, ids[q]});
                if ((val & KCanvas.DOWN) != 0) for (int h = y - 1; h > Y0 && ids[at(x, h, z)] == 0; h--) ids[at(x, h, z)] = id(nm);
                if ((val & KCanvas.UP) != 0) for (int h = y + 1; h < Y0 + H && ids[at(x, h, z)] == 0; h++) ids[at(x, h, z)] = id(nm);
            });
            if (part != null) for (KCanvas.Being b : c.mobs) goals.add(new Object[]{name, b.x(), b.y(), b.z(), b.kind(), -1, (short) 0});
            for (KCanvas.Being b : c.mobs) mobs.merge((part == null ? "city " : "") + b.kind(), 1, Integer::sum);
            blocks.merge(name, c.map.size(), Integer::sum);
            long dt = System.nanoTime() - t1;
            if (dt > slowest && part != null) {
                slowest = dt;
                slow = name;
            }
        }
        System.out.printf("built in %.1f s, slowest part %s %.2f s%n", (System.nanoTime() - t0) / 1e9, slow, slowest / 1e9);
        System.out.println("blocks per kind " + blocks);
        System.out.println("people " + mobs);
        clash.forEach((k, v) -> System.out.printf("overlap %s: cut away %d, replaced %d, filled %d%n", k, v[0], v[1], v[2]));
        whose = owner;
        if (System.getenv("HASH") != null) {
            long hash = 1;
            for (short i : ids) hash = hash * 1000003 + NAMES.get(i).hashCode();
            System.out.printf("HASH %016x%n", hash);
            System.exit(0);
        }
        walk(p, gen, goals);
        ways(p);
        breach(p);
        if (a.length > 4 || System.getenv("LIGHT") != null) {
            light();
            brightness(p, m);
            rooms(p, owner);
            Tex.load(Path.of(a[1]));
            // BRIDGE=step shows the drawbridge on its way up
            if (System.getenv("BRIDGE") != null) {
                GCanvas c = KGate.frame(p);
                for (int step : new int[]{0, Integer.parseInt(System.getenv("BRIDGE"))}) GGate.shape(c, GGate.BRIDGE, step).forEach((k, b) -> {
                    int q = at(c.x(KMap.ux(k), KMap.uz(k)), c.y(KMap.uy(k)), c.z(KMap.ux(k), KMap.uz(k)));
                    ids[q] = step == 0 ? 0 : id(b);
                });
            }
            for (int i = 4; i < a.length; i++) view(p, dir, a[i]);
        }
    }

    /** Null if the contents of a tagged block (items, spawned creature, loot table) exist. */
    private static String contents(String s) {
        int i = s.indexOf('#');
        if (i < 0) return null;
        String t = s.substring(i + 1);
        if (t.startsWith("rack:")) {
            for (String n : t.substring(5).split(",")) if (!net.minecraft.core.registries.BuiltInRegistries.ITEM.containsKey(net.minecraft.resources.Identifier.withDefaultNamespace(n))) return "no item " + n;
        } else if (t.startsWith("spawner:")) {
            if (!net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.containsKey(net.minecraft.resources.Identifier.withDefaultNamespace(t.substring(8)))) return "no creature " + t;
        } else if (t.startsWith("loot/") && GPreview.class.getResource("/data/terrain-diffusion-mc/loot_table/underkingdom/" + t.substring(5) + ".json") == null) return "no loot table";
        else if (t.startsWith("stock:")) return KStock.check(t.substring(6));
        return null;
    }

    /** The great stair and the cargo lift have to be open from the yard to the forge, and nothing natural may lie on a yard. */
    private static void ways(GPlan p) {
        if (p.lower()) {
            int level = GForge.level(p), blocked = 0, x = p.cx - GPlan.FORGE_WEST, z = p.cz, fu = p.u(x, z), fv = p.v(x, z);
            for (int v = GPlan.FORGE_R; v <= GForge.head(p) + 8; v++) for (int o = -3; o <= 3; o++) {
                int[] q = GMason.r(p.west(), o, v);
                int y = p.F + p.forgeFloor + Math.min(-p.forgeFloor, GForge.step(v, level));
                for (int k = 1; k <= 4; k++) if (solid(ids[at(p.x(fu + q[0], fv + q[1]), y + k, p.z(fu + q[0], fv + q[1]))])) {
                    blocked++;
                    System.out.println("in the forge stair's way: " + o + "," + k + "," + v);
                }
            }
            int[] q = GMason.r(p.west(), GDeep.LIFT_U, GDeep.liftV(p));
            int shaft = 0;
            for (int y = p.forgeFloor + 9; y < 0; y++) for (int o = -2; o <= 2; o++) if (solid(ids[at(p.x(fu + q[0] + o, fv + q[1]), p.F + y, p.z(fu + q[0] + o, fv + q[1]))])) shaft++;
            System.out.printf("forge stair: %d blocks in the way, lift: %d, level way of %d%n", blocked, shaft, level);
        }
        Map<String, Integer> buried = new java.util.TreeMap<>();
        for (GPart q : p.parts) if (q.ground) {
            int worst = 0;
            for (int x = q.x0; x <= q.x1; x += 2) for (int z = q.z0; z <= q.z1; z += 2) if (p.carved(x, z)) worst = Math.max(worst, p.ground(x, z) - p.F);
            if (worst > 1) buried.merge(q.name, worst, Math::max);
        }
        System.out.println("hills in the area of parts that stand on the ground: " + buried);
    }

    private static boolean solid(short id) {
        String n = NAMES.get(id);
        return id != 0 && !n.contains("banner") && !n.contains("carpet");
    }

    // ---- can everything be reached on foot? ----

    private static byte[] walkKinds() {
        byte[] k = new byte[NAMES.size()];
        for (int i = 0; i < k.length; i++) {
            String n = NAMES.get(i), b = n.contains("[") ? n.substring(0, n.indexOf('[')) : n;
            // 1 free, 2 ladder or water, 3 support that cannot be stepped onto, 0 solid, 4 deadly
            if (b.equals("lava") || b.endsWith("fire") && !b.endsWith("campfire")) k[i] = 4;
            else if (b.equals("water") || b.equals("ladder") || b.endsWith("vines") || b.endsWith("vines_plant") || b.equals("spruce_trapdoor") && !n.contains("open=true")) k[i] = 2;
            else if (b.equals("air") || b.endsWith("carpet") || b.endsWith("torch") || b.endsWith("rail") || b.endsWith("fern") || b.endsWith("_mushroom") || b.endsWith("roots") || b.endsWith("_door") || b.endsWith("fence_gate") || b.endsWith("trapdoor") && n.contains("open=true")
                    || b.endsWith("plate") || b.endsWith("button") || b.endsWith("candle") || b.endsWith("cobweb") || b.equals("wheat") || b.equals("potatoes") || b.equals("carrots") || b.equals("beetroots") || b.equals("lily_pad") || b.endsWith("skull") || b.contains("banner") || b.equals("lightning_rod")) k[i] = 1;
            else if (b.endsWith("fence") || b.endsWith("_wall") || b.endsWith("bars") || b.endsWith("pane") || b.endsWith("lantern") && !b.equals("sea_lantern") || b.endsWith("chain")) k[i] = 3;
        }
        return k;
    }

    /** Fills every spot a walker can get to from the avenue without breaking or placing blocks, then lists goals (chests, doors, people) out of its reach. */
    private static short[] whose;

    private static void walk(GPlan p, KGen gen, List<Object[]> goals) {
        byte[] kind = walkKinds();
        // whoever has the keys
        for (KLocks.Lock l : p.locks()) for (int x = l.x0(); x <= l.x1(); x++) for (int y = l.y0(); y <= l.y1(); y++) for (int z = l.z0(); z <= l.z1(); z++) ids[at(x, y, z)] = 0;
        java.util.BitSet seen = new java.util.BitSet(ids.length);
        int[] q = new int[1 << 20];
        int head = 0, tail = 0, start = at(p.x(0, p.Rw - 40), p.F + 1, p.z(0, p.Rw - 40)), up = W * D;
        q[tail++] = start;
        seen.set(start);
        int[] dirs = {1, -1, W, -W};
        int[][] edges = {new int[1 << 20], new int[1 << 20]};
        int made = 0;
        while (head < tail) {
            int c = q[head++];
            int[] next = new int[8];
            int n = 0;
            boolean climb = kind[ids[c]] == 2;
            if (climb && free(kind, c + up)) next[n++] = c + up;
            if ((climb || kind[ids[c - up]] == 2) && free(kind, c - up)) next[n++] = c - up;
            for (int d : dirs) {
                int t = c + d;
                if (free(kind, t) && free(kind, t + up)) {
                    int drop = 0;
                    while (drop < 4 && free(kind, t - up) && kind[ids[t]] != 2) {
                        t -= up;
                        drop++;
                    }
                    if (drop < 4 && kind[ids[t - up]] != 4) next[n++] = t;
                } else if (kind[ids[t]] == 0 && free(kind, t + up) && free(kind, t + 2 * up) && free(kind, c + 2 * up)) next[n++] = t + up;
            }
            for (int i = 0; i < n; i++) {
                if (edges[0].length == made) for (int k = 0; k < 2; k++) edges[k] = Arrays.copyOf(edges[k], made * 2);
                edges[0][made] = c;
                edges[1][made++] = next[i];
                if (seen.get(next[i])) continue;
                seen.set(next[i]);
                if (tail == q.length) q = Arrays.copyOf(q, q.length * 2);
                q[tail++] = next[i];
            }
        }
        // SLICE=u0,v0,u1,v1,y;... prints a level: # solid, . free, * reached, o climbable
        String slices = System.getenv("SLICE");
        if (slices != null) for (String one : slices.split(";")) {
            int[] b = Arrays.stream(one.split(",")).mapToInt(Integer::parseInt).toArray();
            System.out.printf("slice at %d, u %d to %d, v %d down to %d%n", b[4], b[0], b[2], b[3], b[1]);
            for (int v = b[3]; v >= b[1]; v--) {
                StringBuilder line = new StringBuilder();
                for (int u = b[0]; u <= b[2]; u++) {
                    int i = at(p.x(u, v), p.F + b[4], p.z(u, v));
                    line.append(seen.get(i) ? '*' : kind[ids[i]] == 2 ? 'o' : free(kind, i) ? '.' : '#');
                }
                System.out.printf("%s%n", line);
            }
        }
        reached = seen;
        // where somebody can drop in but not climb out again: a stair that ends too low is one of those places
        java.util.BitSet home = new java.util.BitSet(ids.length);
        home.set(start);
        for (boolean more = true; more; ) {
            more = false;
            for (int i = made - 1; i >= 0; i--) if (home.get(edges[1][i]) && !home.get(edges[0][i])) {
                home.set(edges[0][i]);
                more = true;
            }
        }
        Map<String, Integer> stuck = new java.util.TreeMap<>();
        // BACK=part name: where the way down that part breaks off
        String back = System.getenv("BACK");
        int shown = 0;
        if (back != null) for (int i = 0; i < made && shown < 30; i++) if (home.get(edges[0][i]) && !home.get(edges[1][i])) {
            int e = edges[0][i], t = edges[1][i], x = t % W + X0, z = t / W % D + Z0, o = whose[t - up] - 1;
            if (o < 0 || o >= p.parts.size() || !p.parts.get(o).name.startsWith(back)) continue;
            System.out.println("one way: " + p.u(e % W + X0, e / W % D + Z0) + "," + (e / up + Y0 - p.F) + "," + p.v(e % W + X0, e / W % D + Z0) + " to " + p.u(x, z) + "," + (t / up + Y0 - p.F) + "," + p.v(x, z));
            shown++;
        }
        for (int i = 0; i < tail; i++) if (!home.get(q[i])) {
            int x = q[i] % W + X0, z = q[i] / W % D + Z0, o = whose[q[i] - up] - 1;
            stuck.merge((o < 0 ? "ground" : o < p.parts.size() ? p.parts.get(o).name : "city") + " " + (q[i] / up + Y0 - p.F) + "@" + Math.floorDiv(p.u(x, z), 48) * 48 + "," + Math.floorDiv(p.v(x, z), 48) * 48, 1, Integer::sum);
        }
        System.out.println("NO WAY BACK from " + stuck.values().stream().mapToInt(k -> k).sum() + " spots: " + stuck.entrySet().stream().sorted((a, b) -> b.getValue() - a.getValue()).limit(24).toList());
        Map<String, List<String>> lost = new java.util.TreeMap<>();
        Map<String, Integer> all = new java.util.TreeMap<>();
        for (Object[] g : goals) {
            int x = (int) g[1], y = (int) g[2], z = (int) g[3], i = (int) g[5];
            if (i >= 0 && ids[i] != (short) g[6]) continue;
            all.merge((String) g[0], 1, Integer::sum);
            boolean ok = false;
            for (int dx = -2; dx <= 2 && !ok; dx++) for (int dz = -2; dz <= 2 && !ok; dz++) for (int dy = -2; dy <= 1 && !ok; dy++) ok = in(x + dx, y + dy, z + dz) && seen.get(at(x + dx, y + dy, z + dz));
            if (!ok) lost.computeIfAbsent((String) g[0], k -> new ArrayList<>()).add(g[4] + "@" + p.u(x, z) + "," + (y - p.F) + "," + p.v(x, z));
        }
        int[] low = {999, 0, 0};
        for (int i = 0; i < tail; i++) {
            int x = q[i] % W + X0, z = q[i] / W % D + Z0, y = q[i] / up + Y0 - p.F, u = p.u(x, z), v = p.v(x, z);
            if (y < low[0] && Math.hypot(u - GPlan.QUARRY_U, v - GPlan.QUARRY_V) < GPlan.QUARRY_R) low = new int[]{y, u, v};
        }
        Map<String, Integer> sights = new java.util.TreeMap<>();
        for (int i = 0; i < tail; i++) {
            int x = q[i] % W + X0, z = q[i] / W % D + Z0, y = q[i] / up + Y0;
            String sight = KDeeds.sight(p, p.u(x, z), y - p.F, p.v(x, z), null);
            if (sight == null && Math.hypot(x - p.cx, z - p.cz) < p.Rc) sight = KDeeds.indoors(gen, new net.minecraft.core.BlockPos(x, y, z));
            if (sight != null) sights.merge(sight, 1, Integer::sum);
        }
        System.out.printf("walk: sights %s%n", sights);
        System.out.printf("walk: %d spots reached, lowest in the quarry %d at %d,%d%n", tail, low[0], low[1], low[2]);
        lost.forEach((k, v) -> System.out.printf("OUT OF REACH %s: %d of %d, e.g. %s%n", k, v.size(), all.get(k), v.subList(0, Math.min(9, v.size()))));
    }

    /** Looks for holes in the outer wall: air that leads from the land outside to the land inside below the walkway, other than through the gate. */
    private static void breach(GPlan p) {
        int up = W * D, head = 0, tail = 0, holes = 0;
        java.util.BitSet seen = new java.util.BitSet(ids.length);
        int[] q = new int[1 << 22];
        for (int x = X0; x < X0 + W; x++) for (int z = Z0; z < Z0 + D; z++) {
            double r = Math.hypot(x - p.cx, z - p.cz);
            if (r < p.Rw + 25 || r > p.Rw + 26 || !p.carved(x, z)) continue;
            int i = at(x, p.F + 4, z);
            if (ids[i] == 0 && !seen.get(i)) {
                seen.set(i);
                q[tail++] = i;
            }
        }
        while (head < tail) {
            int c = q[head++];
            for (int d : new int[]{1, -1, W, -W, up, -up}) {
                int t = c + d;
                if (t < 0 || t >= ids.length || seen.get(t) || ids[t] != 0) continue;
                int x = t % W + X0, z = t / W % D + Z0, y = t / up + Y0 - p.F, u = p.u(x, z), v = p.v(x, z);
                double r = Math.hypot(u, v);
                if (y > GPlan.WALK - 4 || r > p.Rw + 27 || v > 0 && Math.abs(u) < 10) continue;
                if (r < p.Rw - 16) {
                    if (holes++ < 6) System.out.printf("HOLE IN THE OUTER WALL near %d,%d,%d%n", u, y, v);
                    continue;
                }
                seen.set(t);
                if (tail == q.length) q = Arrays.copyOf(q, tail * 2);
                q[tail++] = t;
            }
        }
        System.out.printf("outer wall: %d air blocks searched, %d holes%n", tail, holes);
    }

    private static boolean free(byte[] kind, int c) {
        if (c < 0 || c >= ids.length) return false;
        int k = kind[ids[c]];
        return k == 1 || k == 2;
    }

    // ---- block light ----

    /** How bright a walker finds the lanes and the open ground inside the outer wall, and the air under the roof over the keep. */
    private static void brightness(GPlan p, KModel m) {
        long[][] n = new long[4][3];
        Map<String, Integer> dark = new java.util.TreeMap<>();
        for (int x = p.cx - p.Rw; x <= p.cx + p.Rw; x++) for (int z = p.cz - p.Rw; z <= p.cz + p.Rw; z++) {
            double r = Math.hypot(x - p.cx, z - p.cz);
            if (r < p.Rc + 80) {
                int y = r <= p.Rc ? m.ceilY(x, z) : p.carved(x, z) ? p.roof(x, z) + 1 : Integer.MAX_VALUE;
                for (int k = 0; y != Integer.MAX_VALUE && k < 12; k++, y--) if (in(x, y, z) && ids[at(x, y, z)] == 0) {
                    tally(n[3], x, y - 1, z);
                    break;
                }
            }
            if (r < p.Rc + 14 || r > p.Rw - 30 || !p.carved(x, z)) continue;
            int u = p.u(x, z), v = p.v(x, z), y = p.ground(x, z) + 1;
            if (u < 0 && v < 0 && p.pit(u, v) > 0 || ids[at(x, y, z)] != 0 || ids[at(x, y + 1, z)] != 0) continue;
            double road = p.road(u, v);
            if (road <= 0 && Math.max(warm[at(x, y, z)], cold[at(x, y, z)]) < 4) dark.merge(Math.floorDiv(u, 40) * 40 + "," + Math.floorDiv(v, 40) * 40, 1, Integer::sum);
            tally(n[road <= 0 ? 0 : road < 12 ? 1 : 2], x, y, z);
        }
        System.out.println("dark lanes, by 40 block square: " + dark.entrySet().stream().sorted((a, b) -> b.getValue() - a.getValue()).limit(12).toList());
        String[] what = {"on the lanes", "beside the lanes", "open ground", "under the roof over the keep"};
        for (int k = 0; k < 4; k++) System.out.printf("light %s: %.1f on average, %.1f%% darker than 4, %d spots%n", what[k], n[k][1] / Math.max(1.0, n[k][0]), 100.0 * n[k][2] / Math.max(1, n[k][0]), n[k][0]);
    }

    /**
     * How bright every building is where people walk, under its roof and in the open, and a map of the light on the ground of the
     * military base. ROOMS=name prints where in the buildings of that name the darkest spots are.
     */
    private static void rooms(GPlan p, short[] owner) throws Exception {
        int up = W * D;
        String ask = System.getenv("ROOMS");
        Map<String, long[]> all = new java.util.TreeMap<>();
        Map<String, Integer> where = new java.util.TreeMap<>();
        for (int i = reached.nextSetBit(0); i >= 0; i = reached.nextSetBit(i + 1)) {
            if (ids[i] != 0 && glow(NAMES.get(ids[i])) != 0 || owner[i - up] == 0) continue;
            int o = owner[i - up] - 1;
            String name = o < p.parts.size() ? p.parts.get(o).name : "city";
            boolean in = false;
            for (int k = 2; k < 34 && !in && i + k * up < ids.length; k++) in = ids[i + k * up] != 0 && owner[i + k * up] != 0;
            int l = Math.max(warm[i], cold[i]);
            long[] n = all.computeIfAbsent(name + (in ? " (inside)" : " (open)"), z -> new long[4]);
            n[0]++;
            n[1] += l;
            if (l < 4) n[2]++;
            if (l < 8) n[3]++;
            if (l < 8 && name.equals(ask)) {
                int x = i % W + X0, z = i / W % D + Z0, u = p.u(x, z), v = p.v(x, z);
                where.merge((in ? "in " : "out ") + (i / up + Y0 - p.F) + ": " + Math.floorDiv(u, 6) * 6 + "," + Math.floorDiv(v, 6) * 6, 1, Integer::sum);
            }
        }
        System.out.println("light where people walk: spots, average, % under 4, % under 8");
        all.entrySet().stream().filter(e -> e.getValue()[0] > 40).sorted((a, b) -> Double.compare(b.getValue()[3] / (double) b.getValue()[0], a.getValue()[3] / (double) a.getValue()[0]))
                .forEach(e -> System.out.printf("  %-34s %6d %5.1f %5.1f %5.1f%n", e.getKey(), e.getValue()[0], e.getValue()[1] / (double) e.getValue()[0], 100.0 * e.getValue()[2] / e.getValue()[0], 100.0 * e.getValue()[3] / e.getValue()[0]));
        if (ask != null) System.out.println("dark in " + ask + ": " + where.entrySet().stream().sorted((a, b) -> b.getValue() - a.getValue()).limit(40).toList());
    }

    private static void tally(long[] n, int x, int y, int z) {
        if (!in(x, y, z)) return;
        int l = Math.max(warm[at(x, y, z)], cold[at(x, y, z)]);
        n[0]++;
        n[1] += l;
        if (l < 4) n[2]++;
    }

    /** Light of a block for the pictures: below zero when it is blue. */
    static int glow(String n) {
        int l = GLight.glow(n);
        return n.contains("soul") || n.startsWith("sea_lantern") || n.startsWith("verdant") || n.startsWith("pearl") || n.startsWith("beacon") || n.startsWith("crying") ? -l : l;
    }


    static void light() {
        warm = new byte[ids.length];
        cold = new byte[ids.length];
        int n = NAMES.size();
        boolean[] op = new boolean[n];
        int[] gl = new int[n];
        for (int i = 0; i < n; i++) {
            op[i] = GLight.opaque(NAMES.get(i));
            gl[i] = glow(NAMES.get(i));
        }
        IntStream.range(0, 2).parallel().forEach(k -> {
            byte[] l = k == 0 ? warm : cold;
            int[] q = new int[1 << 20], nq = new int[1 << 20];
            int size = 0;
            List<int[]> levels = new ArrayList<>();
            for (int s = 15; s > 0; s--) {
                int ns = 0;
                for (int i = 0; i < ids.length; i++) {
                    int g = gl[ids[i]];
                    if ((k == 0 ? g : -g) == s && l[i] < s) {
                        l[i] = (byte) s;
                        if (size == q.length) q = Arrays.copyOf(q, size * 2);
                        q[size++] = i;
                    }
                }
                for (int j = 0; j < size; j++) {
                    int i = q[j];
                    for (int d : new int[]{1, -1, W, -W, W * D, -W * D}) {
                        int t = i + d;
                        if (t < 0 || t >= ids.length || op[ids[t]] || l[t] >= s - 1) continue;
                        l[t] = (byte) (s - 1);
                        if (ns == nq.length) nq = Arrays.copyOf(nq, ns * 2);
                        nq[ns++] = t;
                    }
                }
                int[] tmp = q;
                q = nq;
                nq = tmp;
                size = ns;
            }
        });
    }

    // ---- textures and shapes ----

    static final class Tex {
        static int[][] side, top;
        static double[][][] boxes;
        static boolean[] see;

        static int[] image(Path dir, String n) {
            try {
                File f = dir.resolve(n + ".png").toFile();
                if (!f.exists()) return null;
                BufferedImage b = javax.imageio.ImageIO.read(f);
                int[] o = new int[256];
                for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) o[y * 16 + x] = b.getRGB(x * b.getWidth() / 16, y * b.getWidth() / 16);
                return o;
            } catch (Exception e) {
                return null;
            }
        }

        /** The biome colour the game gives to leaves and grass. */
        private static int[] green(int[] i) {
            int[] o = new int[i.length];
            for (int k = 0; k < i.length; k++) o[k] = i[k] & 0xFF000000 | (i[k] >> 16 & 255) * 0x62 / 255 << 16 | (i[k] >> 8 & 255) * 0xA0 / 255 << 8 | (i[k] & 255) * 0x3C / 255;
            return o;
        }

        static int[] find(Path dir, String base, boolean up) {
            String b = base.replace("waxed_", "").replace("infested_", "");
            List<String> t = new ArrayList<>();
            if (b.equals("water")) b = "water_still";
            if (b.equals("lava")) b = "lava_still";
            if (b.startsWith("cave_vines")) b = b + "_lit";
            if (b.endsWith("carpet")) b = b.equals("moss_carpet") ? "moss_block" : b.replace("_carpet", "_wool");
            if (b.endsWith("_bed")) b = b.replace("_bed", "_wool");
            if (b.endsWith("_banner")) b = b.replace("_wall_banner", "_wool").replace("_banner", "_wool");
            if (b.endsWith("chest") || b.equals("lectern")) b = "oak_planks";
            if (b.equals("soul_fire")) b = "soul_fire_0";
            if (b.equals("fire")) b = "fire_0";
            if (b.endsWith("campfire")) b = b + "_log_lit";
            if (b.equals("spawner")) b = "spawner";
            if (b.equals("copper_block")) b = "copper_block";
            if (b.startsWith("snow")) b = "snow";
            t.add(b + (up ? "_top" : "_side"));
            t.add(b);
            for (String s : new String[]{"_stairs", "_slab", "_wall", "_fence_gate", "_fence", "_pressure_plate", "_button", "_pane"}) if (b.endsWith(s)) {
                String q = b.substring(0, b.length() - s.length());
                t.add(q);
                t.add(q + "s");
                t.add(q + "_planks");
                t.add(q + "_block");
                t.add(q + "_top");
            }
            if (b.endsWith("_wood")) t.add(b.replace("_wood", "_log"));
            if (b.endsWith("_door")) t.add(b + "_bottom");
            if (b.endsWith("_block")) t.add(b.substring(0, b.length() - 6));
            t.add(b + "_front");
            t.add(b + "_0");
            t.add(b + "_stage7");
            t.add(b + "_side1");
            for (String s : t) {
                int[] i = image(dir, s);
                if (i != null) return b.endsWith("_leaves") || b.equals("grass_block") && up || b.equals("short_grass") ? green(i) : i;
            }
            int[] g = new int[256];
            Arrays.fill(g, 0xFF808080);
            if (!b.endsWith("air") && !b.contains("skull") && !b.contains("head")) System.out.println("no texture for " + base);
            return g;
        }

        static double[][] shape(String n) {
            String p = n.contains("[") ? n.substring(n.indexOf('[')) : "";
            String b = n.contains("[") ? n.substring(0, n.indexOf('[')) : n;
            if (b.endsWith("_slab")) return p.contains("bottom") ? new double[][]{{0, 0, 0, 1, .5, 1}} : p.contains("top") ? new double[][]{{0, .5, 0, 1, 1, 1}} : null;
            if (b.endsWith("_stairs")) {
                boolean t = p.contains("half=top");
                double[] h = p.contains("north") ? new double[]{0, 0, 0, 1, 1, .5} : p.contains("south") ? new double[]{0, 0, .5, 1, 1, 1} : p.contains("west") ? new double[]{0, 0, 0, .5, 1, 1} : new double[]{.5, 0, 0, 1, 1, 1};
                return new double[][]{{0, t ? .5 : 0, 0, 1, t ? 1 : .5, 1}, h};
            }
            if (b.endsWith("_wall")) return new double[][]{{.2, 0, .2, .8, 1, .8}};
            if (b.endsWith("fence") || b.endsWith("bars")) return new double[][]{{.38, 0, .38, .62, 1, .62}};
            if (b.endsWith("chain")) return p.contains("axis=x") ? new double[][]{{0, .42, .42, 1, .58, .58}} : p.contains("axis=z") ? new double[][]{{.42, .42, 0, .58, .58, 1}} : new double[][]{{.42, 0, .42, .58, 1, .58}};
            if (b.endsWith("lantern") && !b.startsWith("sea") && !b.startsWith("jack")) return new double[][]{{.3, p.contains("hanging=true") ? .1 : 0, .3, .7, p.contains("hanging=true") ? .65 : .55, .7}};
            if (b.endsWith("rod")) return new double[][]{{.42, 0, .42, .58, 1, .58}};
            if (b.endsWith("candle")) return new double[][]{{.35, 0, .35, .65, .4, .65}};
            if (b.endsWith("carpet") || b.endsWith("rail") || b.endsWith("plate")) return new double[][]{{0, 0, 0, 1, .07, 1}};
            if (b.endsWith("_door") || b.endsWith("ladder") || b.endsWith("_wall_banner") || b.endsWith("trapdoor") && p.contains("open=true") || b.endsWith("wall_sign")) {
                boolean f = b.endsWith("ladder") || b.endsWith("banner") || b.endsWith("trapdoor");
                boolean nn = p.contains("facing=north"), s = p.contains("facing=south"), w = p.contains("facing=west");
                return nn == f && (nn || s) ? new double[][]{{0, 0, .82, 1, 1, 1}} : nn || s ? new double[][]{{0, 0, 0, 1, 1, .18}} : w == f ? new double[][]{{.82, 0, 0, 1, 1, 1}} : new double[][]{{0, 0, 0, .18, 1, 1}};
            }
            if (b.endsWith("trapdoor")) return new double[][]{p.contains("half=top") ? new double[]{0, .8, 0, 1, 1, 1} : new double[]{0, 0, 0, 1, .2, 1}};
            if (b.endsWith("shelf") && !b.equals("bookshelf") && !b.equals("chiseled_bookshelf")) return p.contains("north") ? new double[][]{{0, 0, .7, 1, 1, 1}} : p.contains("south") ? new double[][]{{0, 0, 0, 1, 1, .3}} : p.contains("west") ? new double[][]{{.7, 0, 0, 1, 1, 1}} : new double[][]{{0, 0, 0, .3, 1, 1}};
            if (b.endsWith("chest")) return new double[][]{{.06, 0, .06, .94, .88, .94}};
            if (b.endsWith("_bed")) return new double[][]{{0, .2, 0, 1, .55, 1}};
            if (b.endsWith("campfire")) return new double[][]{{0, 0, 0, 1, .4, 1}};
            if (b.endsWith("skull") || b.endsWith("head") || b.endsWith("pot")) return new double[][]{{.25, 0, .25, .75, .5, .75}};
            if (b.endsWith("anvil")) return new double[][]{{.12, 0, .12, .88, .25, .88}, {.3, .25, .3, .7, .6, .7}, {.18, .6, 0, .82, 1, 1}};
            if (b.endsWith("vines") || b.endsWith("vines_plant") || b.endsWith("mushroom") || b.endsWith("fungus") || b.endsWith("roots") || b.endsWith("short_grass") || b.endsWith("fern") || b.endsWith("wheat") || b.endsWith("cluster") || b.endsWith("torch") || b.equals("fire") || b.equals("soul_fire"))
                return new double[][]{{0, 0, .48, 1, 1, .52}, {.48, 0, 0, .52, 1, 1}};
            return null;
        }

        static void load(Path dir) {
            int n = NAMES.size();
            side = new int[n][];
            top = new int[n][];
            boxes = new double[n][][];
            see = new boolean[n];
            Map<String, int[]> cs = new HashMap<>(), ct = new HashMap<>();
            for (int i = 1; i < n; i++) {
                String s = NAMES.get(i), b = s.contains("[") ? s.substring(0, s.indexOf('[')) : s;
                side[i] = cs.computeIfAbsent(b, k -> find(dir, k, false));
                top[i] = ct.computeIfAbsent(b, k -> find(dir, k, true));
                if (s.contains("axis=x") || s.contains("axis=z")) top[i] = side[i];
                boxes[i] = shape(s);
            }
        }
    }

    // ---- camera ----

    static void view(GPlan p, Path dir, String spec) throws Exception {
        String[] s = spec.split(":");
        double[] e = Arrays.stream(s[1].split(",")).mapToDouble(Double::parseDouble).toArray(), t = Arrays.stream(s[2].split(",")).mapToDouble(Double::parseDouble).toArray();
        double fov = s.length > 3 ? Double.parseDouble(s[3]) : 70;
        double cut = s.length > 4 ? Double.parseDouble(s[4]) : 1e9;
        int dr = p.gate, rr = p.gate + 1 & 3;
        double ex = p.cx + GPlan.DX[rr] * e[0] + GPlan.DX[dr] * e[2] + .5, ez = p.cz + GPlan.DZ[rr] * e[0] + GPlan.DZ[dr] * e[2] + .5, ey = p.F + e[1] + .5;
        double tx = p.cx + GPlan.DX[rr] * t[0] + GPlan.DX[dr] * t[2] + .5, tz = p.cz + GPlan.DZ[rr] * t[0] + GPlan.DZ[dr] * t[2] + .5, ty = p.F + t[1] + .5;
        double fx = tx - ex, fy = ty - ey, fz = tz - ez, l = Math.sqrt(fx * fx + fy * fy + fz * fz);
        fx /= l;
        fy /= l;
        fz /= l;
        double rx = -fz, rz = fx, q = Math.hypot(rx, rz);
        if (q < 1e-6) {
            rx = 1;
            rz = 0;
            q = 1;
        }
        rx /= q;
        rz /= q;
        double ux = -rz * fy, uy = rz * fx - rx * fz, uz = rx * fy;
        double[] F = {fx, fy, fz}, Rv = {rx, 0, rz}, U = {ux, uy, uz};
        int w = 1280, h = 720, ss = 2;
        double k = Math.tan(Math.toRadians(fov) / 2);
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        IntStream.range(0, h).parallel().forEach(j -> {
            double[] c = new double[3];
            for (int i = 0; i < w; i++) {
                double r = 0, g = 0, b = 0;
                for (int a = 0; a < ss * ss; a++) {
                    double sx = ((i + (a % ss + .5) / ss) / w * 2 - 1) * k, sy = (1 - (j + (a / ss + .5) / ss) / h * 2) * k * h / w;
                    trace(ex, ey, ez, F[0] + Rv[0] * sx + U[0] * sy, F[1] + U[1] * sy, F[2] + Rv[2] * sx + U[2] * sy, c, p.F + cut);
                    r += c[0];
                    g += c[1];
                    b += c[2];
                }
                int n = ss * ss;
                img.setRGB(i, j, new Color((int) Math.min(255, r / n), (int) Math.min(255, g / n), (int) Math.min(255, b / n)).getRGB());
            }
        });
        javax.imageio.ImageIO.write(img, "png", dir.resolve(s[0] + ".png").toFile());
    }

    static void trace(double ox, double oy, double oz, double dx, double dy, double dz, double[] out, double cut) {
        double l = Math.sqrt(dx * dx + dy * dy + dz * dz);
        dx /= l;
        dy /= l;
        dz /= l;
        int x = (int) Math.floor(ox), y = (int) Math.floor(oy), z = (int) Math.floor(oz);
        int sx = dx > 0 ? 1 : -1, sy = dy > 0 ? 1 : -1, sz = dz > 0 ? 1 : -1;
        double ax = Math.abs(1 / dx), ay = Math.abs(1 / dy), az = Math.abs(1 / dz);
        double tx = (dx > 0 ? x + 1 - ox : ox - x) * ax, ty = (dy > 0 ? y + 1 - oy : oy - y) * ay, tz = (dz > 0 ? z + 1 - oz : oz - z) * az;
        double t = 0, fr = 0, fg = 0, fb = 0, pass = 1;
        int face = 1;
        short last = 0;
        for (int step = 0; step < 1400; step++) {
            if (!in(x, y, z)) {
                if (y >= Y0 + H && dy >= 0 || y < Y0 && dy <= 0 || x < X0 && dx <= 0 || x >= X0 + W && dx >= 0 || z < Z0 && dz <= 0 || z >= Z0 + D && dz >= 0) break;
            } else {
                short v = y > cut ? 0 : ids[at(x, y, z)];
                if (v != 0) {
                    double[][] bx = Tex.boxes[v];
                    double hit = t;
                    int hf = face;
                    boolean ok = bx == null;
                    if (!ok) {
                        hit = 1e18;
                        for (double[] b : bx) {
                            double lo = -1e18, hi = 1e18;
                            int f0 = 1;
                            double[] o = {ox - x, oy - y, oz - z}, dd = {dx, dy, dz};
                            for (int a = 0; a < 3; a++) {
                                double t1 = (b[a] - o[a]) / dd[a], t2 = (b[a + 3] - o[a]) / dd[a];
                                if (t1 > t2) {
                                    double q = t1;
                                    t1 = t2;
                                    t2 = q;
                                }
                                if (t1 > lo) {
                                    lo = t1;
                                    f0 = a;
                                }
                                hi = Math.min(hi, t2);
                            }
                            if (lo <= hi && hi > 0 && lo < hit) {
                                hit = lo;
                                hf = f0;
                                ok = true;
                            }
                        }
                    }
                    if (ok && !(bx == null && v == last)) {
                        double hx = ox + dx * hit - x, hy = oy + dy * hit - y, hz = oz + dz * hit - z;
                        double a = hf == 0 ? hz : hx, b = hf == 1 ? hz : 1 - hy;
                        int px = Math.max(0, Math.min(15, (int) (a * 16))), py = Math.max(0, Math.min(15, (int) (b * 16)));
                        int c = (hf == 1 ? Tex.top[v] : Tex.side[v])[py * 16 + px];
                        String n = NAMES.get(v);
                        double alpha = (c >>> 24) / 255.0;
                        if (n.startsWith("water")) {
                            c = 0x3F76E4;
                            alpha = 0.6;
                        } else if (n.contains("glass")) alpha = Math.max(alpha, 0.45);
                        else if (alpha > 0.1) alpha = 1;
                        if (alpha > 0.05) {
                            int gl = glow(n);
                            int nx = hf == 0 ? x - sx : x, ny = hf == 1 ? y - sy : y, nz = hf == 2 ? z - sz : z;
                            double wl = 0, cl = 0;
                            for (int e = 0; e < 2; e++) {
                                int qx = e == 0 ? nx : x, qy = e == 0 ? ny : y, qz = e == 0 ? nz : z;
                                if (in(qx, qy, qz)) {
                                    int q = at(qx, qy, qz);
                                    wl = Math.max(wl, warm[q]);
                                    cl = Math.max(cl, cold[q]);
                                }
                            }
                            wl = Math.pow(0.86, 15 - wl) * (wl > 0 ? 1 : 0);
                            cl = Math.pow(0.86, 15 - cl) * (cl > 0 ? 1 : 0);
                            double sh = hf == 1 ? (dy < 0 ? 1 : 0.62) : hf == 0 ? 0.72 : 0.86, amb = AMB;
                            double lr = sh * (amb + 1.0 * wl + 0.55 * cl), lg = sh * (amb * 1.03 + 0.80 * wl + 0.85 * cl), lb = sh * (amb * 1.15 + 0.52 * wl + 1.0 * cl);
                            if (gl != 0 && Math.abs(gl) > 5) lr = lg = lb = 1.25;
                            double fog = 1 - Math.exp(-hit / 520);
                            double cr = (c >> 16 & 255) * lr * (1 - fog) + 26 * fog, cg = (c >> 8 & 255) * lg * (1 - fog) + 30 * fog, cb = (c & 255) * lb * (1 - fog) + 42 * fog;
                            fr += pass * alpha * cr;
                            fg += pass * alpha * cg;
                            fb += pass * alpha * cb;
                            pass *= 1 - alpha;
                            if (pass < 0.03) {
                                out[0] = fr;
                                out[1] = fg;
                                out[2] = fb;
                                return;
                            }
                        }
                    }
                }
                last = v;
            }
            if (tx < ty && tx < tz) {
                x += sx;
                t = tx;
                tx += ax;
                face = 0;
            } else if (ty < tz) {
                y += sy;
                t = ty;
                ty += ay;
                face = 1;
            } else {
                z += sz;
                t = tz;
                tz += az;
                face = 2;
            }
        }
        out[0] = fr + pass * 26;
        out[1] = fg + pass * 30;
        out[2] = fb + pass * 42;
    }
}
