package com.github.xandergos.terraindiffusionmc.underkingdom;

import com.github.xandergos.terraindiffusionmc.TerrainDiffusionMc;
import com.github.xandergos.terraindiffusionmc.config.TerrainDiffusionConfig;
import com.github.xandergos.terraindiffusionmc.garrison.Garrison;
import com.github.xandergos.terraindiffusionmc.garrison.Side;
import com.github.xandergos.terraindiffusionmc.garrison.Troops;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Unit;
import net.minecraft.world.BossEvent;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The Fallen King, who lies in the royal tombs until somebody lays a block of gold on the lectern before the first king.
 * He fights with his sword, then calls bone guards, then the hall goes dark. Nearly dead, he lays the King's Curse on
 * whoever hurt him most: that player is blind for a while and cannot harm him, and only somebody else can land the last
 * blow on the kneeling king. If nobody does, he rises with half his health. Everybody who hurt him and has no crown yet
 * gets one, with a Royal Key. He can be called again and again.
 */
public final class KFallen {
    private static final String TAG = "ttd_fallen_king", CROWN = "ttd_crown", ROLL = "kingdom_crowns";
    private static final int ALONE = 200, LAST_STAND = 20 * 60 * 20;

    private static final class Fight {
        ServerLevel level;
        GPlan p;
        String id;
        Mob king;
        ServerBossEvent bar;
        final List<Mob> guards = new ArrayList<>();
        final Map<UUID, Float> hurt = new HashMap<>();
        int age, alone, waves, most, cleave = 100;
        /** End of the curse, and who bears it. */
        int kneelsUntil;
        @Nullable UUID cursed;
        boolean dark;
    }

    private static final Map<String, Fight> FIGHTS = new HashMap<>();
    private static final List<Entity> STALE = new ArrayList<>();
    private static final Map<UUID, Long> HINTED = new HashMap<>();

