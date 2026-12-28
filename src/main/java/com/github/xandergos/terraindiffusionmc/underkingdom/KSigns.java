package com.github.xandergos.terraindiffusionmc.underkingdom;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.storage.TagValueInput;

/** Writing on the kingdom's signs: glowing gold letters that nobody can change. */
final class KSigns {
    private KSigns() {
    }

    /** Fills the front of a sign with the lines of a text, which {@code |} parts. */
    static void write(BlockEntity be, HolderLookup.Provider registries, String text) {
        String[] lines = text.split("\\|");
        int first = lines.length < 3 ? 1 : 0;
        ListTag messages = new ListTag();
        for (int i = 0; i < 4; i++) messages.add(StringTag.valueOf(i >= first && i - first < lines.length ? lines[i - first] : ""));
        CompoundTag front = new CompoundTag(), tag = new CompoundTag();
        front.put("messages", messages);
        front.putString("color", "yellow");
        front.putBoolean("has_glowing_text", true);
        tag.put("front_text", front);
        tag.putBoolean("is_waxed", true);
        be.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, registries, tag));
    }
}
