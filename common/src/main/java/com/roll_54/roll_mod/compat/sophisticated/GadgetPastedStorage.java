package com.roll_54.roll_mod.compat.sophisticated;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.fml.ModList;
import net.p3pp3rf1y.sophisticatedstorage.block.StorageBlockEntity;

/**
 * Finishes a Sophisticated Storage block that Building Gadgets 2 has just pasted (see
 * {@code GadgetPasteStorageMixin}): the block entity got its contents only after it had loaded empty.
 */
public final class GadgetPastedStorage {

    private GadgetPastedStorage() {}

    public static void finish(Level level, BlockPos pos) {
        // Sophisticated Storage classes are only named past this check.
        if (!ModList.get().isLoaded("sophisticatedstorage")) return;
        Storage.finish(level, pos);
    }

    /** Kept apart so that {@link StorageBlockEntity} is loaded only with Sophisticated Storage present. */
    private static final class Storage {
        static void finish(Level level, BlockPos pos) {
            if (!(level.getBlockEntity(pos) instanceof StorageBlockEntity storage)) return;
            // Cut elsewhere: the controller it was linked to is not next to it any more (cutting already took it off
            // that controller's list). Without a controller position, loading links it to a controller beside it.
            storage.removeControllerPos();
            // Run the load again now that the contents are in: the storage sets itself up from them (upgrades ticking,
            // inventory handlers) and joins a controller next to its new place.
            storage.onLoad();
            // The pasted data must be saved with the chunk and reach the players (contents, wood, tier, upgrades).
            storage.setChanged();
            BlockState state = level.getBlockState(pos);
            level.sendBlockUpdated(pos, state, state, Block.UPDATE_ALL);
        }
    }
}
