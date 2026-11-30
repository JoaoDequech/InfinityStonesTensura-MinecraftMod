package com.infinitystones.tensura.compat.create;

import com.infinitystones.tensura.InfinityStones;
import com.simibubi.create.content.processing.recipe.StandardProcessingRecipe;
import com.simibubi.create.foundation.recipe.IRecipeTypeInfo;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Supplier;

/**
 * Custom recipe types for Create integration. Each enum constant registers both a
 * RecipeType and a RecipeSerializer on the mod bus, gated by {@link CreateCompat#isLoaded()}.
 * The serializer uses Create's StandardProcessingRecipe infrastructure so JSON parsing,
 * network sync and JEI integration work automatically.
 */
public enum InfinityRecipeTypes implements IRecipeTypeInfo {

 STELLAR_FUSION("stellar_fusion");

 private final ResourceLocation id;
 private Supplier<RecipeSerializer<?>> serializerSupplier;
 private Supplier<RecipeType<?>> typeSupplier;

 InfinityRecipeTypes(String name) {
 this.id = ResourceLocation.fromNamespaceAndPath(InfinityStones.MOD_ID, name);
 }

 @SuppressWarnings({"unchecked", "rawtypes"})
 public static void register(IEventBus modBus) {
 DeferredRegister<RecipeSerializer<?>> serializers =
 DeferredRegister.create(BuiltInRegistries.RECIPE_SERIALIZER, InfinityStones.MOD_ID);
 DeferredRegister<RecipeType<?>> types =
 DeferredRegister.create(BuiltInRegistries.RECIPE_TYPE, InfinityStones.MOD_ID);

 for (InfinityRecipeTypes type : values()) {
 type.serializerSupplier = serializers.register(type.id.getPath(),
 () -> new StandardProcessingRecipe.Serializer<>(StellarFusionRecipe::new));
 type.typeSupplier = types.register(type.id.getPath(),
 () -> RecipeType.simple(type.id));
 }

 serializers.register(modBus);
 types.register(modBus);
 }

 @Override
 public ResourceLocation getId() {
 return id;
 }

 @Override
 @SuppressWarnings("unchecked")
 public <T extends RecipeSerializer<?>> T getSerializer() {
 return (T) serializerSupplier.get();
 }

 @Override
 @SuppressWarnings("unchecked")
 public <I extends net.minecraft.world.item.crafting.RecipeInput, R extends net.minecraft.world.item.crafting.Recipe<I>> RecipeType<R> getType() {
 return (RecipeType<R>) typeSupplier.get();
 }
}