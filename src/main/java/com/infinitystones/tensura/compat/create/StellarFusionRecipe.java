package com.infinitystones.tensura.compat.create;

import com.simibubi.create.content.processing.recipe.ProcessingRecipeParams;
import com.simibubi.create.content.processing.recipe.StandardProcessingRecipe;
import net.minecraft.core.NonNullList;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.level.Level;

/**
 * Custom recipe type for the Stellar Crucible. Extends StandardProcessingRecipe so it
 * integrates with Create's serializer infrastructure while adding gem-specific matching.
 * Each recipe specifies a required Infinity Stone (by registry name) and a minimum RPM
 * threshold that the crucible must reach before processing begins.
 */
public class StellarFusionRecipe extends StandardProcessingRecipe<RecipeInput> {

 private final String requiredGem;
 private final int minimumRPM;

 public StellarFusionRecipe(ProcessingRecipeParams params) {
 super(InfinityRecipeTypes.STELLAR_FUSION, params);
 if (params instanceof StellarFusionParams sfp) {
 this.requiredGem = sfp.getRequiredGem();
 this.minimumRPM = sfp.getMinimumRPM();
 } else {
 this.requiredGem = "";
 this.minimumRPM = 64;
 }
 }

 @Override
 public boolean matches(RecipeInput input, Level level) {
 // Single-item input check against first ingredient
 if (input.size() < 1) return false;
 ItemStack stack = input.getItem(0);
 NonNullList<Ingredient> ingredients = getIngredients();
 if (ingredients.isEmpty()) return false;
 return ingredients.getFirst().test(stack);
 }

 /**
 * Check whether the given input item and gem match this recipe.
 * Used by the BlockEntity to find the right recipe for the current gem + input combo.
 */
 public boolean matchesWithGem(ItemStack input, ItemStack gem) {
 if (!gemMatch(gem)) return false;
 NonNullList<Ingredient> ingredients = getIngredients();
 if (ingredients.isEmpty()) return false;
 return ingredients.getFirst().test(input);
 }

 private boolean gemMatch(ItemStack gem) {
 if (requiredGem == null || requiredGem.isEmpty()) return true;
 ResourceLocation gemId = gem.getItem().builtInRegistryHolder().key().location();
 return requiredGem.equals(gemId.toString());
 }

 public String getRequiredGem() {
 return requiredGem;
 }

 public int getMinimumRPM() {
 return minimumRPM;
 }

 @Override
 protected int getMaxInputCount() {
 return 4;
 }

 @Override
 protected int getMaxOutputCount() {
 return 4;
 }
}