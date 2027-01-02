package com.github.xandergos.terraindiffusionmc.ironspire;

import com.github.xandergos.terraindiffusionmc.garrison.Garrison;
import com.github.xandergos.terraindiffusionmc.garrison.Side;
import com.github.xandergos.terraindiffusionmc.garrison.Troops;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * The packs that ride round an Ironspire, and how they hunt. A pack that notices somebody blows its horn, charges two
 * seconds later and does not let go: some come straight on, others swing out to both sides, the archers hang back. Other
 * packs answer the horn. Fire, deep water, steep rock and closed doors hold them off, but they wait. Whoever outruns them
 * or logs off is found again. It ends when the pack is dead or its prey is, or when Ironspire has fallen.
 */
final class SHunt {
    private static final String TAG = "ttd_patrol", NOTES = "ironspire_hunts";
    /** How far from the wall they ride, how many at once in all and near one player by day and by night. */
    private static final int OUT = 500, PACKS = 12, DAY = 3, NIGHT = 4;
    private static final int SEE_DAY = 80, SEE_NIGHT = 120, SCENT = 24, NOISE = 50, CALL = 200, JOIN = 3;
    /** Ticks from the horn to the charge, and to the answer of the others. */
    private static final int CHARGE = 40, ANSWER = 200;
    /** More packs than this are never after the same player. */
    private static final int MOST = 4;
    /** Farther behind than this they have lost sight of their prey and have to catch up. */
    private static final int LOST = 130;

    private static final class Pack {
        final String spire;
        final List<Mob> riders = new ArrayList<>();
        final Map<Mob, Integer> role = new HashMap<>();
        /** Whose horse is whose, for those who have not left it for good. */
        final Map<Mob, Mob> horses = new HashMap<>();
        int size;
        BlockPos to;
        long next;
        /** Who they are after, since when, and until when they only sound the horn. */
        UUID prey;
        long since;
        boolean answered, fetched;
        /** How long their prey has been out of reach. */
        int held;

        Pack(String spire) {
            this.spire = spire;
        }
    }

    /** A hunt whose riders are out of the world: lost behind, or their prey is asleep or offline. */
    private record Trail(UUID prey, String spire, int riders, long again) {
    }

    private static final List<Pack> ALL = new ArrayList<>();
    private static final List<Trail> TRAILS = new ArrayList<>();
    private static boolean loaded;
    private static final Map<UUID, Long> LOUD = new HashMap<>();
    private static final Map<UUID, ArrayDeque<Vec3>> STEPS = new HashMap<>();
    private static final Set<Entity> STALE = new HashSet<>();

    private SHunt() {
    }

