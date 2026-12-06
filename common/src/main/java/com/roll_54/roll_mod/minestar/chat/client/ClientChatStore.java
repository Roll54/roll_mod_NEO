package com.roll_54.roll_mod.minestar.chat.client;

import com.roll_54.roll_mod.RollMod;
import com.roll_54.roll_mod.minestar.chat.ChatButton;
import com.roll_54.roll_mod.minestar.chat.ChatChannel;
import com.roll_54.roll_mod.minestar.chat.ChatChannelState;
import com.roll_54.roll_mod.minestar.chat.emoji.EmojiRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.client.event.ClientChatReceivedEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;

import javax.annotation.Nullable;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;

/**
 * Every chat line this session, with the channel it came on, so the chat box can show one channel at
 * a time and switch back without losing anything.
 *
 * <p>Channel lines arrive as {@code ChatChannelPacket}s. Everything else arrives the vanilla way and
 * is sorted here ({@link #classify}): advancements, deaths, joins and other notices to Spam,
 * vanilla {@code /msg} to PM, Discord lines and other mods' player chat to Global. A line
 * is added to the vanilla chat only when the current view shows it; otherwise its channel is marked
 * unread.
 *
 * <p><b>Repeats</b>: the same text again on the same channel, as that channel's latest line, does not
 * add a line — the earlier one gets a gray {@code (N)} and moves down to the newest place, so spam
 * takes one line however long it goes on.
 *
 * <p>Switching view clears the vanilla chat (keeping the sent-message history) and refills it from
 * here, oldest first. The vanilla chat keeps 100 lines; this keeps {@link #CAPACITY}, so a quiet
 * channel still has its history after a busy one scrolled it out of the vanilla list.
 *
 * <p><b>Between sessions</b>: the latest {@link ClientChatSaves#KEEP} lines are saved per server (or
 * world) on leaving, and every half minute while something changed, and come back on joining it again.
 * The server's join history ({@code ChatHistory}) then skips the lines that came back.
 */
@OnlyIn(Dist.CLIENT)
@EventBusSubscriber(modid = RollMod.MODID, value = Dist.CLIENT)
public final class ClientChatStore {

    private static final int CAPACITY = 500;
    /** How often, in ticks, lines that changed are saved while playing. */
    private static final int SAVE_TICKS = 600;

    private static final class Line {
        final ChatChannel channel;
        final Component message;
        final String text;
        /** Who wrote it, which a reply mentions; empty for lines no player wrote. */
        final String sender;
        int count = 1;
        /** When it was sent (the last time, for a repeat), shown on hover. */
        long time;
        /** The component last put in the vanilla chat for this line, to find it again under the mouse. */
        @Nullable Component onScreen;
        /** Brought back from the last session ({@link ClientChatSaves}), not received this one. */
        boolean restored;

        Line(ChatChannel channel, Component message, String sender) {
            this.channel = channel;
            this.message = message;
            this.text = message.getString();
            this.sender = sender;
            this.time = System.currentTimeMillis();
        }

        /** The line as shown: with its repeat count once it has one. */
        Component shown() {
            if (count == 1) return message;
            return message.copy().append(Component.literal(" (" + count + ")").withStyle(ChatFormatting.GRAY));
        }
    }

    /** Oldest first. A list rather than a deque: a repeat moves its line from the middle to the end. */
    private static final List<Line> LINES = new ArrayList<>();

    /** Channels that got a line while the view did not show them — what the buttons badge. */
    private static final EnumSet<ChatChannel> UNREAD = EnumSet.noneOf(ChatChannel.class);

    /** Whether the server gave this player the DEV tab (see {@code ChatAccessPacket}). */
    private static boolean devAccess;

    /** Who the PM tab writes to: the last conversation, a pick from its list, or an {@code @name}. */
    @Nullable
    private static String pmPartner;

    private ClientChatStore() {}

    /* ------------------------------------------------ incoming ------------------------------------------------ */

