package com.roll_54.roll_mod_server.compat.kubejs;

import dev.latvian.mods.kubejs.error.KubeRuntimeException;
import dev.latvian.mods.kubejs.recipe.KubeRecipe;
import dev.latvian.mods.kubejs.recipe.schema.KubeRecipeFactory;
import dev.latvian.mods.kubejs.script.ConsoleJS;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * {@code keg_pouring()} and {@code create_potion_pouring(fluidAmount)}: the keg pours its fluid into
 * the {@code itemIn} container and gives the {@code itemOut} item.
 * <pre>
 * keg.keg_pouring().fluidIn(Fluid.of('brewinandchewin:beer', 250))
 *   .itemIn('minecraft:glass_bottle').itemOut('brewinandchewin:beer')
 * </pre>
 * Without {@code itemIn}, B&C uses the output's crafting remainder as the container, and rejects
 * the recipe when there is none.
 */
public class BnCPouringKubeRecipe extends KubeRecipe {
  public static final KubeRecipeFactory FACTORY = new KubeRecipeFactory(
      ResourceLocation.fromNamespaceAndPath("brewinandchewin", "pouring"),
      BnCPouringKubeRecipe.class, BnCPouringKubeRecipe::new);

  private boolean pourKeg() {
    return type.schemaType.schema.keys.contains(BnCRecipeSchemas.FLUID);
  }

  public BnCPouringKubeRecipe itemIn(ItemStack container) {
    if (getValue(BnCRecipeSchemas.CONTAINER) != null) throw fail("Pouring takes one container (itemIn)");
    setValue(BnCRecipeSchemas.CONTAINER, container);
    return this;
  }

  public BnCPouringKubeRecipe itemOut(ItemStack output) {
    if (getValue(BnCRecipeSchemas.OUTPUT) != null) throw fail("Pouring has one output (itemOut)");
    setValue(BnCRecipeSchemas.OUTPUT, output);
    return this;
  }

  public BnCPouringKubeRecipe fluidIn(FluidStack fluid) {
    if (!pourKeg()) {
      throw fail("create_potion_pouring takes its fluid from the potion: pass the amount to the constructor");
    }
    if (getValue(BnCRecipeSchemas.FLUID) != null) throw fail("Pouring takes one fluid (fluidIn)");
    setValue(BnCRecipeSchemas.FLUID, BnCRecipeComponents.toBnC(fluid));
    return this;
  }

  public BnCPouringKubeRecipe fluidIn(Fluid fluid, long amount) {
    return fluidIn(new FluidStack(fluid, (int) amount));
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
    if (getValue(BnCRecipeSchemas.OUTPUT) == null) {
      return "Pouring needs an itemOut";
    }
    if (pourKeg() && getValue(BnCRecipeSchemas.FLUID) == null) {
      return "Keg pouring needs a fluidIn";
    }
    if (!pourKeg() && getValue(BnCRecipeSchemas.FLUID_AMOUNT) == null) {
      return "create_potion_pouring needs a fluid amount";
    }
    return null;
  }
}
