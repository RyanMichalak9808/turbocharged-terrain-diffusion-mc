package com.github.xandergos.terraindiffusionmc.ironspire;

import com.github.xandergos.terraindiffusionmc.garrison.Side;
import com.github.xandergos.terraindiffusionmc.garrison.Troops;
import com.mojang.math.Transformation;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.hurtingprojectile.SmallFireball;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * The White Sorcerer. He comes to the throne room once every level below is cleared. At first he keeps away, throws people
 * back and shoots fire; below two thirds of his health he calls lightning and tanks and cannot be hurt while the tanks
 * live; below one third he waits on the open platform above. Every death among the players makes him stronger, and when
 * nobody is left he is gone, to start afresh. He is never saved with the world. Everybody who hurt him gets keys.
 */
final class SSorcerer {
    private static final String TAG = "ttd_sorcerer";
    private static final int WHITE = 0xF4F4F0, ALONE = 200;
    private static final float PER_DEATH = 0.12f;

    private static final class Fight {
        ServerLevel level;
        SPlan p;
        Mob boss;
        Display.BlockDisplay beard;
        ServerBossEvent bar;
        int stage = 1, age, alone, move, blast = 100, fire = 60, bolt = 80, waves;
        final List<Mob> tanks = new ArrayList<>();
        final List<Strike> strikes = new ArrayList<>();
        final Set<UUID> hurt = new HashSet<>();
        int most = 1;
    }

    private record Strike(Vec3 at, int when) {
    }

    private static final Map<String, Fight> FIGHTS = new HashMap<>();
    private static final Map<String, Integer> WAITING = new HashMap<>();
    private static final List<Entity> STALE = new ArrayList<>();

    private SSorcerer() {
    }

