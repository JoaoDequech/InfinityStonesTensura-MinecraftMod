package com.infinitystones.tensura.compat.create.reality;

import com.infinitystones.tensura.compat.create.CreateItems;
import com.infinitystones.tensura.compat.create.space.SocketIndex;
import com.infinitystones.tensura.skill.Stone;
import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.CenteredSideValueBoxTransform;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollValueBehaviour;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Illusion Projector: paints a wall of fake blocks in front of it, in the air only (never over real blocks). They look
 * real and have no collision: secret doors, hidden factories. Only vertical walls, never floors, so it cannot hide a
 * pit. A redstone signal hides the wall (a door that opens); the size comes from the wrench panel; the look from the
 * block its owner right-clicks it with. 1 Aether Dust runs it for 2 minutes; a seated Reality Stone runs it for free.
 */
public class IllusionProjectorBlockEntity extends SmartBlockEntity implements IHaveGoggleInformation {
    public static final int AETHER_MAX = 64, TICKS_PER_DUST = 2400;
    /** Width x height of the wall, by panel value. */
    public static final int[][] SIZES = {{1, 1}, {1, 2}, {2, 3}, {3, 3}, {5, 3}, {5, 5}, {7, 4}, {9, 5}};
    private BlockState mimic = Blocks.STONE_BRICKS.defaultBlockState();
    private int aether, burn, fade;
    private boolean socket, wasOn;
    UUID owner;
    public ScrollValueBehaviour size;
    /** Create filter slot on the two side faces: the ghost block it shows is the wall's look (nothing is consumed). */
    public com.simibubi.create.foundation.blockEntity.behaviour.filtering.FilteringBehaviour look;

