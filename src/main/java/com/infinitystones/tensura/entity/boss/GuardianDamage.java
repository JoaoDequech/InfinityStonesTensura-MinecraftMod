package com.infinitystones.tensura.entity.boss;

import com.infinitystones.tensura.InfinityStones;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.LivingEntity;

/**
 * How a stone guardian hurts a player. Every hit has two parts:
 * <ul>
 *   <li>the blow itself ({@code base}, a normal mob attack: armour, Protection, shields and difficulty all apply);</li>
 *   <li>the stone's power ({@code pct} of the player's max health, damage type {@code infinity:guardian_power}, which
 *       ignores armour and Protection but not Resistance). It scales with Tensura's large health pools and keeps a
 *       full netherite player in real danger, which a plain mob attack never did (≈2 damage per hit in the lab).</li>
 * </ul>
 * If the blow is blocked (shield) or lands inside the player's hurt cooldown, the power part is skipped too.
 */
public final class GuardianDamage {
    private GuardianDamage() {}

    public static final ResourceKey<DamageType> POWER = ResourceKey.create(Registries.DAMAGE_TYPE, InfinityStones.id("guardian_power"));

    public static void hit(LivingEntity guardian, ServerPlayer p, float base, float pct) {
        if (p.isCreative() || p.isSpectator() || !p.isAlive()) return;
        boolean landed = p.hurt(guardian.damageSources().mobAttack(guardian), base);
        float power = pct * p.getMaxHealth();
        if (!landed || power <= 0 || !p.isAlive()) return;
        DamageSource src = new DamageSource(guardian.level().registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(POWER), guardian);
        p.hurt(src, power);   // tagged bypasses_cooldown + no_knockback: lands right after the blow without a second shove
    }
}
