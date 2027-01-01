package com.github.xandergos.terraindiffusionmc.ironspire;

import com.github.xandergos.terraindiffusionmc.TerrainDiffusionMc;
import com.github.xandergos.terraindiffusionmc.garrison.Garrison;
import com.github.xandergos.terraindiffusionmc.garrison.Garrison.Post;
import com.github.xandergos.terraindiffusionmc.garrison.Side;
import com.github.xandergos.terraindiffusionmc.garrison.Troops;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.Container;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * What happens in and around an Ironspire: its army, the grilles between the levels of the tower, the bells that lift
 * people from level to level, horns and patrols outside, and who has conquered it. It looks only at places with a player
 * near them, once a second. Everything a player has achieved is saved and never undone.
 */
public final class SWar {
    static final String PATROL = "ttd_patrol";
    private static final int WARNING = 420, PACKS = 3;
    private static final String[] WINDS = {"north", "north-east", "east", "south-east", "south", "south-west", "west", "north-west"};

    private static final Map<String, SHold> HOLDS = new HashMap<>();
    private static final Set<String> DRAWING = java.util.concurrent.ConcurrentHashMap.newKeySet();
    private static final Map<String, ServerBossEvent> BARS = new HashMap<>();
    private static final Map<String, List<Pack>> PATROLS = new HashMap<>();

    private static final class Pack {
        final List<Mob> riders = new ArrayList<>();
        BlockPos to;
        long next;
    }

