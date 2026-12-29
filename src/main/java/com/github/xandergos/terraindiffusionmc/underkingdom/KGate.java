package com.github.xandergos.terraindiffusionmc.underkingdom;

import com.github.xandergos.terraindiffusionmc.compat.mc.McCompat;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The machinery of the great gate. On the desk in the control room every lever moves one thing (the drawbridge, the two
 * portcullises of the passage, the great door, the portcullis of the rear gate) and two buttons set off the arrow traps. The
 * lever's own position says how a thing stands, so nothing has to be saved; what moves goes one step at a time and is
 * brought to its end at once when the server stops.
 */
public final class KGate {
    private static final String[] NAME = {"drawbridge", "outer portcullis", "inner portcullis", "great door", "rear portcullis"};
    /** Ticks between two steps. */
    private static final int[] PACE = {6, 3, 3, 7, 3};
    private static final List<Move> MOVES = new ArrayList<>();
    private static final List<Volley> VOLLEYS = new ArrayList<>();
    private static final Map<Arrow, Long> ARROWS = new HashMap<>();
    /** How long a volley lasts, until the launchers are loaded again, and until spent arrows are gone, in ticks. */
    private static final int LASTS = 80, RELOAD = 240, GONE = 160;

    private static final class Move {
        final ServerLevel level;
        final GCanvas c;
        final int part, to;
        int step;

        Move(ServerLevel level, GCanvas c, int part, int step, int to) {
            this.level = level;
            this.c = c;
            this.part = part;
            this.step = step;
            this.to = to;
        }
    }

    private record Volley(ServerLevel level, GCanvas c, boolean above, long start, LivingEntity who) {
    }

