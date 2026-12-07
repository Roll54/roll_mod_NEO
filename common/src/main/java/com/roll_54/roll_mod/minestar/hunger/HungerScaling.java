package com.roll_54.roll_mod.minestar.hunger;

import com.roll_54.roll_mod.config.MyConfig;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodConstants;
import org.jetbrains.annotations.Nullable;

/**
 * More max health, a bigger stomach: from {@code hunger.firstExtraBarAt} max health (30) every
 * {@code hunger.healthPerBar} (10) more adds a hunger bar of 20, and food drains that many times faster. A full stomach
 * lasts as long as vanilla's (twice that at the default {@code hunger.exhaustionScale} of 0.5), it just takes that much more food to fill. Applied to vanilla's {@code FoodData}
 * by {@code FoodDataScalingMixin}; with extra bars healing goes on down to {@code hunger.regenDownTo} food; the config syncs to clients, which need the same max to know whether you can eat.
 */
public final class HungerScaling {
    private HungerScaling() {}

    /** Hunger bars of 20 this player has: 1 below 30 max health, 2 at 30, 3 at 40... */
    public static int bars(@Nullable Player player) {
        if (player == null) return 1;
        MyConfig.HungerSettings cfg = MyConfig.INSTANCE == null ? null : MyConfig.INSTANCE.hunger;
        if (cfg == null || !cfg.scaleWithHealth) return 1;
        float maxHealth = player.getMaxHealth();
        if (maxHealth < cfg.firstExtraBarAt) return 1;
        return 2 + (int) ((maxHealth - cfg.firstExtraBarAt) / Math.max(1, cfg.healthPerBar));
    }

    public static int maxFood(@Nullable Player player) {
        return bars(player) * FoodConstants.MAX_FOOD;
    }

    /**
     * Food natural regeneration needs (vanilla 18): with one bar vanilla's, with more {@code hunger.regenDownTo} (10),
     * so the whole stomach down to that feeds healing.
     */
    public static int regenFoodAt(@Nullable Player player) {
        if (bars(player) <= 1) return FoodConstants.HEAL_LEVEL;
        MyConfig.HungerSettings cfg = MyConfig.INSTANCE.hunger;
        return Math.min(maxFood(player) - 2, cfg.regenDownTo);
    }

    /**
     * What one point of exhaustion becomes: {@code hunger.exhaustionScale} (0.5), times as many as there are bars if
     * {@code hunger.fasterDrain}.
     */
    public static float exhaustionMultiplier(@Nullable Player player) {
        MyConfig.HungerSettings cfg = MyConfig.INSTANCE == null ? null : MyConfig.INSTANCE.hunger;
        if (cfg == null) return 1f;
        float scale = cfg.exhaustionScale.get();
        return cfg.fasterDrain ? scale * bars(player) : scale;
    }
}
