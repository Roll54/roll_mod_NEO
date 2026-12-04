package com.roll_54.roll_mod.data.datagen;

import com.roll_54.roll_mod.RollMod;
import com.roll_54.roll_mod.minestar.dailytasks.api.DailyTaskIcon;
import com.roll_54.roll_mod.items.modulardrill.NewItemVisibility;
import com.roll_54.roll_mod.registry.ItemRegistry;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.client.model.generators.ItemModelBuilder;
import net.neoforged.neoforge.client.model.generators.ItemModelProvider;
import net.neoforged.neoforge.client.model.generators.ModelFile;
import net.neoforged.neoforge.common.data.ExistingFileHelper;

import java.util.Objects;

public class RolltemModelProvider extends ItemModelProvider {
    public RolltemModelProvider(PackOutput output, ExistingFileHelper existingFileHelper) {
        super(output, RollMod.MODID, existingFileHelper);
    }

    public enum AgricraftCropModel {
        CROP_HASH("crop_hash"),
        CROP_PLUS("crop_plus"),
        CROP_GOURD("crop_gourd"),
        CROP_CROSS("crop_cross");

        private final String modelId;

        AgricraftCropModel(String modelId) {
            this.modelId = modelId;
        }

        public String modelId() {
            return modelId;
        }
    }

