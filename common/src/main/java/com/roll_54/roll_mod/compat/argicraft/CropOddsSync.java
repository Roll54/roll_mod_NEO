package com.roll_54.roll_mod.compat.argicraft;

import com.roll_54.roll_mod.RollMod;
import com.roll_54.roll_mod.network.packet.CropOddsSettingsPacket;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Keeps clients' {@link CropOddsSettings} in step with the server: sent on login, and re-sent to everyone
 * when {@code /gamerule randomTickSpeed} or a config reload changes them (checked every 5 s).
 */
@EventBusSubscriber(modid = RollMod.MODID)
public final class CropOddsSync {

    private static final int CHECK_EVERY_TICKS = 100;

    private static CropOddsSettings lastSent;
    private static int ticks;

    private CropOddsSync() {
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            CropOddsSettings settings = CropOddsSettings.fromServer(player.server);
            lastSent = settings;
            PacketDistributor.sendToPlayer(player, new CropOddsSettingsPacket(settings));
        }
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        if (++ticks < CHECK_EVERY_TICKS) {
            return;
        }
        ticks = 0;
        CropOddsSettings settings = CropOddsSettings.fromServer(event.getServer());
        if (lastSent != null && !settings.equals(lastSent)) {
            lastSent = settings;
            PacketDistributor.sendToAllPlayers(new CropOddsSettingsPacket(settings));
        }
    }
}
