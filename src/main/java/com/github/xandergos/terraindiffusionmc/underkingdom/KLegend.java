package com.github.xandergos.terraindiffusionmc.underkingdom;

import com.github.xandergos.terraindiffusionmc.compat.mc.McCompat;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * The weapons of the eight great warriors and what each of them can do that no other weapon can. The powers live on the server and show
 * themselves with vanilla particles, sounds and effects, so a client needs nothing. Whatever reaches further than the target
 * only touches monsters: no player, villager or pet is ever hit by it.
 */
final class KLegend {
    private static final String TAG = "ttd_legend";

    /** The name of a weapon, its colour, what the crown says about it and what it does. */
    enum Arm {
        MOUNTAINFALL("Mountainfall", ChatFormatting.GOLD, "The hammer that first made the wall ring.", "Smash: a shockwave throws back every monster around."),
        LAST_SILENCE("Last Silence", ChatFormatting.DARK_RED, "Nobody ever heard it drawn twice.", "Kill: unseen and swift for six seconds."),
        UNDERTOW("Undertow", ChatFormatting.AQUA, "What it catches comes home.", "Hit: drags the target back to whoever threw it."),
        EMBERFELL("Emberfell", ChatFormatting.RED, "The wall was closed by its light.", "Hit: sets the target and the monsters around it on fire."),
        DAWNKEEPER("Dawnkeeper", ChatFormatting.YELLOW, "The only morning the kingdom ever had.", "Kill: heals two hearts."),
        STONEBREAKER("Stonebreaker", ChatFormatting.LIGHT_PURPLE, "It opened the way down to the fire.", "Mines three by three. Sneak to mine one block."),
        WINTERFANG("Winterfang", ChatFormatting.BLUE, "Cold as a verdict.", "Hit: freezes and slows the target."),
        KINGSREACH("Kingsreach", ChatFormatting.GREEN, "It came back out of the dark alone.", "Charge from the saddle: strikes half as hard again.");

        final String title, story, power;
        final ChatFormatting colour;

        Arm(String title, ChatFormatting colour, String story, String power) {
            this.title = title;
            this.colour = colour;
            this.story = story;
            this.power = power;
        }
    }

    /** Set while a power does its own damage or digging, which must not call the power again. */
    private static boolean busy;

    private KLegend() {
    }

