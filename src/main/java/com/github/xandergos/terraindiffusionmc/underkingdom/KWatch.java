package com.github.xandergos.terraindiffusionmc.underkingdom;

import com.github.xandergos.terraindiffusionmc.TerrainDiffusionMc;
import com.github.xandergos.terraindiffusionmc.compat.mc.McCompat;
import com.github.xandergos.terraindiffusionmc.config.TerrainDiffusionConfig;
import com.github.xandergos.terraindiffusionmc.garrison.Garrison;
import com.github.xandergos.terraindiffusionmc.garrison.Garrison.Post;
import com.github.xandergos.terraindiffusionmc.garrison.Side;
import com.github.xandergos.terraindiffusionmc.garrison.Troops;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.entity.monster.piglin.PiglinBrute;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.phys.AABB;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The guards of an Underkingdom: wardens at the gate, archers on the outer wall, soldiers with a captain in the military
 * base, patrols on the avenue and in the villages, a forge guard, and assassins in their den. They leave visitors alone.
 * Whoever hits a guard or a villager, robs a chest in front of a guard or breaks into the vault is wanted for five
 * minutes: a bell rings and the guards nearby come. Fallen guards are replaced after a while. They are put there by this
 * class and are no part of the building, so kingdoms from earlier versions have them too.
 */
public final class KWatch {
    private static final int WANTED = 20 * 60 * 5, REPLACED = 20 * 60 * 20, ALARM = 48;
    private static final int TEAL = 0x2E6E66, GOLD = 0xC9962F, BLACK = 0x17161A;

    private static final Map<String, Hold> HOLDS = new HashMap<>();

    private static final class Hold implements Garrison.Hold {
        final GPlan p;
        final String id;
        final List<Post> posts = new ArrayList<>();
        /** Ways of the patrols, and how far each has come. */
        final Map<String, List<BlockPos>> ways = new HashMap<>();
        final Map<String, Integer> at = new HashMap<>();
        List<ServerPlayer> players = List.of();
        long rang;

        Hold(GPlan p) {
            this.p = p;
            id = "kingdom/" + p.cx + "_" + p.cz;
            plan();
        }

        private void post(int u, int y, int v, String kind, String group) {
            posts.add(new Post(posts.size(), new BlockPos(p.x(u, v), p.F + y, p.z(u, v)), kind, group));
        }

