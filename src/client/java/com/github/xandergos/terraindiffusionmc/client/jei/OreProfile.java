package com.github.xandergos.terraindiffusionmc.client.jei;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * How much of the rock is one ore at each height, measured in generated test worlds with the default
 * settings ({@code assets/terrain-diffusion-mc/ore_profile.json}, made by {@code tools/ore-profile.py}).
 * {@code share} holds one value per {@code step} blocks from {@code minY} up, as ores per 1,000 blocks
 * of rock.
 */
record OreProfile(Block ore, Block deepslateOre, int minY, int step, float[] share) {
    private static final String FILE = "/assets/terrain-diffusion-mc/ore_profile.json";

    /** The profiles for the world whose lowest block is at {@code worldMinY}; each world scale has its own. */
    static List<OreProfile> forWorld(int worldMinY) throws IOException {
        List<OreProfile> found = new ArrayList<>();
        try (InputStream in = OreProfile.class.getResourceAsStream(FILE)) {
            if (in == null) throw new IOException("missing " + FILE);
            JsonObject root = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            JsonObject world = root.getAsJsonObject("worlds").getAsJsonObject(String.valueOf(worldMinY));
            if (world == null) return found;
            int step = root.get("step").getAsInt();
            for (String ore : world.keySet()) {
                JsonArray values = world.getAsJsonArray(ore);
                float[] share = new float[values.size()];
                for (int i = 0; i < share.length; i++) share[i] = values.get(i).getAsFloat();
                found.add(new OreProfile(block(ore + "_ore"), block("deepslate_" + ore + "_ore"), worldMinY, step, share));
            }
        }
        return found;
    }

    private static Block block(String name) {
        return BuiltInRegistries.BLOCK.getValue(Identifier.withDefaultNamespace(name));
    }

    float highest() {
        float max = 0;
        for (float s : share) max = Math.max(max, s);
        return max;
    }

    /** The heights around the best level where the ore is at least half as common as there. */
    int[] best() {
        float limit = highest() / 2;
        int best = 0;
        for (int i = 0; i < share.length; i++) if (share[i] > share[best]) best = i;
        int from = best, to = best;
        while (from > 0 && share[from - 1] >= limit) from--;
        while (to < share.length - 1 && share[to + 1] >= limit) to++;
        return heights(from, to);
    }

    /** The lowest and highest level with a worthwhile amount: at least a twentieth of the best level's. */
    int[] found() {
        float limit = highest() / 20;
        int from = 0, to = share.length - 1;
        while (from < to && share[from] < limit) from++;
        while (to > from && share[to] < limit) to--;
        return heights(from, to);
    }

    private int[] heights(int from, int to) {
        return new int[]{minY + from * step, minY + (to + 1) * step - 1};
    }
}
