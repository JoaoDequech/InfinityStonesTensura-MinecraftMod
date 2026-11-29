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
 * Advancement trigger that fires when a player crafts the Stellar Crucible for the first time.
 * Must be registered via {@code CriteriaTriggers.register(ID, INSTANCE)} during mod init.
 * The crafting event handler must call {@link #trigger(ServerPlayer)} on the server side.
 */
public class StellarCrucibleCraftedTrigger extends SimpleCriterionTrigger<StellarCrucibleCraftedTrigger.Instance> {

    public static final ResourceLocation ID =
            ResourceLocation.fromNamespaceAndPath(InfinityStones.MOD_ID, "stellar_crucible_crafted");

    public static final StellarCrucibleCraftedTrigger INSTANCE = new StellarCrucibleCraftedTrigger();

    @Override
    public Codec<Instance> codec() {
        return Instance.CODEC;
    }

    /**
     * Call this from the crafting event handler or recipe completion callback on the server side.
     */
    public void trigger(ServerPlayer player) {
        this.trigger(player, instance -> true);
    }

    public static Criterion<Instance> create() {
        return INSTANCE.createCriterion(new Instance(Optional.empty()));
    }

    public record Instance(Optional<ContextAwarePredicate> player) implements SimpleCriterionTrigger.SimpleInstance {
        public static final Codec<Instance> CODEC = RecordCodecBuilder.<Instance>create(inst ->
                inst.group(
                        EntityPredicate.ADVANCEMENT_CODEC.optionalFieldOf("player")
                                .forGetter(Instance::player)
                ).apply(inst, Instance::new)
        );

        @Override
        public Optional<ContextAwarePredicate> player() {
            return player;
        }
    }
}