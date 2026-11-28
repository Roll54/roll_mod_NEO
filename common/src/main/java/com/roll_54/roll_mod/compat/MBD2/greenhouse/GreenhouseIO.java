package com.roll_54.roll_mod.compat.MBD2.greenhouse;

import com.lowdragmc.mbd2.api.capability.recipe.IO;
import com.lowdragmc.mbd2.api.machine.IMachine;
import com.lowdragmc.mbd2.common.machine.MBDMultiblockMachine;
import com.lowdragmc.mbd2.common.trait.fluid.FluidTankCapabilityTrait;
import com.lowdragmc.mbd2.common.trait.item.ItemSlotCapabilityTrait;
import com.roll_54.roll_mod.data.datamap.FertilizerValue;
import com.roll_54.roll_mod.data.datamap.ModDataMaps;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

import java.util.EnumMap;
import java.util.Map;

/**
 * The EV Greenhouse's I/O: fixed blocks of the structure instead of hatches. Each of the 4 bottom
 * corners (highly advanced machine hulls) exposes one capability, routed to the controller's own
 * traits; every other block of the structure, and the controller itself, exposes none.
 */
public final class GreenhouseIO {

    public enum Role { SEED, SOIL, OUTPUT, NPK }

    /**
     * A bottom corner, relative to the controller. {@code side} +1 is the player's left when facing
     * the controller's front ({@code front.getClockWise()}), -1 their right; {@code depth} 0 is the
     * front row (beside the controller), 2 the back row.
     */
    public record Corner(int side, int depth) {}

    /** Which corner does what. The one place to change the mapping. */
    public static final Map<Role, Corner> CORNER_ROLES = new EnumMap<>(Map.of(
            Role.SEED, new Corner(1, 0),     // front-left
            Role.SOIL, new Corner(-1, 0),    // front-right
            Role.OUTPUT, new Corner(1, 2),   // back-left
            Role.NPK, new Corner(-1, 2)));   // back-right

    private GreenhouseIO() {}

    public static BlockPos cornerPos(BlockPos controller, Direction front, Corner corner) {
        return controller.relative(front.getOpposite(), corner.depth()).relative(front.getClockWise(), corner.side());
    }

    /** Drops cached capabilities on the corners, after the structure forms or breaks. */
    static void invalidate(Level level, BlockPos controller, Direction front) {
        for (Corner corner : CORNER_ROLES.values()) {
            level.invalidateCapabilities(cornerPos(controller, front, corner));
        }
    }

    /** Registers the corner capabilities on the hull block, the only block the corners may be. */
    public static void register(RegisterCapabilitiesEvent event) {
        Block hull = BuiltInRegistries.BLOCK.get(GreenhouseMachines.HULL);
        event.registerBlock(Capabilities.ItemHandler.BLOCK, (level, pos, state, be, side) -> itemHandler(level, pos), hull);
        event.registerBlock(Capabilities.FluidHandler.BLOCK, (level, pos, state, be, side) -> fluidHandler(level, pos), hull);
    }

    private record Found(MBDMultiblockMachine machine, Role role) {}

    /** The formed greenhouse that {@code pos} is a corner of, and which corner, or null. */
    @Nullable
    private static Found find(Level level, BlockPos pos) {
        for (Direction front : Direction.Plane.HORIZONTAL) {
            for (Map.Entry<Role, Corner> entry : CORNER_ROLES.entrySet()) {
                Corner corner = entry.getValue();
                BlockPos controller = pos.relative(front, corner.depth()).relative(front.getCounterClockWise(), corner.side());
                if (!level.isLoaded(controller)) continue;
                MBDMultiblockMachine machine = IMachine.ofMachine(level, controller)
                        .filter(MBDMultiblockMachine.class::isInstance).map(MBDMultiblockMachine.class::cast).orElse(null);
                if (machine == null || !GreenhouseMachines.CONTROLLER_ID.equals(machine.getDefinition().id())) continue;
                if (!machine.isFormed() || machine.getFrontFacing().orElse(null) != front) continue;
                return new Found(machine, entry.getKey());
            }
        }
        return null;
    }

    @Nullable
    private static IItemHandler itemHandler(Level level, BlockPos pos) {
        Found found = find(level, pos);
        if (found == null) return null;
        return switch (found.role()) {
            case SEED -> items(found.machine(), GreenhouseMachines.SEED_TRAIT, IO.IN);
            case SOIL -> items(found.machine(), GreenhouseMachines.SOIL_TRAIT, IO.IN);
            case OUTPUT -> items(found.machine(), GreenhouseMachines.OUTPUT_TRAIT, IO.OUT);
            case NPK -> null;
        };
    }

    @Nullable
    private static IFluidHandler fluidHandler(Level level, BlockPos pos) {
        Found found = find(level, pos);
        if (found == null || found.role() != Role.NPK) return null;
        FluidTankCapabilityTrait tank = found.machine().getTraitByName(FluidTankCapabilityTrait.class, GreenhouseMachines.NPK_TRAIT);
        return tank == null ? null : new NpkOnly(tank.getCapContent(IO.IN));
    }

    @Nullable
    private static IItemHandler items(MBDMultiblockMachine machine, String trait, IO io) {
        ItemSlotCapabilityTrait slots = machine.getTraitByName(ItemSlotCapabilityTrait.class, trait);
        return slots == null ? null : slots.getCapContent(io);
    }

    /** Fertilizer per bucket of {@code fluid} ({@code roll_mod:fertilizer} data map), 0 if it is not one. */
    static int fertilizerValue(FluidStack fluid) {
        if (fluid.isEmpty()) return 0;
        FertilizerValue value = ModDataMaps.fertilizer(fluid.getFluid());
        return value == null ? 0 : value.amount();
    }

    /** The NPK corner takes only fertilizer fluids: MBD2's tank filter knows tags, not data maps. */
    private record NpkOnly(IFluidHandler inner) implements IFluidHandler {
        @Override public int getTanks() { return inner.getTanks(); }
        @Override public FluidStack getFluidInTank(int tank) { return inner.getFluidInTank(tank); }
        @Override public int getTankCapacity(int tank) { return inner.getTankCapacity(tank); }
        @Override public boolean isFluidValid(int tank, FluidStack stack) { return fertilizerValue(stack) > 0 && inner.isFluidValid(tank, stack); }
        @Override public int fill(FluidStack resource, FluidAction action) { return fertilizerValue(resource) > 0 ? inner.fill(resource, action) : 0; }
        @Override public FluidStack drain(FluidStack resource, FluidAction action) { return FluidStack.EMPTY; }
        @Override public FluidStack drain(int maxDrain, FluidAction action) { return FluidStack.EMPTY; }
    }
}
