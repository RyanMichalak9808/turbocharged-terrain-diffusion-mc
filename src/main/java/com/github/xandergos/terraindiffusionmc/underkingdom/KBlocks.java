package com.github.xandergos.terraindiffusionmc.underkingdom;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Parses the generator's block strings ({@code name[prop=value,...]}) into block states, with a cache. */
public final class KBlocks {
    private static final Logger LOG = LoggerFactory.getLogger("TTD-Underkingdom");
    private static final Map<String, BlockState> CACHE = new ConcurrentHashMap<>();

    private KBlocks() {
    }

    /** The block part of a canvas string, without its {@code #tag}. */
    static String block(String spec) {
        int i = spec.indexOf('#');
        return i < 0 ? spec : spec.substring(0, i);
    }

    public static BlockState state(String spec) {
        spec = block(spec);
        BlockState s = CACHE.get(spec);
        if (s == null) {
            s = parse(spec);
            CACHE.put(spec, s);
        }
        return s;
    }

    /** Null if the block or a property is unknown (for the self-check). */
    public static String check(String spec) {
        spec = block(spec);
        String name = spec.contains("[") ? spec.substring(0, spec.indexOf('[')) : spec;
        Identifier id = Identifier.withDefaultNamespace(name.contains(":") ? name.substring(name.indexOf(':') + 1) : name);
        if (!BuiltInRegistries.BLOCK.containsKey(id)) return "unknown block " + name;
        Block b = BuiltInRegistries.BLOCK.getValue(id);
        if (spec.contains("[")) {
            for (String kv : spec.substring(spec.indexOf('[') + 1, spec.lastIndexOf(']')).split(",")) {
                String[] p = kv.split("=");
                Property<?> prop = b.getStateDefinition().getProperty(p[0]);
                if (prop == null) return name + " has no property " + p[0];
                if (prop.getValue(p[1]).isEmpty()) return name + "." + p[0] + " has no value " + p[1];
            }
        }
        return null;
    }

    private static BlockState parse(String spec) {
        String err = check(spec);
        if (err != null) {
            LOG.warn("Underkingdom block '{}': {}; using stone bricks", spec, err);
            return Blocks.STONE_BRICKS.defaultBlockState();
        }
        String name = spec.contains("[") ? spec.substring(0, spec.indexOf('[')) : spec;
        Block b = BuiltInRegistries.BLOCK.getValue(Identifier.withDefaultNamespace(name.contains(":") ? name.substring(name.indexOf(':') + 1) : name));
        BlockState st = b.defaultBlockState();
        if (spec.contains("[")) {
            for (String kv : spec.substring(spec.indexOf('[') + 1, spec.lastIndexOf(']')).split(",")) {
                String[] p = kv.split("=");
                st = set(st, b.getStateDefinition().getProperty(p[0]), p[1]);
            }
        }
        return st;
    }

    private static <T extends Comparable<T>> BlockState set(BlockState st, Property<T> prop, String value) {
        return st.setValue(prop, prop.getValue(value).orElseThrow());
    }
}
