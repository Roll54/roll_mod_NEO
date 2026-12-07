package com.roll_54.roll_mod_client.compat.buildinggadgets.mixin;

import com.roll_54.roll_mod_client.compat.buildinggadgets.BG2PreviewTags;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.UUID;

/** Keeps the slim block entities the server added to BG2's copy data (see BG2PreviewTags). */
@Pseudo
@Mixin(targets = "com.direwolf20.buildinggadgets2.common.network.handler.PacketSendCopyData", remap = false)
public abstract class PacketSendCopyDataMixin {

    @Inject(method = "handle", at = @At("HEAD"), require = 0)
    private void roll_mod$keepPreviewData(@Coerce CustomPacketPayload payload, IPayloadContext context,
                                          CallbackInfo ci) {
        try {
            UUID gadget = (UUID) payload.getClass().getMethod("gadgetUUID").invoke(payload);
            CompoundTag tag = (CompoundTag) payload.getClass().getMethod("tag").invoke(payload);
            context.enqueueWork(() -> BG2PreviewTags.accept(gadget, tag));
        } catch (ReflectiveOperationException | ClassCastException ignored) {
            // Another BG2 payload shape: the preview stays as BG2 draws it.
        }
    }
}
