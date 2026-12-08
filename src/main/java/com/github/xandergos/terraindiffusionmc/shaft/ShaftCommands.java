package com.github.xandergos.terraindiffusionmc.shaft;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Operator commands for mineshaft towers:
 * <ul>
 *   <li>{@code /td-shaft info <x> <z>}: the tower there, its landings (Y, station, guards left or
 *   unvisited) and stations;</li>
 *   <li>{@code /td-shaft layer <x> <y> <z>}: an ASCII map of the 13x13 core at one Y, for checking
 *   the build without a client;</li>
 *   <li>{@code /td-shaft reset <x> <z>}: forgets which landings were visited (guards respawn).</li>
 *   <li>{@code /td-shaft spawn <x> <z> <landing>}: spawns a landing's squad now (testing).</li>
 *   <li>{@code /td-shaft guards <x> <z>}: lists the tower's guards (position, home, target) and walks
 *   strays back to their landing, as happens when a player is in the tower.</li>
 *   <li>{@code /td-shaft ride <x> <z> <station>}: a test ride on the incline with a pig in the cart,
 *   logged (station 0 rides down from the top, others climb to the station above).</li>
 * </ul>
 */
public final class ShaftCommands {
    private ShaftCommands() {
    }

    static void register() {
        CommandRegistrationCallback.EVENT.register((dispatcher, access, env) -> dispatcher.register(
                Commands.literal("td-shaft").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .then(Commands.literal("info").then(Commands.argument("x", IntegerArgumentType.integer())
                                .then(Commands.argument("z", IntegerArgumentType.integer()).executes(ctx -> info(ctx, false)))))
                        .then(Commands.literal("reset").then(Commands.argument("x", IntegerArgumentType.integer())
                                .then(Commands.argument("z", IntegerArgumentType.integer()).executes(ctx -> info(ctx, true)))))
                        .then(Commands.literal("spawn").then(Commands.argument("x", IntegerArgumentType.integer())
                                .then(Commands.argument("z", IntegerArgumentType.integer())
                                        .then(Commands.argument("landing", IntegerArgumentType.integer(1)).executes(ShaftCommands::spawn)))))
                        .then(Commands.literal("guards").then(Commands.argument("x", IntegerArgumentType.integer())
                                .then(Commands.argument("z", IntegerArgumentType.integer()).executes(ShaftCommands::guards))))
                        .then(Commands.literal("hanging").then(Commands.argument("x", IntegerArgumentType.integer())
                                .then(Commands.argument("z", IntegerArgumentType.integer())
                                        .then(Commands.argument("radius", IntegerArgumentType.integer(16, 512)).executes(ShaftCommands::hanging)))))
                        .then(Commands.literal("floor").then(Commands.argument("x", IntegerArgumentType.integer())
                                .then(Commands.argument("z", IntegerArgumentType.integer())
                                        .then(Commands.argument("radius", IntegerArgumentType.integer(16, 2048)).executes(ShaftCommands::floorBand)))))
                        .then(Commands.literal("ride").then(Commands.argument("x", IntegerArgumentType.integer())
                                .then(Commands.argument("z", IntegerArgumentType.integer())
                                        .then(Commands.argument("station", IntegerArgumentType.integer(0)).executes(ShaftCommands::ride)))))
                        .then(Commands.literal("layer").then(Commands.argument("x", IntegerArgumentType.integer())
                                .then(Commands.argument("y", IntegerArgumentType.integer())
                                        .then(Commands.argument("z", IntegerArgumentType.integer()).executes(ShaftCommands::layer)))))));
    }

    static ShaftLayout find(ServerLevel level, int x, int z) {
        for (int y = level.getMaxY() - 1; y > level.getMinY(); y -= 16) {
            ShaftLayout t = ShaftEncounters.towerAt(level, new BlockPos(x, y, z));
            if (t != null) return t;
        }
        return null;
    }