    private KGate() {
    }

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (!MOVES.isEmpty()) MOVES.removeIf(m -> server.getTickCount() % PACE[m.part] == 0 && advance(m, true));
            if (!VOLLEYS.isEmpty()) VOLLEYS.removeIf(KGate::shoot);
            if (!ARROWS.isEmpty() && server.getTickCount() % 10 == 0) ARROWS.entrySet().removeIf(e -> {
                if (e.getKey().level().getGameTime() < e.getValue() && !e.getKey().isRemoved()) return false;
                e.getKey().discard();
                return true;
            });
        });
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            for (Move m : MOVES) while (!advance(m, false)) ;
            ARROWS.keySet().forEach(Entity::discard);
            MOVES.clear();
            VOLLEYS.clear();
            ARROWS.clear();
        });
        UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
            if (!(level instanceof ServerLevel server) || hand != InteractionHand.MAIN_HAND || player.isSpectator()) return InteractionResult.PASS;
            BlockState state = server.getBlockState(hit.getBlockPos());
            if (!state.is(Blocks.LEVER) && !state.is(Blocks.POLISHED_BLACKSTONE_BUTTON)) return InteractionResult.PASS;
            return use(server, player, hit.getBlockPos(), state);
        });
    }

    /** The frame of the great gate that everything is built in. */
    static GCanvas frame(GPlan p) {
        return new GCanvas(p).at(p.x(0, p.Rw), p.F, p.z(0, p.Rw), p.gate);
    }

    private static InteractionResult use(ServerLevel level, Player player, BlockPos pos, BlockState state) {
        GPlan p = KDeeds.planAt(level, pos);
        if (p == null || pos.getY() != p.F + GGate.W + 2 || p.v(pos.getX(), pos.getZ()) != p.Rw + GGate.DESK_V) return InteractionResult.PASS;
        int n = p.u(pos.getX(), pos.getZ()) - GGate.DESK_U;
        if (n < 0 || n % 3 != 0 || n / 3 > GGate.PARTS + 1) return InteractionResult.PASS;
        n /= 3;
        if (n >= GGate.PARTS != state.is(Blocks.POLISHED_BLACKSTONE_BUTTON)) return InteractionResult.PASS;
        GCanvas c = frame(p);
        if (n >= GGate.PARTS) {
            boolean above = n == GGate.PARTS;
            long now = level.getGameTime();
            for (Volley o : VOLLEYS) if (o.level == level && o.above == above && o.c.x(0, 0) == c.x(0, 0) && o.c.z(0, 0) == c.z(0, 0)) {
                player.sendOverlayMessage(Component.literal(now - o.start < LASTS ? "The launchers are firing." : "The launchers are being loaded: " + (RELOAD - (now - o.start) + 19) / 20 + " s"));
                return InteractionResult.PASS;
            }
            VOLLEYS.add(new Volley(level, c, above, now, player));
            sound(level, c, 0, 3, 0, SoundEvents.CROSSBOW_LOADING_END.value(), 3f, 0.6f);
            player.sendOverlayMessage(Component.literal(above ? "Arrows rain from the vault." : "The launchers in the walls open."));
            return InteractionResult.PASS;
        }
        for (Move m : MOVES) if (m.level == level && m.part == n && m.c.x(0, 0) == c.x(0, 0) && m.c.z(0, 0) == c.z(0, 0)) {
            player.sendOverlayMessage(Component.literal("The " + NAME[n] + " is still moving."));
            return InteractionResult.SUCCESS;
        }
        if (n == GGate.LAST && !level.isLoaded(new BlockPos(c.x(0, -GGate.INNER - 1), p.F, c.z(0, -GGate.INNER - 1)))) return InteractionResult.SUCCESS;
        boolean close = !state.getValue(BlockStateProperties.POWERED);
        level.setBlock(pos, state.setValue(BlockStateProperties.POWERED, close), 3);
        level.playSound(null, pos, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.6f, close ? 0.6f : 0.5f);
        MOVES.add(new Move(level, c, n, close ? 0 : GGate.STEPS[n], close ? GGate.STEPS[n] : 0));
        player.sendOverlayMessage(Component.literal(n == GGate.BRIDGE ? close ? "The drawbridge goes up." : "The drawbridge comes down."
                : n == GGate.DOOR ? close ? "The great door closes." : "The great door opens." : "The " + NAME[n] + (close ? " comes down." : " goes up.")));
        return InteractionResult.SUCCESS;
    }

    private static void sound(ServerLevel level, GCanvas c, int u, int y, int v, SoundEvent s, float loud, float pitch) {
        level.playSound(null, c.x(u, v) + 0.5, c.y(y), c.z(u, v) + 0.5, s, SoundSource.BLOCKS, loud, pitch);
    }

    /** Moves a part one step on; true when it has arrived. */
    private static boolean advance(Move m, boolean alive) {
        if (m.step == m.to) return true;
        ServerLevel level = m.level;
        GCanvas c = m.c;
        Map<Long, String> old = GGate.shape(c, m.part, m.step), now = GGate.shape(c, m.part, m.step += Integer.signum(m.to - m.step));
        // nobody ends up inside a beam: whoever is in the way is lifted onto it
        if (alive) carry(level, c, now);
        BlockPos.MutableBlockPos q = new BlockPos.MutableBlockPos();
        old.forEach((k, s) -> {
            if (!now.containsKey(k)) level.setBlock(at(q, c, k), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        });
        now.forEach((k, s) -> {
            BlockState want = KBlocks.state(s), have = level.getBlockState(at(q, c, k));
            if (have == want) return;
            if (!old.containsKey(k) && !have.canBeReplaced()) level.destroyBlock(q, true);
            level.setBlock(q, want, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        });
        if (alive) {
            int v = m.part == GGate.BRIDGE ? GGate.HINGE : m.part == GGate.OUTER ? 8 : m.part == GGate.SECOND ? -8 : m.part == GGate.DOOR ? -12 : -GGate.INNER - 1;
            boolean end = m.step == m.to;
            sound(level, c, 0, 4, v, m.part == GGate.DOOR ? SoundEvents.WOODEN_TRAPDOOR_CLOSE : SoundEvents.CHAIN_PLACE, 3f, 0.5f + (m.step % 3) * 0.05f);
            if (end) sound(level, c, 0, 2, v, m.part == GGate.DOOR || m.part == GGate.BRIDGE ? SoundEvents.ZOMBIE_ATTACK_WOODEN_DOOR : SoundEvents.ANVIL_LAND, 2f, 0.5f);
        }
        return m.step == m.to;
    }

    private static BlockPos.MutableBlockPos at(BlockPos.MutableBlockPos q, GCanvas c, long k) {
        int u = KMap.ux(k), v = KMap.uz(k);
        return q.set(c.x(u, v), c.y(KMap.uy(k)), c.z(u, v));
    }

    private static void carry(ServerLevel level, GCanvas c, Map<Long, String> now) {
        Set<BlockPos> solid = new java.util.HashSet<>();
        int[] lo = {Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE}, hi = {Integer.MIN_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE};
        for (long k : now.keySet()) {
            BlockPos b = at(new BlockPos.MutableBlockPos(), c, k).immutable();
            solid.add(b);
            int[] p = {b.getX(), b.getY(), b.getZ()};
            for (int i = 0; i < 3; i++) {
                lo[i] = Math.min(lo[i], p[i]);
                hi[i] = Math.max(hi[i], p[i]);
            }
        }
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(lo[0], lo[1], lo[2], hi[0] + 1, hi[1] + 1, hi[2] + 1))) {
            if (e.isSpectator() || e.isPassenger()) continue;
            for (double up = 0; up <= 3.5; up += 0.5) {
                AABB box = e.getBoundingBox().move(0, up, 0).deflate(0.02);
                boolean free = BlockPos.betweenClosedStream(box).noneMatch(b -> solid.contains(b));
                if (!free) continue;
                if (up > 0) e.teleportTo(level, e.getX(), e.getY() + up, e.getZ(), Set.of(), e.getYRot(), e.getXRot(), false);
                break;
            }
        }
    }

    /**
     * What the launchers shoot: a heavy bolt dipped in wither poison. Of the harmful effects it is the one that also works on the
     * undead, whom Harming heals and Poison leaves cold, and it goes through armor. A second bolt counts at once, where an ordinary
     * arrow does nothing to somebody hit within the last half second. For the players' games it is an ordinary arrow.
     */
    private static final class Bolt extends Arrow {
        Bolt(ServerLevel level, double x, double y, double z) {
            super(level, x, y, z, new ItemStack(Items.ARROW), null);
            setBaseDamage(4);
            addEffect(new MobEffectInstance(MobEffects.WITHER, 300, 1));
        }

        @Override
        protected void onHitEntity(EntityHitResult hit) {
            McCompat.endInvulnerableTime(hit.getEntity());
            super.onHitEntity(hit);
        }
    }

    /** One tick of a volley; true when the launchers are loaded again. */
    private static boolean shoot(Volley o) {
        long age = o.level.getGameTime() - o.start;
        if (age > RELOAD) return true;
        if (age > LASTS || age < 8 || age % 2 != 0) return false;
        var rnd = o.level.getRandom();
        for (int i = 0; i < (o.above ? 14 : 10); i++) {
            // the launchers take turns, so that nobody stands in a gap
            int n = (int) (((age - 8) / 2 * (o.above ? 14 : 10) + i) * (o.above ? 18L : 5L) % (o.above ? 49 : 14)), v = -6 + 2 * (n % 7), u, y, du = 0;
            if (o.above) {
                u = -6 + 2 * (n / 7);
                y = GGate.crest(u, 14);
            } else {
                du = n < 7 ? 1 : -1;
                u = -7 * du;
                y = GGate.LAUNCH;
            }
            Arrow a = new Bolt(o.level, o.c.x(u, v) + 0.5, o.c.y(y) + (o.above ? 0.2 : 0.5), o.c.z(u, v) + 0.5);
            a.setOwner(o.who);
            a.pickup = AbstractArrow.Pickup.DISALLOWED;
            int dx = o.c.x(du, 0) - o.c.x(0, 0), dz = o.c.z(du, 0) - o.c.z(0, 0);
            a.shoot(dx, o.above ? -1 : 0.04, dz, o.above ? 1.8f : 2.2f, o.above ? 5f : 7f);
            o.level.addFreshEntity(a);
            ARROWS.put(a, o.level.getGameTime() + GONE);
        }
        if (age % 4 == 0) sound(o.level, o.c, 0, o.above ? 18 : 3, 0, SoundEvents.CROSSBOW_SHOOT, 2.5f, 0.7f + rnd.nextFloat() * 0.4f);
        return false;
    }
}
