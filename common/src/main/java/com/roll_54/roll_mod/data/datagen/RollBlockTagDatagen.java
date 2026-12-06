package com.roll_54.roll_mod.data.datagen;

import com.roll_54.roll_mod.RollMod;
import com.roll_54.roll_mod.data.datagen.ore.OreDefinition;
import com.roll_54.roll_mod.data.datagen.ore.OreDefinitions;
import com.roll_54.roll_mod.data.datagen.ore.OreTextureTemplates.BlockSubLayer;
import com.roll_54.roll_mod.registry.BlockRegistry;
import com.roll_54.roll_mod.registry.GeneratedOreRegistry;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.neoforged.neoforge.common.data.BlockTagsProvider;
import net.neoforged.neoforge.common.data.ExistingFileHelper;
import org.jetbrains.annotations.Nullable;

import java.util.concurrent.CompletableFuture;

import static com.roll_54.roll_mod.registry.TagRegistry.*;

public class RollBlockTagDatagen extends BlockTagsProvider {
    public RollBlockTagDatagen(PackOutput output, CompletableFuture<HolderLookup.Provider> lookupProvider, @Nullable ExistingFileHelper existingFileHelper) {
        super(output, lookupProvider, RollMod.MODID, existingFileHelper);
    }

    /** c:storage_blocks/meteorite_metal. */
    private static final net.minecraft.tags.TagKey<net.minecraft.world.level.block.Block> METEORITE_STORAGE =
            net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.BLOCK,
                    ResourceLocation.fromNamespaceAndPath("c", "storage_blocks/meteorite_metal"));

    @Override
    protected void addTags(HolderLookup.Provider provider) {

        var pickaxeTag = tag(BlockTags.MINEABLE_WITH_PICKAXE);
        var needsStoneTag = tag(BlockTags.NEEDS_STONE_TOOL);

        var commonOreBlocks = tag(ORE_BLOCKS);

        // Modular drills: pickaxe and shovel blocks alike (ModularDrillItem).
        tag(com.roll_54.roll_mod.registry.TagRegistry.MINEABLE_WITH_DRILL)
                .addTag(BlockTags.MINEABLE_WITH_PICKAXE)
                .addTag(BlockTags.MINEABLE_WITH_SHOVEL);

        // The meteorite metal tier's "too weak for" tag: empty, as vanilla's incorrect_for_netherite_tool (it mines
        // everything). Written so the tag exists; a tier naming a missing tag made the game warn on every load.
        tag(com.roll_54.roll_mod.data.ModTags.Blocks.INCORRECT_METEORITE_METAL_TOOL);

        // Machine blocks that should be pickaxe-mineable.
        pickaxeTag.add(
                BlockRegistry.HYDROPONIC_GARDEN_BED.get(),
                BlockRegistry.GRINDING_WHEELS.get());
        needsStoneTag.add(BlockRegistry.HYDROPONIC_GARDEN_BED.get());

        // Module installation table: an iron pickaxe or better.
        pickaxeTag.add(BlockRegistry.MODULE_INSTALLATION_TABLE.get());
        tag(BlockTags.NEEDS_IRON_TOOL).add(BlockRegistry.MODULE_INSTALLATION_TABLE.get());

        // Meteorite metal block: an iron pickaxe or better, a beacon base, and c:storage_blocks.
        pickaxeTag.add(BlockRegistry.METEORITE_METAL_BLOCK.get());
        tag(BlockTags.NEEDS_IRON_TOOL).add(BlockRegistry.METEORITE_METAL_BLOCK.get());
        tag(BlockTags.BEACON_BASE_BLOCKS).add(BlockRegistry.METEORITE_METAL_BLOCK.get());
        tag(net.neoforged.neoforge.common.Tags.Blocks.STORAGE_BLOCKS).addTag(METEORITE_STORAGE);
        tag(METEORITE_STORAGE).add(BlockRegistry.METEORITE_METAL_BLOCK.get());

        // Blast- and wither-proof glass.
        pickaxeTag.add(BlockRegistry.BOROSILICATE_GLASS.get());
        tag(BlockTags.WITHER_IMMUNE).add(BlockRegistry.BOROSILICATE_GLASS.get());

        // The Crop Managers' blocks are created by MBD2 from their machine definitions, not by this
        // mod's DeferredRegister, so there is no DeferredBlock to hand to add(...) -- only their ids.
        for (var tier : com.roll_54.roll_mod.compat.MBD2.machine.RollMBD2Machines.CropManagerTier.values()) {
            pickaxeTag.addOptional(tier.id);
        }

        // Multiblock controllers added via KubeJS (mi_tweaks namespace), referenced by id.
        pickaxeTag.addOptional(ResourceLocation.fromNamespaceAndPath("mi_tweaks", "large_chemical_reactor"));
        pickaxeTag.addOptional(ResourceLocation.fromNamespaceAndPath("mi_tweaks", "maceration_tower"));
        pickaxeTag.addOptional(ResourceLocation.fromNamespaceAndPath("mi_tweaks", "maelstrom"));

        // MI machines registered under roll_mod through Tesseract: the same tags Tesseract gives them.
        for (var machine : com.roll_54.roll_mod.compat.mi.RMMIRegistries.BLOCKS.getEntries()) {
            pickaxeTag.add(machine.get());
            needsStoneTag.add(machine.get());
        }
        // Parallel multiblocks that skip registration where their blocks' mods or recipe types are missing --
        // as in this datagen run, which has no AE2, Extended Crafting or KubeJS -- by id, so the pack still
        // gets them. Optional entries, so a pack without them loads the tags fine.
        for (var spec : com.roll_54.roll_mod.compat.mi.machines.ParallelMultiblocks.ALL) {
            ResourceLocation id = com.roll_54.roll_mod.RollMod.id(spec.id());
            if (net.minecraft.core.registries.BuiltInRegistries.BLOCK.containsKey(id)) continue; // tagged above
            pickaxeTag.addOptional(id);
            needsStoneTag.addOptional(id);
        }

        // Solar panels (all tiers).
        for (var solarPanel : BlockRegistry.SOLAR_PANELS) {
            pickaxeTag.add(solarPanel.get());
        }

        for (OreDefinition def : OreDefinitions.ORE_DEFINITIONS) {
            for (BlockSubLayer base : def.bases()) {

                String blockId = base.id() + "_" + def.id();

                GeneratedOreRegistry.BLOCKS.getEntries().stream()
                        .filter(holder -> holder.getId().getPath().equals(blockId))
                        .findFirst()
                        .ifPresent(blockHolder -> {

                            var block = blockHolder.get();

                            pickaxeTag.add(block);
                            needsStoneTag.add(block);

                            commonOreBlocks.add(block);
                        });

                // Samples are mined like their ore block, but aren't ore blocks themselves.
                String sampleId = GeneratedOreRegistry.oreSampleId(base, def.id());

                GeneratedOreRegistry.BLOCKS.getEntries().stream()
                        .filter(holder -> holder.getId().getPath().equals(sampleId))
                        .findFirst()
                        .ifPresent(blockHolder -> {

                            var block = blockHolder.get();

                            pickaxeTag.add(block);
                            needsStoneTag.add(block);
                        });
            }

            for (var variant : def.variants()) {
                String blockId = def.variantBlockId(variant);
                GeneratedOreRegistry.BLOCKS.getEntries().stream()
                        .filter(holder -> holder.getId().getPath().equals(blockId))
                        .findFirst()
                        .ifPresent(blockHolder -> {
                            var block = blockHolder.get();
                            pickaxeTag.add(block);
                            needsStoneTag.add(block);
                            commonOreBlocks.add(block);
                        });
            }

            // roll_mod:<ore>_ore_in_<layer>: the ore in its layer's rock and in every rock that comes with
            // that layer (hematite_ore_in_stone = stone, granite, diorite and andesite hematite).
            for (BlockSubLayer base : def.bases()) {
                var inLayer = tag(GeneratedOreRegistry.oreInLayerBlockTag(def, base));
                for (String blockId : GeneratedOreRegistry.oreInLayerIds(def, base)) {
                    inLayer.addOptional(RollMod.id(blockId));
                }
            }

            String rawBlockId = "raw_" + def.id() + "_block";
            GeneratedOreRegistry.BLOCKS.getEntries().stream()
                    .filter(holder -> holder.getId().getPath().equals(rawBlockId))
                    .findFirst()
                    .ifPresent(blockHolder -> {
                        var block = blockHolder.get();
                        pickaxeTag.add(block);
                        needsStoneTag.add(block);
                    });
        }
    }
}
