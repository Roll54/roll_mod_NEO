package com.roll_54.roll_mod.minestar.hub.gui;

import com.lowdragmc.lowdraglib2.gui.holder.ModularUIContainerScreen;

/**
 * Whether a screen is the hub, for code that cannot see LdLib (the client module's recipe viewer mixins). Client
 * only: only ever called with a screen in hand.
 */
public final class HubScreens {

    private HubScreens() {}

    public static boolean isHub(Object screen) {
        return screen instanceof ModularUIContainerScreen container && HubUI.isHub(container.getMenu().getModularUI());
    }

    /**
     * Screens the recipe browser stays off: the hub (except its letter composer), the service block's (nothing there to look up) and every Crop
     * Manager tier's (its sidebars kept landing over the window).
     */
    public static boolean hidesRecipeBrowser(Object screen) {
        if (!(screen instanceof ModularUIContainerScreen container)) return false;
        var ui = container.getMenu().getModularUI();
        // The ore scanner fills the screen with its own map and list: a recipe browser only covers them. (The Crop
        // Manager used to be here too; it shows the recipe browser again, its inputs are looked up there.)
        // The hub keeps it only while the moderation tab shows the letter composer: its icon takes an item dragged
        // from the recipe browser.
        return (HubUI.isHub(ui) && !LetterComposer.isShown(ui))
                || com.roll_54.roll_mod.economy.service.gui.ServiceUI.isService(ui)
                || com.roll_54.roll_mod.items.electricItems.orescanner.gui.OreScannerUI.isOreScanner(ui);
    }
}
