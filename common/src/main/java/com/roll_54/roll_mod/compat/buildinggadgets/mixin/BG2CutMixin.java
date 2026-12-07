package com.roll_54.roll_mod.compat.buildinggadgets.mixin;

import com.roll_54.roll_mod.compat.buildinggadgets.BG2PreviewData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Marks the moment BG2 cuts a block ({@code ServerTickHandler.cut}, one block per call), so Sophisticated Storage
 * tanks do not drop themselves as an item while BG2 already keeps their data for the paste — that was a dupe.
 */
@Pseudo
@Mixin(targets = "com.direwolf20.buildinggadgets2.common.events.ServerTickHandler", remap = false)
public abstract class BG2CutMixin {

    @Inject(method = "cut", at = @At("HEAD"), require = 0)
    private static void roll_mod$cutStarts(CallbackInfo ci) {
        BG2PreviewData.CUTTING.set(true);
    }

    @Inject(method = "cut", at = @At("RETURN"), require = 0)
    private static void roll_mod$cutEnds(CallbackInfo ci) {
        BG2PreviewData.CUTTING.set(false);
    }
}
