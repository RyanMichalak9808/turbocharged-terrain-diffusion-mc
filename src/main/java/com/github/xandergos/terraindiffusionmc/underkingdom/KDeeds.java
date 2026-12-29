package com.github.xandergos.terraindiffusionmc.underkingdom;

import com.github.xandergos.terraindiffusionmc.TerrainDiffusionMc;
import com.github.xandergos.terraindiffusionmc.compat.mc.McCompat;
import com.github.xandergos.terraindiffusionmc.config.TerrainDiffusionConfig;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.GlowItemFrame;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.entity.vehicle.minecart.AbstractMinecart;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;

import java.util.List;
import java.util.Set;

/**
 * What a kingdom notices about its visitors. Once a second it looks where each player stands and awards the advancement of
 * that place; enough of them earn a title, shown in front of the player's name. It also runs the cargo lift of the forge and
 * hangs the map in the keep's map room when somebody first comes in. All of it is plain Minecraft to the client.
 */
public final class KDeeds {
    private static final List<String> SIGHTS = List.of("avenue", "wall", "market", "gardens", "people", "bank", "mage", "den", "rail", "quarry", "lift", "forge",
            "dungeon", "tombs", "map_room", "throne", "vault", "river");
    /** Sights needed for each title; the last one is everything but the river, which only a kingdom under the sea has. */
    private static final int[] NEED = {4, 8, 12, 17};
    private static final String[] TITLE = {"Guest", "Citizen", "Knight", "Heir"};
    private static final ChatFormatting[] COLOUR = {ChatFormatting.GRAY, ChatFormatting.AQUA, ChatFormatting.GOLD, ChatFormatting.LIGHT_PURPLE};
    private static final String TEAM = "ttd_title_";