        // new posts only at the end: a post's number is saved
        private void plan() {
            for (int s = -1; s <= 1; s += 2) {
                post(9 * s, 1, p.Rw - GGate.INNER - 8, "warden", "gate");
                post(9 * s, 1, GPlan.GATE_LANE - 12, "warden", "gate");
            }
            for (int i = 0; i < 22; i++) {
                double a = (i + 0.5) / 22 * 2 * Math.PI;
                int u = (int) Math.round(Math.sin(a) * p.Rw), v = (int) Math.round(Math.cos(a) * p.Rw);
                if (v > 0 && Math.abs(u) < GWall.GATE_U + 8) u = (u < 0 ? -1 : 1) * (GWall.GATE_U + 12);
                post(u, GPlan.WALK + 1, (v < 0 ? -1 : 1) * (int) Math.round(Math.sqrt((double) p.Rw * p.Rw - (double) u * u)), "archer", "wall");
            }
            post(GPlan.BASE_U, 1, GPlan.BASE_V, "captain", "base");
            for (int i = 0; i < 10; i++) {
                double a = i / 10.0 * 2 * Math.PI, r = i % 2 == 0 ? 14 : 30;
                post(GPlan.BASE_U + (int) Math.round(Math.sin(a) * r), 1, GPlan.BASE_V + (int) Math.round(Math.cos(a) * r), i % 5 == 4 ? "archer" : "soldier", "base");
            }
            int from = p.Rc + 44, to = p.Rw - 96;
            patrol("avenue", 4, new int[][]{{0, from}, {0, (from + to) / 2}, {0, to}, {0, (from + to) / 2}});
            patrol("near", 3, new int[][]{{GPlan.NEAR_U + 22, GPlan.NEAR_V - 18}, {GPlan.NEAR_U + 22, GPlan.NEAR_V + 18}, {GPlan.NEAR_U - 22, GPlan.NEAR_V + 18}, {GPlan.NEAR_U - 22, GPlan.NEAR_V - 18}});
            patrol("far", 3, new int[][]{{GPlan.FAR_U + 22, GPlan.FAR_V - 18}, {GPlan.FAR_U + 22, GPlan.FAR_V + 18}, {GPlan.FAR_U - 22, GPlan.FAR_V + 18}, {GPlan.FAR_U - 22, GPlan.FAR_V - 18}});
            for (int i = 0; i < 3; i++) post(-12 + i * 12, 1, GHalls.MARKET_V + (i == 1 ? 14 : -10), "soldier", "market");
            for (int s = -1; s <= 1; s += 2) post(GGardens.U + 30 * s, 1, GGardens.V, "soldier", "gardens");
            if (p.lower()) for (int i = 0; i < 5; i++) {
                double a = (i + 0.5) / 5 * 2 * Math.PI;
                int fx = p.cx - GPlan.FORGE_WEST;
                posts.add(new Post(posts.size(), new BlockPos(fx + (int) Math.round(Math.cos(a) * 34), p.F + p.forgeFloor + 1, p.cz + (int) Math.round(Math.sin(a) * 34)), "forge", "forge"));
            }
            int den = p.dig(16);
            if (den < -12) for (int i = 0; i < 4; i++) post(GDeep.DEN_U + (i & 1) * 12 - 6, den + 1, GDeep.DEN_V + (i >> 1) * 12 - 6, "assassin", "den");
            for (GPart part : p.parts) if (part.name.equals("port")) {
                for (int i = 0; i < 4; i++) posts.add(new Post(posts.size(), new BlockPos((part.x0 + part.x1) / 2 + (i & 1) * 20 - 10, p.F + 1, (part.z0 + part.z1) / 2 + (i >> 1) * 20 - 10), i == 0 ? "archer" : "soldier", "port"));
                break;
            }
        }

        private void patrol(String name, int n, int[][] way) {
            List<BlockPos> w = new ArrayList<>();
            for (int[] q : way) w.add(new BlockPos(p.x(q[0], q[1]), p.F + 1, p.z(q[0], q[1])));
            ways.put(name, w);
            for (int i = 0; i < n; i++) post(way[0][0] + (i & 1) * 2 - 1, 1, way[0][1] + (i >> 1) * 2, i == 0 ? "bearer" : "soldier", "patrol:" + name);
        }

        @Override
        public String id() {
            return id;
        }

        @Override
        public List<Post> posts() {
            return posts;
        }

        @Override
        public int radius(Post post) {
            String g = post.group();
            return g.startsWith("patrol") ? 400 : g.equals("wall") ? 30 : g.equals("den") ? 14 : g.equals("forge") ? 40 : 34;
        }

        @Override
        public boolean replaced(ServerLevel level, Post post, long fellAt, int falls) {
            if (level.getGameTime() - fellAt < (long) REPLACED * Math.min(falls, 5)) return false;
            for (ServerPlayer pl : players) if (pl.distanceToSqr(post.pos().getX(), post.pos().getY(), post.pos().getZ()) < 48 * 48) return false;
            return true;
        }

        @Override
        public @Nullable Mob muster(ServerLevel level, Post post) {
            BlockPos at = spot(level, post.pos(), post.group().equals("wall") ? 4 : 9);
            return at == null ? null : guard(level, post.kind(), at);
        }
    }

