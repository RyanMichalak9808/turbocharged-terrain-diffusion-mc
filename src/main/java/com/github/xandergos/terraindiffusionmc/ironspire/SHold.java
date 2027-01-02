package com.github.xandergos.terraindiffusionmc.ironspire;

import com.github.xandergos.terraindiffusionmc.garrison.Garrison;
import com.github.xandergos.terraindiffusionmc.garrison.Garrison.Post;
import com.github.xandergos.terraindiffusionmc.garrison.Side;
import com.github.xandergos.terraindiffusionmc.garrison.Troops;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/** The army of one Ironspire: who stands where, how strong each is, and how many are left. */
final class SHold implements Garrison.Hold {
    static final int DARK = 0x1C1A1E, RUST = 0x3A2A24;
    private static final String[] TRADES = {"armorer", "weaponsmith", "cleric", "librarian"};

    final SPlan p;
    private final String id;
    private final List<Post> posts = new ArrayList<>();
    /** Posts that have to fall before Ironspire does. */
    final List<Post> army = new ArrayList<>();
    final List<List<Post>> levels = new ArrayList<>();

    SHold(SPlan p, List<SCanvas.Being> beings) {
        this.p = p;
        id = "ironspire/" + p.id();
        for (int l = 0; l < SPlan.LEVELS; l++) levels.add(new ArrayList<>());
        for (int i = 0; i < beings.size(); i++) {
            SCanvas.Being b = beings.get(i);
            if (b.kind().equals("stand")) continue;
            Post post = new Post(i, new BlockPos(b.x(), b.y() + p.G, b.z()), b.kind(), b.group());
            posts.add(post);
            if (b.group().equals("prison") || b.group().equals("pens") || b.group().equals("folk")) continue;
            army.add(post);
            if (b.group().startsWith("L")) levels.get(Integer.parseInt(b.group().substring(1))).add(post);
        }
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
        return switch (post.group()) {
            case "walk" -> 26;
            case "folk" -> 14;
            case "cocoon" -> 30;
            case "wall" -> p.old() ? 45 : 24;
            case "gate" -> 40;
            case "grounds" -> 48;
            case "deep" -> 36;
            case "prison" -> 12;
            case "pens" -> 5;
            default -> 16;
        };
    }

    /** The first levels wait for visitors; higher ones only once the way there is nearly open. */
    @Override
    public boolean manned(ServerLevel level, Post post) {
        // whoever is still in a cocoon breaks out when somebody comes close
        if (post.group().equals("cocoon")) return level.getNearestPlayer(post.pos().getX(), post.pos().getY(), post.pos().getZ(), 11, e -> e instanceof net.minecraft.world.entity.player.Player pl && !pl.hasInfiniteMaterials() && !pl.isSpectator()) != null;
        if (!post.group().startsWith("L")) return true;
        int l = Integer.parseInt(post.group().substring(1));
        return l <= Integer.numberOfTrailingZeros(~SWar.cleared(level, this)) + 1;
    }

    @Override
    public void fell(ServerLevel level, Post post, Mob mob, DamageSource source) {
        SWar.fell(level, this, post);
    }

    int left(Garrison.Roll roll, List<Post> of) {
        int n = 0;
        for (Post q : of) if (!roll.dead(q.index())) n++;
        return n;
    }

    @Override
    public @Nullable Mob muster(ServerLevel level, Post post) {
        if (post.kind().equals("captive")) {
            Villager v = Troops.make(level, EntityTypes.VILLAGER, post.pos(), Side.CAPTIVE);
            if (v == null) return null;
            v.setVillagerData(v.getVillagerData().withProfession(level.registryAccess(), ResourceKey.create(Registries.VILLAGER_PROFESSION,
                    Identifier.withDefaultNamespace(TRADES[post.index() % TRADES.length]))).withLevel(3));
            // keeps its trade for good
            v.setVillagerXp(70);
            return v;
        }
        if (post.kind().equals("servant")) {
            Villager v = Troops.make(level, EntityTypes.VILLAGER, post.pos(), Side.CAPTIVE);
            if (v != null) v.setVillagerData(v.getVillagerData().withProfession(level.registryAccess(), net.minecraft.world.entity.npc.villager.VillagerProfession.NITWIT));
            return v;
        }
        if (post.group().equals("cocoon")) {
            level.playSound(null, post.pos(), net.minecraft.sounds.SoundEvents.MUD_BREAK, net.minecraft.sounds.SoundSource.HOSTILE, 2f, 0.5f);
            level.playSound(null, post.pos(), net.minecraft.sounds.SoundEvents.SLIME_BLOCK_BREAK, net.minecraft.sounds.SoundSource.HOSTILE, 2f, 0.5f);
        }
        if (post.kind().equals("horse")) return horse(level, post.pos());
        double l = post.group().startsWith("L") ? 1 + 0.07 * (1 + Integer.parseInt(post.group().substring(1))) : 1;
        return soldier(level, post.kind(), post.pos(), l);
    }