    private static int info(CommandContext<CommandSourceStack> ctx, boolean reset) {
        ServerLevel level = ctx.getSource().getLevel();
        int x = IntegerArgumentType.getInteger(ctx, "x"), z = IntegerArgumentType.getInteger(ctx, "z");
        ShaftLayout t = find(level, x, z);
        if (t == null) {
            ctx.getSource().sendFailure(Component.literal("no mineshaft tower core at " + x + " " + z + " (generated chunks only)"));
            return 0;
        }
        ShaftState st = ShaftEncounters.state(level);
        if (reset) {
            for (int f = 1; f < t.floorCount(); f++) st.set(t.id(), f, t.floorCount(), ShaftState.UNVISITED);
        }
        StringBuilder sb = new StringBuilder("td-shaft " + t.id() + ": centre " + t.cx() + " " + t.cz() + ", surface landing y "
                + t.s0() + ", bottom y " + t.bottomY() + ", " + t.floorCount() + " landings");
        for (int f = 0; f < t.floorCount(); f++) {
            int j = t.floors()[f];
            int alive = st.alive(t.id(), f, t.floorCount());
            sb.append("\n  ").append(f).append(": y ").append(t.floorY(f)).append(t.isStation(j) ? " station" : "")
                    .append(t.isExit(j) ? " exit" : "").append(f == 0 ? " (surface)" : alive == ShaftState.UNVISITED ? " unvisited"
                            : alive == 0 ? " cleared" : " " + alive + " guards");
        }
        sb.append("\n  stations at turns ").append(java.util.Arrays.toString(t.stations()))
                .append(", cavern exits at turns ").append(java.util.Arrays.toString(t.exits()));
        ctx.getSource().sendSuccess(() -> Component.literal(sb.toString()), false);
        return 1;
    }

    /**
     * Finds placed blocks (not natural terrain) hanging over 12+ blocks of air in the loaded chunks
     * around a point, and lists the worst 16x16x16 cells with their most common block.
     */
    private static int hanging(CommandContext<CommandSourceStack> ctx) {
        ServerLevel level = ctx.getSource().getLevel();
        int x = IntegerArgumentType.getInteger(ctx, "x"), z = IntegerArgumentType.getInteger(ctx, "z");
        int r = IntegerArgumentType.getInteger(ctx, "radius");
        java.util.Map<String, int[]> cells = new java.util.HashMap<>();
        java.util.Map<String, java.util.Map<String, Integer>> kinds = new java.util.HashMap<>();
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        int chunks = 0;
        for (int cx = (x - r) >> 4; cx <= (x + r) >> 4; cx++) {
            for (int cz = (z - r) >> 4; cz <= (z + r) >> 4; cz++) {
                var chunk = level.getChunkSource().getChunkNow(cx, cz);
                if (chunk == null) continue;
                chunks++;
                for (int bx = 0; bx < 16; bx++) {
                    for (int bz = 0; bz < 16; bz++) {
                        int wx = (cx << 4) + bx, wz = (cz << 4) + bz;
                        int air = 0;
                        for (int y = level.getMinY() + 1; y < level.getMaxY(); y++) {
                            BlockState st = chunk.getBlockState(p.set(wx, y, wz));
                            if (st.isAir()) {
                                air++;
                                continue;
                            }
                            if (air >= 12 && placed(st)) {
                                String key = (wx >> 4) + "," + (y >> 4) + "," + (wz >> 4);
                                cells.computeIfAbsent(key, k -> new int[1])[0]++;
                                kinds.computeIfAbsent(key, k -> new java.util.HashMap<>())
                                        .merge(BuiltInRegistries.BLOCK.getKey(st.getBlock()).getPath(), 1, Integer::sum);
                            }
                            air = 0;
                        }
                    }
                }
            }
        }
        StringBuilder sb = new StringBuilder("hanging placed blocks in " + chunks + " loaded chunks: " + cells.size() + " cells");
        cells.entrySet().stream().sorted((a, b) -> b.getValue()[0] - a.getValue()[0]).limit(12).forEach(e -> {
            String[] k = e.getKey().split(",");
            var top = kinds.get(e.getKey()).entrySet().stream().sorted((a, b) -> b.getValue() - a.getValue()).limit(3).toList();
            sb.append("\n  ").append(Integer.parseInt(k[0]) * 16 + 8).append(' ').append(Integer.parseInt(k[1]) * 16 + 8).append(' ')
                    .append(Integer.parseInt(k[2]) * 16 + 8).append(": ").append(e.getValue()[0]).append(' ').append(top);
        });
        ctx.getSource().sendSuccess(() -> Component.literal(sb.toString()), false);
        return cells.size();
    }

