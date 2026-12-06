package com.roll_54.roll_mod.compat.opac;

import net.minecraft.server.level.ServerLevel;
import net.neoforged.fml.ModList;
import xaero.pac.common.server.api.OpenPACServerAPI;
import xaero.pac.common.server.claims.api.IServerClaimsManagerAPI;

/**
 * Open Parties and Claims' claimed chunks, for whatever must keep out of them ({@code /rtp}). Safe without OPAC: the
 * OPAC classes are only touched past the {@code ModList} check, from the nested holder.
 */
public final class OpacClaims {

    private OpacClaims() {}

    /** Whether any chunk within {@code margin} chunks of {@code chunkX, chunkZ} is claimed, by anyone. */
    public static boolean claimedNear(ServerLevel level, int chunkX, int chunkZ, int margin) {
        if (!ModList.get().isLoaded("openpartiesandclaims")) return false;
        try {
            return Api.claimedNear(level, chunkX, chunkZ, margin);
        } catch (Throwable t) {
            // A changed OPAC API must never break the search: claims then simply are not avoided.
            return false;
        }
    }

    /**
     * Whether {@code player} may touch what stands at {@code pos}: the chunk is nobody's claim, or OPAC gives them
     * access there (their own, their party's, an ally's). True without OPAC.
     */
    public static boolean mayAccess(net.minecraft.server.level.ServerPlayer player, ServerLevel level,
                                    net.minecraft.core.BlockPos pos) {
        if (!ModList.get().isLoaded("openpartiesandclaims")) return true;
        try {
            return Api.mayAccess(player, level, pos);
        } catch (Throwable t) {
            return true;
        }
    }

    private static final class Api {
        static boolean mayAccess(net.minecraft.server.level.ServerPlayer player, ServerLevel level,
                                 net.minecraft.core.BlockPos pos) {
            var api = OpenPACServerAPI.get(level.getServer());
            var dimension = level.dimension().location();
            int cx = pos.getX() >> 4, cz = pos.getZ() >> 4;
            if (api.getServerClaimsManager().get(dimension, cx, cz) == null) return true;
            return api.getChunkProtection().hasChunkAccess(player, dimension, cx, cz);
        }

        static boolean claimedNear(ServerLevel level, int chunkX, int chunkZ, int margin) {
            IServerClaimsManagerAPI claims = OpenPACServerAPI.get(level.getServer()).getServerClaimsManager();
            var dimension = level.dimension().location();
            for (int dx = -margin; dx <= margin; dx++) {
                for (int dz = -margin; dz <= margin; dz++) {
                    if (claims.get(dimension, chunkX + dx, chunkZ + dz) != null) return true;
                }
            }
            return false;
        }
    }
}
