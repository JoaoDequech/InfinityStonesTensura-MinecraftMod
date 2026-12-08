package com.infinitystones.tensura.entity.boss;

import com.infinitystones.tensura.registry.ModEntities;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * The second and third form of every stone (CLAUDE 05/12). Each one is telegraphed (a ring, a line, a mark) before it
 * hurts, so it can be read and dodged; the server owns damage and particles, the client draws the domain on top
 * (HollowWardenDomains, by stone) and the body acting (HollowWardenModel).
 */
final class HollowWardenArsenal {

    private HollowWardenArsenal() {}

    private static final int POWER = 0xA040FF, MIND = 0xFFD040, SPACE = 0x3C8CFF, REALITY = 0xFF2E2E, SOUL = 0xFF8A20, TIME = 0x40FF70;

    /** Extra wind-up sound for the new forms (the domain stinger is played by the caller for every stone). */
    static void windup(HollowWardenEntity w, int atk) {
        switch (atk) {
            case HollowWardenEntity.ATK_METEOR_LEAP -> { w.sfx(HollowWardenSounds.CHARGE_POWER.get(), 4F, 0.8F); w.sfx(BossSounds.t(BossSounds.Theme.HOLLOW, SoundEvents.RAVAGER_ROAR), 3F, 0.5F); }
            case HollowWardenEntity.ATK_PUPPET_STRINGS, HollowWardenEntity.ATK_PSYCHIC_LANCES -> { w.sfx(HollowWardenSounds.MIND_LAMENT.get(), 3F, 1.2F); w.sfx(BossSounds.t(BossSounds.Theme.HOLLOW, SoundEvents.WARDEN_TENDRIL_CLICKS), 3F, 0.4F); }
            case HollowWardenEntity.ATK_GRAVITY_WELL -> w.sfx(HollowWardenSounds.SPACE_CHARGE.get(), 4F, 0.7F);
            case HollowWardenEntity.ATK_MIRROR_LEGION -> { w.sfx(HollowWardenSounds.REALITY_CHARGE.get(), 4F, 0.8F); w.sfx(BossSounds.t(BossSounds.Theme.HOLLOW, SoundEvents.AMETHYST_BLOCK_CHIME), 4F, 0.5F); }
            case HollowWardenEntity.ATK_SOUL_LEGION, HollowWardenEntity.ATK_REAPER_CHAINS -> { w.sfx(BossSounds.t(BossSounds.Theme.HOLLOW, SoundEvents.SOUL_ESCAPE), 4F, 0.4F); w.sfx(BossSounds.t(BossSounds.Theme.HOLLOW, SoundEvents.WARDEN_HEARTBEAT), 4F, 0.5F); }
            case HollowWardenEntity.ATK_TEMPEST -> { w.sfx(HollowWardenSounds.TIME_CHARGE.get(), 4F, 0.7F); w.sfx(BossSounds.t(BossSounds.Theme.HOLLOW, SoundEvents.LIGHTNING_BOLT_THUNDER), 2F, 0.5F); }
            case HollowWardenEntity.ATK_REWIND -> w.sfx(HollowWardenSounds.TIME_CHARGE.get(), 4F, 1.3F);
            default -> { }
        }
    }

    // ------------------------------------------------------------------------------------------------ helpers
    private static void deal(HollowWardenEntity w, Player p, float dmg) {
        p.hurt(w.hit(), w.dmgScale() * dmg);
    }

    private static void shove(Player p, Vec3 v) {
        p.setDeltaMovement(v);
        p.hurtMarked = true;
    }

    /** A line of dust from a to b, one puff per `step` blocks. */
    private static void line(HollowWardenEntity w, Vec3 a, Vec3 b, int color, float size, double step) {
        double len = a.distanceTo(b);
        for (double d = 0; d <= len; d += step) w.dust(a.lerp(b, d / len), color, size, 1, 0.02, 0);
    }

    private static double distToSegment(Vec3 p, Vec3 a, Vec3 b) {
        Vec3 ab = b.subtract(a);
        double t = Math.max(0, Math.min(1, p.subtract(a).dot(ab) / ab.lengthSqr()));
        return p.distanceTo(a.add(ab.scale(t)));
    }

    private static Vec3 ground(HollowWardenEntity w, Vec3 at) {
        return w.safeSpot(at, w.position());
    }

