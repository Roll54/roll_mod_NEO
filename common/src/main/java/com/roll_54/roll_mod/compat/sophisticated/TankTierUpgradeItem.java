package com.roll_54.roll_mod.compat.sophisticated;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.TooltipFlag;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.p3pp3rf1y.sophisticatedstorage.Config;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.p3pp3rf1y.sophisticatedstorage.block.TankBlock;
import net.p3pp3rf1y.sophisticatedstorage.item.StorageTierUpgradeItem;

import javax.annotation.Nullable;
import java.util.List;
import java.util.Locale;

/**
 * A Sophisticated Storage tier upgrade for tanks only: it upgrades a tank exactly as SS's own upgrade of the same tier
 * would (the whole column at once, one upgrade per tank in it), and does nothing on chests, barrels or shulker
 * boxes. SS's own upgrades, in turn, no longer work on tanks ({@code mixin.StorageTierUpgradeItemMixin}).
 */
public class TankTierUpgradeItem extends StorageTierUpgradeItem {

    public TankTierUpgradeItem(TierUpgrade tier) {
        super(tier);
    }

    /**
     * What it does: which tank it turns into which, and the capacity and upgrade slots before and after, read from
     * Sophisticated Storage's own (server, synced) config so the numbers follow whatever the pack sets.
     */
    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        String[] steps = getTier().name().toLowerCase(Locale.ROOT).split("_to_");
        if (steps.length != 2) return;
        Config.Server.TankConfig from = tank(steps[0]), to = tank(steps[1]);
        tooltip.add(Component.translatable("tooltip.roll_mod.tank_upgrade.tiers", tankName(steps[0]), tankName(steps[1]))
                .withStyle(ChatFormatting.GRAY));
        if (from != null && to != null) {
            tooltip.add(Component.translatable("tooltip.roll_mod.tank_upgrade.capacity",
                    Component.literal(number(value(from.capacity))).withStyle(ChatFormatting.WHITE),
                    Component.literal(number(value(to.capacity))).withStyle(ChatFormatting.AQUA))
                    .withStyle(ChatFormatting.GRAY));
            tooltip.add(Component.translatable("tooltip.roll_mod.tank_upgrade.slots",
                    Component.literal(String.valueOf(value(from.upgradeSlotCount))).withStyle(ChatFormatting.WHITE),
                    Component.literal(String.valueOf(value(to.upgradeSlotCount))).withStyle(ChatFormatting.AQUA))
                    .withStyle(ChatFormatting.GRAY));
        }
        tooltip.add(Component.translatable("tooltip.roll_mod.tank_upgrade.use").withStyle(ChatFormatting.DARK_GRAY));
        tooltip.add(Component.translatable("tooltip.roll_mod.tank_upgrade.tanks_only").withStyle(ChatFormatting.DARK_GRAY));
    }

    /** SS's tank settings for a tier name ({@code basic} is the wood tank). */
    @Nullable
    private static Config.Server.TankConfig tank(String tier) {
        Config.Server server = Config.SERVER;
        if (server == null) return null;
        return switch (tier) {
            case "basic" -> server.woodTank;
            case "copper" -> server.copperTank;
            case "iron" -> server.ironTank;
            case "gold" -> server.goldTank;
            case "diamond" -> server.diamondTank;
            case "netherite" -> server.netheriteTank;
            default -> null;
        };
    }

    /** The tank block's own name, as the pack renames it (bronze, steel, aluminium …). */
    private static Component tankName(String tier) {
        return Component.translatable("block.sophisticatedstorage." + ("basic".equals(tier) ? "" : tier + "_") + "tank")
                .withStyle(ChatFormatting.WHITE);
    }

    /** The config value, or its default while the server config is not loaded yet (a recipe viewer in the menu). */
    private static int value(ModConfigSpec.IntValue value) {
        try {
            return value.get();
        } catch (IllegalStateException e) {
            return value.getDefault();
        }
    }

    /** 128000 as "128 000". */
    private static String number(int value) {
        return String.format(Locale.ROOT, "%,d", value).replace(',', ' ');
    }

    @Override
    public InteractionResult tryUpgradeStorage(ItemStack stack, Level level, BlockPos pos, BlockState state,
                                               @Nullable Player player) {
        if (!(state.getBlock() instanceof TankBlock)) return InteractionResult.PASS;
        return super.tryUpgradeStorage(stack, level, pos, state, player);
    }
}
