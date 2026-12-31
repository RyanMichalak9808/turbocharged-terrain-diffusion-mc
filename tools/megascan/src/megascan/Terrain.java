package megascan;

import com.github.xandergos.terraindiffusionmc.biomev2.BiomeClassifierV2;
import com.github.xandergos.terraindiffusionmc.ocean.OceanGeography;
import com.github.xandergos.terraindiffusionmc.pipeline.LocalTerrainProvider;
import com.github.xandergos.terraindiffusionmc.world.BiomeCompression;
import com.github.xandergos.terraindiffusionmc.world.HeightConverter;
import com.github.xandergos.terraindiffusionmc.world.WorldScaleManager;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/** The mod's own terrain (AI models, sea floor, canyons, biomes) for one square, on a grid of 8-block cells. */
final class Terrain {
    static final int CELL = 8;
    static final int TILE = 512;

    final int x0, z0, n;
    /** Height of the ground above sea level in blocks; negative is the sea floor. Row-major, z first. */
    final short[] h;
    final byte[] biome;

    private Terrain(int x0, int z0, int n) {
        this.x0 = x0;
        this.z0 = z0;
        this.n = n;
        h = new short[n * n];
        biome = new byte[n * n];
    }

    /** Same switches as a new world made with the default settings. */
    static void setup(int scale) throws Exception {
        for (String f : new String[]{"currentScale", "horizontalScale"}) {
            var field = WorldScaleManager.class.getDeclaredField(f);
            field.setAccessible(true);
            field.setInt(null, scale);
        }
        BiomeClassifierV2.setEnabled(true);
        OceanGeography.set(OceanGeography.CURRENT);
        BiomeCompression.set(false, 1f);
    }

    /** The square's file in the scan folder: the maps are kept, so changed rules can be checked without the AI models. */
    static Path file(int scale, long seed, int x0, int z0) {
        return Path.of(System.getProperty("megascan.dir", "."), "maps", "scale" + scale + "_" + seed + "_" + x0 + "_" + z0 + ".map");
    }

    void save(Path file) throws IOException {
        Files.createDirectories(file.getParent());
        Path part = file.resolveSibling(file.getFileName() + ".part");
        try (var out = new DataOutputStream(new BufferedOutputStream(new GZIPOutputStream(Files.newOutputStream(part))))) {
            out.writeInt(n);
            for (short v : h) out.writeShort(v);
            out.write(biome);
        }
        Files.move(part, file, StandardCopyOption.REPLACE_EXISTING);
    }

    static Terrain read(Path file, int x0, int z0) throws IOException {
        try (var in = new DataInputStream(new BufferedInputStream(new GZIPInputStream(Files.newInputStream(file))))) {
            Terrain t = new Terrain(x0, z0, in.readInt());
            for (int i = 0; i < t.h.length; i++) t.h[i] = in.readShort();
            in.readFully(t.biome);
            return t;
        }
    }

    interface Progress {
        void tile(int done, int all);
    }

    static Terrain load(long seed, int x0, int z0, int size, Progress progress) {
        LocalTerrainProvider.init(seed);
        Terrain t = new Terrain(x0, z0, size / CELL);
        int tiles = size / TILE, per = TILE / CELL;
        for (int k = 0; k < tiles * tiles; k++) {
            int tz = k / tiles, tx = tz % 2 == 0 ? k % tiles : tiles - 1 - k % tiles;
            int bz = z0 + tz * TILE, bx = x0 + tx * TILE;
            var d = LocalTerrainProvider.getInstance().fetchHeightmap(bz, bx, bz + TILE, bx + TILE);
            for (int r = 0; r < per; r++) {
                for (int c = 0; c < per; c++) {
                    int i = (tz * per + r) * t.n + tx * per + c;
                    t.h[i] = (short) (HeightConverter.convertToMinecraftHeight(d.heightmap[r * CELL + 4][c * CELL + 4]) - 63);
                    t.biome[i] = (byte) d.biomeIds[r * CELL + 4][c * CELL + 4];
                }
            }
            progress.tile(k + 1, tiles * tiles);
        }
        LocalTerrainProvider.clearCache();
        return t;
    }
}
