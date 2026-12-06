package com.roll_54.roll_mod.compat.MBD2.greenhouse;

import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.UITemplate;
import com.lowdragmc.lowdraglib2.gui.ui.elements.FluidSlot;
import com.lowdragmc.lowdraglib2.gui.ui.elements.ItemSlot;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Label;
import com.lowdragmc.lowdraglib2.gui.ui.style.StylesheetManager;
import com.lowdragmc.mbd2.common.trait.IUIProviderTrait;
import com.lowdragmc.mbd2.common.trait.fluid.FluidTankCapabilityTraitDefinition;
import com.lowdragmc.mbd2.common.trait.item.ItemSlotCapabilityTraitDefinition;
import com.roll_54.roll_mod.economy.vendingblock.gui.VendorUIHelper;

/**
 * The EV Greenhouse controller's screen. MBD2 opens it only while the structure is formed
 * ({@code showUIOnlyFormed}).
 *
 * <pre>
 *   +----------------------------------------------+
 *   |  <machine name>                              |
 *   |  [SEED]          [OUT][OUT]                  |
 *   |         ====>    [OUT][OUT]                  |
 *   |  [SOIL]          [== NPK ==]                 |
 *   |  status                                      |
 *   |  stage n / m                                 |
 *   |  EU/t                                        |
 *   |  upgrades                                    |
 *   |  [ player inventory + hotbar ]               |
 *   +----------------------------------------------+
 * </pre>
 *
 * <p>Bound by id afterwards, as {@code CropManagerUI} explains: slots and the tank by MBD2's binders
 * ({@code ui:<trait>_<n>}, the tank's tooltip shows its amount), the rest by
 * {@link GrowerTraitDefinition#initTraitUI}.
 */
public final class GreenhouseUI {

    public static final int PANEL_WIDTH = 176;
    public static final int PANEL_HEIGHT = 216;

    private static final int SLOT = VendorUIHelper.SLOT_SIZE;
    private static final int GAP = 4;
    private static final int TOP = 20;

    /** Left column: seed over soil. */
    private static final int INPUT_X = 8;
    private static final int SEED_Y = TOP;
    private static final int SOIL_Y = SEED_Y + SLOT + GAP;
    /** The arrow, centred on the input column, 6px clear of the slots either side. */
    private static final int ARROW_X = INPUT_X + SLOT + 6;
    private static final int ARROW_Y = TOP + (2 * SLOT + GAP - GreenhouseArrowTexture.HEIGHT) / 2;
    /** 2×2 output grid, and the NPK gauge under it, as wide as the grid. */
    private static final int OUTPUT_X = ARROW_X + GreenhouseArrowTexture.WIDTH + 6;
    private static final int OUTPUT_Y = TOP;
    private static final int TANK_Y = OUTPUT_Y + 2 * SLOT + GAP;
    private static final int TANK_HEIGHT = 14;
    /** Status lines in a fixed block across the panel under the slots and the gauge, 8px from its edges. */
    private static final int INFO_X = 8;
    private static final int INFO_Y = TANK_Y + TANK_HEIGHT + 6;
    private static final int INVENTORY_X = 8;
    private static final int INVENTORY_Y = INFO_Y + GrowerTraitDefinition.HEIGHT + 6;

    public static final String ROOT_ID = "roll_mod_ev_greenhouse";

    private GreenhouseUI() {}

    public static UITemplate template(ItemSlotCapabilityTraitDefinition seed, ItemSlotCapabilityTraitDefinition soil,
                                      ItemSlotCapabilityTraitDefinition output, FluidTankCapabilityTraitDefinition npk,
                                      GrowerTraitDefinition grower) {
        UIElement root = VendorUIHelper.styledPanel(PANEL_WIDTH, PANEL_HEIGHT);
        // Marks the window for recipe viewers (LdlibScreenBounds): TEI lays its item list out around it, not over it.
        root.setId(ROOT_ID);
        root.layout(l -> l.paddingAll(0));

        Label title = new Label();
        title.setText("EV Greenhouse");
        title.setId("ui:machine_name");
        root.addChild(VendorUIHelper.abs(title, 8, 6, 160, 10));

        root.addChild(slot(seed, 0, INPUT_X, SEED_Y));
        root.addChild(slot(soil, 0, INPUT_X, SOIL_Y));

        root.addChild(VendorUIHelper.abs(grower.createProgressArrow(), ARROW_X, ARROW_Y,
                GreenhouseArrowTexture.WIDTH, GreenhouseArrowTexture.HEIGHT));

        for (int i = 0; i < GreenhouseMachines.OUTPUT_SLOTS; i++) {
            root.addChild(slot(output, i, OUTPUT_X + (i % 2) * SLOT, OUTPUT_Y + (i / 2) * SLOT));
        }

        FluidSlot tank = new FluidSlot();
        tank.setId(id(npk, 0));
        root.addChild(VendorUIHelper.abs(tank, OUTPUT_X, TANK_Y, 2 * SLOT, TANK_HEIGHT));

        UIElement info = new UIElement();
        grower.createTraitUITemplate(info);
        root.addChild(VendorUIHelper.abs(info, INFO_X, INFO_Y, GrowerTraitDefinition.WIDTH, GrowerTraitDefinition.HEIGHT));

        root.addChild(VendorUIHelper.playerInventory(INVENTORY_X, INVENTORY_Y));
        return UITemplate.of(root, StylesheetManager.MC_MERGED, StylesheetManager.GDP_MERGED);
    }

    private static ItemSlot slot(ItemSlotCapabilityTraitDefinition trait, int index, int x, int y) {
        ItemSlot slot = new ItemSlot();
        slot.setId(id(trait, index));
        return VendorUIHelper.abs(slot, x, y, SLOT, SLOT);
    }

    private static String id(IUIProviderTrait trait, int index) {
        return trait.uiId() + "_" + index;
    }
}
