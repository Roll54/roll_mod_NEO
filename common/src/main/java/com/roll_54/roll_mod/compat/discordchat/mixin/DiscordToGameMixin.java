package com.roll_54.roll_mod.compat.discordchat.mixin;

import com.roll_54.roll_mod.compat.discordchat.DiscordBridge;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Discord &amp; Chat Images sends each message from Discord to every player through
 * {@code MinecraftMessageSender.sendSystemMessageToAllPlayers}, as a system line; it lands on roll_mod's Global
 * channel instead ({@link DiscordBridge#deliverFromDiscord}). Not applied without the mod.
 */
@Pseudo
@Mixin(targets = "com.denisnumb.discord_chat_mod.chat.MinecraftMessageSender")
public abstract class DiscordToGameMixin {

    @Inject(method = "sendSystemMessageToAllPlayers(Lnet/minecraft/network/chat/Component;)V", at = @At("HEAD"),
            cancellable = true, require = 0)
    private static void roll_mod$toGlobal(Component message, CallbackInfo ci) {
        var server = ServerLifecycleHooks.getCurrentServer();
        if (server == null) return;
        ci.cancel();
        // The mod builds these off the server thread (Discord's): delivered on it.
        server.execute(() -> DiscordBridge.deliverFromDiscord(server, message));
    }
}