    private KWatch() {
    }

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(KWatch::tick);
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> HOLDS.clear());
        // the guards that were always there: the golems of the city, and the brutes of the throne hall, who used to attack everybody
        ServerEntityEvents.ENTITY_LOAD.register((e, level) -> {
            if (!(e instanceof PiglinBrute) && !(e instanceof IronGolem) || !e.hasCustomName() || !TerrainDiffusionConfig.kingdomGuards()) return;
            String name = e.getCustomName().getString();
            if ((name.equals("Royal Guard") || name.equals("City Guard")) && Side.of(e) == null) e.addTag(Side.KINGDOM.tag);
        });
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((e, source, amount) -> {
            if (source.getEntity() instanceof ServerPlayer pl && !pl.hasInfiniteMaterials() && amount > 0 && e != pl && e.level() instanceof ServerLevel level && !Side.wanted(pl)
                    && (Side.of(e) == Side.KINGDOM || e instanceof AbstractVillager && KDeeds.planAt(level, e.blockPosition()) != null)) provoke(level, pl, "You attacked the kingdom's people.");
            return true;
        });
        ServerLivingEntityEvents.AFTER_DEATH.register((e, source) -> {
            if (e instanceof ServerPlayer pl) Side.forgive(pl);
        });
        UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
            if (!(level instanceof ServerLevel server) || !(player instanceof ServerPlayer pl) || pl.isSpectator() || pl.hasInfiniteMaterials() || Side.wanted(pl) || hit.getBlockPos().getY() > GPlan.SEA) return InteractionResult.PASS;
            // only what nobody has opened before; a player's own chests are nobody's business
            if (!(server.getBlockEntity(hit.getBlockPos()) instanceof RandomizableContainerBlockEntity box) || box.getLootTable() == null || KFallen.crowned(pl) || KDeeds.planAt(server, hit.getBlockPos()) == null) return InteractionResult.PASS;
            for (Mob m : server.getEntitiesOfClass(Mob.class, pl.getBoundingBox().inflate(12), m -> Side.of(m) == Side.KINGDOM && m.isAlive())) if (m.hasLineOfSight(pl)) {
                provoke(server, pl, "A guard saw you rob the kingdom.");
                break;
            }
            return InteractionResult.PASS;
        });
    }

    /** A player is after the kingdom's people: the bell rings, and every guard near enough comes. */
    private static void provoke(ServerLevel level, ServerPlayer pl, String why) {
        if (!TerrainDiffusionConfig.kingdomGuards()) return;
        Side.want(pl, level.getGameTime() + WANTED);
        pl.sendSystemMessage(Component.literal(why + " ").withStyle(ChatFormatting.RED).append(Component.literal("The guards are after you for five minutes.").withStyle(ChatFormatting.GRAY)));
        for (int i = 0; i < 3; i++) level.playSound(null, pl.blockPosition().offset(i * 6 - 6, 4, 6 - i * 6), SoundEvents.BELL_BLOCK, SoundSource.BLOCKS, 3f, 0.6f + 0.1f * i);
        for (Mob m : level.getEntitiesOfClass(Mob.class, new AABB(pl.blockPosition()).inflate(ALARM, 16, ALARM), m -> Side.of(m) == Side.KINGDOM)) if (m.getTarget() == null) m.setTarget(pl);
    }

    private static void tick(MinecraftServer server) {
        if (server.getTickCount() % 20 != 13 || !TerrainDiffusionConfig.kingdomGuards()) return;
        ServerLevel level = server.overworld();
        Map<String, List<ServerPlayer>> near = new HashMap<>();
        for (ServerPlayer pl : level.players()) {
            if (pl.isSpectator() || pl.getBlockY() > GPlan.SEA) continue;
            GPlan p = KDeeds.planAt(level, pl.blockPosition());
            if (p == null) continue;
            String id = "kingdom/" + p.cx + "_" + p.cz;
            HOLDS.computeIfAbsent(id, k -> new Hold(p));
            near.computeIfAbsent(id, k -> new ArrayList<>()).add(pl);
            if (!Side.wanted(pl) && !pl.hasInfiniteMaterials() && server.getTickCount() / 20 % 2 == 0) vault(level, p, pl);
        }
        near.forEach((id, players) -> {
            Hold h = HOLDS.get(id);
            h.players = players;
            Garrison.tend(level, h, players);
            patrols(level, h);
        });
    }

    /** Somebody in the royal vault without a key of his own broke in. */
    private static void vault(ServerLevel level, GPlan p, ServerPlayer pl) {
        BlockPos pos = pl.blockPosition();
        if (pos.getY() >= p.F || Math.abs(pos.getX() - p.cx) > 31 || Math.abs(pos.getZ() - p.cz) > 10 || KFallen.crowned(pl)) return;
        Structure s = level.registryAccess().lookupOrThrow(Registries.STRUCTURE).getValue(Identifier.fromNamespaceAndPath(TerrainDiffusionMc.MOD_ID, "underkingdom"));
        StructureStart start = s == null ? null : McCompat.structureWithPieceAt(level.structureManager(), pos, s);
        if (start == null || !start.isValid() || !(start.getPieces().getFirst() instanceof KPiece piece) || !"vault".equals(KDeeds.indoors(piece.plan(), pos))) return;
        for (ItemStack i : pl.getInventory()) if (KVault.isKey(i)) return;
        provoke(level, pl, "You broke into the royal vault.");
    }

    private static void patrols(ServerLevel level, Hold h) {
        Garrison.Roll roll = Garrison.roll(level, h.id);
        h.ways.forEach((name, way) -> {
            Mob lead = null;
            int step = h.at.getOrDefault(name, 1), n = 0;
            for (Post q : h.posts) {
                if (!q.group().equals("patrol:" + name)) continue;
                Mob m = roll.mob(q.index());
                if (m == null || m.getTarget() != null) continue;
                BlockPos to = way.get(step);
                if (lead == null) {
                    lead = m;
                    if (m.distanceToSqr(to.getX(), m.getY(), to.getZ()) < 25) h.at.put(name, (step + 1) % way.size());
                    if (m.getNavigation().isDone()) {
                        // in stretches: a long way at once is more than a mob can find
                        double d = Math.sqrt(m.distanceToSqr(to.getX(), m.getY(), to.getZ())), k = Math.min(1, 18 / Math.max(1, d));
                        m.getNavigation().moveTo(m.getX() + (to.getX() + 0.5 - m.getX()) * k, to.getY(), m.getZ() + (to.getZ() + 0.5 - m.getZ()) * k, 0.75);
                    }
                } else if (m.distanceToSqr(lead) > 9 + 4 * n) m.getNavigation().moveTo(lead, 0.95);
                n++;
            }
        });
    }

    /** A place to stand near a point, looking outward ring by ring and a few blocks up and down. */
    static @Nullable BlockPos spot(ServerLevel level, BlockPos near, int reach) {
        BlockPos.MutableBlockPos q = new BlockPos.MutableBlockPos();
        for (int r = 0; r <= reach; r++) for (int x = -r; x <= r; x++) for (int z = -r; z <= r; z++) {
            if (Math.max(Math.abs(x), Math.abs(z)) != r || !level.isLoaded(q.set(near.getX() + x, near.getY(), near.getZ() + z))) continue;
            for (int k = 0; k <= 8; k++) {
                int y = near.getY() + (k % 2 == 0 ? -k / 2 : (k + 1) / 2);
                BlockState below = level.getBlockState(q.set(near.getX() + x, y - 1, near.getZ() + z));
                if (!below.isFaceSturdy(level, q, Direction.UP)) continue;
                boolean free = true;
                for (int a = -1; a <= 1 && free; a++) for (int b = -1; b <= 1 && free; b++) for (int c = 0; c < 3 && free; c++) {
                    if (c == 2 && (a != 0 || b != 0)) continue;
                    BlockState s = level.getBlockState(q.set(near.getX() + x + a, y + c, near.getZ() + z + b));
                    free = s.getCollisionShape(level, q).isEmpty() && s.getFluidState().isEmpty();
                }
                if (free) return new BlockPos(near.getX() + x, y, near.getZ() + z);
            }
        }
        return null;
    }

    private static @Nullable Mob guard(ServerLevel level, String kind, BlockPos at) {
        switch (kind) {
            case "warden" -> {
                Mob m = Troops.make(level, EntityTypes.IRON_GOLEM, at, Side.KINGDOM);
                if (m == null) return null;
                Troops.strength(m, 160, 15, 1);
                Troops.set(m, Attributes.KNOCKBACK_RESISTANCE, 1);
                Troops.set(m, Attributes.SCALE, 1.1);
                return named(m, "Gate Warden");
            }
            case "archer" -> {
                Mob m = Troops.make(level, EntityTypes.SKELETON, at, Side.KINGDOM);
                if (m == null) return null;
                Troops.strength(m, 34, 4, 1);
                Troops.dress(m, Troops.gear(Items.BOW), Troops.gear(Items.COPPER_HELMET), Troops.dyed(Items.LEATHER_CHESTPLATE, TEAL), Troops.dyed(Items.LEATHER_LEGGINGS, BLACK), Troops.dyed(Items.LEATHER_BOOTS, BLACK));
                return named(m, "Wall Archer");
            }
            case "assassin" -> {
                Mob m = Troops.make(level, EntityTypes.STRAY, at, Side.KINGDOM);
                if (m == null) return null;
                Troops.strength(m, 24, 9, 1.45);
                Troops.dress(m, Troops.gear(Items.IRON_SWORD), Troops.dyed(Items.LEATHER_HELMET, BLACK), Troops.dyed(Items.LEATHER_CHESTPLATE, BLACK), Troops.dyed(Items.LEATHER_LEGGINGS, BLACK), Troops.dyed(Items.LEATHER_BOOTS, BLACK));
                return named(m, "Assassin");
            }
            default -> {
                boolean captain = kind.equals("captain"), forge = kind.equals("forge"), bearer = kind.equals("bearer");
                Mob m = Troops.make(level, EntityTypes.WITHER_SKELETON, at, Side.KINGDOM);
                if (m == null) return null;
                Troops.strength(m, captain ? 110 : forge ? 60 : 44, captain ? 10 : 6, captain ? 1.15 : 1.05);
                ItemStack hand = Troops.gear(captain ? Items.DIAMOND_SWORD : forge ? Items.GOLDEN_AXE : bearer ? Items.IRON_SWORD : level.getRandom().nextBoolean() ? Items.IRON_SPEAR : Items.IRON_SWORD);
                Troops.dress(m, hand, Troops.gear(forge || captain ? Items.GOLDEN_HELMET : Items.COPPER_HELMET), forge ? Troops.gear(Items.GOLDEN_CHESTPLATE) : captain ? Troops.gear(Items.DIAMOND_CHESTPLATE) : Troops.gear(Items.COPPER_CHESTPLATE),
                        forge ? Troops.gear(Items.COPPER_LEGGINGS) : Troops.dyed(Items.LEATHER_LEGGINGS, captain ? GOLD : TEAL), Troops.dyed(Items.LEATHER_BOOTS, BLACK));
                if (bearer) Troops.wear(m, net.minecraft.world.entity.EquipmentSlot.OFFHAND, KBlocks.state("cyan_banner[rotation=0]").getBlock().asItem().getDefaultInstance());
                if (captain) Troops.set(m, Attributes.SCALE, 1.15);
                return named(m, captain ? "Captain of the Base" : forge ? "Forge Guard" : bearer ? "Banner Bearer" : "Soldier of the Realm");
            }
        }
    }

    private static Mob named(Mob m, String name) {
        m.setCustomName(Component.literal(name));
        return m;
    }
}
