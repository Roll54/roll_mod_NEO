package com.roll_54.roll_mod_client.compat.buildinggadgets;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Client side of {@code BG2PreviewData}: the slim block entities of each gadget's cut, by position in the cut, and the
 * gadget whose preview is being built. The preview's fake world loads them into the block entities it makes.
 */
public final class BG2PreviewTags {

    private static final String KEY = "roll_mod_preview_be";
    private static final Map<UUID, Map<BlockPos, CompoundTag>> BY_GADGET = new ConcurrentHashMap<>();

    /** The gadget whose preview {@code VBORenderer.generateRender} is building (render thread only). */
    @Nullable
    public static UUID current;

    private BG2PreviewTags() {}

    /** From BG2's copy data packet: its tag, as the server sent it. */
    public static void accept(UUID gadget, @Nullable CompoundTag copyData) {
        if (gadget == null) return;
        if (copyData == null || !copyData.contains(KEY, Tag.TAG_LIST)) {
            BY_GADGET.remove(gadget);
            return;
        }
        Map<BlockPos, CompoundTag> tags = new HashMap<>();
        ListTag list = copyData.getList(KEY, Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag row = list.getCompound(i);
            tags.put(BlockPos.of(row.getLong("pos")), row.getCompound("be"));
        }
        BY_GADGET.put(gadget, tags);
    }

    /** Fills a preview block entity at {@code pos} (position in the cut) with the cut's data, when there is any. */
    public static void fill(BlockEntity blockEntity, BlockPos pos) {
        UUID gadget = current;
        if (blockEntity == null || gadget == null || Minecraft.getInstance().level == null) return;
        Map<BlockPos, CompoundTag> tags = BY_GADGET.get(gadget);
        CompoundTag tag = tags == null ? null : tags.get(pos);
        if (tag == null) return;
        try {
            blockEntity.loadWithComponents(tag, Minecraft.getInstance().level.registryAccess());
        } catch (RuntimeException | LinkageError ignored) {
            // A block entity that cannot read it is drawn in its default look, as before.
        }
    }

    /** The gadget's UUID as BG2 stores it, or null. */
    @Nullable
    public static UUID gadgetId(net.minecraft.world.item.ItemStack gadget) {
        try {
            Object id = Class.forName("com.direwolf20.buildinggadgets2.util.GadgetNBT")
                    .getMethod("getUUID", net.minecraft.world.item.ItemStack.class).invoke(null, gadget);
            return id instanceof UUID uuid ? uuid : null;
        } catch (ReflectiveOperationException | LinkageError e) {
            return null;
        }
    }
}
