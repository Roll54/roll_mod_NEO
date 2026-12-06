package com.roll_54.roll_mod.minestar.hunger;

import com.roll_54.roll_mod.RollMod;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/**
 * After death the player comes back with a full stomach, all of it: vanilla fills 20, which left the extra hunger bars
 * of a bigger stomach ({@link HungerScaling}) empty. Leaving the End is not a death and keeps what the player had.
 */
@EventBusSubscriber(modid = RollMod.MODID)
public final class HungerRespawn {

    private HungerRespawn() {}

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.isEndConquered() || !(event.getEntity() instanceof ServerPlayer player)) return;
        player.getFoodData().setFoodLevel(HungerScaling.maxFood(player));
        // Once more a moment later: mods that give max health (and with it the extra bars) may put it back on the
        // respawned player only after this event.
        player.server.execute(() -> {
            if (player.isAlive()) player.getFoodData().setFoodLevel(HungerScaling.maxFood(player));
        });
    }
}