    /** A channel line from the server; {@code partner} names the other side of a PM line. */
    public static void receive(ChatChannel channel, Component message, String partner, String sender, long time) {
        if (channel == ChatChannel.PM && !partner.isEmpty()) pmPartner = partner;
        // Join history the saved lines already brought back.
        if (time > 0 && restored(channel, message.getString(), time)) return;
        if (handToXaero(channel, message)) return;
        ChatChannelState state = ChatChannelState.get();
        if (sender.isEmpty() && state.hideDiscord() && isDiscord(message)) return;
        Line line = add(channel, message, sender);
        if (line != null && time > 0) line.time = time;
        // A live line from someone else in a channel set to "All messages" (the join history never sounds).
        if (time <= 0 && !sender.isEmpty() && !isSelf(sender)
                && state.notify(channel) == ChatChannelState.Notify.ALL) {
            MentionSound.playSoft();
        }
    }

    /* ------------------------------------------------ filters ------------------------------------------------- */

    /** The server's timed tips, which sign as Wixie ({@code RandomMessageHandler}, {@code message.roll_mod.broadcast.*}). */
    private static final String WIXIE_KEY = "message.roll_mod.broadcast.";

    /** Whether the chat settings leave {@code message} (an untagged line) out: Wixie, Discord, deaths, advancements. */
    private static boolean filteredOut(Component message) {
        ChatChannelState state = ChatChannelState.get();
        if (state.hideDiscord() && isDiscord(message)) return true;
        if (!(message.getContents() instanceof TranslatableContents translatable)) return false;
        String key = translatable.getKey();
        if (key.startsWith(WIXIE_KEY)) return state.hideWixie();
        if (key.startsWith("death.")) return !shown(state.deaths(), translatable);
        if (key.startsWith("chat.type.advancement.")) return !shown(state.advancements(), translatable);
        return false;
    }

    /** Whether a death or advancement line of whoever its first argument names is shown under {@code from}. */
    private static boolean shown(ChatChannelState.MessagesFrom from, TranslatableContents line) {
        return switch (from) {
            case EVERYONE -> true;
            case NOBODY -> false;
            case TEAM -> {
                Object[] args = line.getArgs();
                if (args.length == 0) yield true;
                String name = args[0] instanceof Component c
                        ? (c.getStyle().getInsertion() != null ? c.getStyle().getInsertion() : c.getString())
                        : String.valueOf(args[0]);
                yield isSelf(name) || teammate(name);
            }
        };
    }

    private static boolean isDiscord(Component message) {
        String plain = message.getString().stripLeading().toLowerCase(Locale.ROOT);
        return plain.startsWith("[discord") || plain.startsWith("[дискорд") || plain.startsWith("[ds]");
    }

    private static boolean isSelf(String name) {
        var player = Minecraft.getInstance().player;
        return player != null && player.getGameProfile().getName().equalsIgnoreCase(name);
    }

    /** Whether {@code name} is in the player's FTB Teams party. */
    private static boolean teammate(String name) {
        if (!ModList.get().isLoaded("ftbteams")) return false;
        var connection = Minecraft.getInstance().getConnection();
        if (connection == null) return false;
        var info = connection.getPlayerInfo(name);
        return info != null && Teams.member(info.getProfile().getId());
    }

    /** Kept apart so FTB Teams' classes are only resolved with it loaded. */
    private static final class Teams {
        static boolean member(java.util.UUID id) {
            var api = dev.ftb.mods.ftbteams.api.FTBTeamsAPI.api();
            if (!api.isClientManagerLoaded()) return false;
            var team = api.getClientManager().selfTeam();
            return team != null && team.isPartyTeam() && team.getMembers().contains(id);
        }

        static boolean inParty() {
            var api = dev.ftb.mods.ftbteams.api.FTBTeamsAPI.api();
            if (!api.isClientManagerLoaded()) return false;
            var team = api.getClientManager().selfTeam();
            return team != null && team.isPartyTeam();
        }
    }

    /** The channel a line Xaero's minimap is turning into its own goes to, while it does. */
    @Nullable
    private static ChatChannel handingOver;

