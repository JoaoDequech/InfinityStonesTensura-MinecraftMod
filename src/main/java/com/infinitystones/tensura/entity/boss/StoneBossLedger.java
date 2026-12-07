package com.infinitystones.tensura.entity.boss;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * World record for the stone guardians: which stones have already been released (once per world), and the seats
 * (original holders in the structures) emptied while their guardian lives.
 */
public final class StoneBossLedger extends SavedData {
    private static final String ID = "infinity_stone_guardians";
    private final CompoundTag dropped = new CompoundTag();
    private final List<Seat> seats = new ArrayList<>();

    /** An emptied holder: the stone item it held is kept here until the guardian falls. */
    public record Seat(String stone, String dim, UUID holder, String slot, Vec3 pos, Tag item, boolean[] filled) {}

    public static StoneBossLedger get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(StoneBossLedger::new, StoneBossLedger::load, null), ID);
    }

    public boolean isClaimed(String stone) { return dropped.getBoolean(stone); }

    /** Marks the stone as released; true only the first time. */
    public boolean claim(String stone) {
        if (dropped.getBoolean(stone)) return false;
        dropped.putBoolean(stone, true);
        setDirty();
        return true;
    }

    /** Lab only (dev command): forget that the stone was released, so new seats seal again. */
    public void devUnclaim(String stone) { dropped.remove(stone); setDirty(); }

    public void addSeat(String stone, String dim, UUID holder, String slot, Vec3 pos, Tag item) {
        seats.add(new Seat(stone, dim, holder, slot, pos, item, new boolean[]{false}));
        setDirty();
    }

    /** Unfilled seats of a stone. */
    public List<Seat> seats(String stone) {
        List<Seat> out = new ArrayList<>();
        for (Seat s : seats) if (!s.filled[0] && s.stone.equals(stone)) out.add(s);
        return out;
    }

    /** Every seat of a stone, filled or not: where its rite can be performed (a guardian can always be called again). */
    public List<Seat> altars(String stone) {
        List<Seat> out = new ArrayList<>();
        for (Seat s : seats) if (s.stone.equals(stone)) out.add(s);
        return out;
    }

    public void fillSeat(Seat s) { s.filled[0] = true; setDirty(); }

    /** Moves a seat to a new holder (the stone's pillar in its guardian's temple). */
    public void moveSeat(Seat old, UUID holder, String slot, Vec3 pos) {
        int i = seats.indexOf(old);
        if (i < 0) return;
        seats.set(i, new Seat(old.stone, old.dim, holder, slot, pos, old.item, old.filled));
        setDirty();
    }

    // guardian temples: protected boxes (no block can change inside while their stone is unclaimed)
    public record Forge(String stone, String dim, int x0, int y0, int z0, int x1, int y1, int z1, int ox, int oy, int oz, int rot) {
        public boolean contains(String d, net.minecraft.core.BlockPos p) {
            return dim.equals(d) && p.getX() >= x0 && p.getX() <= x1 && p.getY() >= y0 && p.getY() <= y1 && p.getZ() >= z0 && p.getZ() <= z1;
        }
    }
    private final List<Forge> forges = new ArrayList<>();
    public List<Forge> forges() { return forges; }
    public void addForge(Forge f) { forges.add(f); setDirty(); }
    /** Lab only: forget this stone's temples in a dimension (so it can be attached again). */
    public int devForgetForges(String stone, String dim) {
        int n = forges.size(); forges.removeIf(f -> f.stone.equals(stone) && f.dim.equals(dim)); setDirty(); return n - forges.size();
    }

    /** True when this block belongs to a guardian temple whose stone has not been released yet. */
    public boolean locked(String dim, net.minecraft.core.BlockPos p) {
        for (Forge f : forges) if (!isClaimed(f.stone) && f.contains(dim, p)) return true;
        return false;
    }

    // names of the players each guardian has killed in this world (its diary lists them)
    private final CompoundTag kills = new CompoundTag();

    public void addKill(String boss, String name) {
        net.minecraft.nbt.ListTag l = kills.getList(boss, Tag.TAG_STRING);
        l.add(net.minecraft.nbt.StringTag.valueOf(name));
        while (l.size() > 60) l.remove(0);
        kills.put(boss, l);
        setDirty();
    }

    public List<String> kills(String boss) {
        List<String> out = new java.util.ArrayList<>();
        for (Tag t : kills.getList(boss, Tag.TAG_STRING)) out.add(t.getAsString());
        return out;
    }

    private static StoneBossLedger load(CompoundTag tag, HolderLookup.Provider registries) {
        StoneBossLedger l = new StoneBossLedger();
        l.dropped.merge(tag.getCompound("dropped"));
        l.kills.merge(tag.getCompound("kills"));
        for (Tag t : tag.getList("seats", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) t;
            l.seats.add(new Seat(c.getString("stone"), c.getString("dim"), c.getUUID("holder"), c.getString("slot"),
                    new Vec3(c.getDouble("x"), c.getDouble("y"), c.getDouble("z")), c.get("item"), new boolean[]{c.getBoolean("filled")}));
        }
        for (Tag t : tag.getList("forges", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) t;
            int[] bb = c.getIntArray("box");
            if (bb.length == 10) l.forges.add(new Forge(c.getString("stone"), c.getString("dim"), bb[0], bb[1], bb[2], bb[3], bb[4], bb[5], bb[6], bb[7], bb[8], bb[9]));
        }
        return l;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.put("dropped", dropped.copy());
        tag.put("kills", kills.copy());
        ListTag list = new ListTag();
        for (Seat s : seats) {
            CompoundTag c = new CompoundTag();
            c.putString("stone", s.stone); c.putString("dim", s.dim); c.putUUID("holder", s.holder); c.putString("slot", s.slot);
            c.putDouble("x", s.pos.x); c.putDouble("y", s.pos.y); c.putDouble("z", s.pos.z);
            if (s.item != null) c.put("item", s.item.copy());
            c.putBoolean("filled", s.filled[0]);
            list.add(c);
        }
        tag.put("seats", list);
        ListTag fl = new ListTag();
        for (Forge f : forges) {
            CompoundTag c = new CompoundTag();
            c.putString("stone", f.stone); c.putString("dim", f.dim);
            c.putIntArray("box", new int[]{f.x0, f.y0, f.z0, f.x1, f.y1, f.z1, f.ox, f.oy, f.oz, f.rot});
            fl.add(c);
        }
        tag.put("forges", fl);
        return tag;
    }
}
