package com.roll_54.roll_mod.compat.argicraft;

import com.agricraft.agricraft.api.codecs.AgriMutation;

/**
 * The optional {@code needs_mutagen} flag of a mutation JSON, mixed into {@link AgriMutation} by
 * {@code AgriMutationMixin}. A flagged mutation only rolls when both parents have
 * {@link CropBreedingSettings#MUTAGEN_GATE} mutagen; any other mutation rolls freely.
 */
public interface MutagenGated {

    boolean roll_mod$needsMutagen();

    void roll_mod$setNeedsMutagen(boolean needsMutagen);

    static boolean needsMutagen(AgriMutation mutation) {
        return ((MutagenGated) (Object) mutation).roll_mod$needsMutagen();
    }
}
