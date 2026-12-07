package com.roll_54.roll_mod.minestar.moderation;

import com.roll_54.roll_mod.RollMod;
import com.roll_54.roll_mod.minestar.chat.ChatChannel;
import com.roll_54.roll_mod.minestar.chat.ChatChannels;
import com.roll_54.roll_mod.minestar.chat.ChatLog;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.CommandEvent;
import net.neoforged.neoforge.event.ServerChatEvent;

import java.util.Locale;
import java.util.OptionalInt;
import java.util.Set;

/**
 * Letters no chat message may contain. They only exist in Russian, so a message with one breaks rule
 * {@value #RULE} (no Russian in public chats): it is never sent, and its author gets an automatic warning
 * from {@code "server"} — counted apart from moderators' ones, toward {@link ModerationService#AUTO_WARNS_BEFORE_MUTE}
 * (a day's mute, never a ban).
 *
 * <p>Covers every way a player talks: the channel commands the chat buttons send ({@code /gc},
 * {@code /lc}, {@code /fc}, {@code /tc}), private and emote commands ({@link #CHAT_COMMANDS}), and
 * plain chat. Where a message is hidden, its channel says so to the author and to the operators online. A {@code /lc} message with no other player within the Local radius reaches nobody, so it is let
 * through without a warning. The commands are caught on {@link CommandEvent}, before they run, so a blocked
 * {@code /gc} never posts its own chat event and is warned for once.
 */
@EventBusSubscriber(modid = RollMod.MODID)
public final class ProhibitedLetters {

    public static final String RULE = "2.1";

    /** Lower case; matched case-insensitively. */
    private static final Set<Integer> LETTERS = Set.of((int) 'э', (int) 'ы');

    /** Commands whose arguments are a message someone else reads; namespace and {@code /} stripped. */
    private static final Set<String> CHAT_COMMANDS = Set.of(
            "gc", "lc", "fc", "tc", "pm",
            "msg", "tell", "w", "r", "reply", "me", "say", "teammsg", "tm");

    private ProhibitedLetters() {}

    /** The first prohibited letter in {@code text}, as typed. */
    /**
     * Says in the channel the message was written to that it was hidden: to its author, and to every operator online
     * (permission level 2) — nobody else. Operators see whose it was, with the hidden text on hover.
     */
    private static void announceHidden(ServerPlayer author, String typed, ChatChannel channel, String text) {
        ChatChannels.deliver(author, channel, Component.translatable("msg.roll_mod.moderation.prohibited_letter", typed)
                .withStyle(ChatFormatting.RED));
        Component forStaff = Component.translatable("msg.roll_mod.moderation.prohibited_letter.staff",
                        author.getGameProfile().getName(), typed)
                .withStyle(style -> style.withColor(ChatFormatting.RED).withHoverEvent(new HoverEvent(
                        HoverEvent.Action.SHOW_TEXT, Component.literal(text).withStyle(ChatFormatting.GRAY))));
        for (ServerPlayer op : author.server.getPlayerList().getPlayers()) {
            if (op != author && op.hasPermissions(2)) ChatChannels.deliver(op, channel, forStaff);
        }
    }

    public static OptionalInt find(String text) {
        return text.codePoints()
                .filter(c -> LETTERS.contains(Character.toLowerCase(c)))
                .findFirst();
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onCommand(CommandEvent event) {
        ServerPlayer player = event.getParseResults().getContext().getSource().getPlayer();
        if (player == null) return;
        String input = event.getParseResults().getReader().getString().strip();
        if (input.startsWith("/")) input = input.substring(1);
        int space = input.indexOf(' ');
        if (space < 0) return;
        String root = input.substring(0, space).toLowerCase(Locale.ROOT);
        root = root.substring(root.indexOf(':') + 1);
        if (!CHAT_COMMANDS.contains(root)) return;

        OptionalInt letter = find(input.substring(space + 1));
        if (letter.isEmpty()) return;
        // A Local message nobody is near enough to read is not "in a public chat": no warning, and it goes on to
        // /lc, which only tells the sender that nobody heard it.
        if (root.equals("lc") && !com.roll_54.roll_mod.minestar.chat.ChatChannels.anyoneHearsLocal(player)) return;
        event.setCanceled(true);
        punish(player, letter.getAsInt(), "/" + root, channelOf(root), input.substring(space + 1), "/" + input);
    }

    /**
     * For messages that reach a channel without a command or chat event (FTB Teams' team screen): true, and the author
     * warned and told, when {@code text} has a prohibited letter, so the caller drops it.
     */
    public static boolean blockTeamMessage(ServerPlayer author, String text) {
        OptionalInt letter = find(text);
        if (letter.isEmpty()) return false;
        punish(author, letter.getAsInt(), "the FTB Teams team chat", ChatChannel.TEAM, text, "team screen: " + text);
        return true;
    }

    /** The channel a chat command writes to, where the "hidden" notice goes. */
    private static ChatChannel channelOf(String root) {
        return switch (root) {
            case "lc" -> ChatChannel.LOCAL;
            case "fc" -> ChatChannel.FRIENDS;
            case "tc" -> ChatChannel.TRADE;
            case "pm", "msg", "tell", "w", "r", "reply" -> ChatChannel.PM;
            case "teammsg", "tm" -> ChatChannel.TEAM;
            default -> ChatChannel.GLOBAL; // gc, me, say
        };
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onChat(ServerChatEvent event) {
        OptionalInt letter = find(event.getRawText());
        if (letter.isEmpty()) return;
        event.setCanceled(true);
        punish(event.getPlayer(), letter.getAsInt(), "chat", ChatChannel.GLOBAL, event.getRawText(), "chat: " + event.getRawText());
    }

    /**
     * @param text   the hidden message, shown to operators on hover
     * @param logged what was typed as a whole (the command with its arguments), for the channel's chat log
     */
    private static void punish(ServerPlayer player, int letter, String where, ChatChannel channel, String text,
                               String logged) {
        String typed = Character.toString(letter);
        announceHidden(player, typed, channel, text);
        int count = ModerationService.warn("server", player, RULE, "auto: prohibited letter '" + typed + "' in " + where, true);
        ChatLog.write(channel, String.format(Locale.US, "%s (%s) -> \"%s\" BLOCKED rule=%s (prohibited letter, automatic warning #%d)",
                player.getGameProfile().getName(), player.getUUID(), logged, RULE, count));
    }
}
