package com.infinitystones.tensura.compat.create.reality;

import com.infinitystones.tensura.compat.create.CreateItems;
import com.infinitystones.tensura.compat.create.space.SocketIndex;
import com.infinitystones.tensura.config.ServerRules;
import com.infinitystones.tensura.skill.Stone;
import com.mojang.authlib.GameProfile;
import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.CenteredSideValueBoxTransform;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollValueBehaviour;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.commands.FillBiomeCommand;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.items.IItemHandler;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Biome Painter: repaints the biome around it, one 4x4 column at a time in a spiral out to the radius set on its
 * wrench panel (the server caps it). Its owner picks the biome by right-clicking it with a block or sapling that
 * stands for one ({@link #PALETTE}). Each column is checked as a break by the owner, so land claims keep it out.
 * 64 RPM from below; 1 Aether Dust paints 4 columns; a seated Reality Stone nearby pays for all of it.
 */
public class BiomePainterBlockEntity extends KineticBlockEntity implements IHaveGoggleInformation {
    public static final int MIN_RPM = 64, AETHER_MAX = 64, STEP = 20, COLUMNS_PER_DUST = 4, BELOW = 16, ABOVE = 32;
    // shortcut: fixed palette, overworld biomes only (nether/end ones would bring their mobs); a data map if packs need more.
    public static final Map<Item, String> PALETTE = Map.ofEntries(
            Map.entry(Items.GRASS_BLOCK, "plains"), Map.entry(Items.SUNFLOWER, "sunflower_plains"), Map.entry(Items.OAK_SAPLING, "forest"),
            Map.entry(Items.BIRCH_SAPLING, "birch_forest"), Map.entry(Items.DARK_OAK_SAPLING, "dark_forest"), Map.entry(Items.SPRUCE_SAPLING, "taiga"),
            Map.entry(Items.JUNGLE_SAPLING, "jungle"), Map.entry(Items.ACACIA_SAPLING, "savanna"), Map.entry(Items.CHERRY_SAPLING, "cherry_grove"),
            Map.entry(Items.MANGROVE_PROPAGULE, "mangrove_swamp"), Map.entry(Items.LILY_PAD, "swamp"), Map.entry(Items.SAND, "desert"),
            Map.entry(Items.RED_SAND, "badlands"), Map.entry(Items.SNOW_BLOCK, "snowy_plains"), Map.entry(Items.PACKED_ICE, "ice_spikes"),
            Map.entry(Items.MYCELIUM, "mushroom_fields"), Map.entry(Items.MOSS_BLOCK, "lush_caves"), Map.entry(Items.POINTED_DRIPSTONE, "dripstone_caves"),
            Map.entry(Items.SCULK, "deep_dark"), Map.entry(Items.KELP, "warm_ocean"), Map.entry(Items.BAMBOO, "bamboo_jungle"),
            Map.entry(Items.PODZOL, "old_growth_spruce_taiga"), Map.entry(Items.CALCITE, "meadow"), Map.entry(Items.POWDER_SNOW_BUCKET, "grove"));

    private String biome = "";
    private int aether, timer, index, painted, waterColor = 0xE22B3B;
    private boolean socket;
    private BlockPos brush;                         // the column being painted (client draws the stroke to it)
    private long lastStroke = -1000;
    private UUID owner;
    private String ownerName = "";
    public ScrollValueBehaviour radius;
    /** The biome pick, Create style: a filter slot on the north and south faces (sand = desert, cherry sapling = cherry grove...). */
    public com.simibubi.create.foundation.blockEntity.behaviour.filtering.FilteringBehaviour palette;

    private final it.unimi.dsi.fastutil.longs.Long2BooleanOpenHashMap claims = new it.unimi.dsi.fastutil.longs.Long2BooleanOpenHashMap();

    public BiomePainterBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) { super(type, pos, state); }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        super.addBehaviours(behaviours);
        radius = new ScrollValueBehaviour(Component.translatable("infinity.biome_painter.radius"), this,
                new CenteredSideValueBoxTransform((s, d) -> d.getAxis() == net.minecraft.core.Direction.Axis.X))
                .between(4, 48).withCallback(v -> { index = 0; setChanged(); });
        radius.value = 8;
        behaviours.add(radius);
        palette = new com.simibubi.create.foundation.blockEntity.behaviour.filtering.FilteringBehaviour(this,
                new CenteredSideValueBoxTransform((s, d) -> d.getAxis() == net.minecraft.core.Direction.Axis.Z))
                .withPredicate(st -> st.isEmpty() || PALETTE.containsKey(st.getItem()))
                .withCallback(st -> { String id = st.isEmpty() ? null : PALETTE.get(st.getItem()); if (id == null) { biome = ""; index = -1; setChanged(); sendData(); } else setBiome(id, null); });
        behaviours.add(palette);
    }

    void setOwner(UUID id, String name) { owner = id; ownerName = name; setChanged(); }
    boolean isOwner(net.minecraft.world.entity.player.Player p) { return owner == null || owner.equals(p.getUUID()) || p.hasPermissions(2); }
    public String biome() { return biome; }
    public int aether() { return aether; }
    public int color() { return waterColor; }
    public BlockPos brush() { return brush; }
    public int sinceStroke() { return level == null ? 1000 : (int) (level.getGameTime() - lastStroke); }
    private float rpm() { return socket ? 128 : Math.abs(getSpeed()); }
    private int r() { return Math.min(radius == null ? 8 : radius.getValue(), ServerRules.biomeMaxRadius()); }
    public boolean running() { return !biome.isEmpty() && index >= 0 && rpm() >= MIN_RPM && (socket || aether > 0); }

    void setBiome(String id, net.minecraft.world.entity.player.Player by) {
        biome = id; index = 0;
        if (level instanceof ServerLevel sl) {
            var h = sl.registryAccess().registryOrThrow(Registries.BIOME).getHolder(ResourceKey.create(Registries.BIOME, ResourceLocation.withDefaultNamespace(id)));
            waterColor = h.map(x -> x.value().getWaterColor()).orElse(0xE22B3B);
        }
        setChanged(); sendData();
    }

    @Override
    public float calculateStressApplied() {
        float impact = socket ? 0 : 16;
        lastStressApplied = impact;
        return impact;
    }

    /** Column offsets (in 4-block cells) inside the radius, nearest first. */
    private List<int[]> spiral() {
        int cells = (r() + 3) / 4;
        List<int[]> out = new ArrayList<>();
        for (int x = -cells; x <= cells; x++) for (int z = -cells; z <= cells; z++) if ((x * 4) * (x * 4) + (z * 4) * (z * 4) <= r() * r()) out.add(new int[]{x, z});
        out.sort((a, b) -> Integer.compare(a[0] * a[0] + a[1] * a[1], b[0] * b[0] + b[1] * b[1]));
        return out;
    }

    @Override
    public void tick() {
        super.tick();
        if (level == null || level.isClientSide) return;
        if (level.getGameTime() % 20 == 0) {
            boolean s = SocketIndex.powered(level, worldPosition, Stone.REALITY);
            if (s != socket) { socket = s; if (hasNetwork()) getOrCreateNetwork().updateStressFor(this, calculateStressApplied()); sendData(); }
        }
        if (!running() || !ServerRules.biomePainter()) return;
        timer += Math.max(1, (int) (rpm() / MIN_RPM));
        if (timer < STEP) return;
        timer = 0;
        stroke((ServerLevel) level);
    }

    private void stroke(ServerLevel sl) {
        var holder = sl.registryAccess().registryOrThrow(Registries.BIOME).getHolder(ResourceKey.create(Registries.BIOME, ResourceLocation.withDefaultNamespace(biome)));
        if (holder.isEmpty()) { index = -1; return; }
        var target = holder.get();
        List<int[]> cols = spiral();
        int cx = (worldPosition.getX() >> 2) << 2, cz = (worldPosition.getZ() >> 2) << 2;
        while (index < cols.size()) {
            int[] c = cols.get(index++);
            int x = cx + c[0] * 4, z = cz + c[1] * 4;
            BlockPos probe = new BlockPos(x + 2, worldPosition.getY(), z + 2);
            if (!sl.isLoaded(probe) || sl.getBiome(probe).is(target)) continue;
            BlockPos top = sl.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, probe);
            // claimed by someone else: skip the column (direct claim lookup; a fake BreakEvent makes other mods act on the block)
            if (owner != null && !com.infinitystones.tensura.skill.ability.extra.Terrain.may(owner, sl.getServer().getPlayerList().getPlayer(owner), sl, top, claims)) continue;
            int y0 = Math.max(sl.getMinBuildHeight(), worldPosition.getY() - BELOW), y1 = Math.min(sl.getMaxBuildHeight() - 1, Math.max(worldPosition.getY() + ABOVE, top.getY() + 8));
            FillBiomeCommand.fill(sl, new BlockPos(x, y0, z), new BlockPos(x + 3, y1, z + 3), target);
            brush = top.immutable(); lastStroke = sl.getGameTime();
            var dust = new DustParticleOptions(new Vector3f(((waterColor >> 16) & 255) / 255F, ((waterColor >> 8) & 255) / 255F, (waterColor & 255) / 255F), 1.2F);
            sl.sendParticles(dust, x + 2, top.getY() + 1, z + 2, 30, 1.6, 0.4, 1.6, 0);
            sl.sendParticles(UncrafterBlockEntity.CRIMSON, x + 2, top.getY() + 1.2, z + 2, 10, 1.4, 0.3, 1.4, 0.02);
            sl.playSound(null, brush, RealitySounds.PAINTER_STROKE.get(), SoundSource.BLOCKS, 0.6F, 0.9F + sl.random.nextFloat() * 0.2F);
            if (!socket && ++painted >= COLUMNS_PER_DUST) { painted = 0; aether--; }
            setChanged(); sendData();
            return;
        }
        index = -1;                                                          // all painted: rest until something changes
        brush = null; setChanged(); sendData();
    }

    void addAether(ItemStack st) {
        int n = Math.min(st.getCount(), AETHER_MAX - aether);
        if (n <= 0) return;
        aether += n; st.shrink(n); if (index < 0) index = 0; setChanged(); sendData();
    }

    public final IItemHandler handler = new IItemHandler() {
        @Override public int getSlots() { return 1; }
        @Override public ItemStack getStackInSlot(int s) { return aether == 0 ? ItemStack.EMPTY : new ItemStack(CreateItems.AETHER_DUST.get(), aether); }
        @Override public int getSlotLimit(int s) { return AETHER_MAX; }
        @Override public boolean isItemValid(int s, ItemStack st) { return st.is(CreateItems.AETHER_DUST.get()); }
        @Override public ItemStack insertItem(int s, ItemStack st, boolean sim) {
            if (!st.is(CreateItems.AETHER_DUST.get())) return st;
            int n = Math.min(st.getCount(), AETHER_MAX - aether);
            if (n <= 0) return st;
            if (!sim) { aether += n; if (index < 0) index = 0; setChanged(); sendData(); }
            return st.copyWithCount(st.getCount() - n);
        }
        @Override public ItemStack extractItem(int s, int n, boolean sim) { return ItemStack.EMPTY; }
    };

    @Override protected AABB createRenderBoundingBox() { return new AABB(worldPosition).inflate(50); }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean sneaking) {
        tooltip.add(Component.literal("    ").append(Component.translatable("block.infinity.biome_painter")).withStyle(ChatFormatting.RED));
        tooltip.add(Component.literal("    ").append(biome.isEmpty() ? Component.translatable("infinity.biome_painter.none")
                : Component.translatable("biome.minecraft." + biome)).withStyle(ChatFormatting.GOLD));
        if (index < 0 && !biome.isEmpty()) tooltip.add(Component.literal("    ").append(Component.translatable("infinity.biome_painter.done")).withStyle(ChatFormatting.GREEN));
        if (socket) tooltip.add(Component.literal("    ").append(Component.translatable("infinity.machine.socket")).withStyle(ChatFormatting.LIGHT_PURPLE));
        else tooltip.add(Component.literal("    ").append(Component.translatable("infinity.reality_fan.goggles.aether", aether, AETHER_MAX)).withStyle(aether > 0 ? ChatFormatting.RED : ChatFormatting.DARK_RED));
        if (biome.isEmpty()) tooltip.add(Component.literal("    ").append(Component.translatable("infinity.biome_painter.goggles.hint")).withStyle(ChatFormatting.DARK_GRAY));
        super.addToGoggleTooltip(tooltip, sneaking);
        return true;
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider reg, boolean client) {
        super.write(tag, reg, client);
        tag.putString("Biome", biome); tag.putInt("Aether", aether); tag.putInt("Index", index); tag.putInt("Painted", painted);
        tag.putBoolean("Socket", socket); tag.putInt("Water", waterColor); tag.putLong("LastStroke", lastStroke);
        if (brush != null) tag.putLong("Brush", brush.asLong());
        if (owner != null) { tag.putUUID("Owner", owner); tag.putString("OwnerName", ownerName); }
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider reg, boolean client) {
        super.read(tag, reg, client);
        biome = tag.getString("Biome"); aether = tag.getInt("Aether"); index = tag.getInt("Index"); painted = tag.getInt("Painted");
        socket = tag.getBoolean("Socket"); if (tag.contains("Water")) waterColor = tag.getInt("Water"); lastStroke = tag.getLong("LastStroke");
        brush = tag.contains("Brush") ? BlockPos.of(tag.getLong("Brush")) : null;
        owner = tag.hasUUID("Owner") ? tag.getUUID("Owner") : null; ownerName = tag.getString("OwnerName");
    }
}
