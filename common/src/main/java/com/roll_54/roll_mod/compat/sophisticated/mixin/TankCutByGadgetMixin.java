package com.roll_54.roll_mod.compat.sophisticated.mixin;

import com.roll_54.roll_mod.compat.buildinggadgets.BG2PreviewData;
import net.p3pp3rf1y.sophisticatedstorage.block.TankBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A tank segment removed while Building Gadgets 2 cuts it does not run its "broken" handling, which drops the tank as
 * an item: BG2 has saved its data and pastes it back, so that item was a duplicate (see BG2CutMixin).
 */
@Mixin(value = TankBlockEntity.class, remap = false)
public abstract class TankCutByGadgetMixin {

    @Inject(method = "onSegmentRemoved", at = @At("HEAD"), cancellable = true, require = 0)
    private void roll_mod$noDropWhenCut(CallbackInfo ci) {
        if (BG2PreviewData.CUTTING.get()) ci.cancel();
    }
}
