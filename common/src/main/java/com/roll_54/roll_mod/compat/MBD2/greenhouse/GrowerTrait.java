package com.roll_54.roll_mod.compat.MBD2.greenhouse;

import aztech.modern_industrialization.machines.components.EnergyComponent;
import aztech.modern_industrialization.machines.components.UpgradeComponent;
import aztech.modern_industrialization.machines.multiblocks.HatchBlockEntity;
import aztech.modern_industrialization.util.Simulation;
import com.agricraft.agricraft.api.crop.AgriGrowthStage;
import com.agricraft.agricraft.api.genetic.AgriGenome;
import com.agricraft.agricraft.api.plant.AgriPlant;
import com.lowdragmc.lowdraglib2.syncdata.annotation.DescSynced;
import com.lowdragmc.lowdraglib2.syncdata.annotation.Persisted;
import com.lowdragmc.lowdraglib2.syncdata.field.ManagedFieldHolder;
import com.lowdragmc.mbd2.common.machine.MBDMachine;
import com.lowdragmc.mbd2.common.machine.MBDMultiblockMachine;
import com.lowdragmc.mbd2.common.trait.Trait;
import com.lowdragmc.mbd2.common.trait.fluid.FluidTankCapabilityTrait;
import com.lowdragmc.mbd2.common.trait.item.ItemSlotCapabilityTrait;
import com.roll_54.roll_mod.registry.BlockRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The EV Greenhouse's work: grows the seed in its seed slot through AgriCraft's stages with no crop
 * in the world (timing in {@link GreenhouseGrowth}), paying NPK from the controller's tank when each
 * stage starts (twice as much with a Hydroponic Garden Bed in the soil slot) and EU from the structure's
 * MI energy input hatches while it grows, and puts the harvest in the controller's output slots. Items
 * and NPK reach those traits through the bottom corners ({@link GreenhouseIO}). The seed is never used up.
 *
 * <p>EU is spent the way an MI machine spends it on a recipe: a stage costs
 * {@link GreenhouseSettings#RECIPE_EU} × its expected ticks, and the machine may draw more per tick
 * than that, up to {@link GreenhouseSettings#BASE_MAX_EU} plus its MI upgrades, finishing sooner.
 * Like MI's {@code CrafterComponent}, it only gets there gradually: each harvest adds an efficiency
 * tick, each tick it is starved or idle takes one away, and the per-tick cap is
 * {@code RECIPE_EU + efficiency × cycleEu / 600}, never more than the max nor a whole cycle in one tick.
 */
public class GrowerTrait extends Trait {

    public static final ManagedFieldHolder MANAGED_FIELD_HOLDER = new ManagedFieldHolder(GrowerTrait.class);

    /** What the machine is doing, for the GUI. Lang key {@code gui.roll_mod.ev_greenhouse.status.<name>}. */
    public enum Status {
        NOT_FORMED, NO_SEED, NOT_A_SEED, CANNOT_GROW,
        /** @deprecated water is no longer used; kept so saved statuses still resolve. */
        @Deprecated NO_WATER,
        NO_FERTILIZER, NO_ENERGY,
        /** @deprecated the output slots always exist; was "no item output hatch". */
        @Deprecated NO_OUTPUT,
        OUTPUT_FULL, GROWING, NO_SOIL;

        public Component text() {
            return Component.translatable("gui.roll_mod.ev_greenhouse.status." + name().toLowerCase(Locale.ROOT));
        }
    }

    /** Plant id of what is growing; empty when nothing is. Read by the crop renderer. */
    @Persisted
    @DescSynced
    private String plantId = "";
    @Persisted
    @DescSynced
    private int stage;
    @Persisted
    @DescSynced
    private int stageTotal;
    /** EU spent on the current stage, and what it costs in all; 0 cost means its water and fertilizer are not paid yet. */
    @Persisted
    @DescSynced
    private long stageEuUsed;
    @Persisted
    @DescSynced
    private long stageEuCost;
    @Persisted
    private int efficiencyTicks;
    /** MI upgrade items, inserted by right-click (see {@code GreenhouseMachines#onUseItem}). */
    @Persisted
    @DescSynced
    private ItemStack upgrades = ItemStack.EMPTY;

    @DescSynced
    private Status status = Status.NOT_FORMED;
    @DescSynced
    private long euPerTick;
    /** Whether the corners last had capabilities; a change drops their cached handlers. */
    private boolean cornersOpen;

    public GrowerTrait(MBDMachine machine, GrowerTraitDefinition definition) {
        super(machine, definition);
    }

    @Override
    public ManagedFieldHolder getFieldHolder() {
        return MANAGED_FIELD_HOLDER;
    }

    @Override
    public GrowerTraitDefinition getDefinition() {
        return (GrowerTraitDefinition) super.getDefinition();
    }

    @Override
    public void serverTick() {
        MBDMachine machine = getMachine();
        if (!(machine.getLevel() instanceof ServerLevel level)) return;
        Direction front = machine.getFrontFacing().orElse(Direction.NORTH);
        boolean formed = machine instanceof MBDMultiblockMachine multiblock && multiblock.isFormed();
        if (formed != cornersOpen) {
            cornersOpen = formed;
            GreenhouseIO.invalidate(level, machine.getPos(), front);
        }
        if (!formed || !((MBDMultiblockMachine) machine).isFormedValid()) {
            stop(Status.NOT_FORMED);
            return;
        }

        List<EnergyComponent> energy = energyInputs(level, GreenhouseStructure.blocks(machine.getPos(), front));

        ItemStack seed = seedStack();
        AgriGenome genome = GreenhouseGrowth.genome(seed);
        AgriPlant plant = genome == null ? null : GreenhouseGrowth.plant(genome);
        if (plant == null) {
            plantId = "";
            stop(seed.isEmpty() ? Status.NO_SEED : Status.NOT_A_SEED);
            return;
        }

        // A different seed starts over from its first stage.
        String id = genome.getSpeciesGene().getTrait();
        int total = plant.getInitialGrowthStage().total();
        if (!id.equals(plantId) || total != stageTotal) {
            plantId = id;
            stageTotal = total;
            restartStage(plant.getInitialGrowthStage().index());
        }

        AgriGrowthStage current = new AgriGrowthStage(stage, stageTotal);
        if (current.isMature()) {
            if (harvest(level, plant, genome, current)) {
                restartStage(plant.getGrowthStageAfterHarvest().index());
                efficiencyTicks = Math.min(efficiencyTicks + 1, maxEfficiencyTicks(plant, genome));
            }
            return;
        }

        long ticks = GreenhouseGrowth.stageTicks(plant, current, genome.getGrowth());
        if (ticks < 0) {
            stop(Status.CANNOT_GROW);
            return;
        }
        if (stageEuCost == 0) {
            Status missing = payNpk();
            if (missing != null) {
                stop(missing);
                return;
            }
            stageEuCost = GreenhouseSettings.RECIPE_EU * ticks;
        }

        long wanted = Math.min(euCap(plant, genome), stageEuCost - stageEuUsed);
        long spent = consumeEu(energy, wanted);
        euPerTick = spent;
        if (spent < wanted) {
            efficiencyTicks = Math.max(0, efficiencyTicks - 1);
        }
        if (spent == 0) {
            status = Status.NO_ENERGY;
            machine.setMachineState("formed");
            return;
        }
        status = Status.GROWING;
        machine.setMachineState("working");
        stageEuUsed += spent;
        if (stageEuUsed >= stageEuCost) {
            restartStage(stage + 1);
        }
    }

    private void restartStage(int index) {
        stage = index;
        stageEuUsed = 0;
        stageEuCost = 0;
    }

    /** Idle with a reason; idling loses efficiency, as an MI machine between recipes does. */
    private void stop(Status reason) {
        status = reason;
        euPerTick = 0;
        efficiencyTicks = Math.max(0, efficiencyTicks - 1);
        if (getMachine() instanceof MBDMultiblockMachine multiblock && multiblock.isFormed()) {
            getMachine().setMachineState("formed");
        }
    }

    // ── EU and overclocking (MI's CrafterComponent curve) ──────────────────

    /** The most EU/t allowed: the EV base plus whatever the upgrades add. */
    public long maxEuPerTick() {
        long extra = upgrades.isEmpty() ? 0 : upgrades.getCount() * UpgradeComponent.getExtraEu(upgrades.getItem());
        return GreenhouseSettings.BASE_MAX_EU + extra;
    }

    /** One whole regrowth's EU, the "recipe" the overclock ramps against. */
    private static long cycleEu(AgriPlant plant, AgriGenome genome) {
        long ticks = GreenhouseGrowth.cycleTicks(plant, genome.getGrowth());
        return GreenhouseSettings.RECIPE_EU * Math.max(1, ticks);
    }

    private long euCap(AgriPlant plant, AgriGenome genome) {
        long cycleEu = cycleEu(plant, genome);
        long overclocked = GreenhouseSettings.RECIPE_EU + efficiencyTicks * cycleEu / (20 * 30);
        return Math.min(cycleEu, Math.min(overclocked, maxEuPerTick()));
    }

    /** The efficiency at which {@link #euCap} stops growing, as MI's {@code getRecipeMaxEfficiencyTicks}. */
    private int maxEfficiencyTicks(AgriPlant plant, AgriGenome genome) {
        long cycleEu = cycleEu(plant, genome);
        long target = Math.min(maxEuPerTick(), cycleEu) - GreenhouseSettings.RECIPE_EU;
        if (target <= 0) return 0;
        return (int) Math.min(Integer.MAX_VALUE, (target * (20 * 30) + cycleEu - 1) / cycleEu);
    }


    // ── Energy ──────────────────────────────────────────────────────────────

    /** The MI energy input hatches built into the structure. */
    private static List<EnergyComponent> energyInputs(ServerLevel level, Iterable<BlockPos> positions) {
        List<EnergyComponent> energy = new ArrayList<>();
        for (BlockPos pos : positions) {
            if (level.getBlockEntity(pos) instanceof HatchBlockEntity hatch) hatch.appendEnergyInputs(energy);
        }
        return energy;
    }

    /** Takes up to {@code max} EU from the energy hatches; returns what it got. */
    private static long consumeEu(List<EnergyComponent> energy, long max) {
        long left = max;
        for (EnergyComponent component : energy) {
            if (left <= 0) break;
            left -= component.consumeEu(left, Simulation.ACT);
        }
        return max - left;
    }

    // ── Soil and NPK ────────────────────────────────────────────────────────

    /** Whether the soil slot holds a Hydroponic Garden Bed, which doubles the NPK a stage takes. */
    public boolean isHydroponic() {
        ItemStack soil = slot(GreenhouseMachines.SOIL_TRAIT);
        return !soil.isEmpty() && soil.is(BlockRegistry.HYDROPONIC_GARDEN_BED.get().asItem());
    }

    /** Fertilizer units one stage costs: the base, doubled on hydroponics. */
    public long npkPerStage() {
        return GreenhouseSettings.FERTILIZER_PER_STAGE * (isHydroponic() ? GreenhouseSettings.HYDROPONIC_NPK_MULTIPLIER : 1L);
    }

    /** Pays the current stage's NPK from the tank, all or nothing. Returns what is missing, or null. */
    @Nullable
    private Status payNpk() {
        if (slot(GreenhouseMachines.SOIL_TRAIT).isEmpty()) return Status.NO_SOIL;
        FluidTankCapabilityTrait tank = getMachine().getTraitByName(FluidTankCapabilityTrait.class, GreenhouseMachines.NPK_TRAIT);
        if (tank == null || tank.storages.length == 0) return Status.NO_FERTILIZER;
        FluidStack fluid = tank.storages[0].getFluid();
        int perBucket = GreenhouseIO.fertilizerValue(fluid);
        if (perBucket <= 0) return Status.NO_FERTILIZER;
        // Rounded up, so a stage is never paid with less than it costs.
        long needed = (npkPerStage() * 1000 + perBucket - 1) / perBucket;
        if (fluid.getAmount() < needed) return Status.NO_FERTILIZER;
        tank.storages[0].drain((int) needed, IFluidHandler.FluidAction.EXECUTE);
        return null;
    }

    // ── Harvest ─────────────────────────────────────────────────────────────

    /**
     * Rolls AgriCraft's harvest into the output slots. If it does not all fit, nothing is put
     * anywhere and it is rolled again next tick, so full slots pause the machine instead of voiding crops.
     */
    private boolean harvest(ServerLevel level, AgriPlant plant, AgriGenome genome, AgriGrowthStage stage) {
        ItemSlotCapabilityTrait output = getMachine().getTraitByName(ItemSlotCapabilityTrait.class, GreenhouseMachines.OUTPUT_TRAIT);
        if (output == null) {
            stop(Status.NO_OUTPUT);
            return false;
        }
        List<ItemStack> drops = new ArrayList<>();
        int rolls = GreenhouseGrowth.harvestRolls(genome.getGain());
        for (int roll = 0; roll < rolls; roll++) {
            plant.getHarvestProducts(drops::add, stage, genome, level.getRandom());
        }
        if (!fits(output.storage, drops)) {
            stop(Status.OUTPUT_FULL);
            return false;
        }
        for (ItemStack drop : drops) {
            ItemHandlerHelper.insertItemStacked(output.storage, drop.copy(), false);
        }
        status = Status.GROWING;
        return true;
    }

    /** Whether all of {@code drops} fit into {@code slots}, tried on a copy. */
    private static boolean fits(IItemHandler slots, List<ItemStack> drops) {
        ItemStackHandler copy = new ItemStackHandler(slots.getSlots()) {
            @Override
            public int getSlotLimit(int slot) {
                return slots.getSlotLimit(slot);
            }
        };
        for (int i = 0; i < slots.getSlots(); i++) copy.setStackInSlot(i, slots.getStackInSlot(i).copy());
        for (ItemStack drop : drops) {
            if (!ItemHandlerHelper.insertItemStacked(copy, drop.copy(), false).isEmpty()) return false;
        }
        return true;
    }

    // ── Structure ───────────────────────────────────────────────────────────

    private ItemStack seedStack() {
        return slot(GreenhouseMachines.SEED_TRAIT);
    }

    private ItemStack slot(String trait) {
        ItemSlotCapabilityTrait slots = getMachine().getTraitByName(ItemSlotCapabilityTrait.class, trait);
        return slots == null || slots.storage.getSlots() == 0 ? ItemStack.EMPTY : slots.storage.getStackInSlot(0);
    }

    /** Client: while formed, the structure's blocks are not drawn; the controller's model replaces them. */
    @Override
    public void clientTick() {
        MBDMachine machine = getMachine();
        Direction front = machine.getFrontFacing().orElse(null);
        if (machine instanceof MBDMultiblockMachine multiblock && multiblock.isFormed()
                && front != null && !front.getAxis().isVertical()) {
            HiddenStructureBlocks.set(machine.getPos(), GreenhouseStructure.blocks(machine.getPos(), front));
        } else {
            HiddenStructureBlocks.clear(machine.getPos());
        }
    }

    @Override
    public void onMachineUnLoad() {
        if (getMachine().getLevel() != null && getMachine().getLevel().isClientSide()) {
            HiddenStructureBlocks.clear(getMachine().getPos());
        }
    }

    @Override
    public void onMachineRemoved() {
        if (getMachine().getLevel() instanceof ServerLevel level) {
            GreenhouseIO.invalidate(level, getMachine().getPos(), getMachine().getFrontFacing().orElse(Direction.NORTH));
        }
        onMachineUnLoad();
    }

    // ── Upgrades ────────────────────────────────────────────────────────────

    /** Takes MI upgrade items from {@code held}, as {@code UpgradeComponent.onUse}. True if any were taken. */
    public boolean insertUpgrades(ItemStack held, boolean creative) {
        if (held.isEmpty() || UpgradeComponent.getExtraEu(held.getItem()) <= 0) return false;
        if (upgrades.isEmpty()) {
            upgrades = held.copy();
            if (!creative) held.setCount(0);
            return true;
        }
        if (!ItemStack.isSameItemSameComponents(upgrades, held)) return false;
        int added = Math.min(held.getCount(), upgrades.getMaxStackSize() - upgrades.getCount());
        if (added <= 0) return false;
        upgrades = upgrades.copyWithCount(upgrades.getCount() + added);
        if (!creative) held.shrink(added);
        return true;
    }

    /** Hands the upgrades back. */
    public ItemStack takeUpgrades() {
        ItemStack taken = upgrades;
        upgrades = ItemStack.EMPTY;
        return taken;
    }

    @Override
    public void onMachineDrop(Entity entity, List<ItemStack> drops) {
        if (!upgrades.isEmpty()) drops.add(upgrades.copy());
    }

    // ── Read by the GUI and the renderer ─────────────────────────────────────

    public String getPlantId() {
        return plantId;
    }

    public int getStage() {
        return stage;
    }

    public int getStageTotal() {
        return stageTotal;
    }

    public float stageProgress() {
        return stageEuCost <= 0 ? 0f : (float) Math.min(1.0, (double) stageEuUsed / stageEuCost);
    }

    public Status getStatus() {
        return status;
    }

    public long getEuPerTick() {
        return euPerTick;
    }

    public ItemStack getUpgrades() {
        return upgrades;
    }
}
