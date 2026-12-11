package com.roll_54.roll_mod.compat.argicraft;

import com.roll_54.roll_mod.RollMod;
import com.roll_54.roll_mod.items.HerbicideItem;
import com.roll_54.roll_mod.registry.TagRegistry;
import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.component.ItemLore;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/**
 * Every herbicide, item or liquid bucket, says what it is for besides weeds: herbicide on both parents lets bred crops
 * reach {@link CropBreedingSettings#CEILING_HERBICIDE} (10) in every stat (§11.7 of the crops wiki).
 */
@EventBusSubscriber(modid = RollMod.MODID, value = Dist.CLIENT)
public final class HerbicideTooltip {

    private HerbicideTooltip() {}

    @SubscribeEvent
    public static void onTooltip(ItemTooltipEvent event) {
        Item item = event.getItemStack().getItem();
        boolean herbicide = item instanceof HerbicideItem
                || (item instanceof BucketItem bucket && bucket.content.is(TagRegistry.HERBICIDE_FLUIDS));
        if (!herbicide) return;
        // Right under the item's own description (its name, then its lore lines), not at the end of the tooltip where
        // the mod name and every other mod's lines already are. The ceiling note shows only while Shift is held.
        List<Component> tooltip = event.getToolTip();
        ItemLore lore = event.getItemStack().get(DataComponents.LORE);
        int at = Math.min(tooltip.size(), 1 + (lore == null ? 0 : lore.lines().size()));
        tooltip.add(at, Screen.hasShiftDown()
                ? Component.translatable("tooltip.roll_mod.herbicide.ceiling",
                        CropBreedingSettings.CEILING_HERBICIDE, CropBreedingSettings.HERBICIDE_GATE)
                        .withStyle(ChatFormatting.DARK_GREEN)
                : Component.translatable("tooltip.roll_mod.general_press_shift"));
    }
}
