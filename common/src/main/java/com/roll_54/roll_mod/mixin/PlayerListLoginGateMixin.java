package com.roll_54.roll_mod.mixin;

import com.mojang.authlib.GameProfile;
import com.roll_54.roll_mod.minestar.moderation.ModerationEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.players.PlayerList;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.net.SocketAddress;

/**
 * The login gate: the mod's ban and "server closed" switch refuse the connection here, in the login
 * phase, exactly where vanilla refuses {@code banned-players.json} and {@code whitelist.json}. A
 * non-null answer disconnects before configuration, so the player never enters a world — no join
 * message, no chunk load, no {@code ServerPlayer}.
 */
@Mixin(PlayerList.class)
public abstract class PlayerListLoginGateMixin {

    @Shadow @Final private MinecraftServer server;

    @Inject(method = "canPlayerLogin", at = @At("HEAD"), cancellable = true)
    private void roll_mod$loginGate(SocketAddress address, GameProfile profile,
                                    CallbackInfoReturnable<Component> cir) {
        Component refusal = ModerationEvents.loginRefusal(server, profile);
        if (refusal != null) cir.setReturnValue(refusal);
    }
}
