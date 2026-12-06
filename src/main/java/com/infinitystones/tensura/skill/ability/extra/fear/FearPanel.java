package com.infinitystones.tensura.skill.ability.extra.fear;

import com.infinitystones.tensura.InfinityStones;
import com.infinitystones.tensura.skill.Stone;
import com.infinitystones.tensura.skill.StoneProgress;
import com.infinitystones.tensura.skill.StoneTier;
import com.infinitystones.tensura.skill.ability.extra.Executions;
import com.infinitystones.tensura.skill.ability.extra.Priv;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetCameraPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.RelativeMovement;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Control room of the fear realm: which casters have the panel open, the panel snapshot and every panel command. */
public final class FearPanel {
    private static final Set<UUID> PANEL = new HashSet<>();

    static void forget(UUID who) { PANEL.remove(who); }

    static void clear() { PANEL.clear(); }

    /** Every 10 ticks: refresh open panels and push one to a caster standing in the booth. */
    static void tick(MinecraftServer s) {
        if (s.getTickCount() % 10 != 0) return;
        for (ServerPlayer c : s.getPlayerList().getPlayers()) {
            if (c.level().dimension() == FearRealm.DIM && !PANEL.contains(c.getUUID()) && FearBooth.inside(c.getX(), c.getY(), c.getZ()) && FearSessions.canCast(c) && !FearSessions.selfLocked(c)) sendPanel(c);
        }
        for (UUID id : new ArrayList<>(PANEL)) {
            ServerPlayer c = FearSessions.player(s, id);
            if (c == null || !FearSessions.canCast(c)) PANEL.remove(id); else sendPanel(c);
        }
    }

    static void request(ServerPlayer p, boolean open) {
        if (!open) { PANEL.remove(p.getUUID()); return; }
        if (!FearSessions.canCast(p)) return;
        if (FearSessions.selfLocked(p)) { sendPanel(p); return; }
        PANEL.add(p.getUUID());
        FearPresets.send(p);
        sendPanel(p);
    }

    private static void sendPanel(ServerPlayer c) {
        MinecraftServer s = c.server;
        List<FearNet.VInfo> vs = new ArrayList<>();
        FearSessions.Watch w = FearSessions.WATCH.get(c.getUUID());
        int fog = 50, dark = 85, sky = 0, weather = 0;
        boolean auto = true;
        boolean first = true;
        List<FearNet.Hl> hl = new ArrayList<>();
        for (FearLive l : FearSessions.LIVE.values()) {
            if (!l.caster.equals(c.getUUID())) continue;
            ServerPlayer v = FearSessions.player(s, l.victim);
            if (v == null) continue;
            int flags = (l.flash ? 1 : 0) | (l.frozen ? 2 : 0) | (l.hunt ? 4 : 0) | (w != null && w.victim.equals(l.victim) ? 8 : 0);
            vs.add(new FearNet.VInfo(l.victim, v.getGameProfile().getName(), v.getHealth(), (int) l.fear, l.scene, l.total / 20, flags, (int) l.battery, l.hud, l.slot));
            for (int i = 0; i < l.rec.list.size(); i++) hl.add(new FearNet.Hl(l.victim, i, l.rec.list.get(i).label, Math.max(0, (l.total - l.rec.list.get(i).at) / 20)));
            if (first || (w != null && w.victim.equals(l.victim))) { fog = l.fog; dark = l.dark; sky = l.sky; weather = l.weather; auto = l.auto; first = false; }
        }
        List<FearNet.Cand> cs = new ArrayList<>();
        for (ServerPlayer o : s.getPlayerList().getPlayers())
            if (o != c && !FearSessions.LIVE.containsKey(o.getUUID()) && o.level().dimension() != FearRealm.DIM) cs.add(new FearNet.Cand(o.getUUID(), o.getGameProfile().getName()));
        FearApi.Scenes sc = FearApi.scenes();
        FearApi.Creatures cr = FearApi.creatures();
        List<FearNet.Cand> au = new ArrayList<>();
        for (Map.Entry<UUID, FearSessions.Watch> en : FearSessions.WATCH.entrySet()) {
            if (en.getValue().mode != FearSessions.AUDIENCE || !FearExtras.isAudience(en.getKey(), c.getUUID())) continue;
            ServerPlayer a = FearSessions.player(s, en.getKey());
            if (a != null) au.add(new FearNet.Cand(a.getUUID(), a.getGameProfile().getName()));
        }
        PacketDistributor.sendToPlayer(c, new FearNet.Panel(vs, cs, auto, sc == null ? List.of() : sc.ids(), cr == null ? List.of() : cr.ids(),
                cr == null ? List.of() : cr.apparitionKinds(), fog, dark, sky, weather, hl.size() > 24 ? hl.subList(hl.size() - 24, hl.size()) : hl, au));
    }

