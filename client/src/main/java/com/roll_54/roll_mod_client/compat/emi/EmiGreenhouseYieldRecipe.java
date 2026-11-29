package com.roll_54.roll_mod_client.compat.emi;

import com.agricraft.agricraft.api.codecs.AgriProduct;
import com.roll_54.roll_mod.compat.MBD2.greenhouse.GreenhouseGrowth;
import com.roll_54.roll_mod.compat.MBD2.greenhouse.GreenhouseSettings;
import com.roll_54.roll_mod_client.compat.jei.GreenhouseYieldLayout;
import com.roll_54.roll_mod_client.compat.jei.GreenhouseYieldRecipe;
import dev.emi.emi.api.recipe.BasicEmiRecipe;
import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.stack.EmiStack;
import dev.emi.emi.api.widget.SlotWidget;
import dev.emi.emi.api.widget.TextWidget;
import dev.emi.emi.api.widget.WidgetHolder;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.Locale;

/**
 * EMI page of the EV Greenhouse yield; same layout and numbers as
 * {@link com.roll_54.roll_mod_client.compat.jei.GreenhouseYieldCategory}.
 */
public class EmiGreenhouseYieldRecipe extends BasicEmiRecipe {
    private static final int[][] GAIN_GROUPS = GreenhouseYieldRecipe.GAIN_GROUPS;
    private static final int LINE = GreenhouseYieldLayout.LINE;
    private static final int PAD = GreenhouseYieldLayout.PAD;

    private final GreenhouseYieldRecipe recipe;
    private final List<AgriProduct> products;

    public EmiGreenhouseYieldRecipe(GreenhouseYieldRecipe recipe) {
        super(EMIRollModPlugin.EV_GREENHOUSE_YIELD, EMIRollModPlugin.syntheticId("ev_greenhouse_yield", recipe.plantId()),
                GreenhouseYieldLayout.WIDTH, GreenhouseYieldLayout.height());
        this.recipe = recipe;
        this.products = recipe.products().subList(0, Math.min(recipe.products().size(), GreenhouseYieldLayout.maxProducts()));
        inputs.add(EmiStack.of(recipe.seed()));
        for (AgriProduct product : products) {
            // A tag product shows as a cycling list; EMI outputs are single stacks, so the first one
            // stands in for lookups.
            List<EmiStack> stacks = GreenhouseYieldRecipe.stacks(product).stream().map(EmiStack::of).toList();
            if (!stacks.isEmpty()) outputs.add(stacks.get(0));
        }
    }

    @Override
    public boolean supportsRecipeTree() {
        return false;
    }

    @Override
    public void addWidgets(WidgetHolder widgets) {
        widgets.addSlot(inputs.get(0), 4, 3);
        for (int i = 0; i < products.size(); i++) {
            AgriProduct product = products.get(i);
            List<EmiStack> stacks = GreenhouseYieldRecipe.stacks(product).stream().map(EmiStack::of).toList();
            SlotWidget slot = widgets.addSlot(EmiIngredient.of(stacks), GreenhouseYieldLayout.slotX(i), 3).recipeContext(this);
            slot.appendTooltip(Component.translatable("jei.roll_mod.ev_greenhouse_yield.chance",
                    GreenhouseYieldRecipe.percent(product.chance())).withStyle(ChatFormatting.GRAY));
            slot.appendTooltip(Component.translatable("jei.roll_mod.ev_greenhouse_yield.amount",
                    product.min(), product.max()).withStyle(ChatFormatting.GRAY));
            for (int[] group : GAIN_GROUPS) {
                int rolls = GreenhouseGrowth.harvestRolls(group[0]);
                slot.appendTooltip(Component.translatable("jei.roll_mod.ev_greenhouse_yield.per_gain",
                        group[0], group[1], rolls, GreenhouseYieldRecipe.number(GreenhouseYieldRecipe.expected(product, rolls)))
                        .withStyle(ChatFormatting.DARK_GRAY));
            }
        }

        int text = GreenhouseYieldLayout.text(), dim = GreenhouseYieldLayout.dim();
        int y = GreenhouseYieldLayout.TOP;
        for (var line : GreenhouseYieldLayout.wrap(GreenhouseYieldLayout.header())) {
            widgets.addText(line, PAD, y, dim, false);
            y += LINE;
        }
        for (int[] group : GAIN_GROUPS) {
            int rolls = GreenhouseGrowth.harvestRolls(group[0]);
            widgets.addText(Component.literal(GreenhouseYieldLayout.label(group)), PAD, y, text, false);
            for (int i = 0; i < products.size(); i++) {
                String value = GreenhouseYieldLayout.value(GreenhouseYieldRecipe.expected(products.get(i), rolls));
                widgets.addText(Component.literal(value), GreenhouseYieldLayout.columnCentre(i), y, text, false)
                        .horizontalAlign(TextWidget.Alignment.CENTER);
            }
            y += LINE;
        }

        y = GreenhouseYieldLayout.footerY();
        List<Boolean> dimmed = new java.util.ArrayList<>();
        var lines = GreenhouseYieldLayout.footer(GreenhouseGrowth.cycleTicks(recipe.plant(), 1),
                GreenhouseGrowth.cycleTicks(recipe.plant(), 10), dimmed);
        for (int i = 0; i < lines.size(); i++) {
            widgets.addText(lines.get(i), PAD, y, dimmed.get(i) ? dim : text, false);
            y += LINE;
        }
    }
}
