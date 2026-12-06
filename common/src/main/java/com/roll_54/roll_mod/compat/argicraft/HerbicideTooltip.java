package com.roll_54.roll_mod.compat.argicraft;

import com.roll_54.roll_mod.RollMod;
import com.roll_54.roll_mod.items.HerbicideItem;
import com.roll_54.roll_mod.registry.TagRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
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
        event.getToolTip().add(Component.translatable("tooltip.roll_mod.herbicide.ceiling",
                CropBreedingSettings.CEILING_HERBICIDE, CropBreedingSettings.HERBICIDE_GATE)
                .withStyle(ChatFormatting.DARK_GREEN));
    }
}
