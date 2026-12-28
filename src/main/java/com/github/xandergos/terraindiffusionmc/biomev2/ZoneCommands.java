package com.github.xandergos.terraindiffusionmc.biomev2;

import com.github.xandergos.terraindiffusionmc.config.TerrainDiffusionConfig;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;

import java.util.Locale;

/**
 * {@code /td-zone}: what Biome Classifier V2 decided. Operator only; it reads generated tiles and builds the ones
 * it needs, so a large {@code find} can take a while (this is a debugging tool, not a chunk-time path).
 *
 * <ul>
 *   <li>{@code here}: the zone and the signals behind it at the executor's position</li>
 *   <li>{@code list}: all 62 zone keys</li>
 *   <li>{@code stats <x> <z> <tiles>}: zone shares over the square of tiles around a point</li>
 *   <li>{@code find <zone> [tiles]}: nearest column of a zone within the tiles around the executor, with a ready-made tp</li>
 * </ul>
 */
public final class ZoneCommands {
    private ZoneCommands() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("td-zone").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                .then(Commands.literal("here").executes(ZoneCommands::here))
                .then(Commands.literal("list").executes(ZoneCommands::list))
                .then(Commands.literal("stats")
                        .then(Commands.argument("x", IntegerArgumentType.integer())
                                .then(Commands.argument("z", IntegerArgumentType.integer())
                                        .then(Commands.argument("tiles", IntegerArgumentType.integer(1, 9))
                                                .executes(ZoneCommands::stats)))))
                .then(Commands.literal("find")
                        .then(Commands.argument("zone", StringArgumentType.word())
                                .executes(c -> find(c, 2))
                                .then(Commands.argument("tiles", IntegerArgumentType.integer(1, 6))
                                        .executes(c -> find(c, IntegerArgumentType.getInteger(c, "tiles")))))));
    }

    private static int say(CommandContext<CommandSourceStack> c, String text) {
        c.getSource().sendSuccess(() -> Component.literal(text), false);
        return 1;
    }

    private static int here(CommandContext<CommandSourceStack> c) {
        Vec3 p = c.getSource().getPosition();
        int x = (int) Math.floor(p.x), z = (int) Math.floor(p.z);
        TileView t = TileView.at(x, z);
        if (t == null) return say(c, "This world does not use Biome Classifier V2 (it was made before 3.11.0, or worldgen.biome_classifier_v2 was off).");
        TerrainTags g = t.tags;
        int i = t.index(x, z);
        Zone zone = Zone.byId(g.zone[i]);
        return say(c, String.format(Locale.ROOT,
                "Zone %s (%s, id %d) at %d, %d. Slope %.0f deg, tpi16 %d, h %.2f, tempEff %.2f, coast %d, rock %s%s.",
                zone == Zone.NONE ? "none (vanilla rules)" : zone.label, zone.key(), zone.id, x, z,
                g.slopeDeg(i), (int) g.tpi16[i], g.h(i), g.tempEff(i), g.coastDist(i), Lithology.byId(g.lith(i)),
                g.talus(i) ? ", talus apron" : ""));
    }

    private static int list(CommandContext<CommandSourceStack> c) {
        StringBuilder sb = new StringBuilder("Zones:");
        for (Zone z : Zone.values()) if (z != Zone.NONE) sb.append(' ').append(z.key());
        return say(c, sb.toString());
    }

    private static int stats(CommandContext<CommandSourceStack> c) {
        int cx = IntegerArgumentType.getInteger(c, "x"), cz = IntegerArgumentType.getInteger(c, "z");
        int n = IntegerArgumentType.getInteger(c, "tiles");
        int size = TerrainDiffusionConfig.tileSize();
        long[] count = new long[128];
        long total = 0;
        for (int tz = -n / 2; tz <= n / 2; tz++) {
            for (int tx = -n / 2; tx <= n / 2; tx++) {
                TileView t = TileView.at(cx + tx * size, cz + tz * size);
                if (t == null) return say(c, "This world does not use Biome Classifier V2.");
                for (int i = 0; i < t.tags.zone.length; i += 4) {
                    count[t.tags.zone[i]]++;
                    total++;
                }
            }
        }
        StringBuilder sb = new StringBuilder("Zone shares over ").append(n).append("x").append(n).append(" tiles:");
        for (int id = 0; id < 128; id++) {
            if (count[id] == 0) continue;
            sb.append(String.format(Locale.ROOT, " %s %.1f%%;", id == 0 ? "none" : Zone.byId(id).key(), 100.0 * count[id] / total));
        }
        return say(c, sb.toString());
    }

    private static int find(CommandContext<CommandSourceStack> c, int tiles) {
        Zone zone = Zone.byKey(StringArgumentType.getString(c, "zone").toLowerCase(Locale.ROOT));
        if (zone == null) return say(c, "Unknown zone. /td-zone list shows the keys.");
        Vec3 p = c.getSource().getPosition();
        int px = (int) Math.floor(p.x), pz = (int) Math.floor(p.z);
        int size = TerrainDiffusionConfig.tileSize();
        long best = Long.MAX_VALUE;
        int bx = 0, bz = 0;
        for (int tz = -tiles; tz <= tiles; tz++) {
            for (int tx = -tiles; tx <= tiles; tx++) {
                int wx = px + tx * size, wz = pz + tz * size;
                TileView t = TileView.at(wx, wz);
                if (t == null) return say(c, "This world does not use Biome Classifier V2.");
                int startX = Math.floorDiv(wx, size) * size, startZ = Math.floorDiv(wz, size) * size;
                for (int r = 0; r < t.tags.rows; r += 4) {
                    for (int col = 0; col < t.tags.width; col += 4) {
                        if (t.tags.zone[r * t.tags.width + col] != zone.id) continue;
                        long dx = startX + col - px, dz = startZ + r - pz, dist = dx * dx + dz * dz;
                        if (dist < best) {
                            best = dist;
                            bx = startX + col;
                            bz = startZ + r;
                        }
                    }
                }
            }
        }
        if (best == Long.MAX_VALUE) return say(c, zone.label + ": none within " + tiles + " tiles of you.");
        return say(c, String.format(Locale.ROOT, "%s: nearest at %d, %d (%d blocks away). /tp @s %d ~ %d", zone.label, bx, bz,
                (int) Math.sqrt(best), bx, bz));
    }
}
