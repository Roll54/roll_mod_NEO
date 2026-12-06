package com.roll_54.roll_mod.minestar.hunger;

import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

/** Implemented on vanilla's {@code FoodData}: the player whose stomach it is (vanilla's class has no link back). */
public interface FoodDataOwner {
    @Nullable Player roll_mod$owner();

    void roll_mod$setOwner(Player player);
}
