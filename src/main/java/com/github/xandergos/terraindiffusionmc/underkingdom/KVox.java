package com.github.xandergos.terraindiffusionmc.underkingdom;

import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

/** Writes a canvas as the .vox dump tools/overboost/render.py reads, with a slab of natural floor and the planned blocks. */
final class KVox {
    private KVox() {
    }

    static void write(KCanvas cv, Path file) throws IOException {
        KModel m = cv.m;
        int x0 = cv.minX - 2, z0 = cv.minZ - 2, y0 = m.f - 17;
        int x1 = cv.maxX + 2, z1 = cv.maxZ + 2, y1 = cv.maxY + 1;
        int w = x1 - x0 + 1, d = z1 - z0 + 1, h = y1 - y0 + 1;
        List<String> names = new ArrayList<>();
        HashMap<String, Integer> idx = new HashMap<>();
        names.add("air");
        idx.put("air", 0);
        short[] ids = new short[w * d * h];
        // natural floor
        int stone = names.size();
        names.add("deepslate");
        idx.put("deepslate", stone);
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                int fy = m.floorY(x, z);
                if (fy == Integer.MIN_VALUE) fy = m.f;
                for (int y = y0; y <= Math.min(fy, y1); y++) ids[((y - y0) * d + (z - z0)) * w + (x - x0)] = (short) stone;
            }
        }
        cv.map.forEach((key, val) -> {
            int x = KMap.ux(key), y = KMap.uy(key), z = KMap.uz(key);
            if (x < x0 || x > x1 || y < y0 || y > y1 || z < z0 || z > z1) return;
            String name = KBlocks.block(cv.palette.get(val & KCanvas.IDMASK));
            String base = name.contains("[") ? name.substring(0, name.indexOf('[')) : name;
            Integer id = idx.get(name);
            if (id == null) {
                id = names.size();
                names.add(name);
                idx.put(name, id);
            }
            ids[((y - y0) * d + (z - z0)) * w + (x - x0)] = (short) (int) id;
        });
        try (DataOutputStream out = new DataOutputStream(Files.newOutputStream(file))) {
            out.writeInt(0x54544456);
            out.writeInt(w);
            out.writeInt(h);
            out.writeInt(d);
            out.writeInt(x0);
            out.writeInt(y0);
            out.writeInt(z0);
            out.writeInt(names.size());
            for (String n : names) {
                String base = n.contains("[") ? n.substring(0, n.indexOf('[')) : n;
                out.writeShort(base.length());
                out.write(base.getBytes());
                out.writeInt(base.equals("air") ? -1 : 0x808080);
            }
            for (short s : ids) out.writeShort(s);
        }
        System.out.println("   wrote " + file + " " + w + "x" + h + "x" + d);
    }
}
