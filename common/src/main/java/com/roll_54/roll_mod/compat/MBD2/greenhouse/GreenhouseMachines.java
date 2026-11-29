package com.roll_54.roll_mod.compat.MBD2.greenhouse;

import aztech.modern_industrialization.machines.components.UpgradeComponent;
import com.lowdragmc.mbd2.api.block.RotationState;
import com.lowdragmc.mbd2.api.capability.recipe.IO;
import com.lowdragmc.mbd2.api.pattern.BlockPattern;
import com.lowdragmc.mbd2.api.pattern.FactoryBlockPattern;
import com.lowdragmc.mbd2.api.pattern.MultiblockShapeInfo;
import com.lowdragmc.mbd2.api.pattern.Predicates;
import com.lowdragmc.mbd2.api.pattern.TraceabilityPredicate;
import com.lowdragmc.mbd2.common.event.MBDRegistryEvent;
import com.lowdragmc.mbd2.common.machine.definition.MBDMachineDefinition;
import com.lowdragmc.mbd2.common.machine.definition.MultiblockMachineDefinition;
import com.lowdragmc.mbd2.common.machine.definition.config.ConfigBlockProperties;
import com.lowdragmc.mbd2.common.machine.definition.config.ConfigMachineSettings;
import com.lowdragmc.mbd2.common.machine.definition.config.ConfigMultiblockSettings;
import com.lowdragmc.mbd2.common.machine.definition.config.ConfigRecipeLogicSettings;
import com.lowdragmc.mbd2.common.machine.definition.config.MachineState;
import com.lowdragmc.mbd2.common.machine.definition.config.event.MachineStructureFormedEvent;
import com.lowdragmc.mbd2.common.machine.definition.config.event.MachineStructureInvalidEvent;
import com.lowdragmc.mbd2.common.machine.definition.config.event.MachineUseItemOnEvent;
import com.lowdragmc.mbd2.common.machine.MBDMachine;
import com.lowdragmc.lowdraglib2.utils.virtuallevel.TrackedDummyWorld;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import com.lowdragmc.mbd2.common.trait.fluid.FluidTankCapabilityTraitDefinition;
import com.lowdragmc.mbd2.common.trait.item.ItemSlotCapabilityTraitDefinition;
import com.roll_54.roll_mod.RollMod;
import com.roll_54.roll_mod.registry.TagRegistry;
import net.minecraft.Util;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.Shapes;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.NeoForge;

import java.util.List;

/**
 * The EV Greenhouse: a 3×3×3 MBD2 multiblock that grows an AgriCraft seed (see {@link GrowerTrait}).
 * Seed, soil, crops and NPK go in and out through the 4 bottom corners ({@link GreenhouseIO}); EU
 * arrives through MI energy input hatches built into the other hull positions.
 *
 * <p>The structure is the editor project {@code mbd2:new_multiblock}, controller in the middle of the
 * front face, read back to front with each layer bottom first:
 * <pre>
 *   back           middle         front
 *   B F B          F S F          B C B      bottom      B highly advanced hull (an I/O corner)
 *   F G F          G . G          F G F      middle      H highly advanced hull, or an MI energy hatch
 *   H F H          F L F          H F H      top         F netherite frame   G glass   S grass
 *                                                        L lapotronic laser  . air (the crop)
 * </pre>
 * At least one MI energy input hatch, any tier, on an {@code H}. Once formed, the client
 * stops drawing the structure's blocks ({@link HiddenStructureBlocks}) and the controller draws the geo
 * model ({@link GreenhouseModelRenderer}) over the whole 3×3×3; the blocks themselves never change.
 *
 * <p>Built in Java like {@code RollMBD2Machines}, and for the same reason registered at
 * {@code FMLConstructModEvent}: nothing may resolve a registry entry until the pattern factory runs.
 */
public class GreenhouseMachines {

    public static final ResourceLocation CONTROLLER_ID = RollMod.id("ev_greenhouse");

    /** Trait names of the controller. */
    public static final String SEED_TRAIT = "seed";
    public static final String GROWER_TRAIT = "grower";
    public static final String SOIL_TRAIT = "soil";
    public static final String OUTPUT_TRAIT = "output";
    public static final String NPK_TRAIT = "npk";

    public static final int OUTPUT_SLOTS = 4;
    public static final int NPK_CAPACITY_MB = 16_000;

    static final ResourceLocation HULL = ResourceLocation.parse("modern_industrialization:highly_advanced_machine_hull");
    private static final ResourceLocation FRAME = RollMod.id("netherite_frame");
    private static final ResourceLocation LASER = RollMod.id("lapotronic_laser_block");

    public GreenhouseMachines() {
        // Upgrades go in by right-click, which MBD2 reports on the game bus.
        NeoForge.EVENT_BUS.addListener(GreenhouseMachines::onUseItem);
        // The "formed" toggle of MBD2's multiblock preview forms the structure in a virtual world.
        NeoForge.EVENT_BUS.addListener(GreenhouseMachines::onPreviewFormed);
        NeoForge.EVENT_BUS.addListener(GreenhouseMachines::onPreviewInvalid);
    }

