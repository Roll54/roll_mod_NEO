package com.roll_54.roll_mod_server.crash;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import com.roll_54.roll_mod_server.RollModServer;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The exceptions the tick guards caught (whole tick, per level, DimThreads, inventory: everything that goes through
 * {@link CrashReporter#reportGuarded}), so the freeze details screen can list what else broke since a chunk froze.
 * One entry per failure — same signature as {@link CrashReporter}'s rate limit — counting its repeats; the newest
 * {@link #MAX} are kept, in {@code <world>/data/roll_mod_tick_guard.dat}.
 *
 * <pre>{entries: [{sig, source, first, last, count, exception: {class, message, trace, frames, truncated}}…]}</pre>
 * Called from every dimension's thread under DimThreads, so all access is synchronized; a repeat only bumps two numbers.
 */
@EventBusSubscriber(modid = RollModServer.MODID)
public final class TickGuardLog extends SavedData {

    static final int MAX = 100;
    private static final String NAME = "roll_mod_tick_guard";

    /** The running server's log; exceptions caught before it is attached (or after it stops) are not recorded. */
    @Nullable
    private static volatile TickGuardLog current;

    private static final class Entry {
        String signature;
        String source;
        long first;
        long last;
        int count;
        FreezeIncident.Exception exception;

        CompoundTag toTag(boolean withTrace) {
            CompoundTag tag = new CompoundTag();
            tag.putString("sig", signature);
            tag.putString("source", source);
            tag.putLong("first", first);
            tag.putLong("last", last);
            tag.putInt("count", count);
            CompoundTag ex = exception.toTag();
            if (!withTrace) ex.remove("trace");
            tag.put("exception", ex);
            return tag;
        }
    }

    /** By signature, oldest first; the oldest is dropped past {@link #MAX}. */
    private final LinkedHashMap<String, Entry> entries = new LinkedHashMap<>();

    @SubscribeEvent
    public static void onServerStarted(ServerStartedEvent event) {
        current = event.getServer().overworld().getDataStorage().computeIfAbsent(
                new Factory<>(TickGuardLog::new, TickGuardLog::load), NAME);
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        current = null;
    }

    /** Counts {@code t} against its entry, or adds one (dropping the oldest past {@link #MAX}). */
    static void record(String signature, String source, Throwable t) {
        TickGuardLog log = current;
        if (log == null) return;
        long now = System.currentTimeMillis();
        synchronized (log) {
            Entry entry = log.entries.remove(signature);
            if (entry == null) {
                entry = new Entry();
                entry.signature = signature;
                entry.first = now;
                entry.exception = FreezeIncident.Exception.of(t, null);
                while (log.entries.size() >= MAX) log.entries.remove(log.entries.keySet().iterator().next());
            }
            entry.source = source;
            entry.last = now;
            entry.count++;
            log.entries.put(signature, entry); // re-inserted: the map stays in order of last occurrence
            log.setDirty();
        }
    }

    /**
     * The entries seen at or after {@code sinceMillis}, newest first: the first {@code withTrace} of them with their
     * stack trace, the rest without (a packet can't carry a hundred traces).
     */
    public static ListTag since(long sinceMillis, int withTrace) {
        ListTag out = new ListTag();
        TickGuardLog log = current;
        if (log == null) return out;
        List<Entry> recent = new ArrayList<>();
        synchronized (log) {
            for (Entry e : log.entries.values()) if (e.last >= sinceMillis) recent.add(e);
            recent.sort(Comparator.comparingLong((Entry e) -> e.last).reversed());
            for (int i = 0; i < recent.size(); i++) out.add(recent.get(i).toTag(i < withTrace));
        }
        return out;
    }

    private static TickGuardLog load(CompoundTag tag, HolderLookup.Provider provider) {
        TickGuardLog log = new TickGuardLog();
        ListTag list = tag.getList("entries", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag row = list.getCompound(i);
            Entry e = new Entry();
            e.signature = row.getString("sig");
            e.source = row.getString("source");
            e.first = row.getLong("first");
            e.last = row.getLong("last");
            e.count = row.getInt("count");
            e.exception = FreezeIncident.Exception.fromTag(row.getCompound("exception"));
            log.entries.put(e.signature, e);
        }
        return log;
    }

    @Override
    public synchronized CompoundTag save(CompoundTag tag, HolderLookup.Provider provider) {
        ListTag list = new ListTag();
        for (Map.Entry<String, Entry> e : entries.entrySet()) list.add(e.getValue().toTag(true));
        tag.put("entries", list);
        return tag;
    }
}