    /** Blocks a structure places (wood, rails, fences, chains, bricks...), as opposed to natural terrain. */
    private static boolean placed(BlockState s) {
        if (!s.getFluidState().isEmpty()) return false;
        String id = BuiltInRegistries.BLOCK.getKey(s.getBlock()).getPath();
        return id.contains("plank") || id.contains("fence") || id.contains("log") || id.contains("rail") || id.contains("chain")
                || id.contains("scaffolding") || id.contains("cobweb") || id.contains("bricks") || id.contains("lantern")
                || id.contains("slab") || id.contains("stairs") || id.contains("wall") || id.equals("torch") || id.contains("wood");
    }

    /**
     * How much solid rock lies between the world's bottom and the first air of each column, on a
     * grid around a point (loaded or generated chunks only).
     */
    private static int floorBand(CommandContext<CommandSourceStack> ctx) {
        ServerLevel level = ctx.getSource().getLevel();
        int x = IntegerArgumentType.getInteger(ctx, "x"), z = IntegerArgumentType.getInteger(ctx, "z");
        int r = IntegerArgumentType.getInteger(ctx, "radius");
        java.util.List<Integer> bands = new java.util.ArrayList<>();
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        int step = Math.max(4, r / 16);
        for (int wx = x - r; wx <= x + r; wx += step) {
            for (int wz = z - r; wz <= z + r; wz += step) {
                var chunk = level.getChunkSource().getChunkNow(wx >> 4, wz >> 4);
                if (chunk == null) continue;
                int y = level.getMinY();
                while (y < level.getMaxY() && !chunk.getBlockState(p.set(wx, y, wz)).isAir()
                        && chunk.getBlockState(p).getFluidState().isEmpty()) y++;
                bands.add(y - level.getMinY());
            }
        }
        if (bands.isEmpty()) {
            ctx.getSource().sendFailure(Component.literal("no loaded chunks there"));
            return 0;
        }
        java.util.Collections.sort(bands);
        var ul = com.github.xandergos.terraindiffusionmc.underlands.UnderlandsLayout.current();
        String msg = String.format(java.util.Locale.ROOT,
                "rock under the first air/fluid, %d columns: min %d, 10%% %d, median %d, 90%% %d, max %d blocks above min_y %d (underlands floor band %d..%d)",
                bands.size(), bands.get(0), bands.get(bands.size() / 10), bands.get(bands.size() / 2), bands.get(bands.size() * 9 / 10),
                bands.get(bands.size() - 1), level.getMinY(), ul.floorY(), ul.topY());
        ctx.getSource().sendSuccess(() -> Component.literal(msg), false);
        return bands.get(bands.size() / 2);
    }

