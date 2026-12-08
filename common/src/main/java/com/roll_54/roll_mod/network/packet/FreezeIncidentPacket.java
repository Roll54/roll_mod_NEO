package com.roll_54.roll_mod.network.packet;

import com.roll_54.roll_mod.RollMod;
import io.netty.buffer.ByteBuf;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Server → client: one frozen chunk and why it was frozen, which opens the freeze details screen. Sent only by
 * {@code /rollmod admin chunkfreeze info} (op-only, checked on the server); nothing is synced ahead of it.
 *
 * <p>{@code data}: {dim, x, z, reason, since, detail, incident?, guard} — {@code incident} in the shape
 * {@code roll_mod_server}'s {@code FreezeIncident} writes; missing for a freeze saved without one (legacy). Plus
 * {@code guard}: what the tick guards caught since the freeze ({@code TickGuardLog}), newest first.
 */
public record FreezeIncidentPacket(CompoundTag data) implements CustomPacketPayload {

    public static final Type<FreezeIncidentPacket> TYPE = new Type<>(RollMod.id("freeze_incident"));
    public static final StreamCodec<ByteBuf, FreezeIncidentPacket> STREAM_CODEC =
            ByteBufCodecs.COMPOUND_TAG.map(FreezeIncidentPacket::new, FreezeIncidentPacket::data);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(FreezeIncidentPacket payload, IPayloadContext context) {
        context.enqueueWork(() -> com.roll_54.roll_mod.minestar.hub.gui.FreezeIncidentScreen.open(payload.data));
    }
}