    /** Turns an item into the weapon of one of the eight. It never breaks and does not burn. */
    static void forge(ItemStack stack, Arm arm, String owner) {
        CompoundTag tag = new CompoundTag();
        tag.putString(TAG, arm.name());
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        stack.set(DataComponents.CUSTOM_NAME, Component.literal(arm.title).withStyle(s -> s.withColor(arm.colour).withBold(true).withItalic(false)));
        stack.set(DataComponents.RARITY, Rarity.EPIC);
        stack.set(DataComponents.UNBREAKABLE, net.minecraft.util.Unit.INSTANCE);
        stack.set(DataComponents.LORE, new ItemLore(List.of(
                Component.literal("\"" + arm.story + "\"").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC),
                Component.literal(arm.power).withStyle(s -> s.withColor(arm.colour).withItalic(false)),
                Component.literal("Carried by " + owner + ". There is no other.").withStyle(s -> s.withColor(ChatFormatting.DARK_GRAY).withItalic(false)))));
    }

    private static Arm arm(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return null;
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        if (data == null) return null;
        String name = data.copyTag().getStringOr(TAG, "");
        if (name.isEmpty()) return null;
        for (Arm a : Arm.values()) if (a.name().equals(name)) return a;
        return null;
    }

    static void register() {
        ServerLivingEntityEvents.AFTER_DAMAGE.register((target, source, base, taken, blocked) -> {
            if (!busy && !blocked && taken > 0) guarded(() -> hit(target, source, taken));
        });
        ServerLivingEntityEvents.AFTER_DEATH.register((target, source) -> {
            if (busy) return;
            // a killing blow counts as a hit too
            guarded(() -> {
                hit(target, source, 0);
                kill(target, source);
            });
        });
        PlayerBlockBreakEvents.AFTER.register((level, player, pos, state, entity) -> {
            if (!busy && level instanceof ServerLevel server && player instanceof ServerPlayer p && !p.isShiftKeyDown() && arm(p.getMainHandItem()) == Arm.STONEBREAKER) guarded(() -> dig(server, p, pos, state));
        });
    }

    private static void guarded(Runnable power) {
        busy = true;
        try {
            power.run();
        } finally {
            busy = false;
        }
    }

    private static void hit(LivingEntity target, DamageSource source, float taken) {
        if (!(target.level() instanceof ServerLevel level) || !(source.getEntity() instanceof LivingEntity user) || user == target) return;
        Arm arm = arm(source.getWeaponItem());
        if (arm == null) return;
        Vec3 at = target.position();
        double mid = target.getY() + target.getBbHeight() / 2;
        switch (arm) {
            case MOUNTAINFALL -> {
                if (!source.is(DamageTypes.MACE_SMASH)) return;
                for (LivingEntity e : around(level, target, user, 7)) {
                    Vec3 away = e.position().subtract(at).multiply(1, 0, 1);
                    double far = Math.max(0.5, away.length()), force = 1.9 * (1 - far / 9);
                    Vec3 push = far < 0.6 ? Vec3.ZERO : away.normalize().scale(force);
                    e.setDeltaMovement(push.x, 0.55, push.z);
                    McCompat.sendSpeed(e);
                }
                for (int ring = 2; ring <= 6; ring += 2) for (int i = 0; i < ring * 5; i++) {
                    double a = 2 * Math.PI * i / (ring * 5);
                    show(level, ParticleTypes.CLOUD, at.x + Math.cos(a) * ring, at.y + 0.2, at.z + Math.sin(a) * ring, 1, 0.1, 0.02);
                }
                show(level, ParticleTypes.GUST_EMITTER_SMALL, at.x, at.y + 0.3, at.z, 1, 0, 0);
                sound(level, target, SoundEvents.MACE_SMASH_GROUND_HEAVY, 1.6f, 0.6f);
            }
            case UNDERTOW -> {
                Vec3 back = user.position().subtract(at);
                double far = back.horizontalDistance();
                if (far > 2) {
                    // fast enough to land about two blocks in front of the wielder, never past them
                    double speed = Math.min(2.6, (far - 1.5) * 0.17 + 0.25);
                    Vec3 pull = back.multiply(1, 0, 1).normalize().scale(speed);
                    target.setDeltaMovement(pull.x, Math.min(1.1, 0.35 + Math.max(0, back.y) * 0.12), pull.z);
                    McCompat.sendSpeed(target);
                }
                for (int i = 0; i < 12; i++) show(level, ParticleTypes.SPLASH, at.x + back.x * i / 12, mid + back.y * i / 12, at.z + back.z * i / 12, 6, 0.2, 0.1);
                show(level, ParticleTypes.NAUTILUS, at.x, mid, at.z, 20, 0.4, 0.3);
                sound(level, target, SoundEvents.PLAYER_SPLASH_HIGH_SPEED, 1f, 0.7f);
            }
            case EMBERFELL -> {
                target.igniteForSeconds(6);
                for (LivingEntity e : around(level, target, user, 4)) {
                    e.igniteForSeconds(5);
                    show(level, ParticleTypes.FLAME, e.getX(), e.getY() + e.getBbHeight() / 2, e.getZ(), 10, 0.3, 0.03);
                }
                show(level, ParticleTypes.FLAME, at.x, mid, at.z, 30, 0.4, 0.08);
                sound(level, target, SoundEvents.FIRECHARGE_USE, 0.9f, 0.8f);
            }
            case WINTERFANG -> {
                target.setTicksFrozen(target.getTicksRequiredToFreeze() + 200);
                target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 100, 2), user);
                show(level, ParticleTypes.SNOWFLAKE, at.x, mid, at.z, 40, 0.5, 0.05);
                sound(level, target, SoundEvents.PLAYER_HURT_FREEZE, 1f, 0.9f);
                sound(level, target, SoundEvents.GLASS_BREAK, 0.5f, 1.5f);
            }
            case KINGSREACH -> {
                if (user.getVehicle() == null || !user.isUsingItem() || taken <= 0 || !target.isAlive()) return;
                McCompat.endInvulnerableTime(target);
                target.hurtServer(level, user instanceof Player p ? level.damageSources().playerAttack(p) : level.damageSources().mobAttack(user), taken * 0.5f);
                show(level, ParticleTypes.CRIT, at.x, mid, at.z, 30, 0.4, 0.4);
                sound(level, target, SoundEvents.HORSE_GALLOP, 1.2f, 0.8f);
            }
            default -> {
            }
        }
    }

    private static void kill(LivingEntity target, DamageSource source) {
        if (!(target.level() instanceof ServerLevel level) || !(source.getEntity() instanceof LivingEntity user) || user == target) return;
        Arm arm = arm(source.getWeaponItem());
        if (arm == Arm.LAST_SILENCE) {
            user.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 120, 0, false, false, true));
            user.addEffect(new MobEffectInstance(MobEffects.SPEED, 120, 1, false, false, true));
            // whoever was after the wielder loses the track
            for (Mob m : level.getEntitiesOfClass(Mob.class, user.getBoundingBox().inflate(24))) if (m.getTarget() == user) m.setTarget(null);
            show(level, ParticleTypes.SMOKE, user.getX(), user.getY() + 1, user.getZ(), 40, 0.4, 0.02);
            sound(level, user, SoundEvents.ILLUSIONER_MIRROR_MOVE, 0.7f, 0.6f);
        } else if (arm == Arm.DAWNKEEPER) {
            user.heal(4);
            show(level, ParticleTypes.HEART, user.getX(), user.getY() + 2, user.getZ(), 4, 0.4, 0);
            show(level, ParticleTypes.END_ROD, target.getX(), target.getY() + 0.8, target.getZ(), 25, 0.3, 0.06);
            sound(level, user, SoundEvents.AMETHYST_BLOCK_CHIME, 1.2f, 1.2f);
        }
    }

    /** The monsters around a target. */
    private static List<LivingEntity> around(ServerLevel level, LivingEntity target, LivingEntity user, double reach) {
        return level.getEntitiesOfClass(LivingEntity.class, target.getBoundingBox().inflate(reach, 3, reach), e -> e instanceof Enemy && e != target && e != user && e.isAlive() && e.distanceTo(target) <= reach);
    }

    /** The eight blocks around a mined one, across the way the miner looks. Each goes through the game's own rules for digging. */
    private static void dig(ServerLevel level, ServerPlayer p, BlockPos pos, BlockState mined) {
        ItemStack pick = p.getMainHandItem();
        if (!pick.isCorrectToolForDrops(mined)) return;
        Direction.Axis axis = Direction.getApproximateNearest(p.getLookAngle()).getAxis();
        float most = Math.max(3, mined.getDestroySpeed(level, pos) * 1.5f);
        int broken = 0;
        for (int a = -1; a <= 1; a++) for (int b = -1; b <= 1; b++) {
            if (a == 0 && b == 0) continue;
            BlockPos q = axis == Direction.Axis.Y ? pos.offset(a, 0, b) : axis == Direction.Axis.X ? pos.offset(0, a, b) : pos.offset(a, b, 0);
            BlockState s = level.getBlockState(q);
            float hard = s.getDestroySpeed(level, q);
            // nothing with contents, nothing much harder than the block that was mined
            if (s.isAir() || hard < 0 || hard > most || s.hasBlockEntity() || !pick.isCorrectToolForDrops(s)) continue;
            if (p.gameMode.destroyBlock(q)) broken++;
        }
        if (broken > 0) show(level, ParticleTypes.CRIT, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 12, 0.6, 0.1);
    }

    private static void show(ServerLevel level, ParticleOptions what, double x, double y, double z, int n, double wide, double speed) {
        level.sendParticles(what, x, y, z, n, wide, wide, wide, speed);
    }

    private static void sound(ServerLevel level, LivingEntity at, SoundEvent what, float loud, float pitch) {
        level.playSound(null, at.blockPosition(), what, SoundSource.PLAYERS, loud, pitch);
    }
}
