package com.roll_54.roll_mod_client.compat.buildinggadgets.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.data.ModelData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Building Gadgets 2's preview (the paste / build ghost) moves a full block's cutout pass to translucent, so glass and
 * leaves look see-through, but it still asks the model for the quads of the new pass. A model that sorts its own quads
 * between the two passes then loses its cutout ones: Sophisticated Storage barrels (and limited barrels) give their whole
 * body only for cutout and just the overlays for translucent, so in the preview they were invisible. For a model that
 * already has a translucent pass of its own, its cutout pass stays cutout (BG2 draws that buffer too, half transparent).
 */
@Pseudo
@Mixin(targets = "com.direwolf20.buildinggadgets2.client.renderer.VBORenderer", remap = false)
public abstract class VboRendererCutoutMixin {

    @WrapOperation(method = "generateRender", require = 0,
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/RenderType;translucent()Lnet/minecraft/client/renderer/RenderType;"))
    private static RenderType roll_mod$keepOwnCutout(Operation<RenderType> original,
                                                     @Local RenderType renderType,
                                                     @Local BakedModel model,
                                                     @Local BlockState state) {
        if (renderType == RenderType.cutout()
                && model.getRenderTypes(state, RandomSource.create(), ModelData.EMPTY).contains(RenderType.translucent())) {
            return renderType;
        }
        return original.call();
    }
}
