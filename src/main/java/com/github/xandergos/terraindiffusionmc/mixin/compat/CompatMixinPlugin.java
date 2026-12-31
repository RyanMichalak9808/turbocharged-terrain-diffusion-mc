package com.github.xandergos.terraindiffusionmc.mixin.compat;

import net.fabricmc.loader.api.FabricLoader;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

import java.util.List;
import java.util.Set;

/** Applies the mixins into other mods only when that mod is installed, and those that another mod replaces only without it. */
public final class CompatMixinPlugin implements IMixinConfigPlugin {
    @Override
    public void onLoad(String mixinPackage) {
    }

    @Override
    public String getRefMapperConfig() {
        return null;
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        String name = mixinClassName.substring(mixinClassName.lastIndexOf('.') + 1);
        // Intercooler keeps its own, locked list of region files.
        if (name.equals("RegionFileStorageLockMixin")) return !FabricLoader.getInstance().isModLoaded("intercooler");
        String mod = name.startsWith("C2me") ? "c2me" : name.startsWith("NaturesCompass") ? "naturescompass"
                : name.startsWith("ExplorersCompass") ? "explorerscompass" : null;
        return mod != null && FabricLoader.getInstance().isModLoaded(mod);
    }

    @Override
    public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {
    }

    @Override
    public List<String> getMixins() {
        return null;
    }

    @Override
    public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
    }

    @Override
    public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
    }
}
