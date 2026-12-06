package com.roll_54.roll_mod_client.client.crops;

import com.roll_54.roll_mod.compat.argicraft.CropOddsSettings;
import com.roll_54.roll_mod_client.RollModClient;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;

/** Forgets the last server's crop-odds settings, so the next server (or single player) isn't shown them. */
@EventBusSubscriber(modid = RollModClient.MODID, value = Dist.CLIENT)
public final class CropOddsClientEvents {
    private CropOddsClientEvents() {}

    @SubscribeEvent
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        CropOddsSettings.setSynced(null);
    }
}
