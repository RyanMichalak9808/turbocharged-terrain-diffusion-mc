package megascan;

import java.util.HashMap;
import java.util.Map;

/** Answers questions about the land around a cell. All distances are in blocks; a "box" reaches that far to every side. */
final class Shape {
    enum Kind {SEA, OPEN_SEA, WARM_SEA, FOREST, GREEN, SNOWY, BEACH}

    private static final int[][] DIRS = {{1, 0}, {1, 1}, {0, 1}, {-1, 1}, {-1, 0}, {-1, -1}, {0, -1}, {1, -1}};
    static final int DIRECTIONS = 8;

    final Terrain t;
    final int n;
    private final Map<Integer, short[]> highest = new HashMap<>(), lowest = new HashMap<>();
    private final Map<Kind, int[]> sums = new HashMap<>();
    /** Water this many cells big (about 500 x 500 blocks) is sea; ponds and marsh pools below sea level are not. */
    private static final int SEA_CELLS = 4000;
    private boolean[] openSea;
    private long[] heightSum;

    Shape(Terrain t) {
        this.t = t;
        this.n = t.n;
    }

    static boolean is(Kind k, int b, int h) {
        return switch (k) {
            case SEA, OPEN_SEA -> h < 0;
            case WARM_SEA -> b >= 41 && b <= 43;
            case FOREST -> b >= 8 && b <= 15 || b == 21 || b >= 23 && b <= 25 || b == 30 || b == 37; // no snowy woods
            case GREEN -> b == 1 || b == 2 || b >= 8 && b <= 15 || b == 29 || b == 30;
            case SNOWY -> b == 3 || b == 4 || b == 16 || b >= 31 && b <= 34 || b == 39 || b == 48 || b == 49 || b == 51;
            case BEACH -> b == 40 || b == 51;
        };
    }

    private boolean[] openSea() {
        if (openSea != null) return openSea;
        openSea = new boolean[n * n];
        boolean[] seen = new boolean[n * n];
        int[] queue = new int[n * n];
        for (int start = 0; start < n * n; start++) {
            if (seen[start] || t.h[start] >= 0) continue;
            int head = 0, tail = 0;
            queue[tail++] = start;
            seen[start] = true;
            while (head < tail) {
                int i = queue[head++], x = i % n;
                for (int j : new int[]{x > 0 ? i - 1 : i, x < n - 1 ? i + 1 : i, i >= n ? i - n : i, i < n * (n - 1) ? i + n : i}) {
                    if (seen[j] || t.h[j] >= 0) continue;
                    seen[j] = true;
                    queue[tail++] = j;
                }
            }
            if (tail >= SEA_CELLS) for (int k = 0; k < tail; k++) openSea[queue[k]] = true;
        }
        return openSea;
    }

    int height(int i) {
        return t.h[i];
    }

    private static int cells(int blocks) {
        return Math.round(blocks / (float) Terrain.CELL);
    }

    int max(int i, int box) {
        return highest.computeIfAbsent(cells(box), r -> slide(r, 1))[i];
    }

    int min(int i, int box) {
        return lowest.computeIfAbsent(cells(box), r -> slide(r, -1))[i];
    }

    /** Highest minus lowest ground in the box. */
    int range(int i, int box) {
        return max(i, box) - min(i, box);
    }

    /** The cell this many blocks away in a direction, stopping at the edge of the map. */
    int away(int i, int dir, int blocks) {
        int[] d = DIRS[dir & 7];
        float c = blocks / (float) Terrain.CELL * ((dir & 1) == 1 ? 0.7071f : 1f);
        int z = Math.max(0, Math.min(n - 1, i / n + Math.round(d[1] * c)));
        int x = Math.max(0, Math.min(n - 1, i % n + Math.round(d[0] * c)));
        return z * n + x;
    }

    /** Highest or lowest value (sign 1 or -1) in a box of radius r around every cell: rows first, then columns. */
    private short[] slide(int r, int sign) {
        short[] a = new short[n * n], b = new short[n * n];
        for (int k = 0; k < n; k++) line(t.h, a, k * n, 1, r, sign);
        for (int k = 0; k < n; k++) line(a, b, k, n, r, sign);
        return b;
    }

    private void line(short[] in, short[] out, int at, int step, int r, int sign) {
        int[] queue = new int[n];
        int head = 0, tail = 0;
        for (int k = 0; k < n + r; k++) {
            if (k < n) {
                int v = in[at + k * step] * sign;
                while (tail > head && in[at + queue[tail - 1] * step] * sign <= v) tail--;
                queue[tail++] = k;
            }
            int c = k - r;
            if (c < 0) continue;
            while (queue[head] < c - r) head++;
            out[at + c * step] = in[at + queue[head] * step];
        }
    }

    /** Share (0 to 1) of the box that is of this kind. */
    float share(Kind kind, int i, int box) {
        int[] s = sums.computeIfAbsent(kind, k -> {
            int[] sum = new int[(n + 1) * (n + 1)];
            for (int z = 0; z < n; z++)
                for (int x = 0, row = 0; x < n; x++) {
                    if (is(k, t.biome[z * n + x], t.h[z * n + x]) && (k != Kind.OPEN_SEA || openSea()[z * n + x])) row++;
                    sum[(z + 1) * (n + 1) + x + 1] = sum[z * (n + 1) + x + 1] + row;
                }
            return sum;
        });
        int r = cells(box), z0 = Math.max(0, i / n - r), z1 = Math.min(n, i / n + r + 1);
        int x0 = Math.max(0, i % n - r), x1 = Math.min(n, i % n + r + 1), w = n + 1;
        return (s[z1 * w + x1] - s[z0 * w + x1] - s[z1 * w + x0] + s[z0 * w + x0]) / (float) ((z1 - z0) * (x1 - x0));
    }

    /** Average height of the box. */
    float average(int i, int box) {
        int w = n + 1;
        if (heightSum == null) {
            heightSum = new long[w * w];
            for (int z = 0; z < n; z++) {
                long row = 0;
                for (int x = 0; x < n; x++) {
                    row += t.h[z * n + x];
                    heightSum[(z + 1) * w + x + 1] = heightSum[z * w + x + 1] + row;
                }
            }
        }
        int r = cells(box), z0 = Math.max(0, i / n - r), z1 = Math.min(n, i / n + r + 1);
        int x0 = Math.max(0, i % n - r), x1 = Math.min(n, i % n + r + 1);
        return (heightSum[z1 * w + x1] - heightSum[z0 * w + x1] - heightSum[z1 * w + x0] + heightSum[z0 * w + x0])
                / (float) ((z1 - z0) * (x1 - x0));
    }
}