    // ------------------------------------------------------------------------------------------------ POWER
    /** Meteor Leap: it springs into the sky toward you, hangs, and comes down like a falling star. */
    static void meteorLeap(HollowWardenEntity w, LivingEntity target) {
        Vec3 from = w.position();
        Vec3 to = ground(w, target.position());
        w.sfx(HollowWardenSounds.METEOR_LAUNCH.get(), 5F, 1F);
        w.particle(ParticleTypes.EXPLOSION, from, 4, 1.5, 0);
        w.debris(from, 120, 2.5);
        final int air = 22;
        for (int t = 0; t < air; t += 3) {                                   // landing mark, tightening
            int tt = t;
            w.later(t, () -> {
                double r = 9 - tt * 0.3;
                w.ring(to, r, POWER, (int) (r * 10));
                w.ring(to, 1.2, 0xFFFFFF, 12);
            });
        }
        for (int i = 1; i <= air; i++) {
            double u = i / (double) air;
            double ease = u < 0.5 ? 2 * u * u : 1 - Math.pow(-2 * u + 2, 2) / 2;
            double h = 16 * 4 * u * (1 - u);                                  // parabola, 16 blocks high
            Vec3 p = from.lerp(to, ease).add(0, h, 0);
            w.later(i, () -> {
                w.moveTo(p.x, p.y, p.z, w.getYRot(), w.getXRot());
                w.setDeltaMovement(Vec3.ZERO);
                w.particle(ParticleTypes.SOUL_FIRE_FLAME, p.add(0, 3, 0), 20, 1.0, 0.03);
                w.particle(ParticleTypes.LARGE_SMOKE, p.add(0, 2, 0), 10, 1.2, 0.02);
                w.sparks(p.add(0, 5, 0), POWER, 30, 1.2, 0.1);
            });
        }
        w.later(air - 4, () -> w.sfxAt(to, BossSounds.t(BossSounds.Theme.HOLLOW, SoundEvents.TRIDENT_THUNDER), 4F, 0.5F));
        w.later(air + 1, () -> {
            w.sfx(HollowWardenSounds.METEOR_CRASH.get(), 6F, 1F);
            w.sfx(BossSounds.t(BossSounds.Theme.HOLLOW, SoundEvents.GENERIC_EXPLODE), 4F, 0.5F);
            w.particle(ParticleTypes.EXPLOSION_EMITTER, to, 2, 1.5, 0);
            w.particle(ParticleTypes.FLASH, to.add(0, 1, 0), 2, 0, 0);
            w.debris(to, 400, 5.0);
            w.sparks(to.add(0, 1, 0), POWER, 300, 3.5, 0.9);
            w.particle(ParticleTypes.LAVA, to.add(0, 1, 0), 40, 3, 0.4);
            for (Player p : w.playersIn(to, 8)) {
                deal(w, p, 16F);
                Vec3 out = p.position().subtract(to).multiply(1, 0, 1).normalize();
                shove(p, new Vec3(out.x * 1.8, 1.1, out.z * 1.8));
            }
        });
        for (int k = 1; k <= 3; k++) {                                       // aftershock rings
            int kk = k;
            w.later(air + 1 + k * 5, () -> {
                double r = 4 + kk * 4;
                w.ring(to, r, POWER, (int) (r * 12));
                w.ring(to, r - 0.6, 0xFFFFFF, (int) (r * 8));
                w.sfxAt(to, HollowWardenSounds.IMPACT_POWER.get(), 3F, 0.8F + kk * 0.15F);
                for (Player p : w.playersIn(to, r + 1)) {
                    if (p.position().distanceTo(to) < r - 1.5 || !p.onGround()) continue;   // jump the ring
                    deal(w, p, 6F);
                    shove(p, new Vec3(0, 0.7, 0));
                }
            });
        }
    }