    /** Lists every shaft guard in the tower's column (type, position, home, target), then leashes strays. */
    private static int guards(CommandContext<CommandSourceStack> ctx) {
        ServerLevel level = ctx.getSource().getLevel();
        int x = IntegerArgumentType.getInteger(ctx, "x"), z = IntegerArgumentType.getInteger(ctx, "z");
        ShaftLayout t = find(level, x, z);
        if (t == null) {
            ctx.getSource().sendFailure(Component.literal("no such tower"));
            return 0;
        }
        var box = new net.minecraft.world.phys.AABB(t.cx() - 7, level.getMinY(), t.cz() - 7, t.cx() + 8, level.getMaxY(), t.cz() + 8);
        StringBuilder sb = new StringBuilder("guards at " + t.id() + ":");
        int n = 0;
        for (var m : level.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, box, m -> m.entityTags().contains(ShaftEncounters.GUARD_TAG))) {
            n++;
            sb.append(String.format(java.util.Locale.ROOT, "\n  %s at %.1f %.1f %.1f home %s target %s",
                    BuiltInRegistries.ENTITY_TYPE.getKey(m.getType()).getPath(), m.getX(), m.getY(), m.getZ(),
                    m.hasHome() ? m.getHomePosition().toShortString() : "none",
                    m.getTarget() == null ? "none" : m.getTarget().getName().getString()));
        }
        // Runs the landing leash once, as the tick does when a player is in the tower.
        int moved = 0;
        for (int f = 1; f < t.floorCount(); f++) moved += ShaftEncounters.leash(level, t, t.floorY(f));
        sb.append("\n  leash sent ").append(moved).append(" back");
        int count = n;
        ctx.getSource().sendSuccess(() -> Component.literal(sb.append(count == 0 ? " none" : "").toString()), false);
        return n;
    }

    /**
     * Test ride (no client needed): seats a pig in a cart on the lane leaving station {@code station}
     * and pushes it uphill toward the station above (station 0: from the top, downhill), logging the
     * cart every 5 ticks for 30 s.
     */
    private static int ride(CommandContext<CommandSourceStack> ctx) {
        ServerLevel level = ctx.getSource().getLevel();
        int x = IntegerArgumentType.getInteger(ctx, "x"), z = IntegerArgumentType.getInteger(ctx, "z");
        int station = IntegerArgumentType.getInteger(ctx, "station");
        ShaftLayout t = find(level, x, z);
        if (t == null || station >= t.stations().length) {
            ctx.getSource().sendFailure(Component.literal("no such tower or station"));
            return 0;
        }
        // Station 0: start below the top stop and ride down; otherwise leave the station going up.
        int sx = t.cx() + ShaftInclinePiece.X0 + (station == 0 ? 3 : 2), sz = t.cz() + (station == 0 ? 4 : 5);
        int sy = t.landingY(t.stations()[station]) + (station == 0 ? -1 : 1);
        net.minecraft.world.entity.vehicle.minecart.Minecart cart = net.minecraft.world.entity.EntityTypes.MINECART
                .create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
        cart.setPos(sx + 0.5, sy + 0.0625, sz + 0.5);
        level.addFreshEntity(cart);
        net.minecraft.world.entity.Entity pig = net.minecraft.world.entity.EntityTypes.PIG
                .create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
        pig.setPos(sx + 0.5, sy + 0.5, sz + 0.5);
        level.addFreshEntity(pig);
        pig.startRiding(cart, true, false);
        cart.setDeltaMovement(0.4, 0, 0);
        String prevAny = com.github.xandergos.terraindiffusionmc.config.TerrainDiffusionConfig
                .setRuntimeOverride("travel.debug_any_passenger", "true");
        StringBuilder log = new StringBuilder();
        int[] tick = {0};
        boolean[] done = {false};
        int topY = t.landingY(t.stations()[Math.max(0, station - 1)]) + 1;
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (done[0]) return;
            tick[0]++;
            if (tick[0] % 5 == 0) {
                BlockState under = level.getBlockState(cart.blockPosition());
                log.append(String.format(java.util.Locale.ROOT, "\n t%d (%.1f %.1f %.1f) v(%.2f %.2f) %s%s", tick[0], cart.getX(), cart.getY(), cart.getZ(),
                        cart.getDeltaMovement().x, cart.getDeltaMovement().y,
                        BuiltInRegistries.BLOCK.getKey(under.getBlock()).getPath(),
                        under.hasProperty(net.minecraft.world.level.block.PoweredRailBlock.POWERED)
                                ? (under.getValue(net.minecraft.world.level.block.PoweredRailBlock.POWERED) ? "+" : "-") + under.getValue(net.minecraft.world.level.block.PoweredRailBlock.SHAPE) : ""));
            }
            if (tick[0] >= 600 || cart.isRemoved()) {
                done[0] = true;
                com.github.xandergos.terraindiffusionmc.config.TerrainDiffusionConfig.setRuntimeOverride("travel.debug_any_passenger", prevAny);
                org.slf4j.LoggerFactory.getLogger("TTD shaft ride").info("td-shaft ride from station {} (start y {}, station above y {}): ended at ({}, {}, {}){}",
                        station, sy, topY, (int) cart.getX(), (int) cart.getY(), (int) cart.getZ(), log);
                cart.ejectPassengers();
                cart.discard();
                pig.discard();
            }
        });
        ctx.getSource().sendSuccess(() -> Component.literal("td-shaft ride started; result in the log in 30 s"), false);
        return 1;
    }

    /** Spawns a landing's squad as if a player had reached it (for testing without a player there). */
    private static int spawn(CommandContext<CommandSourceStack> ctx) {
        ServerLevel level = ctx.getSource().getLevel();
        int x = IntegerArgumentType.getInteger(ctx, "x"), z = IntegerArgumentType.getInteger(ctx, "z");
        int f = IntegerArgumentType.getInteger(ctx, "landing");
        ShaftLayout t = find(level, x, z);
        if (t == null || f >= t.floorCount()) {
            ctx.getSource().sendFailure(Component.literal("no such tower or landing"));
            return 0;
        }
        int n = ShaftEncounters.spawnSquad(level, t, f, ShaftEncounters.state(level), null);
        ctx.getSource().sendSuccess(() -> Component.literal("spawned " + n + " guards tagged " + ShaftEncounters.tag(t, f)), false);
        return n;
    }

    private static int layer(CommandContext<CommandSourceStack> ctx) {
        ServerLevel level = ctx.getSource().getLevel();
        int x = IntegerArgumentType.getInteger(ctx, "x"), y = IntegerArgumentType.getInteger(ctx, "y"),
                z = IntegerArgumentType.getInteger(ctx, "z");
        StringBuilder sb = new StringBuilder("y " + y + " (x right, z down):");
        for (int dz = -7; dz <= 7; dz++) {
            sb.append('\n');
            for (int dx = -7; dx <= 10; dx++) sb.append(glyph(level.getBlockState(new BlockPos(x + dx, y, z + dz))));
        }
        ctx.getSource().sendSuccess(() -> Component.literal(sb.toString()), false);
        return 1;
    }

    private static char glyph(BlockState s) {
        if (s.isAir()) return '.';
        String id = BuiltInRegistries.BLOCK.getKey(s.getBlock()).getPath();
        if (id.endsWith("_stairs")) {
            return switch (s.getValue(net.minecraft.world.level.block.StairBlock.FACING)) {
                case NORTH -> '^';
                case SOUTH -> 'v';
                case EAST -> '>';
                default -> '<';
            };
        }
        if (id.contains("chain")) return 'c';
        if (id.contains("fence")) return 'f';
        if (id.equals("bell")) return 'B';
        if (id.contains("chest")) return 'C';
        if (id.contains("lantern")) return 'L';
        if (id.contains("planks") || id.equals("polished_deepslate")) return '#';
        if (id.contains("bricks") || id.contains("tiles")) return 'W';
        if (id.contains("stripped_dark_oak")) return 'H';
        if (id.contains("rail")) return '=';
        if (id.contains("scaffolding")) return 'S';
        return 'x';
    }
}
