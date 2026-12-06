package com.roll_54.roll_mod.compat.MBD2.machine;

import com.lowdragmc.lowdraglib2.gui.texture.SpriteTexture;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.UITemplate;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Button;
import com.lowdragmc.lowdraglib2.gui.ui.elements.FluidSlot;
import com.lowdragmc.lowdraglib2.gui.ui.elements.ItemSlot;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Label;
import com.lowdragmc.lowdraglib2.gui.ui.style.StylesheetManager;
import com.lowdragmc.mbd2.common.trait.IUIProviderTrait;
import com.lowdragmc.mbd2.common.trait.fluid.FluidTankCapabilityTraitDefinition;
import com.lowdragmc.mbd2.common.trait.item.ItemSlotCapabilityTraitDefinition;
import com.roll_54.roll_mod.RollMod;
import com.roll_54.roll_mod.compat.MBD2.crops.CropHarvesterTraitDefinition;
import com.roll_54.roll_mod.compat.MBD2.energy.MIEnergyTraitDefinition;
import com.roll_54.roll_mod.economy.vendingblock.gui.VendorUIHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.appliedenergistics.yoga.YogaPositionType;
import org.jetbrains.annotations.Nullable;

/**
 * The Crop Managers' default GUI, built as an LdLib2 element tree. Every tier shares it; tiers that
 * feed crops get extra inputs, and the window widens to fit their tanks.
 *
 * <pre>
 *   +--------------------------------------------------------+
 *   |  <machine name>                                        |
 *   |   [][][][][][]   [HERB]  |H| |N| |M|                   |
 *   |   [][][][][][]           |H| |N| |M|                   |
 *   |   [][][][][][]   [NPK ]  |H| |N| |M|                   |
 *   |  [========  x/y EU  ========]                          |
 *   |  [ player inventory + hotbar ]                         |
 *   +--------------------------------------------------------+
 *   HERB herbicide item, NPK nutrient item (MV, HV); tanks: H liquid herbicide,
 *   N nutrient fluid (MV, HV), M mutagen (HV)
 * </pre>
 *
 * <p>Nothing here binds to a machine. MBD2 does the binding afterwards by <em>id</em>: each trait
 * definition's {@code initTraitUI} re-finds its widgets with {@code selectRegex("^" + uiId() + "_\\d+$")}
 * for slots, or {@code selectId(uiId())} for bars, and {@code MBDMachine.bindMachineUI} picks up
 * {@code ui:machine_name}. That is why the ids are derived from {@link IUIProviderTrait#uiId()} rather
 * than written out — if a layout is later re-authored in the F4 editor it binds the same way.
 */
public final class CropManagerUI {

    /** The id on every Crop Manager tier's root element. */
    public static final String ROOT_ID = "roll_mod_crop_manager";

    /** Whether {@code ui} is a Crop Manager's screen. */
    public static boolean isCropManager(@Nullable com.lowdragmc.lowdraglib2.gui.ui.ModularUI ui) {
        return ui != null && ui.getElementById(ROOT_ID) != null;
    }

    /** The narrowest the window gets; tiers with more tanks are wider. */
    public static final int MIN_PANEL_WIDTH = 176;
    public static final int PANEL_HEIGHT = 190;

