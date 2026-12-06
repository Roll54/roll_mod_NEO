package com.roll_54.roll_mod.compat.tradingpost.mixin;

import com.roll_54.roll_mod.compat.tradingpost.EasyVillagersTradingPost;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.trading.MerchantOffer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A trade, or closing the post, writes an Easy Villagers block's villager back into its block ({@link EasyVillagersTradingPost}). */
@Pseudo
@Mixin(targets = "fuzs.tradingpost.world.entity.npc.MerchantCollection")
public abstract class MerchantCollectionMixin {

    @Inject(method = "notifyTrade(Lnet/minecraft/world/item/trading/MerchantOffer;)V", at = @At("TAIL"), require = 0)
    private void roll_mod$saveTraded(MerchantOffer offer, CallbackInfo ci) {
        try {
            Object current = this.getClass().getMethod("getCurrentMerchant").invoke(this);
            EasyVillagersTradingPost.saveBack(current);
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            // nothing to write back
        }
    }

    @Inject(method = "setTradingPlayer(Lnet/minecraft/world/entity/player/Player;)V", at = @At("TAIL"), require = 0)
    private void roll_mod$saveOnClose(Player player, CallbackInfo ci) {
        if (player == null) EasyVillagersTradingPost.saveAll();
    }
}
