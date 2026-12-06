package com.roll_54.roll_mod_server.compat.kubejs;

import com.mojang.datafixers.util.Either;
import dev.latvian.mods.kubejs.recipe.RecipeKey;
import dev.latvian.mods.kubejs.recipe.component.BooleanComponent;
import dev.latvian.mods.kubejs.recipe.component.IngredientComponent;
import dev.latvian.mods.kubejs.recipe.component.ItemStackComponent;
import dev.latvian.mods.kubejs.recipe.component.NumberComponent;
import dev.latvian.mods.kubejs.recipe.component.TimeComponent;
import dev.latvian.mods.kubejs.recipe.schema.RecipeSchema;
import dev.latvian.mods.kubejs.util.TickDuration;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import umpaz.brewinandchewin.client.recipebook.FermentingBookCategory;
import umpaz.brewinandchewin.common.crafting.FluidIngredientWithAmount;
import umpaz.brewinandchewin.common.utility.AbstractedFluidStack;
import umpaz.brewinandchewin.common.utility.FluidUnit;

import java.util.List;

/**
 * Schemas for Brewin' and Chewin's recipe types, laid out like Modern Industrialization's
 * {@code MachineRecipeSchema}: the constructor takes the process parameters, inputs and outputs
 * are chained ({@code itemIn}, {@code fluidIn}, {@code itemOut}, {@code fluidOut}; see
 * {@link BnCFermentingKubeRecipe} and {@link BnCPouringKubeRecipe}).
 *
 * <p>Every key is optional, so the chained builder can fill them in any order; the recipe
 * classes check in {@code validate} that what B&C requires is there. Keys a script never sets
 * are left out of the JSON, so B&C's own defaults apply.
 */
public final class BnCRecipeSchemas {
  private BnCRecipeSchemas() {}

  public static final RecipeKey<FluidUnit> UNIT =
      BnCRecipeComponents.FLUID_UNIT.otherKey("unit").defaultOptional();
  public static final RecipeKey<Boolean> CAN_FILL =
      BooleanComponent.BOOLEAN.otherKey("can_fill").defaultOptional();

  // brewinandchewin:fermenting
  public static final RecipeKey<Integer> TEMPERATURE =
      NumberComponent.INT.otherKey("temperature").defaultOptional();
  public static final RecipeKey<TickDuration> FERMENTING_TIME =
      TimeComponent.TICKS.otherKey("fermenting_time").defaultOptional();
  public static final RecipeKey<List<Ingredient>> INGREDIENTS =
      IngredientComponent.OPTIONAL_INGREDIENT.instance().asList().inputKey("ingredients").defaultOptional();
  public static final RecipeKey<FluidIngredientWithAmount> BASE_FLUID =
      BnCRecipeComponents.FLUID_INGREDIENT.inputKey("base_fluid").defaultOptional();
  public static final RecipeKey<Either<AbstractedFluidStack, ItemStack>> RESULT =
      BnCRecipeComponents.FERMENTING_RESULT.outputKey("result").defaultOptional();
  public static final RecipeKey<Float> EXPERIENCE =
      NumberComponent.FLOAT.otherKey("experience").defaultOptional();
  public static final RecipeKey<FermentingBookCategory> CATEGORY =
      BnCRecipeComponents.FERMENTING_CATEGORY.otherKey("category").defaultOptional();

  // brewinandchewin:keg_pouring and brewinandchewin:create_potion_pouring
  public static final RecipeKey<AbstractedFluidStack> FLUID =
      BnCRecipeComponents.FLUID_STACK.inputKey("fluid").defaultOptional();
  public static final RecipeKey<Long> FLUID_AMOUNT =
      NumberComponent.POSITIVE_LONG.otherKey("fluid_amount").defaultOptional();
  public static final RecipeKey<ItemStack> CONTAINER =
      ItemStackComponent.ITEM_STACK.inputKey("container").defaultOptional();
  public static final RecipeKey<ItemStack> OUTPUT =
      ItemStackComponent.ITEM_STACK.outputKey("output").defaultOptional();
  public static final RecipeKey<Boolean> STRICT =
      BooleanComponent.BOOLEAN.otherKey("strict").defaultOptional();

  /** {@code fermenting()} or {@code fermenting(temperature, fermentingTime)}. */
  public static final RecipeSchema FERMENTING = new RecipeSchema(
      TEMPERATURE, FERMENTING_TIME, INGREDIENTS, BASE_FLUID, RESULT, EXPERIENCE, CATEGORY, UNIT)
      .factory(BnCFermentingKubeRecipe.FACTORY)
      .constructor()
      .constructor(TEMPERATURE, FERMENTING_TIME);

  /** {@code keg_pouring()}. */
  public static final RecipeSchema KEG_POURING = new RecipeSchema(
      FLUID, CONTAINER, OUTPUT, UNIT, STRICT, CAN_FILL)
      .factory(BnCPouringKubeRecipe.FACTORY)
      .constructor();

  /** {@code create_potion_pouring(fluidAmount)}: the potion fluid itself comes from the container. */
  public static final RecipeSchema CREATE_POTION_POURING = new RecipeSchema(
      FLUID_AMOUNT, CONTAINER, OUTPUT, UNIT, CAN_FILL)
      .factory(BnCPouringKubeRecipe.FACTORY)
      .constructor(FLUID_AMOUNT);
}
