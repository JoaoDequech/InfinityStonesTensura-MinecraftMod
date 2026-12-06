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

    public void fillSeat(Seat s) { s.filled[0] = true; setDirty(); }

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
        return tag;
    }
}
