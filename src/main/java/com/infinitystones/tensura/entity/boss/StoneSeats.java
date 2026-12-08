package com.infinitystones.tensura.entity.boss;

import com.infinitystones.tensura.InfinityStones;
import com.infinitystones.tensura.skill.ability.extra.Fx;
import com.infinitystones.tensura.skill.ability.extra.fx.FxNet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import org.joml.Vector3f;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * The seat of each Infinity Stone in its original structure (the armor stand or item frame that held it in the base
 * mod). While its guardian lives, the seat is empty and only a hologram of the stone hangs there: no item, nothing to
 * take. When the guardian dies for the first time in the world, the stone tears out of its body, flies as a comet of its
 * own colour to the seat and becomes the real item again, in the holder, exactly as the base mod placed it.
 */
@EventBusSubscriber(modid = InfinityStones.MOD_ID)
public final class StoneSeats {
    private StoneSeats() {}

    /** One stone: its key, the item the structure holds, the structure, its colour. */
    public record Stone(String key, ResourceLocation item, ResourceLocation structure, int color) {
        Item asItem() { return BuiltInRegistries.ITEM.get(item); }
    }

    public static final Stone POWER = new Stone("power", InfinityStones.id("orb"), InfinityStones.id("morag_temple"), 0xA040FF);
    public static final Stone TIME = new Stone("time", InfinityStones.id("eye_of_agamotto"), InfinityStones.id("sanctum"), 0x40FF70);
    public static final Stone SPACE = new Stone("space", InfinityStones.id("tesseract"), InfinityStones.id("norse_village"), 0x3C8CFF);
    public static final Stone REALITY = new Stone("reality", InfinityStones.id("aether"), InfinityStones.id("aether"), 0xFF2E2E);
    public static final Stone MIND = new Stone("mind", InfinityStones.id("scepter"), InfinityStones.id("sanctuary"), 0xFFD040);
    public static final Stone[] ALL = {POWER, TIME, SPACE, REALITY, MIND};

    private static final String TAG_SEAT = "infinity_seat", TAG_HOLO = "infinity_holo";

    @Nullable
    private static Stone stoneOf(ItemStack s) {
        if (s.isEmpty()) return null;
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(s.getItem());
        for (Stone st : ALL) if (st.item.equals(id)) return st;
        return null;
    }

    private static boolean inStructure(ServerLevel l, BlockPos p, ResourceLocation id) {
        Structure s = l.registryAccess().registryOrThrow(Registries.STRUCTURE).get(ResourceKey.create(Registries.STRUCTURE, id));
        return s != null && l.structureManager().getStructureWithPieceAt(p, s).isValid();
    }

    // ------------------------------------------------------------------ sealing the original holder

    private record Pending(ServerLevel level, Entity holder, Stone stone, String slot) {}
    private static final List<Pending> TO_SEAL = new ArrayList<>();

