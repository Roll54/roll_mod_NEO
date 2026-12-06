package com.roll_54.roll_mod.compat.tradingpost.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.roll_54.roll_mod.compat.tradingpost.EasyVillagersTradingPost;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;
import java.util.function.Predicate;

/** The merchants a Trading Post finds also include Easy Villagers' trader blocks in its range ({@link EasyVillagersTradingPost}). */
@Pseudo
@Mixin(targets = "fuzs.tradingpost.world.level.block.TradingPostBlock")
public abstract class TradingPostBlockMixin {

    @SuppressWarnings({"rawtypes", "unchecked"})
    @WrapOperation(method = "useWithoutItem", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/Level;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"),
            require = 0)
    private List roll_mod$withBlockVillagers(Level level, Class type, AABB box, Predicate allowed, Operation<List> original) {
        return EasyVillagersTradingPost.withBlockVillagers(level, box, allowed, original.call(level, type, box, allowed));
    }
}
