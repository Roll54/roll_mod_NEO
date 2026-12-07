package com.roll_54.roll_mod.minestar.moderation;

import com.mojang.authlib.GameProfile;
import com.roll_54.roll_mod.RollMod;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import org.jetbrains.annotations.Nullable;

/**
 * The door: who is turned away, and at which point.
 *
 * <p>Two checks, because a ban deserves both.
 *
 * <ol>
 *   <li>{@link #loginRefusal}, asked by {@code PlayerListLoginGateMixin} from
 *       {@code PlayerList.canPlayerLogin} in the login phase — the same spot vanilla refuses its
 *       own ban list and whitelist. The connection is refused before configuration, so the player
 *       never enters a world: no join message, no chunk load, nothing to clean up. It runs on the
 *       server thread with the final profile (online or offline UUID), but there is no
 *       {@code ServerPlayer} yet, so the whitelist bypass is answered from the profile: operator
 *       level and LuckPerms' stored data.
 *       (NeoForge 21.1 still ships {@code PlayerNegotiationEvent} but never fires it, which is why
 *       the gate is a mixin.)
 *   <li>{@link PlayerEvent.PlayerLoggedInEvent} re-checks the ban and the whitelist with the full
 *       {@code ServerPlayer} permission check. A backstop: it catches a ban issued, or a bypass
 *       lost, between login and join, and an offline LuckPerms lookup that failed.
 * </ol>
 */
@EventBusSubscriber(modid = RollMod.MODID)
public final class ModerationEvents {

    private ModerationEvents() {}

    /**
     * Why this profile may not log in, as the disconnect screen to show, or {@code null} to let it
     * through. The ban wins over the whitelist.
     *
     * <p>The whitelist bypass may call into LuckPerms' {@code loadUser} (bounded at 3 s) on the
     * server thread. That only happens while the server is closed, for a non-operator who is not
     * banned, and LuckPerms' storage is local, so it costs milliseconds in practice.
     */
    public static @Nullable Component loginRefusal(MinecraftServer server, GameProfile profile) {
        BanStore.Ban ban = BanStore.ban(profile.getId());
        if (ban != null) {
            RollMod.LOGGER.info("[Moderation] refused {}: banned.", profile.getName());
            return ModerationService.banScreen(ban);
        }
        if (WhitelistStore.enabled() && !ModerationPermissions.bypassesWhitelist(server, profile)) {
            RollMod.LOGGER.info("[Moderation] refused {}: the server is closed.", profile.getName());
            return ModerationService.whitelistScreen();
        }
        return null;
    }

    @SubscribeEvent
    public static void onLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;

        BanStore.Ban ban = BanStore.ban(player.getUUID());
        if (ban != null) {
            player.connection.disconnect(ModerationService.banScreen(ban));
            return;
        }

        if (WhitelistStore.enabled() && !ModerationPermissions.bypassesWhitelist(player)) {
            RollMod.LOGGER.info("[Moderation] turned away {}: the server is closed.",
                    player.getGameProfile().getName());
            player.connection.disconnect(ModerationService.whitelistScreen());
            return;
        }

        ModerationStatus.sendTo(player);
    }
}
