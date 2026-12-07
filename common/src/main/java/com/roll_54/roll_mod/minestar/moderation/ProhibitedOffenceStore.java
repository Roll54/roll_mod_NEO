package com.roll_54.roll_mod.minestar.moderation;

import com.google.gson.JsonObject;
import com.roll_54.roll_mod.minestar.data.MinestarFiles;

import java.nio.file.Path;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * How many times each player has been caught by {@link ProhibitedLetters}: the step they are on in
 * its mute-then-ban ladder. Kept in {@code minestar/prohibited_offences.json} as
 * {@code uuid -> {count, name}}.
 *
 * <p>Never goes down on its own. To give a player a clean slate, delete their entry from the file
 * and run {@code /rollmod reload} (or restart).
 */
public final class ProhibitedOffenceStore {

    private static final String FILE = "prohibited_offences.json";

    private record Entry(int count, String name) {}

    private static final Map<UUID, Entry> OFFENCES = new ConcurrentHashMap<>();
    private static volatile boolean loaded;

    private ProhibitedOffenceStore() {}

    public static int count(UUID player) {
        load();
        Entry entry = OFFENCES.get(player);
        return entry == null ? 0 : entry.count();
    }

    /** Records one more offence and returns the player's new total. */
    public static synchronized int add(UUID player, String name) {
        load();
        int count = count(player) + 1;
        OFFENCES.put(player, new Entry(count, name));
        save();
        return count;
    }

    public static void reload() {
        synchronized (ProhibitedOffenceStore.class) {
            OFFENCES.clear();
            loaded = false;
        }
    }

    private static void load() {
        if (loaded) return;
        synchronized (ProhibitedOffenceStore.class) {
            if (loaded) return;
            JsonObject root = MinestarFiles.readObject(path());
            for (String key : root.keySet()) {
                UUID id;
                try {
                    id = UUID.fromString(key);
                } catch (IllegalArgumentException e) {
                    continue;
                }
                if (!root.get(key).isJsonObject()) continue;
                JsonObject row = root.getAsJsonObject(key);
                OFFENCES.put(id, new Entry(
                        row.has("count") ? row.get("count").getAsInt() : 0,
                        row.has("name") ? row.get("name").getAsString() : ""));
            }
            loaded = true;
        }
    }

    private static void save() {
        JsonObject root = new JsonObject();
        OFFENCES.forEach((id, entry) -> {
            JsonObject row = new JsonObject();
            row.addProperty("count", entry.count());
            row.addProperty("name", entry.name());
            root.add(id.toString(), row);
        });
        MinestarFiles.write(path(), root);
    }

    private static Path path() {
        return MinestarFiles.resolve(FILE);
    }
}
