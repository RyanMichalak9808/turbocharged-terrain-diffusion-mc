package com.github.xandergos.terraindiffusionmc.continuity;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Which chunks a world has on disk, one bit each, by region of 32 by 32 chunks. Only file headers are read, never a
 * chunk, so taking stock of two million chunks is a matter of seconds.
 */
final class LandMap {
    private static final Logger LOG = LoggerFactory.getLogger("TTD-World-History");
    /** {@code r.0.0.mca}, and the same name with another ending for storage mods such as Intercooler. */
    private static final Pattern REGION_FILE = Pattern.compile("r\\.(-?\\d+)\\.(-?\\d+)\\.(mca|linear|[a-z0-9]+)");
    private static final long LINEAR_SIGNATURE = 0xc3ff13183cca9d9aL;
    private static final long[] FULL = new long[0];

    private LandMap() {
    }

    static String key(int regionX, int regionZ) {
        return regionX + "," + regionZ;
    }

    static boolean has(Map<String, long[]> land, int chunkX, int chunkZ) {
        long[] bits = land.get(key(chunkX >> 5, chunkZ >> 5));
        if (bits == null) return false;
        int i = (chunkZ & 31) << 5 | chunkX & 31;
        return bits.length == 0 || (bits[i >> 6] >>> (i & 63) & 1) != 0;
    }

    static void clear(Map<String, long[]> land, int chunkX, int chunkZ) {
        int i = (chunkZ & 31) << 5 | chunkX & 31;
        land.computeIfPresent(key(chunkX >> 5, chunkZ >> 5), (k, bits) -> {
            long[] next = new long[16];
            if (bits.length == 0) java.util.Arrays.fill(next, -1L);
            else System.arraycopy(bits, 0, next, 0, 16);
            next[i >> 6] &= ~(1L << (i & 63));
            return next;
        });
    }

    static Map<String, long[]> scan(Path regionFolder) {
        Map<String, long[]> land = new HashMap<>();
        if (!Files.isDirectory(regionFolder)) return land;
        try (DirectoryStream<Path> files = Files.newDirectoryStream(regionFolder)) {
            for (Path file : files) {
                Matcher name = REGION_FILE.matcher(file.getFileName().toString());
                if (!name.matches()) continue;
                long[] bits;
                try {
                    bits = switch (name.group(3)) {
                        case "mca" -> anvil(file);
                        case "linear" -> linear(file);
                        // Leftovers of a write that was cut off; the region itself has its own file.
                        case "tmp", "bak", "old", "backup" -> new long[16];
                        default -> FULL;
                    };
                } catch (IOException e) {
                    LOG.warn("Could not read the header of {}; taking the whole region for generated: {}", file, e.toString());
                    bits = FULL;
                }
                merge(land, key(Integer.parseInt(name.group(1)), Integer.parseInt(name.group(2))), bits);
            }
        } catch (IOException e) {
            LOG.warn("Could not list {}; new land may not line up with the old", regionFolder, e);
        }
        return land;
    }

    private static void merge(Map<String, long[]> land, String key, long[] bits) {
        long any = bits.length == 0 ? 1 : 0, all = -1L;
        for (long b : bits) {
            any |= b;
            all &= b;
        }
        if (any == 0) return;
        long[] add = all == -1L ? FULL : bits;
        land.merge(key, add, (a, b) -> {
            if (a.length == 0 || b.length == 0) return FULL;
            long[] sum = a.clone();
            for (int i = 0; i < 16; i++) sum[i] |= b[i];
            return sum;
        });
    }

    /** Minecraft's own format: four bytes per chunk at the start of the file, zero for a chunk that is not there. */
    private static long[] anvil(Path file) throws IOException {
        long[] bits = new long[16];
        try (RandomAccessFile in = new RandomAccessFile(file.toFile(), "r")) {
            if (in.length() < 4096) return bits;
            byte[] head = new byte[4096];
            in.readFully(head);
            for (int i = 0; i < 1024; i++) {
                if ((head[4 * i] | head[4 * i + 1] | head[4 * i + 2] | head[4 * i + 3]) != 0) bits[i >> 6] |= 1L << (i & 63);
            }
        }
        return bits;
    }

    /** Intercooler's chunk table; the older LinearReader layout has it inside the packed part, so that region counts as full. */
    private static long[] linear(Path file) throws IOException {
        try (RandomAccessFile in = new RandomAccessFile(file.toFile(), "r")) {
            long size = in.length();
            if (size < 40) return new long[16];
            byte[] head = new byte[(int) Math.min(size, 32 + 7 + 4)];
            in.readFully(head);
            java.nio.ByteBuffer h = java.nio.ByteBuffer.wrap(head);
            if (h.getLong(0) != LINEAR_SIGNATURE || h.get(8) != 'I') return FULL;
            long pos = 32 + 7;
            if (h.get(32 + 6) != 0) {
                int dictionary = h.getInt(39);
                if (dictionary <= 0 || pos + 4 + dictionary > size) return FULL;
                pos += 4L + dictionary;
            }
            byte[] table = new byte[(int) Math.min(1024 * 13L, size - pos)];
            in.seek(pos);
            in.readFully(table);
            long[] bits = new long[16];
            int at = 0;
            for (int i = 0; i < 1024; i++) {
                if (at >= table.length) return FULL;
                int where = table[at++] & 0xFF;
                if (where == 0) continue;
                if (where > 2) return FULL;
                bits[i >> 6] |= 1L << (i & 63);
                at += where == 2 ? 12 : 8;
            }
            return bits;
        }
    }

    static int count(Map<String, long[]> land) {
        int n = 0;
        for (long[] bits : land.values()) {
            if (bits.length == 0) n += 1024;
            else for (long b : bits) n += Long.bitCount(b);
        }
        return n;
    }
}
