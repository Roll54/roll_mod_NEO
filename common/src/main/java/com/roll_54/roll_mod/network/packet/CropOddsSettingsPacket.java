package com.roll_54.roll_mod.network.packet;

import com.roll_54.roll_mod.RollMod;
import com.roll_54.roll_mod.compat.argicraft.CropOddsSettings;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Server → client: the numbers behind the Crop Analyzer's cross-breeding odds ({@link CropOddsSettings}). */
public record CropOddsSettingsPacket(CropOddsSettings settings) implements CustomPacketPayload {

    public static final Type<CropOddsSettingsPacket> TYPE = new Type<>(RollMod.id("crop_odds_settings"));

    public static final StreamCodec<RegistryFriendlyByteBuf, CropOddsSettingsPacket> STREAM_CODEC =
            CropOddsSettings.STREAM_CODEC.map(CropOddsSettingsPacket::new, CropOddsSettingsPacket::settings).cast();

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(CropOddsSettingsPacket payload, IPayloadContext context) {
        context.enqueueWork(() -> CropOddsSettings.setSynced(payload.settings));
    }
}
