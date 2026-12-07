package com.roll_54.roll_mod.compat.buildinggadgets.mixin;

import com.roll_54.roll_mod.compat.buildinggadgets.BG2PreviewData;
import net.minecraft.nbt.CompoundTag;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;
import java.util.UUID;

/** The copy data BG2 hands out carries the slim block entities of a cut for the client's preview; see BG2PreviewData. */
@Pseudo
@Mixin(targets = "com.direwolf20.buildinggadgets2.common.worlddata.BG2Data", remap = false)
public abstract class BG2DataPreviewMixin {

    @Inject(method = "getCopyPasteListAsNBTMap", at = @At("RETURN"), require = 0)
    private void roll_mod$attachPreviewData(UUID gadget, boolean remove, CallbackInfoReturnable<CompoundTag> cir) {
        if (remove) return; // a paste consuming the list: nothing is shown any more
        try {
            Object list = getClass().getMethod("peekTEMap", UUID.class).invoke(this, gadget);
            if (list instanceof List<?> tags) BG2PreviewData.attach(cir.getReturnValue(), tags);
        } catch (ReflectiveOperationException ignored) {
            // A BG2 without it: the preview stays as BG2 draws it.
        }
    }
}
