package com.roll_54.roll_mod_client.compat.buildinggadgets.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.roll_54.roll_mod_client.compat.buildinggadgets.BG2PreviewTags;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.common.world.AuxiliaryLightManager;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/**
 * BG2's preview world ({@code FakeRenderingWorld}):
 * <ul>
 *   <li>its block entities get the cut's data (BG2PreviewTags), so Sophisticated Storage storages show their own wood
 *   and colours instead of acacia;</li>
 *   <li>it has no chunks, so NeoForge's default {@code getAuxLightManager} threw on it — Sophisticated Storage tanks
 *   ask it for their light, and failed to draw at all. It answers "no auxiliary light" instead.</li>
 * </ul>
 */
@Pseudo
@Mixin(targets = "com.direwolf20.buildinggadgets2.util.FakeRenderingWorld", remap = false)
public abstract class FakeRenderingWorldMixin {

    @ModifyReturnValue(method = "getBlockEntity", at = @At("RETURN"), require = 0)
    private BlockEntity roll_mod$withCutData(BlockEntity blockEntity, BlockPos pos) {
        if (blockEntity != null) BG2PreviewTags.fill(blockEntity, pos);
        return blockEntity;
    }

    @Nullable
    public AuxiliaryLightManager getAuxLightManager(BlockPos pos) {
        return null;
    }
}
