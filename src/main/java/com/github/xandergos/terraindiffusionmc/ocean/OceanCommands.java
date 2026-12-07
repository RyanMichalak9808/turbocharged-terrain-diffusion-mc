package com.github.xandergos.terraindiffusionmc.ocean;

import com.github.xandergos.terraindiffusionmc.config.TerrainDiffusionConfig;
import com.github.xandergos.terraindiffusionmc.pipeline.LocalTerrainProvider;
import com.github.xandergos.terraindiffusionmc.world.HeightConverter;
import com.github.xandergos.terraindiffusionmc.world.WorldScaleManager;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.Locale;

/**
 * {@code /td-ocean} (operators): ocean geography switch for the running world and debug renders.
 *
 * <ul>
 *   <li>{@code geography [on|off]}: show or switch this world's ocean geography (new chunks only).</li>
 *   <li>{@code map x z size [step]}: depth-shaded and feature maps of the terrain tiles (runs the
 *   terrain model where nothing is cached), written to {@code ttd-ocean/}.</li>
 *   <li>{@code find feature x z radius}: nearest column with that tag, scanning terrain tiles.</li>
 *   <li>{@code render x z size name}: top-down and section renders of generated blocks.</li>
 * </ul>
 */
public final class OceanCommands {
    private OceanCommands() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("td-ocean").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                .then(Commands.literal("geography")
                        .executes(c -> geography(c, null))
                        .then(Commands.literal("on").executes(c -> geography(c, true)))
                        .then(Commands.literal("off").executes(c -> geography(c, false))))
                .then(Commands.literal("map")
                        .then(Commands.argument("x", IntegerArgumentType.integer())
                                .then(Commands.argument("z", IntegerArgumentType.integer())
                                        .then(Commands.argument("size", IntegerArgumentType.integer(64, 16384))
                                                .executes(c -> map(c, 0))
                                                .then(Commands.argument("step", IntegerArgumentType.integer(1, 64))
                                                        .executes(c -> map(c, IntegerArgumentType.getInteger(c, "step"))))))))
                .then(Commands.literal("find")
                        .then(Commands.argument("feature", StringArgumentType.word())
                                .then(Commands.argument("x", IntegerArgumentType.integer())
                                        .then(Commands.argument("z", IntegerArgumentType.integer())
                                                .then(Commands.argument("radius", IntegerArgumentType.integer(64, 16384))
                                                        .executes(OceanCommands::find))))))
                .then(Commands.literal("render")
                        .then(Commands.argument("x", IntegerArgumentType.integer())
                                .then(Commands.argument("z", IntegerArgumentType.integer())
                                        .then(Commands.argument("size", IntegerArgumentType.integer(16, 1024))
                                                .then(Commands.argument("name", StringArgumentType.word())
                                                        .executes(OceanCommands::render))))))
                .then(Commands.literal("harbors")
                        .then(Commands.argument("x", IntegerArgumentType.integer())
                                .then(Commands.argument("z", IntegerArgumentType.integer())
                                        .then(Commands.argument("radius", IntegerArgumentType.integer(64, 16384))
                                                .executes(OceanCommands::harbors))))))
        ;
    }

    private static int geography(CommandContext<CommandSourceStack> c, Boolean on) {
        ServerLevel level = c.getSource().getServer().overworld();
        if (on != null) WorldScaleManager.setOceanGeography(level, on ? OceanGeography.CURRENT : 0);
        int v = OceanGeography.version();
        c.getSource().sendSuccess(() -> Component.literal("Ocean geography: " + (v >= 1 ? "on (v" + v + ")" : "off")
                + (on != null ? ". Applies to chunks generated from now on; existing chunks keep their sea floor." : "")), true);
        return v;
    }

    static File outDir(CommandContext<CommandSourceStack> c) {
        File dir = new File(c.getSource().getServer().getServerDirectory().toAbsolutePath().toFile(), "ttd-ocean");
        dir.mkdirs();
        return dir;
    }

    /** Surface Y and tag of one column from the terrain tiles. */
    record Column(int y, int tag) {
    }

    static final class TileReader {
        private int sx = Integer.MIN_VALUE, sz = Integer.MIN_VALUE;
        private LocalTerrainProvider.HeightmapData data;

        Column at(int x, int z) {
            int size = TerrainDiffusionConfig.tileSize();
            int shift = Integer.numberOfTrailingZeros(size);
            int tx = (x >> shift) << shift, tz = (z >> shift) << shift;
            if (tx != sx || tz != sz || data == null) {
                sx = tx;
                sz = tz;
                data = LocalTerrainProvider.getInstance().fetchHeightmap(tz, tx, tz + size, tx + size);
            }
            int lx = x - sx, lz = z - sz;
            return new Column(HeightConverter.convertToMinecraftHeight(data.heightmap[lz][lx]), data.oceanTag(lz, lx));
        }
    }

    static int featureColor(int tag) {
        return switch (OceanTags.feature(tag)) {
            case OceanTags.SHELF -> 0x3FC6D8;
            case OceanTags.DROPOFF -> 0x1E5AA8;
            case OceanTags.DEEP -> 0x12306A;
            case OceanTags.ABYSS -> 0x0B1638;
            case OceanTags.TRENCH -> 0xC0302A;
            case OceanTags.RIDGE -> 0xE08A2A;
            case OceanTags.SEAMOUNT -> 0x9A4FD0;
            case OceanTags.ATOLL_RIM -> 0xF5E6A0;
            case OceanTags.ATOLL_LAGOON -> 0x6FF0E0;
            case OceanTags.STACK -> 0xFFFFFF;
            case OceanTags.BARRIER -> 0xE8D27A;
            case OceanTags.MARSH -> 0x6B5A3A;
            case OceanTags.GYRE -> 0x2E8B3A;
            case OceanTags.COAST -> 0xB0B08A;
            default -> 0x4E7A3A;
        };
    }

    /** Depth/elevation shading: water by depth, land by height, with hillshade. */
    static int shade(int y, int yWest, int yNorth) {
        float light = 1f + 0.06f * ((y - yWest) + (y - yNorth));
        light = Math.max(0.55f, Math.min(1.35f, light));
        int rgb;
        if (y < 63) {
            float t = Math.min(1f, (63 - y) / 80f);
            float t2 = (float) Math.sqrt(t);
            int r = (int) (110 * (1 - t2) + 6 * t2), g = (int) (215 * (1 - t2) + 18 * t2), b = (int) (225 * (1 - t2) + 60 * t2);
            rgb = r << 16 | g << 8 | b;
        } else {
            float t = Math.min(1f, (y - 63) / 160f);
            int r = (int) (215 * (1 - t) + 120 * t), g = (int) (205 * (1 - t) + 110 * t), b = (int) (140 * (1 - t) + 90 * t);
            if (y < 66) rgb = 0xE6D8A0;
            else rgb = r << 16 | g << 8 | b;
        }
        int r = Math.min(255, (int) (((rgb >> 16) & 255) * light));
        int g = Math.min(255, (int) (((rgb >> 8) & 255) * light));
        int b = Math.min(255, (int) ((rgb & 255) * light));
        return r << 16 | g << 8 | b;
    }

    private static int map(CommandContext<CommandSourceStack> c, int stepArg) {
        int cx = IntegerArgumentType.getInteger(c, "x"), cz = IntegerArgumentType.getInteger(c, "z");
        int size = IntegerArgumentType.getInteger(c, "size");
        int step = stepArg > 0 ? stepArg : Math.max(1, size / 1024);
        File dir = outDir(c);
        CommandSourceStack src = c.getSource();
        src.sendSuccess(() -> Component.literal("Rendering ocean map " + size + " blocks around " + cx + "," + cz
                + " (step " + step + ") in the background..."), false);
        Thread t = new Thread(() -> {
            try {
                int n = size / step;
                BufferedImage depth = new BufferedImage(n, n, BufferedImage.TYPE_INT_RGB);
                BufferedImage feat = new BufferedImage(n, n, BufferedImage.TYPE_INT_RGB);
                int[] ys = new int[n * n];
                int[] tags = new int[n * n];
                TileReader reader = new TileReader();
                int x0 = cx - size / 2, z0 = cz - size / 2;
                // Walk tile by tile so each terrain tile is fetched once.
                int tile = TerrainDiffusionConfig.tileSize();
                for (int tz = Math.floorDiv(z0, tile) * tile; tz < z0 + size; tz += tile) {
                    for (int tx = Math.floorDiv(x0, tile) * tile; tx < x0 + size; tx += tile) {
                        for (int j = 0; j < n; j++) {
                            int z = z0 + j * step;
                            if (z < tz || z >= tz + tile) continue;
                            for (int i = 0; i < n; i++) {
                                int x = x0 + i * step;
                                if (x < tx || x >= tx + tile) continue;
                                Column col = reader.at(x, z);
                                ys[j * n + i] = col.y();
                                tags[j * n + i] = col.tag();
                            }
                        }
                    }
                }
                int[] counts = new int[16];
                for (int j = 0; j < n; j++) {
                    for (int i = 0; i < n; i++) {
                        int y = ys[j * n + i];
                        int yw = ys[j * n + Math.max(0, i - 1)], yn = ys[Math.max(0, j - 1) * n + i];
                        int s = shade(y, yw, yn);
                        depth.setRGB(i, j, s);
                        int tg = tags[j * n + i];
                        counts[OceanTags.feature(tg)]++;
                        int fc = OceanTags.feature(tg) == 0 && y >= 63 ? s : featureColor(tg);
                        if (OceanTags.has(tg, OceanTags.VOLCANIC) && (OceanTags.feature(tg) == OceanTags.COAST)) fc = 0x2A2A2A;
                        feat.setRGB(i, j, fc);
                    }
                }
                String base = String.format(Locale.ROOT, "map_%d_%d_%d", cx, cz, size);
                ImageIO.write(depth, "png", new File(dir, base + "_depth.png"));
                ImageIO.write(feat, "png", new File(dir, base + "_features.png"));
                StringBuilder sb = new StringBuilder();
                for (int k = 1; k < 15; k++) if (counts[k] > 0) sb.append(OceanTags.NAMES[k]).append('=').append(counts[k]).append(' ');
                String summary = sb.toString();
                src.getServer().execute(() -> src.sendSuccess(() -> Component.literal("Wrote " + base + " to " + dir + ": " + summary), false));
            } catch (Throwable e) {
                src.getServer().execute(() -> src.sendFailure(Component.literal("Ocean map failed: " + e)));
            }
        }, "ttd-ocean-map");
        t.setDaemon(true);
        t.start();
        return 1;
    }

    /** Runs the harbor site test (with the real terrain) on every harbor grid site in the radius. */
    private static int harbors(CommandContext<CommandSourceStack> c) {
        int cx = IntegerArgumentType.getInteger(c, "x"), cz = IntegerArgumentType.getInteger(c, "z");
        int radius = IntegerArgumentType.getInteger(c, "radius");
        CommandSourceStack src = c.getSource();
        long seed = src.getLevel().getSeed();
        java.util.List<net.minecraft.world.level.ChunkPos> sites =
                com.github.xandergos.terraindiffusionmc.ocean.harbor.HarborSites.sitesNear(cx, cz, radius);
        src.sendSuccess(() -> Component.literal("Testing " + sites.size() + " harbor grid sites in the background..."), false);
        Thread t = new Thread(() -> {
            long t0 = System.nanoTime();
            int found = 0;
            StringBuilder sb = new StringBuilder();
            for (net.minecraft.world.level.ChunkPos p : sites) {
                var e = com.github.xandergos.terraindiffusionmc.ocean.harbor.HarborSites.get(seed, p.x(), p.z());
                if (e.site() == null) {
                    String why = com.github.xandergos.terraindiffusionmc.ocean.harbor.HarborPlanner.explain(
                            com.github.xandergos.terraindiffusionmc.ocean.harbor.HarborPlanner.terrain(), p.getMiddleBlockX(), p.getMiddleBlockZ());
                    org.slf4j.LoggerFactory.getLogger("TTD-Harbors").info("[harbors] none at chunk {},{}: {}", p.x(), p.z(), why);
                    continue;
                }
                found++;
                var s0 = e.site();
                int[] hist = new int[16];
                for (var el : e.plan()) hist[el.type() & 15]++;
                String line = String.format(Locale.ROOT, "%s at %d %d (chunk %d,%d), depth %d, %d parts%s, by type %s, shore %s",
                        s0.kind().id, s0.cx(), s0.cz(), p.x(), p.z(), s0.depth(), e.plan().size(), s0.strait() ? ", strait" : "",
                        java.util.Arrays.toString(hist), java.util.Arrays.toString(s0.shore()));
                sb.append('\n').append(line);
                org.slf4j.LoggerFactory.getLogger("TTD-Harbors").info("[harbors] {}", line);
            }
            String msg = String.format(Locale.ROOT, "%d harbors at %d grid sites (%.1f s)%s",
                    found, sites.size(), (System.nanoTime() - t0) / 1e9, sb);
            org.slf4j.LoggerFactory.getLogger("TTD-Harbors").info("[harbors] {}", msg);
            src.getServer().execute(() -> src.sendSuccess(() -> Component.literal(msg), false));
        }, "ttd-ocean-harbors");
        t.setDaemon(true);
        t.start();
        return 1;
    }

    private static int find(CommandContext<CommandSourceStack> c) {
        String name = StringArgumentType.getString(c, "feature");
        int want = OceanTags.byName(name);
        if (want <= 0) {
            c.getSource().sendFailure(Component.literal("Unknown feature " + name + ". Try: " + String.join(", ", OceanTags.NAMES)));
            return 0;
        }
        int cx = IntegerArgumentType.getInteger(c, "x"), cz = IntegerArgumentType.getInteger(c, "z");
        int radius = IntegerArgumentType.getInteger(c, "radius");
        CommandSourceStack src = c.getSource();
        Thread t = new Thread(() -> {
            TileReader reader = new TileReader();
            int step = 8;
            int best = Integer.MAX_VALUE, bx = 0, bz = 0, by = 0, count = 0;
            int tile = TerrainDiffusionConfig.tileSize();
            for (int tz = Math.floorDiv(cz - radius, tile) * tile; tz < cz + radius; tz += tile) {
                for (int tx = Math.floorDiv(cx - radius, tile) * tile; tx < cx + radius; tx += tile) {
                    for (int z = tz; z < tz + tile; z += step) {
                        for (int x = tx; x < tx + tile; x += step) {
                            int dx = x - cx, dz = z - cz;
                            int d2 = dx * dx + dz * dz;
                            if (d2 > radius * radius) continue;
                            Column col = reader.at(x, z);
                            if (OceanTags.feature(col.tag()) != want) continue;
                            count++;
                            if (d2 < best) {
                                best = d2;
                                bx = x;
                                bz = z;
                                by = col.y();
                            }
                        }
                    }
                }
            }
            String msg = best == Integer.MAX_VALUE ? "No " + name + " within " + radius + " blocks."
                    : String.format(Locale.ROOT, "Nearest %s: %d %d %d (%.0f blocks, %d samples)", name, bx, by, bz, Math.sqrt(best), count);
            src.getServer().execute(() -> src.sendSuccess(() -> Component.literal(msg), false));
        }, "ttd-ocean-find");
        t.setDaemon(true);
        t.start();
        return 1;
    }

    /** Top-down render of generated blocks (map colors) plus a west-east section through the middle. */
    private static int render(CommandContext<CommandSourceStack> c) {
        int cx = IntegerArgumentType.getInteger(c, "x"), cz = IntegerArgumentType.getInteger(c, "z");
        int size = IntegerArgumentType.getInteger(c, "size");
        String name = StringArgumentType.getString(c, "name");
        ServerLevel level = c.getSource().getLevel();
        int x0 = cx - size / 2, z0 = cz - size / 2;
        for (int z = z0 >> 4; z <= (z0 + size - 1) >> 4; z++) {
            for (int x = x0 >> 4; x <= (x0 + size - 1) >> 4; x++) {
                if (!level.hasChunk(x, z)) {
                    c.getSource().sendFailure(Component.literal("Chunk " + x + "," + z + " is not loaded; forceload the area first."));
                    return 0;
                }
            }
        }
        int scale = Math.max(1, 1024 / size);
        BufferedImage top = new BufferedImage(size * scale, size * scale, BufferedImage.TYPE_INT_RGB);
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        int[] hs = new int[size * size];
        for (int j = 0; j < size; j++) {
            for (int i = 0; i < size; i++) {
                int x = x0 + i, z = z0 + j;
                int y = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1;
                hs[j * size + i] = y;
                BlockState s = level.getBlockState(p.set(x, y, z));
                int col = s.getMapColor(level, p).col;
                int depth = 0;
                if (!s.getFluidState().isEmpty()) {
                    int yy = y;
                    while (yy > level.getMinY() && !level.getBlockState(p.set(x, yy, z)).getFluidState().isEmpty()) yy--;
                    depth = y - yy;
                    BlockState floor = level.getBlockState(p.set(x, yy, z));
                    int fc = floor.getMapColor(level, p).col;
                    float t = Math.min(0.85f, 0.25f + depth / 40f);
                    col = mix(fc, 0x2050C0, t);
                }
                int yw = i > 0 ? hs[j * size + i - 1] : y, yn = j > 0 ? hs[(j - 1) * size + i] : y;
                float light = depth > 0 ? 1f : Math.max(0.6f, Math.min(1.3f, 1f + 0.08f * ((y - yw) + (y - yn))));
                col = scaleRgb(col, light);
                for (int a = 0; a < scale; a++) for (int b = 0; b < scale; b++) top.setRGB(i * scale + a, j * scale + b, col);
            }
        }
        int minY = Math.max(level.getMinY(), -64), maxY = 63 + 64;
        int hgt = maxY - minY;
        BufferedImage sec = new BufferedImage(size * 2, hgt * 2, BufferedImage.TYPE_INT_RGB);
        for (int i = 0; i < size; i++) {
            int x = x0 + i;
            for (int y = minY; y < maxY; y++) {
                BlockState s = level.getBlockState(p.set(x, y, cz));
                int col = s.isAir() ? 0xBFD8F0 : (!s.getFluidState().isEmpty() && s.getMapColor(level, p).col == 0 ? 0x2050C0 : s.getMapColor(level, p).col);
                if (!s.getFluidState().isEmpty()) col = mix(col, 0x2050C0, 0.6f);
                for (int a = 0; a < 2; a++) for (int b = 0; b < 2; b++) sec.setRGB(i * 2 + a, (maxY - 1 - y) * 2 + b, col);
            }
        }
        try {
            File dir = outDir(c);
            ImageIO.write(top, "png", new File(dir, name + "_top.png"));
            ImageIO.write(sec, "png", new File(dir, name + "_section.png"));
        } catch (Exception e) {
            c.getSource().sendFailure(Component.literal("Render failed: " + e));
            return 0;
        }
        c.getSource().sendSuccess(() -> Component.literal("Wrote " + name + "_top.png and _section.png"), false);
        return 1;
    }

    static int mix(int a, int b, float t) {
        int r = (int) (((a >> 16) & 255) * (1 - t) + ((b >> 16) & 255) * t);
        int g = (int) (((a >> 8) & 255) * (1 - t) + ((b >> 8) & 255) * t);
        int bl = (int) ((a & 255) * (1 - t) + (b & 255) * t);
        return r << 16 | g << 8 | bl;
    }

    static int scaleRgb(int c, float f) {
        int r = Math.min(255, (int) (((c >> 16) & 255) * f));
        int g = Math.min(255, (int) (((c >> 8) & 255) * f));
        int b = Math.min(255, (int) ((c & 255) * f));
        return r << 16 | g << 8 | b;
    }
}