    public IllusionProjectorBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) { super(type, pos, state); }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        size = new ScrollValueBehaviour(Component.translatable("infinity.illusion_projector.size"), this,
                new CenteredSideValueBoxTransform((s, d) -> d == s.getValue(HorizontalDirectionalBlock.FACING).getOpposite()))
                .between(0, SIZES.length - 1)
                .withFormatter(v -> SIZES[v][0] + "x" + SIZES[v][1]);
        size.value = 2;
        behaviours.add(size);
        look = new com.simibubi.create.foundation.blockEntity.behaviour.filtering.FilteringBehaviour(this,
                new CenteredSideValueBoxTransform((s, d) -> d.getAxis().isHorizontal() && d.getAxis() != s.getValue(HorizontalDirectionalBlock.FACING).getAxis()))
                .withPredicate(IllusionProjectorBlockEntity::canMimic)
                .withCallback(st -> setMimic(st.isEmpty() ? Blocks.STONE_BRICKS.defaultBlockState() : ((net.minecraft.world.item.BlockItem) st.getItem()).getBlock().defaultBlockState()));
        behaviours.add(look);
    }

    public BlockState mimic() { return mimic; }
    public int aether() { return aether; }
    public Direction facing() { return getBlockState().getValue(HorizontalDirectionalBlock.FACING); }
    public boolean powered() { return level != null && level.hasNeighborSignal(worldPosition); }
    public boolean active() { return !powered() && (socket || aether > 0); }
    /** 0..1 how much of the wall is drawn (it builds up and dissolves over 20 ticks). */
    public float shown(float pt) { return Math.max(0, Math.min(1, (fade + (active() ? pt : -pt)) / 20F)); }

    /** Full-cube model blocks only: anything else would render oddly on the wall. Empty clears the slot. */
    public static boolean canMimic(net.minecraft.world.item.ItemStack st) {
        return st.isEmpty() || st.getItem() instanceof net.minecraft.world.item.BlockItem bi
                && bi.getBlock().defaultBlockState().getRenderShape() == net.minecraft.world.level.block.RenderShape.MODEL;
    }

    void setMimic(BlockState s) { mimic = s; setChanged(); sendData(); }

    /** The wall cells: a W x H rectangle on the plane right in front, centred, from the projector's level up. */
    public List<BlockPos> cells() {
        int[] wh = SIZES[size == null ? 2 : size.getValue()];
        Direction f = facing(), side = f.getClockWise();
        BlockPos base = worldPosition.relative(f);
        List<BlockPos> out = new ArrayList<>();
        for (int x = 0; x < wh[0]; x++)
            for (int y = 0; y < wh[1]; y++)
                out.add(base.relative(side, x - (wh[0] - 1) / 2).above(y));
        return out;
    }

    @Override
    public void tick() {
        super.tick();
        if (level == null) return;
        boolean on = active();
        fade = Math.max(0, Math.min(20, fade + (on ? 1 : -1)));
        if (level.isClientSide) return;
        if (on != wasOn) { wasOn = on; level.playSound(null, worldPosition, RealitySounds.ILLUSION_SHIFT.get(), net.minecraft.sounds.SoundSource.BLOCKS, 0.6F, on ? 1.0F : 0.8F); }
        if (level.getGameTime() % 20 == 0) {
            boolean s = SocketIndex.powered(level, worldPosition, Stone.REALITY);
            if (s != socket) { socket = s; sendData(); }
        }
        if (on && !socket && ++burn >= TICKS_PER_DUST) { burn = 0; aether--; setChanged(); sendData(); }
    }

    void addAether(net.minecraft.world.item.ItemStack st) {
        int n = Math.min(st.getCount(), AETHER_MAX - aether);
        if (n <= 0) return;
        aether += n; st.shrink(n); setChanged(); sendData();
    }

    public final net.neoforged.neoforge.items.IItemHandler handler = new net.neoforged.neoforge.items.IItemHandler() {
        @Override public int getSlots() { return 1; }
        @Override public net.minecraft.world.item.ItemStack getStackInSlot(int s) { return aether == 0 ? net.minecraft.world.item.ItemStack.EMPTY : new net.minecraft.world.item.ItemStack(CreateItems.AETHER_DUST.get(), aether); }
        @Override public int getSlotLimit(int s) { return AETHER_MAX; }
        @Override public boolean isItemValid(int s, net.minecraft.world.item.ItemStack st) { return st.is(CreateItems.AETHER_DUST.get()); }
        @Override public net.minecraft.world.item.ItemStack insertItem(int s, net.minecraft.world.item.ItemStack st, boolean sim) {
            if (!st.is(CreateItems.AETHER_DUST.get())) return st;
            int n = Math.min(st.getCount(), AETHER_MAX - aether);
            if (n <= 0) return st;
            if (!sim) { aether += n; setChanged(); sendData(); }
            return st.copyWithCount(st.getCount() - n);
        }
        @Override public net.minecraft.world.item.ItemStack extractItem(int s, int n, boolean sim) { return net.minecraft.world.item.ItemStack.EMPTY; }
    };

    @Override
    protected AABB createRenderBoundingBox() { return new AABB(worldPosition).inflate(6); }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean sneaking) {
        tooltip.add(Component.literal("    ").append(Component.translatable("block.infinity.illusion_projector")).withStyle(ChatFormatting.RED));
        tooltip.add(Component.literal("    ").append(mimic.getBlock().getName()).withStyle(ChatFormatting.GRAY));
        if (look == null || look.getFilter().isEmpty()) tooltip.add(Component.literal("    ").append(Component.translatable("infinity.illusion_projector.goggles.hint")).withStyle(ChatFormatting.DARK_GRAY));
        if (powered()) tooltip.add(Component.literal("    ").append(Component.translatable("infinity.illusion_projector.goggles.hidden")).withStyle(ChatFormatting.GOLD));
        if (socket) tooltip.add(Component.literal("    ").append(Component.translatable("infinity.machine.socket")).withStyle(ChatFormatting.LIGHT_PURPLE));
        else tooltip.add(Component.literal("    ").append(Component.translatable("infinity.reality_fan.goggles.aether", aether, AETHER_MAX)).withStyle(aether > 0 ? ChatFormatting.RED : ChatFormatting.DARK_RED));
        return true;
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider reg, boolean client) {
        super.write(tag, reg, client);
        tag.put("Mimic", NbtUtils.writeBlockState(mimic));
        tag.putInt("Aether", aether); tag.putInt("Burn", burn); tag.putBoolean("Socket", socket);
        if (owner != null) tag.putUUID("Owner", owner);
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider reg, boolean client) {
        super.read(tag, reg, client);
        if (tag.contains("Mimic")) mimic = NbtUtils.readBlockState(reg.lookupOrThrow(Registries.BLOCK), tag.getCompound("Mimic"));
        aether = tag.getInt("Aether"); burn = tag.getInt("Burn"); socket = tag.getBoolean("Socket");
        owner = tag.hasUUID("Owner") ? tag.getUUID("Owner") : null;
    }
}