    private KFallen() {
    }

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(KFallen::tick);
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            FIGHTS.values().forEach(KFallen::leave);
            FIGHTS.clear();
            HINTED.clear();
        });
        ServerEntityEvents.ENTITY_LOAD.register((e, level) -> {
            if (e.entityTags().contains(TAG) && of(e) == null) STALE.add(e);
        });
        UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
            if (!(level instanceof ServerLevel server) || !(player instanceof ServerPlayer pl) || pl.isSpectator() || !pl.getItemInHand(hand).is(Items.GOLD_BLOCK) || !server.getBlockState(hit.getBlockPos()).is(Blocks.LECTERN)) return InteractionResult.PASS;
            GPlan p = KDeeds.planAt(server, hit.getBlockPos());
            if (p == null || !p.lower() || !TerrainDiffusionConfig.kingdomGuards() || !hit.getBlockPos().closerThan(tomb(p, -31, 1, 0), 2.5)) return InteractionResult.PASS;
            if (level.getDifficulty() == Difficulty.PEACEFUL || FIGHTS.containsKey(name(p))) return InteractionResult.FAIL;
            pl.getItemInHand(hand).consume(1, pl);
            rise(server, p);
            return InteractionResult.SUCCESS;
        });
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((e, source, amount) -> !e.entityTags().contains(TAG) || !(of(e) instanceof Fight f) || f.king != e || allowed(f, source, amount));
        ServerLivingEntityEvents.AFTER_DAMAGE.register((e, source, base, taken, blocked) -> {
            if (e.entityTags().contains(TAG) && of(e) instanceof Fight f && f.king == e && owner(source) instanceof ServerPlayer pl && taken > 0) f.hurt.merge(pl.getUUID(), taken, Float::sum);
        });
        ServerLivingEntityEvents.AFTER_DEATH.register((e, source) -> {
            if (e.entityTags().contains(TAG) && of(e) instanceof Fight f && f.king == e) won(f);
        });
        ServerLivingEntityEvents.ALLOW_DEATH.register((e, source, amount) -> !(e instanceof ServerPlayer pl) || source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY) || !lastStand(pl));
    }

    private static String name(GPlan p) {
        return p.cx + "_" + p.cz;
    }

    private static @Nullable Fight of(Entity e) {
        for (Fight f : FIGHTS.values()) if (f.king == e || f.guards.contains(e)) return f;
        return null;
    }

    /** A point of the hall of tombs in the world; u runs along the nave, 0 is its middle. */
    static BlockPos tomb(GPlan p, int u, int y, int v) {
        boolean below = GDeep.tombsBelow(p);
        if (!below) u += 93;
        int w = p.gate + p.west() & 3, r = w + 1 & 3;
        return new BlockPos(p.cx - GPlan.FORGE_WEST + GPlan.DX[r] * u + GPlan.DX[w] * v, p.F + p.dungeonFloor(p.levels - 1) - (below ? 15 : 0) + y, p.cz + GPlan.DZ[r] * u + GPlan.DZ[w] * v);
    }

    private static boolean here(GPlan p, Player pl) {
        BlockPos mid = tomb(p, 0, 0, 0), end = tomb(p, 40, 0, 19);
        return Math.abs(pl.getX() - mid.getX()) <= Math.abs(end.getX() - mid.getX()) && Math.abs(pl.getZ() - mid.getZ()) <= Math.abs(end.getZ() - mid.getZ()) && pl.getY() >= mid.getY() - 1 && pl.getY() <= mid.getY() + 11;
    }

    private static List<ServerPlayer> fighters(ServerLevel level, GPlan p) {
        List<ServerPlayer> out = new ArrayList<>();
        for (ServerPlayer pl : level.players()) if (pl.isAlive() && !pl.isSpectator() && !pl.hasInfiniteMaterials() && here(p, pl)) out.add(pl);
        return out;
    }

    private static void say(List<ServerPlayer> to, String text, ChatFormatting colour) {
        for (ServerPlayer pl : to) pl.sendSystemMessage(Component.literal(text).withStyle(colour));
    }

    private static boolean curse(ServerLevel level) {
        MinecraftServer s = level.getServer();
        return TerrainDiffusionConfig.kingsCurse() && (s.isDedicatedServer() || s.getPlayerCount() > 1);
    }

    private static void rise(ServerLevel level, GPlan p) {
        List<ServerPlayer> in = fighters(level, p);
        Fight f = new Fight();
        f.level = level;
        f.p = p;
        f.id = name(p);
        f.most = Math.max(1, in.size());
        BlockPos at = tomb(p, -27, 1, 0);
        Mob k = Troops.make(level, EntityTypes.WITHER_SKELETON, at, Side.TOMB);
        if (k == null) return;
        Troops.strength(k, Math.min(1024, 350 + 150 * f.most), 13, 1.15);
        Troops.set(k, Attributes.SCALE, 1.875);
        Troops.set(k, Attributes.KNOCKBACK_RESISTANCE, 0.95);
        Troops.set(k, Attributes.STEP_HEIGHT, 1.1);
        Troops.dress(k, Troops.gear(Items.NETHERITE_SWORD), Troops.gear(Items.GOLDEN_HELMET), Troops.gear(Items.NETHERITE_CHESTPLATE), Troops.gear(Items.GOLDEN_LEGGINGS), Troops.gear(Items.NETHERITE_BOOTS));
        k.setCustomName(Component.literal("The Fallen King"));
        k.setCustomNameVisible(true);
        k.addTag(TAG);
        k.setPersistenceRequired();
        f.king = k;
        f.bar = new ServerBossEvent(UUID.randomUUID(), Component.literal("The Fallen King"), BossEvent.BossBarColor.YELLOW, BossEvent.BossBarOverlay.NOTCHED_6);
        FIGHTS.put(f.id, f);
        level.addFreshEntity(k);
        level.sendParticles(ParticleTypes.SOUL, k.getX(), k.getY() + 2, k.getZ(), 80, 1, 2, 1, 0.1);
        level.playSound(null, at, SoundEvents.WITHER_SPAWN, SoundSource.HOSTILE, 1.5f, 0.6f);
        say(in, "\"Who pays gold to a dead man?\"", ChatFormatting.GOLD);
        if (curse(level) && in.size() < 2) say(in, "One alone cannot end him. Bring somebody.", ChatFormatting.GRAY);
    }

    private static @Nullable Entity owner(DamageSource source) {
        Entity e = source.getEntity();
        return e instanceof net.minecraft.world.entity.TamableAnimal pet && pet.getOwner() != null ? pet.getOwner() : e;
    }

    private static boolean allowed(Fight f, DamageSource source, float amount) {
        if (f.kneelsUntil > 0) {
            // only another player's own blow ends him; fire, explosions, pets and the cursed one's arrows do nothing
            if (!(source.getEntity() instanceof ServerPlayer pl) || pl.getUUID().equals(f.cursed)) return false;
            f.king.setHealth(0.5f);
            return true;
        }
        if (!curse(f.level) || f.king.getHealth() - amount > f.king.getMaxHealth() * 0.1f) return true;
        // the King's Curse
        if (owner(source) instanceof ServerPlayer pl) f.hurt.merge(pl.getUUID(), Math.min(amount, f.king.getHealth()), Float::sum);
        List<ServerPlayer> in = fighters(f.level, f.p);
        ServerPlayer worst = null;
        for (ServerPlayer pl : in) if (worst == null || f.hurt.getOrDefault(pl.getUUID(), 0f) > f.hurt.getOrDefault(worst.getUUID(), 0f)) worst = pl;
        int time = 200 + f.level.getRandom().nextInt(101);
        f.kneelsUntil = f.age + time;
        f.cursed = worst == null ? null : worst.getUUID();
        f.king.setHealth(f.king.getMaxHealth() * 0.05f);
        f.king.setNoAi(true);
        f.king.setGlowingTag(true);
        f.king.setShiftKeyDown(true);
        f.level.broadcastEntityEvent(f.king, (byte) 35);
        f.level.playSound(null, f.king.blockPosition(), SoundEvents.TOTEM_USE, SoundSource.HOSTILE, 2f, 0.5f);
        if (worst != null) {
            worst.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, time, 0, false, false, true));
            worst.sendSystemMessage(Component.literal("The King's Curse is on you. You cannot hurt him now: somebody else has to.").withStyle(ChatFormatting.DARK_RED));
            for (ServerPlayer pl : in) if (pl != worst) pl.sendSystemMessage(Component.literal("The king kneels, and " + worst.getScoreboardName() + " is cursed. Strike him down now!").withStyle(ChatFormatting.GOLD));
        }
        return false;
    }

    private static void tick(MinecraftServer server) {
        if (!STALE.isEmpty()) {
            STALE.forEach(Entity::discard);
            STALE.clear();
        }
        for (Fight f : List.copyOf(FIGHTS.values())) fight(f);
        if (server.getTickCount() % 40 != 17) return;
        owed(server);
        ServerLevel level = server.overworld();
        for (ServerPlayer pl : level.players()) {
            if (pl.isSpectator()) continue;
            if (crowned(pl)) wear(level, pl);
            if (!TerrainDiffusionConfig.kingdomGuards() || pl.getBlockY() > GPlan.SEA - 60 || level.getGameTime() - HINTED.getOrDefault(pl.getUUID(), -9999L) < 1200) continue;
            GPlan p = KDeeds.planAt(level, pl.blockPosition());
            if (p == null || !p.lower() || !here(p, pl) || FIGHTS.containsKey(name(p))) continue;
            HINTED.put(pl.getUUID(), level.getGameTime());
            pl.sendSystemMessage(Component.literal("The dead are listening. Lay a block of gold on the lectern before the first king, and he will rise.").withStyle(ChatFormatting.GRAY));
        }
    }

    private static void fight(Fight f) {
        ServerLevel level = f.level;
        List<ServerPlayer> in = fighters(level, f.p);
        Mob k = f.king;
        f.age++;
        f.alone = in.isEmpty() ? f.alone + 1 : 0;
        if (k.isRemoved() || !k.isAlive() || f.alone > ALONE || level.getDifficulty() == Difficulty.PEACEFUL) {
            leave(f);
            FIGHTS.remove(f.id);
            return;
        }
        if (in.size() > f.most) {
            float more = 150 * (in.size() - f.most), max = Math.min(1024, k.getMaxHealth() + more);
            Troops.set(k, Attributes.MAX_HEALTH, max);
            if (f.kneelsUntil == 0) k.setHealth(Math.min(max, k.getHealth() + more));
            f.most = in.size();
        }
        float part = k.getHealth() / k.getMaxHealth();
        f.bar.setProgress(Math.clamp(part, 0f, 1f));
        if (f.age % 10 == 0) {
            for (ServerPlayer pl : in) f.bar.addPlayer(pl);
            for (ServerPlayer pl : List.copyOf(f.bar.getPlayers())) if (!in.contains(pl)) f.bar.removePlayer(pl);
        }
        if (f.kneelsUntil > 0) {
            if (f.age % 5 == 0) level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, k.getX(), k.getY() + 1.5, k.getZ(), 20, 0.8, 1.2, 0.8, 0.02);
            if (f.age < f.kneelsUntil) return;
            f.kneelsUntil = 0;
            f.cursed = null;
            k.setNoAi(false);
            k.setShiftKeyDown(false);
            k.setGlowingTag(false);
            k.setHealth(k.getMaxHealth() * 0.5f);
            level.playSound(null, k.blockPosition(), SoundEvents.WITHER_SPAWN, SoundSource.HOSTILE, 1.5f, 0.8f);
            say(in, "The Fallen King rises again.", ChatFormatting.GRAY);
            return;
        }
        f.guards.removeIf(m -> !m.isAlive() || m.isRemoved());
        if (in.isEmpty()) return;
        // he never leaves his hall
        BlockPos mid = tomb(f.p, 0, 1, 0);
        if (f.age % 20 == 0) {
            BlockPos end = tomb(f.p, 38, 1, 19);
            if (Math.abs(k.getX() - mid.getX()) > Math.abs(end.getX() - mid.getX()) || Math.abs(k.getZ() - mid.getZ()) > Math.abs(end.getZ() - mid.getZ()) || Math.abs(k.getY() - mid.getY()) > 9) k.teleportTo(mid.getX() + 0.5, mid.getY(), mid.getZ() + 0.5);
            if (k.getTarget() == null || !in.contains(k.getTarget())) {
                ServerPlayer best = null;
                for (ServerPlayer pl : in) if (best == null || pl.distanceToSqr(k) < best.distanceToSqr(k)) best = pl;
                k.setTarget(best);
            }
        }
        if (f.waves == 0 && part < 0.66f || f.waves == 1 && part < 0.45f) {
            f.waves++;
            say(in, f.waves == 1 ? "\"Up, my guard. Once more.\"" : "\"Again!\"", ChatFormatting.GOLD);
            for (int i = 0; i < Math.min(9, 3 + f.most); i++) guard(f, tomb(f.p, -31 + i * 9 % 63, 1, i % 2 == 0 ? 6 : -6));
        }
        if (part < 0.33f) {
            if (!f.dark) {
                f.dark = true;
                say(in, "The lights of the hall go out.", ChatFormatting.GRAY);
                level.playSound(null, k.blockPosition(), SoundEvents.WARDEN_EMERGE, SoundSource.HOSTILE, 1.5f, 0.8f);
                Troops.set(k, Attributes.MOVEMENT_SPEED, k.getAttributeBaseValue(Attributes.MOVEMENT_SPEED) * 1.2);
            }
            if (f.age % 60 == 0) for (ServerPlayer pl : in) pl.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 140, 0, false, false));
        }
        if (--f.cleave <= 0) {
            f.cleave = part < 0.33f ? 90 : 130;
            cleave(f, in);
        }
    }

    /** A blow into the floor that throws everybody near him back. */
    private static void cleave(Fight f, List<ServerPlayer> in) {
        Mob k = f.king;
        boolean any = false;
        for (ServerPlayer pl : in) any |= pl.distanceToSqr(k) < 36;
        if (!any) return;
        f.level.sendParticles(ParticleTypes.EXPLOSION, k.getX(), k.getY() + 0.3, k.getZ(), 8, 2, 0.1, 2, 0);
        f.level.playSound(null, k.blockPosition(), SoundEvents.MACE_SMASH_GROUND_HEAVY, SoundSource.HOSTILE, 1.5f, 0.7f);
        for (ServerPlayer pl : in) {
            Vec3 d = new Vec3(pl.getX() - k.getX(), 0, pl.getZ() - k.getZ());
            if (d.length() > 6 || Math.abs(pl.getY() - k.getY()) > 3) continue;
            d = d.length() < 0.1 ? new Vec3(1, 0, 0) : d.normalize();
            pl.hurtServer(f.level, f.level.damageSources().mobAttack(k), 8);
            pl.push(d.x * 1.2, 0.5, d.z * 1.2);
            com.github.xandergos.terraindiffusionmc.compat.mc.McCompat.sendSpeed(pl);
        }
    }

    private static void guard(Fight f, BlockPos at) {
        Mob m = Troops.make(f.level, EntityTypes.SKELETON, at, Side.TOMB);
        if (m == null) return;
        Troops.strength(m, 30, 6, 1.15);
        Troops.dress(m, Troops.gear(Items.STONE_SWORD), Troops.gear(Items.GOLDEN_HELMET), ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY);
        m.setCustomName(Component.literal("Bone Guard"));
        m.addTag(TAG);
        m.setPersistenceRequired();
        f.guards.add(m);
        f.level.addFreshEntity(m);
        f.level.sendParticles(ParticleTypes.SOUL, m.getX(), m.getY() + 1, m.getZ(), 20, 0.4, 0.8, 0.4, 0.05);
    }

    private static void leave(Fight f) {
        f.bar.removeAllPlayers();
        f.guards.forEach(Entity::discard);
        if (f.king.isAlive()) f.king.discard();
    }

    private static void won(Fight f) {
        CompoundTag notes = Garrison.roll(f.level, ROLL).notes, owed = notes.getCompoundOrEmpty("owed"), have = notes.getCompoundOrEmpty("have");
        for (UUID id : f.hurt.keySet()) if (!have.contains(id.toString())) owed.putBoolean(id.toString(), true);
        notes.put("owed", owed);
        Garrison.changed(f.level);
        List<ServerPlayer> in = fighters(f.level, f.p);
        say(in, "The Fallen King is dust. Long may he rest.", ChatFormatting.GOLD);
        for (ServerPlayer pl : in) HINTED.put(pl.getUUID(), f.level.getServer().overworld().getGameTime() + 6000);
        leave(f);
        FIGHTS.remove(f.id);
        owed(f.level.getServer());
    }

    /** Hands out crowns as soon as their owners are there and alive. One for each player, ever. */
    private static void owed(MinecraftServer server) {
        CompoundTag notes = Garrison.roll(server.overworld(), ROLL).notes, owed = notes.getCompoundOrEmpty("owed");
        if (owed.isEmpty()) return;
        for (ServerPlayer pl : server.getPlayerList().getPlayers()) {
            String id = pl.getUUID().toString();
            if (!pl.isAlive() || !owed.contains(id)) continue;
            owed.remove(id);
            CompoundTag have = notes.getCompoundOrEmpty("have");
            have.putBoolean(id, true);
            notes.put("have", have);
            notes.put("owed", owed);
            Garrison.changed(server.overworld());
            for (ItemStack s : List.of(crown(), KVault.key(1))) if (!pl.getInventory().add(s)) pl.spawnAtLocation(pl.level(), s);
            AdvancementHolder a = server.getAdvancements().get(Identifier.fromNamespaceAndPath(TerrainDiffusionMc.MOD_ID, "underkingdom/fallen_king"));
            if (a != null) pl.getAdvancements().award(a, "done");
            pl.sendSystemMessage(Component.literal("You carry the crown of the Fallen King, and a Royal Key.").withStyle(ChatFormatting.GOLD));
        }
    }

    // ---- the crown ----

    static ItemStack crown() {
        ItemStack s = new ItemStack(Items.GOLDEN_HELMET);
        CompoundTag t = new CompoundTag();
        t.putBoolean(CROWN, true);
        s.set(DataComponents.CUSTOM_DATA, CustomData.of(t));
        s.set(DataComponents.ITEM_NAME, Component.literal("Crown of the Fallen King"));
        s.set(DataComponents.RARITY, Rarity.EPIC);
        s.set(DataComponents.UNBREAKABLE, Unit.INSTANCE);
        s.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
        // as strong as a netherite helmet
        s.set(DataComponents.ATTRIBUTE_MODIFIERS, new ItemStack(Items.NETHERITE_HELMET).get(DataComponents.ATTRIBUTE_MODIFIERS));
        List<Component> lore = new ArrayList<>();
        for (String l : new String[]{"Sight in the dark below ground.", "You and everybody near you work faster.", "Guards look away, and villagers trade for less.", "Once in twenty minutes it saves your life."}) lore.add(Component.literal(l).withStyle(ChatFormatting.GRAY));
        s.set(DataComponents.LORE, new ItemLore(lore));
        return s;
    }

    static boolean crowned(Player pl) {
        ItemStack s = pl.getItemBySlot(EquipmentSlot.HEAD);
        if (!s.is(Items.GOLDEN_HELMET)) return false;
        CustomData d = s.get(DataComponents.CUSTOM_DATA);
        return d != null && d.copyTag().contains(CROWN);
    }

    private static void wear(ServerLevel level, ServerPlayer pl) {
        if (pl.getY() < 63 && !level.canSeeSky(pl.blockPosition())) pl.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 320, 0, true, false));
        for (ServerPlayer o : level.players()) if (o.distanceToSqr(pl) < 24 * 24) o.addEffect(new MobEffectInstance(MobEffects.HASTE, 100, 0, true, false));
        if (pl.getY() <= GPlan.SEA && KDeeds.planAt(level, pl.blockPosition()) != null) pl.addEffect(new MobEffectInstance(MobEffects.HERO_OF_THE_VILLAGE, 100, 0, true, false));
    }

    private static boolean lastStand(ServerPlayer pl) {
        if (!crowned(pl)) return false;
        ServerLevel level = pl.level();
        CompoundTag notes = Garrison.roll(level, ROLL).notes, used = notes.getCompoundOrEmpty("stood");
        long now = level.getServer().overworld().getGameTime(), last = used.getLongOr(pl.getUUID().toString(), -LAST_STAND);
        if (now - last < LAST_STAND) return false;
        used.putLong(pl.getUUID().toString(), now);
        notes.put("stood", used);
        Garrison.changed(level);
        pl.setHealth(8);
        pl.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 200, 1));
        pl.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 200, 1));
        level.broadcastEntityEvent(pl, (byte) 35);
        pl.sendOverlayMessage(Component.literal("The crown has saved your life. It needs twenty minutes before it can do so again."));
        return true;
    }
}
