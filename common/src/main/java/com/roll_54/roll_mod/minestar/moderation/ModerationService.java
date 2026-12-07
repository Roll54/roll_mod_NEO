package com.roll_54.roll_mod.minestar.moderation;

import com.roll_54.roll_mod.RollMod;
import com.roll_54.roll_mod.minestar.data.MuteStore;
import com.roll_54.roll_mod.util.Durations;
import com.roll_54.roll_mod.util.LegacyText;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.UUID;

/**
 * Every moderation rule, in one place.
 *
 * <p>Follows {@code WarpService}'s doctrine: the packet handlers and the commands are thin, and
 * every permission check, every clamp and every side effect happens here. A caller cannot forget
 * something this class does not let it skip — which matters more than usual for a module whose
 * actions are hard to undo.
 */
public final class ModerationService {

    /** The warning that earns a ban, and every warning after it. */
    public static final int WARNS_BEFORE_BAN = 3;

    /** What that ban costs. */
    public static final long AUTO_BAN_MILLIS = 24L * 60L * 60L * 1000L;

    /** Two warnings within this window earn {@link #QUICK_WARNS_MUTE_MILLIS} of mute. */
    public static final long QUICK_WARNS_WINDOW_MILLIS = 5L * 60L * 1000L;

    /** How many warnings inside {@link #QUICK_WARNS_WINDOW_MILLIS} it takes. */
    public static final int QUICK_WARNS = 2;

    /** The mute that costs. */
    public static final long QUICK_WARNS_MUTE_MILLIS = 60L * 60L * 1000L;

    /** Every warning that earns neither a ban nor the hour's mute still mutes for this long. */
    public static final long WARN_MUTE_MILLIS = 60L * 1000L;

    /** The mute of the second automatic warning; each one after it doubles it, up to {@link #AUTO_WARN_MAX_MUTE_MILLIS}. */
    public static final long AUTO_WARN_FIRST_MUTE_MILLIS = 6L * 60L * 1000L;

    /** The longest mute automatic warnings give; the warning that reaches it also clears them (automatic ones never ban). */
    public static final long AUTO_WARN_MAX_MUTE_MILLIS = 6L * 60L * 60L * 1000L;

    /**
     * The mute the {@code count}-th automatic warning gives: a minute for the first, then 6 min, 12, 24, 48, 96, 192 and
     * at most 6 h — the progressive mute. Also what the moderation tab shows as the next one.
     */
    public static long autoWarnMuteMillis(int count) {
        if (count <= 1) return WARN_MUTE_MILLIS;
        int doublings = Math.min(count - 2, 20);
        return Math.min(AUTO_WARN_MAX_MUTE_MILLIS, AUTO_WARN_FIRST_MUTE_MILLIS << doublings);
    }

    private ModerationService() {}

    /* --------------------------------------------- mute --------------------------------------------- */

    /** Mutes for {@code millis}, or indefinitely when {@code millis <= 0}. */
    public static void mute(ServerPlayer moderator, ServerPlayer target, long millis,
                            String rule, String note) {
        mute(moderator.getGameProfile().getName(), target, millis, rule, note);
    }

    /** {@link #mute(ServerPlayer, ServerPlayer, long, String, String)} credited to {@code actor}, as "server". */
    public static void mute(String actor, ServerPlayer target, long millis, String rule, String note) {
        long until = millis <= 0L ? 0L : System.currentTimeMillis() + millis;
        MuteStore.mute(target.getUUID(), until, actor, reasonOf(rule, note));

        String duration = until == 0L
                ? Component.translatable("msg.roll_mod.mute.forever").getString()
                : Durations.format(millis);
        target.sendSystemMessage(Component.translatable("msg.roll_mod.mute.youAre", duration)
                .withStyle(ChatFormatting.RED));
        cite(target, rule);
        ModerationStatus.sendTo(target);

        ModerationLog.append(actor, "muted",
                target.getGameProfile().getName(), reasonOf(rule, note) + " for " + duration);
        announce(target.server, actor, "msg.roll_mod.moderation.announce.muted",
                target.getGameProfile().getName(), duration);
        PunishmentLetters.send(target.server, target.getUUID(), PunishmentLetters.Kind.MUTE,
                actor, millis, rule, note, 0);
    }