    private static final int SLOT = VendorUIHelper.SLOT_SIZE;
    private static final int GRID_COLUMNS = 6;
    private static final int GRID_ROWS = 3;
    private static final int GRID_X = 8;
    /** Under the title bar, which is as tall as MI's 20px buttons in it. */
    private static final int GRID_Y = 26;
    /** Input item slots: herbicide level with the grid's top row, nutrients with its bottom row. */
    private static final int INPUT_X = 122;
    private static final int HERBICIDE_Y = GRID_Y;
    private static final int NUTRIENT_Y = GRID_Y + (GRID_ROWS - 1) * SLOT;
    /** Input tanks, as tall as the grid. */
    private static final int TANK_X = 144;
    private static final int TANK_WIDTH = 14;
    private static final int TANK_GAP = 4;
    private static final int TANK_HEIGHT = GRID_ROWS * SLOT;
    private static final int ENERGY_X = 8;
    private static final int ENERGY_Y = 88;
    /** As wide as the inventory under it (9 slots), so their edges line up. */
    private static final int ENERGY_WIDTH = 9 * SLOT;
    private static final int ENERGY_HEIGHT = 14;
    private static final int INVENTORY_X = 8;
    private static final int INVENTORY_Y = 108;
    private static final int GEAR_SIZE = 16;
    /** An existing 16x16 gear in this mod's assets; nothing new is introduced for it. */
    private static final ResourceLocation GEAR_ICON =
            RollMod.id("textures/gui/hub/teleportation/settings.png");
    private static final int SETTINGS_WIDTH = 104;
    /** Where the switch rows start, under the window's title. */
    private static final int SETTINGS_ROWS_Y = 16;
    /**
     * Sized from the rows rather than hard-coded: at 78 the window was 2px shorter than its four
     * rows, and the themes' rounded frames ate the rest, so the last switch was cut off.
     */
    private static int settingsHeight(CropHarvesterTraitDefinition harvester) {
        return SETTINGS_ROWS_Y + harvester.settingsRowsHeight() + 6;
    }
    /** Above the slots so the panel, which overhangs the main window, is drawn over anything behind it. */
    private static final int SETTINGS_Z = 200;

    private CropManagerUI() {}