    static void register() {
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            for (Pack k : ALL) if (k.prey != null) TRAILS.add(new Trail(k.prey, k.spire, k.riders.size(), 0));
            if (loaded) save(server.overworld());
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            ALL.clear();
            TRAILS.clear();
            LOUD.clear();
            STEPS.clear();
            STALE.clear();
            loaded = false;
        });
        // riders are not kept: the ones in a saved chunk are from before
        ServerEntityEvents.ENTITY_LOAD.register((e, level) -> {
            if (e.entityTags().contains(TAG) && ALL.stream().noneMatch(k -> k.riders.contains(e) || k.riders.contains(e.getFirstPassenger()))) STALE.add(e);
        });
        PlayerBlockBreakEvents.AFTER.register((level, player, pos, state, entity) -> {
            if (!level.isClientSide()) LOUD.put(player.getUUID(), level.getGameTime());
        });
        AttackEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
            if (!level.isClientSide()) LOUD.put(player.getUUID(), level.getGameTime());
            return InteractionResult.PASS;
        });
    }

    // ---- what is saved: who is hunted ----

    private static void load(ServerLevel level) {
        loaded = true;
        CompoundTag notes = Garrison.roll(level, NOTES).notes;
        for (String k : notes.keySet()) {
            CompoundTag t = notes.getCompoundOrEmpty(k);
            try {
                TRAILS.add(new Trail(UUID.fromString(t.getStringOr("prey", "")), t.getStringOr("spire", ""), t.getIntOr("riders", 6), 0));
            } catch (IllegalArgumentException e) {
                // not a hunt
            }
        }
    }

    private static void save(ServerLevel level) {
        CompoundTag notes = Garrison.roll(level, NOTES).notes;
        for (String k : List.copyOf(notes.keySet())) notes.remove(k);
        int i = 0;
        for (Trail t : TRAILS) {
            CompoundTag c = new CompoundTag();
            c.putString("prey", t.prey.toString());
            c.putString("spire", t.spire);
            c.putInt("riders", t.riders);
            notes.put("hunt" + i++, c);
        }
        Garrison.changed(level);
    }

    // ---- once a second ----

    static void tick(ServerLevel level) {
        if (!STALE.isEmpty()) {
            STALE.forEach(Entity::discard);
            STALE.clear();
        }
        if (!loaded) load(level);
        // whoever gets into the saddle of a dead rider's horse keeps it
        for (ServerPlayer pl : level.players()) if (pl.getVehicle() != null) pl.getVehicle().removeTag(TAG);
        boolean peaceful = level.getDifficulty() == Difficulty.PEACEFUL;
        steps(level);
        ALL.removeIf(k -> {
            k.riders.removeIf(m -> !m.isAlive() || m.isRemoved());
            k.horses.entrySet().removeIf(e -> !k.riders.contains(e.getKey()) || !e.getValue().isAlive() || e.getValue().isRemoved());
            // a comrade's spear lifts them out of the saddle now and then
            k.horses.forEach((m, h) -> {
                if (!m.isPassenger() && !h.isVehicle() && m.distanceToSqr(h) < 100) m.startRiding(h, true, false);
            });
            if (k.riders.isEmpty()) return true;
            SPlan p = plan(level, k.spire);
            if (!peaceful && p != null) return false;
            dismiss(k);
            return true;
        });
        if (peaceful) return;
        for (Pack k : List.copyOf(ALL)) {
            if (k.prey == null) patrol(level, k);
            else hunt(level, k);
        }
        trails(level);
        if (level.getServer().getTickCount() / 20 % 9 == 0) muster(level);
    }

    /** The Ironspire of a pack while it still stands, or null. */
    private static SPlan plan(ServerLevel level, String id) {
        int cut = id.indexOf('_');
        if (cut < 0) return null;
        SPlan p = SSites.near(Integer.parseInt(id.substring(0, cut)), Integer.parseInt(id.substring(cut + 1)), 8);
        return p == null || SWar.flag(level, p, "conquered") ? null : p;
    }

    private static void dismiss(Pack k) {
        for (Mob m : k.riders) {
            Entity horse = m.getVehicle();
            m.discard();
            if (horse != null) horse.discard();
        }
        k.riders.clear();
    }

    private static boolean fair(ServerPlayer pl) {
        return pl.isAlive() && !pl.isSpectator() && !pl.hasInfiniteMaterials();
    }

    /** Where everybody was in the last three minutes. */
    private static void steps(ServerLevel level) {
        if (level.getServer().getTickCount() / 20 % 5 != 0) return;
        STEPS.keySet().removeIf(id -> level.getPlayerByUUID(id) == null);
        for (ServerPlayer pl : level.players()) {
            if (SSites.near(pl.getX(), pl.getZ(), SPlan.RING_OUT + OUT + 100) == null) {
                STEPS.remove(pl.getUUID());
                continue;
            }
            ArrayDeque<Vec3> q = STEPS.computeIfAbsent(pl.getUUID(), id -> new ArrayDeque<>());
            q.addLast(pl.position());
            if (q.size() > 36) q.removeFirst();
        }
    }

    // ---- riding round ----

    /** New packs ride up where players are outside the walls. */
    private static void muster(ServerLevel level) {
        if (ALL.size() >= PACKS) return;
        boolean dark = level.isDarkOutside();
        for (ServerPlayer pl : level.players()) {
            if (!fair(pl)) continue;
            SPlan p = SSites.near(pl.getX(), pl.getZ(), SPlan.RING_OUT + OUT);
            if (p == null || SWar.flag(level, p, "conquered")) continue;
            double d = Math.hypot(pl.getX() - p.cx, pl.getZ() - p.cz);
            if (d < p.ringOut() + 15 || d > p.ringOut() + OUT || Math.abs(pl.getY() - p.G) > 120) continue;
            long near = ALL.stream().filter(k -> k.riders.getFirst().distanceToSqr(pl) < 220 * 220).count();
            if (near >= (dark ? NIGHT : DAY)) continue;
            for (int tries = 0; tries < 12; tries++) {
                double a = level.getRandom().nextDouble() * Math.PI * 2, r = 85 + level.getRandom().nextInt(45);
                BlockPos at = ground(level, pl.getX() + Math.cos(a) * r, pl.getZ() + Math.sin(a) * r);
                if (at == null) continue;
                double e = Math.hypot(at.getX() - p.cx, at.getZ() - p.cz);
                if (e < p.ringOut() + 25 || e > p.ringOut() + OUT) continue;
                raise(level, p.id(), at, 6 + level.getRandom().nextInt(3));
                return;
            }
        }
    }

    private static Pack raise(ServerLevel level, String spire, BlockPos at, int n) {
        Pack k = new Pack(spire);
        k.size = n;
        ALL.add(k);
        for (int i = 0; i < n; i++) {
            BlockPos q = ground(level, at.getX() + level.getRandom().nextInt(11) - 5, at.getZ() + level.getRandom().nextInt(11) - 5);
            rider(level, q == null ? at : q, k, i);
        }
        if (k.riders.isEmpty()) {
            ALL.remove(k);
            return null;
        }
        return k;
    }

    /** Dry, open ground at a place, or null. */
    private static BlockPos ground(ServerLevel level, double x, double z) {
        BlockPos at = BlockPos.containing(x, 0, z);
        if (!level.isPositionEntityTicking(at)) return null;
        at = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at);
        return level.getFluidState(at.below()).isEmpty() && level.noCollision(EntityTypes.ZOMBIE_HORSE.getDimensions().makeBoundingBox(Vec3.atBottomCenterOf(at))) ? at : null;
    }

    /** Roles: 0 straight on, with spears; 1 and 2 round the left and the right, with swords; 3 archers. */
    private static void rider(ServerLevel level, BlockPos at, Pack k, int i) {
        int role = i % 4 == 0 ? 0 : i % 4 == 3 ? 3 : i % 4;
        Mob horse = SHold.horse(level, at), m = SHold.soldier(level, role == 3 ? "archer" : "foot", at, 1.1);
        if (horse == null || m == null) return;
        if (role != 3) Troops.wear(m, EquipmentSlot.MAINHAND, Troops.gear(role == 0 ? Items.IRON_SPEAR : Items.IRON_SWORD));
        Troops.set(m, Attributes.FOLLOW_RANGE, 72);
        Troops.set(horse, Attributes.MAX_HEALTH, 50);
        horse.setHealth(50);
        // one that nobody has tamed throws its rider off
        if (horse instanceof AbstractHorse h) h.setTamed(true);
        for (Mob e : List.of(horse, m)) {
            e.addTag(TAG);
            e.setPersistenceRequired();
        }
        k.riders.add(m);
        k.role.put(m, role);
        k.horses.put(m, horse);
        m.startRiding(horse, true, false);
        level.addFreshEntityWithPassengers(horse);
    }

    private static void patrol(ServerLevel level, Pack k) {
        SPlan p = plan(level, k.spire);
        Mob lead = k.riders.getFirst();
        ServerPlayer seen = null;
        boolean company = false;
        for (ServerPlayer pl : level.players()) {
            company |= pl.distanceToSqr(lead) < 230 * 230;
            if (fair(pl) && (seen == null || pl.distanceToSqr(lead) < seen.distanceToSqr(lead)) && notices(level, k, pl)) seen = pl;
        }
        if (!company) {
            dismiss(k);
            ALL.remove(k);
            return;
        }
        // somebody who strikes at one of them has been noticed
        for (Mob m : k.riders) if (seen == null && m.getLastHurtByMob() instanceof ServerPlayer pl && fair(pl)) seen = pl;
        if (seen != null && hunters(seen) < MOST) {
            alarm(level, k, seen);
            return;
        }
        long now = level.getGameTime();
        if (k.to == null || now > k.next || lead.blockPosition().closerThan(k.to, 9)) {
            k.next = now + 700;
            k.to = null;
            for (int i = 0; i < 8 && k.to == null; i++) {
                double a = Math.atan2(lead.getZ() - p.cz, lead.getX() - p.cx) + (level.getRandom().nextDouble() - 0.5) * 0.5, r = p.ringOut() + 35 + level.getRandom().nextInt(OUT - 60);
                double x = p.cx + Math.cos(a) * r, z = p.cz + Math.sin(a) * r, d = Math.hypot(x - lead.getX(), z - lead.getZ());
                // not farther than they can find a way
                if (d > 60) {
                    x = lead.getX() + (x - lead.getX()) * 60 / d;
                    z = lead.getZ() + (z - lead.getZ()) * 60 / d;
                }
                if (Math.hypot(x - p.cx, z - p.cz) > p.ringOut() + 20) k.to = ground(level, x, z);
            }
        }
        if (k.to == null) return;
        for (int i = 0; i < k.riders.size(); i++) {
            Mob m = k.riders.get(i);
            m.setTarget(null);
            if (i > 0 && m.distanceToSqr(lead) < 42) continue;
            BlockPos to = i == 0 ? k.to : lead.blockPosition();
            go(m, to.getX() + 0.5, to.getY(), to.getZ() + 0.5, i == 0 ? 0.85 : 1.15);
        }
    }

    private static boolean notices(ServerLevel level, Pack k, ServerPlayer pl) {
        Mob lead = k.riders.getFirst();
        double d = Math.sqrt(pl.distanceToSqr(lead));
        if (d > SEE_NIGHT) return false;
        if (d < SCENT || d < NOISE && level.getGameTime() - LOUD.getOrDefault(pl.getUUID(), -999L) < 60) return true;
        double eyes = (level.isDarkOutside() ? SEE_NIGHT : SEE_DAY) * (pl.isShiftKeyDown() ? 0.5 : 1) * (pl.isInvisible() ? 0.15 : 1);
        if (d < eyes) for (int i = 0; i < k.riders.size(); i += 3) if (k.riders.get(i).hasLineOfSight(pl)) return true;
        // a fresh trail
        ArrayDeque<Vec3> trail = STEPS.get(pl.getUUID());
        if (trail != null) for (Vec3 s : trail) if (s.distanceToSqr(lead.position()) < 64) return true;
        return false;
    }

    // ---- the hunt ----

    private static long hunters(ServerPlayer prey) {
        return ALL.stream().filter(k -> prey.getUUID().equals(k.prey)).count();
    }

    private static void alarm(ServerLevel level, Pack k, ServerPlayer prey) {
        k.prey = prey.getUUID();
        k.since = level.getGameTime();
        k.held = 0;
        horn(level, k.riders.getFirst(), prey, 1f);
        for (Mob m : k.riders) {
            m.getNavigation().stop();
            m.getLookControl().setLookAt(prey, 60, 60);
        }
    }

    /** The horn and the growling, loud enough to be heard from where they are. */
    private static void horn(ServerLevel level, Entity from, ServerPlayer prey, float pitch) {
        level.playSound(null, from.blockPosition(), SoundEvents.RAID_HORN.value(), SoundSource.HOSTILE, 8f, pitch);
        Vec3 way = from.position().subtract(prey.position());
        Vec3 near = prey.position().add(way.normalize().scale(Math.min(14, way.length())));
        level.playSound(null, near.x, near.y, near.z, SoundEvents.RAVAGER_ROAR, SoundSource.HOSTILE, 0.8f, 0.7f);
        level.playSound(null, near.x, near.y, near.z, SoundEvents.ZOMBIE_HORSE_ANGRY, SoundSource.HOSTILE, 1.2f, 0.6f);
    }

    private static void go(Mob m, double x, double y, double z, double speed) {
        m.getNavigation().moveTo(x, y, z, speed);
    }

    private static void hunt(ServerLevel level, Pack k) {
        ServerPlayer prey = level.getServer().getPlayerList().getPlayer(k.prey);
        long age = level.getGameTime() - k.since;
        Mob lead = k.riders.getFirst();
        if (prey != null && prey.isDeadOrDying()) {
            // no prisoners, and no grudge either
            k.prey = null;
            k.to = null;
            level.playSound(null, lead.blockPosition(), SoundEvents.RAID_HORN.value(), SoundSource.HOSTILE, 6f, 0.6f);
            for (Mob m : k.riders) m.setTarget(null);
            return;
        }
        if (prey == null || prey.level() != level || !fair(prey) || Math.sqrt(lead.distanceToSqr(prey)) > LOST) {
            lose(level, k, prey == null || prey.level() != level ? 200 : 360 + level.getRandom().nextInt(300));
            return;
        }
        if (age < CHARGE) {
            for (Mob m : k.riders) m.getLookControl().setLookAt(prey, 60, 60);
            return;
        }
        if (age >= ANSWER && !k.answered) {
            k.answered = true;
            long on = ALL.stream().filter(o -> k.prey.equals(o.prey)).count();
            for (Pack o : ALL) {
                if (on >= JOIN) break;
                if (o.prey != null || o.riders.getFirst().distanceToSqr(lead) > CALL * CALL) continue;
                alarm(level, o, prey);
                o.answered = true;
                on++;
            }
        }
        if (!k.fetched && k.riders.size() <= 2 && k.size >= 6) {
            flee(level, k, prey);
            return;
        }
        boolean fire = fireNear(level, prey.blockPosition()), water = prey.isInWater() && deep(level, prey.blockPosition());
        boolean reach = false;
        List<ServerPlayer> all = new ArrayList<>();
        for (ServerPlayer pl : level.players()) if (pl == prey || fair(pl) && pl.distanceToSqr(prey) < 32 * 32) all.add(pl);
        double speed = level.isDarkOutside() ? 1.75 : 1.65;
        Vec3 move = prey.getDeltaMovement().multiply(1, 0, 1);
        int i = 0;
        for (Mob m : k.riders) {
            i++;
            ServerPlayer mine = prey;
            for (ServerPlayer pl : all) if (pl.distanceToSqr(m) < mine.distanceToSqr(m) * 0.5) mine = pl;
            double d = Math.sqrt(m.distanceToSqr(mine));
            int role = k.role.getOrDefault(m, 0);
            if (role != 3 && (fire || water)) m.addTag(Side.HELD);
            else m.removeTag(Side.HELD);
            m.getLookControl().setLookAt(mine, 30, 30);
            if (role == 3) {
                // archers stay in the saddle and at a distance
                boolean sees = d < 32 && m.hasLineOfSight(mine);
                m.setTarget(sees ? mine : null);
                if (!sees || d < 9) ring(level, m, mine, d < 9 ? 18 : 14, i, speed);
                reach |= sees;
                continue;
            }
            if (fire || water) {
                m.setTarget(null);
                ring(level, m, mine, fire ? 10 : 16, i, speed * 0.8);
                continue;
            }
            if (role == 0 || d < 11 || k.held > 8) {
                m.setTarget(mine);
                Path way = m.getNavigation().createPath(mine, 1);
                if (way != null) {
                    m.getNavigation().moveTo(way, d > 12 || !m.isPassenger() ? m.isPassenger() ? speed : 1.25 : speed * 0.85);
                    reach |= way.canReach() || d < 4;
                }
                continue;
            }
            // the others swing out and cut off the way ahead
            m.setTarget(null);
            Vec3 from = mine.position().subtract(lead.position()).multiply(1, 0, 1).normalize();
            Vec3 ahead = move.lengthSqr() > 0.003 ? move.normalize() : from;
            Vec3 side = new Vec3(-from.z, 0, from.x).scale(role == 1 ? 1 : -1);
            double wide = Math.min(20, d * 0.55), far = Math.min(16, d * 0.4);
            BlockPos at = ground(level, mine.getX() + side.x * wide + ahead.x * far, mine.getZ() + side.z * wide + ahead.z * far);
            if (at == null || d < 16) m.getNavigation().moveTo(mine, speed);
            else go(m, at.getX() + 0.5, at.getY(), at.getZ() + 0.5, speed * 1.05);
        }
        k.held = reach && !fire && !water ? Math.max(0, k.held - 3) : k.held + 1;
        if (k.held > 8 && k.held % 4 == 0) {
            // out of reach: they ring the place, and after a while some get off and climb
            int feet = (int) k.riders.stream().filter(m -> !m.isPassenger()).count();
            for (Mob m : k.riders) {
                if (k.held > 22 && !fire && !water && feet < 2 && m.isPassenger() && k.role.getOrDefault(m, 3) != 3) {
                    Entity horse = m.getVehicle();
                    k.horses.remove(m);
                    m.stopRiding();
                    if (horse instanceof Mob h) h.discard();
                    feet++;
                } else if (m.isPassenger()) ring(level, m, prey, 13 + (i++ % 3) * 3, i, speed * 0.7);
            }
        }
        if (age % 400 < 20 && age > ANSWER) level.playSound(null, lead.blockPosition(), SoundEvents.ZOMBIE_HORSE_ANGRY, SoundSource.HOSTILE, 2f, 0.6f);
    }

    /** To a place on the circle round somebody, a little farther along it than now. */
    private static void ring(ServerLevel level, Mob m, LivingEntity round, double r, int i, double speed) {
        double a = Math.atan2(m.getZ() - round.getZ(), m.getX() - round.getX()) + (i % 2 == 0 ? 0.45 : -0.45);
        for (int k = 0; k < 4; k++) {
            BlockPos at = ground(level, round.getX() + Math.cos(a) * (r + 4 * k), round.getZ() + Math.sin(a) * (r + 4 * k));
            if (at == null) continue;
            go(m, at.getX() + 0.5, at.getY(), at.getZ() + 0.5, speed);
            return;
        }
    }

    /** The last two turn round and come back with a new pack, once. */
    private static void flee(ServerLevel level, Pack k, ServerPlayer prey) {
        Mob lead = k.riders.getFirst();
        double d = Math.sqrt(lead.distanceToSqr(prey));
        if (d > 64) {
            dismiss(k);
            ALL.remove(k);
            TRAILS.add(new Trail(k.prey, k.spire, 7 + 100, level.getGameTime() + 500));
            return;
        }
        for (Mob m : k.riders) {
            m.setTarget(null);
            Vec3 away = m.position().subtract(prey.position()).multiply(1, 0, 1).normalize();
            for (int t = -1; t <= 1; t++) {
                Vec3 to = m.position().add(away.yRot(t * 0.7f).scale(28));
                BlockPos at = ground(level, to.x, to.z);
                if (at == null) continue;
                go(m, at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 1.8);
                break;
            }
        }
    }

    private static void lose(ServerLevel level, Pack k, int wait) {
        if (TRAILS.stream().filter(t -> t.prey.equals(k.prey)).count() < JOIN) TRAILS.add(new Trail(k.prey, k.spire, k.riders.size() + (k.fetched ? 100 : 0), level.getGameTime() + wait));
        dismiss(k);
        ALL.remove(k);
    }

    /** Those who lost their prey pick up the trail again: a horn first, then they come over the rise. */
    private static void trails(ServerLevel level) {
        if (TRAILS.isEmpty()) return;
        long now = level.getGameTime();
        for (Trail t : List.copyOf(TRAILS)) {
            SPlan p = plan(level, t.spire);
            if (p == null) {
                TRAILS.remove(t);
                continue;
            }
            ServerPlayer prey = level.getServer().getPlayerList().getPlayer(t.prey);
            if (prey != null && prey.isDeadOrDying()) {
                TRAILS.remove(t);
                continue;
            }
            // flying, far below or in another world: they wait
            if (now < t.again || prey == null || prey.level() != level || !fair(prey) || prey.isFallFlying() || ALL.size() >= PACKS + 4 || hunters(prey) >= JOIN) continue;
            if (prey.getY() < level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, prey.getBlockX(), prey.getBlockZ()) - 24) continue;
            TRAILS.remove(t);
            BlockPos at = null;
            Vec3 back = new Vec3(p.cx - prey.getX(), 0, p.cz - prey.getZ()).normalize();
            for (int i = 0; i < 14 && at == null; i++) {
                Vec3 d = back.yRot((level.getRandom().nextFloat() - 0.5f) * (0.6f + i * 0.4f)).scale(72 + level.getRandom().nextInt(24));
                at = ground(level, prey.getX() + d.x, prey.getZ() + d.z);
            }
            Pack k = at == null ? null : raise(level, t.spire, at, Math.max(1, t.riders % 100));
            if (k == null) {
                TRAILS.add(new Trail(t.prey, t.spire, t.riders, now + 200));
                continue;
            }
            k.fetched = t.riders >= 100;
            alarm(level, k, prey);
            k.answered = true;
        }
    }

    // ---- what holds them off ----

    /** Fire on the ground or in a hearth, not torches. */
    private static boolean fireNear(ServerLevel level, BlockPos at) {
        for (BlockPos q : BlockPos.betweenClosed(at.offset(-6, -2, -6), at.offset(6, 3, 6))) {
            BlockState s = level.getBlockState(q);
            if (s.getBlock() instanceof BaseFireBlock || s.is(BlockTags.CAMPFIRES) && s.getValue(CampfireBlock.LIT)) return true;
        }
        return false;
    }

    private static boolean deep(ServerLevel level, BlockPos at) {
        return level.getFluidState(at).is(FluidTags.WATER) && level.getFluidState(at.below()).is(FluidTags.WATER);
    }

    /** For tests: how many packs ride, how many of them hunt, and how many wait on a trail. */
    static int[] count() {
        return new int[]{ALL.size(), (int) ALL.stream().filter(k -> k.prey != null).count(), TRAILS.size()};
    }
}