    private KDeeds() {
    }

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(KDeeds::tick);
        UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
            if (!(level instanceof ServerLevel server) || !(player instanceof ServerPlayer sp) || hand != InteractionHand.MAIN_HAND || player.isSpectator()) return InteractionResult.PASS;
            if (!server.getBlockState(hit.getBlockPos()).is(Blocks.BELL)) return InteractionResult.PASS;
            return ring(server, sp, hit.getBlockPos());
        });
    }

    static GPlan planAt(ServerLevel level, BlockPos pos) {
        Structure s = level.registryAccess().lookupOrThrow(Registries.STRUCTURE).getValue(Identifier.fromNamespaceAndPath(TerrainDiffusionMc.MOD_ID, "underkingdom_grounds"));
        if (s == null) return null;
        StructureStart start = McCompat.structureWithPieceAt(level.structureManager(), pos, s);
        return start != null && start.isValid() && start.getPieces().getFirst() instanceof GPiece piece ? piece.plan() : null;
    }

    private static KGen cityAt(ServerLevel level, BlockPos pos) {
        Structure s = level.registryAccess().lookupOrThrow(Registries.STRUCTURE).getValue(Identifier.fromNamespaceAndPath(TerrainDiffusionMc.MOD_ID, "underkingdom"));
        if (s == null) return null;
        StructureStart start = McCompat.structureWithPieceAt(level.structureManager(), pos, s);
        return start != null && start.isValid() && start.getPieces().getFirst() instanceof KPiece piece ? piece.plan() : null;
    }

    private static void tick(MinecraftServer server) {
        if (server.getTickCount() % 20 != 7) return;
        for (ServerPlayer player : server.getPlayerList().getPlayers()) visit(player);
    }

    /** Looks where a player stands and gives them what they earned there. */
    static void visit(ServerPlayer player) {
        ServerLevel level = player.level();
        BlockPos pos = player.blockPosition();
        if (player.isSpectator() || level.dimension() != Level.OVERWORLD || pos.getY() > GPlan.SEA) return;
        GPlan p = planAt(level, pos);
        if (p == null) return;
        int u = p.u(pos.getX(), pos.getZ()), v = p.v(pos.getX(), pos.getZ()), y = pos.getY() - p.F;
        String sight = sight(p, u, y, v, player.getVehicle());
        if (sight == null && Math.hypot(u, v) < p.Rc) {
            KGen g = cityAt(level, pos);
            if (g != null) sight = indoors(g, pos);
            if ("vault".equals(sight)) KVault.watch(level, g);
            if ("map_room".equals(sight)) hangMap(level, p, g);
        }
        if (sight != null || y < GPlan.ROOF && y > -110 && p.inside(pos.getX(), pos.getZ()) > 4) award(player, "root");
        if (sight != null && award(player, sight)) titles(player);
    }

    // ---- places ----

    private static boolean near(double u, double v, double cu, double cv, double r) {
        return Math.hypot(u - cu, v - cv) <= r;
    }

    /** The sight at a point of the plan's local coordinates, or null. */
    static String sight(GPlan p, int u, int y, int v, Entity vehicle) {
        double r = Math.hypot(u, v);
        boolean floor = y >= 0 && y <= 4;
        if (vehicle instanceof AbstractMinecart && y >= GRail.DECK && y <= GRail.DECK + 3 && (Math.abs(v - GRail.BASE_V) < 6 || Math.abs(u - GRail.LINE_U) < 6)) return "rail";
        if (vehicle instanceof AbstractBoat && p.river != null && y > 4 && p.river.on(u, y, v)) return "river";
        if (Math.abs(r - p.Rw) < 12 && y > GPlan.WALK - 1 && y < GPlan.WALK + 5) return "wall";
        if (floor && Math.abs(u) <= 10 && v > p.Rc + 40 && v < p.Rw - 90) return "avenue";
        if (floor && near(u, v, 0, GHalls.MARKET_V, 32)) return "market";
        if (floor && near(u, v, GGardens.U, GGardens.V, GGardens.R - 2)) return "gardens";
        if (floor && u > -76 && u < -33 && Math.abs(v - GHalls.CRAFT_V) < 14) return "people";
        if (y > 0 && y < 9 && u >= GHalls.BANK_U + 8 && u <= GHalls.BANK_U + 16 && Math.abs(v - GHalls.MARKET_V) < 12) return "bank";
        if (y > 28 && near(u, v, GHalls.MAGE_U, GHalls.MAGE_V, 10)) return "mage";
        if (u < 0 && v < 0 && y <= p.quarryFloor + 6 && y >= p.quarryFloor && p.pit(u, v) > 0) return "quarry";
        int den = p.dig(16);
        if (den < -12 && y > den - 1 && y < den + 6 && Math.abs(u - GDeep.DEN_U) <= 17 && Math.abs(v - GDeep.DEN_V) <= 17) return "den";
        if (!p.lower() || y > -8) return null;
        // the levels below, in the forge's own frame
        int fx = p.cx - GPlan.FORGE_WEST, low = p.dungeonFloor(p.levels - 1);
        int[] f = GMason.r(4 - p.west(), u - p.u(fx, p.cz), v - p.v(fx, p.cz));
        if (GDeep.tombsBelow(p) ? y >= low - 15 && y < low - 4 && Math.abs(f[0]) <= 36 && Math.abs(f[1]) <= 18 : y >= low && y < low + 9 && f[0] >= 58 && f[0] <= 131 && Math.abs(f[1]) <= 18) return "tombs";
        if (y > p.forgeFloor - 1 && y < -16 && near(f[0], f[1], 0, 0, GPlan.FORGE_R)) return "forge";
        if (y >= low && y < low + 7 && Math.abs(f[0]) <= GDungeon.HALF && Math.abs(f[1]) <= GDungeon.HALF) return "dungeon";
        return null;
    }

    static String indoors(KGen g, BlockPos pos) {
        int x = pos.getX() - g.cx, z = pos.getZ() - g.cz, y = pos.getY() - g.F, d = -z;
        if (x >= -31 && x <= -11 && Math.abs(z) <= 10 && y >= -12 && y <= -4) return "vault";
        if (y > g.G3 && y < g.G3 + 9 && Math.abs(x) <= 8 && d > g.well + 3) return "throne";
        if (y > g.G1 && y < g.G1 + 6 && x < -g.well - 3 && x >= -g.a1 && Math.abs(z) <= 4) return "map_room";
        return null;
    }

    // ---- advancements and titles ----

    private static AdvancementHolder holder(ServerPlayer player, String id) {
        return player.level().getServer().getAdvancements().get(Identifier.fromNamespaceAndPath(TerrainDiffusionMc.MOD_ID, "underkingdom/" + id));
    }

    /** True when the player did not have it yet. */
    private static boolean award(ServerPlayer player, String id) {
        AdvancementHolder a = holder(player, id);
        return a != null && player.getAdvancements().award(a, "done");
    }

    private static void titles(ServerPlayer player) {
        int n = 0;
        for (String s : SIGHTS) {
            AdvancementHolder a = holder(player, s);
            if (a != null && player.getAdvancements().getOrStartProgress(a).isDone()) n++;
        }
        int best = -1;
        for (int k = 0; k < NEED.length; k++) if (n >= NEED[k]) {
            award(player, "title_" + (k + 1));
            best = k;
        }
        if (best < 0 || !TerrainDiffusionConfig.kingdomTitles()) return;
        // a player some other team already claims keeps that team
        Scoreboard board = player.level().getServer().getScoreboard();
        PlayerTeam now = board.getPlayersTeam(player.getScoreboardName());
        if (now != null && !now.getName().startsWith(TEAM)) return;
        PlayerTeam team = board.getPlayerTeam(TEAM + (best + 1));
        if (team == null) {
            team = board.addPlayerTeam(TEAM + (best + 1));
            team.setPlayerPrefix(Component.literal("[" + TITLE[best] + "] ").withStyle(COLOUR[best]));
            team.setSeeFriendlyInvisibles(false);
        }
        if (now != team) board.addPlayerToTeam(player.getScoreboardName(), team);
    }

    // ---- the cargo lift ----

    private static InteractionResult ring(ServerLevel level, ServerPlayer player, BlockPos bell) {
        GPlan p = planAt(level, bell);
        if (p == null) return InteractionResult.PASS;
        for (int[] l : p.lifts) {
            // the bells on the posts beside the gates of the upper stop take their ringer down from there
            if (bell.getY() == p.F + l[2] + 2 && Math.abs(bell.getX() - l[0]) <= 9 && Math.abs(bell.getZ() - l[1]) <= 9) {
                level.playSound(null, bell, SoundEvents.BELL_BLOCK, SoundSource.BLOCKS, 1.5f, 0.7f);
                player.getRootVehicle().teleportTo(level, l[0] + 0.5, p.F + l[3] + 1, l[1] + 0.5, Set.of(), player.getYRot(), player.getXRot(), false);
                level.playSound(null, player.blockPosition(), SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 1.5f, 0.6f);
                player.sendOverlayMessage(Component.literal("Cargo lift: the great forge"));
                if (award(player, "lift")) titles(player);
                return InteractionResult.SUCCESS;
            }
            if (Math.abs(bell.getX() - l[0]) > l[4] || Math.abs(bell.getZ() - l[1]) > l[4]) continue;
            boolean down = bell.getY() == p.F + l[2] + 1;
            if (!down && bell.getY() != p.F + l[3] + 1) continue;
            double from = p.F + (down ? l[2] : l[3]), dy = (down ? l[3] - l[2] : l[2] - l[3]);
            AABB cab = new AABB(l[0] - l[4], from + 0.5, l[1] - l[4], l[0] + l[4] + 1, from + 6, l[1] + l[4] + 1);
            level.playSound(null, bell, SoundEvents.BELL_BLOCK, SoundSource.BLOCKS, 1.5f, down ? 0.7f : 1f);
            level.playSound(null, bell, SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 1.5f, 0.5f);
            List<Entity> load = level.getEntities((Entity) null, cab, e -> !e.isPassenger() && !(e instanceof net.minecraft.world.entity.decoration.BlockAttachedEntity));
            if (!load.contains(player.getRootVehicle())) {
                player.sendOverlayMessage(Component.literal("Step into the cab, then ring the bell."));
                return InteractionResult.SUCCESS;
            }
            for (Entity e : load) e.teleportTo(level, e.getX(), e.getY() + dy, e.getZ(), Set.of(), e.getYRot(), e.getXRot(), false);
            BlockPos there = bell.offset(0, (int) dy, 0);
            level.playSound(null, there, SoundEvents.PISTON_CONTRACT, SoundSource.BLOCKS, 1f, 0.5f);
            level.playSound(null, there, SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 1.5f, 0.6f);
            player.sendOverlayMessage(Component.literal(down ? "Cargo lift: the great forge" : "Cargo lift: the forge yard"));
            if (award(player, "lift")) titles(player);
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.PASS;
    }

    // ---- the map on the wall ----

    private static final int FRAMES = 5, SIZE = 128 * FRAMES;
    /** Blocks per pixel, and the point of the gate's axis in the middle of the picture. */
    private static final double SCALE = 3.1 * 3 / FRAMES;
    private static final int MIDDLE = 75;

    /** Hangs the map once: the middle of the wall behind it is wool until then and quartz afterwards. */
    private static void hangMap(ServerLevel level, GPlan p, KGen g) {
        int[] at = KDecor.mapWall(g);
        BlockPos mark = new BlockPos(at[0] + 1, at[1], at[2]);
        if (!level.getBlockState(mark).is(Blocks.WOOL.white())) return;
        int half = FRAMES / 2;
        for (int a = -half; a <= half; a++) for (int b = -half; b <= half; b++) if (!level.getBlockState(new BlockPos(at[0], at[1] + a, at[2] + b)).isAir()) return;
        level.setBlock(mark, Blocks.SMOOTH_QUARTZ.defaultBlockState(), 3);
        byte[] picture = paint(p);
        for (int row = 0; row < FRAMES; row++) for (int col = 0; col < FRAMES; col++) {
            // drawn once and centred far from everything, so carrying it around never changes it
            ItemStack map = MapItem.create(level, 29_000_000, 29_000_000, (byte) 0, false, false);
            MapItemSavedData data = MapItem.getSavedData(map, level);
            if (data == null) return;
            for (int x = 0; x < 128; x++) for (int y = 0; y < 128; y++) data.setColor(x, y, picture[(row * 128 + y) * SIZE + col * 128 + x]);
            map.set(DataComponents.ITEM_NAME, Component.literal("Map of the Kingdom"));
            GlowItemFrame frame = new GlowItemFrame(level, new BlockPos(at[0], at[1] + half - row, at[2] - half + col), Direction.WEST);
            frame.setItem(map, false);
            level.addFreshEntity(frame);
        }
    }

    private static byte ink(MapColor c, int shade) {
        return c.getPackedId(shade <= 0 ? MapColor.Brightness.LOW : shade == 1 ? MapColor.Brightness.NORMAL : MapColor.Brightness.HIGH);
    }

    /** The kingdom from the roof down, the great gate at the top. */
    static byte[] paint(GPlan p) {
        byte[] out = new byte[SIZE * SIZE];
        for (int j = 0; j < SIZE; j++) for (int i = 0; i < SIZE; i++) {
            int u = (int) Math.round((i - SIZE / 2) * SCALE), v = (int) Math.round((SIZE / 2 - j) * SCALE) + MIDDLE, x = p.x(u, v), z = p.z(u, v);
            double r = Math.hypot(u, v), in = p.inside(x, z);
            int grain = (int) (p.h(i / 2, 3, j / 2, 231) * 2.2);
            MapColor c = MapColor.SAND;
            int shade = grain;
            if (i < 4 || j < 4 || i >= SIZE - 4 || j >= SIZE - 4) c = MapColor.COLOR_BROWN;
            else if (Math.abs(r - p.Rw) < 9) {
                c = MapColor.COLOR_BLACK;
                shade = Math.floorMod((int) (Math.toDegrees(Math.atan2(u, v)) + 360), 10) < 3 ? 2 : 0;
            } else if (r < p.Rc + 2) {
                c = r > p.Rc - 9 ? MapColor.DEEPSLATE : r < 25 ? MapColor.COLOR_ORANGE : MapColor.TERRACOTTA_WHITE;
            } else if (in > 0 && p.moat(x, z)) {
                c = MapColor.FIRE;
                shade = 1 + grain % 2;
            } else if (in > 0) {
                int pit = u < 0 && v < 0 ? p.pit(u, v) : 0;
                if (pit > 0) {
                    c = MapColor.STONE;
                    shade = 2 - pit / 24;
                } else if (p.road(u, v) <= 2) c = MapColor.TERRACOTTA_YELLOW;
                else {
                    c = MapColor.TERRACOTTA_LIGHT_GRAY;
                    shade = 1 + (p.ground(x, z) - p.F) / 4;
                }
            }
            out[j * SIZE + i] = ink(c, shade);
        }
        for (GPart part : p.parts) {
            MapColor c = switch (part.name) {
                case "viaduct", "viaduct bend" -> MapColor.COLOR_RED;
                case "royal gardens", "world tree" -> MapColor.PLANT;
                case "cistern", "aqueduct", "port", "river", "river bend" -> MapColor.WATER;
                case "night market" -> MapColor.COLOR_PURPLE;
                case "royal bank" -> MapColor.GOLD;
                case "king", "guardian" -> MapColor.QUARTZ;
                case "mage tower" -> MapColor.COLOR_MAGENTA;
                case "forge yard", "forge stair" -> MapColor.CRIMSON_NYLIUM;
                case "smelting yard" -> MapColor.TERRACOTTA_ORANGE;
                case "food yard", "farm" -> MapColor.COLOR_YELLOW;
                case "depot" -> MapColor.WOOD;
                case "shack", "midden" -> MapColor.PODZOL;
                case "cottage", "tavern", "workshop", "craftsman's house", "inn", "inn stable", "chapel", "people's hall" -> MapColor.COLOR_BROWN;
                case "siege works", "barracks", "hospital", "training hall" -> MapColor.TERRACOTTA_RED;
                default -> part.name.endsWith(" wall") && !part.name.startsWith("quarry") || part.name.endsWith("turret") ? MapColor.COLOR_GRAY : null;
            };
            if (c == null) continue;
            int inset = part.name.equals("king") ? 4 : part.name.equals("river") ? 9 : part.name.startsWith("viaduct") ? 1 : 2;
            for (int x = part.x0 + inset; x <= part.x1 - inset; x += 2) for (int z = part.z0 + inset; z <= part.z1 - inset; z += 2) {
                int u = p.u(x, z), v = p.v(x, z), i = (int) Math.round(u / SCALE) + SIZE / 2, j = SIZE / 2 - (int) Math.round((v - MIDDLE) / SCALE);
                if (i < 4 || j < 4 || i >= SIZE - 4 || j >= SIZE - 4) continue;
                if (c == MapColor.PLANT && !near(u, v, GGardens.U, GGardens.V, GGardens.R)) continue;
                out[j * SIZE + i] = ink(c, 1 + (int) (p.h(x, 5, z, 232) * 1.6));
            }
        }
        return out;
    }
}
