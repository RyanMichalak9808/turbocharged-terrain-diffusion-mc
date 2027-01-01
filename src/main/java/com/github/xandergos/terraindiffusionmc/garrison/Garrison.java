package com.github.xandergos.terraindiffusionmc.garrison;

import com.github.xandergos.terraindiffusionmc.TerrainDiffusionMc;
import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.MoveTowardsRestrictionGoal;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import org.jspecify.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Soldiers with a fixed post. A hold (an Ironspire or an Underkingdom) lists its posts; a soldier stands at each while
 * players are near, goes back to it after a chase, and leaves the world again when nobody is around. Who has fallen is
 * saved per post, so a dead one stays dead across restarts, and one that merely vanished (Peaceful difficulty, a lost
 * chunk) is put back and never counts as beaten. Every soldier carries its hold, post and muster number as a tag, so a
 * copy from an older save is recognised and removed.
 */
public final class Garrison {
    private static final String TAG = "ttd_post:";
    /** Players closer than this bring a soldier out; one without a player this far away goes in. */
    private static final int NEAR = 88, FAR = 136;
    private static final int PER_TICK = 5, LOST_CHECKS = 20;

    /** Where somebody stands. */
    public record Post(int index, BlockPos pos, String kind, String group) {
    }

    /** A place with a garrison. */
    public interface Hold {
        /** Name in saved data, without a colon. */
        String id();

        List<Post> posts();

        /** Makes the soldier of a post, dressed and at its place but not yet in the world, or null if that is not possible now. */
        @Nullable Mob muster(ServerLevel level, Post post);

        /** How far from its post a soldier fights and strolls. */
        int radius(Post post);

        /** Whether a post is to be manned at the moment. */
        default boolean manned(ServerLevel level, Post post) {
            return true;
        }

        /** Whether the soldier of a fallen one's post may be replaced by now. */
        default boolean replaced(ServerLevel level, Post post, long fellAt, int falls) {
            return false;
        }

        /** Goals and the like that are not saved with a mob; called whenever one joins, also after a restart. */
        default void brief(ServerLevel level, Post post, Mob mob) {
        }

        default void fell(ServerLevel level, Post post, Mob mob, DamageSource source) {
        }
    }

    /** What is saved for one hold. */
    public static final class Roll {
        private byte[] status = new byte[0], muster = new byte[0];
        private int[] falls = new int[0];
        private long[] fellAt = new long[0];
        /** Free for the hold's own use. */
        public CompoundTag notes = new CompoundTag();
        // not saved
        private final Map<Integer, Mob> live = new HashMap<>();
        private final Map<Integer, Integer> lost = new HashMap<>();
        private final java.util.Set<Integer> briefed = new java.util.HashSet<>();

        private static final byte IN = 0, OUT = 1, DEAD = 2;

        private void size(int n) {
            if (status.length >= n) return;
            status = Arrays.copyOf(status, n);
            muster = Arrays.copyOf(muster, n);
            falls = Arrays.copyOf(falls, n);
            fellAt = Arrays.copyOf(fellAt, n);
        }

        public boolean dead(int post) {
            return post < status.length && status[post] == DEAD;
        }

        public @Nullable Mob mob(int post) {
            Mob m = live.get(post);
            return m == null || m.isRemoved() ? null : m;
        }

        public java.util.Collection<Mob> mobs() {
            return live.values();
        }

        private CompoundTag save() {
            CompoundTag t = new CompoundTag();
            t.putByteArray("status", status.clone());
            t.putByteArray("muster", muster.clone());
            t.putIntArray("falls", falls.clone());
            t.putLongArray("fell_at", fellAt.clone());
            t.put("notes", notes);
            return t;
        }

        private static Roll load(CompoundTag t) {
            Roll r = new Roll();
            r.status = t.getByteArray("status").orElse(new byte[0]);
            int n = r.status.length;
            r.muster = Arrays.copyOf(t.getByteArray("muster").orElse(new byte[0]), n);
            r.falls = Arrays.copyOf(t.getIntArray("falls").orElse(new int[0]), n);
            r.fellAt = Arrays.copyOf(t.getLongArray("fell_at").orElse(new long[0]), n);
            r.notes = t.getCompoundOrEmpty("notes");
            return r;
        }
    }

