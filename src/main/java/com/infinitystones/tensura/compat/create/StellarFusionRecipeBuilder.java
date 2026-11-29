package com.infinitystones.tensura.compat.create;

import com.simibubi.create.content.processing.recipe.ProcessingOutput;
import net.minecraft.core.NonNullList;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.ItemLike;

import java.util.ArrayList;
import java.util.List;

/**
 * Standalone builder for Stellar Fusion recipes. Does not extend Create's
 * ProcessingRecipeBuilder because the generic bounds conflict with our custom params class.
 * Instead, this builder collects ingredients, outputs, duration, gem and RPM, then produces
 * a StellarFusionRecipe directly via {@link #build()}.
 */
public class StellarFusionRecipeBuilder {

 private final ResourceLocation id;
 private final List<Ingredient> ingredients = new ArrayList<>();
 private final List<ProcessingOutput> results = new ArrayList<>();
 private int processingDuration = 200;
 private String requiredGem = "";
 private int minimumRPM = 64;

 public StellarFusionRecipeBuilder(ResourceLocation id) {
 this.id = id;
 }

 public static StellarFusionRecipeBuilder builder(ResourceLocation id) {
 return new StellarFusionRecipeBuilder(id);
 }

 public StellarFusionRecipeBuilder require(ItemLike item) {
 ingredients.add(Ingredient.of(item));
 return this;
 }

 public StellarFusionRecipeBuilder require(Ingredient ingredient) {
 ingredients.add(ingredient);
 return this;
 }

 public StellarFusionRecipeBuilder output(ItemLike item) {
 return output(item, 1);
 }

 public StellarFusionRecipeBuilder output(ItemLike item, int count) {
 // ProcessingOutput(Item, int, float) — chance defaults to 1.0
 results.add(new ProcessingOutput(item.asItem(), count, 1.0f));
 return this;
 }

 public StellarFusionRecipeBuilder output(float chance, ItemLike item, int count) {
 results.add(new ProcessingOutput(item.asItem(), count, chance));
 return this;
 }

 public StellarFusionRecipeBuilder output(ItemStack stack) {
 results.add(new ProcessingOutput(stack, 1.0f));
 return this;
 }

 public StellarFusionRecipeBuilder duration(int ticks) {
 this.processingDuration = ticks;
 return this;
 }

 public StellarFusionRecipeBuilder requiredGem(String gemRegistryName) {
 this.requiredGem = gemRegistryName;
 return this;
 }

 public StellarFusionRecipeBuilder requiredGem(ItemLike gemItem) {
 this.requiredGem = gemItem.asItem().builtInRegistryHolder().key().location().toString();
 return this;
 }

 public StellarFusionRecipeBuilder minimumRPM(int rpm) {
 this.minimumRPM = rpm;
 return this;
 }

 public StellarFusionRecipe build() {
 NonNullList<Ingredient> ingList = NonNullList.create();
 ingList.addAll(ingredients);
 StellarFusionParams params = new StellarFusionParams();
 params.setIngredients(ingList);
 params.setResults(results);
 params.setProcessingDuration(processingDuration);
 params.setRequiredGem(requiredGem);
 params.setMinimumRPM(minimumRPM);
 return new StellarFusionRecipe(params);
 }
}