    public static UITemplate template(ItemSlotCapabilityTraitDefinition output,
                                     ItemSlotCapabilityTraitDefinition herbicide,
                                     FluidTankCapabilityTraitDefinition herbicideFluid,
                                     @Nullable ItemSlotCapabilityTraitDefinition nutrients,
                                     @Nullable FluidTankCapabilityTraitDefinition nutrientFluid,
                                     @Nullable FluidTankCapabilityTraitDefinition mutagen,
                                     MIEnergyTraitDefinition energy,
                                     CropHarvesterTraitDefinition harvester) {
        int tanks = 1 + (nutrientFluid != null ? 1 : 0) + (mutagen != null ? 1 : 0);
        int panelWidth = Math.max(MIN_PANEL_WIDTH, TANK_X + tanks * (TANK_WIDTH + TANK_GAP) - TANK_GAP + 8);
        // styledPanel, not panel: an inline background would outrank the stylesheet and the gdp
        // plate would never be seen. paddingAll(0) because .panel_bg carries padding-all: 5, and
        // every child below is placed at an absolute pixel coordinate measured without it.
        UIElement root = VendorUIHelper.styledPanel(panelWidth, PANEL_HEIGHT);
        // Marks the screen as a Crop Manager's (HubSidebarButtons takes other mods' buttons off it).
        root.setId(ROOT_ID);
        root.layout(l -> l.paddingAll(0));
        // The settings window hangs off the right edge of the panel; without this it is clipped away.
        root.style(style -> style.overflowVisible(true));

        // Text colours are left to the stylesheet throughout, so the player's theme can set them.
        Label title = new Label();
        // Placeholder: MBD2 writes the tier's own name into ui:machine_name when the screen opens.
        title.setText("Crop Manager");
        title.setId("ui:machine_name");
        int buttonsX = panelWidth - GEAR_SIZE - 4 - 2 * (IO_BUTTON + 2);
        root.addChild(VendorUIHelper.abs(title, 8, 9, buttonsX - 12, 10));

        for (int index = 0; index < GRID_COLUMNS * GRID_ROWS; index++) {
            ItemSlot slot = new ItemSlot();
            slot.setId(slotId(output, index));
            int x = GRID_X + (index % GRID_COLUMNS) * SLOT;
            int y = GRID_Y + (index / GRID_COLUMNS) * SLOT;
            root.addChild(VendorUIHelper.abs(slot, x, y, SLOT, SLOT));
        }

        ItemSlot herbicideSlot = new ItemSlot();
        herbicideSlot.setId(slotId(herbicide, 0));
        // The outline of what goes in, while the slot is empty, as the smithing table shows its templates (drawn on
        // the client when the screen opens, CropManagerThemeHandler).
        GHOSTS.put(slotId(herbicide, 0), HERBICIDE_GHOST);
        root.addChild(VendorUIHelper.abs(herbicideSlot, INPUT_X, HERBICIDE_Y, SLOT, SLOT));
        if (nutrients != null) {
            ItemSlot nutrientSlot = new ItemSlot();
            nutrientSlot.setId(slotId(nutrients, 0));
            GHOSTS.put(slotId(nutrients, 0), NUTRIENT_GHOST);
            root.addChild(VendorUIHelper.abs(nutrientSlot, INPUT_X, NUTRIENT_Y, SLOT, SLOT));
        }

        int tankX = TANK_X;
        for (FluidTankCapabilityTraitDefinition tank : new FluidTankCapabilityTraitDefinition[]{herbicideFluid, nutrientFluid, mutagen}) {
            if (tank == null) {
                continue;
            }
            FluidSlot slot = new FluidSlot();
            slot.setId(slotId(tank, 0));
            root.addChild(VendorUIHelper.abs(slot, tankX, GRID_Y, TANK_WIDTH, TANK_HEIGHT));
            tankX += TANK_WIDTH + TANK_GAP;
        }

        // The energy trait supplies its own bar widget (already carrying id `ui:<name>`), so its
        // initTraitUI keeps working and the "x/y EU" label stays live.
        UIElement energyHolder = new UIElement();
        energy.createTraitUITemplate(energyHolder);
        root.addChild(VendorUIHelper.abs(energyHolder, ENERGY_X, ENERGY_Y, ENERGY_WIDTH, ENERGY_HEIGHT));

        root.addChild(VendorUIHelper.playerInventory(INVENTORY_X, INVENTORY_Y));

        // MI's auto-extract buttons in the title bar, left of the gear: push the output out, pull inputs in, on the
        // side a wrench picked. Each drives a hidden switch, which syncs the setting (CropHarvesterTraitDefinition).
        root.addChild(ioButton(harvester, CropHarvesterTraitDefinition.BUTTON_AUTO_EXTRACT, buttonsX));
        root.addChild(ioButton(harvester, CropHarvesterTraitDefinition.BUTTON_AUTO_INSERT, buttonsX + IO_BUTTON + 2));
        for (String setting : new String[]{CropHarvesterTraitDefinition.SETTING_AUTO_EXTRACT,
                CropHarvesterTraitDefinition.SETTING_AUTO_INSERT}) {
            com.lowdragmc.lowdraglib2.gui.ui.elements.Switch hidden = new com.lowdragmc.lowdraglib2.gui.ui.elements.Switch();
            hidden.setId(harvester.settingId(setting));
            hidden.setDisplay(false);
            root.addChild(VendorUIHelper.abs(hidden, 0, 0, 1, 1));
        }

        root.addChild(settingsPanel(harvester, panelWidth));
        root.addChild(gearButton(harvester, panelWidth));

        // mc first for the controls it styles (gdp defines none of them), gdp last so its panel and
        // border rules win the tie — the order LDLib2's own editor layers this sheet in. Only the
        // fallback: a player's screen has these swapped for their theme (CropManagerThemeHandler).
        return UITemplate.of(root, StylesheetManager.MC_MERGED, StylesheetManager.GDP_MERGED);
    }

