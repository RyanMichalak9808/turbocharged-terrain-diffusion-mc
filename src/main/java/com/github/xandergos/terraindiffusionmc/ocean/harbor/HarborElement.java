package com.github.xandergos.terraindiffusionmc.ocean.harbor;

import net.minecraft.world.level.levelgen.structure.BoundingBox;

import java.util.ArrayList;
import java.util.List;

/**
 * One part of a harbor plan: a type and its integer parameters. Plans are saved with the
 * structure as a flat int array, so a chunk generated in a later session builds exactly the same
 * harbor.
 */
public record HarborElement(int type, int[] v) {
    public static final int WALL = 1, TOWER = 2, QUAY = 3, PIER = 4, SHIP = 5, HOUSE = 6, STREET = 7, PLAZA = 8,
            CRANE = 9, SLIPWAY = 10, GATE = 11, CHAIN_GATE = 12, DRYDOCK = 13, CANNON = 14, BASIN = 15;

    public static final int TOWER_ROUND = 0, TOWER_LIGHTHOUSE = 1, TOWER_KEEP = 2, TOWER_BASTION = 3, TOWER_BEACON = 4;
    public static final int HOUSE_TOWNHOUSE = 0, HOUSE_WAREHOUSE = 1, HOUSE_TAVERN = 2, HOUSE_BARRACKS = 3, HOUSE_FORGE = 4;
    public static final int PLAZA_MARKET = 0;

    /** Render order: ground works first, then buildings, then walls, then things on the water. */
    public int order() {
        return switch (type) {
            case BASIN -> -1;
            case QUAY, DRYDOCK, PLAZA, SLIPWAY -> 0;
            case STREET -> 1;
            case HOUSE -> 2;
            case WALL -> 3;
            case TOWER, GATE -> 4;
            case CHAIN_GATE, CANNON -> 5;
            default -> 6;
        };
    }

    public static HarborElement wall(int x1, int z1, int x2, int z2, int crest, int width) {
        return new HarborElement(WALL, new int[]{x1, z1, x2, z2, crest, width});
    }

    public static HarborElement tower(int x, int z, int radius, int top, int kind) {
        return new HarborElement(TOWER, new int[]{x, z, radius, top, kind});
    }

    public static HarborElement quay(int x1, int z1, int x2, int z2, int y, int width) {
        return new HarborElement(QUAY, new int[]{x1, z1, x2, z2, y, width});
    }

    public static HarborElement pier(int x1, int z1, int x2, int z2) {
        return new HarborElement(PIER, new int[]{x1, z1, x2, z2});
    }

    /** dir in hundredths (a unit vector times 100). */
    public static HarborElement ship(int x, int z, int dirX, int dirZ, int length) {
        return new HarborElement(SHIP, new int[]{x, z, dirX, dirZ, length});
    }

    public static HarborElement house(int x, int z, int w, int d, int floorY, int facing, int kind, int seed) {
        return new HarborElement(HOUSE, new int[]{x, z, w, d, floorY, facing, kind, seed});
    }

    public static HarborElement street(int x1, int z1, int x2, int z2) {
        return new HarborElement(STREET, new int[]{x1, z1, x2, z2});
    }

    public static HarborElement plaza(int x, int z, int r, int y, int kind) {
        return new HarborElement(PLAZA, new int[]{x, z, r, y, kind});
    }

    public static HarborElement crane(int x, int z, int dirX, int dirZ) {
        return new HarborElement(CRANE, new int[]{x, z, dirX, dirZ});
    }

    public static HarborElement slipway(int x1, int z1, int x2, int z2) {
        return new HarborElement(SLIPWAY, new int[]{x1, z1, x2, z2});
    }

    public static HarborElement gate(int x, int z, int dirX, int dirZ, int groundY) {
        return new HarborElement(GATE, new int[]{x, z, dirX, dirZ, groundY});
    }

    public static HarborElement chainGate(int x1, int z1, int x2, int z2, int archY) {
        return new HarborElement(CHAIN_GATE, new int[]{x1, z1, x2, z2, archY});
    }

    public static HarborElement drydock(int x1, int z1, int x2, int z2, int width) {
        return new HarborElement(DRYDOCK, new int[]{x1, z1, x2, z2, width});
    }

    /** Dredged harbor basin: water down to floorY within radius of (x, z), only where the bed is underwater. */
    public static HarborElement basin(int x, int z, int radius, int floorY) {
        return new HarborElement(BASIN, new int[]{x, z, radius, floorY});
    }

    public static HarborElement cannon(int x, int z, int y, int facing) {
        return new HarborElement(CANNON, new int[]{x, z, y, facing});
    }

    /** Horizontal reach of the element around its points, for bounding boxes. */
    int pad() {
        return switch (type) {
            case WALL -> v[5] / 2 + 4;
            case TOWER -> v[2] + 4;
            case QUAY -> v[5] / 2 + 3;
            case HOUSE -> Math.max(v[2], v[3]) / 2 + 3;
            case PLAZA -> v[2] + 2;
            case BASIN -> v[2] + 1;
            case SHIP -> v[4] / 2 + 3;
            case DRYDOCK -> v[4] / 2 + 4;
            case GATE -> 6;
            case CRANE -> 6;
            default -> 4;
        };
    }

    /** Box in x/z (y left open), inclusive. */
    public int[] box() {
        int p = pad();
        int x1, z1, x2, z2;
        switch (type) {
            case WALL, QUAY, PIER, STREET, SLIPWAY, CHAIN_GATE, DRYDOCK -> {
                x1 = Math.min(v[0], v[2]);
                x2 = Math.max(v[0], v[2]);
                z1 = Math.min(v[1], v[3]);
                z2 = Math.max(v[1], v[3]);
            }
            default -> {
                x1 = x2 = v[0];
                z1 = z2 = v[1];
            }
        }
        return new int[]{x1 - p, z1 - p, x2 + p, z2 + p};
    }

    public static int[] encode(List<HarborElement> els) {
        int n = 1;
        for (HarborElement e : els) n += 2 + e.v.length;
        int[] out = new int[n];
        out[0] = els.size();
        int i = 1;
        for (HarborElement e : els) {
            out[i++] = e.type;
            out[i++] = e.v.length;
            System.arraycopy(e.v, 0, out, i, e.v.length);
            i += e.v.length;
        }
        return out;
    }

    public static List<HarborElement> decode(int[] a) {
        List<HarborElement> out = new ArrayList<>();
        if (a == null || a.length == 0) return out;
        int i = 1;
        for (int k = 0; k < a[0] && i + 1 < a.length; k++) {
            int type = a[i++], len = a[i++];
            int[] v = new int[len];
            System.arraycopy(a, i, v, 0, len);
            i += len;
            out.add(new HarborElement(type, v));
        }
        return out;
    }

    public static BoundingBox bounds(List<HarborElement> els, int minY, int maxY) {
        int x1 = Integer.MAX_VALUE, z1 = Integer.MAX_VALUE, x2 = Integer.MIN_VALUE, z2 = Integer.MIN_VALUE;
        for (HarborElement e : els) {
            int[] b = e.box();
            x1 = Math.min(x1, b[0]);
            z1 = Math.min(z1, b[1]);
            x2 = Math.max(x2, b[2]);
            z2 = Math.max(z2, b[3]);
        }
        return new BoundingBox(x1, minY, z1, x2, maxY, z2);
    }
}
