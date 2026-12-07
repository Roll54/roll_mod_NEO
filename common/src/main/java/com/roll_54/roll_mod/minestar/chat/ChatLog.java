package com.roll_54.roll_mod.minestar.chat;

import com.roll_54.roll_mod.RollMod;
import com.roll_54.roll_mod.minestar.data.MinestarFiles;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/**
 * Every player chat channel, each in its own file under {@code <game dir>/minestar/logs/}:
 * {@code chat_global.txt}, {@code chat_local.txt}, {@code chat_friends.txt}, {@code chat_trade.txt},
 * {@code chat_pm.txt} and {@code chat_team.txt}. Lines from Discord go to {@code chat_global.txt}
 * too, since that is where players see them.
 *
 * <pre>
 * [2026-12-06 12:00:00.123] Steve (uuid) @minecraft:overworld pos=1.0 64.0 2.0 -> "hello" recipients=[Steve, Alex]
 * </pre>
 *
 * <p>Never read back by the code, so plain text. Lines are queued to one writer thread, which keeps
 * them in order and keeps disk off the server thread; a failed write is logged and swallowed, like
 * {@code AuctionLog}, so losing a log line never stops a message.
 */
@EventBusSubscriber(modid = RollMod.MODID)
public final class ChatLog {

    private static final String FOLDER = "logs";
    private static final DateTimeFormatter TIMESTAMP = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSS");

    private static final ExecutorService WRITER = Executors.newSingleThreadExecutor(runnable -> {
        Thread thread = new Thread(runnable, "roll_mod chat log");
        thread.setDaemon(true);
        return thread;
    });

    /** The last Discord line and when it was logged: the bridge may hand the same line to every player. */
    private static String lastDiscord = "";
    private static long lastDiscordAt;

    private ChatLog() {}

    /** The file a channel's lines go to. */
    public static String fileName(ChatChannel channel) {
        return "chat_" + channel.id() + ".txt";
    }

    /** Queues one line for {@code channel}'s file. Never throws. */
    public static void write(ChatChannel channel, String body) {
        String line = "[" + LocalDateTime.now().format(TIMESTAMP) + "] "
                + body.replace('\n', ' ').replace('\r', ' ') + System.lineSeparator();
        String file = fileName(channel);
        try {
            WRITER.execute(() -> {
                try {
                    Path path = MinestarFiles.folder(FOLDER).resolve(file);
                    Files.writeString(path, line, StandardCharsets.UTF_8,
                            StandardOpenOption.CREATE, StandardOpenOption.APPEND);
                } catch (IOException | RuntimeException e) {
                    RollMod.LOGGER.error("[Chat] could not write {}: {}", file, line.strip(), e);
                }
            });
        } catch (RuntimeException e) {
            RollMod.LOGGER.error("[Chat] could not queue a line for {}: {}", file, line.strip(), e);
        }
    }

    /**
     * A line that came from Discord, into the Global file. The same text again within two seconds is
     * the bridge sending one line player by player, and is logged once.
     */
    public static synchronized void discord(String text) {
        long now = System.currentTimeMillis();
        if (text.equals(lastDiscord) && now - lastDiscordAt < 2_000L) return;
        lastDiscord = text;
        lastDiscordAt = now;
        write(ChatChannel.GLOBAL, "[DISCORD] " + text);
    }

    /** Waits, briefly, for every queued line to reach its file. */
    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        try {
            WRITER.submit(() -> {}).get(5, TimeUnit.SECONDS);
        } catch (Exception e) {
            RollMod.LOGGER.warn("[Chat] chat logs may be missing their last lines", e);
        }
    }
}
