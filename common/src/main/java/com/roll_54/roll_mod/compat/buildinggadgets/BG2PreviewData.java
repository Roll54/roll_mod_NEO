package com.roll_54.roll_mod.compat.buildinggadgets;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

import java.util.List;

/**
 * Building Gadgets 2 keeps the block entity data of a cut on the server only, so its paste preview builds empty block
 * entities and Sophisticated Storage storages show in their default look (acacia, no colours). The copy data BG2 sends
 * the client carries a slim copy of those block entities under {@link #KEY}: Sophisticated Storage ones only, and only
 * what their look needs — what Sophisticated Storage itself sends clients, never the contents.
 */
public final class BG2PreviewData {

    /** The key in BG2's copy data tag; BG2 reads only its own keys and ignores it. */
    public static final String KEY = "roll_mod_preview_be";

    /** Above this, the preview goes without (BG2's own payload is already capped near 2 MB). */
    private static final int MAX_BYTES = 512 * 1024;

    /** Set while BG2 cuts a block: Sophisticated Storage tanks must not drop themselves then (BG2 keeps their data). */
    public static final ThreadLocal<Boolean> CUTTING = ThreadLocal.withInitial(() -> false);

    private BG2PreviewData() {}

    /** Adds the slim block entity list to {@code copyData}; {@code tagPositions} are BG2's {@code TagPos} (tag, pos). */
    public static void attach(CompoundTag copyData, List<?> tagPositions) {
        if (copyData == null || tagPositions == null || tagPositions.isEmpty()) return;
        ListTag list = new ListTag();
        int bytes = 0;
        try {
            java.lang.reflect.Field tagField = null;
            java.lang.reflect.Field posField = null;
            for (Object entry : tagPositions) {
                if (entry == null) continue;
                if (tagField == null) {
                    tagField = entry.getClass().getField("tag");
                    posField = entry.getClass().getField("pos");
                }
                CompoundTag tag = (CompoundTag) tagField.get(entry);
                net.minecraft.core.BlockPos pos = (net.minecraft.core.BlockPos) posField.get(entry);
                if (tag == null || pos == null || !tag.getString("id").startsWith("sophisticatedstorage:")) continue;
                CompoundTag slim = slim(tag);
                bytes += slim.sizeInBytes();
                if (bytes > MAX_BYTES) return;
                CompoundTag row = new CompoundTag();
                row.putLong("pos", pos.asLong());
                row.put("be", slim);
                list.add(row);
            }
        } catch (ReflectiveOperationException | ClassCastException e) {
            return;
        }
        if (!list.isEmpty()) copyData.put(KEY, list);
    }

    /** The block entity tag without its contents: storageWrapper keeps only the colours and the render info. */
    private static CompoundTag slim(CompoundTag full) {
        CompoundTag slim = full.copy();
        if (slim.contains("storageWrapper", Tag.TAG_COMPOUND)) {
            CompoundTag wrapper = slim.getCompound("storageWrapper");
            CompoundTag kept = new CompoundTag();
            for (String key : new String[]{"mainColor", "accentColor", "renderInfo"}) {
                if (wrapper.contains(key)) kept.put(key, wrapper.get(key).copy());
            }
            slim.put("storageWrapper", kept);
        }
        return slim;
    }
}
