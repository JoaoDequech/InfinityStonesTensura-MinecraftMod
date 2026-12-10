package com.infinitystones.tensura.compat.create.reality;

import com.infinitystones.tensura.compat.create.CreateItems;
import com.infinitystones.tensura.compat.create.space.DustFluid;
import com.infinitystones.tensura.compat.create.space.DustTank;
import com.infinitystones.tensura.compat.create.space.SocketIndex;
import com.infinitystones.tensura.skill.Stone;
import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.api.registry.CreateBuiltInRegistries;
import com.simibubi.create.content.kinetics.fan.AirCurrent;
import com.simibubi.create.content.kinetics.fan.EncasedFanBlock;
import com.simibubi.create.content.kinetics.fan.EncasedFanBlockEntity;
import com.simibubi.create.content.kinetics.fan.processing.AllFanProcessingTypes;
import com.simibubi.create.content.kinetics.fan.processing.FanProcessingType;
import com.simibubi.create.content.kinetics.fan.processing.FanProcessingTypeRegistry;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.CenteredSideValueBoxTransform;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollValueBehaviour;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;

import java.util.List;
import java.util.Locale;

/**
 * Reality Fan: a Create encased fan whose air carries ANY fan processing (blasting, smoking, washing, haunting, and the
 * ones add-ons register) without a block in front. The mode comes from the wrench selector on its side, or, on
 * "Catalyst", from the item in its catalyst slot (lava bucket, campfire, water bucket, soul campfire, blue ice, sand...).
 * Rewriting the air costs Aether Dust over time; a Reality Stone seated nearby pays for it. With no Aether it is a
 * plain fan (the block in front decides, as usual).
 */
public class RealityFanBlockEntity extends EncasedFanBlockEntity implements IHaveGoggleInformation {
    public static final int AETHER_MAX = 64, TICKS_PER_DUST = 400;
    private ItemStack catalyst = ItemStack.EMPTY;
    private int aether, burn;
    private boolean socket;
    public ScrollValueBehaviour mode;