    @SubscribeEvent
    public static void onJoin(EntityJoinLevelEvent e) {
        if (!(e.getLevel() instanceof ServerLevel l)) return;
        Entity en = e.getEntity();
        if (en.getTags().contains("infinity_flight")) { e.setCanceled(true); return; }
        if (en.getTags().contains(TAG_HOLO) && staleHologram(l, en)) { e.setCanceled(true); return; }   // a flight cut short by a restart: its stone already sits on the altar
        if (en.getTags().contains(TAG_SEAT)) return;
        if (en instanceof ArmorStand as) {
            for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.MAINHAND}) {
                Stone st = stoneOf(as.getItemBySlot(slot));
                if (st != null) { TO_SEAL.add(new Pending(l, en, st, slot.getName())); return; }
            }
        } else if (en instanceof ItemFrame f) {
            Stone st = stoneOf(f.getItem());
            if (st != null) TO_SEAL.add(new Pending(l, en, st, "frame"));
        }
    }

    /** A stone hologram with no open seat under it: its seat moved to the guardian's hall, or the stone already came home. */
    private static boolean staleHologram(ServerLevel l, Entity holo) {
        String dim = l.dimension().location().toString();
        for (String tag : holo.getTags()) {
            if (!tag.startsWith(TAG_HOLO + "_")) continue;
            for (StoneBossLedger.Seat s : StoneBossLedger.get(l.getServer()).seats(tag.substring(TAG_HOLO.length() + 1)))
                if (s.dim().equals(dim) && s.pos().distanceToSqr(holo.position()) < 1.0) return false;
            return true;
        }
        return false;
    }

    /** Lab only: stands and frames near the player that hold a stone are sealed again, as if they had just loaded. */
    public static int devReseal(ServerLevel l, Vec3 near) {
        int n = 0;
        for (Entity en : l.getEntities((Entity) null, new net.minecraft.world.phys.AABB(near, near).inflate(96), x -> x instanceof ArmorStand || x instanceof ItemFrame)) {
            en.removeTag(TAG_SEAT);
            int before = TO_SEAL.size();
            onJoin(new EntityJoinLevelEvent(en, l));
            n += TO_SEAL.size() - before;
        }
        return n;
    }

    /** Sealing happens one tick later: structure checks and new entities are not safe inside the join event. */
    private static void sealPending(ServerLevel l) {
        TO_SEAL.removeIf(p -> {
            if (p.level != l) return false;
            if (!p.holder.isAlive() || p.holder.getTags().contains(TAG_SEAT)) return true;
            if (!p.holder.isInvisible() && !(p.holder instanceof ItemFrame) && !(p.stone == TIME)) return true;  // a player's own stand
            if (!inStructure(l, p.holder.blockPosition(), p.stone.structure)) return true;
            ItemStack taken;
            if (p.holder instanceof ArmorStand as) { EquipmentSlot s = EquipmentSlot.byName(p.slot); taken = as.getItemBySlot(s); as.setItemSlot(s, ItemStack.EMPTY); }
            else { ItemFrame f = (ItemFrame) p.holder; taken = f.getItem(); f.setItem(ItemStack.EMPTY, false); }
            p.holder.addTag(TAG_SEAT);
            StoneBossLedger led = StoneBossLedger.get(l.getServer());
            if (led.isClaimed(p.stone.key)) return true;   // one stone per world: it is already out there, this copy just vanishes
            Vec3 at = holoPos(p.holder, p.slot);
            led.addSeat(p.stone.key, l.dimension().location().toString(), p.holder.getUUID(), p.slot, at, taken.save(l.registryAccess()));
            spawnHologram(l, p.stone, at);
            return true;
        });
    }

    private static Vec3 holoPos(Entity holder, String slot) {
        if (holder instanceof ItemFrame f) return Vec3.atCenterOf(f.getPos()).add(Vec3.atLowerCornerOf(f.getDirection().getNormal()).scale(0.25));
        return holder.position().add(0, slot.equals("head") ? 1.85 : slot.equals("chest") ? 1.35 : 0.9, 0);
    }

    static void spawnHologram(ServerLevel l, Stone st, Vec3 at) {
        Entity d = display(l, st, at, 0.7F);
        if (d == null) return;
        d.addTag(TAG_HOLO);
        d.addTag(TAG_HOLO + "_" + st.key);
        l.addFreshEntity(d);
    }

    /** A glowing, always-lit picture of the stone (not yet added to the level). */
    @Nullable
    private static Entity display(ServerLevel l, Stone st, Vec3 at, float scale) {
        Entity d = EntityType.ITEM_DISPLAY.create(l);
        if (d == null) return null;
        CompoundTag t = new CompoundTag();
        CompoundTag item = new CompoundTag();
        item.putString("id", st.item.toString());
        item.putInt("count", 1);
        t.put("item", item);
        t.putString("billboard", "vertical");
        t.putInt("glow_color_override", st.color);
        CompoundTag br = new CompoundTag(); br.putInt("sky", 15); br.putInt("block", 15);
        t.put("brightness", br);
        CompoundTag tr = new CompoundTag();
        tr.put("scale", floats(scale, scale, scale));
        t.putInt("teleport_duration", 2);   // the client glides between positions, so a flying stone moves smoothly
        tr.put("translation", floats(0, 0, 0));
        tr.put("left_rotation", floats(0, 0, 0, 1));
        tr.put("right_rotation", floats(0, 0, 0, 1));
        t.put("transformation", tr);
        d.load(merge(d.saveWithoutId(new CompoundTag()), t));
        d.setPos(at.x, at.y, at.z);
        d.setGlowingTag(true);
        return d;
    }

    private static ListTag floats(float... v) { ListTag l = new ListTag(); for (float f : v) l.add(net.minecraft.nbt.FloatTag.valueOf(f)); return l; }
    private static CompoundTag merge(CompoundTag a, CompoundTag b) { a.merge(b); return a; }

    // ------------------------------------------------------------------ queries used by the rites

    /** The unfilled seat of this stone closest to pos in the same level, within r blocks; null if none. */
    @Nullable
    public static StoneBossLedger.Seat seatNear(ServerLevel l, Stone st, Vec3 pos, double r) {
        StoneBossLedger.Seat best = null;
        double bd = r * r;
        for (StoneBossLedger.Seat s : StoneBossLedger.get(l.getServer()).seats(st.key)) {
            if (!s.dim().equals(l.dimension().location().toString())) continue;
            double d = s.pos().distanceToSqr(pos);
            if (d <= bd) { bd = d; best = s; }
        }
        return best;
    }

    /** The nearest altar of a stone within r, even after its stone came home (rites work again after every kill). */
    @javax.annotation.Nullable
    public static StoneBossLedger.Seat altarNear(ServerLevel l, Stone st, Vec3 pos, double r) {
        StoneBossLedger.Seat best = null;
        double bd = r * r;
        for (StoneBossLedger.Seat s : StoneBossLedger.get(l.getServer()).altars(st.key)) {
            if (!s.dim().equals(l.dimension().location().toString())) continue;
            double d = s.pos().distanceToSqr(pos);
            if (d <= bd) { bd = d; best = s; }
        }
        return best;
    }

    // ------------------------------------------------------------------ the stone returns

    private record Flight(ServerLevel level, Stone stone, Vec3 from, StoneBossLedger.Seat seat, int[] age, int dur, @Nullable Entity gem) {}
    private static final List<Flight> FLIGHTS = new ArrayList<>();

    /**
     * Called when a guardian dies. The first time per world: the stone bursts out of the body and flies to its seat
     * (falls back to a ceremonial drop at the body when the world has no seat for it, e.g. a temple looted before
     * this version). Later kills: nothing, the stone is already out in the world.
     */
    public static void release(ServerLevel l, Stone st, Vec3 from) {
        StoneBossLedger led = StoneBossLedger.get(l.getServer());
        if (!led.claim(st.key)) return;
        StoneBossLedger.Seat seat = seatNear(l, st, from, 512);
        if (seat == null) {
            // no altar left for it in this world: an indestructible stand rises where the guardian fell and keeps the stone
            Vec3 at = from.add(0, -0.6, 0);
            led.addSeat(st.key, l.dimension().location().toString(), new UUID(0, 0), "head", at, new ItemStack(st.asItem()).save(l.registryAccess()));
            seat = seatNear(l, st, at, 1);
            if (seat == null) return;
        }
        // The stone is put on its altar NOW and the world is saved that way: the flight below is only what players
        // see. A restart, an unloaded chunk or a missing stand can never lose the one stone of the world.
        seat = place(l, st, seat);
        int dur = (int) Math.max(50, Math.min(140, seat.pos().distanceTo(from) * 2.2));
        // played in the world, not as a camera film: players keep control and can follow the stone to its altar
        Entity gem = display(l, st, from, 1.1F);
        if (gem != null) { gem.addTag("infinity_flight"); l.addFreshEntity(gem); }
        FLIGHTS.add(new Flight(l, st, from, seat, new int[]{0}, dur, gem));
        FxNet.flare(l, from, 6F, st.color, 22);
        FxNet.shockwave(l, from, 14, st.color, 30);
        FxNet.shake(l, from, 48, 1.2F, 24);
        Fx.sound(l, from, SoundEvents.BEACON_ACTIVATE, 3F, 0.5F);
        Fx.sound(l, from, SoundEvents.GENERIC_EXPLODE.value(), 2F, 0.7F);
        Fx.sound(l, from, SoundEvents.AMETHYST_BLOCK_RESONATE, 3F, 0.5F);
    }

    private static void tickFlights(ServerLevel l) {
        FLIGHTS.removeIf(f -> {
            if (f.level != l) return false;
            int t = ++f.age[0];
            Vec3 to = f.seat.pos();
            int hold = 30;                                    // hangs over the body, gathering light, before it leaves
            Vec3 lift = f.from.add(0, 3, 0);
            Vec3 at;
            if (t <= hold) at = f.from.lerp(lift, ease(t / (float) hold));
            else {
                float k = ease((t - hold) / (float) f.dur);
                double arc = Math.min(12, lift.distanceTo(to) * 0.25) * Math.sin(Math.PI * k);
                at = lift.lerp(to, k).add(0, arc, 0);
            }
            if (f.gem != null) f.gem.teleportTo(at.x, at.y - 0.3, at.z);
            var dust = new DustParticleOptions(rgb(f.stone.color), 2.2F);
            l.sendParticles(dust, at.x, at.y, at.z, 6, 0.15, 0.15, 0.15, 0);
            l.sendParticles(ParticleTypes.END_ROD, at.x, at.y, at.z, 2, 0.1, 0.1, 0.1, 0.02);
            if (t % 2 == 0) FxNet.flare(l, at, t <= hold ? 1.2F + t * 0.06F : 1.6F, f.stone.color, 4);
            if (t > hold && t % 4 == 0) Fx.sound(l, at, SoundEvents.AMETHYST_BLOCK_CHIME, 1.6F, 0.6F + (t % 20) / 20F);
            if (t == hold) { Fx.sound(l, at, SoundEvents.FIREWORK_ROCKET_LAUNCH, 2.5F, 0.5F); FxNet.flare(l, at, 4F, 0xFFFFFF, 8); }
            if (t >= hold + f.dur) { if (f.gem != null) f.gem.discard(); fill(l, f); return true; }
            return false;
        });
    }

    /** Puts the stone in its seat's holder (a new indestructible stand if the old one is gone or not loaded) and marks the seat filled. */
    private static StoneBossLedger.Seat place(ServerLevel l, Stone st, StoneBossLedger.Seat seat) {
        StoneBossLedger led = StoneBossLedger.get(l.getServer());
        ItemStack stack = seat.item() instanceof CompoundTag ct ? ItemStack.parseOptional(l.registryAccess(), ct) : ItemStack.EMPTY;
        if (stack.isEmpty()) stack = new ItemStack(st.asItem());
        Entity holder = l.getEntity(seat.holder());
        if (holder instanceof ArmorStand as && as.isAlive()) as.setItemSlot(EquipmentSlot.byName(seat.slot()), stack);
        else if (holder instanceof ItemFrame fr && fr.isAlive()) fr.setItem(stack, false);
        else {
            Vec3 at = seat.pos();
            ArmorStand as = EntityType.ARMOR_STAND.create(l);
            if (as == null) { InfinityStones.LOGGER.error("stone {}: could not create a holder at {}", st.key, at); return seat; }
            as.moveTo(at.x, at.y - 1.85, at.z, 0, 0);   // head at the seat's spot
            as.setInvisible(true); as.setNoGravity(true); as.setInvulnerable(true);
            as.addTag(TAG_SEAT);
            as.setItemSlot(EquipmentSlot.HEAD, stack);
            l.addFreshEntity(as);
            led.moveSeat(seat, as.getUUID(), "head", at);
            for (StoneBossLedger.Seat s2 : led.altars(st.key)) if (s2.holder().equals(as.getUUID())) { seat = s2; break; }
            InfinityStones.LOGGER.info("stone {}: holder missing, new stand at {}", st.key, at);
        }
        led.fillSeat(seat);
        return seat;
    }

    private static void fill(ServerLevel l, Flight f) {
        Vec3 at = f.seat.pos();
        for (Entity d : l.getEntities((Entity) null, new net.minecraft.world.phys.AABB(at, at).inflate(2), d -> d.getTags().contains(TAG_HOLO + "_" + f.stone.key)))
            d.discard();
        PowerForge.unlock(l, at, f.stone);
        FxNet.flare(l, at, 5F, f.stone.color, 20);
        FxNet.flare(l, at, 2F, 0xFFFFFF, 10);
        FxNet.shockwave(l, at, 8, f.stone.color, 24);
        FxNet.pillar(l, FxNet.newId(), at.add(0, -2, 0), 0.8F, 24F, f.stone.color, 40);
        Fx.sound(l, at, SoundEvents.RESPAWN_ANCHOR_SET_SPAWN, 3F, 0.6F);
        Fx.sound(l, at, SoundEvents.BEACON_POWER_SELECT, 3F, 0.5F);
        Fx.sound(l, at, SoundEvents.AMETHYST_CLUSTER_PLACE, 2F, 0.5F);
    }

    // ------------------------------------------------------------------ ambient: the hologram breathes

    @SubscribeEvent
    public static void onLevelTick(LevelTickEvent.Post e) {
        if (!(e.getLevel() instanceof ServerLevel l)) return;
        if (!TO_SEAL.isEmpty()) sealPending(l);
        if (!FLIGHTS.isEmpty()) tickFlights(l);
        if (l.getGameTime() % 10 != 0 || l.players().isEmpty()) return;
        String dim = l.dimension().location().toString();
        for (Stone st : ALL) for (StoneBossLedger.Seat s : StoneBossLedger.get(l.getServer()).seats(st.key)) {
            if (!s.dim().equals(dim) || l.getNearestPlayer(s.pos().x, s.pos().y, s.pos().z, 32, false) == null) continue;
            Vec3 p = s.pos();
            double a = l.getGameTime() * 0.15;
            for (int i = 0; i < 3; i++) {
                double aa = a + i * Math.PI * 2 / 3;
                l.sendParticles(new DustParticleOptions(rgb(st.color), 0.9F), p.x + Math.cos(aa) * 0.6, p.y + Math.sin(a * 0.7 + i) * 0.3, p.z + Math.sin(aa) * 0.6, 1, 0, 0, 0, 0);
            }
            if (l.getGameTime() % 80 == 0) FxNet.runes(l, FxNet.newId(), p.add(0, -0.9, 0), 1.2F, st.color, 70, 1F);
        }
    }

    private static Vector3f rgb(int c) { return new Vector3f((c >> 16 & 255) / 255F, (c >> 8 & 255) / 255F, (c & 255) / 255F); }
    private static float ease(float x) { x = Math.max(0, Math.min(1, x)); return x * x * (3 - 2 * x); }
}
