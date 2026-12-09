package com.infinitystones.tensura.compat.create.space;

import com.infinitystones.tensura.InfinityStones;
import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Fold Port: an item hatch on a Fold Ring. Funnels, chutes and hoppers put items in; while the ring's portal is open
 * they go through it in small batches (visibly, through the iris) and come out of the port on the paired ring, where
 * funnels take them. One batch is in flight at a time, each paid like a crossing and checked by the ring's filter and
 * pass mode. Items thrown at the portal still cross on their own, anywhere.
 */
public class FoldPortBlockEntity extends SmartBlockEntity implements IHaveGoggleInformation {
    /** Ticks from the port into the iris; the same again out of the other iris. */
    public static final int LEG = 14;
    static final int BATCH = 16;

    final ItemStackHandler out = new ItemStackHandler(1) { @Override protected void onContentsChanged(int s) { setChanged(); } };
    final ItemStackHandler in = new ItemStackHandler(1) { @Override protected void onContentsChanged(int s) { setChanged(); } };
    /** Slot 0 takes items to send, slot 1 gives the ones that arrived. */
    public final IItemHandler handler = new IItemHandler() {
        @Override public int getSlots() { return 2; }
        @Override public ItemStack getStackInSlot(int s) { return s == 0 ? out.getStackInSlot(0) : in.getStackInSlot(0); }
        @Override public ItemStack insertItem(int s, ItemStack st, boolean sim) { return s == 0 && admitted(st) ? out.insertItem(0, st, sim) : st; }
        @Override public ItemStack extractItem(int s, int n, boolean sim) { return s == 1 ? in.extractItem(0, n, sim) : ItemStack.EMPTY; }
        @Override public int getSlotLimit(int s) { return 64; }
        @Override public boolean isItemValid(int s, ItemStack st) { return s == 0 && admitted(st); }
    };

    /** Only what the ring lets through goes in, so a filtered item stays in the funnel instead of jamming the port. */
    private boolean admitted(ItemStack st) {
        return ring == null || level == null || !(level.getBlockEntity(ring) instanceof FoldControllerBlockEntity c) || c.batchFor(st, 64) > 0;
    }

    /** Leaving batch (drawn from the port into the iris) and the batch on its way here (drawn out of the iris). */
    public ItemStack sent = ItemStack.EMPTY, coming = ItemStack.EMPTY;
    public long sentAt, arriveAt;
    /** The ring this port sits on (synced so the renderer knows where the iris is). */
    @Nullable public BlockPos ring;
    @Nullable public Direction ringFacing;
    private String why = "infinity.port.idle";