    @SubscribeEvent
    public void onRegisterMachines(MBDRegistryEvent.Machine event) {
        event.register(controller());
        RollMod.LOGGER.info("[{}] registered MBD2 multiblock '{}'", RollMod.MODID, CONTROLLER_ID);
    }

    // ── Controller ──────────────────────────────────────────────────────────

    private static MultiblockMachineDefinition controller() {
        MultiblockMachineDefinition.Builder builder = MultiblockMachineDefinition.builder();
        builder.multiblockSettings(() -> ConfigMultiblockSettings.builder()
                .showUIOnlyFormed(true)
                // The model hides the controller among the other blocks; clicking any of them opens it.
                .showUIWhenClickStructure(true)
                .build());
        builder.id(CONTROLLER_ID)
                .rootState(controllerState())
                .blockProperties(ConfigBlockProperties.builder()
                        .rotationState(RotationState.NON_Y_AXIS)
                        .destroyTime(5.0f)
                        .explosionResistance(12.0f)
                        .build())
                .machineSettings(GreenhouseMachines::controllerSettings)
                // No MBD2 recipes: the grower trait does the work from serverTick().
                .recipeLogicSettings(ConfigRecipeLogicSettings.builder().enable(false).build());
        MultiblockMachineDefinition definition = builder.build();
        definition.blockPatternFactory(controller -> pattern(definition));
        // The preview a sneak + right-click on the unformed controller shows (and JEI/EMI's multiblock
        // page). MBD2 builds one from the pattern only for editor projects; a Java definition must set it.
        definition.shapeInfoFactory(Util.memoize(self -> new MultiblockShapeInfo[] {
                new MultiblockShapeInfo(pattern(definition).getPreview(new int[] { 1, 1, 1 }))
        }));
        return definition;
    }

    /**
     * Unformed: a plain hull. Formed: the geo model, with a box big enough that it is not culled
     * while the controller itself is off screen.
     */
    private static MachineState controllerState() {
        @SuppressWarnings("unchecked")
        MachineState.Builder<MachineState> builder = (MachineState.Builder<MachineState>) MachineState.baseBuilder();
        return builder
                .modelRenderer(RollMod.id("block/ev_greenhouse_controller"))
                .renderingBox(new AABB(-2, 0, -2, 3, 3, 3))
                .shape(Shapes.block())
                .child("formed", formed -> formed
                        // A lambda, not GreenhouseModelRenderer::new: linking a constructor reference
                        // loads the class and its client-only superclass, which crashes a dedicated
                        // server. MBD2 only calls the supplier on the client.
                        .renderer(() -> new GreenhouseModelRenderer())
                        .child("working", working -> working.child("waiting"))
                        .child("suspend"))
                .build();
    }

    private static ConfigMachineSettings controllerSettings() {
        ItemSlotCapabilityTraitDefinition seed = new ItemSlotCapabilityTraitDefinition();
        seed.setName(SEED_TRAIT);
        seed.setSlotSize(1);
        // BOTH: the player takes the seed back out. The controller exposes nothing: pipes reach
        // the traits only through the bottom corners (GreenhouseIO).
        seed.setGuiIO(IO.BOTH);
        seed.getCapabilityIO().setAllIO(IO.NONE);

        ItemSlotCapabilityTraitDefinition soil = new ItemSlotCapabilityTraitDefinition();
        soil.setName(SOIL_TRAIT);
        soil.setSlotSize(1);
        soil.setSlotLimit(1);
        soil.setGuiIO(IO.BOTH);
        soil.getCapabilityIO().setAllIO(IO.NONE);
        // A tag: the definition is built before items exist (see TagRegistry.HERBICIDES).
        soil.getItemFilterSettings().setEnable(true);
        soil.getItemFilterSettings().setWhitelist(true);
        soil.getItemFilterSettings().setFilterTags(List.of(TagRegistry.GREENHOUSE_SOILS.location()));

        ItemSlotCapabilityTraitDefinition output = new ItemSlotCapabilityTraitDefinition();
        output.setName(OUTPUT_TRAIT);
        output.setSlotSize(OUTPUT_SLOTS);
        output.setGuiIO(IO.OUT);
        output.getCapabilityIO().setAllIO(IO.NONE);

        FluidTankCapabilityTraitDefinition npk = new FluidTankCapabilityTraitDefinition();
        npk.setName(NPK_TRAIT);
        npk.setTankSize(1);
        npk.setCapacity(NPK_CAPACITY_MB);
        // Filled only through the NPK corner, which checks the fertilizer data map; MBD2's own
        // filter only knows tags, so the GUI may not pour into it.
        npk.setGuiIO(IO.OUT);
        npk.getCapabilityIO().setAllIO(IO.NONE);

        GrowerTraitDefinition grower = new GrowerTraitDefinition();
        grower.setName(GROWER_TRAIT);

        return ConfigMachineSettings.builder()
                .hasUI(true)
                .uiTemplate(GreenhouseUI.template(seed, soil, output, npk, grower))
                .traitDefinitions(List.of(seed, soil, output, npk, grower))
                .build();
    }

