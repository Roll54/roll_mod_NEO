package com.roll_54.roll_mod_server.perf;

import com.mojang.logging.LogUtils;
import com.roll_54.roll_mod.config.MyConfig;
import net.minecraft.server.level.ServerLevel;
import org.slf4j.Logger;

/**
 * Spreads the periodic autosave's chunk writes over the following ticks.
 *
 * <p>Vanilla's autosave (every 6000 ticks) serializes every chunk changed since the last save in that one tick, on
 * the Server thread. With 40k chunks loaded and players exploring that took 1,064 ms (spark profile 2026-12-04,
 * 14:48), the server's worst tick of the day; a calm autosave still costs 80-140 ms. While the autosave runs,
 * {@code ChunkMapAutosaveMixin} only queues those chunks; each dimension's chunk tick then writes them for
 * {@code autosave.spreadMsPerTick} ms.
 *
 * <p>Everything else the autosave does is unchanged: player data, level data, entities and POIs are still saved in
 * that tick. Nothing waits on the queue: {@code /save-all} and shutdown write every changed chunk themselves, and a
 * chunk that unloads is written by its unload, as in vanilla. With {@code /save-off} the queue pauses.
 */
public final class AutosaveSpreader {

    private static final Logger LOGGER = LogUtils.getLogger();

    /** True only while {@code MinecraftServer.tickServer} runs its autosave, on the Server thread. */
    private static volatile boolean autosaving;

    private AutosaveSpreader() {}

    public static void runAutosave(Runnable save) {
        long start = System.nanoTime();
        autosaving = true;
        try {
            save.run();
        } finally {
            autosaving = false;
        }
        LOGGER.debug("Autosave took {} ms in its tick", (System.nanoTime() - start) / 1_000_000);
    }

    /** Whether the chunk save being asked for now should be queued instead. */
    public static boolean deferring() {
        return autosaving && budgetMillis() > 0;
    }

    public static long budgetNanos() {
        return budgetMillis() * 1_000_000L;
    }

    public static void logQueued(ServerLevel level, int chunks) {
        LOGGER.debug("Autosave queued {} chunks of {}", chunks, level.dimension().location());
    }

    public static void logWritten(ServerLevel level, int ticks) {
        LOGGER.debug("Autosave chunks of {} written over {} ticks", level.dimension().location(), ticks);
    }

    private static int budgetMillis() {
        MyConfig config = MyConfig.INSTANCE;
        return config == null ? 0 : Math.max(0, config.autosave.spreadMsPerTick);
    }
}
