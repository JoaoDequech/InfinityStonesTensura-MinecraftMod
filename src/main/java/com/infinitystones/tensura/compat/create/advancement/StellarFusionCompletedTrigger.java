package com.infinitystones.tensura.compat.create.advancement;

import com.infinitystones.tensura.InfinityStones;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.advancements.Criterion;
import net.minecraft.advancements.critereon.ContextAwarePredicate;
import net.minecraft.advancements.critereon.EntityPredicate;
import net.minecraft.advancements.critereon.SimpleCriterionTrigger;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import java.util.Optional;

/**
 * Advancement trigger that fires when a player completes a stellar fusion recipe.
 * Must be registered via {@code CriteriaTriggers.register(ID, INSTANCE)} during mod init.
 * The BlockEntity must call {@link #trigger(ServerPlayer, ResourceLocation)} after
 * successfully processing an item on the server side.
 */
public class StellarFusionCompletedTrigger extends SimpleCriterionTrigger<StellarFusionCompletedTrigger.Instance> {

    public static final ResourceLocation ID =
            ResourceLocation.fromNamespaceAndPath(InfinityStones.MOD_ID, "stellar_fusion_completed");

    public static final StellarFusionCompletedTrigger INSTANCE = new StellarFusionCompletedTrigger();

    @Override
    public Codec<Instance> codec() {
        return Instance.CODEC;
    }

    /**
     * Call this from the BlockEntity after a recipe completes on the server side.
     *
     * @param player   the player who owns or last interacted with the crucible
     * @param recipeId the registry name of the completed recipe
     */
    public void trigger(ServerPlayer player, ResourceLocation recipeId) {
        this.trigger(player, instance -> instance.matches(recipeId));
    }

    public static Criterion<Instance> create(ResourceLocation recipeId) {
        return INSTANCE.createCriterion(new Instance(Optional.empty(), Optional.of(recipeId)));
    }

    public static Criterion<Instance> createAny() {
        return INSTANCE.createCriterion(new Instance(Optional.empty(), Optional.empty()));
    }

    public record Instance(
            Optional<ContextAwarePredicate> player,
            Optional<ResourceLocation> recipeId
    ) implements SimpleCriterionTrigger.SimpleInstance {

        public static final Codec<Instance> CODEC = RecordCodecBuilder.<Instance>create(inst ->
                inst.group(
                        EntityPredicate.ADVANCEMENT_CODEC.optionalFieldOf("player")
                                .forGetter(Instance::player),
                        ResourceLocation.CODEC.optionalFieldOf("recipe_id")
                                .forGetter(Instance::recipeId)
                ).apply(inst, Instance::new)
        );

        @Override
        public Optional<ContextAwarePredicate> player() {
            return player;
        }

        public boolean matches(ResourceLocation completedRecipeId) {
            return recipeId.isEmpty() || recipeId.get().equals(completedRecipeId);
        }
    }
}