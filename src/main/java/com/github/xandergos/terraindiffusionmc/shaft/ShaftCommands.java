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