    @Override
    protected void registerModels() {
        basicItem(ItemRegistry.MIXED_COSMIC_T1.get());
        basicItem(ItemRegistry.MIXED_COSMIC_T3.get());

        basicItem(ItemRegistry.MUTAGEN_SYRINGE.get());

        basicItem(ItemRegistry.HIGHLY_ADV_MOTOR.get());
        basicItem(ItemRegistry.HIGHLY_ADV_LARGE_MOTOR.get());
        basicItem(ItemRegistry.HIGHLY_ADV_PUMP.get());
        basicItem(ItemRegistry.HIGHLY_ADV_LARGE_PUMP.get());
        basicItem(ItemRegistry.HIGHLY_ADV_PISTON.get());
        basicItem(ItemRegistry.HIGHLY_ADV_ROBOT_ARM.get());

        basicItem(ItemRegistry.PURPLE_BOULE.get());
        basicItem(ItemRegistry.PURPLE_WAFER.get());
        basicItem(ItemRegistry.PURPLE_WAFER_ACCUMULATION.get());
        basicItem(ItemRegistry.PURPLE_CHIP_ACCUMULATION.get());
        basicItem(ItemRegistry.PURPLE_WAFER_QUBIT.get());
        basicItem(ItemRegistry.PURPLE_CHIP_QUBIT.get());
        basicItem(ItemRegistry.PURPLE_WAFER_SOC.get());
        basicItem(ItemRegistry.PURPLE_CHIP_SOC.get());
        basicItem(ItemRegistry.PURPLE_WAFER_RAM.get()); // absent
        basicItem(ItemRegistry.PURPLE_WAFER_CONCURRENT.get()); // absent

        basicItem(ItemRegistry.BLUE_BOULE.get());
        basicItem(ItemRegistry.BLUE_WAFER.get());
        basicItem(ItemRegistry.BLUE_WAFER_RAM.get()); // absent
        basicItem(ItemRegistry.BLUE_CHIP_RAM.get());
        basicItem(ItemRegistry.BLUE_WAFER_CONCURRENT.get());
        basicItem(ItemRegistry.BLUE_CHIP_CONCURRENT.get());
        basicItem(ItemRegistry.BLUE_CHIP_CPU.get());

        basicItem(ItemRegistry.BLUE_WAFER_NOT.get());
        basicItem(ItemRegistry.BLUE_WAFER_AND.get());
        basicItem(ItemRegistry.BLUE_WAFER_NAND.get());
        basicItem(ItemRegistry.BLUE_WAFER_PMIC.get());
        basicItem(ItemRegistry.BLUE_CHIP_PMIC.get());
        basicItem(ItemRegistry.BLUE_WAFER_CPU.get());


        basicItem(ItemRegistry.STANDARD_WAFER_NOT.get());
        basicItem(ItemRegistry.STANDARD_CHIP_NOT.get());
        basicItem(ItemRegistry.STANDARD_WAFER_AND.get());
        basicItem(ItemRegistry.STANDARD_CHIP_AND.get());
        basicItem(ItemRegistry.STANDARD_WAFER_NAND.get());
        basicItem(ItemRegistry.STANDARD_CHIP_NAND.get());
        basicItem(ItemRegistry.STANDARD_WAFER_PMIC.get()); // absent
        basicItem(ItemRegistry.STANDARD_CHIP_PMIC.get()); // absent

        basicItem(ItemRegistry.RED_LENS.get());
        basicItem(ItemRegistry.GREEN_LENS.get());
        basicItem(ItemRegistry.YELLOW_LENS.get());
        basicItem(ItemRegistry.WHITE_LENS.get());
        basicItem(ItemRegistry.PURPLE_LENS.get());
        basicItem(ItemRegistry.LIGHT_BLUE_LENS.get());
        basicItem(ItemRegistry.PALE_LENS.get());

        basicItem(ItemRegistry.REDSTONE_TUBE.get());
        basicItem(ItemRegistry.ENERGIUM_LASER.get());

        basicItem(ItemRegistry.STONE_DUST.get());
        basicItem(ItemRegistry.DEEPSLATE_DUST.get());
        basicItem(ItemRegistry.NETHERRACK_DUST.get());
        basicItem(ItemRegistry.END_STONE_DUST.get());
        basicItem(ItemRegistry.MOON_STONE_DUST.get());
        basicItem(ItemRegistry.MARS_STONE_DUST.get());
        basicItem(ItemRegistry.VENUS_STONE_DUST.get());
        basicItem(ItemRegistry.MERCURY_STONE_DUST.get());

        basicItem(ItemRegistry.OVERWORLD_CARTRIDGE.get());
        basicItem(ItemRegistry.NETHER_CARTRIDGE.get());
        basicItem(ItemRegistry.END_CARTRIDGE.get());
        basicItem(ItemRegistry.MOON_CARTRIDGE.get());
        basicItem(ItemRegistry.MARS_CARTRIDGE.get());
        basicItem(ItemRegistry.MERCURY_CARTRIDGE.get());
        basicItem(ItemRegistry.VENUS_CARTRIDGE.get());
        basicItem(ItemRegistry.EMPTY_CARTRIDGE.get());

        // Own texture: textures/item/drill_orb.png.
        getBuilder(ItemRegistry.DRILL_ORB.getId().getPath())
                .parent(new ModelFile.UncheckedModelFile("item/generated"))
                .texture("layer0", RollMod.id("item/drill_orb"));

        getBuilder(ItemRegistry.RESEARCH_ROCKET_CONTROLLER.get().toString())
                .parent(new ModelFile.UncheckedModelFile("item/handheld"))
                .texture("layer0", ResourceLocation.fromNamespaceAndPath(RollMod.MODID, "item/research_paper_special"));

        getBuilder(ItemRegistry.RESEARCH_ROCKET_T2.get().toString())
                .parent(new ModelFile.UncheckedModelFile("item/handheld"))
                .texture("layer0", ResourceLocation.fromNamespaceAndPath(RollMod.MODID, "item/research_paper_special1"));

        getBuilder(ItemRegistry.RESEARCH_ROCKET_T3.get().toString())
                .parent(new ModelFile.UncheckedModelFile("item/handheld"))
                .texture("layer0", ResourceLocation.fromNamespaceAndPath(RollMod.MODID, "item/research"));

        getBuilder(ItemRegistry.RESEARCH_LITHOGRAPHY.get().toString())
                .parent(new ModelFile.UncheckedModelFile("item/handheld"))
                .texture("layer0", ResourceLocation.fromNamespaceAndPath(RollMod.MODID, "item/research_paper_special"));

        getBuilder(ItemRegistry.RESEARCH_HIGH_EFFICIENCY_STEAM_TURBINE.get().toString())
                .parent(new ModelFile.UncheckedModelFile("item/handheld"))
                .texture("layer0", ResourceLocation.fromNamespaceAndPath(RollMod.MODID, "item/research_paper_special1"));

        getBuilder(ItemRegistry.RESEARCH_BETTER_CIRCUITS_LV.get().toString())
                .parent(new ModelFile.UncheckedModelFile("item/handheld"))
                .texture("layer0", ResourceLocation.fromNamespaceAndPath(RollMod.MODID, "item/research"));

        getBuilder(ItemRegistry.RESEARCH_BETTER_CIRCUITS_MV.get().toString())
                .parent(new ModelFile.UncheckedModelFile("item/handheld"))
                .texture("layer0", ResourceLocation.fromNamespaceAndPath(RollMod.MODID, "item/research_paper_special"));

        getBuilder(ItemRegistry.RESEARCH_BETTER_CIRCUITS_HV.get().toString())
                .parent(new ModelFile.UncheckedModelFile("item/handheld"))
                .texture("layer0", ResourceLocation.fromNamespaceAndPath(RollMod.MODID, "item/research_paper_special1"));

        getBuilder(ItemRegistry.RESEARCH_BETTER_CIRCUITS_EV.get().toString())
                .parent(new ModelFile.UncheckedModelFile("item/handheld"))
                .texture("layer0", ResourceLocation.fromNamespaceAndPath(RollMod.MODID, "item/research"));

        getBuilder(ItemRegistry.RESEARCH_BETTER_CIRCUITS_IV.get().toString())
                .parent(new ModelFile.UncheckedModelFile("item/handheld"))
                .texture("layer0", ResourceLocation.fromNamespaceAndPath(RollMod.MODID, "item/research_paper_special"));

        getBuilder(ItemRegistry.RESEARCH_ENERGY_CRYSTALS.get().toString())
                .parent(new ModelFile.UncheckedModelFile("item/generated"))
                .texture("layer0", ResourceLocation.fromNamespaceAndPath(RollMod.MODID, "item/research_paper_special1"));

        basicItem(ItemRegistry.LITHIUM_SOAP.get());
        basicItem(ItemRegistry.POTASSIUM_SOAP.get());
        basicItem(ItemRegistry.SODIUM_SOAP.get());
        basicItem(ItemRegistry.EMPTY_PRIMITIVE_BATTERY.get());
        basicItem(ItemRegistry.PRIMITIVE_BATTERY.get());
        basicItem(ItemRegistry.RAW_QUANTUM_BOOTS.get());
        basicItem(ItemRegistry.RAW_QUANTUM_CHESTPLATE.get());
        basicItem(ItemRegistry.RAW_QUANTUM_LEGGINGS.get());
        basicItem(ItemRegistry.RAW_QUANTUM_HELMET.get());
        basicItem(ItemRegistry.RAW_PLATINUM_DUST.get());
        basicItem(ItemRegistry.RAW_PALLADIUM_DUST.get());
        basicItem(ItemRegistry.RAW_CRYSTAL_CHIP.get());
        basicItem(ItemRegistry.RAW_CRYSTAL_CHIP_PARTS.get());
        basicItem(ItemRegistry.RAW_LATEX.get());
        basicItem(ItemRegistry.RAW_RUBBER.get());
        basicItem(ItemRegistry.BIOMASS.get());
        basicItem(ItemRegistry.POTASSIUM_NITRITE_DUST.get());
        basicItem(ItemRegistry.SODIUM_NITRITE_DUST.get());
        basicItem(ItemRegistry.FLINT_DUST.get());
        basicItem(ItemRegistry.DIORITE_DUST.get());
        basicItem(ItemRegistry.ANDESITE_DUST.get());
        basicItem(ItemRegistry.GRANITE_DUST.get());
        basicItem(ItemRegistry.FELDSPARS_DUST.get());
        //  basicItem(ItemRegistry.METAL_MIXTURE_DUST.get());
        basicItem(ItemRegistry.MARBLE_DUST.get());
        basicItem(ItemRegistry.CALCITE_DUST.get());
        basicItem(ItemRegistry.BASALT_DUST.get());
        basicItem(ItemRegistry.TUFF_DUST.get());
        basicItem(ItemRegistry.QUBIT_SENSOR.get());
        basicItem(ItemRegistry.ALUMINA_CERAMIC_PLATE.get());
        basicItem(ItemRegistry.ALUMINA_SMALL_CERAMIC_PLATE.get());
        basicItem(ItemRegistry.SULFUR_SALTPETER_MIXTURE.get());
        basicItem(ItemRegistry.METAL_MIXTURE_DUST.get());

        handheldItem(ItemRegistry.HERBICIDE_TIER_1.get());
        handheldItem(ItemRegistry.HERBICIDE_TIER_2.get());
        handheldItem(ItemRegistry.HERBICIDE_TIER_3.get());

        basicItem(ItemRegistry.IRIDIUM_BASED_BOARD_ASSEMBLY.get());
        basicItem(ItemRegistry.IRIDIUM_BASED_BOARD.get());
        basicItem(ItemRegistry.NYLON_FABRIC.get());
        basicItem(ItemRegistry.NYLON_STRING.get());


        getBuilder(ItemRegistry.CROP_ANALYZER_LENSE.get().toString())
                .parent(new ModelFile.UncheckedModelFile("item/generated"))
                .texture("layer0", ResourceLocation.fromNamespaceAndPath(RollMod.MODID, "item/cyberware/eyeupgrades_crop_analyzer_lense"));
        getBuilder(ItemRegistry.CROP_ANALYZER_MODULE.get().toString())
                .parent(new ModelFile.UncheckedModelFile("item/generated"))
                .texture("layer0", ResourceLocation.fromNamespaceAndPath(RollMod.MODID, "item/cyberware/eyeupgrades_crop_analyzer_module"));

        getBuilder(ItemRegistry.BRAINUPGRADE_RADIO.get().toString())
                .parent(new ModelFile.UncheckedModelFile("item/generated"))
                .texture("layer0", ResourceLocation.fromNamespaceAndPath(RollMod.MODID, "item/radio_implant_item"));

        getBuilder(ItemRegistry.LUNGSUPGRADE_SULFUR_RESISTANCE.get().toString())
                .parent(new ModelFile.UncheckedModelFile("item/generated"))
                .texture("layer0", ResourceLocation.fromNamespaceAndPath(RollMod.MODID, "item/cyberware/lungsupgrade_sulfur_resistance"));

        getBuilder(ItemRegistry.HEARTUPGRADE_SCULK_REGENERATION.get().toString())
                .parent(new ModelFile.UncheckedModelFile("item/generated"))
                .texture("layer0", ResourceLocation.fromNamespaceAndPath(RollMod.MODID, "item/cyberware/heartupgrade_sculk_regeneration"));

        getBuilder(ItemRegistry.SCULK_INJECTION.get().toString())
                .parent(new ModelFile.UncheckedModelFile("item/generated"))
                .texture("layer0", ResourceLocation.fromNamespaceAndPath(RollMod.MODID, "item/cyberware/sculk_injection"));

        getBuilder(ItemRegistry.BODYUPGRADE_AERIAL_MINING.get().toString())
                .parent(new ModelFile.UncheckedModelFile("item/generated"))
                .texture("layer0", ResourceLocation.fromNamespaceAndPath(RollMod.MODID, "item/cyberware/bodyupgrade_aerial_mining"));

        getBuilder(ItemRegistry.BASECYBERWARE_LEFTLEG_METEORITE_METAL.get().toString())
                .parent(new ModelFile.UncheckedModelFile("item/generated"))
                .texture("layer0", ResourceLocation.fromNamespaceAndPath(RollMod.MODID, "item/cyberware/basecyberware_leftleg_meteorite_metal"));
        getBuilder(ItemRegistry.BASECYBERWARE_RIGHTLEG_METEORITE_METAL.get().toString())
                .parent(new ModelFile.UncheckedModelFile("item/generated"))
                .texture("layer0", ResourceLocation.fromNamespaceAndPath(RollMod.MODID, "item/cyberware/basecyberware_rightleg_meteorite_metal"));
        getBuilder(ItemRegistry.BASECYBERWARE_RIGHTARM_METEORITE_METAL.get().toString())
                .parent(new ModelFile.UncheckedModelFile("item/generated"))
                .texture("layer0", ResourceLocation.fromNamespaceAndPath(RollMod.MODID, "item/cyberware/basecyberware_rightarm_meteorite_metal"));
        getBuilder(ItemRegistry.BASECYBERWARE_LEFTARM_METEORITE_METAL.get().toString())
                .parent(new ModelFile.UncheckedModelFile("item/generated"))
                .texture("layer0", ResourceLocation.fromNamespaceAndPath(RollMod.MODID, "item/cyberware/basecyberware_leftarm_meteorite_metal"));


        foodItem(ItemRegistry.FLUORITE_PINEAPPLE_SLICE.get());
        foodItem(ItemRegistry.FLUORITE_PINEAPPLE_PIZZA_SLICE.get());
        foodItem(ItemRegistry.BELL_PEPPER_SLICE_RUTILE.get());
        foodItem(ItemRegistry.ROASTED_BELL_PEPPER_RUTILE.get());
        foodItem(ItemRegistry.ROASTED_BELL_PEPPER_RUTILE_SLICE.get());
        foodItem(ItemRegistry.STUFFED_BELL_PEPPER_RUTILE.get());
        foodItem(ItemRegistry.MOJITO.get());
        // Flat in hand and GUI; the 3D burger is the placed block (models/block/xp_burger.json).
        foodItem(ItemRegistry.XP_BURGER.get());
        foodItem(ItemRegistry.GOLDEN_XP_BURGER.get());


        basicItem(ItemRegistry.DIAMOND_ALLOY_INGOT.get());
        basicItem(ItemRegistry.DIAMOND_ALLOY_PLATE.get());
        getBuilder(ItemRegistry.DIAMOND_ALLOY_LARGE_PLATE.get().toString())
                .parent(new ModelFile.UncheckedModelFile("item/generated"))
                .texture("layer0", ResourceLocation.fromNamespaceAndPath(RollMod.MODID, "item/large_diamond_alloy_plate"));
        basicItem(ItemRegistry.DIAMOND_ALLOY_DUST.get());

        rollToolItemModel(ItemRegistry.STEEL_SWORD.get());
        rollToolItemModel(ItemRegistry.STEEL_AXE.get());
        rollToolItemModel(ItemRegistry.STEEL_PICKAXE.get());
        rollToolItemModel(ItemRegistry.STEEL_SHOVEL.get());
        rollToolItemModel(ItemRegistry.STEEL_HOE.get());




        basicItem(ItemRegistry.METEORITE_METAL_LARGE_PLATE.get());
        basicItem(ItemRegistry.METEORITE_METAL_ROD.get());
        basicItem(ItemRegistry.METEORITE_METAL_PLATE.get());

        // Н У Б. The textures are animated strips, the animation comes from their .png.mcmeta.
        basicItem(ItemRegistry.LETTER_N.get());
        basicItem(ItemRegistry.LETTER_OO.get());
        basicItem(ItemRegistry.LETTER_B.get());

        basicItem(ItemRegistry.LITHIUM_SULFATE_DUST.get());
        basicItem(ItemRegistry.BISMUTH_LITHIUM_BATTERY.get());
        basicItem(ItemRegistry.MODPACK_LOGO.get());

        basicItem(ItemRegistry.BISMUTH_INGOT.get());
        basicItem(ItemRegistry.BISMUTH_PLATE.get());
        basicItem(ItemRegistry.BISMUTH_CURVED_PLATE.get());

        basicItem(ItemRegistry.BORIC_ACID.get());
        basicItem(ItemRegistry.BORON_OXIDE.get());
        basicItem(ItemRegistry.BORON_FIBER.get());
        basicItem(ItemRegistry.BORON_EPOXY_PLATE.get());
        basicItem(ItemRegistry.SIMULATION_COMPOSITE.get());

        rollToolItemModel(ItemRegistry.STEEL_BLOCKOGRIZ.get());
        rollToolItemModel(ItemRegistry.DIAMOND_BLOCKOGRIZ.get());
        rollToolItemModel(ItemRegistry.IRON_BLOCKOGRIZ.get());
        rollToolItemModel(ItemRegistry.NETHERITE_BLOCKOGRIZ.get());
        rollToolItemModel(ItemRegistry.BLACK_BRONZE_BLOCKOGRIZ.get());
        rollToolItemModel(ItemRegistry.BLACK_STEEL_BLOCKOGRIZ.get());
        rollToolItemModel(ItemRegistry.BISMUTH_BRONZE_BLOCKOGRIZ.get());
        rollToolItemModel(ItemRegistry.METEORITE_METAL_BLOCKOGRIZ.get());

        toolTextureItem(ItemRegistry.GIGANTIC_CHROME_VANADIUM_STEEL_GAS_TANK.get());
        toolTextureItem(ItemRegistry.ABSURDLY_BIG_INCOLOY_GAS_TANK.get());

        // Modular drills: their own textures in item/tool, held like the old drills (item/handheld).
        // IV has none drawn yet and still wears the old IV pickaxe's model; parenting inherits the
        // visuals but not the parent's `overrides`, so its skin swaps stay behind with the old item.
        for (String tier : List.of("lv", "mv", "hv", "ev")) {
            withExistingParent(tier + "_modular_drill", mcLoc("item/handheld"))
                    .texture("layer0", modLoc("item/tool/" + tier + "_modular_drill"));
        }
        withExistingParent("iv_modular_drill", modLoc("item/iv_electric_pickaxe"));

        // Module textures live in item/tool/modules.
        drillModuleItem(ItemRegistry.SPEED_MODULE_I.get());
        drillModuleItem(ItemRegistry.SPEED_MODULE_II.get());
        drillModuleItem(ItemRegistry.SPEED_MODULE_III.get());
        drillModuleItem(ItemRegistry.SPEED_MODULE_IV.get());
        drillModuleItem(ItemRegistry.SILK_TOUCH_MODULE.get());
        drillModuleItem(ItemRegistry.FORTUNE_MODULE_I.get());
        drillModuleItem(ItemRegistry.FORTUNE_MODULE_II.get());
        drillModuleItem(ItemRegistry.FORTUNE_MODULE_III.get());
        drillModuleItem(ItemRegistry.FORTUNE_MODULE_IV.get());
        drillModuleItem(ItemRegistry.FORTUNE_MODULE_V.get());
        drillModuleItem(ItemRegistry.XP_REACTOR_MODULE.get());
        drillModuleItem(ItemRegistry.OVERCHARGE_MODULE.get());
        drillModuleItem(ItemRegistry.REACH_MODULE_I.get());
        drillModuleItem(ItemRegistry.REACH_MODULE_II.get());
        drillModuleItem(ItemRegistry.REACH_MODULE_III.get());
        drillModuleItem(ItemRegistry.BURN_MODULE.get());
        drillModuleItem(ItemRegistry.BATTERY_MODULE_I.get());
        drillModuleItem(ItemRegistry.BATTERY_MODULE_II.get());
        drillModuleItem(ItemRegistry.BATTERY_MODULE_III.get());
        drillModuleItem(ItemRegistry.BATTERY_MODULE_IV.get());
        drillModuleItem(ItemRegistry.AOE_MODULE_I.get());
        drillModuleItem(ItemRegistry.AOE_MODULE_II.get());
        drillModuleItem(ItemRegistry.AOE_MODULE_III.get());
        drillModuleItem(ItemRegistry.AOE_MODULE_IV.get());
        drillModuleItem(ItemRegistry.AOE_MODULE_V.get());
        drillModuleItem(ItemRegistry.SPEED_MODULE_V.get());
        drillModuleItem(ItemRegistry.BATTERY_MODULE_V.get());
        drillModuleItem(ItemRegistry.AUTO_SMELT_MODULE.get());
        drillModuleItem(ItemRegistry.TRASH_FILTER_MODULE.get());
        drillModuleItem(ItemRegistry.ECO_MODULE_I.get());
        drillModuleItem(ItemRegistry.ECO_MODULE_II.get());
        drillModuleItem(ItemRegistry.LAVA_SOLIDIFIER_MODULE.get());
        drillModuleItem(ItemRegistry.SPEAK_MODULE.get());

        // Saber modules.
        drillModuleItem(ItemRegistry.DAMAGE_MODULE_I.get());
        drillModuleItem(ItemRegistry.DAMAGE_MODULE_II.get());
        drillModuleItem(ItemRegistry.DAMAGE_MODULE_III.get());
        drillModuleItem(ItemRegistry.DAMAGE_MODULE_IV.get());
        drillModuleItem(ItemRegistry.DAMAGE_MODULE_V.get());
        drillModuleItem(ItemRegistry.SWEEP_MODULE_I.get());
        drillModuleItem(ItemRegistry.SWEEP_MODULE_II.get());
        drillModuleItem(ItemRegistry.SWEEP_MODULE_III.get());
        drillModuleItem(ItemRegistry.XP_MULTIPLIER_MODULE_I.get());
        drillModuleItem(ItemRegistry.XP_MULTIPLIER_MODULE_II.get());
        drillModuleItem(ItemRegistry.XP_MULTIPLIER_MODULE_III.get());
        drillModuleItem(ItemRegistry.XP_MULTIPLIER_MODULE_IV.get());
        drillModuleItem(ItemRegistry.XP_MULTIPLIER_MODULE_V.get());
        drillModuleItem(ItemRegistry.VAMPIRISM_MODULE_I.get());
        drillModuleItem(ItemRegistry.VAMPIRISM_MODULE_II.get());
        drillModuleItem(ItemRegistry.VAMPIRISM_MODULE_III.get());
        drillModuleItem(ItemRegistry.BEHEADING_MODULE_I.get());
        drillModuleItem(ItemRegistry.BEHEADING_MODULE_II.get());
        drillModuleItem(ItemRegistry.BEHEADING_MODULE_III.get());
        drillModuleItem(ItemRegistry.IRRADIATION_MODULE_I.get());
        drillModuleItem(ItemRegistry.IRRADIATION_MODULE_II.get());
        drillModuleItem(ItemRegistry.IRRADIATION_MODULE_III.get());
        drillModuleItem(ItemRegistry.METEORITE_MODULE.get());
        drillModuleItem(ItemRegistry.WAVE_MODULE.get());

        // TEXTURES ARE NOT NEDEED FOR THESE ITEMS, THEY ARE DEV ONES.
        getBuilder(ItemRegistry.EXAMPLE_ARMOR_HELMET.get().toString())
                .parent(new ModelFile.UncheckedModelFile("item/generated"))
                .texture("layer0", ResourceLocation.fromNamespaceAndPath(RollMod.MODID, "item/error_item"));
        getBuilder(ItemRegistry.COPPER_GEAR.get().toString())
                .parent(new ModelFile.UncheckedModelFile("item/generated"))
                .texture("layer0", ResourceLocation.fromNamespaceAndPath(RollMod.MODID, "item/error_item"));
        getBuilder(ItemRegistry.CHEMICAL_CORE.get().toString())
                .parent(new ModelFile.UncheckedModelFile("item/generated"))
                .texture("layer0", ResourceLocation.fromNamespaceAndPath(RollMod.MODID, "item/error_item"));
        getBuilder(ItemRegistry.SUPERSTEEL_GEAR.get().toString())
                .parent(new ModelFile.UncheckedModelFile("item/generated"))
                .texture("layer0", ResourceLocation.fromNamespaceAndPath(RollMod.MODID, "item/error_item"));
        getBuilder(ItemRegistry.SUPER_CIRCUIT.get().toString())
                .parent(new ModelFile.UncheckedModelFile("item/generated"))
                .texture("layer0", ResourceLocation.fromNamespaceAndPath(RollMod.MODID, "item/error_item"));
        getBuilder(ItemRegistry.HERBICIDE.get().toString())
                .parent(new ModelFile.UncheckedModelFile("item/generated"))
                .texture("layer0", ResourceLocation.fromNamespaceAndPath(RollMod.MODID, "item/error_item"));
        //END OF DEV ITEMS

        seedItemModel(ItemRegistry.ICEBERG_MINT_LEAF.get());
        seedItemModel(ItemRegistry.ICEBERG_MINT_SEEDS.get());
        seedItemModel(ItemRegistry.NIKELIA_FLOWERS.get());
        seedItemModel(ItemRegistry.NIKELIA_SEEDS.get());
        seedItemModel(ItemRegistry.STONELIA_FLOWERS.get());
        seedItemModel(ItemRegistry.STONELIA_SEEDS.get());
        seedItemModel(ItemRegistry.RED_BELL_PEPPER_SEEDS.get());
        seedItemModel(ItemRegistry.YELLOW_BELL_PEPPER_SEEDS.get());
        seedItemModel(ItemRegistry.GREEN_BELL_PEPPER_SEEDS.get());
        seedItemModel(ItemRegistry.SULFUR_BERRY_COFFEE_BEANS.get());
        seedItemModel(ItemRegistry.SULFUR_BERRY_COFFEE_SEEDS.get());
        seedItemModel(ItemRegistry.FLUORITE_PINEAPPLE.get());
        seedItemModel(ItemRegistry.FLUORITE_PINEAPPLE_SEEDS.get());
        seedItemModel(ItemRegistry.HOPS_LEAF.get());
        seedItemModel(ItemRegistry.HOPS_SEEDS.get());
        seedItemModel(ItemRegistry.RUTILE_BELL_PEPPER.get());
        seedItemModel(ItemRegistry.RUTILE_BELL_PEPPER_SEEDS.get());
        seedItemModel(ItemRegistry.COFFEE_BEANS.get());
        seedItemModel(ItemRegistry.COFFEE_SEEDS.get());
        seedItemModel(ItemRegistry.MAGNETITE_SPINACH.get());
        seedItemModel(ItemRegistry.MAGNETITE_SPINACH_SEEDS.get());

        // generates seed JSON: assets/roll_mod/models/seed/iceberg_mint.json
        // and 8 crop stage JSONs: assets/roll_mod/models/crop/iceberg_mint_stage0.json to _stage7.json
        generateAgricraftPlantModels("iceberg_mint", 4, AgricraftCropModel.CROP_CROSS);

        generateAgricraftPlantModels("sulfur_berry", 4, AgricraftCropModel.CROP_CROSS);
        generateAgricraftPlantModels("latex_dandelion", 6, AgricraftCropModel.CROP_HASH);
        generateAgricraftPlantModels("nikelia", 4, AgricraftCropModel.CROP_HASH);
        generateAgricraftPlantModels("stonelia", 4, AgricraftCropModel.CROP_CROSS);

        generateAgricraftPlantModels("wild_bell_pepper", 8, AgricraftCropModel.CROP_CROSS);
        generateAgricraftPlantModels("red_bell_pepper", 8, AgricraftCropModel.CROP_CROSS);
        generateAgricraftPlantModels("yellow_bell_pepper", 8, AgricraftCropModel.CROP_CROSS);
        generateAgricraftPlantModels("green_bell_pepper", 8, AgricraftCropModel.CROP_CROSS);
        // These peppers share two seed textures: the pale ones item/crop_textures/light_bell_pepper_seeds,
        // the dark ones dark_bell_pepper_seeds. Red, yellow and green have their own (all three alike).
        generatePepperModels("wild_pale_bell_pepper", "light_bell_pepper_seeds");
        generatePepperModels("wild_dark_bell_pepper", "dark_bell_pepper_seeds");
        generatePepperModels("orange_bell_pepper", "light_bell_pepper_seeds");
        generatePepperModels("white_bell_pepper", "light_bell_pepper_seeds");
        generatePepperModels("pink_bell_pepper", "light_bell_pepper_seeds");
        generatePepperModels("black_bell_pepper", "dark_bell_pepper_seeds");
        generatePepperModels("purple_bell_pepper", "dark_bell_pepper_seeds");
        generatePepperModels("blue_bell_pepper", "dark_bell_pepper_seeds");

        generateAgricraftPlantModels("sulfur_berry_coffee", 6, AgricraftCropModel.CROP_CROSS);

        generateAgricraftPlantModels("rice", 4, AgricraftCropModel.CROP_CROSS);
        generateAgricraftPlantModels("cabbage", 8, AgricraftCropModel.CROP_CROSS);
        generateAgricraftPlantModels("tomato", 8, AgricraftCropModel.CROP_HASH);

        generateAgricraftPlantModels("rutile_bell_pepper", 8, AgricraftCropModel.CROP_CROSS);

        generateAgricraftPlantModels("coffee", 6, AgricraftCropModel.CROP_CROSS);
        generateAgricraftPlantModels("magnetite_spinach", 4, AgricraftCropModel.CROP_CROSS);

        generateAgricraftPlantModels("fluorite_pineapple", 5, AgricraftCropModel.CROP_CROSS);


        generateAgricraftPlantModels("onion", 4, AgricraftCropModel.CROP_HASH);
        generateAgricraftPlantModels("cotton", 4, AgricraftCropModel.CROP_HASH);

        // Hops uses hand-authored two-texture tall-crop stage models (models/crop/hops_stage*),
        // so it is NOT run through generateAgricraftPlantModels. It still needs its AgriCraft
        // seed model though, otherwise the seed renders as a missing texture.
        generateSeedModel("hops");




    }