    public static boolean unmute(ServerPlayer moderator, UUID target, String targetName) {
        if (!MuteStore.unmute(target)) return false;
        ModerationStatus.sendTo(moderator.server, target);
        ModerationLog.append(moderator.getGameProfile().getName(), "unmuted", targetName, "");
        return true;
    }

    /* --------------------------------------------- warn --------------------------------------------- */

    /**
     * Records a moderator's warning and returns the player's new count of those.
     *
     * <p>This is where the server's three-strike rules live. Warnings come in two kinds that count apart:
     * <ul>
     *   <li>a moderator's: the third earns a day's ban, which clears them, so the player comes back with a clean count;</li>
     *   <li>automatic ones (the chat filter): never a ban, but a mute that grows with each — a minute, then 6 min
     *   doubling up to 6 h; the one that reaches 6 h clears them.</li>
     * </ul>
     * Warnings do not expire on their own otherwise.
     *
     * <p>Every warning is also shown across the target's screen. A moderator's warning mutes for a minute, or an hour
     * for a second within five minutes.
     */
    public static int warn(ServerPlayer moderator, ServerPlayer target, String rule, String note) {
        return warn(moderator.getGameProfile().getName(), target, rule, note);
    }

    /** A moderator's warning credited to {@code actor} by name. */
    public static int warn(String actor, ServerPlayer target, String rule, String note) {
        return warn(actor, target, rule, note, false);
    }

    /**
     * A warning of either kind; {@code actor} is the name the files, the log and the staff announcement credit, as
     * {@code "server"} for an automatic one. Returns the player's new count of that kind.
     */
    public static int warn(String actor, ServerPlayer target, String rule, String note, boolean auto) {
        String targetName = target.getGameProfile().getName();
        int count = WarnStore.add(target.getUUID(), targetName,
                new WarnStore.Warn(System.currentTimeMillis(), actor, rule, note, auto));

        target.sendSystemMessage((auto
                ? Component.translatable("msg.roll_mod.moderation.warnedAuto", count,
                        Durations.format(autoWarnMuteMillis(count)))
                : Component.translatable("msg.roll_mod.moderation.warned", count))
                .withStyle(ChatFormatting.RED));
        cite(target, rule);
        showWarnTitle(target, count, rule, auto);
        ModerationStatus.sendTo(target);

        ModerationLog.append(actor, auto ? "auto-warned" : "warned", targetName,
                reasonOf(rule, note) + " (" + (auto ? "automatic warning #" : "warning #") + count + ")");
        announce(target.server, actor, auto ? "msg.roll_mod.moderation.announce.warnedAuto"
                        : "msg.roll_mod.moderation.announce.warned",
                targetName, String.valueOf(count));
        PunishmentLetters.send(target.server, target.getUUID(), PunishmentLetters.Kind.WARN,
                actor, 0L, rule, note, count);

        if (!auto && count >= WARNS_BEFORE_BAN) {
            // Automatic, so the audit line says "server" rather than crediting the moderator with a
            // ban they did not choose to issue.
            ban(target.server, "server", target.getUUID(), targetName, AUTO_BAN_MILLIS, rule,
                    "auto: warning #" + count);
            // The ban settles the warnings: the player comes back with a clean count.
            clearWarns(target.server, "server", target.getUUID(), targetName, false);
        } else if (auto) {
            // Automatic warnings never ban: each one mutes, longer every time (autoWarnMuteMillis), and the one that
            // reaches the longest mute settles them, so the next starts from the first again.
            long millis = autoWarnMuteMillis(count);
            warnMute(actor, target, rule, millis, "auto: automatic warning #" + count);
            if (millis >= AUTO_WARN_MAX_MUTE_MILLIS) {
                clearWarns(target.server, "server", target.getUUID(), targetName, true);
            }
        } else if (recentWarns(target.getUUID(), auto) >= QUICK_WARNS) {
            warnMute(actor, target, rule, QUICK_WARNS_MUTE_MILLIS,
                    "auto: " + QUICK_WARNS + " warnings within " + Durations.format(QUICK_WARNS_WINDOW_MILLIS));
        } else {
            warnMute(actor, target, rule, WARN_MUTE_MILLIS, "auto: warning #" + count);
        }
        return count;
    }