    // ── Structure ───────────────────────────────────────────────────────────

    private static BlockPattern pattern(MBDMachineDefinition controller) {
        // Item and fluid hatches are no longer part of the structure (GreenhouseIO replaced them);
        // only the energy hatch is, and never on a bottom corner.
        TraceabilityPredicate hullOrHatch = Predicates.blocks(block(HULL))
                .or(Predicates.blocks(hatches("_energy_input_hatch")).setMinGlobalLimited(1));
        return FactoryBlockPattern.start()
                .aisle("BFB", "FGF", "HFH")
                .aisle("FSF", "G_G", "FLF")
                .aisle("BCB", "FGF", "HFH")
                // Its own block, not any(): the structure preview draws the candidates.
                .where('C', Predicates.controller(Predicates.blocks(controller.block())))
                .where('H', hullOrHatch)
                .where('B', Predicates.blocks(block(HULL)))
                .where('F', Predicates.blocks(block(FRAME)))
                .where('G', Predicates.blocks(Blocks.GLASS))
                .where('S', Predicates.blocks(Blocks.GRASS_BLOCK))
                .where('L', Predicates.blocks(block(LASER)))
                .where('_', Predicates.air())
                .build();
    }

    private static Block block(ResourceLocation id) {
        return BuiltInRegistries.BLOCK.get(id);
    }

    /**
     * Every MI hatch of one kind, whichever mod registers it ({@code modern_industrialization:lv_item_output_hatch},
     * this mod's fluid hatches, ...): MI names them {@code <tier>_<kind>}. Cheapest tier first, so the
     * structure preview shows that one.
     */
    private static Block[] hatches(String suffix) {
        return BuiltInRegistries.BLOCK.entrySet().stream()
                .filter(entry -> entry.getKey().location().getPath().endsWith(suffix))
                .sorted(java.util.Comparator.comparing(entry -> entry.getKey().location().toString()))
                .map(java.util.Map.Entry::getValue)
                .toArray(Block[]::new);
    }

    // ── Preview ─────────────────────────────────────────────────────────────

    /**
     * In the real world {@link GrowerTrait#clientTick} hides the formed structure's blocks from the chunk
     * renderer. A preview scene (MBD2's multiblock page in EMI/JEI/TEI) draws its own virtual world and never
     * ticks the machine, so its blocks are hidden here, when the preview's toggle forms the structure.
     */
    private static void onPreviewFormed(MachineStructureFormedEvent event) {
        MBDMachine machine = event.getMachine();
        if (!CONTROLLER_ID.equals(machine.getDefinition().id()) || !isPreviewWorld(machine.getLevel())) return;
        Direction front = machine.getFrontFacing().orElse(null);
        if (front == null || front.getAxis().isVertical()) return;
        HiddenStructureBlocks.setInScene(machine.getLevel(), machine.getPos(), GreenhouseStructure.blocks(machine.getPos(), front));
    }

    private static void onPreviewInvalid(MachineStructureInvalidEvent event) {
        MBDMachine machine = event.getMachine();
        if (!CONTROLLER_ID.equals(machine.getDefinition().id()) || !isPreviewWorld(machine.getLevel())) return;
        HiddenStructureBlocks.clearInScene(machine.getLevel(), machine.getPos());
    }

    private static boolean isPreviewWorld(Level level) {
        return level instanceof TrackedDummyWorld;
    }

    // ── Upgrades ────────────────────────────────────────────────────────────

    /**
     * MI upgrade items go into the controller by right-click, as into an MI machine; sneaking with an
     * empty hand takes them back.
     */
    private static void onUseItem(MachineUseItemOnEvent event) {
        if (!CONTROLLER_ID.equals(event.getMachine().getDefinition().id())) return;
        GrowerTrait grower = event.getMachine().getTraitByName(GrowerTrait.class, GROWER_TRAIT);
        if (grower == null) return;
        Player player = event.getPlayer();
        ItemStack held = player.getItemInHand(event.getHand());
        boolean client = player.level().isClientSide();
        if (held.isEmpty() && player.isShiftKeyDown() && !grower.getUpgrades().isEmpty()) {
            if (!client) player.getInventory().placeItemBackInInventory(grower.takeUpgrades());
            event.setItemInteractionResult(ItemInteractionResult.sidedSuccess(client));
        } else if (client ? UpgradeComponent.getExtraEu(held.getItem()) > 0 : grower.insertUpgrades(held, player.isCreative())) {
            // The client only knows it is an upgrade; answering for it keeps the screen from opening.
            event.setItemInteractionResult(ItemInteractionResult.sidedSuccess(client));
        }
    }
}