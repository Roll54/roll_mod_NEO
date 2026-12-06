package com.roll_54.roll_mod_server.compat.kubejs;

import com.mojang.datafixers.util.Either;
import dev.latvian.mods.kubejs.error.KubeRuntimeException;
import dev.latvian.mods.kubejs.recipe.KubeRecipe;
import dev.latvian.mods.kubejs.recipe.schema.KubeRecipeFactory;
import dev.latvian.mods.kubejs.script.ConsoleJS;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.crafting.FluidIngredient;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;
import umpaz.brewinandchewin.common.crafting.FluidIngredientWithAmount;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * {@code event.recipes.brewinandchewin.fermenting(temperature, fermentingTime)}, built like an MI
 * machine recipe:
 * <pre>
 * keg.fermenting(3, '8m')
 *   .itemIn('2x roll_mod:hops_leaf').itemIn('minecraft:brown_mushroom')
 *   .fluidIn('#c:water')            // or Fluid.of('minecraft:water', 500), or (ingredient, amount)
 *   .fluidOut('brewinandchewin:beer') // or .itemOut('minecraft:cookie')
 * </pre>
 * The keg has four item slots and no stack sizes, so {@code itemIn('2x x')} takes two slots.
 * One fluid in, one result out.
 */
public class BnCFermentingKubeRecipe extends KubeRecipe {
  public static final int MAX_ITEM_INPUTS = 4;

  public static final KubeRecipeFactory FACTORY = new KubeRecipeFactory(
      ResourceLocation.fromNamespaceAndPath("brewinandchewin", "fermenting"),
      BnCFermentingKubeRecipe.class, BnCFermentingKubeRecipe::new);

  public BnCFermentingKubeRecipe itemIn(SizedIngredient input) {
    List<Ingredient> list = getValue(BnCRecipeSchemas.INGREDIENTS);
    List<Ingredient> added = list == null ? new ArrayList<>() : new ArrayList<>(list);
    for (int i = 0; i < input.count(); i++) added.add(input.ingredient());
    if (added.size() > MAX_ITEM_INPUTS) {
      throw fail("Keg fermenting takes at most " + MAX_ITEM_INPUTS + " item inputs, got " + added.size());
    }
    setValue(BnCRecipeSchemas.INGREDIENTS, added);
    return this;
  }

  public BnCFermentingKubeRecipe fluidIn(SizedFluidIngredient input) {
    return fluidIn(input.ingredient(), input.amount());
  }

  public BnCFermentingKubeRecipe fluidIn(FluidIngredient ingredient, long amount) {
    if (getValue(BnCRecipeSchemas.BASE_FLUID) != null) {
      throw fail("Keg fermenting takes one fluid input");
    }
    setValue(BnCRecipeSchemas.BASE_FLUID,
        new FluidIngredientWithAmount(BnCRecipeComponents.toBnC(ingredient), amount, Optional.empty()));
    return this;
  }

  public BnCFermentingKubeRecipe itemOut(ItemStack output) {
    return result(Either.right(output));
  }

  public BnCFermentingKubeRecipe fluidOut(FluidStack output) {
    return result(Either.left(BnCRecipeComponents.toBnC(output)));
  }

  public BnCFermentingKubeRecipe fluidOut(Fluid fluid, long amount) {
    return fluidOut(new FluidStack(fluid, (int) amount));
  }

  private BnCFermentingKubeRecipe result(Either<?, ?> result) {
    if (getValue(BnCRecipeSchemas.RESULT) != null) {
      throw fail("Keg fermenting has one output: use either itemOut or fluidOut, once");
    }
    @SuppressWarnings("unchecked") var cast = (Either<umpaz.brewinandchewin.common.utility.AbstractedFluidStack, ItemStack>) result;
    setValue(BnCRecipeSchemas.RESULT, cast);
    return this;
  }

  /** Drops the half-built recipe, so a script error in a chained call leaves no incomplete recipe behind. */
  private KubeRuntimeException fail(String message) {
    removed = true;
    return new KubeRuntimeException(message).source(sourceLine);
  }

  /**
   * Checked here and not in {@code validate}: KubeJS validates right after the constructor, before the
   * chained {@code itemIn}/{@code fluidOut} calls; serialize runs once the script is done with the recipe.
   * Only for script-made recipes; B&C's own (and other datapack) recipes are left to B&C's codec.
   *
   * <p>Never throws: KubeJS serialises in a stream with no error handling, so an exception here stops the
   * whole reload. The error goes to the KubeJS log against the script line, and B&C's codec then rejects
   * the incomplete JSON, which Minecraft logs and skips like any broken recipe.
   */
  @Override
  public void serialize() {
    if (newRecipe) {
      String missing = missing();
      if (missing != null) ConsoleJS.SERVER.error(missing + " (recipe " + getOrCreateId() + " skipped)", sourceLine, null, null);
    }
    super.serialize();
  }

  /** What B&C needs and the script left out, or null when the recipe is complete. */
  private String missing() {
    List<Ingredient> inputs = getValue(BnCRecipeSchemas.INGREDIENTS);
    if (inputs == null || inputs.isEmpty()) {
      return "Keg fermenting needs at least one itemIn";
    }
    if (getValue(BnCRecipeSchemas.RESULT) == null) {
      return "Keg fermenting needs an itemOut or a fluidOut";
    }
    return null;
  }
}