    public RealityFanBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
        airCurrent = new RewrittenCurrent(this);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        super.addBehaviours(behaviours);
        mode = new ScrollValueBehaviour(Component.translatable("infinity.reality_fan.mode"), this,
                new CenteredSideValueBoxTransform((s, d) -> d.getAxis() != s.getValue(EncasedFanBlock.FACING).getAxis()))
                .between(0, FanProcessingTypeRegistry.SORTED_TYPES_VIEW.size())
                .withFormatter(RealityFanBlockEntity::modeShort)
                .withCallback(v -> changed());
        behaviours.add(mode);
    }

    /** Air that carries the rewritten processing everywhere along the current. */
    static final class RewrittenCurrent extends AirCurrent {
        private final RealityFanBlockEntity fan;
        RewrittenCurrent(RealityFanBlockEntity fan) { super(fan); this.fan = fan; }
        @Override public FanProcessingType getTypeAt(float offset) {
            FanProcessingType t = fan.rewritten();
            return t != null ? t : super.getTypeAt(offset);
        }
    }

    /** The processing the air is rewritten to now, or null (out of Aether, no mode, no known catalyst). */
    public FanProcessingType rewritten() {
        if (!socket && aether <= 0) return null;
        return chosen();
    }

    /** The processing selected (selector, or the catalyst on "Catalyst"), whether or not it can be paid for. */
    public FanProcessingType chosen() {
        int v = mode == null ? 0 : mode.getValue();
        var types = FanProcessingTypeRegistry.SORTED_TYPES_VIEW;
        if (v > 0 && v <= types.size()) return types.get(v - 1);
        return fromCatalyst(catalyst);
    }

    public ItemStack catalyst() { return catalyst; }
    public int aether() { return aether; }
    public boolean socketPowered() { return socket; }

    /** Catalyst item to processing: the blocks Create looks for in front of a fan, as items, plus add-on guesses. */
    public static FanProcessingType fromCatalyst(ItemStack st) {
        if (st.isEmpty()) return null;
        if (st.is(Items.LAVA_BUCKET) || st.is(Items.MAGMA_BLOCK) || st.is(Items.FIRE_CHARGE)) return AllFanProcessingTypes.BLASTING;
        if (st.is(Items.CAMPFIRE) || st.is(Items.TORCH)) return AllFanProcessingTypes.SMOKING;
        if (st.is(Items.WATER_BUCKET) || st.is(Items.WET_SPONGE)) return AllFanProcessingTypes.SPLASHING;
        if (st.is(Items.SOUL_CAMPFIRE) || st.is(Items.SOUL_TORCH) || st.is(Items.SOUL_SAND) || st.is(Items.SOUL_SOIL)) return AllFanProcessingTypes.HAUNTING;
        if (st.is(Items.BLUE_ICE) || st.is(Items.PACKED_ICE) || st.is(Items.ICE) || st.is(Items.POWDER_SNOW_BUCKET) || st.is(Items.SNOW_BLOCK))
            return byKeyword("freez", "chill", "ice", "snow", "cold");
        if (st.is(Items.SAND) || st.is(Items.RED_SAND)) return byKeyword("sand");
        return null;
    }

    private static FanProcessingType byKeyword(String... words) {
        for (FanProcessingType t : FanProcessingTypeRegistry.SORTED_TYPES_VIEW) {
            ResourceLocation k = CreateBuiltInRegistries.FAN_PROCESSING_TYPE.getKey(t);
            if (k == null) continue;
            for (String w : words) if (k.getPath().contains(w)) return t;
        }
        return null;
    }

    static boolean isCatalyst(ItemStack st) { return fromCatalyst(st) != null; }

    /** Name of a processing type for the panel: our lang key if present, else its id made readable. */
    public static Component typeName(FanProcessingType t) {
        if (t == null) return Component.translatable("infinity.reality_fan.none");
        ResourceLocation k = CreateBuiltInRegistries.FAN_PROCESSING_TYPE.getKey(t);
        if (k == null) return Component.literal("?");
        String key = "infinity.reality_fan.type." + k.getNamespace() + "." + k.getPath();
        return Component.translatableWithFallback(key, pretty(k.getPath()));
    }

    private static String modeShort(int v) {
        var types = FanProcessingTypeRegistry.SORTED_TYPES_VIEW;
        if (v <= 0 || v > types.size()) return Component.translatable("infinity.reality_fan.catalyst").getString();
        return typeName(types.get(v - 1)).getString();
    }

    private static String pretty(String path) {
        String s = path.replace('_', ' ');
        return s.isEmpty() ? s : s.substring(0, 1).toUpperCase(Locale.ROOT) + s.substring(1);
    }

    private void changed() {
        updateAirFlow = true;
        setChanged();
        sendData();
    }

    @Override
    public void tick() {
        super.tick();
        if (level != null && level.isClientSide && rewritten() != null && getSpeed() != 0 && level.random.nextInt(3) == 0) {
            // Aether wisps leak from the four corner tubes while the air is rewritten
            int c = level.random.nextInt(4);
            double x = worldPosition.getX() + (c % 2 == 0 ? 0.06 : 0.94), z = worldPosition.getZ() + (c < 2 ? 0.06 : 0.94);
            level.addParticle(com.infinitystones.tensura.compat.create.reality.UncrafterBlockEntity.CRIMSON, x, worldPosition.getY() + 0.1 + level.random.nextDouble() * 0.8, z, 0, 0.02, 0);
        }
        if (level == null || level.isClientSide) return;
        if (level.getGameTime() % 20 == 0) {
            boolean s = SocketIndex.powered(level, worldPosition, Stone.REALITY);
            if (s != socket) { socket = s; changed(); }
        }
        if (socket || getSpeed() == 0 || chosen() == null || aether <= 0) return;
        if (++burn >= TICKS_PER_DUST) {
            burn = 0;
            aether--;
            if (aether == 0) changed(); else { setChanged(); sendData(); }
        }
    }

    /** Hand use: a catalyst goes in the slot (the old one comes back), Aether Dust tops up the tank. */
    ItemStack insert(ItemStack st) {
        if (st.is(CreateItems.AETHER_DUST.get())) {
            int n = Math.min(st.getCount(), AETHER_MAX - aether);
            if (n > 0) { boolean was = aether == 0; aether += n; st.shrink(n); if (was) changed(); else { setChanged(); sendData(); } }
            return ItemStack.EMPTY;
        }
        if (!isCatalyst(st)) return ItemStack.EMPTY;
        ItemStack old = catalyst;
        catalyst = st.split(1);
        changed();
        return old;
    }

    ItemStack takeCatalyst() {
        ItemStack old = catalyst; catalyst = ItemStack.EMPTY;
        if (!old.isEmpty()) changed();
        return old;
    }

    /** Aether Dust can also be pumped in as the crimson stream. */
    public final DustTank tank = new DustTank(() -> aether, v -> { boolean was = aether == 0; aether = Math.max(0, Math.min(AETHER_MAX, v)); if (was != (aether == 0)) changed(); else { setChanged(); sendData(); } },
            AETHER_MAX, true, false, () -> DustFluid.AETHER_SOURCE.get());

    /** Slot 0 = catalyst (one item, insert/extract), slot 1 = Aether Dust (insert only). */
    public final IItemHandler handler = new IItemHandler() {
        @Override public int getSlots() { return 2; }
        @Override public ItemStack getStackInSlot(int slot) { return slot == 0 ? catalyst : aether == 0 ? ItemStack.EMPTY : new ItemStack(CreateItems.AETHER_DUST.get(), aether); }
        @Override public int getSlotLimit(int slot) { return slot == 0 ? 1 : AETHER_MAX; }
        @Override public boolean isItemValid(int slot, ItemStack st) { return slot == 0 ? isCatalyst(st) : st.is(CreateItems.AETHER_DUST.get()); }
        @Override public ItemStack insertItem(int slot, ItemStack st, boolean sim) {
            if (slot == 0) {
                if (!catalyst.isEmpty() || !isCatalyst(st)) return st;
                if (!sim) { catalyst = st.copyWithCount(1); changed(); }
                return st.copyWithCount(st.getCount() - 1);
            }
            if (!st.is(CreateItems.AETHER_DUST.get())) return st;
            int n = Math.min(st.getCount(), AETHER_MAX - aether);
            if (n <= 0) return st;
            if (!sim) { boolean was = aether == 0; aether += n; if (was) changed(); else { setChanged(); sendData(); } }
            return st.copyWithCount(st.getCount() - n);
        }
        @Override public ItemStack extractItem(int slot, int n, boolean sim) {
            if (slot != 0 || catalyst.isEmpty() || n <= 0) return ItemStack.EMPTY;
            ItemStack out = catalyst.copy();
            if (!sim) { catalyst = ItemStack.EMPTY; changed(); }
            return out;
        }
    };

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean sneaking) {
        tooltip.add(Component.literal("    ").append(Component.translatable("block.infinity.reality_fan")).withStyle(ChatFormatting.RED));
        FanProcessingType c = chosen();
        tooltip.add(Component.literal("    ").append(Component.translatable("infinity.reality_fan.goggles.mode", typeName(c))).withStyle(c != null ? ChatFormatting.GOLD : ChatFormatting.GRAY));
        tooltip.add(Component.literal("    ").append(Component.translatable("infinity.reality_fan.goggles.catalyst", catalyst.isEmpty() ? Component.literal("-") : catalyst.getHoverName())).withStyle(ChatFormatting.GRAY));
        if (socket) tooltip.add(Component.literal("    ").append(Component.translatable("infinity.machine.socket")).withStyle(ChatFormatting.LIGHT_PURPLE));
        else tooltip.add(Component.literal("    ").append(Component.translatable("infinity.reality_fan.goggles.aether", aether, AETHER_MAX)).withStyle(aether > 0 ? ChatFormatting.RED : ChatFormatting.DARK_RED));
        if (c != null && rewritten() == null) tooltip.add(Component.literal("    ").append(Component.translatable("infinity.reality_fan.goggles.no_aether")).withStyle(ChatFormatting.DARK_GRAY));
        super.addToGoggleTooltip(tooltip, sneaking);
        return true;
    }

    /** Direction the air leaves through (front when blowing, back when sucking). */
    public Direction blowDirection() { return getAirFlowDirection(); }

    @Override
    public void write(CompoundTag tag, HolderLookup.Provider reg, boolean client) {
        super.write(tag, reg, client);
        if (!catalyst.isEmpty()) tag.put("Catalyst", catalyst.save(reg));
        tag.putInt("Aether", aether);
        tag.putInt("Burn", burn);
        tag.putBoolean("Socket", socket);
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider reg, boolean client) {
        super.read(tag, reg, client);
        catalyst = tag.contains("Catalyst") ? ItemStack.parseOptional(reg, tag.getCompound("Catalyst")) : ItemStack.EMPTY;
        aether = tag.getInt("Aether");
        burn = tag.getInt("Burn");
        socket = tag.getBoolean("Socket");
    }
}