    public FoldPortBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) { super(type, pos, state); }

    @Override public void addBehaviours(List<BlockEntityBehaviour> list) {}

    @Override
    protected net.minecraft.world.phys.AABB createRenderBoundingBox() { return new net.minecraft.world.phys.AABB(worldPosition).inflate(5); }

    @Override
    public void tick() {
        super.tick();
        if (!(level instanceof ServerLevel sl)) return;
        long now = level.getGameTime();
        if (!coming.isEmpty() && now >= arriveAt) {
            ItemStack rest = in.insertItem(0, coming, false);
            if (rest.getCount() != coming.getCount()) sound(0.9F);
            coming = rest;
            sendData();
        }
        if (now % 20 == 0 || ring == null && now % 4 == 0) {
            FoldControllerBlockEntity c = findRing();
            BlockPos r = c == null ? null : c.getBlockPos();
            Direction f = c == null ? null : c.facing();
            if (!java.util.Objects.equals(r, ring) || f != ringFacing) { ring = r; ringFacing = f; sendData(); }
        }
        if (now % 4 != 0 || out.getStackInSlot(0).isEmpty() || now - sentAt < LEG) return;
        why = trySend(sl, now);
    }

    /** Sends one batch to the paired ring's port if everything allows it; returns the reason shown on goggles. */
    private String trySend(ServerLevel sl, long now) {
        if (ring == null || !(sl.getBlockEntity(ring) instanceof FoldControllerBlockEntity c) || !c.formed()) return "infinity.port.no_ring";
        if (!c.portalOpen()) return "infinity.port.closed";
        FoldControllerBlockEntity o = c.pairedRing();
        FoldPortBlockEntity target = o == null ? null : o.findPort();
        if (target == null) return "infinity.port.no_target";
        ItemStack st = out.getStackInSlot(0);
        int n = c.batchFor(st, BATCH);
        if (n <= 0) return "infinity.port.filtered";
        ItemStack batch = st.copyWithCount(n);
        if (!target.coming.isEmpty() || target.in.insertItem(0, batch, true).getCount() == batch.getCount()) return "infinity.port.target_full";
        if (!c.payItems(o)) return "infinity.port.no_dust";
        out.extractItem(0, n, false);
        sent = batch.copy(); sentAt = now; sendData(); sound(1.25F);
        target.coming = batch; target.arriveAt = now + 2L * LEG; target.setChanged(); target.sendData();
        return "infinity.port.sending";
    }

    /** The formed ring whose edge this port touches. */
    @Nullable
    FoldControllerBlockEntity findRing() {
        if (level == null) return null;
        for (BlockPos p : BlockPos.betweenClosed(worldPosition.offset(-3, -5, -3), worldPosition.offset(3, 1, 3)))
            if (level.getBlockEntity(p) instanceof FoldControllerBlockEntity c && c.formed() && c.touches(worldPosition)) return c;
        return null;
    }

    private void sound(float pitch) {
        if (level == null) return;
        var ev = SoundEvent.createVariableRangeEvent(InfinityStones.id("fx.fold_cross"));
        level.playSound(null, worldPosition, ev, SoundSource.BLOCKS, 0.3F, pitch);
    }

    void dropContents() {
        if (level == null) return;
        for (ItemStack s : new ItemStack[]{out.getStackInSlot(0), in.getStackInSlot(0), coming})
            if (!s.isEmpty()) net.minecraft.world.Containers.dropItemStack(level, worldPosition.getX() + 0.5, worldPosition.getY() + 0.5, worldPosition.getZ() + 0.5, s.copy());
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tip, boolean sneaking) {
        tip.add(Component.literal("    ").append(Component.translatable("block.infinity.fold_port")).withStyle(ChatFormatting.AQUA));
        tip.add(Component.literal("    ").append(Component.translatable(why)).withStyle(ChatFormatting.GRAY));
        ItemStack o = out.getStackInSlot(0), i = in.getStackInSlot(0);
        if (!o.isEmpty()) tip.add(Component.literal("    ").append(Component.translatable("infinity.port.outgoing", o.getCount(), o.getHoverName())).withStyle(ChatFormatting.DARK_AQUA));
        if (!i.isEmpty()) tip.add(Component.literal("    ").append(Component.translatable("infinity.port.incoming", i.getCount(), i.getHoverName())).withStyle(ChatFormatting.DARK_AQUA));
        return true;
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider reg, boolean client) {
        super.write(tag, reg, client);
        tag.put("Out", out.serializeNBT(reg));
        tag.put("In", in.serializeNBT(reg));
        if (!coming.isEmpty()) tag.put("Coming", coming.save(reg));
        tag.putLong("ArriveAt", arriveAt);
        tag.putString("Why", why);
        if (client) {
            if (!sent.isEmpty()) tag.put("Sent", sent.save(reg));
            tag.putLong("SentAt", sentAt);
            if (ring != null && ringFacing != null) { tag.putLong("Ring", ring.asLong()); tag.putInt("RingFacing", ringFacing.get3DDataValue()); }
        }
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider reg, boolean client) {
        super.read(tag, reg, client);
        out.deserializeNBT(reg, tag.getCompound("Out"));
        in.deserializeNBT(reg, tag.getCompound("In"));
        coming = tag.contains("Coming") ? ItemStack.parseOptional(reg, tag.getCompound("Coming")) : ItemStack.EMPTY;
        arriveAt = tag.getLong("ArriveAt");
        why = tag.getString("Why").isEmpty() ? "infinity.port.idle" : tag.getString("Why");
        if (client) {
            sent = tag.contains("Sent") ? ItemStack.parseOptional(reg, tag.getCompound("Sent")) : ItemStack.EMPTY;
            sentAt = tag.getLong("SentAt");
            ring = tag.contains("Ring") ? BlockPos.of(tag.getLong("Ring")) : null;
            ringFacing = tag.contains("RingFacing") ? Direction.from3DDataValue(tag.getInt("RingFacing")) : null;
        }
    }
}
