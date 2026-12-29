package com.github.xandergos.terraindiffusionmc.underkingdom;

import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Set;
import java.util.function.Supplier;

/**
 * Keeps the machinery of the great gate whole: the drawbridge with its chains and the three portcullises cannot be mined, blown
 * up or pushed away. They only move by the levers of the control room. In creative mode they can still be taken down.
 */
public final class KGuard {
    /** What the bridge and the portcullises are made of; everything else is let through before anything is looked up. */
    private static final Supplier<Set<Block>> PARTS = new Supplier<>() {
        private Set<Block> parts;

        @Override
        public Set<Block> get() {
            if (parts == null) {
                Set<Block> s = new java.util.HashSet<>();
                for (String n : new String[]{"waxed_oxidized_cut_copper", "waxed_oxidized_copper_grate", "waxed_copper_bulb", "crimson_planks", "crimson_hyphae", "iron_chain", "iron_bars", "lightning_rod"}) s.add(KBlocks.state(n).getBlock());
                parts = s;
            }
            return parts;
        }
    };

    private KGuard() {
    }

    static void register() {
        PlayerBlockBreakEvents.BEFORE.register((level, player, pos, state, entity) -> {
            if (player.hasInfiniteMaterials() || !holds(level, pos, state)) return true;
            player.sendOverlayMessage(Component.literal("The machinery of the great gate does not give way."));
            return false;
        });
    }

    /** Whether a block is part of the drawbridge or of a portcullis of a great gate. */
    public static boolean holds(Level level, BlockPos pos, BlockState state) {
        if (!(level instanceof ServerLevel server) || level.dimension() != Level.OVERWORLD || pos.getY() > GPlan.SEA || !PARTS.get().contains(state.getBlock())) return false;
        GPlan p = KDeeds.planAt(server, pos);
        return p != null && machine(p.u(pos.getX(), pos.getZ()), pos.getY() - p.F, p.v(pos.getX(), pos.getZ()) - p.Rw);
    }

    /** The room the drawbridge and the portcullises move in, in the frame of the gate. */
    static boolean machine(int u, int y, int v) {
        int au = Math.abs(u);
        if (v >= GGate.HINGE && v <= GGate.HINGE + GGate.SPAN) return au <= 8 && y >= 0 && y <= GGate.WHEEL;
        return au <= 7 && y >= 1 && y <= GGate.crest(u, 14) && (v == 8 || v == -8 || v == -GGate.INNER - 1);
    }
}