    /** A flat item whose texture lives with the other food, in {@code textures/item/food/}. */
    private ItemModelBuilder foodItem(Item item) {
        ResourceLocation id = Objects.requireNonNull(BuiltInRegistries.ITEM.getKey(item));
        return getBuilder(id.toString())
                .parent(new ModelFile.UncheckedModelFile("item/generated"))
                .texture("layer0", ResourceLocation.fromNamespaceAndPath(id.getNamespace(), "item/food/" + id.getPath()));
    }

    //мій апі для створення кропсів, я чуть чуть їбав всі текстури тикати в папку ітемів тому воно тут.
    ItemModelBuilder seedItemModel(Item item) {
        return this.seedItemModel((ResourceLocation) Objects.requireNonNull(BuiltInRegistries.ITEM.getKey(item)));
    }
    ItemModelBuilder seedItemModel(ResourceLocation item){
        return (ItemModelBuilder)((ItemModelBuilder)((ItemModelBuilder)this.getBuilder(item.toString())).parent(new ModelFile.UncheckedModelFile("item/generated"))).texture("layer0", ResourceLocation.fromNamespaceAndPath(item.getNamespace(), "item/crop_textures/" + item.getPath()));
    }

    /**
     * Generates only the AgriCraft seed model (models/seed/&lt;plantName&gt;.json).
     * AgriCraft renders seeds via its own {@code <namespace>:seed/<plant>} model (not the
     * registered item model), so every plant needs this. Use this directly for plants whose
     * crop-stage models are authored by hand (e.g. tall/two-texture crops like hops) and thus
     * skip {@link #generateAgricraftPlantModels}.
     */
    public void generateSeedModel(String plantName) {
        this.getBuilder("seed/" + plantName)
                .parent(new ModelFile.UncheckedModelFile("item/generated"))
                .texture("layer0", ResourceLocation.fromNamespaceAndPath(RollMod.MODID, "item/crop_textures/" + plantName + "_seeds"));
    }

