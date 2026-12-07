package com.roll_54.roll_mod.compat.discordchat;

import com.roll_54.roll_mod.RollMod;
import com.roll_54.roll_mod.minestar.chat.ChatChannel;
import com.roll_54.roll_mod.minestar.chat.ChatChannels;
import com.roll_54.roll_mod.minestar.chat.ChatLog;
import com.roll_54.roll_mod.minestar.chat.ChatHistory;
import com.roll_54.roll_mod.minestar.chat.emoji.EmojiRegistry;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.fml.ModList;

import java.lang.reflect.Method;
import java.util.Optional;
import java.util.UUID;

/**
 * roll_mod's chat and Discord &amp; Chat Images (discord_chat_mod), both ways.
 * <ul>
 *     <li>Game → Discord: the Discord mod forwards vanilla chat, which roll_mod locks (players talk through
 *     {@code /gc}); so every Global message is sent to the mod's chat channel through its public API, under the
 *     player's name ({@link #sendGlobal}).</li>
 *     <li>Discord → game: the mod hands each Discord message to every player as a system line, which put it in the
 *     System tab; {@code DiscordToGameMixin} takes it there and delivers it on the Global channel instead
 *     ({@link #deliverFromDiscord}), emojis and links drawn.</li>
 * </ul>
 * The API is reached through reflection: the mod is not on roll_mod's classpath, and everything is skipped without it.
 */
public final class DiscordBridge {

    public static final String MOD_ID = "discord_chat_mod";
    private static final String API = "com.denisnumb.discord_chat_mod.api.";

    private DiscordBridge() {}

    public static boolean present() {
        return ModList.get().isLoaded(MOD_ID);
    }

    /** A Global message to Discord's chat channel, from {@code sender}. Async on the mod's side; never throws. */
    public static void sendGlobal(ServerPlayer sender, String text) {
        if (!present() || text.isBlank()) return;
        try {
            Class<?> apiType = Class.forName(API + "DiscordChatApi");
            Optional<?> api = (Optional<?>) apiType.getMethod("get").invoke(null);
            if (api.isEmpty()) return;
            Object handle = apiType.getMethod("forMod", String.class).invoke(api.get(), RollMod.MODID);
            Object channel = Class.forName(API + "Channels").getField("CHAT").get(null);
            Class<?> messageType = Class.forName(API + "DiscordMessage");
            Class<?> senderType = Class.forName(API + "Sender");
            Object builder = messageType.getMethod("builder").invoke(null);
            Class<?> builderType = builder.getClass();
            builderType.getMethod("content", String.class).invoke(builder, clip(text));
            Object player = senderType.getMethod("player", UUID.class, String.class)
                    .invoke(null, sender.getUUID(), sender.getGameProfile().getName());
            builderType.getMethod("sender", senderType).invoke(builder, player);
            Object message = builderType.getMethod("build").invoke(builder);
            Method send = handle.getClass().getMethod("send", Class.forName(API + "ChannelKey"), messageType);
            send.setAccessible(true);
            send.invoke(handle, channel, message);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            RollMod.LOGGER.debug("[Discord] could not send a Global message to Discord", e);
        }
    }

    /** Discord caps a message at 2000 characters. */
    private static String clip(String text) {
        return text.length() <= 2000 ? text : text.substring(0, 1999) + "…";
    }

    /** A line from Discord: to every player on the Global channel, kept in its history once. */
    public static void deliverFromDiscord(MinecraftServer server, Component message) {
        Component line = EmojiRegistry.render(message);
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            ChatChannels.deliver(player, ChatChannel.GLOBAL, line);
        }
        ChatHistory.add(ChatChannel.GLOBAL, line, null);
        ChatLog.discord(line.getString());
    }
}
