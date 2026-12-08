package com.roll_54.roll_mod.compat.sophisticated.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.roll_54.roll_mod.RollMod;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import java.util.function.BiPredicate;

/**
 * Sophisticated Core asks every protection mod "may this player act here?" (WorldHelper.playerMayInteract), Open
 * Parties and Claims among them. A tank's ticking upgrades ask it too, and OPAC threw from inside that check — the
 * exception took the whole block entity tick down, so roll_mod's crash guard froze the tank's chunk again and again.
 * A check that throws now answers "no": the action is refused, as protection would, and the tank keeps ticking.
 */
@Pseudo
@Mixin(targets = "net.p3pp3rf1y.sophisticatedcore.util.WorldHelper", remap = false)
public abstract class InteractionCheckGuardMixin {

    @Unique
    private static volatile boolean roll_mod$logged;

    @WrapOperation(method = {"lambda$playerMayInteract$1", "lambda$playerMayInteract$2"}, require = 0,
            at = @At(value = "INVOKE", target = "Ljava/util/function/BiPredicate;test(Ljava/lang/Object;Ljava/lang/Object;)Z"))
    private static boolean roll_mod$refuseOnError(BiPredicate<Object, Object> check, Object player, Object target,
                                                  Operation<Boolean> original) {
        try {
            return original.call(check, player, target);
        } catch (RuntimeException e) {
            if (!roll_mod$logged) {
                roll_mod$logged = true;
                RollMod.LOGGER.warn("[Sophisticated] an interaction check threw for {} at {}; refused (logged once)",
                        player, target, e);
            }
            return false;
        }
    }
}