    /**
     * A bell pepper whose seeds wear a shared texture (item/crop_textures/<seedTexture>): its seed item model,
     * its AgriCraft seed model and its 8 crop stages.
     */
    private void generatePepperModels(String plantName, String seedTexture) {
        ResourceLocation texture = ResourceLocation.fromNamespaceAndPath(RollMod.MODID, "item/crop_textures/" + seedTexture);
        this.getBuilder(plantName + "_seeds")
                .parent(new ModelFile.UncheckedModelFile("item/generated"))
                .texture("layer0", texture);
        this.getBuilder("seed/" + plantName)
                .parent(new ModelFile.UncheckedModelFile("item/generated"))
                .texture("layer0", texture);
        generateCropStageModels(plantName, 8, AgricraftCropModel.CROP_CROSS);
    }

    public void generateAgricraftPlantModels(String plantName, int numTextures, AgricraftCropModel cropModel) {
        if (numTextures < 1 || numTextures > 8) {
            throw new IllegalArgumentException("numTextures must be between 1 and 8 inclusive");
        }

        // 1. Generate the seed model (e.g. models/seed/iceberg_mint.json)
        generateSeedModel(plantName);

        // 2. Generate 8 crop stages (0 through 7)
        generateCropStageModels(plantName, numTextures, cropModel);
    }

