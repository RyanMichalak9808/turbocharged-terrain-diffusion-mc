package com.github.xandergos.terraindiffusionmc.client.jei;

import com.github.xandergos.terraindiffusionmc.TerrainDiffusionMc;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import jeresources.api.IDungeonRegistry;
import jeresources.api.IJERAPI;
import jeresources.api.IJERPlugin;
import net.minecraft.core.HolderLookup;
import net.minecraft.resources.RegistryOps;
import net.minecraft.world.level.storage.loot.LootTable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Lists the chests of TTD's structures on Just Enough Resources' dungeon loot page. The loot tables
 * are read from TTD's own jar, because a server never sends its loot tables to players. For the same
 * reason the part of a chest that comes from a random vanilla chest is left out; JER lists those itself.
 */
public final class TtdJerPlugin implements IJERPlugin {
    private static final Logger LOG = LoggerFactory.getLogger(TtdJerPlugin.class);

    /** Loot table path to the name shown in JER, which has room for about 19 letters. */
    private static final Map<String, String> CHESTS = new LinkedHashMap<>();

    static {
        CHESTS.put("underkingdom/house", "Underkingdom House");
        CHESTS.put("underkingdom/barrel", "Underkingdom Barrel");
        CHESTS.put("underkingdom/smith", "Underkingdom Smith");
        CHESTS.put("underkingdom/library", "Underkingdom Library");
        CHESTS.put("underkingdom/tower", "Underkingdom Tower");
        CHESTS.put("underkingdom/palace", "Underkingdom Keep");
        CHESTS.put("underkingdom/throne", "Underkingdom Throne");
        CHESTS.put("underkingdom/royal_chest", "Royal Chest");
        CHESTS.put("underkingdom/royal_vault", "Royal Vault");
        CHESTS.put("underkingdom/forge", "Great Forge");
        CHESTS.put("underkingdom/forge_legend", "Forge Legends");
        CHESTS.put("underkingdom/dungeon", "Kingdom Dungeon");
        CHESTS.put("underkingdom/base", "Kingdom Fort");
        CHESTS.put("underkingdom/watch", "Kingdom Outer Wall");
        CHESTS.put("underkingdom/inn", "Travelers' Inn");
        CHESTS.put("underkingdom/quarry", "Kingdom Quarry");
        CHESTS.put("mountain/miner", "Mountain Mine Camp");
        CHESTS.put("mountain/explorer", "Mountain Explorer");
        CHESTS.put("mountain/fossil_dig", "Mountain Fossil Dig");
    }

    @Override
    public void receive(IJERAPI jer) {
        IDungeonRegistry dungeons = jer.getDungeonRegistry();
        HolderLookup.Provider registries = jer.getLevel().registryAccess();
        CHESTS.forEach((path, name) -> {
            try {
                String category = TerrainDiffusionMc.MOD_ID + "/" + path;
                dungeons.registerCategory(category, name);
                dungeons.registerChest(category, read(path, registries));
            } catch (IOException | RuntimeException e) {
                LOG.warn("Could not list the loot of {} in Just Enough Resources", path, e);
            }
        });
    }

    private static LootTable read(String path, HolderLookup.Provider registries) throws IOException {
        String file = "/data/" + TerrainDiffusionMc.MOD_ID + "/loot_table/" + path + ".json";
        try (InputStream in = TtdJerPlugin.class.getResourceAsStream(file)) {
            if (in == null) throw new IOException("missing " + file);
            JsonObject json = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            JsonArray own = new JsonArray();
            for (JsonElement pool : json.getAsJsonArray("pools")) if (!drawsFromVanillaChest(pool)) own.add(pool);
            json.add("pools", own);
            return LootTable.DIRECT_CODEC.parse(RegistryOps.create(JsonOps.INSTANCE, registries), json).getOrThrow();
        }
    }

    private static boolean drawsFromVanillaChest(JsonElement pool) {
        for (JsonElement entry : pool.getAsJsonObject().getAsJsonArray("entries")) {
            if (entry.getAsJsonObject().get("type").getAsString().equals("minecraft:loot_table")) return true;
        }
        return false;
    }
}
