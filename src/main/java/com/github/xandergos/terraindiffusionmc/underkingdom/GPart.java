package com.github.xandergos.terraindiffusionmc.underkingdom;

import java.util.function.Consumer;

/** One building of a Great Kingdom: the area it may write to and how to build it. */
final class GPart {
    final String name;
    final int x0, z0, x1, z1;
    /** Stands on the ground, so scenery keeps out of its area. */
    final boolean ground;
    final Consumer<GCanvas> build;

    /** The local direction in which the front looks. */
    int face;

    GPart(String name, int x0, int z0, int x1, int z1, boolean ground, Consumer<GCanvas> build) {
        this.name = name;
        this.x0 = Math.min(x0, x1);
        this.z0 = Math.min(z0, z1);
        this.x1 = Math.max(x0, x1);
        this.z1 = Math.max(z0, z1);
        this.ground = ground;
        this.build = build;
    }

    /** A part whose area is given in the plan's local coordinates; its canvas starts at the area's anchor (u, v) facing {@code rot} (local direction). */
    static GPart local(GPlan p, String name, int u, int v, int rot, int ru, int rv, boolean ground, Consumer<GCanvas> build) {
        return local(p, name, u, v, rot, -ru, -rv, ru, rv, ground, build);
    }

    static GPart local(GPlan p, String name, int u, int v, int rot, int u0, int v0, int u1, int v1, boolean ground, Consumer<GCanvas> build) {
        int w = p.gate + rot & 3, r = w + 1 & 3, ox = p.x(u, v), oz = p.z(u, v);
        int ax = ox + GPlan.DX[r] * u0 + GPlan.DX[w] * v0, az = oz + GPlan.DZ[r] * u0 + GPlan.DZ[w] * v0;
        int bx = ox + GPlan.DX[r] * u1 + GPlan.DX[w] * v1, bz = oz + GPlan.DZ[r] * u1 + GPlan.DZ[w] * v1;
        GPart part = new GPart(name, ax, az, bx, bz, ground, c -> build.accept(c.at(ox, p.F, oz, w)));
        part.face = rot & 3;
        return part;
    }

    boolean touches(int minX, int minZ, int maxX, int maxZ) {
        return x1 >= minX && x0 <= maxX && z1 >= minZ && z0 <= maxZ;
    }

    boolean near(int x, int z, double margin) {
        return x >= x0 - margin && x <= x1 + margin && z >= z0 - margin && z <= z1 + margin;
    }
}
