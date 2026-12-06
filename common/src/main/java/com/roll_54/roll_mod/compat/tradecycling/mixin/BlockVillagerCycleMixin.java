package com.roll_54.roll_mod.compat.tradecycling.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Trade Cycling's reroll for the villagers in Easy Villagers' trader blocks. Trade Cycling rerolls only a villager that
 * remembers its job site, and a villager kept in a block never does (it never ticks its brain; the block gives it its
 * profession), so the button did nothing there. For such a villager that one check passes; Trade Cycling then rerolls
 * and resends the offers as for any villager, and the block saves the villager on its own. Not applied without Trade
 * Cycling.
 */
@Pseudo
@Mixin(targets = "de.maxhenkel.tradecycling.TradeCyclingMod")
public abstract class BlockVillagerCycleMixin {

    private static final String EASY_VILLAGER = "de.maxhenkel.easyvillagers.entity.EasyVillagerEntity";

    @ModifyExpressionValue(method = "onCycleTrades(Lnet/minecraft/server/level/ServerPlayer;)V",
            at = @At(value = "INVOKE", target = "Ljava/util/Optional;isEmpty()Z", ordinal = 0), require = 0)
    private static boolean roll_mod$blockVillagerHasJob(boolean noJobSite, @Local(argsOnly = true) ServerPlayer player) {
        if (!noJobSite || player == null) return noJobSite;
        try {
            Object trader = player.containerMenu.getClass().getMethod("getTrader").invoke(player.containerMenu);
            for (Class<?> c = trader == null ? null : trader.getClass(); c != null; c = c.getSuperclass()) {
                if (c.getName().equals(EASY_VILLAGER)) return false;
            }
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            // not a merchant screen Trade Cycling knows
        }
        return noJobSite;
    }
}