    /** Generates only the 8 crop stage models (models/crop/&lt;plantName&gt;_stage0..7.json), no seed model. */
    public void generateCropStageModels(String plantName, int numTextures, AgricraftCropModel cropModel) {
        if (numTextures < 1 || numTextures > 8) {
            throw new IllegalArgumentException("numTextures must be between 1 and 8 inclusive");
        }

        for (int stage = 0; stage < 8; stage++) {
            // Equally divide the 8 stages among the available textures:
            // e.g. if numTextures = 4, stage 0,1 -> texture 0; stage 2,3 -> texture 1, etc.
            int textureIndex = (stage * numTextures) / 8;

            this.getBuilder("crop/" + plantName + "_stage" + stage)
                    .parent(new ModelFile.UncheckedModelFile("agricraft:crop/" + cropModel.modelId()))
                    .texture("crop", ResourceLocation.fromNamespaceAndPath(RollMod.MODID, "block/crops/" + plantName + "_stage" + textureIndex));
        }
    }

    private ItemModelBuilder rollToolItemModel(Item item) {
        ResourceLocation itemId = BuiltInRegistries.ITEM.getKey(item);

        return withExistingParent(itemId.getPath(), mcLoc("item/handheld"))
                .texture(
                        "layer0",
                        modLoc("item/tool/normal/" + itemId.getPath())
                );
    }

