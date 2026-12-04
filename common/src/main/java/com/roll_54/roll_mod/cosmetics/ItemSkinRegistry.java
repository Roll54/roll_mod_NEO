package com.roll_54.roll_mod.cosmetics;

import com.roll_54.roll_mod.RollMod;
import com.roll_54.roll_mod.registry.ItemRegistry;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Every cosmetic skin the mod knows about, keyed by id.
 *
 * <p>Definitions are declared here in Java rather than loaded from a datapack: at runtime both
 * resolve to the same record, and JSON would only add a reload listener, a sync packet and a
 * decode step. {@link ItemSkinDefinition#CODEC} exists so that decision can be revisited without
 * the renderer noticing.
 *
 * <p>{@link #bootstrap()} runs at common setup rather than in a static initialiser, because the
 * definitions dereference {@link ItemRegistry} holders and those are only safe to resolve once
 * registration has finished. Afterwards the maps are never mutated, which is what makes them safe
 * to read from the render thread.
 */
public final class ItemSkinRegistry {
    private ItemSkinRegistry() {}

    /**
     * The murasama blade, the mod's first player-level skin. It is a {@link SkinCategory#SWORD}
     * skin, but is explicitly allowed on the meteorite metal blockogriz — a paxel, and therefore a
     * {@link SkinCategory#PICKAXE} — which is the case the whole feature was asked for.
     */
    public static final ResourceLocation MURASAMA = RollMod.id("murasama");

    /** The nanoaxe, the first {@link SkinCategory#AXE} skin. Converted from nanowaraxe.bbmodel. */
    public static final ResourceLocation NANOAXE = RollMod.id("nanoaxe");
    /** "Гілка": one Blockbench model (models/skin/gilka.json, textures/item/skin/gilka.png) for a sword, an axe and a pickaxe. */
    public static final ResourceLocation GILKA_SWORD = RollMod.id("gilka_sword");
    public static final ResourceLocation GILKA_AXE = RollMod.id("gilka_axe");
    public static final ResourceLocation GILKA_PICKAXE = RollMod.id("gilka_pickaxe");

    /** Helmet skins, drawn by GeckoLib. (The hazmat hood skin was removed.) */
    public static final ResourceLocation CLOWN_HAT = RollMod.id("clown_hat");
    public static final ResourceLocation PICKELHAUBE = RollMod.id("pickelhaube");

    private static final Map<ResourceLocation, ItemSkinDefinition> BY_ID = new LinkedHashMap<>();
    private static volatile boolean bootstrapped;

    /** Called once from {@code RollMod#onCommonSetup}. Idempotent. */
    public static synchronized void bootstrap() {
        if (bootstrapped) {
            return;
        }

        // models/tool/murasama_on.json — the model already wired into the nano saber's overrides.
        // It carries a full display block and an animated murasama_on.png.mcmeta, so it renders
        // correctly in every perspective with no extra work. Note the id has no "item/" prefix:
        // side-loaded standalone models resolve straight under models/.
        register(new ItemSkinDefinition(
                MURASAMA,
                SkinCategory.SWORD,
                SkinKind.ITEM_MODEL,
                RollMod.id("tool/murasama_on"),
                Optional.empty(),
                Set.of(ItemRegistry.METEORITE_METAL_BLOCKOGRIZ.get())
        ));

        // models/skin/nanoaxe.json — converted from blockbench/WIP/nanowaraxe.bbmodel. Three
        // textures, two of them 9-frame animation strips with their own .png.mcmeta, and a full
        // display block, so it needs no override entry to sit correctly in every perspective.
        register(new ItemSkinDefinition(
                NANOAXE,
                SkinCategory.AXE,
                SkinKind.ITEM_MODEL,
                RollMod.id("skin/nanoaxe"),
                Optional.empty(),
                Set.of()
        ));

        // models/skin/gilka.json — from gilkashade.json (Blockbench), one model with its own display block, worn by
        // swords, axes and pickaxes alike.
        register(new ItemSkinDefinition(GILKA_SWORD, SkinCategory.SWORD, SkinKind.ITEM_MODEL,
                RollMod.id("skin/gilka"), Optional.empty(), Set.of()));
        register(new ItemSkinDefinition(GILKA_AXE, SkinCategory.AXE, SkinKind.ITEM_MODEL,
                RollMod.id("skin/gilka"), Optional.empty(), Set.of()));
        register(new ItemSkinDefinition(GILKA_PICKAXE, SkinCategory.PICKAXE, SkinKind.ITEM_MODEL,
                RollMod.id("skin/gilka"), Optional.empty(), Set.of()));

        // Helmet skins take a geo model and a texture, both as full resource paths, because that is
        // what GeoModel hands back verbatim. Nothing here is a new asset — they are the armour
        // models the mod already renders, made wearable on any helmet.
        register(new ItemSkinDefinition(
                CLOWN_HAT,
                SkinCategory.HELMET,
                SkinKind.GEO_ARMOR,
                RollMod.id("geo/clown_hat.geo.json"),
                Optional.of(RollMod.id("textures/armor/clown_hat.png")),
                Set.of()
        ));
        // geo/pickelhaube.geo.json — converted from the Blockbench item model models/item/pickelhaube.json, placed on
        // the head exactly as that model's own "head" display puts it; its texture is the model's own.
        register(new ItemSkinDefinition(
                PICKELHAUBE,
                SkinCategory.HELMET,
                SkinKind.GEO_ARMOR,
                RollMod.id("geo/pickelhaube.geo.json"),
                Optional.of(RollMod.id("textures/armor/pickelhaube.png")),
                Set.of()
        ));

        registerPride();
        assignRarities();

        bootstrapped = true;
    }

    /** The pride flags the pride skins come in (textures/item/skin/pride/&lt;flag&gt;/). */
    public static final List<String> PRIDE_FLAGS = List.of("pride", "gay", "lesbian", "bi", "pan", "trans", "enby",
            "ace", "aro", "aroace", "agender", "demiboy", "demigirl", "demi_r", "demi_s", "genderfluid", "genderqueer",
            "grey_r", "grey_s", "greyrose", "intersex", "poly");

    /**
     * Six skins per pride flag, each drawn for one kind of tool and fitting only that kind: a sword (plain swords, not
     * sabers), a pickaxe (not drills), an axe, a saber (LV–EV sabers, EV's lit blade), the IV saber (its own model)
     * a drill (LV–EV) and the IV drill (its own model, on the IV saber's flag texture, which it shares). Models in models/skin/pride/&lt;flag&gt;/, ids
     * {@code pride_<flag>_<tool>}.
     */
    private static void registerPride() {
        Set<Item> sabers = Set.of(ItemRegistry.LV_MODULAR_SABER.get(), ItemRegistry.MV_MODULAR_SABER.get(),
                ItemRegistry.HV_MODULAR_SABER.get(), ItemRegistry.EV_MODULAR_SABER.get());
        Set<Item> ivSaber = Set.of(ItemRegistry.IV_MODULAR_SABER.get());
        Set<Item> allSabers = new java.util.HashSet<>(sabers);
        allSabers.addAll(ivSaber);
        Set<Item> drills = Set.of(ItemRegistry.LV_MODULAR_DRILL.get(), ItemRegistry.MV_MODULAR_DRILL.get(),
                ItemRegistry.HV_MODULAR_DRILL.get(), ItemRegistry.EV_MODULAR_DRILL.get());
        Set<Item> allDrills = new java.util.HashSet<>(drills);
        allDrills.add(ItemRegistry.IV_MODULAR_DRILL.get());
        for (String flag : PRIDE_FLAGS) {
            pride(flag, "sword", SkinCategory.SWORD, Set.of(), allSabers);
            pride(flag, "saber", SkinCategory.SWORD, sabers, Set.of());
            pride(flag, "iv_saber", SkinCategory.SWORD, ivSaber, Set.of());
            pride(flag, "pickaxe", SkinCategory.PICKAXE, Set.of(), allDrills);
            pride(flag, "drill", SkinCategory.PICKAXE, drills, Set.of());
            pride(flag, "iv_drill", SkinCategory.PICKAXE, Set.of(ItemRegistry.IV_MODULAR_DRILL.get()), Set.of());
            pride(flag, "axe", SkinCategory.AXE, Set.of(), Set.of());
        }
    }

    private static void pride(String flag, String tool, SkinCategory category, Set<Item> onlyOn, Set<Item> notOn) {
        register(new ItemSkinDefinition(RollMod.id("pride_" + flag + "_" + tool), category, SkinKind.ITEM_MODEL,
                RollMod.id("skin/pride/" + flag + "/" + tool), Optional.empty(), Set.of(), Set.copyOf(onlyOn),
                Set.copyOf(notOn)));
    }

    private static final Map<ResourceLocation, SkinRarity> RARITY = new java.util.HashMap<>();

    /** A skin's rarity; one never given is common. */
    public static SkinRarity rarity(ItemSkinDefinition skin) {
        return RARITY.getOrDefault(skin.skinId(), SkinRarity.COMMON);
    }

    /**
     * Who is how rare: the pride skins common, their IV saber and IV drill uncommon, and the rainbow ("pride") flag
     * rare throughout; the pickelhaube rare; the nanoaxe epic; the clown hat and murasama legendary.
     */
    private static void assignRarities() {
        for (ResourceLocation id : BY_ID.keySet()) {
            String path = id.getPath();
            SkinRarity rarity;
            if (path.startsWith("pride_pride_")) rarity = SkinRarity.RARE;
            else if (path.startsWith("pride_") && (path.endsWith("_iv_saber") || path.endsWith("_iv_drill"))) rarity = SkinRarity.UNCOMMON;
            else if (path.startsWith("pride_")) rarity = SkinRarity.COMMON;
            else if (id.equals(PICKELHAUBE)) rarity = SkinRarity.RARE;
            else if (id.equals(NANOAXE)) rarity = SkinRarity.EPIC;
            else if (id.equals(CLOWN_HAT) || id.equals(MURASAMA)) rarity = SkinRarity.LEGENDARY;
            else rarity = SkinRarity.COMMON;
            RARITY.put(id, rarity);
        }
    }

    private static void register(ItemSkinDefinition definition) {
        ItemSkinDefinition previous = BY_ID.put(definition.skinId(), definition);
        if (previous != null) {
            throw new IllegalStateException("Duplicate item skin id " + definition.skinId());
        }
    }

    @Nullable
    public static ItemSkinDefinition get(ResourceLocation skinId) {
        return BY_ID.get(skinId);
    }

    public static Collection<ItemSkinDefinition> all() {
        return BY_ID.values();
    }

    /**
     * Whether {@code skin} may render on {@code item}: the item resolves to the skin's own slot, or
     * the skin names it as an exception.
     *
     * <p>The exception list is what keeps Murasama — a {@link SkinCategory#SWORD} skin — on the
     * meteorite Blockogriz, which resolves to {@link SkinCategory#PICKAXE} under the paxel rule.
     * That pairing is the case the whole feature was originally asked for.
     */
    public static boolean canApply(ItemSkinDefinition skin, Item item) {
        if (skin.alsoAllowed().contains(item)) return true;
        if (skin.category() != SkinCategory.of(item)) return false;
        if (!skin.onlyOn().isEmpty() && !skin.onlyOn().contains(item)) return false;
        return !skin.notOn().contains(item);
    }

    /**
     * The skin to draw on {@code item} given a player's chosen slots, or {@code null} for none.
     *
     * <p>Two steps, because a slot lookup alone would drop the {@code alsoAllowed} exceptions: the
     * item's own slot first, then a scan for a chosen skin that names this item explicitly. The scan
     * is over at most one entry per slot, so it stays cheap enough for the render path.
     */
    @Nullable
    public static ResourceLocation resolveActive(Map<SkinCategory, ResourceLocation> active, Item item) {
        if (active.isEmpty()) {
            return null;
        }
        SkinCategory category = SkinCategory.of(item);
        if (category != null) {
            ResourceLocation direct = active.get(category);
            // The slot's skin only where it fits: a saber skin chosen for the sword slot leaves plain swords bare.
            ItemSkinDefinition skin = direct == null ? null : BY_ID.get(direct);
            if (skin != null && canApply(skin, item)) {
                return direct;
            }
        }
        for (ResourceLocation skinId : active.values()) {
            ItemSkinDefinition skin = BY_ID.get(skinId);
            if (skin != null && skin.alsoAllowed().contains(item)) {
                return skinId;
            }
        }
        return null;
    }

    /** Every skin that may legally be applied to {@code item}. Used by the hub to build its list. */
    public static List<ItemSkinDefinition> applicableTo(Item item) {
        return BY_ID.values().stream().filter(skin -> canApply(skin, item)).toList();
    }
}
