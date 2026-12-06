package com.roll_54.roll_mod_server.compat.kubejs;

import dev.latvian.mods.kubejs.plugin.KubeJSPlugin;
import dev.latvian.mods.kubejs.recipe.component.RecipeComponentTypeRegistry;
import dev.latvian.mods.kubejs.recipe.schema.RecipeFactoryRegistry;
import dev.latvian.mods.kubejs.recipe.schema.RecipeSchemaRegistry;

/**
 * KubeJS recipe builders for Brewin' and Chewin', in Modern Industrialization's style:
 * {@code event.recipes.brewinandchewin.fermenting(temperature, time).itemIn(...).fluidIn(...).fluidOut(...)}.
 * Loaded through {@code kubejs.plugins.txt} only when KubeJS (and B&C) are present; server side only.
 * Script usage: docs/kubejs-brewinandchewin.md.
 */
public class BnCKubeJSPlugin implements KubeJSPlugin {

  @Override
  public void registerRecipeFactories(RecipeFactoryRegistry registry) {
    registry.register(BnCFermentingKubeRecipe.FACTORY);
    registry.register(BnCPouringKubeRecipe.FACTORY);
  }

  @Override
  public void registerRecipeComponents(RecipeComponentTypeRegistry registry) {
    registry.register(BnCRecipeComponents.FLUID_INGREDIENT);
    registry.register(BnCRecipeComponents.FLUID_STACK);
    registry.register(BnCRecipeComponents.FERMENTING_RESULT);
    registry.register(BnCRecipeComponents.FLUID_UNIT);
    registry.register(BnCRecipeComponents.FERMENTING_CATEGORY);
  }

  @Override
  public void registerRecipeSchemas(RecipeSchemaRegistry registry) {
    var ns = registry.namespace("brewinandchewin");
    ns.register("fermenting", BnCRecipeSchemas.FERMENTING);
    ns.register("keg_pouring", BnCRecipeSchemas.KEG_POURING);
    ns.register("create_potion_pouring", BnCRecipeSchemas.CREATE_POTION_POURING);
  }
}