    /** The rolls of all holds. */
    static final class Rolls extends SavedData {
        private static final Codec<Rolls> CODEC = CompoundTag.CODEC.xmap(Rolls::new, r -> {
            CompoundTag all = new CompoundTag();
            r.holds.forEach((k, v) -> all.put(k, v.save()));
            return all;
        });
        static final SavedDataType<Rolls> TYPE = new SavedDataType<>(Identifier.fromNamespaceAndPath(TerrainDiffusionMc.MOD_ID, "garrisons"), Rolls::new, CODEC, DataFixTypes.LEVEL);

        private final Map<String, Roll> holds = new HashMap<>();

        Rolls() {
        }

        private Rolls(CompoundTag all) {
            for (String k : all.keySet()) holds.put(k, Roll.load(all.getCompoundOrEmpty(k)));
        }
    }

    private static final ArrayDeque<Mob> LOADED = new ArrayDeque<>();
    private static final Map<String, Hold> ACTIVE = new HashMap<>();

    private Garrison() {
    }

    public static void register() {
        ServerEntityEvents.ENTITY_LOAD.register((e, level) -> {
            if (e instanceof Mob m && post(m) != null) LOADED.add(m);
        });
        ServerEntityEvents.ENTITY_UNLOAD.register((e, level) -> {
            if (e instanceof Mob m && post(m) instanceof String[] id) unloaded(level, m, id);
        });
        ServerLivingEntityEvents.AFTER_DEATH.register((e, source) -> {
            if (e instanceof Mob m && e.level() instanceof ServerLevel level && post(m) instanceof String[] id) died(level, m, id, source);
        });
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((e, source, amount) -> !Side.friends(source.getEntity(), e));
        ServerTickEvents.END_SERVER_TICK.register(Garrison::arrivals);
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            LOADED.clear();
            ACTIVE.clear();
            Side.clear();
        });
    }

    private static Rolls rolls(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(Rolls.TYPE);
    }

    /** What is saved for a hold; call {@link #changed} after writing to its notes. */
    public static Roll roll(ServerLevel level, String hold) {
        return rolls(level.getServer()).holds.computeIfAbsent(hold, k -> new Roll());
    }

    public static void changed(ServerLevel level) {
        rolls(level.getServer()).setDirty();
    }

    /** Hold, post and muster number of a soldier, or null. */
    public static String @Nullable [] post(Entity e) {
        if (e.entityTags().isEmpty()) return null;
        for (String t : e.entityTags()) if (t.startsWith(TAG)) {
            String[] p = t.substring(TAG.length()).split(":");
            return p.length == 3 ? p : null;
        }
        return null;
    }

    private static void arrivals(MinecraftServer server) {
        for (Mob m; (m = LOADED.poll()) != null; ) {
            String[] id = post(m);
            if (id == null || m.isRemoved() || !(m.level() instanceof ServerLevel level)) continue;
            Roll r = roll(level, id[0]);
            int i = Integer.parseInt(id[1]);
            r.size(i + 1);
            Mob there = r.mob(i);
            if (r.status[i] != Roll.OUT || (r.muster[i] & 255) != Integer.parseInt(id[2]) || there != null && there != m) {
                m.discard();
                continue;
            }
            r.live.put(i, m);
            r.briefed.remove(i);
        }
    }

    private static void unloaded(ServerLevel level, Mob m, String[] id) {
        Roll r = roll(level, id[0]);
        int i = Integer.parseInt(id[1]);
        if (r.live.get(i) != m) return;
        r.live.remove(i);
        // gone without dying: Peaceful, or taken in because nobody is near
        if (m.getRemovalReason() == Entity.RemovalReason.DISCARDED && !m.isDeadOrDying() && i < r.status.length && r.status[i] == Roll.OUT) {
            r.status[i] = Roll.IN;
            changed(level);
        }
    }

    private static void died(ServerLevel level, Mob m, String[] id, DamageSource source) {
        Roll r = roll(level, id[0]);
        int i = Integer.parseInt(id[1]);
        r.size(i + 1);
        if (r.status[i] != Roll.OUT || (r.muster[i] & 255) != Integer.parseInt(id[2])) return;
        r.status[i] = Roll.DEAD;
        r.falls[i]++;
        r.fellAt[i] = level.getGameTime();
        r.live.remove(i);
        changed(level);
        Hold h = ACTIVE.get(id[0]);
        if (h == null) return;
        for (Post p : h.posts()) if (p.index == i) h.fell(level, p, m, source);
    }

    /** Mans the posts of a hold near its players; called about once a second while somebody is near the hold. */
    public static void tend(ServerLevel level, Hold hold, List<ServerPlayer> players) {
        ACTIVE.put(hold.id(), hold);
        Roll r = roll(level, hold.id());
        boolean peaceful = level.getDifficulty() == Difficulty.PEACEFUL;
        int budget = PER_TICK * 2;
        boolean changed = false;
        for (Post p : hold.posts()) {
            int i = p.index;
            r.size(i + 1);
            Mob m = r.mob(i);
            if (m != null) {
                r.lost.remove(i);
                if (r.briefed.add(i)) brief(level, hold, p, m);
                if (nearest(players, m.blockPosition()) > FAR && nearest(players, p.pos) > FAR && m.getTarget() == null) m.discard();
                else leash(hold, p, m);
                continue;
            }
            if (r.status[i] == Roll.DEAD) {
                if (!hold.replaced(level, p, r.fellAt[i], r.falls[i])) continue;
                r.status[i] = Roll.IN;
                changed = true;
            }
            if (budget <= 0 || peaceful || !hold.manned(level, p) || nearest(players, p.pos) > NEAR) continue;
            if (!level.isPositionEntityTicking(p.pos) || !level.areEntitiesLoaded(ChunkPos.pack(p.pos))) continue;
            // one that was out may still be in a chunk beside this one
            if (r.status[i] == Roll.OUT && (!around(level, p.pos) || r.lost.merge(i, 1, Integer::sum) < LOST_CHECKS)) continue;
            r.lost.remove(i);
            Mob made = hold.muster(level, p);
            if (made == null) continue;
            r.muster[i]++;
            r.status[i] = Roll.OUT;
            changed = true;
            budget--;
            made.addTag(TAG + hold.id() + ":" + i + ":" + (r.muster[i] & 255));
            made.setPersistenceRequired();
            r.live.put(i, made);
            r.briefed.remove(i);
            level.addFreshEntityWithPassengers(made);
        }
        if (changed) changed(level);
    }

    private static boolean around(ServerLevel level, BlockPos pos) {
        for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) if (!level.areEntitiesLoaded(ChunkPos.pack((pos.getX() >> 4) + x, (pos.getZ() >> 4) + z))) return false;
        return true;
    }

    private static double nearest(List<ServerPlayer> players, BlockPos pos) {
        double best = Double.MAX_VALUE;
        for (ServerPlayer p : players) best = Math.min(best, Math.max(Math.hypot(p.getX() - pos.getX(), p.getZ() - pos.getZ()), Math.abs(p.getY() - pos.getY())));
        return best;
    }

    private static void brief(ServerLevel level, Hold hold, Post p, Mob m) {
        m.setHomeTo(p.pos, hold.radius(p));
        if (m instanceof PathfinderMob pm) pm.getGoalSelector().addGoal(4, new MoveTowardsRestrictionGoal(pm, 1.0));
        hold.brief(level, p, m);
    }

    /** Back to the post after a chase; straight back when it has no way or strayed far. */
    private static void leash(Hold hold, Post p, Mob m) {
        int radius = hold.radius(p);
        double d = Math.sqrt(m.distanceToSqr(p.pos.getX() + 0.5, p.pos.getY(), p.pos.getZ() + 0.5));
        if (d <= radius + 6 || m.isPassenger()) return;
        LivingEntity target = m.getTarget();
        if (target != null && d < radius * 2 + 16 && m.distanceToSqr(target) < 144) return;
        m.setTarget(null);
        if (d > radius * 2 + 24 || !m.getNavigation().moveTo(p.pos.getX() + 0.5, p.pos.getY(), p.pos.getZ() + 0.5, 1.0)) {
            m.getNavigation().stop();
            m.teleportTo(p.pos.getX() + 0.5, p.pos.getY(), p.pos.getZ() + 0.5);
        }
    }
}
