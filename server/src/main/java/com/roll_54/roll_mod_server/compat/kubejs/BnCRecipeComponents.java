package com.roll_54.roll_mod_server.compat.kubejs;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import dev.latvian.mods.kubejs.recipe.RecipeScriptContext;
import dev.latvian.mods.kubejs.recipe.component.EnumComponent;
import dev.latvian.mods.kubejs.recipe.component.FluidStackComponent;
import dev.latvian.mods.kubejs.recipe.component.ItemStackComponent;
import dev.latvian.mods.kubejs.recipe.component.RecipeComponent;
import dev.latvian.mods.kubejs.recipe.component.RecipeComponentType;
import dev.latvian.mods.kubejs.recipe.component.SizedFluidIngredientComponent;
import dev.latvian.mods.rhino.type.TypeInfo;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.crafting.FluidIngredient;
import net.neoforged.neoforge.fluids.crafting.SingleFluidIngredient;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;
import net.neoforged.neoforge.fluids.crafting.TagFluidIngredient;
import umpaz.brewinandchewin.client.recipebook.FermentingBookCategory;
import umpaz.brewinandchewin.common.crafting.FluidIngredientWithAmount;
import umpaz.brewinandchewin.common.utility.AbstractedFluidIngredient;
import umpaz.brewinandchewin.common.utility.AbstractedFluidStack;
import umpaz.brewinandchewin.common.utility.FluidUnit;
import umpaz.brewinandchewin.neoforge.utility.KegCompatibleFluidIngredients;

import java.util.Map;
import java.util.Optional;

/**
 * KubeJS recipe components for Brewin' and Chewin's own value types. Each one serialises with
 * B&C's codec, so the JSON KubeJS writes is exactly what B&C's serializers read; script values
 * go through KubeJS's usual wrappers (strings, {@code Fluid.of}, {@code Item.of}) and are then
 * converted, and a plain object in B&C's JSON shape is decoded as is.
 */
public final class BnCRecipeComponents {
  private BnCRecipeComponents() {}

  private static ResourceLocation id(String path) {
    return ResourceLocation.fromNamespaceAndPath("brewinandchewin", path);
  }

  /** {@code base_fluid}: an ingredient (fluid id, {@code #tag} or NeoForge fluid ingredient) with an amount. */
  public static final RecipeComponentType<FluidIngredientWithAmount> FLUID_INGREDIENT =
      RecipeComponentType.unit(id("fluid_ingredient"), FluidIngredientComponent::new);

  /** {@code fluid} of keg pouring and a fluid {@code result} of fermenting. */
  public static final RecipeComponentType<AbstractedFluidStack> FLUID_STACK =
      RecipeComponentType.unit(id("fluid_stack"), FluidStackComponentBnC::new);

  /** Fermenting {@code result}: a fluid or an item. */
  public static final RecipeComponentType<Either<AbstractedFluidStack, ItemStack>> FERMENTING_RESULT =
      RecipeComponentType.unit(id("fermenting_result"), FermentingResultComponent::new);

  public static final RecipeComponentType<FluidUnit> FLUID_UNIT =
      EnumComponent.of(id("fluid_unit"), FluidUnit.class, FluidUnit.CODEC);

  public static final RecipeComponentType<FermentingBookCategory> FERMENTING_CATEGORY =
      EnumComponent.of(id("fermenting_category"), FermentingBookCategory.class, FermentingBookCategory.CODEC);

  private static boolean isRawObject(Object from, String key) {
    return from instanceof Map<?, ?> map && map.containsKey(key);
  }

  static AbstractedFluidStack toBnC(FluidStack stack) {
    if (stack.isEmpty()) return AbstractedFluidStack.EMPTY;
    return new AbstractedFluidStack(stack.getFluid(), stack.getAmount(), stack.getComponents());
  }

  /**
   * B&C's own plain-fluid and tag ingredients for NeoForge's plain-fluid and tag ingredients (they
   * serialise as B&C's {@code {"id"}} / {@code {"tag": "#ns:path"}}, like its own recipes); any other
   * NeoForge fluid ingredient is wrapped as is.
   */
  static AbstractedFluidIngredient toBnC(FluidIngredient ingredient) {
    if (ingredient instanceof SingleFluidIngredient single) {
      return new KegCompatibleFluidIngredients.Exact(single.fluid().value());
    }
    if (ingredient instanceof TagFluidIngredient tag) {
      return new KegCompatibleFluidIngredients.Tag(BuiltInRegistries.FLUID.getOrCreateTag(tag.tag()));
    }
    return new KegCompatibleFluidIngredients.NeoForgeIngredient(ingredient);
  }

