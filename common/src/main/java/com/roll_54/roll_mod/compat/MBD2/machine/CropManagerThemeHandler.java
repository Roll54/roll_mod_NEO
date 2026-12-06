package com.roll_54.roll_mod.compat.MBD2.machine;

import com.lowdragmc.lowdraglib2.gui.ui.UI;
import com.lowdragmc.mbd2.common.machine.definition.config.event.MachineUIEvent;
import com.roll_54.roll_mod.RollMod;
import com.roll_54.roll_mod.minestar.theme.RollUi;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;

/**
 * Puts every Crop Manager tier's screen in the player's hub theme, like the mod's other screens.
 *
 * <p>MBD2 builds a machine screen from the definition's {@link com.lowdragmc.lowdraglib2.gui.ui.UITemplate},
 * whose stylesheets are fixed when the template is built — at mod construction, long before any
 * player exists. {@link MachineUIEvent} is the one point where the built UI and the player are both
 * known, so the template's sheets are swapped for the theme's here. The element tree is kept as-is:
 * MBD2 has already bound it to the machine by then.
 *
 * <p>Client copy only, as in {@link RollUi}: the server's copy is never drawn.
 */
@EventBusSubscriber(modid = RollMod.MODID)
public final class CropManagerThemeHandler {

    private CropManagerThemeHandler() {}

    private static final net.minecraft.resources.ResourceLocation MI_BACKGROUND = net.minecraft.resources.ResourceLocation
            .fromNamespaceAndPath("modern_industrialization", "textures/gui/container/background.png");
    private static final net.minecraft.resources.ResourceLocation MI_ATLAS = net.minecraft.resources.ResourceLocation
            .fromNamespaceAndPath("modern_industrialization", "textures/gui/container/slot_atlas.png");

    /** MI's window (its 176x166 background, stretched by its 4px frame) and MI's item slot on every slot. */
    private static void miLook(com.lowdragmc.lowdraglib2.gui.ui.UIElement root) {
        var window = com.lowdragmc.lowdraglib2.gui.texture.SpriteTexture.of(MI_BACKGROUND)
                .setSprite(0, 0, 176, 166).setBorder(4);
        root.style(style -> style.background(window));
        root.select(".panel_bg").forEach(panel -> panel.style(style -> style.background(window)));
        var slot = com.lowdragmc.lowdraglib2.gui.texture.SpriteTexture.of(MI_ATLAS).setSprite(0, 0, 18, 18);
        root.select("*", com.lowdragmc.lowdraglib2.gui.ui.elements.ItemSlot.class)
                .forEach(item -> item.style(style -> style.background(slot)));
    }

    @SubscribeEvent
    public static void onMachineUI(MachineUIEvent event) {
        UI ui = event.getUi();
        if (ui == null || !event.getPlayer().level().isClientSide()) return;
        if (!RollMBD2Machines.isCropManager(event.getMachine().getDefinition().id())) return;
        // Again on the built tree: the template is copied for each screen, and a slot's style may not come with it.
        CropManagerUI.GHOSTS.forEach((id, image) -> ui.rootElement.selectId(id,
                com.lowdragmc.lowdraglib2.gui.ui.elements.ItemSlot.class).forEach(slot -> CropManagerUI.ghost(slot, image)));
        // MI's look rather than the hub theme: the vanilla-style sheet, MI's window and slot art.
        miLook(ui.rootElement);
        event.setUi(UI.of(ui.rootElement, java.util.List.of(
                com.lowdragmc.lowdraglib2.gui.ui.style.StylesheetManager.INSTANCE.getStylesheetSafe(
                        com.lowdragmc.lowdraglib2.gui.ui.style.StylesheetManager.MC_MERGED)), ui.dynamicSize));
    }
}
