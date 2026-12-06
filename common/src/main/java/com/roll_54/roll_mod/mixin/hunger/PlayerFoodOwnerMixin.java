package com.roll_54.roll_mod.mixin.hunger;

import com.roll_54.roll_mod.minestar.hunger.FoodDataOwner;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Links a player's FoodData to them as it is made, so the client (which never ticks FoodData) knows its max too. */
@Mixin(Player.class)
public abstract class PlayerFoodOwnerMixin {
    @Shadow
    protected FoodData foodData;

    @Inject(method = "<init>", at = @At("TAIL"))
    private void roll_mod$linkFoodData(CallbackInfo ci) {
        ((FoodDataOwner) this.foodData).roll_mod$setOwner((Player) (Object) this);
    }
}