    // Flat item/generated model whose texture sits directly in item/tool.
    private ItemModelBuilder toolTextureItem(Item item) {
        ResourceLocation itemId = BuiltInRegistries.ITEM.getKey(item);

        return withExistingParent(itemId.getPath(), mcLoc("item/generated"))
                .texture("layer0", modLoc("item/tool/" + itemId.getPath()));
    }

    private ItemModelBuilder drillModuleItem(Item item) {
        ResourceLocation itemId = BuiltInRegistries.ITEM.getKey(item);

        return withExistingParent(itemId.getPath(), mcLoc("item/generated"))
                .texture("layer0", modLoc("item/tool/modules/" + itemId.getPath()));
    }

    /**
     * Adds the {@code roll_mod:hidden} override: the client's "show new items" option turned off
     * swaps the model for the "no texture yet" placeholder, live. See {@code NewItemVisibility}.
     */
    private ItemModelBuilder hideable(ItemModelBuilder builder) {
        return builder.override()
                .predicate(modLoc("hidden"), 1.0F)
                .model(getExistingFile(modLoc(NewItemVisibility.PLACEHOLDER_MODEL)))
                .end();
    }

    /**
     * {@link #basicItem} for an item whose PNG has not been drawn yet: the texture is registered
     * as generated first so the existing-file check does not fail the whole run. The same
     * workaround {@code SolarPanelBlockStateProvider.trackTexture} uses.
     */
    private ItemModelBuilder pendingTextureItem(Item item) {
        ResourceLocation itemId = BuiltInRegistries.ITEM.getKey(item);
        existingFileHelper.trackGenerated(
                modLoc("item/" + itemId.getPath()),
                net.minecraft.server.packs.PackType.CLIENT_RESOURCES, ".png", "textures");
        return basicItem(item);
    }

}
