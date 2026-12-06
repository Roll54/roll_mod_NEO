package com.roll_54.roll_mod.compat.tide.mixin;

import com.li64.tide.data.informational.FishingInfoManager;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Tide's fishing-info scan never loads a chunk. Every few ticks {@code FishingInfoManager} reads each block in a
 * 13x7x13 box around every player, looking for placed informational blocks (fish displays and the like). A player
 * standing at the edge of the loaded area (just joined, teleported, flying fast) has part of that box in chunks that
 * are not loaded yet, and {@code getBlockState} then loads them synchronously on the Server thread: 348 ms in one
 * tick on the live server (spark profile 2026-12-04, 14:26), 1.3 s earlier that day.
 *
 * <p>A block in a chunk that is not loaded counts as air: the scan runs again a moment later and finds the block once
 * its chunk has loaded.
 */
@Mixin(value = FishingInfoManager.class, remap = false)
public abstract class FishingInfoScanMixin {

    @WrapOperation(method = "scanForNearbyInformationalBlocks", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/level/ServerLevel;getBlockState(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/state/BlockState;",
            remap = true))
    private static BlockState roll_mod$loadedOnly(ServerLevel level, BlockPos pos, Operation<BlockState> original) {
        if (!level.hasChunk(SectionPos.blockToSectionCoord(pos.getX()), SectionPos.blockToSectionCoord(pos.getZ()))) {
            return Blocks.AIR.defaultBlockState();
        }
        return original.call(level, pos);
    }
}