    /**
     * A waypoint shared from Xaero's map arrives on a channel like any message, but Xaero only reads shares
     * from vanilla chat. So the line is handed to it as one; Xaero answers with its own line (the waypoint,
     * with an "add" button), which {@link #intercept} files under the same channel. False when Xaero is
     * absent or did not take it — the line is then shown as it is.
     */
    private static boolean handToXaero(ChatChannel channel, Component message) {
        if (!ModList.get().isLoaded("xaerominimap")) return false;
        String text = message.getString();
        if (!text.contains("xaero-waypoint:") && !text.contains("xaero_waypoint:")) return false;
        handingOver = channel;
        try {
            ClientChatReceivedEvent.System event = new ClientChatReceivedEvent.System(message, false);
            NeoForge.EVENT_BUS.post(event);
            return event.isCanceled();
        } finally {
            handingOver = null;
        }
    }

    /**
     * Everything that is not a channel line. At {@code LOWEST}, so the stored copy carries whatever
     * other mods changed, and not at all when another listener already cancelled it. Always cancelled:
     * the line reaches the vanilla chat through {@link #add}, like the channel lines.
     */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onReceived(ClientChatReceivedEvent event) {
        // The action bar is not chat.
        if (event instanceof ClientChatReceivedEvent.System system && system.isOverlay()) return;
        // Our own hand-over to Xaero (handToXaero): the channel line itself is filed there.
        if (handingOver != null) return;
        Component message = event.getMessage();
        ChatChannel channel = classify(message, event instanceof ClientChatReceivedEvent.Player);
        event.setCanceled(true);
        // Left out by the chat settings (hub Settings → Chat): not stored, not shown.
        if (filteredOut(message)) return;
        add(channel, message, "");
    }

    /**
     * Which tab an untagged line belongs in. By translation key where vanilla has one, so it works in
     * every language; Discord lines by the bridge's {@code [Discord]} tag.
     */
    static ChatChannel classify(Component message, boolean playerChat) {
        String plain = message.getString().stripLeading().toLowerCase(Locale.ROOT);
        // The server locks plain chat, so player chat that still arrives is a bridge or another mod's.
        if (playerChat || plain.startsWith("[discord") || plain.startsWith("[дискорд") || plain.startsWith("[ds]")) {
            return ChatChannel.GLOBAL;
        }
        if (message.getContents() instanceof TranslatableContents translatable) {
            String key = translatable.getKey();
            if (key.startsWith("commands.message.display.")) {
                Object[] args = translatable.getArgs();
                if (args.length > 0) {
                    String name = args[0] instanceof Component c ? c.getString() : String.valueOf(args[0]);
                    if (!name.isBlank()) pmPartner = name;
                }
                return ChatChannel.PM;
            }
            // "[Name: did something]", the echo of other operators' commands.
            // Was the Команди (DEV) tab, now gone: other operators' command echoes go to Система.
            if (key.equals("chat.type.admin") && devAccess) return ChatChannel.SPAM;
        }
        // KubeJS's own lines — reload results, script errors, /kubejs answers — are staff business.
        if (devAccess && isKubeJs(message)) return ChatChannel.SPAM;
        // Advancements, deaths, joins and leaves, announcements and everything else.
        return ChatChannel.SPAM;
    }

    /**
     * Links in a line nobody made clickable — vanilla chat in singleplayer, a bridge's plain text —
     * become links here, GIFs the {@code [GIF]} that opens {@link GifViewer}. Lines the server already
     * rendered (they carry click events) are left as they are.
     */
    private static Component decorate(Component message) {
        if (!message.getString().contains("http") || hasClick(message)) return message;
        return EmojiRegistry.render(message);
    }

    private static boolean hasClick(Component component) {
        if (component.getStyle().getClickEvent() != null) return true;
        if (component.getContents() instanceof TranslatableContents translatable) {
            for (Object arg : translatable.getArgs()) {
                if (arg instanceof Component argument && hasClick(argument)) return true;
            }
        }
        for (Component sibling : component.getSiblings()) {
            if (hasClick(sibling)) return true;
        }
        return false;
    }

