package com.roll_54.roll_mod.minestar.chat;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.roll_54.roll_mod.RollMod;
import com.roll_54.roll_mod.compat.ftb.TeamsFacade;
import com.roll_54.roll_mod.minestar.data.MuteStore;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Team chat, {@code /tm <message>}: what the Team button over the chat box sends through. Reaches the online
 * members of the sender's FTB Teams team (a party team, not the solo "player team"), and nobody else — no chat
 * event is posted, so no bridge carries it out. "@Name" pings like everywhere else ({@link ChatMentions}).
 */
@EventBusSubscriber(modid = RollMod.MODID)
public final class TeamChatCommand {

    private TeamChatCommand() {}

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("tm")
                .then(Commands.argument("message", StringArgumentType.greedyString())
                        .executes(ctx -> {
                            send(ctx.getSource().getPlayerOrException(),
                                    StringArgumentType.getString(ctx, "message").trim());
                            return 1;
                        })));
    }

    /** The Team channel's line for a team message: its tag, the writer, the text in aqua with "@Name" pings. */
    public static Component line(net.minecraft.server.MinecraftServer server, Component writer, String text) {
        return Component.literal("")
                .append(Component.translatable("msg.roll_mod.chat.team.tag").withStyle(ChatFormatting.DARK_AQUA))
                .append(writer)
                .append(Component.literal(": ").withStyle(ChatFormatting.WHITE))
                .append(ChatMentions.text(server, text, ChatFormatting.AQUA));
    }

    /**
     * Sends a team message: {@code /tm}, and plain chat while FTB Teams' "redirect chat to team" is on. Goes through FTB
     * Teams' own team chat, so it is also in the chat of its team screen and its history; the FTB Teams mixin
     * ({@code AbstractTeamChatMixin}) delivers it to the Team channel. Without FTB Teams' chat it is delivered here.
     */
    public static void send(ServerPlayer sender, String text) {
        if (text.isEmpty()) return;
        if (MuteStore.isMuted(sender.getUUID())) {
            ChatChannels.deliver(sender, ChatChannel.TEAM,
                    Component.translatable("msg.roll_mod.chat.team.muted").withStyle(ChatFormatting.RED));
            return;
        }
        TeamsFacade.Party team = TeamsFacade.get().party(sender).orElse(null);
        if (team == null) {
            // On the team channel, so it still shows while the chat is filtered to Team.
            ChatChannels.deliver(sender, ChatChannel.TEAM,
                    Component.translatable("msg.roll_mod.chat.team.none").withStyle(ChatFormatting.GRAY));
            return;
        }

        List<ServerPlayer> online = new ArrayList<>();
        for (UUID member : team.members()) {
            ServerPlayer player = sender.server.getPlayerList().getPlayer(member);
            if (player != null) online.add(player);
        }

        boolean viaFtb = TeamsFacade.get().sendTeamMessage(sender, text);
        if (!viaFtb) {
            Component line = line(sender.server, sender.getDisplayName(), text);
            online.forEach(player -> ChatChannels.deliver(player, ChatChannel.TEAM, line, sender.getUUID()));
            ChatMentions.ping(sender, ChatChannel.TEAM, text, online);
        }
        if (online.size() <= 1) {
            ChatChannels.deliver(sender, ChatChannel.TEAM,
                    Component.translatable("msg.roll_mod.chat.team.nobody").withStyle(ChatFormatting.GRAY));
        }

        String logLine = String.format(Locale.US, "%s (%s) team=%s -> \"%s\" recipients=[%s]",
                sender.getGameProfile().getName(), sender.getUUID(), team.teamId(), text,
                online.stream().map(p -> p.getGameProfile().getName()).collect(Collectors.joining(", ")));
        RollMod.LOGGER.info("[TEAM] " + logLine);
        // Through FTB Teams' chat, AbstractTeamChatMixin writes the chat log line (it sees the team screen's too).
        if (!viaFtb) ChatLog.write(ChatChannel.TEAM, logLine);
    }
}