  private record FluidIngredientComponent(RecipeComponentType<?> type) implements RecipeComponent<FluidIngredientWithAmount> {
    @Override
    public Codec<FluidIngredientWithAmount> codec() {
      return FluidIngredientWithAmount.CODEC;
    }

    @Override
    public TypeInfo typeInfo() {
      return TypeInfo.of(FluidIngredientWithAmount.class);
    }

    @Override
    public FluidIngredientWithAmount wrap(RecipeScriptContext ctx, Object from) {
      if (from instanceof FluidIngredientWithAmount f) return f;
      if (isRawObject(from, "ingredient")) return ctx.ops().decode(ctx.cx(), codec(), from);

      SizedFluidIngredient sized = SizedFluidIngredientComponent.FLAT.instance().wrap(ctx, from);
      return new FluidIngredientWithAmount(toBnC(sized.ingredient()), sized.amount(), Optional.empty());
    }
  }

  private record FluidStackComponentBnC(RecipeComponentType<?> type) implements RecipeComponent<AbstractedFluidStack> {
    @Override
    public Codec<AbstractedFluidStack> codec() {
      return AbstractedFluidStack.CODEC;
    }

    @Override
    public TypeInfo typeInfo() {
      return TypeInfo.of(AbstractedFluidStack.class);
    }

    @Override
    public AbstractedFluidStack wrap(RecipeScriptContext ctx, Object from) {
      if (from instanceof AbstractedFluidStack f) return f;
      if (isRawObject(from, "id")) return ctx.ops().decode(ctx.cx(), codec(), from);
      return toBnC(FluidStackComponent.FLUID_STACK.instance().wrap(ctx, from));
    }

    @Override
    public boolean isEmpty(AbstractedFluidStack value) {
      return value.isEmpty();
    }
  }

  /**
   * B&C's result is {@code Either<fluid, item>}. {@code Fluid.of(...)} / {@code Item.of(...)} pick
   * the side; a bare id is a fluid when a fluid by that id exists (B&C's drinks share ids with
   * their bottled items and ferment into the fluid), otherwise an item.
   */
  private record FermentingResultComponent(RecipeComponentType<?> type)
      implements RecipeComponent<Either<AbstractedFluidStack, ItemStack>> {
    private static final Codec<Either<AbstractedFluidStack, ItemStack>> CODEC =
        Codec.either(AbstractedFluidStack.CODEC, ItemStack.CODEC);

    @Override
    public Codec<Either<AbstractedFluidStack, ItemStack>> codec() {
      return CODEC;
    }

    @Override
    public TypeInfo typeInfo() {
      return TypeInfo.of(Either.class);
    }

    @Override
    public Either<AbstractedFluidStack, ItemStack> wrap(RecipeScriptContext ctx, Object from) {
      if (from instanceof Either<?, ?> e) {
        @SuppressWarnings("unchecked") var cast = (Either<AbstractedFluidStack, ItemStack>) e;
        return cast;
      }
      if (from instanceof AbstractedFluidStack f) return Either.left(f);
      if (from instanceof FluidStack f) return Either.left(toBnC(f));
      if (from instanceof ItemStack s) return Either.right(s);
      if (isRawObject(from, "id")) return ctx.ops().decode(ctx.cx(), CODEC, from);
      if (from instanceof CharSequence cs && isFluidId(cs.toString())) {
        return Either.left(toBnC(FluidStackComponent.FLUID_STACK.instance().wrap(ctx, from)));
      }
      return Either.right(ItemStackComponent.ITEM_STACK.instance().wrap(ctx, from));
    }

    private static boolean isFluidId(String s) {
      String trimmed = s.trim();
      int x = trimmed.indexOf("x ");
      if (x > 0 && trimmed.substring(0, x).chars().allMatch(Character::isDigit)) trimmed = trimmed.substring(x + 2).trim();
      ResourceLocation rl = ResourceLocation.tryParse(trimmed);
      if (rl == null) return false;
      Fluid fluid = BuiltInRegistries.FLUID.get(rl);
      return fluid != Fluids.EMPTY;
    }

    @Override
    public boolean isEmpty(Either<AbstractedFluidStack, ItemStack> value) {
      return value.map(AbstractedFluidStack::isEmpty, ItemStack::isEmpty);
    }

    @Override
    public String toString() {
      return "brewinandchewin:fermenting_result";
    }
  }
}