    /**
     * The warning across the whole screen: a red title with the warning's number, the cited rule (when there is one)
     * underneath, and a sound so it is not missed while looking away.
     */
    private static void showWarnTitle(ServerPlayer target, int count, String rule, boolean auto) {
        Component title = Component.translatable("msg.roll_mod.moderation.warnTitle")
                .withStyle(ChatFormatting.RED, ChatFormatting.BOLD);
        String kind = auto ? "msg.roll_mod.moderation.warnSubtitleAuto" : "msg.roll_mod.moderation.warnSubtitle";
        Component subtitle = rule == null || rule.isBlank()
                ? Component.translatable(kind, count).withStyle(ChatFormatting.GOLD)
                : Component.translatable(kind + "Rule", count, RulesStore.label(rule))
                        .withStyle(ChatFormatting.GOLD);
        target.connection.send(new net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket(10, 100, 20));
        target.connection.send(new net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket(subtitle));
        target.connection.send(new net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket(title));
        target.playNotifySound(net.minecraft.sounds.SoundEvents.ELDER_GUARDIAN_CURSE,
                net.minecraft.sounds.SoundSource.MASTER, 1.0f, 1.0f);
    }

    /** How many of the player's warnings of one kind fall within the last {@link #QUICK_WARNS_WINDOW_MILLIS}. */
    private static int recentWarns(UUID player, boolean auto) {
        long since = System.currentTimeMillis() - QUICK_WARNS_WINDOW_MILLIS;
        int recent = 0;
        for (WarnStore.Warn warn : WarnStore.warns(player)) {
            if (warn.auto() == auto && warn.at() >= since) recent++;
        }
        return recent;
    }

    /**
     * The automatic mute a warning brings: a minute for any warning, an hour for the second within five minutes;
     * credited to "server" since nobody chose it. A mute that already runs longer (or forever) is left alone, so this
     * never shortens one a moderator gave.
     */
    private static void warnMute(String actor, ServerPlayer target, String rule, long millis, String why) {
        MuteStore.Mute current = MuteStore.mute(target.getUUID());
        long until = System.currentTimeMillis() + millis;
        if (current != null && (current.until() == 0L || current.until() >= until)) return;
        mute("server", target, millis, rule, why + " (warned by " + actor + ")");
    }

    /**
     * Wipes one kind of a player's warnings ({@code auto} true: the automatic ones, false: moderators'; null: both),
     * online or not; their new counts show at once if they are here. Returns how many were cleared.
     */
    public static int clearWarns(MinecraftServer server, String actor, UUID target, String targetName,
                                 @Nullable Boolean auto) {
        int cleared = auto == null ? WarnStore.clear(target) : WarnStore.clear(target, auto);
        if (cleared == 0) return 0;
        ModerationStatus.sendTo(server, target);
        ModerationLog.append(actor, auto == null ? "cleared warnings for"
                        : auto ? "cleared automatic warnings for" : "cleared moderators' warnings for",
                targetName, cleared + " removed");
        return cleared;
    }

    /* ---------------------------------------------- ban --------------------------------------------- */

    /** Bans for {@code millis}, or permanently when {@code millis <= 0}, and kicks if they are on. */
    public static void ban(MinecraftServer server, String actor, UUID target, String targetName,
                           long millis, String rule, String reason) {
        long until = millis <= 0L ? 0L : System.currentTimeMillis() + millis;
        BanStore.ban(target, until, actor, rule, reason, targetName);

        ServerPlayer online = server.getPlayerList().getPlayer(target);
        if (online != null) {
            online.connection.disconnect(banScreen(BanStore.ban(target)));
        }

        String duration = until == 0L
                ? Component.translatable("msg.roll_mod.moderation.permanent").getString()
                : Durations.format(millis);
        ModerationLog.append(actor, "banned", targetName, reasonOf(rule, reason) + " for " + duration);
        RollMod.LOGGER.info("[Moderation] {} banned {} ({}) for {}.",
                actor, targetName, reasonOf(rule, reason), duration);
        broadcastToModerators(server, Component.translatable(
                "msg.roll_mod.moderation.announce.banned", actor, targetName, duration)
                .withStyle(ChatFormatting.GOLD));
        PunishmentLetters.send(server, target, PunishmentLetters.Kind.BAN, actor, millis, rule, reason, 0);
    }