    /**
     * The collapsed-by-default settings window. It sits <em>outside</em> the main panel, flush against
     * its right edge, which is why the root needs {@code overflowVisible}.
     *
     * <p>Its contents come from {@link CropHarvesterTraitDefinition#createTraitUITemplate(UIElement)}
     * so the hand-built layout and any editor-generated one stay identical, and so the switch ids
     * match what {@code initTraitUI} binds against.
     */
    private static UIElement settingsPanel(CropHarvesterTraitDefinition harvester, int panelWidth) {
        int height = settingsHeight(harvester);
        UIElement panel = VendorUIHelper.styledPanel(SETTINGS_WIDTH, height);
        panel.setId(harvester.settingId(CropHarvesterTraitDefinition.SETTINGS_PANEL));
        panel.layout(l -> l.positionType(YogaPositionType.ABSOLUTE)
                .left(panelWidth).top(0).width(SETTINGS_WIDTH).height(height)
                .paddingAll(0));
        panel.style(style -> style.zIndex(SETTINGS_Z));
        // Declarative default; initTraitUI forces it collapsed again on the live UI, since a listener
        // cannot be attached here (see gearButton) and the two must not disagree on open state.
        panel.setDisplay(false);

        Label title = new Label();
        title.setText(Component.translatable("gui.roll_mod.crop_manager.settings"));
        panel.addChild(VendorUIHelper.abs(title, 4, 4, SETTINGS_WIDTH - 8, 10));

        UIElement rows = new UIElement();
        rows.layout(l -> l.positionType(YogaPositionType.ABSOLUTE)
                .left(0).top(SETTINGS_ROWS_Y).width(SETTINGS_WIDTH).height(height - SETTINGS_ROWS_Y));
        harvester.createTraitUITemplate(rows);
        panel.addChild(rows);

        return panel;
    }

    /**
     * Gear in the title bar. It carries only an id here — the click is attached later, on the live UI,
     * by {@link CropHarvesterTraitDefinition#initTraitUI}, because this template is serialised to NBT
     * and rebuilt before it is ever shown, which drops any listener set at build time.
     */
    private static final int IO_BUTTON = 20;

    private static Button ioButton(CropHarvesterTraitDefinition harvester, String id, int x) {
        Button button = new Button();
        button.setId(harvester.settingId(id));
        button.noText();
        var texture = CropHarvesterTraitDefinition.ioButtonTexture(false,
                CropHarvesterTraitDefinition.BUTTON_AUTO_INSERT.equals(id));
        button.buttonStyle(style -> style.baseTexture(texture).hoverTexture(texture).pressedTexture(texture));
        return VendorUIHelper.abs(button, x, 3, IO_BUTTON, IO_BUTTON);
    }

    private static Button gearButton(CropHarvesterTraitDefinition harvester, int panelWidth) {
        Button gear = new Button();
        gear.setId(harvester.settingId(CropHarvesterTraitDefinition.SETTINGS_TOGGLE));
        // Just the 16x16 icon: noText() drops the label slot, and pointing all three button states at
        // the same sprite removes the default frame, so the control is the PNG and nothing else.
        gear.noText();
        SpriteTexture icon = SpriteTexture.of(GEAR_ICON);
        gear.buttonStyle(style -> style.baseTexture(icon).hoverTexture(icon).pressedTexture(icon));
        return VendorUIHelper.abs(gear, panelWidth - GEAR_SIZE - 4, 5, GEAR_SIZE, GEAR_SIZE);
    }


    private static final String HERBICIDE_GHOST = "roll_mod:textures/item/herbicide_tier_1.png";
    private static final String NUTRIENT_GHOST = "minecraft:textures/item/bone_meal.png";

    /** The input slots' ghost items by slot id (MBD2's ids, filled as the templates are built): what goes in them. */
    static final java.util.Map<String, String> GHOSTS = new java.util.concurrent.ConcurrentHashMap<>();

    /**
     * Shows the outline of the item texture {@code image} in {@code slot} while nothing is in it, as the smithing
     * table shows its templates. Client only ({@link GhostOutline} builds the outline): applied when the screen opens
     * ({@code CropManagerThemeHandler}).
     */
    static void ghost(ItemSlot slot, String image) {
        slot.slotStyle(style -> style
                .slotOverlay(com.lowdragmc.lowdraglib2.gui.texture.SpriteTexture.of(GhostOutline.of(image)))
                .showSlotOverlayOnlyEmpty(true));
    }

    /** {@code ui:<trait name>_<slot index>} — the id MBD2's item-slot and fluid-tank binders look for. */
    private static String slotId(IUIProviderTrait definition, int index) {
        return definition.uiId() + "_" + index;
    }
}
