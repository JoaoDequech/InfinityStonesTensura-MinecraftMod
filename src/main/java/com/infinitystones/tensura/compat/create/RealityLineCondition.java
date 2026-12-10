package com.infinitystones.tensura.compat.create;

import com.infinitystones.tensura.InfinityStones;
import com.mojang.serialization.MapCodec;
import net.neoforged.neoforge.common.conditions.ICondition;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/** Recipe condition "infinity:reality_line": loads a recipe only while the Reality machine line is enabled. */
public record RealityLineCondition() implements ICondition {
    public static final MapCodec<RealityLineCondition> CODEC = MapCodec.unit(RealityLineCondition::new);
    public static final DeferredRegister<MapCodec<? extends ICondition>> CONDITIONS =
            DeferredRegister.create(NeoForgeRegistries.Keys.CONDITION_CODECS, InfinityStones.MOD_ID);
    static { CONDITIONS.register("reality_line", () -> CODEC); }

    @Override public boolean test(IContext context) { return CreateCompat.realityLine(); }
    @Override public MapCodec<? extends ICondition> codec() { return CODEC; }
}