    private SWar() {
    }

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(SWar::tick);
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            HOLDS.clear();
            BARS.clear();
            PATROLS.clear();
        });
        // riders are not kept: the ones in a saved chunk are from before
        ServerEntityEvents.ENTITY_LOAD.register((e, level) -> {
            if (e.entityTags().contains(PATROL) && PATROLS.values().stream().flatMap(List::stream).noneMatch(k -> k.riders.contains(e) || k.riders.contains(e.getFirstPassenger()))) STALE.add(e);
        });
        PlayerBlockBreakEvents.BEFORE.register((level, player, pos, state, entity) -> {
            if (player.hasInfiniteMaterials() || !holds(level, pos)) return true;
            player.sendOverlayMessage(Component.literal("The stone of Ironspire does not give way."));
            return false;
        });
        UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
            if (!(level instanceof ServerLevel server) || !(player instanceof ServerPlayer sp) || sp.isSpectator() || level.dimension() != Level.OVERWORLD) return InteractionResult.PASS;
            BlockPos pos = hit.getBlockPos();
            SPlan p = SSites.near(pos.getX(), pos.getZ(), 48);
            if (p == null) return InteractionResult.PASS;
            var state = server.getBlockState(pos);
            if (state.is(Blocks.LEVER)) {
                int u = p.u(pos), y = pos.getY() - p.G, v = p.v(pos);
                if (y == SPlan.DEEP + 2 && v == 3 && u >= 11 && u <= 26) award(sp, "prisoners");
                return InteractionResult.PASS;
            }
            if (!SPlan.tower(p.u(pos), pos.getY() - p.G, p.v(pos))) return InteractionResult.PASS;
            if (state.is(Blocks.BELL)) return ring(server, sp, p, pos);
            int l = SPlan.level(pos.getY() - p.G);
            if (l < 0 || l >= SPlan.LEVELS || sp.hasInfiniteMaterials() || !(server.getBlockEntity(pos) instanceof Container)) return InteractionResult.PASS;
            SHold h = hold(p);
            if (h == null || (cleared(server, h) >> l & 1) != 0) return InteractionResult.PASS;
            sp.sendOverlayMessage(Component.literal("Not while the guards of this level stand."));
            return InteractionResult.FAIL;
        });
    }

    private static final List<Entity> STALE = new ArrayList<>();

    // ---- what is saved ----

    private static Garrison.Roll roll(ServerLevel level, SPlan p) {
        return Garrison.roll(level, "ironspire/" + p.id());
    }

    /** One bit per level of the tower. */
    static int cleared(ServerLevel level, SHold h) {
        return roll(level, h.p).notes.getIntOr("cleared", 0);
    }

    static boolean flag(ServerLevel level, SPlan p, String name) {
        return roll(level, p).notes.getBooleanOr(name, false);
    }

    private static void note(ServerLevel level, SPlan p, String name) {
        roll(level, p).notes.putBoolean(name, true);
        Garrison.changed(level);
    }

    /** Whether nobody may break or move this block: the tower until it is conquered, the treasury always. */
    public static boolean holds(Level level, BlockPos pos) {
        if (!(level instanceof ServerLevel server) || level.dimension() != Level.OVERWORLD) return false;
        SPlan p = SSites.near(pos.getX(), pos.getZ(), 48);
        if (p == null) return false;
        int u = p.u(pos), y = pos.getY() - p.G, v = p.v(pos);
        int[] t = SDeep.TREASURY;
        if (u >= t[0] - 3 && u <= t[2] + 3 && v >= t[1] - 3 && v <= t[3] + 3 && y >= SPlan.DEEP - 3 && y <= SPlan.DEEP + 10) return true;
        return y >= 1 && y <= SPlan.TOP && Math.abs(u) <= 22 && Math.abs(v) <= 22 && !flag(server, p, "conquered");
    }

    /** The garrison, or null while the building is still being drawn in the background. */
    static SHold hold(SPlan p) {
        SHold h = HOLDS.get(p.id());
        if (h != null) return h;
        SBuilt b = SBuilt.ready(p);
        if (b != null) {
            HOLDS.put(p.id(), h = new SHold(p, b.beings));
            return h;
        }
        if (DRAWING.add(p.id())) SSites.later(() -> {
            try {
                KEEP.put(p.id(), SBuilt.get(p));
            } finally {
                DRAWING.remove(p.id());
            }
        });
        SBuilt kept = KEEP.remove(p.id());
        if (kept == null) return null;
        HOLDS.put(p.id(), h = new SHold(p, kept.beings));
        return h;
    }

    private static final Map<String, SBuilt> KEEP = new java.util.concurrent.ConcurrentHashMap<>();

    // ---- once a second ----

    private static void tick(MinecraftServer server) {
        if (!STALE.isEmpty()) {
            STALE.forEach(Entity::discard);
            STALE.clear();
        }
        SSorcerer.tick(server);
        if (server.getTickCount() % 20 != 7) return;
        ServerLevel level = server.overworld();
        SKeys.owed(server);
        Map<String, List<ServerPlayer>> near = new HashMap<>();
        Map<String, SPlan> plans = new HashMap<>();
        for (ServerPlayer pl : level.players()) {
            SPlan p = pl.isSpectator() ? null : SSites.near(pl.getX(), pl.getZ(), WARNING);
            if (p == null) continue;
            plans.put(p.id(), p);
            near.computeIfAbsent(p.id(), k -> new ArrayList<>()).add(pl);
        }
        BARS.entrySet().removeIf(e -> {
            if (near.containsKey(e.getKey())) return false;
            e.getValue().removeAllPlayers();
            return true;
        });
        PATROLS.entrySet().removeIf(e -> {
            if (near.containsKey(e.getKey())) return false;
            e.getValue().forEach(SWar::dismiss);
            return true;
        });
        plans.forEach((id, p) -> {
            SHold h = hold(p);
            if (h != null) tend(level, h, near.get(id));
        });
    }

    private static void tend(ServerLevel level, SHold h, List<ServerPlayer> players) {
        SPlan p = h.p;
        Garrison.Roll roll = roll(level, p);
        Garrison.tend(level, h, players);
        boolean conquered = flag(level, p, "conquered"), armyDone = flag(level, p, "army");
        int cleared = cleared(level, h);
        for (int l = 0; l < SPlan.LEVELS; l++) {
            if ((cleared >> l & 1) == 0 && h.left(roll, h.levels.get(l)) == 0) {
                cleared |= 1 << l;
                roll.notes.putInt("cleared", cleared);
                Garrison.changed(level);
                clear(level, p, l, players);
            }
            // the one below the platform opens only for the last part of the fight
            boolean open = (cleared >> l & 1) != 0 && (l < SPlan.LEVELS - 1 || flag(level, p, "sorcerer") || SSorcerer.onPlatform(p));
            grille(level, p, l, open);
        }
        int left = h.left(roll, h.army);
        if (left == 0 && !armyDone) {
            armyDone = true;
            note(level, p, "army");
            for (ServerPlayer pl : players) award(pl, "army");
            say(players, "The army of Ironspire is no more." + (flag(level, p, "sorcerer") ? "" : " Only the White Sorcerer is left."), ChatFormatting.GOLD);
        }
        if (armyDone && !conquered && flag(level, p, "sorcerer")) {
            conquered = true;
            note(level, p, "conquered");
            for (ServerPlayer pl : players) {
                award(pl, "conquered");
                level.playSound(null, pl.blockPosition(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 1f, 1f);
            }
            say(players, "Ironspire is conquered. The tower is yours.", ChatFormatting.GOLD);
        }
        bar(level, h, roll, players, left, armyDone);
        for (ServerPlayer pl : players) around(level, p, pl, conquered);
        works(level, p, players);
        patrols(level, p, players, conquered);
        SKeys.watch(level, p);
        if (!flag(level, p, "sorcerer") && cleared == (1 << SPlan.LEVELS) - 1) SSorcerer.offer(level, p, players);
    }

    static void fell(ServerLevel level, SHold h, Post post) {
        if (!post.group().startsWith("L")) return;
        int l = Integer.parseInt(post.group().substring(1)), left = h.left(roll(level, h.p), h.levels.get(l));
        for (ServerPlayer pl : level.players()) if (left > 0 && pl.distanceToSqr(Vec3.atCenterOf(post.pos())) < 40 * 40) pl.sendOverlayMessage(Component.literal(left + (left == 1 ? " guard" : " guards") + " left on this level"));
    }

    private static void clear(ServerLevel level, SPlan p, int l, List<ServerPlayer> players) {
        BlockPos at = p.at(2, SPlan.floor(l) + 2, SPlan.WELL_V + 1);
        level.playSound(null, at, SoundEvents.IRON_DOOR_OPEN, SoundSource.BLOCKS, 2f, 0.6f);
        level.playSound(null, at, SoundEvents.BELL_BLOCK, SoundSource.BLOCKS, 2f, 0.8f);
        for (ServerPlayer pl : players) if (pl.distanceToSqr(Vec3.atCenterOf(at)) < 48 * 48)
            pl.sendSystemMessage(Component.literal("Cleared: " + STower.NAMES[l] + ". ").withStyle(ChatFormatting.GOLD)
                    .append(Component.literal(l < SPlan.LEVELS - 1 ? "The chest opens, and so does the way up." : "Something stirs at the throne.").withStyle(ChatFormatting.GRAY)));
    }

    /** Raises or drops the bars over the first step up from a level. */
    static void grille(ServerLevel level, SPlan p, int l, boolean open) {
        int y = SPlan.floor(l);
        BlockPos first = p.at(2, y + 2, SPlan.WELL_V + 1);
        if (!level.isLoaded(first) || level.getBlockState(first).is(Blocks.IRON_BARS) != open) return;
        for (int u = 2; u <= 3; u++) for (int k = 2; k <= 4; k++) level.setBlock(p.at(u, y + k, SPlan.WELL_V + 1), (open ? Blocks.AIR : Blocks.IRON_BARS).defaultBlockState(), 3);
        level.playSound(null, first, open ? SoundEvents.IRON_TRAPDOOR_OPEN : SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 1.5f, 0.5f);
    }

    private static void bar(ServerLevel level, SHold h, Garrison.Roll roll, List<ServerPlayer> players, int left, boolean done) {
        String id = h.p.id();
        ServerBossEvent bar = BARS.get(id);
        if (done || SSorcerer.fighting(h.p)) {
            if (bar != null) bar.removeAllPlayers();
            BARS.remove(id);
            if (done) return;
            return;
        }
        if (bar == null) BARS.put(id, bar = new ServerBossEvent(UUID.randomUUID(), Component.empty(), BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.NOTCHED_10));
        bar.setName(Component.literal("Army of Ironspire: " + left + " left"));
        bar.setProgress(Math.clamp(left / (float) h.army.size(), 0f, 1f));
        for (ServerPlayer pl : players) {
            boolean in = inside(h.p, pl, SPlan.RING_OUT + 24);
            if (in) bar.addPlayer(pl);
            else bar.removePlayer(pl);
        }
        for (ServerPlayer gone : List.copyOf(bar.getPlayers())) if (!players.contains(gone)) bar.removePlayer(gone);
        if (left > 10) return;
        // nobody should have to search for hours for the last of them
        List<Post> rest = new ArrayList<>();
        for (Post q : h.army) if (!roll.dead(q.index())) {
            rest.add(q);
            Mob m = roll.mob(q.index());
            if (m != null) m.addEffect(new MobEffectInstance(MobEffects.GLOWING, 60, 0, false, false));
        }
        if (level.getServer().getTickCount() / 20 % 6 == 0) for (ServerPlayer pl : players) if (inside(h.p, pl, SPlan.RING_OUT + 24)) {
            BlockPos best = null;
            for (Post q : rest) {
                Mob m = roll.mob(q.index());
                BlockPos at = m != null ? m.blockPosition() : q.pos();
                if (best == null || at.distSqr(pl.blockPosition()) < best.distSqr(pl.blockPosition())) best = at;
            }
            if (best == null) continue;
            int dx = best.getX() - pl.getBlockX(), dz = best.getZ() - pl.getBlockZ(), dy = best.getY() - pl.getBlockY();
            String wind = WINDS[Math.floorMod(Math.round((float) (Math.atan2(dx, -dz) / Math.PI * 4)), 8)];
            pl.sendOverlayMessage(Component.literal("The nearest one left: " + (int) Math.hypot(dx, dz) + " blocks " + wind + (dy > 6 ? ", " + dy + " up" : dy < -6 ? ", " + -dy + " down" : "")));
        }
    }

    private static boolean inside(SPlan p, Player pl, double r) {
        return Math.hypot(pl.getX() - p.cx, pl.getZ() - p.cz) <= r;
    }

    /** Horns and drums as a warning outside, and the advancements for coming close and getting in. */
    private static void around(ServerLevel level, SPlan p, ServerPlayer pl, boolean conquered) {
        double dx = p.cx - pl.getX(), dz = p.cz - pl.getZ(), d = Math.hypot(dx, dz);
        if (d < 300) award(pl, "root");
        if (d < SPlan.RING_IN - 2 && pl.getY() > p.G - 50) award(pl, "gate");
        if (conquered || d < SPlan.RING_OUT || pl.getY() < p.G - 30) return;
        long t = level.getGameTime() / 20;
        float loud = (float) (1.1 - 0.85 * (d - SPlan.RING_OUT) / (WARNING - SPlan.RING_OUT));
        BlockPos from = BlockPos.containing(pl.getX() + dx / d * 14, pl.getY() + 3, pl.getZ() + dz / d * 14);
        if (t % 24 == 3) level.playSound(null, from, SoundEvents.RAID_HORN.value(), SoundSource.HOSTILE, 3f * loud, 0.7f);
        if (t % 24 > 5 && t % 24 < 16) {
            level.playSound(null, from, SoundEvents.NOTE_BLOCK_BASEDRUM.value(), SoundSource.HOSTILE, 2.4f * loud, 0.5f);
            if (t % 2 == 0) level.playSound(null, from, SoundEvents.NOTE_BLOCK_DIDGERIDOO.value(), SoundSource.HOSTILE, 1.5f * loud, 0.5f);
        }
    }

    /** Hammering in the caverns, and the vents on the plain in their three colours. */
    private static void works(ServerLevel level, SPlan p, List<ServerPlayer> players) {
        RandomSource rnd = level.getRandom();
        boolean below = false, above = false;
        for (ServerPlayer pl : players) {
            if (!inside(p, pl, SPlan.RING_OUT + 60)) continue;
            below |= pl.getY() < p.G - 4;
            above |= pl.getY() > p.G - 12;
        }
        if (below) for (int k = 0; k < 4; k++) {
            int[] pit = SPlan.PITS[k < 3 ? k & 1 : rnd.nextInt(4)];
            if (rnd.nextInt(3) == 0) continue;
            BlockPos at = p.at(pit[0] + rnd.nextInt(25) - 12, SPlan.DEEP + 2, pit[1] + rnd.nextInt(25) - 12);
            level.playSound(null, at, rnd.nextInt(3) == 0 ? SoundEvents.SMITHING_TABLE_USE : SoundEvents.ANVIL_LAND, SoundSource.BLOCKS, 0.9f, 0.6f + rnd.nextFloat() * 0.5f);
        }
        if (above) for (int[] v : SGrounds.VENTS) {
            BlockPos at = p.at(v[0], 1, v[1]);
            boolean seen = false;
            for (ServerPlayer pl : players) seen |= pl.distanceToSqr(at.getX(), at.getY(), at.getZ()) < 96 * 96;
            if (!seen) continue;
            SimpleParticleType flame = v[2] == 0 ? ParticleTypes.FLAME : v[2] == 1 ? ParticleTypes.SOUL_FIRE_FLAME : ParticleTypes.COPPER_FIRE_FLAME;
            for (ServerPlayer pl : players) if (pl.distanceToSqr(at.getX(), at.getY(), at.getZ()) < 96 * 96)
                level.sendParticles(pl, flame, true, false, at.getX() + 0.5, at.getY() + 1.2, at.getZ() + 0.5, 14, 0.35, 0.9, 0.35, 0.02);
        }
    }

    // ---- riders outside the walls ----

    private static void dismiss(Pack k) {
        for (Mob m : k.riders) {
            Entity horse = m.getVehicle();
            m.discard();
            if (horse != null) horse.discard();
        }
    }

    private static void patrols(ServerLevel level, SPlan p, List<ServerPlayer> players, boolean conquered) {
        List<Pack> packs = PATROLS.computeIfAbsent(p.id(), k -> new ArrayList<>());
        packs.removeIf(k -> {
            k.riders.removeIf(m -> !m.isAlive() || m.isRemoved());
            if (k.riders.isEmpty()) return true;
            Mob lead = k.riders.getFirst();
            boolean far = players.stream().allMatch(pl -> pl.distanceToSqr(lead) > 170 * 170);
            if (!far && !conquered) return false;
            dismiss(k);
            return true;
        });
        if (conquered || level.getDifficulty() == Difficulty.PEACEFUL) return;
        for (Pack k : packs) ride(level, p, k, players);
        if (packs.size() >= PACKS || level.getServer().getTickCount() / 20 % 25 != 0) return;
        List<ServerPlayer> outside = players.stream().filter(pl -> !inside(p, pl, SPlan.RING_OUT + 15) && Math.abs(pl.getY() - p.G) < 90).toList();
        if (outside.isEmpty()) return;
        ServerPlayer pl = outside.get(level.getRandom().nextInt(outside.size()));
        for (int tries = 0; tries < 12; tries++) {
            double a = level.getRandom().nextDouble() * Math.PI * 2, r = 60 + level.getRandom().nextInt(40);
            BlockPos at = ground(level, pl.getX() + Math.cos(a) * r, pl.getZ() + Math.sin(a) * r);
            double d = at == null ? 0 : Math.hypot(at.getX() - p.cx, at.getZ() - p.cz);
            if (at == null || d < SPlan.RING_OUT + 25 || d > 330) continue;
            Pack k = new Pack();
            int n = 4 + level.getRandom().nextInt(3);
            packs.add(k);
            for (int i = 0; i < n; i++) {
                BlockPos q = ground(level, at.getX() + level.getRandom().nextInt(9) - 4, at.getZ() + level.getRandom().nextInt(9) - 4);
                if (q != null) rider(level, q, k);
            }
            if (k.riders.isEmpty()) packs.remove(k);
            return;
        }
    }

    /** Dry, open ground at a place, or null. */
    private static BlockPos ground(ServerLevel level, double x, double z) {
        BlockPos at = BlockPos.containing(x, 0, z);
        if (!level.isPositionEntityTicking(at)) return null;
        at = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at);
        return level.getFluidState(at.below()).isEmpty() && level.noCollision(EntityTypes.ZOMBIE_HORSE.getDimensions().makeBoundingBox(Vec3.atBottomCenterOf(at))) ? at : null;
    }

    private static void rider(ServerLevel level, BlockPos at, Pack k) {
        Mob horse = SHold.horse(level, at), m = SHold.soldier(level, "foot", at, 1.1);
        if (horse == null || m == null) return;
        Troops.wear(m, net.minecraft.world.entity.EquipmentSlot.MAINHAND, Troops.gear(Items.IRON_SPEAR));
        Troops.set(m, Attributes.FOLLOW_RANGE, 72);
        Troops.set(horse, Attributes.MAX_HEALTH, 50);
        horse.setHealth(50);
        for (Mob e : List.of(horse, m)) {
            e.addTag(PATROL);
            e.setPersistenceRequired();
        }
        k.riders.add(m);
        m.startRiding(horse, true, false);
        level.addFreshEntityWithPassengers(horse);
    }

    private static void ride(ServerLevel level, SPlan p, Pack k, List<ServerPlayer> players) {
        Mob lead = k.riders.getFirst();
        ServerPlayer prey = null;
        for (ServerPlayer pl : players) {
            if (!pl.isAlive() || pl.hasInfiniteMaterials() || pl.distanceToSqr(lead) > 80 * 80 || prey != null && pl.distanceToSqr(lead) > prey.distanceToSqr(lead)) continue;
            if (pl.distanceToSqr(lead) < 24 * 24 || lead.hasLineOfSight(pl) || lead.getTarget() == pl) prey = pl;
        }
        long now = level.getGameTime();
        if (prey != null) {
            if (lead.getTarget() == null) level.playSound(null, lead.blockPosition(), SoundEvents.RAID_HORN.value(), SoundSource.HOSTILE, 1.2f, 1.3f);
            for (Mob m : k.riders) if (m.getTarget() == null || !m.getTarget().isAlive()) m.setTarget(prey);
            k.to = null;
            return;
        }
        if (k.to == null || now > k.next || lead.blockPosition().closerThan(k.to, 8)) {
            k.next = now + 600;
            k.to = null;
            for (int i = 0; i < 6 && k.to == null; i++) {
                double a = Math.atan2(lead.getZ() - p.cz, lead.getX() - p.cx) + (level.getRandom().nextDouble() - 0.5) * 0.7, r = SPlan.RING_OUT + 35 + level.getRandom().nextInt(120);
                k.to = ground(level, p.cx + Math.cos(a) * r, p.cz + Math.sin(a) * r);
            }
        }
        if (k.to == null) return;
        for (int i = 0; i < k.riders.size(); i++) {
            Mob m = k.riders.get(i);
            BlockPos to = i == 0 ? k.to : lead.blockPosition();
            if (i > 0 && m.distanceToSqr(lead) < 36) continue;
            m.getNavigation().moveTo(to.getX() + 0.5, to.getY(), to.getZ() + 0.5, i == 0 ? 0.8 : 1.1);
        }
    }

    // ---- bells ----

    /** A bell lifts whoever rings it: up one level, or down when sneaking, as far as the levels are cleared. */
    private static InteractionResult ring(ServerLevel level, ServerPlayer pl, SPlan p, BlockPos pos) {
        int l = SPlan.level(pos.getY() - p.G);
        SHold h = hold(p);
        if (l < 0 || h == null) return InteractionResult.PASS;
        boolean down = pl.isShiftKeyDown(), free = flag(level, p, "conquered"), won = flag(level, p, "sorcerer");
        int cleared = cleared(level, h);
        int to = l == SPlan.LEVELS ? down ? l - 1 : 0 : down ? l == 0 && free ? SPlan.LEVELS : l - 1 : l + 1;
        level.playSound(null, pos, SoundEvents.BELL_BLOCK, SoundSource.BLOCKS, 1f, down ? 0.8f : 1.2f);
        if (to < 0) {
            pl.sendOverlayMessage(Component.literal("This is the lowest bell. Once Ironspire is conquered it also leads to the platform."));
            return InteractionResult.SUCCESS;
        }
        if (!pl.hasInfiniteMaterials() && (to > l && l < SPlan.LEVELS && (cleared >> l & 1) == 0 || to == SPlan.LEVELS && !won || l == SPlan.LEVELS && !won)) {
            pl.sendOverlayMessage(Component.literal(to == SPlan.LEVELS || l == SPlan.LEVELS ? "The bell stays silent while the White Sorcerer lives." : "The bell stays silent while the guards of this level stand."));
            return InteractionResult.SUCCESS;
        }
        BlockPos at = to == SPlan.LEVELS ? p.at(7, SPlan.PLATFORM + 1, 2) : p.at(2, SPlan.floor(to) + 1, -1);
        level.playSound(null, pl.blockPosition(), SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 1f, 0.7f);
        pl.teleportTo(level, at.getX() + 0.5, at.getY(), at.getZ() + 0.5, Set.of(), pl.getYRot(), pl.getXRot(), true);
        level.playSound(null, at, SoundEvents.BELL_BLOCK, SoundSource.BLOCKS, 1f, 1f);
        pl.sendOverlayMessage(Component.literal(to == SPlan.LEVELS ? "The platform" : STower.NAMES[to]));
        return InteractionResult.SUCCESS;
    }

    // ---- messages ----

    static void say(List<ServerPlayer> players, String text, ChatFormatting colour) {
        for (ServerPlayer pl : players) pl.sendSystemMessage(Component.literal(text).withStyle(colour));
    }

    static void award(ServerPlayer player, String id) {
        AdvancementHolder a = player.level().getServer().getAdvancements().get(Identifier.fromNamespaceAndPath(TerrainDiffusionMc.MOD_ID, "ironspire/" + id));
        if (a != null) player.getAdvancements().award(a, "done");
    }

    /** What the sorcerer's fight tells when he falls. */
    static void sorcererFell(ServerLevel level, SPlan p) {
        note(level, p, "sorcerer");
    }

    static LivingEntity nearestPrey(Entity from, List<ServerPlayer> players) {
        ServerPlayer best = null;
        for (ServerPlayer pl : players) if (best == null || pl.distanceToSqr(from) < best.distanceToSqr(from)) best = pl;
        return best;
    }

    static boolean friendly(Entity e) {
        return Side.of(e) == Side.SPIRE;
    }
}