    static void register() {
        ServerEntityEvents.ENTITY_LOAD.register((e, level) -> {
            if (e.entityTags().contains(TAG) && FIGHTS.values().stream().noneMatch(f -> f.boss == e || f.beard == e || f.tanks.contains(e))) STALE.add(e);
        });
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            FIGHTS.values().forEach(SSorcerer::leave);
            FIGHTS.clear();
            WAITING.clear();
        });
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((e, source, amount) -> {
            if (!e.entityTags().contains(TAG)) return true;
            Fight f = of(e);
            if (f == null || f.boss != e || f.tanks.isEmpty()) return true;
            if (source.getEntity() instanceof ServerPlayer && f.age % 5 == 0) {
                f.level.playSound(null, e.blockPosition(), SoundEvents.BREEZE_DEFLECT, SoundSource.HOSTILE, 1f, 0.8f);
                f.level.sendParticles(ParticleTypes.ELECTRIC_SPARK, e.getX(), e.getY() + 1, e.getZ(), 12, 0.4, 0.8, 0.4, 0.1);
            }
            return false;
        });
        ServerLivingEntityEvents.AFTER_DAMAGE.register((e, source, base, taken, blocked) -> {
            if (!e.entityTags().contains(TAG)) return;
            Fight f = of(e);
            Entity by = source.getEntity() instanceof net.minecraft.world.entity.TamableAnimal pet && pet.getOwner() != null ? pet.getOwner() : source.getEntity();
            if (f != null && f.boss == e && by instanceof ServerPlayer pl && taken > 0) f.hurt.add(pl.getUUID());
        });
        ServerLivingEntityEvents.AFTER_DEATH.register((e, source) -> {
            if (e instanceof ServerPlayer pl) for (Fight f : FIGHTS.values()) if (f.level == pl.level() && here(f.p, pl)) stronger(f, pl);
            if (!e.entityTags().contains(TAG)) return;
            Fight f = of(e);
            if (f != null && f.boss == e) won(f);
        });
    }

    private static Fight of(Entity e) {
        for (Fight f : FIGHTS.values()) if (f.boss == e || f.tanks.contains(e)) return f;
        return null;
    }

    static boolean fighting(SPlan p) {
        return FIGHTS.containsKey(p.id());
    }

    static boolean onPlatform(SPlan p) {
        Fight f = FIGHTS.get(p.id());
        return f != null && f.stage == 3;
    }

    /** Floor of the throne room. */
    private static int throne(SPlan p) {
        return p.floor(SPlan.LEVELS - 1);
    }

    /** The throne room, the last stair and the platform with the air over it. */
    private static boolean here(SPlan p, Player pl) {
        double y = pl.getY() - p.G;
        return y > throne(p) - 1 && y < p.top() + 30 && Math.abs(p.u(pl.getX(), pl.getZ())) <= 26 && Math.abs(p.v(pl.getX(), pl.getZ())) <= 26;
    }

    private static List<ServerPlayer> fighters(ServerLevel level, SPlan p) {
        List<ServerPlayer> out = new ArrayList<>();
        for (ServerPlayer pl : level.players()) if (pl.isAlive() && !pl.isSpectator() && !pl.hasInfiniteMaterials() && here(p, pl)) out.add(pl);
        return out;
    }

    /** Called every second while the tower is cleared and he is not beaten: he comes when somebody stands in the throne room. */
    static void offer(ServerLevel level, SPlan p, List<ServerPlayer> players) {
        if (FIGHTS.containsKey(p.id()) || level.getDifficulty() == Difficulty.PEACEFUL) return;
        List<ServerPlayer> in = fighters(level, p);
        in.removeIf(pl -> pl.getY() > p.G + p.platform());
        if (in.isEmpty()) {
            WAITING.remove(p.id());
            return;
        }
        int n = WAITING.merge(p.id(), 1, Integer::sum);
        BlockPos seat = p.at(0, throne(p) + 2, p.old() ? 9 : 13);
        if (n == 2) SWar.say(in, "The air in the throne room grows cold.", ChatFormatting.GRAY);
        level.sendParticles(ParticleTypes.CLOUD, seat.getX() + 0.5, seat.getY() + 1, seat.getZ() + 0.5, 10 + n * 4, 0.6, 1, 0.6, 0.02);
        if (n < 7) return;
        WAITING.remove(p.id());
        Fight f = new Fight();
        f.level = level;
        f.p = p;
        f.most = in.size();
        Mob b = Troops.make(level, EntityTypes.SKELETON, seat, Side.SPIRE);
        if (b == null) return;
        Troops.strength(b, Math.min(1024, 400 + 200 * f.most), 10, 1.15);
        Troops.set(b, Attributes.KNOCKBACK_RESISTANCE, 1);
        Troops.set(b, Attributes.SCALE, 1.12);
        Troops.dress(b, Troops.gear(Items.BREEZE_ROD), Troops.dyed(Items.LEATHER_HELMET, WHITE), Troops.dyed(Items.LEATHER_CHESTPLATE, WHITE), Troops.dyed(Items.LEATHER_LEGGINGS, WHITE), Troops.dyed(Items.LEATHER_BOOTS, WHITE));
        // after dressing him: a skeleton gets a new fighting goal with every item and would walk up to people
        b.getGoalSelector().removeAllGoals(g -> true);
        b.setCustomName(Component.literal("The White Sorcerer"));
        b.setCustomNameVisible(true);
        b.addTag(TAG);
        b.setPersistenceRequired();
        f.boss = b;
        Display.BlockDisplay d = EntityTypes.BLOCK_DISPLAY.create(level, EntitySpawnReason.STRUCTURE);
        if (d != null) {
            d.setBlockState(com.github.xandergos.terraindiffusionmc.underkingdom.KBlocks.state("white_wool"));
            // a long beard from the chin down the robe
            d.setTransformation(new Transformation(new Vector3f(-0.17f, -1.0f, 0.24f), new Quaternionf(), new Vector3f(0.34f, 0.78f, 0.1f), new Quaternionf()));
            d.addTag(TAG);
            d.snapTo(b.getX(), b.getY(), b.getZ(), 0, 0);
            f.beard = d;
        }
        f.bar = new ServerBossEvent(UUID.randomUUID(), Component.literal("The White Sorcerer"), BossEvent.BossBarColor.WHITE, BossEvent.BossBarOverlay.NOTCHED_6);
        f.bar.setDarkenScreen(true);
        FIGHTS.put(p.id(), f);
        level.addFreshEntity(b);
        if (d != null) {
            level.addFreshEntity(d);
            d.startRiding(b, true, false);
        }
        bolt(level, Vec3.atBottomCenterOf(seat));
        level.playSound(null, seat, SoundEvents.WITHER_SPAWN, SoundSource.HOSTILE, 1.5f, 1.3f);
        SWar.say(in, "\"You have climbed high. It is a long way down.\"", ChatFormatting.WHITE);
    }

    static void tick(MinecraftServer server) {
        if (!STALE.isEmpty()) {
            STALE.forEach(Entity::discard);
            STALE.clear();
        }
        if (FIGHTS.isEmpty()) return;
        for (Fight f : List.copyOf(FIGHTS.values())) fight(f);
    }

    private static void fight(Fight f) {
        ServerLevel level = f.level;
        List<ServerPlayer> in = fighters(level, f.p);
        f.age++;
        f.alone = in.isEmpty() ? f.alone + 1 : 0;
        if (f.boss.isRemoved() || !f.boss.isAlive() || f.alone > ALONE || level.getDifficulty() == Difficulty.PEACEFUL) {
            leave(f);
            FIGHTS.remove(f.p.id());
            return;
        }
        Mob b = f.boss;
        if (in.size() > f.most && f.age % 20 == 0) {
            // whoever joins later makes it harder too
            float more = 200 * (in.size() - f.most), max = Math.min(1024, b.getMaxHealth() + more);
            b.heal(0);
            Troops.set(b, Attributes.MAX_HEALTH, max);
            b.setHealth(Math.min(max, b.getHealth() + more));
            f.most = in.size();
        }
        float part = b.getHealth() / b.getMaxHealth();
        f.bar.setProgress(Math.clamp(part, 0f, 1f));
        if (f.age % 10 == 0) {
            for (ServerPlayer pl : in) f.bar.addPlayer(pl);
            for (ServerPlayer pl : List.copyOf(f.bar.getPlayers())) if (!in.contains(pl)) f.bar.removePlayer(pl);
        }
        f.tanks.removeIf(m -> !m.isAlive() || m.isRemoved());
        b.setTarget(null);
        b.clearFire();
        if (f.beard != null) {
            f.beard.setYRot(b.getYHeadRot());
            if (f.beard.getVehicle() != b && f.age % 20 == 0) f.beard.startRiding(b, true, false);
        }
        if (in.isEmpty()) return;

        if (f.stage == 1 && part < 0.66f) {
            f.stage = 2;
            SWar.say(in, "\"Then meet my strongest.\"", ChatFormatting.WHITE);
            wave(f, in);
        } else if (f.stage == 2 && part < 0.47f && f.waves < 2 && f.tanks.isEmpty()) wave(f, in);
        else if (f.stage == 2 && part < 0.33f && f.tanks.isEmpty()) {
            f.stage = 3;
            BlockPos to = f.p.at(0, f.p.platform() + 1, 8);
            puff(level, b.position());
            b.getNavigation().stop();
            b.teleportTo(to.getX() + 0.5, to.getY(), to.getZ() + 0.5);
            puff(level, b.position());
            SWar.say(in, "\"Come up, then, and see how far the wind carries you.\" The last stair is open.", ChatFormatting.WHITE);
        }
        ServerPlayer prey = null;
        for (ServerPlayer pl : in) if ((prey == null || pl.distanceToSqr(b) < prey.distanceToSqr(b)) && (Math.abs(pl.getY() - b.getY()) < 8)) prey = pl;
        boolean up = f.stage == 3;
        // never out of his room or off his platform
        int u = f.p.u(b.getX(), b.getZ()), v = f.p.v(b.getX(), b.getZ());
        double floor = f.p.G + (up ? f.p.platform() : throne(f.p)) + 1;
        int wide = f.p.old() ? 12 : 16;
        if (Math.abs(u) > wide || Math.abs(v) > wide || b.getY() < floor - 3 || b.getY() > floor + 9) {
            BlockPos to = f.p.at(0, (up ? f.p.platform() : throne(f.p)) + 1, 7);
            b.teleportTo(to.getX() + 0.5, to.getY(), to.getZ() + 0.5);
        }
        strikes(f, in);
        if (prey == null) return;
        b.getLookControl().setLookAt(prey, 30, 30);
        RandomSource rnd = level.getRandom();
        if (--f.move <= 0) {
            f.move = up ? 25 : 40;
            BlockPos best = null;
            double most = -1;
            for (int i = 0; i < 8; i++) {
                BlockPos to = f.p.at(f.p.old() ? rnd.nextInt(19) - 9 : rnd.nextInt(23) - 11, (up ? f.p.platform() : throne(f.p)) + 1, up && rnd.nextBoolean() ? -9 - rnd.nextInt(3) : rnd.nextInt(f.p.old() ? 10 : 12) - (up ? 0 : 1));
                double d = Math.min(Math.sqrt(to.distToCenterSqr(prey.position())), 12) + rnd.nextDouble() * 4;
                if (d > most) {
                    most = d;
                    best = to;
                }
            }
            if (best != null) b.getNavigation().moveTo(best.getX() + 0.5, best.getY(), best.getZ() + 0.5, 1.2);
        }
        if (--f.blast <= 0 && b.distanceToSqr(prey) < (up ? 100 : 49)) {
            f.blast = up ? 90 : 120;
            blast(f, in, up ? 2.1 : 1.35, up ? 9 : 7);
        }
        if (--f.fire <= 0) {
            f.fire = f.stage == 1 ? 45 : 35;
            for (ServerPlayer pl : in) if (b.hasLineOfSight(pl) && (pl == prey || rnd.nextInt(2) == 0)) fireball(level, b, pl);
        }
        if (f.stage > 1 && --f.bolt <= 0) {
            f.bolt = up ? 50 : 90;
            for (ServerPlayer pl : in) f.strikes.add(new Strike(pl.position(), f.age + 24));
            level.playSound(null, b.blockPosition(), SoundEvents.EVOKER_PREPARE_ATTACK, SoundSource.HOSTILE, 1.5f, 1.2f);
        }
    }

    private static void wave(Fight f, List<ServerPlayer> in) {
        f.waves++;
        int n = Math.min(8, 1 + f.waves / 2 + f.most);
        for (int i = 0; i < n; i++) {
            double a = Math.PI * 2 * i / n;
            BlockPos at = f.p.at((int) Math.round(Math.cos(a) * 6), throne(f.p) + 1, 4 + (int) Math.round(Math.sin(a) * 3));
            Mob m = SHold.soldier(f.level, "tank", at, 1.1);
            if (m == null) continue;
            m.addTag(TAG);
            m.setPersistenceRequired();
            f.tanks.add(m);
            f.level.addFreshEntity(m);
            puff(f.level, m.position());
        }
        f.level.playSound(null, f.boss.blockPosition(), SoundEvents.EVOKER_PREPARE_SUMMON, SoundSource.HOSTILE, 2f, 0.8f);
        for (ServerPlayer pl : in) pl.sendOverlayMessage(Component.literal("Nothing hurts him while his tanks stand"));
    }

    private static void puff(ServerLevel level, Vec3 at) {
        level.sendParticles(ParticleTypes.CLOUD, at.x, at.y + 1, at.z, 40, 0.5, 1, 0.5, 0.08);
        level.playSound(null, BlockPos.containing(at), SoundEvents.ILLUSIONER_MIRROR_MOVE, SoundSource.HOSTILE, 1.5f, 1f);
    }

    /** A wall of wind: everybody near him is thrown away from him. */
    private static void blast(Fight f, List<ServerPlayer> in, double force, double reach) {
        Mob b = f.boss;
        f.level.sendParticles(ParticleTypes.GUST_EMITTER_LARGE, b.getX(), b.getY() + 1, b.getZ(), 1, 0, 0, 0, 0);
        f.level.playSound(null, b.blockPosition(), SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), SoundSource.HOSTILE, 2f, 0.7f);
        for (ServerPlayer pl : in) {
            Vec3 d = new Vec3(pl.getX() - b.getX(), 0, pl.getZ() - b.getZ());
            if (d.length() > reach || Math.abs(pl.getY() - b.getY()) > 6) continue;
            d = d.length() < 0.1 ? new Vec3(1, 0, 0) : d.normalize();
            pl.hurtServer(f.level, f.level.damageSources().indirectMagic(b, b), 6);
            pl.push(d.x * force, 0.45 + force * 0.12, d.z * force);
            com.github.xandergos.terraindiffusionmc.compat.mc.McCompat.sendSpeed(pl);
        }
    }

    private static void fireball(ServerLevel level, Mob b, ServerPlayer at) {
        Vec3 from = b.getEyePosition(), d = at.getEyePosition().subtract(0, 0.3, 0).subtract(from).normalize();
        SmallFireball ball = new SmallFireball(level, b, d) {
            @Override
            protected void onHitBlock(BlockHitResult hit) {
                // no fire among the carpets and books that somebody will live with later
            }
        };
        ball.setPos(from.x + d.x, from.y + d.y * 0.5, from.z + d.z);
        level.addFreshEntity(ball);
        level.playSound(null, b.blockPosition(), SoundEvents.BLAZE_SHOOT, SoundSource.HOSTILE, 1f, 0.9f);
    }

    private static void bolt(ServerLevel level, Vec3 at) {
        LightningBolt l = EntityTypes.LIGHTNING_BOLT.create(level, EntitySpawnReason.TRIGGERED);
        if (l == null) return;
        l.setVisualOnly(true);
        l.snapTo(at.x, at.y, at.z, 0, 0);
        level.addFreshEntity(l);
    }

    private static void strikes(Fight f, List<ServerPlayer> in) {
        f.strikes.removeIf(s -> {
            if (f.age < s.when) {
                if (f.age % 3 == 0) f.level.sendParticles(ParticleTypes.ELECTRIC_SPARK, s.at.x, s.at.y + 0.2, s.at.z, 14, 0.9, 0.1, 0.9, 0.05);
                return false;
            }
            bolt(f.level, s.at);
            for (ServerPlayer pl : in) if (pl.position().distanceTo(s.at) < 2.3) pl.hurtServer(f.level, f.level.damageSources().indirectMagic(f.boss, f.boss), 11);
            return true;
        });
    }

    private static void stronger(Fight f, ServerPlayer who) {
        Mob b = f.boss;
        if (!b.isAlive()) return;
        float more = b.getMaxHealth() * PER_DEATH;
        b.setHealth(Math.min(b.getMaxHealth(), b.getHealth() + more));
        f.level.sendParticles(ParticleTypes.SOUL, b.getX(), b.getY() + 1, b.getZ(), 30, 0.5, 1, 0.5, 0.05);
        SWar.say(fighters(f.level, f.p), "The White Sorcerer draws strength from the death of " + who.getScoreboardName() + ".", ChatFormatting.GRAY);
    }

    /** Takes him, his beard and his tanks out of the world; the next fight starts from the beginning. */
    private static void leave(Fight f) {
        f.bar.removeAllPlayers();
        if (f.beard != null) f.beard.discard();
        f.tanks.forEach(Entity::discard);
        if (f.boss.isAlive()) f.boss.discard();
    }

    private static void won(Fight f) {
        ServerLevel level = f.level;
        SWar.sorcererFell(level, f.p);
        level.playSound(null, f.boss.blockPosition(), SoundEvents.ENDER_DRAGON_GROWL, SoundSource.HOSTILE, 1.5f, 1.5f);
        ItemEntity staff = new ItemEntity(level, f.boss.getX(), f.boss.getY() + 0.5, f.boss.getZ(), SKeys.staff());
        staff.setUnlimitedLifetime();
        staff.setGlowingTag(true);
        com.github.xandergos.terraindiffusionmc.compat.mc.McCompat.neverHurt(staff);
        level.addFreshEntity(staff);
        SKeys.owe(level, f.p, f.hurt);
        SWar.say(fighters(level, f.p), "The White Sorcerer is beaten. His staff lies where he fell, and everybody who wounded him has the keys to the treasury.", ChatFormatting.GOLD);
        leave(f);
        FIGHTS.remove(f.p.id());
    }
}
