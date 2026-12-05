package com.github.xandergos.terraindiffusionmc.shaft;

import com.github.xandergos.terraindiffusionmc.TerrainDiffusionMc;
import com.mojang.serialization.Codec;
import net.minecraft.resources.Identifier;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Saved per-world state of the mineshaft tower encounters: for each tower that a player has
 * entered, one number per guarded landing: {@link #UNVISITED} until a player first reaches it,
 * then the number of its guards still alive (0 = cleared and unlocked). The surface landing is
 * always unlocked. Towers nobody has visited have no entry and no entities.
 */
public final class ShaftState extends SavedData {
    public static final int UNVISITED = -1;

    private static final Codec<ShaftState> CODEC = Codec.unboundedMap(Codec.STRING, Codec.INT.listOf())
            .xmap(ShaftState::new, s -> s.towers);

    public static final SavedDataType<ShaftState> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(TerrainDiffusionMc.MOD_ID, "mineshaft_towers"),
            ShaftState::new, CODEC, DataFixTypes.LEVEL);

    private final Map<String, List<Integer>> towers = new HashMap<>();

    public ShaftState() {
    }

    private ShaftState(Map<String, List<Integer>> loaded) {
        loaded.forEach((k, v) -> towers.put(k, new ArrayList<>(v)));
    }

    private List<Integer> floors(String tower, int count) {
        List<Integer> l = towers.computeIfAbsent(tower, k -> new ArrayList<>());
        while (l.size() < count) l.add(l.isEmpty() ? 0 : UNVISITED);
        return l;
    }

    /** Guards alive on a landing, or {@link #UNVISITED}. Landing 0 (surface) is always 0. */
    public int alive(String tower, int floor, int count) {
        if (floor <= 0) return 0;
        List<Integer> l = towers.get(tower);
        return l == null || floor >= l.size() ? UNVISITED : l.get(floor);
    }

    public boolean unlocked(String tower, int floor, int count) {
        return alive(tower, floor, count) == 0;
    }

    public void set(String tower, int floor, int count, int alive) {
        floors(tower, count).set(floor, alive);
        setDirty();
    }

    /** One guard died: returns the new count, or -1 when the landing was not being tracked. */
    public int decrement(String tower, int floor) {
        List<Integer> l = towers.get(tower);
        if (l == null || floor <= 0 || floor >= l.size() || l.get(floor) <= 0) return -1;
        int n = l.get(floor) - 1;
        l.set(floor, n);
        setDirty();
        return n;
    }
}
