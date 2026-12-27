package com.github.xandergos.terraindiffusionmc.shaft;

import com.github.xandergos.terraindiffusionmc.config.TerrainDiffusionConfig;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.MoveTowardsRestrictionGoal;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.phys.AABB;
import org.jspecify.annotations.Nullable;

import java.util.Set;

/**
 * Event-driven mineshaft tower encounters, with no Trial Spawners and no per-tick entity scans:
 * <ul>
 *   <li><b>Lazy squads</b>: once a second, only players standing inside a tower's 13x13 footprint
 *   are checked. Reaching an unvisited landing spawns 3-5 equipped vanilla guards there, tagged
 *   {@code ttd_tower:<id>:floor:<n>}, and records how many in {@link ShaftState}. Towers nobody
 *   has entered hold no entities at all.</li>
 *   <li><b>Clear detection</b>: {@code AFTER_DEATH} counts a tagged guard down on the tick it
 *   dies; at 0 the landing unlocks with a bell and door sound and an action-bar message. While a
 *   player stands on a landing that is still locked, its guards are recounted every 10 seconds
 *   (inside that landing's box only), so guards removed without dying (despawn, /kill of the
 *   chunk, peaceful) can't keep it locked.</li>
 *   <li><b>Hoist Bell</b>: right-click a landing's bell to ride down to the next landing,
 *   sneak + right-click to ride up; the target must be unlocked. The player is teleported onto that
 *   landing's static hoist cab with chain and piston sounds. Nothing runs while no bell is used.</li>
 * </ul>
 * Everything is server-side with vanilla blocks, entities, sounds and messages.
 */
public final class ShaftEncounters {
    static final String TAG_PREFIX = "ttd_tower:";
    /** Plain tag for selectors (@e[tag=ttd_shaft_guard]); the colon tag can't be typed in a selector. */
    static final String GUARD_TAG = "ttd_shaft_guard";
    private static final int CHECK_TICKS = 20;
    private static final int RECOUNT_TICKS = 200;

    private ShaftEncounters() {
    }

