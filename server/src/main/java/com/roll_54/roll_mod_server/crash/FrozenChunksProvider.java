package com.roll_54.roll_mod_server.crash;

import com.roll_54.roll_mod.minestar.staff.FrozenChunksBridge;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;

/** {@link ChunkFreezer} for the moderation tab's Frozen chunks mode (FrozenChunksBridge in :common). */
public final class FrozenChunksProvider implements FrozenChunksBridge.Provider {

    @Override
    public ListTag list(MinecraftServer server) {
        ListTag list = new ListTag();
        ChunkFreezer.snapshot().forEach((dimension, chunks) -> chunks.long2ObjectEntrySet().forEach(entry -> {
            ChunkPos pos = new ChunkPos(entry.getLongKey());
            ChunkFreezer.Frozen frozen = entry.getValue();
            CompoundTag row = new CompoundTag();
            row.putString("dim", dimension.location().toString());
            row.putInt("x", pos.x);
            row.putInt("z", pos.z);
            row.putString("reason", frozen.reason().name());
            row.putLong("since", frozen.sinceMillis());
            String detail = frozen.detail() == null ? "" : frozen.detail();
            row.putString("detail", detail.length() > 300 ? detail.substring(0, 300) + "…" : detail);
            list.add(row);
        }));
        return list;
    }

    @Override
    public boolean unfreeze(ServerLevel level, long chunkPos) {
        return ChunkFreezer.unfreeze(level, chunkPos);
    }

    @Override
    public int unfreezeAll() {
        return ChunkFreezer.unfreezeAll();
    }
}
