package com.roll_54.roll_mod.compat.easyvillagers.mixin;

import com.roll_54.roll_mod.RollMod;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.fml.ModList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Visible Traders in Easy Villagers' trader blocks (Trader and Auto Trader). Visible Traders works out a villager's
 * locked trades in the villager's tick, but a villager kept in a block never ticks, so the screen got an empty list.
 * Right before the block opens trading, Visible Traders is asked to work them out now
 * ({@code VillagerDuck.visibleTraders$forceTradeGeneration}), and the block is marked so they are saved with the
 * villager. Reached through reflection: neither mod is on roll_mod's classpath. Not applied without Easy Villagers.
 */
@Pseudo
@Mixin(targets = "de.maxhenkel.easyvillagers.blocks.tileentity.TraderTileentityBase")
public abstract class TraderLockedTradesMixin {

    @Inject(method = "openTradingGUI(Lnet/minecraft/world/entity/player/Player;)Z",
            at = @At(value = "INVOKE",
                    target = "Lde/maxhenkel/easyvillagers/entity/EasyVillagerEntity;startTrading(Lnet/minecraft/world/entity/player/Player;)V"),
            require = 0)
    private void roll_mod$lockedTrades(Player player, CallbackInfoReturnable<Boolean> cir) {
        if (!ModList.get().isLoaded("visibletraders")) return;
        try {
            Object villager = this.getClass().getMethod("getVillagerEntity").invoke(this);
            if (villager == null) return;
            villager.getClass().getMethod("visibleTraders$forceTradeGeneration").invoke(villager);
            ((BlockEntity) (Object) this).setChanged();
        } catch (ReflectiveOperationException | RuntimeException e) {
            RollMod.LOGGER.debug("[EasyVillagers] could not have Visible Traders fill a trader block's locked trades", e);
        }
    }
}