    // ------------------------------------------------------------------------------------------------ MIND
    /** Puppet Strings: golden threads hook into every mind in reach and reel them in, then the gauntlet backhands. */
    static void puppetStrings(HollowWardenEntity w) {
        List<Player> caught = w.playersIn(w.position(), 26);
        w.sfx(HollowWardenSounds.PUPPET_STRINGS.get(), 5F, 1F);
        for (Player p : caught) {
            p.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 70, 0, false, false));
            p.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 90, 0, false, false));
        }
        for (int t = 0; t <= 30; t += 2) {
            int tt = t;
            w.later(t, () -> {
                Vec3 hand = w.position().add(0, 9 * w.getScale(), 0);
                for (Player p : caught) {
                    if (!p.isAlive()) continue;
                    Vec3 head = p.getEyePosition();
                    line(w, hand, head, MIND, 0.9F, 0.6);
                    Vec3 pull = hand.subtract(head).multiply(1, 0, 1).normalize();
                    double k = tt < 6 ? 0.1 : 0.32;
                    shove(p, new Vec3(pull.x * k, 0.06, pull.z * k));
                    w.particle(ParticleTypes.ENCHANT, head, 6, 0.4, 0.4);
                }
            });
        }
        w.later(32, () -> {
            w.sfx(HollowWardenSounds.SWING_HEAVY.get(), 5F, 0.7F);
            w.sfx(BossSounds.t(BossSounds.Theme.HOLLOW, SoundEvents.PLAYER_ATTACK_KNOCKBACK), 4F, 0.5F);
            for (Player p : w.playersIn(w.position(), 7)) {
                deal(w, p, 12F);
                Vec3 out = p.position().subtract(w.position()).multiply(1, 0, 1).normalize();
                shove(p, new Vec3(out.x * 2.4, 0.8, out.z * 2.4));
                w.sparks(p.position().add(0, 1, 0), MIND, 60, 0.6, 0.4);
            }
        });
    }

    /** Psychic Lances: eyes open in the air around you, stare, then each fires a lance through where you stood. */
    static void psychicLances(HollowWardenEntity w) {
        List<Player> ps = w.playersIn(w.position(), 32);
        for (int n = 0; n < Math.min(4, ps.size()); n++) {
            Player p = ps.get(n);
            Vec3 c = p.position();
            for (int i = 0; i < 5; i++) {
                double a = i * Math.PI * 2 / 5 + w.getRandom().nextDouble() * 0.4;
                Vec3 eye = c.add(Math.cos(a) * 8, 4 + w.getRandom().nextDouble() * 3, Math.sin(a) * 8);
                int delay = 14 + i * 4;
                Vec3[] aim = new Vec3[1];
                for (int t = 0; t < delay; t += 2) {                          // the eye stares; the aim locks 6 ticks before
                    int tt = t;
                    w.later(t, () -> {
                        w.dust(eye, MIND, 3.5F, 4, 0.25, 0);
                        w.dust(eye, 0x100804, 2.0F, 1, 0.0, 0);
                        if (tt >= delay - 8 && aim[0] == null) aim[0] = p.position().add(0, 1, 0);
                        Vec3 to = aim[0] != null ? aim[0] : p.position().add(0, 1, 0);
                        line(w, eye, to, aim[0] != null ? 0xFFFFFF : MIND, 0.5F, 1.2);
                    });
                }
                w.later(delay, () -> {
                    Vec3 to = aim[0] != null ? aim[0] : p.position().add(0, 1, 0);
                    Vec3 end = eye.add(to.subtract(eye).normalize().scale(eye.distanceTo(to) + 6));
                    w.sfxAt(eye, HollowWardenSounds.PSYCHIC_LANCE.get(), 3F, 0.9F + w.getRandom().nextFloat() * 0.3F);
                    line(w, eye, end, MIND, 2.2F, 0.35);
                    line(w, eye, end, 0xFFFFFF, 1.0F, 0.5);
                    w.particle(ParticleTypes.END_ROD, end, 20, 0.6, 0.2);
                    for (Player q : w.playersIn(eye, 24)) {
                        if (distToSegment(q.position().add(0, 1, 0), eye, end) < 1.3) {
                            deal(w, q, 7F);
                            q.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30, 2, false, false));
                        }
                    }
                });
            }
        }
    }

    // ------------------------------------------------------------------------------------------------ SPACE
    /** Gravity Well: a black star opens between you; everything is dragged toward it, then it collapses and bursts. */
    static void gravityWell(HollowWardenEntity w, LivingEntity target) {
        Vec3 c = w.position().lerp(target.position(), 0.55).add(0, 2.5, 0);
        w.sfxAt(c, HollowWardenSounds.GRAVITY_WELL.get(), 5F, 1F);
        final int life = 50;
        for (int t = 0; t < life; t++) {
            int tt = t;
            w.later(t, () -> {
                double k = tt / (double) life;
                w.particle(ParticleTypes.REVERSE_PORTAL, c, 30, 4.0 * (1 - k) + 0.5, 0.3);
                if (tt % 2 == 0) {
                    w.dust(c, 0x05030A, 4F, 12, 0.6, 0);
                    w.ring(c.subtract(0, 2.3, 0), 10 * (1 - k) + 1, SPACE, 40);
                    double a = tt * 0.5;
                    for (int arm = 0; arm < 3; arm++) {                         // accretion spiral
                        double aa = a + arm * Math.PI * 2 / 3;
                        for (int s = 0; s < 6; s++) {
                            double r = 1.5 + s * 1.2;
                            w.dust(c.add(Math.cos(aa + s * 0.5) * r, Math.sin(s * 0.7) * 0.3, Math.sin(aa + s * 0.5) * r), s % 2 == 0 ? SPACE : 0xFFFFFF, 1.6F, 1, 0, 0);
                        }
                    }
                }
                for (Player p : w.playersIn(c, 20)) {
                    Vec3 d = c.subtract(p.position());
                    double dist = d.length();
                    if (dist < 0.8) continue;
                    double pull = (1 - dist / 20) * 0.28 + 0.04;
                    Vec3 v = d.normalize().scale(pull);
                    shove(p, p.getDeltaMovement().scale(0.6).add(v.x, Math.max(v.y, 0.02), v.z));
                }
            });
        }
        w.later(life, () -> {
            w.sfxAt(c, HollowWardenSounds.GRAVITY_COLLAPSE.get(), 6F, 1F);
            w.sfxAt(c, BossSounds.t(BossSounds.Theme.HOLLOW, SoundEvents.WARDEN_SONIC_BOOM), 4F, 0.6F);
            w.particle(ParticleTypes.EXPLOSION_EMITTER, c, 2, 1, 0);
            w.particle(ParticleTypes.FLASH, c, 2, 0, 0);
            w.sparks(c, SPACE, 400, 4, 1.2);
            w.particle(ParticleTypes.PORTAL, c, 300, 3, 2);
            for (int r = 2; r <= 14; r += 3) w.ring(c.subtract(0, 2.3, 0), r, r % 2 == 0 ? SPACE : 0xFFFFFF, r * 10);
            for (Player p : w.playersIn(c, 7)) {
                deal(w, p, 14F);
                Vec3 out = p.position().subtract(c).normalize();
                shove(p, new Vec3(out.x * 2.6, 1.0, out.z * 2.6));
            }
        });
    }

    // ------------------------------------------------------------------------------------------------ REALITY
    /**
     * Mirror Legion: it shatters into three smaller copies that scatter around you. All three fight; the false ones
     * break at the first touch. Hit the true one and the lie collapses. Lasts 20 s at most.
     */
    static void mirrorLegion(HollowWardenEntity w, LivingEntity target) {
        if (!(w.level() instanceof ServerLevel sl) || w.isDecoy()) return;
        w.sfx(HollowWardenSounds.MIRROR_SPLIT.get(), 6F, 1F);
        w.sfx(BossSounds.t(BossSounds.Theme.HOLLOW, SoundEvents.GLASS_BREAK), 5F, 0.5F);
        w.particle(ParticleTypes.FLASH, w.core(), 2, 0, 0);
        w.sparks(w.core(), REALITY, 400, 3, 0.9);
        Vec3 c = target.position();
        double base = w.getRandom().nextDouble() * Math.PI * 2;
        int realSlot = w.getRandom().nextInt(3);
        w.legionLeft = 400;
        setSize(w, 0.55);
        for (int i = 0; i < 3; i++) {
            double a = base + i * Math.PI * 2 / 3;
            Vec3 at = ground(w, c.add(Math.cos(a) * 10, 0, Math.sin(a) * 10));
            w.sparks(at.add(0, 3, 0), REALITY, 160, 1.5, 0.5);
            w.particle(ParticleTypes.REVERSE_PORTAL, at.add(0, 2, 0), 60, 1.2, 0.3);
            if (i == realSlot) {
                w.teleportTo(at.x, at.y, at.z);
                continue;
            }
            HollowWardenEntity d = ModEntities.HOLLOW_WARDEN.get().create(sl);
            if (d == null) continue;
            d.moveTo(at.x, at.y, at.z, w.getYRot(), 0);
            d.introduced = true;
            d.decoyOwner = w.getUUID();
            d.decoyLife = 400;
            d.setDecoyFlag();
            d.setArenaCenter(w.getArenaCenter() != null ? w.getArenaCenter() : w.blockPosition());
            d.setHealth(w.getHealth());
            d.setTarget(target);
            d.copyPhase(w);
            setSize(d, 0.55);
            sl.addFreshEntity(d);
        }
    }

    static void setSize(HollowWardenEntity w, double s) {
        var att = w.getAttribute(Attributes.SCALE);
        if (att != null) att.setBaseValue(s);
    }

    /** A false copy breaks: shards, a hollow laugh. `struck` = a player found it. */
    static void shatter(HollowWardenEntity d, boolean struck) {
        if (d.isRemoved()) return;
        d.sfx(HollowWardenSounds.MIRROR_SHATTER.get(), 5F, struck ? 1F : 1.3F);
        d.sfx(BossSounds.t(BossSounds.Theme.HOLLOW, SoundEvents.GLASS_BREAK), 4F, 0.6F);
        d.sparks(d.core(), REALITY, 220, 1.4, 0.7);
        d.particle(ParticleTypes.ITEM_SNOWBALL, d.core(), 40, 1.2, 0.3);
        d.particle(ParticleTypes.SMOKE, d.core(), 40, 1.2, 0.05);
        d.discard();
    }

    /** The legion ends: the true one grows back to full size, any false copy left breaks. */
    static void endLegion(HollowWardenEntity w) {
        if (!(w.level() instanceof ServerLevel sl)) return;
        setSize(w, 1.0);
        w.sfx(HollowWardenSounds.REALITY_BEAM.get(), 4F, 0.6F);
        w.sparks(w.core(), REALITY, 200, 2.5, 0.6);
        for (HollowWardenEntity d : sl.getEntitiesOfClass(HollowWardenEntity.class, w.getBoundingBox().inflate(64), HollowWardenEntity::isDecoy))
            if (w.getUUID().equals(d.decoyOwner)) shatter(d, false);
    }

    // ------------------------------------------------------------------------------------------------ SOUL
    /** Soul Legion: eight wailing skulls of the fallen pour out of its chest and hunt whoever is closest. */
    static void soulLegion(HollowWardenEntity w) {
        w.sfx(HollowWardenSounds.SOUL_LEGION.get(), 6F, 1F);
        int n = 8;
        Vec3[] pos = new Vec3[n];
        Vec3[] vel = new Vec3[n];
        boolean[] dead = new boolean[n];
        for (int i = 0; i < n; i++) {
            double a = i * Math.PI * 2 / n;
            pos[i] = w.core().add(Math.cos(a) * 2, 0, Math.sin(a) * 2);
            vel[i] = new Vec3(Math.cos(a) * 0.6, 0.35, Math.sin(a) * 0.6);
        }
        for (int t = 0; t < 80; t++) {
            int tt = t;
            w.later(t, () -> {
                for (int i = 0; i < n; i++) {
                    if (dead[i]) continue;
                    Player best = null;
                    double bd = 40;
                    for (Player p : w.playersIn(pos[i], 40)) {
                        double d = p.position().distanceTo(pos[i]);
                        if (d < bd) { bd = d; best = p; }
                    }
                    if (best != null && tt > 8) {                            // they spread first, then hunt, turning slowly
                        Vec3 want = best.getEyePosition().subtract(0, 0.4, 0).subtract(pos[i]).normalize().scale(0.55);
                        vel[i] = vel[i].scale(0.86).add(want.scale(0.14));
                    } else vel[i] = vel[i].scale(0.95);
                    pos[i] = pos[i].add(vel[i]);
                    w.particle(ParticleTypes.SOUL_FIRE_FLAME, pos[i], 4, 0.15, 0.01);
                    w.particle(ParticleTypes.SOUL, pos[i], 1, 0.1, 0.02);
                    w.dust(pos[i], SOUL, 2.6F, 2, 0.12, 0);
                    w.dust(pos[i].add(vel[i].scale(-1.2)), 0x2A1408, 1.8F, 1, 0.08, 0);
                    if (tt % 10 == i % 10) w.sfxAt(pos[i], BossSounds.t(BossSounds.Theme.HOLLOW, SoundEvents.GHAST_SCREAM), 0.6F, 0.4F + i * 0.05F);
                    if (best != null && best.getEyePosition().subtract(0, 0.5, 0).distanceTo(pos[i]) < 1.4) {
                        dead[i] = true;
                        deal(w, best, 5F);
                        best.addEffect(new MobEffectInstance(MobEffects.WITHER, 60, 1, false, true));
                        w.sfxAt(pos[i], BossSounds.t(BossSounds.Theme.HOLLOW, SoundEvents.SOUL_ESCAPE), 2F, 0.6F);
                        w.sparks(pos[i], SOUL, 50, 0.5, 0.3);
                    }
                }
            });
        }
    }

    /** Reaper Chains: soul chains snap onto everyone in reach, hold, then it hauls them in and feeds on them. */
    static void reaperChains(HollowWardenEntity w) {
        List<Player> bound = new ArrayList<>(w.playersIn(w.position(), 22));
        w.sfx(HollowWardenSounds.REAPER_CHAINS.get(), 5F, 1F);
        for (int t = 0; t <= 36; t += 2) {
            int tt = t;
            w.later(t, () -> {
                Vec3 from = w.core();
                for (Player p : bound) {
                    if (!p.isAlive()) continue;
                    Vec3 to = p.position().add(0, 1, 0);
                    double reach = Math.min(1, tt / 8.0);                      // the chain flies out, then stays taut
                    Vec3 tip = from.lerp(to, reach);
                    double len = from.distanceTo(tip);
                    for (double d = 0; d < len; d += 0.5) {
                        Vec3 q = from.lerp(tip, d / len);
                        w.dust(q, ((int) (d * 2)) % 2 == 0 ? 0x3A3640 : 0x6A6672, 1.3F, 1, 0, 0);
                    }
                    if (tt % 4 == 0) w.particle(ParticleTypes.SOUL_FIRE_FLAME, tip, 3, 0.2, 0.02);
                    if (tt == 8) {
                        p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30, 3, false, false));
                        w.sfxAt(to, BossSounds.t(BossSounds.Theme.HOLLOW, SoundEvents.CHAIN_PLACE), 3F, 0.5F);
                    }
                }
            });
        }
        w.later(38, () -> {
            w.sfx(BossSounds.t(BossSounds.Theme.HOLLOW, SoundEvents.CHAIN_BREAK), 5F, 0.4F);
            w.sfx(HollowWardenSounds.SOUL_DRAIN.get(), 5F, 0.8F);
            for (Player p : bound) {
                if (!p.isAlive() || p.distanceTo(w) > 30) continue;
                Vec3 in = w.position().subtract(p.position()).multiply(1, 0, 1).normalize();
                shove(p, new Vec3(in.x * 2.2, 0.6, in.z * 2.2));
                deal(w, p, 8F);
                w.heal(6F * w.dmgScale());
                w.sparks(p.position().add(0, 1, 0), SOUL, 80, 0.6, 0.5);
            }
        });
    }

    // ------------------------------------------------------------------------------------------------ TIME
    /**
     * Tempest: it tears the sky's own weather loose. The arena goes dark, rain lashes down and lightning hunts the
     * players; every strike is marked a heartbeat before it falls (aimed where you are going, not where you are).
     */
    static void tempest(HollowWardenEntity w) {
        if (!(w.level() instanceof ServerLevel sl)) return;
        w.sfx(HollowWardenSounds.TEMPEST.get(), 6F, 1F);
        Vec3 c = w.position();
        for (int t = 0; t < 90; t += 2) {                                    // rain over the arena, wind-bent
            w.later(t, () -> {
                for (int k = 0; k < 40; k++) {
                    double x = c.x + (w.getRandom().nextDouble() - 0.5) * 50, z = c.z + (w.getRandom().nextDouble() - 0.5) * 50;
                    sl.sendParticles(ParticleTypes.FALLING_WATER, x, c.y + 18, z, 1, 0.3, 4, 0.3, 0);
                }
                sl.sendParticles(ParticleTypes.CLOUD, c.x, c.y + 24, c.z, 25, 20, 1, 20, 0.01);
            });
        }
        int strikes = 12;
        for (int s = 0; s < strikes; s++) {
            int at = 10 + s * 6;
            w.later(at, () -> {
                List<Player> ps = w.playersIn(c, 36);
                Vec3 mark;
                if (!ps.isEmpty() && w.getRandom().nextFloat() < 0.75F) {
                    Player p = ps.get(w.getRandom().nextInt(ps.size()));
                    Vec3 lead = p.getDeltaMovement().multiply(1, 0, 1).scale(12);
                    mark = ground(w, p.position().add(lead));
                } else mark = ground(w, c.add((w.getRandom().nextDouble() - 0.5) * 36, 0, (w.getRandom().nextDouble() - 0.5) * 36));
                for (int t = 0; t < 12; t += 2) {
                    int tt = t;
                    w.later(t, () -> { w.ring(mark, 2.6 - tt * 0.1, TIME, 18); w.ring(mark, 0.6, 0xFFFFFF, 6); });
                }
                w.later(12, () -> {
                    LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(sl);
                    if (bolt != null) {
                        bolt.moveTo(mark);
                        bolt.setVisualOnly(true);                             // no fire, no griefing: damage is ours
                        sl.addFreshEntity(bolt);
                    }
                    w.sparks(mark.add(0, 1, 0), TIME, 80, 1.2, 0.6);
                    w.particle(ParticleTypes.ELECTRIC_SPARK, mark.add(0, 1, 0), 60, 1.5, 0.5);
                    for (Player q : w.playersIn(mark, 2.6)) {
                        deal(w, q, 9F);
                        shove(q, new Vec3(0, 0.6, 0));
                    }
                });
            });
        }
    }

    /**
     * Rewind: a clock mark appears where each player stands. Three seconds later time snaps back: anyone who is not
     * standing on their own mark is dragged back to it through the stopped seconds, and pays for it.
     */
    static void rewind(HollowWardenEntity w) {
        w.sfx(HollowWardenSounds.REWIND.get(), 5F, 1F);
        for (Player p : w.playersIn(w.position(), 32)) {
            Vec3 mark = p.position();
            List<Vec3> trail = new ArrayList<>();
            for (int t = 0; t < 60; t++) {
                int tt = t;
                w.later(t, () -> {
                    if (tt % 3 == 0) trail.add(p.position());
                    if (tt % 2 == 0) {
                        double r = 2.2 - tt / 60.0 * 1.2;                        // the clock face shrinks: hurry
                        w.ring(mark, r, TIME, 22);
                        double hand = -tt * 0.35;
                        line(w, mark.add(0, 0.25, 0), mark.add(Math.cos(hand) * r, 0.25, Math.sin(hand) * r), 0xFFFFFF, 0.8F, 0.3);
                        w.dust(mark.add(0, 1, 0), TIME, 1.2F, 2, 0.3, 0);       // a ghost of you, waiting there
                    }
                });
            }
            w.later(60, () -> {
                if (!p.isAlive() || p.level() != w.level()) return;
                if (p.position().distanceTo(mark) < 1.6) {                    // came back in time: spared
                    w.sfxAt(mark, BossSounds.t(BossSounds.Theme.HOLLOW, SoundEvents.AMETHYST_BLOCK_CHIME), 3F, 1.6F);
                    return;
                }
                for (int i = trail.size() - 1; i >= 0; i -= 2) w.dust(trail.get(i).add(0, 1, 0), TIME, 2F, 4, 0.2, 0);   // the path unwinds
                w.sfxAt(p.position(), HollowWardenSounds.TIME_FREEZE.get(), 3F, 1.5F);
                p.teleportTo(mark.x, mark.y, mark.z);
                p.setDeltaMovement(Vec3.ZERO);
                p.hurtMarked = true;
                deal(w, p, 8F);
                w.freeze(p, 20);
                w.particle(ParticleTypes.FLASH, mark.add(0, 1, 0), 1, 0, 0);
                w.sparks(mark.add(0, 1, 0), TIME, 120, 0.8, 0.5);
            });
        }
    }
}
