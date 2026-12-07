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
 * A model that throws in the fake preview world falls back to empty model data instead of vanishing silently.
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

    /** The gadget whose preview is built, so the fake world's block entities get that cut's data (BG2PreviewTags). */
    @org.spongepowered.asm.mixin.injection.Inject(method = "generateRender", at = @At("HEAD"), require = 0)
    private static void roll_mod$previewOf(net.minecraft.world.level.Level level, net.minecraft.core.BlockPos renderPos,
                                           net.minecraft.world.item.ItemStack gadget, float transparency,
                                           java.util.ArrayList<?> statePosCache, java.util.Map<?, ?> vertexBuffers,
                                           org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
        com.roll_54.roll_mod_client.compat.buildinggadgets.BG2PreviewTags.current =
                com.roll_54.roll_mod_client.compat.buildinggadgets.BG2PreviewTags.gadgetId(gadget);
    }

    /** Blocks whose model already failed once in the preview; logged the first time only. */
    @org.spongepowered.asm.mixin.Unique
    private static final java.util.Set<net.minecraft.world.level.block.Block> roll_mod$failed =
            java.util.concurrent.ConcurrentHashMap.newKeySet();

    /**
     * BG2 asks the model for its model data from the preview's fake world, inside a try that swallows any exception
     * and skips the block. Sophisticated Storage builds a block entity there to read it, so a failure meant an
     * invisible block with nothing in the log: here it falls back to empty model data (the default look) and the
     * first failure per block is logged.
     */
    @WrapOperation(method = "generateRender", require = 0,
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/resources/model/BakedModel;getModelData(Lnet/minecraft/world/level/BlockAndTintGetter;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Lnet/neoforged/neoforge/client/model/data/ModelData;)Lnet/neoforged/neoforge/client/model/data/ModelData;"))
    private static ModelData roll_mod$safeModelData(BakedModel model, net.minecraft.world.level.BlockAndTintGetter level,
                                                    net.minecraft.core.BlockPos pos, BlockState state, ModelData data,
                                                    Operation<ModelData> original) {
        try {
            return original.call(model, level, pos, state, data);
        } catch (RuntimeException | LinkageError e) {
            roll_mod$logOnce(state, "model data", e);
            return ModelData.EMPTY;
        }
    }

    /** The block itself: on a failure it is drawn once more with empty model data, and the failure logged once. */
    @WrapOperation(method = "generateRender", require = 0,
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/block/ModelBlockRenderer;tesselateBlock(Lnet/minecraft/world/level/BlockAndTintGetter;Lnet/minecraft/client/resources/model/BakedModel;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/core/BlockPos;Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;ZLnet/minecraft/util/RandomSource;JILnet/neoforged/neoforge/client/model/data/ModelData;Lnet/minecraft/client/renderer/RenderType;)V"))
    private static void roll_mod$safeTesselate(net.minecraft.client.renderer.block.ModelBlockRenderer renderer,
                                               net.minecraft.world.level.BlockAndTintGetter level, BakedModel model,
                                               BlockState state, net.minecraft.core.BlockPos pos,
                                               com.mojang.blaze3d.vertex.PoseStack pose,
                                               com.mojang.blaze3d.vertex.VertexConsumer consumer, boolean checkSides,
                                               RandomSource random, long seed, int overlay, ModelData data,
                                               RenderType renderType, Operation<Void> original) {
        try {
            original.call(renderer, level, model, state, pos, pose, consumer, checkSides, random, seed, overlay, data,
                    renderType);
        } catch (RuntimeException | LinkageError e) {
            roll_mod$logOnce(state, "block model", e);
            if (data != ModelData.EMPTY) {
                try {
                    original.call(renderer, level, model, state, pos, pose, consumer, checkSides, random, seed, overlay,
                            ModelData.EMPTY, renderType);
                } catch (RuntimeException | LinkageError ignored) {
                    // Nothing more to try: BG2 skips the block, as before.
                }
            }
        }
    }

    @org.spongepowered.asm.mixin.Unique
    private static void roll_mod$logOnce(BlockState state, String what, Throwable e) {
        if (roll_mod$failed.add(state.getBlock())) {
            com.roll_54.roll_mod.RollMod.LOGGER.warn("[BG2 preview] {} of {} failed; drawn with default model data",
                    what, state, e);
        }
    }
}
