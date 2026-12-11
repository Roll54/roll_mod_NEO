package com.roll_54.roll_mod_server.crash;

import com.mojang.logging.LogUtils;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.slf4j.Logger;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Reports a caught server-side runtime exception to the console and to online operators in chat,
 * instead of letting it hard-crash the dedicated server. Identical exceptions are rate-limited so a
 * per-tick failure doesn't spam chat or lock the server.
 */
public final class CrashReporter {
    private CrashReporter() {}

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final long COOLDOWN_MS = 10_000L;
    private static final int MAX_HOVER_CHARS = 4000;

    private static final ConcurrentHashMap<String, Long> LAST_REPORT = new ConcurrentHashMap<>();
    private static final ConcurrentHashMap<String, Integer> SUPPRESSED = new ConcurrentHashMap<>();

    /**
     * Log the throwable and, if not rate-limited, broadcast a summary (with full-trace hover) to ops.
     *
     * <p>Called from every dimension's thread while DimThreads ticks them in parallel (the tick guards and the chunk
     * freezer report from there), so the rate limit is decided atomically and the chat line is sent from the server
     * thread.
     */
    /**
     * {@link #report} for a tick guard: the exception is also kept in {@link TickGuardLog} (every occurrence counted,
     * rate-limited or not) under {@code source}, what was being ticked, so the freeze details screen can list it.
     */
    public static void reportGuarded(MinecraftServer server, Throwable t, String source) {
        TickGuardLog.record(signatureOf(t), source, t);
        report(server, t);
    }

    public static void report(MinecraftServer server, Throwable t) {
        String signature = signatureOf(t);
        long now = System.currentTimeMillis();
        Long[] previous = {null};
        boolean[] due = {false};
        LAST_REPORT.compute(signature, (key, last) -> {
            previous[0] = last;
            if (last != null && now - last < COOLDOWN_MS) {
                return last;
            }
            due[0] = true;
            return now;
        });
        if (!due[0]) {
            SUPPRESSED.merge(signature, 1, Integer::sum);
            return; // recently reported this exact failure; skip log + chat spam
        }
        Long last = previous[0];
        Integer suppressed = SUPPRESSED.remove(signature);

        // Full trace only the first time; repeats get one line with how many were swallowed in between.
        if (last == null) {
            LOGGER.error("[roll_mod] Caught server exception (suppressed to keep the server alive)", t);
        } else {
            LOGGER.error("[roll_mod] Server exception repeating (suppressed): {} — {} more in the last {}s",
                    t, suppressed == null ? 0 : suppressed, COOLDOWN_MS / 1000);
        }

        if (server == null) {
            return;
        }

        StringWriter sw = new StringWriter();
        t.printStackTrace(new PrintWriter(sw));
        String fullTrace = sw.toString();
        if (fullTrace.length() > MAX_HOVER_CHARS) {
            fullTrace = fullTrace.substring(0, MAX_HOVER_CHARS) + "\n… (truncated, see server log)";
        }

        Component hover = Component.literal(fullTrace);
        MutableComponent message = Component.literal("[roll_mod] Server exception (suppressed): ")
                .withStyle(ChatFormatting.RED)
                .append(Component.literal(String.valueOf(t))
                        .withStyle(style -> style
                                .withColor(ChatFormatting.GRAY)
                                .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, hover))))
                .append(Component.literal(" (hover for trace)").withStyle(ChatFormatting.DARK_GRAY));

        server.execute(() -> {
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                if (server.getPlayerList().isOp(player.getGameProfile())) {
                    player.sendSystemMessage(message);
                }
            }
        });
    }

    private static String signatureOf(Throwable t) {
        StackTraceElement[] trace = t.getStackTrace();
        String top = trace.length > 0 ? trace[0].toString() : "no-frame";
        return t.getClass().getName() + '|' + t.getMessage() + '|' + top;
    }
}