    static void register() {
        ServerTickEvents.END_SERVER_TICK.register(ShaftEncounters::tick);
        ServerLivingEntityEvents.AFTER_DEATH.register(ShaftEncounters::afterDeath);
        UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
            if (level.isClientSide() || !(player instanceof ServerPlayer sp)) return InteractionResult.PASS;
            if (!level.getBlockState(hit.getBlockPos()).is(Blocks.BELL)) return InteractionResult.PASS;
            return ringHoistBell(sp, (ServerLevel) level, hit.getBlockPos());
        });
    }

    // ------------------------------------------------------------------------------------------

    /** The tower whose 13x13 core contains {@code pos}, or null. */
    static @Nullable ShaftLayout towerAt(ServerLevel level, BlockPos pos) {
        Structure structure = level.registryAccess().lookupOrThrow(Registries.STRUCTURE).getValue(ShaftRegistry.TOWER_ID);
        if (structure == null) return null;
        StructureStart start = com.github.xandergos.terraindiffusionmc.compat.mc.McCompat.structureWithPieceAt(level.structureManager(), pos, structure);
        if (start == null || !start.isValid()) return null;
        for (StructurePiece piece : start.getPieces()) {
            if (piece instanceof ShaftTowerPiece t && piece.getBoundingBox().isInside(pos)) return t.layout();
        }
        return null;
    }

    static ShaftState state(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(ShaftState.TYPE);
    }

    private static void tick(MinecraftServer server) {
        if (server.getTickCount() % CHECK_TICKS != 0) return;
        if (!TerrainDiffusionConfig.shaftGuardsEnabled()) return;
        boolean recount = server.getTickCount() % RECOUNT_TICKS == 0;
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (player.isSpectator()) continue;
            ServerLevel level = player.level();
            BlockPos pos = player.blockPosition();
            ShaftLayout tower = towerAt(level, pos);
            if (tower == null) continue;
            leash(level, tower, pos.getY());
            int f = tower.floorForFeet(pos.getY());
            if (f <= 0) continue;
            ShaftState st = state(level);
            int alive = st.alive(tower.id(), f, tower.floorCount());
            if (alive == ShaftState.UNVISITED) {
                spawnSquad(level, tower, f, st, player);
            } else if (alive > 0 && recount) {
                int n = countGuards(level, tower, f);
                if (n < alive) {
                    st.set(tower.id(), f, tower.floorCount(), n);
                    if (n == 0) unlock(level, tower, f);
                }
            }
        }
    }

    static String tag(ShaftLayout tower, int floor) {
        return TAG_PREFIX + tower.id() + ":floor:" + floor;
    }

    private static AABB floorBox(ShaftLayout tower, int f) {
        int y = tower.floorY(f);
        return new AABB(tower.cx() - 7, y - 8, tower.cz() - 7, tower.cx() + 8, y + 12, tower.cz() + 8);
    }

    private static int countGuards(ServerLevel level, ShaftLayout tower, int f) {
        String tag = tag(tower, f);
        return level.getEntitiesOfClass(Mob.class, floorBox(tower, f), m -> m.isAlive() && m.entityTags().contains(tag)).size();
    }

    /** Landing deck cells (local) where guards stand. */
    private static final int[][] SPOTS = {{4, 4}, {5, 5}, {4, 5}, {5, 4}, {2, 2}, {3, 3}, {2, 1}, {1, 2}};

    static int spawnSquad(ServerLevel level, ShaftLayout tower, int f, ShaftState st, @Nullable ServerPlayer trigger) {
        if (level.getDifficulty() == Difficulty.PEACEFUL) {
            st.set(tower.id(), f, tower.floorCount(), 0);
            return 0;
        }
        RandomSource rnd = RandomSource.create(level.getSeed() ^ ((long) tower.cx() << 20) ^ tower.cz() ^ (f * 31L));
        int count = 3 + rnd.nextInt(3);
        int y = tower.floorY(f) + 1;
        float depth = f / (float) Math.max(1, tower.floorCount() - 1);
        String tag = tag(tower, f);
        int spawned = 0;
        for (int i = 0; i < count; i++) {
            int[] spot = SPOTS[(i + rnd.nextInt(SPOTS.length)) % SPOTS.length];
            BlockPos pos = new BlockPos(tower.cx() + spot[0], y, tower.cz() + spot[1]);
            Mob guard = makeGuard(level, depth, rnd, pos);
            if (guard == null) continue;
            guard.addTag(tag);
            guard.addTag(GUARD_TAG);
            keepOnLanding(guard, tower, f);
            guard.setPersistenceRequired();
            guard.setCustomName(Component.literal("Shaft Guard"));
            level.addFreshEntityWithPassengers(guard);
            spawned++;
        }
        st.set(tower.id(), f, tower.floorCount(), spawned);
        level.playSound(null, new BlockPos(tower.cx(), y, tower.cz()), SoundEvents.RAID_HORN.value(), SoundSource.HOSTILE, 0.6f, 1.4f);
        if (trigger != null) trigger.sendOverlayMessage(Component.literal("Shaft guards on landing " + f + "! Clear them to unlock its Hoist Bell."));
        if (spawned == 0) unlock(level, tower, f);
        return spawned;
    }

    /** Home radius around the landing deck centre. */
    private static final int HOME_RADIUS = 4;
    /** Blocks above or below its landing a guard may stray before it is walked back. */
    private static final double LEASH_DY = 2.5;
    /** Beyond this it is put straight back on its landing. */
    private static final double SNAP_DY = 8;

    private static BlockPos home(ShaftLayout tower, int f) {
        return new BlockPos(tower.cx() + 3, tower.floorY(f) + 1, tower.cz() + 3);
    }

    /**
     * Ties a guard to its landing. Left alone, guards wandered off up (and down) the stairway, the
     * only walkable way off the deck. The home stops random strolls and chases outside it; the
     * extra goal walks a guard back when it ends up outside anyway.
     */
    static void keepOnLanding(Mob guard, ShaftLayout tower, int f) {
        guard.setHomeTo(home(tower, f), HOME_RADIUS);
        if (guard instanceof PathfinderMob pm) pm.getGoalSelector().addGoal(4, new MoveTowardsRestrictionGoal(pm, 1.0));
    }

    /**
     * Every check: guards of this tower near the player that have left their landing are walked
     * back (or, far off, put back). Covers guards from before 3.14.3 and ones reloaded from disk,
     * which have no return goal.
     */
    static int leash(ServerLevel level, ShaftLayout tower, int playerY) {
        int moved = 0;
        AABB box = new AABB(tower.cx() - 7, playerY - 48, tower.cz() - 7, tower.cx() + 8, playerY + 48, tower.cz() + 8);
        for (Mob mob : level.getEntitiesOfClass(Mob.class, box, m -> m.isAlive() && m.entityTags().contains(GUARD_TAG))) {
            int f = guardFloor(mob, tower);
            if (f < 0) continue;
            BlockPos home = home(tower, f);
            if (!mob.hasHome()) mob.setHomeTo(home, HOME_RADIUS);
            double dy = mob.getY() - home.getY();
            if (Math.abs(dy) < LEASH_DY) continue;
            LivingEntity target = mob.getTarget();
            if (target != null && Math.abs(target.getY() - home.getY()) < LEASH_DY) continue; // fighting on the landing
            mob.setTarget(null);
            moved++;
            // Walk back; put back when far off or when there is no path (stuck on a ledge).
            if (Math.abs(dy) > SNAP_DY || !mob.getNavigation().moveTo(home.getX() + 0.5, home.getY(), home.getZ() + 0.5, 1.0)) {
                mob.getNavigation().stop();
                mob.teleportTo(home.getX() + 0.5, home.getY(), home.getZ() + 0.5);
            }
        }
        return moved;
    }

    /** The landing index from a guard's tower tag, or -1 when it guards another tower. */
    private static int guardFloor(Mob mob, ShaftLayout tower) {
        String prefix = TAG_PREFIX + tower.id() + ":floor:";
        for (String t : mob.entityTags()) {
            if (!t.startsWith(prefix)) continue;
            try {
                return Integer.parseInt(t.substring(prefix.length()));
            } catch (NumberFormatException e) {
                return -1;
            }
        }
        return -1;
    }

    private static @Nullable Mob makeGuard(ServerLevel level, float depth, RandomSource rnd, BlockPos pos) {
        int roll = rnd.nextInt(3);
        EntityType<? extends Mob> type;
        if (depth < 0.34f) type = roll == 0 ? EntityTypes.SKELETON : EntityTypes.ZOMBIE;
        else if (depth < 0.67f) type = roll == 0 ? EntityTypes.SKELETON : roll == 1 ? EntityTypes.ZOMBIE : EntityTypes.PILLAGER;
        else type = roll == 0 ? EntityTypes.PILLAGER : EntityTypes.VINDICATOR;
        Mob mob = type.create(level, EntitySpawnReason.STRUCTURE);
        if (mob == null) return null;
        mob.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, rnd.nextFloat() * 360f, 0f);
        mob.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), EntitySpawnReason.STRUCTURE, null);
        if (type == EntityTypes.ZOMBIE) {
            gear(mob, EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
            gear(mob, EquipmentSlot.MAINHAND, new ItemStack(depth < 0.34f ? Items.IRON_PICKAXE : Items.IRON_SWORD));
            if (depth >= 0.34f) gear(mob, EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
        } else if (type == EntityTypes.SKELETON) {
            gear(mob, EquipmentSlot.HEAD, new ItemStack(Items.CHAINMAIL_HELMET));
            if (depth >= 0.34f) gear(mob, EquipmentSlot.CHEST, new ItemStack(Items.CHAINMAIL_CHESTPLATE));
        } else if (type == EntityTypes.VINDICATOR) {
            gear(mob, EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_AXE));
            gear(mob, EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
        } else {
            gear(mob, EquipmentSlot.HEAD, new ItemStack(Items.CHAINMAIL_HELMET));
        }
        return mob;
    }

    private static void gear(Mob mob, EquipmentSlot slot, ItemStack stack) {
        mob.setItemSlot(slot, stack);
        mob.setDropChance(slot, 0.06f);
    }

    private static void afterDeath(LivingEntity entity, net.minecraft.world.damagesource.DamageSource source) {
        if (!(entity.level() instanceof ServerLevel level)) return;
        for (String t : entity.entityTags()) {
            if (!t.startsWith(TAG_PREFIX)) continue;
            // ttd_tower:<id>:floor:<n>
            String[] parts = t.split(":");
            if (parts.length != 4) return;
            int f;
            try {
                f = Integer.parseInt(parts[3]);
            } catch (NumberFormatException e) {
                return;
            }
            ShaftState st = state(level);
            int left = st.decrement(parts[1], f);
            if (left == 0) {
                ShaftLayout tower = towerAt(level, entity.blockPosition());
                if (tower == null) tower = towerAt(level, entity.blockPosition().above(2));
                if (tower != null && tower.id().equals(parts[1])) unlock(level, tower, f);
                else level.playSound(null, entity.blockPosition(), SoundEvents.BELL_BLOCK, SoundSource.BLOCKS, 1f, 1f);
            }
            return;
        }
    }

    private static void unlock(ServerLevel level, ShaftLayout tower, int f) {
        BlockPos bell = new BlockPos(tower.bellX(), tower.floorY(f) + 1, tower.bellZ());
        level.playSound(null, bell, SoundEvents.BELL_BLOCK, SoundSource.BLOCKS, 2f, 1f);
        level.playSound(null, bell, SoundEvents.IRON_DOOR_OPEN, SoundSource.BLOCKS, 1f, 0.8f);
        Component msg = Component.literal("Landing " + f + " cleared: its Hoist Bell is unlocked.");
        for (ServerPlayer p : level.players()) {
            if (p.distanceToSqr(bell.getX(), bell.getY(), bell.getZ()) < 48 * 48) p.sendOverlayMessage(msg);
        }
    }

    // ------------------------------------------------------------------------------------------

    private static InteractionResult ringHoistBell(ServerPlayer player, ServerLevel level, BlockPos pos) {
        if (!TerrainDiffusionConfig.shaftHoistBellsEnabled()) return InteractionResult.PASS;
        ShaftLayout tower = towerAt(level, pos);
        if (tower == null || pos.getX() != tower.bellX() || pos.getZ() != tower.bellZ()) return InteractionResult.PASS;
        int f = tower.floorAtY(pos.getY() - 1);
        if (f < 0) return InteractionResult.PASS;
        boolean up = player.isShiftKeyDown();
        int step = up ? -1 : 1;
        ShaftState st = state(level);
        level.playSound(null, pos, SoundEvents.BELL_BLOCK, SoundSource.BLOCKS, 1f, up ? 1.2f : 0.8f);
        int adjacent = f + step;
        if (adjacent < 0 || adjacent >= tower.floorCount()) {
            player.sendOverlayMessage(Component.literal(up ? "This is the top landing." : "This is the bottom landing."));
            return InteractionResult.SUCCESS;
        }
        // Skip locked landings: ride to the nearest cleared one in that direction.
        int target = adjacent;
        while (target >= 0 && target < tower.floorCount() && st.alive(tower.id(), target, tower.floorCount()) != 0) target += step;
        if (target < 0 || target >= tower.floorCount()) {
            int alive = st.alive(tower.id(), adjacent, tower.floorCount());
            player.sendOverlayMessage(Component.literal("No unlocked landing " + (up ? "above" : "below") + ". Landing " + adjacent
                    + (alive == ShaftState.UNVISITED ? " is locked: reach it on foot and clear its guards first."
                    : " is locked: " + alive + " guard" + (alive == 1 ? "" : "s") + " left.")));
            return InteractionResult.SUCCESS;
        }
        level.playSound(null, player.blockPosition(), SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 1f, 0.7f);
        level.playSound(null, player.blockPosition(), SoundEvents.PISTON_EXTEND, SoundSource.BLOCKS, 0.7f, 0.6f);
        double tx = tower.cx() + 0.5, ty = tower.floorY(target) + 1, tz = tower.cz() + 0.5;
        player.teleportTo(level, tx, ty, tz, Set.of(), player.getYRot(), player.getXRot(), true);
        BlockPos dest = BlockPos.containing(tx, ty, tz);
        level.playSound(null, dest, SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 1f, 0.9f);
        level.playSound(null, dest, SoundEvents.PISTON_CONTRACT, SoundSource.BLOCKS, 0.7f, 0.6f);
        player.sendOverlayMessage(Component.literal("Hoist: landing " + target + " (y " + tower.floorY(target) + ")"));
        return InteractionResult.SUCCESS;
    }

}
