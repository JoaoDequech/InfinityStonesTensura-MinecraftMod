package com.infinitystones.tensura.compat.create.reality;

import com.infinitystones.tensura.InfinityStones;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * A Transmuter recipe (data/&lt;ns&gt;/recipe/*.json, type "infinity:transmuting"): {@code count} of {@code ingredient}
 * become {@code result}, burning {@code aether} Aether Dust over {@code time} ticks at 64 RPM. Datapacks can add or
 * replace them; they sync to clients like any recipe, so JEI shows them.
 */
public record TransmutingRecipe(Ingredient ingredient, int count, ItemStack result, int aether, int time) implements Recipe<SingleRecipeInput> {
    public static final DeferredRegister<RecipeType<?>> TYPES = DeferredRegister.create(BuiltInRegistries.RECIPE_TYPE, InfinityStones.MOD_ID);
    public static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS = DeferredRegister.create(BuiltInRegistries.RECIPE_SERIALIZER, InfinityStones.MOD_ID);
    public static final DeferredHolder<RecipeType<?>, RecipeType<TransmutingRecipe>> TYPE =
            TYPES.register("transmuting", () -> RecipeType.simple(InfinityStones.id("transmuting")));

    public static final MapCodec<TransmutingRecipe> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Ingredient.CODEC_NONEMPTY.fieldOf("ingredient").forGetter(TransmutingRecipe::ingredient),
            Codec.intRange(1, 64).optionalFieldOf("count", 1).forGetter(TransmutingRecipe::count),
            ItemStack.STRICT_CODEC.fieldOf("result").forGetter(TransmutingRecipe::result),
            Codec.intRange(0, 64).optionalFieldOf("aether", 1).forGetter(TransmutingRecipe::aether),
            Codec.intRange(20, 6000).optionalFieldOf("time", 200).forGetter(TransmutingRecipe::time)).apply(i, TransmutingRecipe::new));
    public static final StreamCodec<RegistryFriendlyByteBuf, TransmutingRecipe> STREAM = StreamCodec.composite(
            Ingredient.CONTENTS_STREAM_CODEC, TransmutingRecipe::ingredient, ByteBufCodecs.VAR_INT, TransmutingRecipe::count,
            ItemStack.STREAM_CODEC, TransmutingRecipe::result, ByteBufCodecs.VAR_INT, TransmutingRecipe::aether,
            ByteBufCodecs.VAR_INT, TransmutingRecipe::time, TransmutingRecipe::new);

    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<TransmutingRecipe>> SERIALIZER =
            SERIALIZERS.register("transmuting", () -> new RecipeSerializer<>() {
                @Override public MapCodec<TransmutingRecipe> codec() { return CODEC; }
                @Override public StreamCodec<RegistryFriendlyByteBuf, TransmutingRecipe> streamCodec() { return STREAM; }
            });

    @Override public boolean matches(SingleRecipeInput in, Level level) { return ingredient.test(in.item()) && in.item().getCount() >= count; }
    @Override public ItemStack assemble(SingleRecipeInput in, HolderLookup.Provider reg) { return result.copy(); }
    @Override public boolean canCraftInDimensions(int w, int h) { return true; }
    @Override public ItemStack getResultItem(HolderLookup.Provider reg) { return result; }
    @Override public RecipeSerializer<?> getSerializer() { return SERIALIZER.get(); }
    @Override public RecipeType<?> getType() { return TYPE.get(); }
    @Override public boolean isSpecial() { return true; }   // keeps it out of the vanilla recipe book
}