    public static boolean unban(ServerPlayer moderator, UUID target, String targetName) {
        if (!BanStore.unban(target)) return false;
        ModerationLog.append(moderator.getGameProfile().getName(), "unbanned", targetName, "");
        return true;
    }

    /** The disconnect screen a banned player sees. */
    public static Component banScreen(@Nullable BanStore.Ban ban) {
        MutableComponent screen = Component.translatable("msg.roll_mod.moderation.kick.banned")
                .withStyle(ChatFormatting.RED);
        if (ban == null) return screen;

        if (!ban.rule().isBlank()) {
            screen.append("\n").append(RulesStore.label(ban.rule()).copy().withStyle(ChatFormatting.GRAY));
        }
        if (!ban.reason().isBlank()) {
            screen.append("\n")
                    .append(Component.literal(ban.reason()).withStyle(ChatFormatting.GRAY));
        }
        return screen.append("\n").append(ban.permanent()
                ? Component.translatable("msg.roll_mod.moderation.kick.permanent")
                        .withStyle(ChatFormatting.DARK_GRAY)
                : Component.translatable("msg.roll_mod.moderation.kick.expires",
                                Durations.format(ban.remaining(System.currentTimeMillis())))
                        .withStyle(ChatFormatting.DARK_GRAY));
    }

    /* ------------------------------------------- whitelist ------------------------------------------ */

    /**
     * Opens or closes the server.
     *
     * <p>Closing it sweeps everyone who cannot get past it. The sweep iterates a <em>copy</em> of
     * the player list: disconnecting mutates the live one, and a plain for-each over it throws.
     */
    public static void setWhitelist(MinecraftServer server, String actor, boolean enabled) {
        WhitelistStore.setEnabled(enabled);
        ModerationLog.append(actor, enabled ? "closed the server" : "opened the server", "", "");

        if (enabled) {
            Component message = whitelistScreen();
            for (ServerPlayer player : List.copyOf(server.getPlayerList().getPlayers())) {
                if (!ModerationPermissions.bypassesWhitelist(player)) {
                    player.connection.disconnect(message);
                }
            }
        }
        broadcastToModerators(server, Component.translatable(enabled
                        ? "msg.roll_mod.moderation.announce.closed"
                        : "msg.roll_mod.moderation.announce.opened", actor)
                .withStyle(ChatFormatting.GOLD));
    }

    /** The disconnect screen a turned-away player sees, with the operator's own wording. */
    public static Component whitelistScreen() {
        return LegacyText.display(WhitelistStore.kickMessage());
    }

    /* -------------------------------------------- helpers ------------------------------------------- */

    /** Tells the player which rule(s) they broke, when any were cited. */
    private static void cite(ServerPlayer target, String rule) {
        if (rule == null || rule.isBlank()) return;
        target.sendSystemMessage(Component.translatable("msg.roll_mod.moderation.rule", RulesStore.label(rule))
                .withStyle(ChatFormatting.GRAY));
    }

    /** What goes in the file for whoever reads it: the rule id and the moderator's own words. */
    private static String reasonOf(String rule, String note) {
        if (rule == null || rule.isBlank()) return note == null ? "" : note;
        if (note == null || note.isBlank()) return rule;
        return rule + ": " + note;
    }

    private static void announce(MinecraftServer server, String actor, String key,
                                 String targetName, String detail) {
        broadcastToModerators(server, Component.translatable(key, actor, targetName, detail)
                .withStyle(ChatFormatting.GOLD));
    }

    /**
     * Pings everyone who can act on it — the {@code WarpService.notifyModerators} loop, so a
     * moderator who is not an operator still hears.
     */
    public static void broadcastToModerators(MinecraftServer server, Component message) {
        for (ServerPlayer staff : server.getPlayerList().getPlayers()) {
            if (ModerationPermissions.canModerate(staff)) staff.sendSystemMessage(message);
        }
    }

}
