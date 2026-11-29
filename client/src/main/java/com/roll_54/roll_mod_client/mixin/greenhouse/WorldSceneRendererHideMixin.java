package com.roll_54.roll_mod_client.mixin.greenhouse;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import com.roll_54.roll_mod.compat.MBD2.greenhouse.HiddenStructureBlocks;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The preview-scene counterpart of {@link SectionCompilerHideMixin}: LDLib2 scenes (MBD2's multiblock
 * preview in EMI/JEI/TEI) draw their virtual world themselves, so the blocks of a greenhouse formed there
 * with the preview's toggle ({@link HiddenStructureBlocks#isHiddenInScene}) are skipped here.
 */
@Mixin(targets = "com.lowdragmc.lowdraglib2.client.scene.WorldSceneRenderer", remap = false)
public class WorldSceneRendererHideMixin {

    @Shadow
    @Final
    public Level world;

    @Inject(method = "renderSingleBlock", at = @At("HEAD"), cancellable = true)
    private void roll_mod$skipHiddenGreenhouseBlock(CallbackInfo ci, @com.llamalad7.mixinextras.sugar.Local(argsOnly = true) BlockPos pos) {
        if (HiddenStructureBlocks.isHiddenInScene(world, pos)) ci.cancel();
    }

    @WrapOperation(method = "renderTESR", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/blockentity/BlockEntityRenderer;render(Lnet/minecraft/world/level/block/entity/BlockEntity;FLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;II)V",
            remap = true))
    private void roll_mod$skipHiddenGreenhouseBlockEntity(BlockEntityRenderer<BlockEntity> renderer, BlockEntity blockEntity,
                                                          float partialTick, PoseStack poseStack, MultiBufferSource buffers,
                                                          int light, int overlay, Operation<Void> original) {
        if (HiddenStructureBlocks.isHiddenInScene(world, blockEntity.getBlockPos())) return;
        original.call(renderer, blockEntity, partialTick, poseStack, buffers, light, overlay);
    }
}
