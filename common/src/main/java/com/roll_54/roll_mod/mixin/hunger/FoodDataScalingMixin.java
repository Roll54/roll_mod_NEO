package com.roll_54.roll_mod.mixin.hunger;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.roll_54.roll_mod.minestar.hunger.FoodDataOwner;
import com.roll_54.roll_mod.minestar.hunger.HungerScaling;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodData;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * {@link HungerScaling} on vanilla's stomach: the hardcoded 20 (max food: eating cap, "can eat", saturated regen) and
 * 18 (slow regen) become the player's own max and {@link HungerScaling#regenFoodAt} (10 with extra bars), and every bit of exhaustion is multiplied.
 */
@Mixin(FoodData.class)
public abstract class FoodDataScalingMixin implements FoodDataOwner {
    @Shadow
    private int foodLevel;
    @Shadow
    private float saturationLevel;

    @Unique
    private @Nullable Player roll_mod$owner;

    @Override
    public @Nullable Player roll_mod$owner() {
        return this.roll_mod$owner;
    }

    @Override
    public void roll_mod$setOwner(Player player) {
        this.roll_mod$owner = player;
    }

    /**
     * The server re-links here every tick, since a respawn hands the old player's FoodData to the new one. A stomach
     * bigger than the max (max health just dropped) shrinks to it.
     */
    @Inject(method = "tick", at = @At("HEAD"))
    private void roll_mod$linkAndClamp(Player player, CallbackInfo ci) {
        this.roll_mod$owner = player;
        int max = HungerScaling.maxFood(player);
        if (this.foodLevel > max) this.foodLevel = max;
        if (this.saturationLevel > this.foodLevel) this.saturationLevel = this.foodLevel;
    }

    @ModifyExpressionValue(method = {"add", "needsFood"}, at = @At(value = "CONSTANT", args = "intValue=20"))
    private int roll_mod$maxFood(int original) {
        return HungerScaling.maxFood(this.roll_mod$owner);
    }

    @ModifyExpressionValue(method = "tick", at = @At(value = "CONSTANT", args = "intValue=20"))
    private int roll_mod$saturatedRegenAt(int original) {
        return HungerScaling.maxFood(this.roll_mod$owner);
    }

    @ModifyExpressionValue(method = "tick", at = @At(value = "CONSTANT", args = "intValue=18"))
    private int roll_mod$regenAt(int original) {
        return HungerScaling.regenFoodAt(this.roll_mod$owner);
    }

    @ModifyVariable(method = "addExhaustion", at = @At("HEAD"), argsOnly = true)
    private float roll_mod$fasterDrain(float exhaustion) {
        return exhaustion * HungerScaling.exhaustionMultiplier(this.roll_mod$owner);
    }
}
