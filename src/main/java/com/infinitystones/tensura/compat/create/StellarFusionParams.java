package com.infinitystones.tensura.compat.create;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.simibubi.create.content.processing.recipe.ProcessingOutput;
import com.simibubi.create.content.processing.recipe.ProcessingRecipeParams;
import net.minecraft.core.NonNullList;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.Ingredient;

import java.util.List;

/**
 * Extended parameters for Stellar Fusion recipes. ProcessingRecipeParams has a protected
 * no-arg constructor, so we set the inherited fields directly after construction and add
 * our custom gem/RPM fields on top.
 */
public class StellarFusionParams extends ProcessingRecipeParams {

 private String requiredGem;
 private int minimumRPM;

 /** No-arg constructor required by the codec infrastructure. Fields are populated via decode/setters. */
 public StellarFusionParams() {
 super();
 this.requiredGem = "";
 this.minimumRPM = 64;
 }

 public String getRequiredGem() {
 return requiredGem;
 }

 public int getMinimumRPM() {
 return minimumRPM;
 }

 public void setRequiredGem(String gem) {
 this.requiredGem = gem;
 }

 public void setMinimumRPM(int rpm) {
 this.minimumRPM = rpm;
 }

 // Expose protected fields for the builder to populate
 public void setIngredients(NonNullList<Ingredient> list) {
 this.ingredients = list;
 }

 public void setResults(List<ProcessingOutput> list) {
 this.results.clear();
 this.results.addAll(list);
 }

 public void setProcessingDuration(int duration) {
 this.processingDuration = duration;
 }

 public static final MapCodec<StellarFusionParams> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
 ResourceLocation.CODEC.optionalFieldOf("id", ResourceLocation.fromNamespaceAndPath("infinity", "empty")).forGetter(p -> ResourceLocation.fromNamespaceAndPath("infinity", "empty")),
 Ingredient.CODEC_NONEMPTY.listOf().optionalFieldOf("ingredients", List.of()).forGetter(p -> p.ingredients),
 ProcessingOutput.CODEC.listOf().optionalFieldOf("results", List.of()).forGetter(p -> p.results),
 Codec.INT.optionalFieldOf("processingTime", 200).forGetter(p -> p.processingDuration),
 Codec.STRING.optionalFieldOf("requiredGem", "").forGetter(p -> p.requiredGem),
 Codec.INT.optionalFieldOf("minimumRPM", 64).forGetter(p -> p.minimumRPM)
 ).apply(instance, (id, ingredients, results, duration, gem, rpm) -> {
 StellarFusionParams params = new StellarFusionParams();
 NonNullList<Ingredient> ingList = NonNullList.create();
 ingList.addAll(ingredients);
 params.setIngredients(ingList);
 params.setResults(results);
 params.setProcessingDuration(duration);
 params.setRequiredGem(gem);
 params.setMinimumRPM(rpm);
 return params;
 }));

 public static final StreamCodec<RegistryFriendlyByteBuf, StellarFusionParams> STREAM_CODEC =
 StreamCodec.composite(
 ByteBufCodecs.fromCodecWithRegistries(Ingredient.CODEC_NONEMPTY.listOf()), p -> p.ingredients,
 ByteBufCodecs.fromCodecWithRegistries(ProcessingOutput.CODEC.listOf()), p -> p.results,
 ByteBufCodecs.VAR_INT, p -> p.processingDuration,
 ByteBufCodecs.STRING_UTF8, p -> p.requiredGem,
 ByteBufCodecs.VAR_INT, p -> p.minimumRPM,
 (ingredients, results, duration, gem, rpm) -> {
 StellarFusionParams params = new StellarFusionParams();
 NonNullList<Ingredient> ingList = NonNullList.create();
 ingList.addAll(ingredients);
 params.setIngredients(ingList);
 params.setResults(results);
 params.setProcessingDuration(duration);
 params.setRequiredGem(gem);
 params.setMinimumRPM(rpm);
 return params;
 }
 );
}