    @Nullable
    private static Line add(ChatChannel channel, Component raw, String sender) {
        dirty = true;
        Component message = decorate(raw);
        Line repeated = latest(channel);
        Line line;
        if (repeated != null && repeated.text.equals(message.getString())) {
            // Spam: one line, counted, brought back down to the newest place.
            LINES.remove(repeated);
            repeated.count++;
            repeated.time = System.currentTimeMillis();
            LINES.add(repeated);
            line = repeated;
        } else {
            line = new Line(channel, message, sender);
            LINES.add(line);
            while (LINES.size() > CAPACITY) LINES.removeFirst();
        }

        if (!shows(channel)) {
            UNREAD.add(channel);
        } else if (line.count > 1) {
            // The vanilla chat cannot change a line in place; rebuild it from here.
            rebuild();
        } else {
            show(chat(), line);
        }
        return line;
    }

    @Nullable
    private static Line latest(ChatChannel channel) {
        for (int i = LINES.size() - 1; i >= 0; i--) {
            if (LINES.get(i).channel == channel) return LINES.get(i);
        }
        return null;
    }

    /* ---------------------------------------------- saved lines ---------------------------------------------- */

    /** Where this server's lines are saved, and the registries their components are written with. */
    @Nullable private static Path saveFile;
    @Nullable private static HolderLookup.Provider registries;
    private static boolean dirty;
    private static int ticks;

    /** How far apart, in ms, a join-history line and a saved one may be stamped and still be the same line. */
    private static final long SAME_LINE_MS = 60_000;

    private static boolean restored(ChatChannel channel, String text, long time) {
        for (Line line : LINES) {
            if (line.restored && line.channel == channel && line.text.equals(text)
                    && Math.abs(line.time - time) <= SAME_LINE_MS) return true;
        }
        return false;
    }

    @SubscribeEvent
    public static void onLoggingIn(ClientPlayerNetworkEvent.LoggingIn event) {
        registries = event.getPlayer().registryAccess();
        saveFile = ClientChatSaves.file();
        dirty = false;
        ticks = 0;
        if (saveFile == null) return;
        // Before anything already received while joining.
        List<Line> back = new ArrayList<>();
        for (ClientChatSaves.Saved saved : ClientChatSaves.read(saveFile, registries)) {
            Line line = new Line(saved.channel(), saved.message(), saved.sender());
            line.count = saved.count();
            if (saved.time() > 0) line.time = saved.time();
            line.restored = true;
            back.add(line);
        }
        if (back.isEmpty()) return;
        LINES.addAll(0, back);
        while (LINES.size() > CAPACITY) LINES.removeFirst();
        rebuild();
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        if (!dirty || saveFile == null || ++ticks < SAVE_TICKS) return;
        save();
    }

    private static void save() {
        ticks = 0;
        dirty = false;
        if (saveFile == null || registries == null) return;
        List<ClientChatSaves.Saved> saved = new ArrayList<>(LINES.size());
        for (Line line : LINES) {
            saved.add(new ClientChatSaves.Saved(line.channel, line.message, line.sender, line.count, line.time));
        }
        ClientChatSaves.write(saveFile, saved, registries);
    }