    static @Nullable Mob horse(ServerLevel level, BlockPos pos) {
        Mob h = Troops.make(level, EntityTypes.ZOMBIE_HORSE, pos, Side.SPIRE);
        if (h == null) return null;
        Troops.wear(h, EquipmentSlot.BODY, Troops.gear(Items.IRON_HORSE_ARMOR));
        Troops.wear(h, EquipmentSlot.SADDLE, new ItemStack(Items.SADDLE));
        Troops.set(h, Attributes.MAX_HEALTH, 40);
        h.setHealth(40);
        Troops.set(h, Attributes.MOVEMENT_SPEED, 0.27);
        Troops.set(h, Attributes.JUMP_STRENGTH, 0.7);
        return h;
    }

    /** A soldier of the army; {@code strength} makes the ones higher up the tower tougher. */
    static @Nullable Mob soldier(ServerLevel level, String kind, BlockPos pos, double strength) {
        return switch (kind) {
            case "foot" -> {
                Mob m = Troops.make(level, EntityTypes.ZOMBIE, pos, Side.SPIRE);
                if (m == null) yield null;
                Troops.strength(m, 40 * strength, 5 * strength, 1.2);
                Item[] hand = {Items.IRON_SWORD, Items.IRON_AXE, Items.IRON_SPEAR, Items.STONE_AXE};
                Troops.dress(m, Troops.gear(hand[level.getRandom().nextInt(hand.length)]), Troops.gear(level.getRandom().nextInt(3) == 0 ? Items.CHAINMAIL_HELMET : Items.IRON_HELMET),
                        Troops.dyed(Items.LEATHER_CHESTPLATE, DARK), Troops.dyed(Items.LEATHER_LEGGINGS, RUST), Troops.dyed(Items.LEATHER_BOOTS, DARK));
                yield m;
            }
            case "sword" -> {
                Mob m = Troops.make(level, EntityTypes.WITHER_SKELETON, pos, Side.SPIRE);
                if (m == null) yield null;
                Troops.strength(m, 50 * strength, 6 * strength, 1.1);
                Troops.dress(m, Troops.gear(Items.IRON_SWORD), Troops.gear(Items.CHAINMAIL_HELMET), Troops.gear(Items.CHAINMAIL_CHESTPLATE), Troops.dyed(Items.LEATHER_LEGGINGS, DARK), ItemStack.EMPTY);
                yield m;
            }
            case "archer" -> {
                Mob m = Troops.make(level, EntityTypes.SKELETON, pos, Side.SPIRE);
                if (m == null) yield null;
                Troops.strength(m, 34 * strength, 4, 1.0);
                Troops.dress(m, Troops.gear(Items.BOW), Troops.dyed(Items.LEATHER_HELMET, DARK), Troops.dyed(Items.LEATHER_CHESTPLATE, DARK), ItemStack.EMPTY, Troops.dyed(Items.LEATHER_BOOTS, DARK));
                yield m;
            }
            case "crossbow" -> {
                Mob m = Troops.make(level, EntityTypes.PILLAGER, pos, Side.SPIRE);
                if (m == null) yield null;
                Troops.strength(m, 40 * strength, 5, 1.0);
                Troops.dress(m, Troops.gear(Items.CROSSBOW), Troops.gear(Items.CHAINMAIL_HELMET), ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY);
                yield m;
            }
            case "axe" -> {
                Mob m = Troops.make(level, EntityTypes.VINDICATOR, pos, Side.SPIRE);
                if (m == null) yield null;
                Troops.strength(m, 44 * strength, 5 * strength, 1.0);
                Troops.dress(m, Troops.gear(Items.IRON_AXE), Troops.gear(Items.CHAINMAIL_HELMET), ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY);
                yield m;
            }
            case "experiment" -> {
                Mob m = Troops.make(level, EntityTypes.ZOGLIN, pos, Side.SPIRE);
                if (m != null) Troops.strength(m, 90, 8, 1.0);
                if (m != null) Troops.set(m, Attributes.SCALE, 1.3);
                yield m;
            }
            case "beast" -> {
                Mob m = Troops.make(level, EntityTypes.RAVAGER, pos, Side.SPIRE);
                if (m != null) Troops.strength(m, 140 * strength, 12, 1.0);
                if (m != null) Troops.set(m, Attributes.KNOCKBACK_RESISTANCE, 0.85);
                yield m;
            }
            default -> {
                Mob m = Troops.make(level, EntityTypes.PIGLIN_BRUTE, pos, Side.SPIRE);
                if (m == null) yield null;
                Troops.strength(m, 110 * strength, 8 * strength, 0.95);
                Troops.set(m, Attributes.SCALE, 1.2);
                Troops.set(m, Attributes.KNOCKBACK_RESISTANCE, 0.8);
                Troops.dress(m, Troops.gear(Items.NETHERITE_AXE), Troops.gear(Items.NETHERITE_HELMET), Troops.gear(Items.NETHERITE_CHESTPLATE), ItemStack.EMPTY, ItemStack.EMPTY);
                yield m;
            }
        };
    }
}
