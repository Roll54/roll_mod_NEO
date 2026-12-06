package com.roll_54.roll_mod.mixin.crops;

import com.agricraft.agricraft.api.codecs.AgriMutation;
import com.mojang.datafixers.util.Pair;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.roll_54.roll_mod.compat.argicraft.MutagenGated;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Adds an optional {@code needs_mutagen} boolean (default {@code false}) to the AgriCraft mutation
 * datapack format, the same way {@code AgriPlantMixin} adds {@code weeds_resistance}: the record's
 * fixed-arity codec is wrapped at the end of the class initializer. The registry is synced to clients
 * with this same codec, so the flag reaches them too.
 */
@Mixin(AgriMutation.class)
public abstract class AgriMutationMixin implements MutagenGated {

    @Shadow
    @Final
    @Mutable
    public static Codec<AgriMutation> CODEC;

    @Unique
    private boolean roll_mod$needsMutagen = false;

    @Override
    public boolean roll_mod$needsMutagen() {
        return this.roll_mod$needsMutagen;
    }

    @Override
    public void roll_mod$setNeedsMutagen(boolean needsMutagen) {
        this.roll_mod$needsMutagen = needsMutagen;
    }

    @Inject(method = "<clinit>", at = @At("TAIL"))
    private static void roll_mod$wrapCodecWithNeedsMutagen(CallbackInfo ci) {
        MapCodec<AgriMutation> base = MapCodec.assumeMapUnsafe(CODEC);
        MapCodec<Boolean> flag = Codec.BOOL.optionalFieldOf("needs_mutagen", false);
        CODEC = Codec.mapPair(base, flag).codec().xmap(
                pair -> {
                    AgriMutation mutation = pair.getFirst();
                    ((MutagenGated) (Object) mutation).roll_mod$setNeedsMutagen(pair.getSecond());
                    return mutation;
                },
                mutation -> Pair.of(mutation, MutagenGated.needsMutagen(mutation))
        );
    }
}