    @SubscribeEvent
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        if (dirty) save();
        saveFile = null;
        registries = null;
        LINES.clear();
        UNREAD.clear();
        devAccess = false;
        pmPartner = null;
    }

    /* ------------------------------------------------- state -------------------------------------------------- */

    /** Whether {@code channel} has lines the player has not had on screen yet. */
    public static boolean unread(ChatChannel channel) {
        return UNREAD.contains(channel);
    }

    public static boolean devAccess() {
        return devAccess;
    }

    public static void setDevAccess(boolean on) {
        devAccess = on;
    }

    @Nullable
    public static String pmPartner() {
        return pmPartner;
    }

    public static void setPmPartner(@Nullable String name) {
        pmPartner = name == null || name.isBlank() ? null : name;
    }

    /** A line on screen: the channel it came on, who wrote it (empty for none), its text and when it came. */
    public record Written(ChatChannel channel, String sender, String text, long time) {}

    /** The line that {@code onScreen} (a vanilla chat entry's component) shows, or null. */
    @Nullable
    public static Written writtenBy(Component onScreen) {
        for (int i = LINES.size() - 1; i >= 0; i--) {
            Line line = LINES.get(i);
            if (line.onScreen == onScreen) return new Written(line.channel, line.sender, line.text, line.time);
        }
        return null;
    }

    /** Whether any private message has been seen this session — the PM tab shows its player list until then. */
    public static boolean hasPmLines() {
        return latest(ChatChannel.PM) != null;
    }

    /* ------------------------------------------------- views -------------------------------------------------- */

    /** Refills the vanilla chat with what the current view shows — after a channel button is clicked. */
    public static void refresh() {
        // The view now on screen has been read: All the channels it shows, a channel view its own.
        ChatButton view = ChatChannelState.get().view();
        if (ChatButton.ALL.equals(view.id())) {
            UNREAD.removeIf(ChatChannelState.get()::inAll);
        } else if (view.channel() != null) {
            UNREAD.remove(view.channel());
        }
        rebuild();
    }

    private static void rebuild() {
        ChatComponent chat = chat();
        chat.clearMessages(false);
        for (Line line : LINES) {
            if (shows(line.channel)) show(chat, line);
        }
    }

    /** True while this class itself is putting a line in the vanilla chat. */
    private static boolean showing;

    private static void show(ChatComponent chat, Line line) {
        Component message = line.shown();
        line.onScreen = message;
        showing = true;
        try {
            chat.addMessage(message);
        } finally {
            showing = false;
        }
    }

    /**
     * A line some mod put straight into the chat window rather than sending it as a message —
     * update notices, greetings, client-side tips ({@code ChatComponentStoreMixin}). Sorted like any
     * other untagged line, so it lands in its tab (usually Spam). False when it is this class's own
     * line, which the chat window should take as it is.
     */
    public static boolean intercept(Component message) {
        if (showing) return false;
        add(handingOver != null ? handingOver : classify(message, false), message, "");
        return true;
    }

    /** A line from KubeJS: it names itself, or one of its parts is a KubeJS translation or {@code /kubejs} link. */
    private static boolean isKubeJs(Component message) {
        if (message.getString().toLowerCase(Locale.ROOT).contains("kubejs")) return true;
        if (message.getContents() instanceof TranslatableContents translatable
                && translatable.getKey().startsWith("kubejs")) return true;
        ClickEvent click = message.getStyle().getClickEvent();
        if (click != null && click.getValue().startsWith("/kubejs")) return true;
        for (Component sibling : message.getSiblings()) {
            if (isKubeJs(sibling)) return true;
        }
        return false;
    }

    /** Whether the chat screen is open; closed, the chat shows the All tab whatever tab is picked. */
    private static boolean open;

    /** The chat screen opened or closed: the lines shown follow. */
    public static void setOpen(boolean isOpen) {
        if (open == isOpen) return;
        open = isOpen;
        rebuild();
    }

    /** Whether the player is in an FTB Teams party team, which the team chat tab is for. */
    public static boolean inPartyTeam() {
        if (!ModList.get().isLoaded("ftbteams")) return false;
        try {
            return Teams.inParty();
        } catch (Throwable t) {
            return false;
        }
    }

    /** Whether the current view shows a line of {@code channel}. */
    private static boolean shows(ChatChannel channel) {
        ChatChannelState state = ChatChannelState.get();
        // Closed: the lines over the game are All's, so nothing new is missed in another tab.
        if (!open) return state.inAll(channel);
        ChatButton view = state.view();
        // All shows every channel the player has not taken out of it (Spam and DEV, by default).
        if (ChatButton.ALL.equals(view.id())) return state.inAll(channel);
        return channel == view.channel();
    }

    private static ChatComponent chat() {
        return Minecraft.getInstance().gui.getChat();
    }
}
