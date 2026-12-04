package com.roll_54.roll_mod_client.compat.tei;

import com.roll_54.roll_mod.RollMod;
import com.roll_54.roll_mod.data.datagen.ore.OreDefinition;
import com.roll_54.roll_mod.data.datagen.ore.OreDefinitions;
import com.roll_54.roll_mod.data.datagen.ore.OreTextureTemplates.BlockSubLayer;
import com.roll_54.roll_mod.data.datagen.ore.OreTextureTemplates.StoneVariant;
import com.roll_54.roll_mod.registry.GeneratedOreRegistry;
import com.roll_54.roll_mod_client.RollModClient;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * One TEI item-list group per roll_mod ore material ({@link OreDefinitions}): "Стибніт" folds every stibnite ore
 * block (each rock layer and rock variant), its ore samples, the raw ore and its block, and the crushed, refined,
 * purified ore and the dusts into one stack. The members are exactly what {@code GeneratedOreRegistry} registers for
 * the material, so a material named inside another one (magnetite, vanadium magnetite) never takes the other's items.
 * The name is the material's own translation ({@code material.roll_mod.<id>}, from the ore datagen).
 */
@EventBusSubscriber(modid = RollModClient.MODID, value = Dist.CLIENT)
public final class TeiOreGroups {

    private TeiOreGroups() {}

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        if (!ModList.get().isLoaded("tei")) return;
        event.enqueueWork(Tei::register);
    }

    /** The registry paths of everything {@code GeneratedOreRegistry.registerOreSet} makes for {@code def}. */
    static List<String> memberIds(OreDefinition def) {
        String id = def.id();
        List<String> ids = new ArrayList<>();
        for (BlockSubLayer base : def.bases()) {
            ids.add(base.id() + "_" + id);
            ids.add(GeneratedOreRegistry.oreSampleId(base, id));
        }
        for (StoneVariant variant : def.variants()) ids.add(def.variantBlockId(variant));
        ids.add("raw_" + id + "_block");
        ids.add("raw_" + id);
        ids.add(id + "_dust");
        ids.add("crushed_" + id + "_ore");
        ids.add("refined_" + id + "_ore");
        ids.add("purified_" + id + "_ore");
        ids.add("pure_" + id + "_dust");
        ids.add("impure_" + id + "_dust");
        return ids;
    }

    /** Kept out of the outer class so it loads without TEI. */
    private static final class Tei {
        /** Each material's items, built once the registries are frozen (the first time TEI asks). */
        private static List<Entry> entries;

        private record Entry(OreDefinition def, Set<Item> items, Item icon) {}

        static void register() {
            dev.lorp.tei.client.TeiGroups.addProvider(out -> {
                for (Entry e : entries()) {
                    Set<Item> items = e.items();
                    Item icon = e.icon();
                    out.add(new dev.lorp.tei.client.TeiGroups.Group(
                            RollMod.id("ore/" + e.def().id()),
                            Component.translatable("material.roll_mod." + e.def().id()),
                            (ItemStack s) -> items.contains(s.getItem()),
                            icon == null ? null : (ItemStack s) -> s.getItem() == icon));
                }
            });
        }

        private static synchronized List<Entry> entries() {
            if (entries == null) {
                List<Entry> list = new ArrayList<>();
                for (OreDefinition def : OreDefinitions.ORE_DEFINITIONS) {
                    Set<Item> items = new it.unimi.dsi.fastutil.objects.ReferenceOpenHashSet<>();
                    for (String path : memberIds(def)) item(path).ifPresent(items::add);
                    if (items.isEmpty()) continue;
                    list.add(new Entry(def, items, item("raw_" + def.id()).orElse(null)));
                }
                entries = List.copyOf(list);
            }
            return entries;
        }

        private static Optional<Item> item(String path) {
            return BuiltInRegistries.ITEM.getOptional(RollMod.id(path));
        }
    }
}