    static void cmd(ServerPlayer c, FearNet.Cmd m) {
        if (m.action() == FearNet.STOP_WATCH) { FearSessions.stopWatch(c); return; }
        if (m.action() == FearNet.ACCEPT || m.action() == FearNet.DECLINE) { FearExtras.answer(c, m.action() == FearNet.ACCEPT); return; }
        if (!FearSessions.canCast(c) || m.arg().length() > 60) return;
        FearLive mine = FearSessions.LIVE.get(c.getUUID());
        if (mine != null && mine.self) {
            boolean ok = c.getUUID().equals(m.target()) && switch (m.action()) {
                case FearNet.AUTO, FearNet.FX, FearNet.SCENE, FearNet.MODE, FearNet.SPAWN, FearNet.DESPAWN, FearNet.ENV, FearNet.PULL, FearNet.APPARITION, FearNet.HUD -> true;
                default -> false;
            };
            if (!ok) return;
        }
        if (m.action() == FearNet.PRESET_DELETE) { FearPresets.delete(c, m.arg()); return; }
        if (m.action() == FearNet.SELF_ENTER) { FearPresets.enter(c, m.arg()); return; }
        MinecraftServer s = c.server;
        ServerPlayer v = FearSessions.player(s, m.target());
        FearLive live = FearSessions.own(c, m.target());
        FearApi.Creatures cr = FearApi.creatures();
        switch (m.action()) {
            case FearNet.SEND -> { if (v != null) FearSessions.send(c, v, m.arg()); }
            case FearNet.RELEASE_ALL -> FearSessions.releaseAllOf(s, c.getUUID());
            case FearNet.BOOTH -> FearBooth.go(c);
            case FearNet.INVITE -> {
                if (v != null) {
                    try { FearExtras.invite(c, v, UUID.fromString(m.arg())); } catch (IllegalArgumentException ignored) { }
                }
            }
            case FearNet.KICK_AUDIENCE -> { if (v != null && FearExtras.isAudience(v.getUUID(), c.getUUID())) FearSessions.stopWatch(v); }
            default -> {
                if (live == null || v == null) break;
                switch (m.action()) {
                    case FearNet.SCENE -> { if (live.state == FearLive.ACTIVE) FearSessions.startScene(live, v, m.arg()); }
                    case FearNet.SPAWN -> {
                        if (cr != null && live.state == FearLive.ACTIVE) {
                            int mode = m.num() == FearApi.HUNT ? FearApi.HUNT : FearApi.SCARE;
                            if (mode == FearApi.HUNT) live.hunt = true;
                            cr.spawn(v.serverLevel(), m.arg(), v, FearSessions.nearby(v, 12), mode);
                            live.scare(10F);
                        }
                    }
                    case FearNet.DESPAWN -> { if (cr != null) { cr.clear(v.getUUID()); live.hunt = false; } }
                    case FearNet.MODE -> {
                        if (cr == null) break;
                        int mode = m.num() == FearApi.HUNT ? FearApi.HUNT : FearApi.SCARE;
                        cr.setMode(v.getUUID(), m.arg().isEmpty() ? null : m.arg(), mode);
                        if (mode == FearApi.HUNT) live.hunt = true; else if (m.arg().isEmpty()) live.hunt = false;
                    }
                    case FearNet.APPARITION -> { if (live.state == FearLive.ACTIVE) FearDirector.apparition(live, v, m.arg().isEmpty() ? null : m.arg()); }
                    case FearNet.FX -> FearDirector.fire(live, v, m.num());
                    case FearNet.ENV -> env(live, m.arg(), m.num());
                    case FearNet.AUTO -> live.auto = m.num() != 0;
                    case FearNet.POV -> { if (live.state == FearLive.ACTIVE) FearSessions.startWatch(c, v, FearSessions.POV); }
                    case FearNet.ORBIT -> { if (live.state == FearLive.ACTIVE) FearSessions.startWatch(c, v, FearSessions.ORBIT); }
                    case FearNet.STEAL -> { FearSessions.stopWatch(c); FearSteal.open(c, v); }
                    case FearNet.KILL -> FearSessions.kill(s, v);
                    case FearNet.HEAL -> { v.setHealth(v.getMaxHealth()); v.getFoodData().setFoodLevel(20); live.fear = 0F; }
                    case FearNet.FREEZE -> {
                        live.frozen = !live.frozen;
                        if (!live.frozen) { v.removeEffect(MobEffects.MOVEMENT_SLOWDOWN); v.removeEffect(MobEffects.JUMP); }
                    }
                    case FearNet.PULL -> FearSessions.release(s, m.target(), true);
                    case FearNet.VOICE -> FearExtras.voice(live, v, m.arg());
                    case FearNet.BATTERY -> FearExtras.battery(live, v, m.num());
                    case FearNet.HUD -> FearExtras.hud(live, v, m.arg(), m.num() != 0);
                    case FearNet.REPLAY -> FearExtras.replay(c, live, m.num());
                    case FearNet.SPLIT -> FearExtras.split(c, live);
                    case FearNet.JOIN -> {
                        try {
                            FearLive other = FearSessions.own(c, UUID.fromString(m.arg()));
                            if (other != null) FearExtras.join(c, live, other);
                        } catch (IllegalArgumentException ignored) { }
                    }
                    default -> { }
                }
            }
        }
        if (PANEL.contains(c.getUUID())) sendPanel(c);
    }

    private static void env(FearLive live, String what, int v) {
        switch (what) {
            case "intensity" -> live.intensity = Mth.clamp(v, 0, 100);
            case "fog" -> live.fog = Mth.clamp(v, 0, 100);
            case "dark" -> live.dark = Mth.clamp(v, 0, 100);
            case "sky" -> live.sky = Mth.clamp(v, 0, 3);
            case "weather" -> live.weather = Mth.clamp(v, 0, 3);
            default -> { }
        }
    }

    private FearPanel() {}
}
