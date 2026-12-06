package com.roll_54.roll_mod_server.mixin.perf;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.roll_54.roll_mod_server.perf.AutosaveSpreader;
import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Marks the periodic autosave in {@code tickServer} so {@link AutosaveSpreader} can tell it apart from
 * {@code /save-all} and shutdown, which call the same {@code saveEverything}.
 */
@Mixin(MinecraftServer.class)
public abstract class MinecraftServerAutosaveMixin {

    @WrapOperation(method = "tickServer", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/MinecraftServer;saveEverything(ZZZ)Z"))
    private boolean rollmodserver$markAutosave(MinecraftServer server, boolean suppressLog, boolean flush, boolean forced,
                                               Operation<Boolean> original) {
        boolean[] result = new boolean[1];
        AutosaveSpreader.runAutosave(() -> result[0] = original.call(server, suppressLog, flush, forced));
        return result[0];
    }
}
