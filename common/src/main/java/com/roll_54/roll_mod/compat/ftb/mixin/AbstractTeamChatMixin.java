package com.roll_54.roll_mod.compat.ftb.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.roll_54.roll_mod.minestar.chat.ChatChannel;
import com.roll_54.roll_mod.minestar.chat.ChatChannels;
import com.roll_54.roll_mod.minestar.chat.ChatLog;
import com.roll_54.roll_mod.minestar.chat.ChatMentions;
import com.roll_54.roll_mod.minestar.chat.TeamChatCommand;
import com.roll_54.roll_mod.minestar.data.MuteStore;
import com.roll_54.roll_mod.minestar.moderation.ProhibitedLetters;
import dev.ftb.mods.ftbteams.data.AbstractTeam;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.UUID;

/**
 * FTB Teams' team chat in roll_mod's chat window. Every team message (the chat in FTB Teams' team screen, its
 * "redirect chat to team", and roll_mod's {@code /tm}, which goes through here as well) passes
 * {@code AbstractTeam.sendMessage}: FTB keeps it in the team's history and shows it in its screen, but writes it to each
 * member's chat as a plain system line, which roll_mod's chat would sort away from the Team channel. That line goes to
 * the Team channel instead, as roll_mod's own team line, with "@Name" pings. Mutes and the prohibited letters hold here
 * too, since the team screen sends no command or chat event roll_mod would otherwise see.
 */
@Mixin(value = AbstractTeam.class, remap = false)
public abstract class AbstractTeamChatMixin {

    @Inject(method = "sendMessage(Ljava/util/UUID;Lnet/minecraft/network/chat/Component;)V", at = @At("HEAD"),
            cancellable = true)
    private void roll_mod$checkWriter(UUID from, Component text, CallbackInfo ci) {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        ServerPlayer writer = server == null ? null : server.getPlayerList().getPlayer(from);
        if (writer == null) return;
        if (MuteStore.isMuted(from)) {
            ChatChannels.deliver(writer, ChatChannel.TEAM,
                    Component.translatable("msg.roll_mod.chat.team.muted").withStyle(ChatFormatting.RED));
            ci.cancel();
            return;
        }
        if (ProhibitedLetters.blockTeamMessage(writer, text.getString())) {
            ci.cancel();
            return;
        }
        AbstractTeam team = (AbstractTeam) (Object) this;
        ChatLog.write(ChatChannel.TEAM, String.format(java.util.Locale.US, "%s (%s) team=%s -> \"%s\" recipients=[%s]",
                writer.getGameProfile().getName(), from, team.getId(), text.getString(),
                team.getOnlineMembers().stream().map(p -> p.getGameProfile().getName())
                        .collect(java.util.stream.Collectors.joining(", "))));
    }

    @WrapOperation(method = "sendMessage(Ljava/util/UUID;Lnet/minecraft/network/chat/Component;)V",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/server/level/ServerPlayer;displayClientMessage(Lnet/minecraft/network/chat/Component;Z)V"))
    private void roll_mod$toTeamChannel(ServerPlayer member, Component ftbLine, boolean actionBar,
                                        Operation<Void> original,
                                        @com.llamalad7.mixinextras.sugar.Local(argsOnly = true) UUID from,
                                        @com.llamalad7.mixinextras.sugar.Local(argsOnly = true) Component text) {
        ServerPlayer writer = member.server.getPlayerList().getPlayer(from);
        if (writer == null) {
            // Not from a player on the server (nothing in roll_mod or FTB Teams sends such): FTB's own line, tagged Team.
            ChatChannels.deliver(member, ChatChannel.TEAM, ftbLine, from);
            return;
        }
        String plain = text.getString();
        ChatChannels.deliver(member, ChatChannel.TEAM,
                TeamChatCommand.line(member.server, writer.getDisplayName(), plain), from);
        ChatMentions.ping(writer, ChatChannel.TEAM, plain, java.util.List.of(member));
    }
}
