package com.infinitystones.tensura.entity.boss;

import com.infinitystones.tensura.InfinityStones;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;

/**
 * Test harness (lab only, -Dinfinity.dev=true): writes every hit between a stone guardian and a player to the server log
 * as {@code FIGHTLOG ...}, with the guardian's phase and current attack, so a fight can be measured afterwards.
 */
@EventBusSubscriber(modid = InfinityStones.MOD_ID)
public final class FightLog {
    private FightLog() {}

    private static final boolean ON = Boolean.getBoolean("infinity.dev");

    @SubscribeEvent
    public static void hit(LivingDamageEvent.Post e) {
        if (!ON || e.getEntity().level().isClientSide) return;
        LivingEntity victim = e.getEntity();
        Entity by = e.getSource().getEntity();
        String boss = tag(victim), att = tag(by);
        if (boss == null && att == null) return;
        if (!(victim instanceof Player) && !(by instanceof Player)) return;
        InfinityStones.LOGGER.info("FIGHTLOG t={} {} -> {} src={} raw={} dealt={} hp={}/{}", victim.level().getGameTime(),
                att != null ? att : name(by), boss != null ? boss : name(victim), e.getSource().getMsgId(),
                String.format("%.1f", e.getOriginalDamage()), String.format("%.1f", e.getNewDamage()),
                String.format("%.1f", victim.getHealth()), String.format("%.0f", victim.getMaxHealth()));
    }

    @SubscribeEvent
    public static void death(LivingDeathEvent e) {
        if (!ON || e.getEntity().level().isClientSide) return;
        String boss = tag(e.getEntity());
        if (boss != null || e.getEntity() instanceof Player)
            InfinityStones.LOGGER.info("FIGHTLOG t={} DEATH {} by {}", e.getEntity().level().getGameTime(),
                    boss != null ? boss : name(e.getEntity()), tag(e.getSource().getEntity()) != null ? tag(e.getSource().getEntity()) : e.getSource().getMsgId());
    }

    // ------------------------------------------------------------------ simulated melee: /infinity_dev_fight <seconds> [damage]
    private static java.util.UUID who;
    private static int left, cd;
    private static float dmg = 11;
    private static net.minecraft.server.level.ServerLevel level;

    private static Entity target;

    @SubscribeEvent
    public static void cmd(net.neoforged.neoforge.event.RegisterCommandsEvent e) {
        if (!ON) return;
        // /infinity_dev_fight <seconds> <guardian selector> [damage]: the target is resolved like @e, at command time
        e.getDispatcher().register(net.minecraft.commands.Commands.literal("infinity_dev_fight").requires(s -> s.hasPermission(2))
                .then(net.minecraft.commands.Commands.argument("seconds", com.mojang.brigadier.arguments.IntegerArgumentType.integer(0, 1800))
                        .executes(c -> { left = 0; return 1; })
                        .then(net.minecraft.commands.Commands.argument("target", net.minecraft.commands.arguments.EntityArgument.entity())
                                .executes(c -> start(c, 11))
                                .then(net.minecraft.commands.Commands.argument("damage", com.mojang.brigadier.arguments.FloatArgumentType.floatArg(0, 1000))
                                        .executes(c -> start(c, com.mojang.brigadier.arguments.FloatArgumentType.getFloat(c, "damage")))))));
    }

    private static int start(com.mojang.brigadier.context.CommandContext<net.minecraft.commands.CommandSourceStack> c, float d) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        who = c.getSource().getPlayerOrException().getUUID();
        level = c.getSource().getLevel();
        target = net.minecraft.commands.arguments.EntityArgument.getEntity(c, "target");
        left = com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c, "seconds") * 20 / 13;   // one swing every 13 ticks (sword cooldown)
        dmg = d; cd = 0;
        InfinityStones.LOGGER.info("FIGHTDPS start swings={} damage={} target={}", left, d, tag(target) != null ? tag(target) : target.getType().toShortString());
        return 1;
    }

    @SubscribeEvent
    public static void tick(net.neoforged.neoforge.event.tick.ServerTickEvent.Post e) {
        if (!ON || left <= 0 || --cd > 0) return;
        cd = 13;
        Player p = level == null ? null : level.getPlayerByUUID(who);
        if (p == null || !p.isAlive()) { left = 0; InfinityStones.LOGGER.info("FIGHTDPS stop (player gone)"); return; }
        if (target == null || target.isRemoved() || !(target instanceof LivingEntity boss) || !boss.isAlive()) {
            left = 0; InfinityStones.LOGGER.info("FIGHTDPS stop (target gone: {})", target == null ? "null" : target.getRemovalReason());
            return;
        }
        boolean ok = boss.hurt(p.damageSources().playerAttack(p), dmg);
        if (!ok) InfinityStones.LOGGER.info("FIGHTLOG t={} player -> {} REFUSED", p.level().getGameTime(), tag(boss));
        if (--left == 0) InfinityStones.LOGGER.info("FIGHTDPS done");
    }

    private static String name(Entity e) { return e == null ? "-" : e instanceof Player ? "player" : e.getType().toShortString(); }

    /** "titan[p2 a5]" for a guardian, null for anything else. */
    private static String tag(Entity e) {
        if (e instanceof TitanEntity b) return "titan[p" + b.phase() + " a" + b.attack() + "]";
        if (e instanceof ClockmakerEntity b) return "clockmaker[p" + b.phase() + " a" + b.attack() + "]";
        if (e instanceof RiftWardenEntity b) return "rift[p" + b.phase() + " a" + b.attack() + "]";
        if (e instanceof CrimsonWeaverEntity b) return "weaver[p" + b.phase() + " a" + b.attack() + "]";
        if (e instanceof WhisperingOracleEntity b) return "oracle[p" + b.phase() + " a" + b.attack() + "]";
        if (e instanceof HollowWardenEntity) return "hollow";
        return null;
    }
}
