package com.roll_54.roll_mod_client.compat.fusion;

import aztech.modern_industrialization.client.machines.models.MachineBakedModel;
import aztech.modern_industrialization.machines.MachineBlockEntity;
import aztech.modern_industrialization.machines.models.MachineCasing;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.supermartijn642.fusion.api.texture.types.connecting.predicates.ConnectionDirection;
import com.supermartijn642.fusion.api.texture.types.connecting.predicates.ConnectionPredicate;
import com.supermartijn642.fusion.api.texture.types.connecting.predicates.SensitiveConnectionPredicate;
import com.supermartijn642.fusion.api.util.Serializer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * Fusion connection predicate for a placed casing block: connects to a Modern Industrialization machine (controller,
 * hatch) only while that machine shows a casing imitating this very block. A heatproof casing so stays apart from a
 * bronze hatch next to it, and a bronze casing from a heatproof one — before, a casing joined any machine at all.
 * <p>
 * Usage: {@code { "type": "mi_ct:machine_of_casing_block", "block": "modern_industrialization:bronze_machine_casing" }}
 */
public class MachineOfCasingBlockConnectionPredicate implements SensitiveConnectionPredicate {

    public static final Serializer<MachineOfCasingBlockConnectionPredicate> SERIALIZER = new Serializer<>() {
        @Override
        public MachineOfCasingBlockConnectionPredicate deserialize(JsonObject json) throws JsonParseException {
            if (!json.has("block") || !json.get("block").isJsonPrimitive())
                throw new JsonParseException("Property 'block' must be a block id!");
            return new MachineOfCasingBlockConnectionPredicate(ResourceLocation.parse(json.get("block").getAsString()));
        }

        @Override
        public JsonObject serialize(MachineOfCasingBlockConnectionPredicate value) {
            JsonObject json = new JsonObject();
            json.addProperty("block", value.block.toString());
            return json;
        }
    };

    private final ResourceLocation block;

    public MachineOfCasingBlockConnectionPredicate(ResourceLocation block) {
        this.block = block;
    }

    @Override
    public boolean shouldConnect(BlockGetter level, BlockPos pos, Direction side, @Nullable BlockState ownState,
                                 BlockState otherState, BlockState blockInFront, ConnectionDirection direction) {
        BlockPos neighbor = ConnectionContext.neighbor();
        if (neighbor == null) return false;
        BlockEntity blockEntity = level.getBlockEntity(neighbor);
        if (!(blockEntity instanceof MachineBlockEntity machine)) return false;
        MachineCasing casing = machine.getMachineModelData().casing;
        if (casing == null) {
            // Not overridden (a hatch outside a multiblock): the machine shows its model's base casing.
            BakedModel model = Minecraft.getInstance().getBlockRenderer().getBlockModel(otherState);
            if (model instanceof MachineBakedModel machineModel) casing = machineModel.getBaseCasing();
        }
        if (casing == null || casing.imitatedBlock == null) return false;
        Block imitated;
        try {
            imitated = casing.imitatedBlock.get();
        } catch (RuntimeException e) {
            return false;
        }
        return imitated != null && block.equals(BuiltInRegistries.BLOCK.getKey(imitated));
    }

    @Override
    public Serializer<? extends ConnectionPredicate> getSerializer() {
        return SERIALIZER;
    }
}
