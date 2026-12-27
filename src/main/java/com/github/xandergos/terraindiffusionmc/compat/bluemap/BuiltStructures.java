package com.github.xandergos.terraindiffusionmc.compat.bluemap;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.Identifier;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * TTD structures in chunks that exist, saved with the world. It is kept without BlueMap too, so a world
 * generated on one computer and copied to a server that runs BlueMap brings its markers along.
 */
public final class BuiltStructures extends SavedData {
    /** One structure: its id path (e.g. {@code bastion_harbor}) and the middle of its bounding box. */
    public record Site(String id, int x, int y, int z) {
        static final Codec<Site> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("id").forGetter(Site::id),
                Codec.INT.fieldOf("x").forGetter(Site::x),
                Codec.INT.fieldOf("y").forGetter(Site::y),
                Codec.INT.fieldOf("z").forGetter(Site::z)
        ).apply(i, Site::new));

        String key() {
            return id + "_" + x + "_" + z;
        }
    }

    private static final Codec<BuiltStructures> CODEC = Site.CODEC.listOf()
            .xmap(BuiltStructures::new, b -> List.copyOf(b.sites.values())).fieldOf("sites").codec();

    public static final SavedDataType<BuiltStructures> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath("terrain-diffusion-mc", "built_structures"),
            () -> new BuiltStructures(new ArrayList<>()), CODEC, DataFixTypes.LEVEL);

    private final Map<String, Site> sites = new ConcurrentHashMap<>();

    private BuiltStructures(List<Site> saved) {
        for (Site s : saved) sites.put(s.key(), s);
    }

    /** Adds a site; false when it was known. */
    boolean add(Site site) {
        if (sites.putIfAbsent(site.key(), site) != null) return false;
        setDirty();
        return true;
    }

    List<Site> all() {
        return List.copyOf(sites.values());
    }
}
