package com.roll_54.roll_mod.minestar.staff;

import net.minecraft.nbt.ListTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import org.jetbrains.annotations.Nullable;

/**
 * The moderation tab's Frozen chunks mode, and the chunk freezer it shows. The freezer (crashing or overloaded chunks
 * stop ticking) lives in the dedicated server's roll_mod_server, which installs its {@link Provider} here; without it
 * (singleplayer) there is nothing frozen and the mode says so.
 */
public final class FrozenChunksBridge {

    /** What the server module offers. */
    public interface Provider {
        /** Every frozen chunk: {dim, x, z, reason, since (epoch millis), detail}. */
        ListTag list(MinecraftServer server);

        boolean unfreeze(ServerLevel level, long chunkPos);

        int unfreezeAll();
    }

    @Nullable
    public static volatile Provider provider;

    private FrozenChunksBridge() {}
}
