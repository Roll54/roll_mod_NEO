package com.roll_54.roll_mod.compat.sophisticated.mixin;

import com.roll_54.roll_mod.compat.sophisticated.GadgetPastedStorage;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Building Gadgets 2's paste ends in {@code RenderBlockBE.setRealBlock}: it places the block (whose block entity loads
 * empty) and then pours the cut block entity's data into it. A Sophisticated Storage chest, barrel or shulker box was
 * left half set up by that: its storage initialised while still empty, the data never marked to be saved or sent to
 * players, and its link to a controller still pointing at the controller of the place it was cut from.
 * {@link GadgetPastedStorage} finishes the job. Not applied without Building Gadgets 2 (a pseudo target, optional config).
 */
@Pseudo
@Mixin(targets = "com.direwolf20.buildinggadgets2.common.blockentities.RenderBlockBE")
public abstract class GadgetPasteStorageMixin {

    @Inject(method = "setRealBlock", at = @At("TAIL"), require = 0)
    private void roll_mod$finishPastedStorage(BlockState realBlock, CallbackInfo ci) {
        BlockEntity self = (BlockEntity) (Object) this;
        if (self.getLevel() == null || self.getLevel().isClientSide) return;
        GadgetPastedStorage.finish(self.getLevel(), self.getBlockPos());
    }
}
