package com.roll_54.roll_mod.compat.easyvillagers.mixin;

import com.roll_54.roll_mod.compat.opac.OpacClaims;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * No taking villagers out of other people's claims with Easy Villagers. It picks a villager up through a packet of
 * its own, which ends in {@code VillagerEvents.pickUp} on the server and never passes the interaction events Open
 * Parties and Claims guards, so the claim is checked here: a villager standing in a chunk the player has no access to
 * (OPAC: not their own, their party's or an ally's claim) stays where it is. Not applied without Easy Villagers.
 */
@Pseudo
@Mixin(targets = "de.maxhenkel.easyvillagers.events.VillagerEvents")
public abstract class VillagerPickupClaimMixin {

    @Inject(method = "pickUp", at = @At("HEAD"), cancellable = true, require = 0)
    private static void roll_mod$keepOthersVillagers(Villager villager, Player player, CallbackInfo ci) {
        if (!(player instanceof ServerPlayer serverPlayer) || !(villager.level() instanceof ServerLevel level)) return;
        if (serverPlayer.hasPermissions(2)) return;
        if (OpacClaims.mayAccess(serverPlayer, level, villager.blockPosition())) return;
        ci.cancel();
        serverPlayer.displayClientMessage(Component.translatable("msg.roll_mod.villagers.claimed")
                .withStyle(ChatFormatting.RED), true);
    }
}
