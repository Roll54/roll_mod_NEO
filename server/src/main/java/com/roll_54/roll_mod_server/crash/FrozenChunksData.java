package com.roll_54.roll_mod_server.crash;

import com.mojang.logging.LogUtils;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import org.slf4j.Logger;

import java.util.HashMap;
import java.util.Map;

/**
 * {@link ChunkFreezer}'s frozen chunks on disk ({@code <world>/data/roll_mod_frozen_chunks.dat}), so a crash or a staff
 * pause outlives a restart together with its {@link FreezeIncident}. Holds no state of its own: {@link #save} writes
 * the freezer's current snapshot, and {@link #read} hands what was saved back to it once, at server start.
 *
 * <pre>{chunks: [{dim, x, z, reason, since, detail, incident?}…]}</pre>
 * An entry with no {@code incident}, or one that can't be read, is still frozen; the details screen shows it as legacy.
 */
public final class FrozenChunksData extends SavedData {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String NAME = "roll_mod_frozen_chunks";

    /** What was on disk, until {@link ChunkFreezer} takes it at server start. */
    private Map<ResourceKey<Level>, Long2ObjectOpenHashMap<ChunkFreezer.Frozen>> loaded = Map.of();

    public static FrozenChunksData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new Factory<>(FrozenChunksData::new, FrozenChunksData::load), NAME);
    }

    /** The saved chunks, once; later calls get nothing (the freezer's own map is the truth from then on). */
    Map<ResourceKey<Level>, Long2ObjectOpenHashMap<ChunkFreezer.Frozen>> take() {
        Map<ResourceKey<Level>, Long2ObjectOpenHashMap<ChunkFreezer.Frozen>> out = loaded;
        loaded = Map.of();
        return out;
    }

    private static FrozenChunksData load(CompoundTag tag, HolderLookup.Provider provider) {
        FrozenChunksData data = new FrozenChunksData();
        Map<ResourceKey<Level>, Long2ObjectOpenHashMap<ChunkFreezer.Frozen>> out = new HashMap<>();
        ListTag chunks = tag.getList("chunks", Tag.TAG_COMPOUND);
        for (int i = 0; i < chunks.size(); i++) {
            CompoundTag row = chunks.getCompound(i);
            ResourceLocation dim = ResourceLocation.tryParse(row.getString("dim"));
            ChunkFreezer.Reason reason = reason(row.getString("reason"));
            if (dim == null || reason == null) {
                LOGGER.warn("[roll_mod] Skipped a saved frozen chunk that can't be read: {}", row);
                continue;
            }
            FreezeIncident incident = row.contains("incident", Tag.TAG_COMPOUND)
                    ? FreezeIncident.fromTag(row.getCompound("incident")) : null;
            out.computeIfAbsent(ResourceKey.create(Registries.DIMENSION, dim), k -> new Long2ObjectOpenHashMap<>())
                    .put(ChunkPos.asLong(row.getInt("x"), row.getInt("z")),
                            new ChunkFreezer.Frozen(reason, row.getLong("since"), row.getString("detail"), incident));
        }
        data.loaded = out;
        return data;
    }

    private static ChunkFreezer.Reason reason(String name) {
        try {
            return ChunkFreezer.Reason.valueOf(name);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider provider) {
        ListTag chunks = new ListTag();
        ChunkFreezer.snapshot().forEach((dim, map) -> map.long2ObjectEntrySet().forEach(e -> {
            ChunkPos pos = new ChunkPos(e.getLongKey());
            ChunkFreezer.Frozen frozen = e.getValue();
            CompoundTag row = new CompoundTag();
            row.putString("dim", dim.location().toString());
            row.putInt("x", pos.x);
            row.putInt("z", pos.z);
            row.putString("reason", frozen.reason().name());
            row.putLong("since", frozen.sinceMillis());
            row.putString("detail", frozen.detail() == null ? "" : frozen.detail());
            if (frozen.incident() != null) row.put("incident", frozen.incident().toTag());
            chunks.add(row);
        }));
        tag.put("chunks", chunks);
        return tag;
    }
}
