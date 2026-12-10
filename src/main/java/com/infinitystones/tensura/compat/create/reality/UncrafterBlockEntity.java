package com.infinitystones.tensura.compat.create.reality;

import com.infinitystones.tensura.InfinityStones;
import com.infinitystones.tensura.compat.create.CreateItems;
import com.infinitystones.tensura.compat.create.space.DustFluid;
import com.infinitystones.tensura.compat.create.space.DustTank;
import com.infinitystones.tensura.compat.create.space.SocketIndex;
import com.infinitystones.tensura.skill.Stone;
import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;
import org.joml.Vector3f;

import java.util.List;

/**
 * Uncrafter: the crafting table run backwards. An item goes in; with rotation (or a seated Reality Stone) and one Aether
 * Dust it is taken apart into the ingredients of the plain crafting recipe that makes it.
 * <p>Anti-dupe rules: only shaped/shapeless crafting recipes; the whole output stack of the recipe is consumed (4 planks
 * give 1 log, never 1 plank); the item must carry no extra data (damage, enchantments, names, contents); recipes whose
 * ingredients leave a remainder (honey bottle, buckets of milk) are refused; tag {@code infinity:uncraft_blacklist} is
 * refused; when several recipes make the item, the one giving back the fewest items per output is used.
 */
public class UncrafterBlockEntity extends KineticBlockEntity implements IHaveGoggleInformation {
    public static final int MIN_RPM = 32, WORK = 160, AETHER_MAX = 64, AETHER_COST = 1;
    public static final TagKey<Item> BLACKLIST = TagKey.create(Registries.ITEM, InfinityStones.id("uncraft_blacklist"));
    public static final DustParticleOptions CRIMSON = new DustParticleOptions(new Vector3f(0.89F, 0.17F, 0.23F), 1.0F);

    private ItemStack input = ItemStack.EMPTY;
    /** The job in progress: the item taken apart, and its ingredients in their 3x3 grid places (synced for the animation). */
    private ItemStack job = ItemStack.EMPTY;
    private final NonNullList<ItemStack> plan = NonNullList.withSize(9, ItemStack.EMPTY);
    private final NonNullList<ItemStack> out = NonNullList.withSize(9, ItemStack.EMPTY);
    private int progress, aether;
    private boolean socket;

    public UncrafterBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) { super(type, pos, state); }

    // ---------------------------------------------------------------- recipe lookup

    /** A recipe taken backwards: how many of the item it eats and what it gives back, in grid places. */
    public record Undo(int count, NonNullList<ItemStack> grid) {}

    /** The best recipe to undo for this stack, or null when it cannot be uncrafted (see the class notes). */
    public static Undo find(Level level, ItemStack st) {
        if (st.isEmpty() || st.is(BLACKLIST) || !st.getComponentsPatch().isEmpty() || level == null) return null;
        Undo best = null;
        float bestRatio = Float.MAX_VALUE;
        String bestId = null;
        for (RecipeHolder<CraftingRecipe> h : level.getRecipeManager().getAllRecipesFor(RecipeType.CRAFTING)) {
            CraftingRecipe r = h.value();
            if (!(r instanceof ShapedRecipe) && !(r instanceof ShapelessRecipe)) continue;
            ItemStack res = r.getResultItem(level.registryAccess());
            if (res.isEmpty() || res.getItem() != st.getItem() || !res.getComponentsPatch().isEmpty()) continue;
            NonNullList<ItemStack> grid = grid(r);
            if (grid == null) continue;
            int n = 0;
            for (ItemStack g : grid) if (!g.isEmpty()) n++;
            if (n == 0) continue;
            float ratio = n / (float) res.getCount();
            String id = h.id().toString();
            if (ratio < bestRatio || ratio == bestRatio && id.compareTo(bestId) < 0) { best = new Undo(res.getCount(), grid); bestRatio = ratio; bestId = id; }
        }
        return best;
    }

    /** Ingredients laid in the 3x3 grid (shaped keeps its pattern, shapeless fills in order); null if one cannot be given back. */
    private static NonNullList<ItemStack> grid(CraftingRecipe r) {
        NonNullList<ItemStack> g = NonNullList.withSize(9, ItemStack.EMPTY);
        List<Ingredient> ings = r.getIngredients();
        int w = r instanceof ShapedRecipe s ? s.getWidth() : 3;
        if (ings.size() > 9 || w > 3) return null;
        for (int i = 0; i < ings.size(); i++) {
            Ingredient ing = ings.get(i);
            if (ing.isEmpty()) continue;
            ItemStack[] opts = ing.getItems();
            if (opts.length == 0) return null;
            ItemStack pick = opts[0];
            if (pick.isEmpty() || pick.hasCraftingRemainingItem() || !pick.getComponentsPatch().isEmpty()) return null;
            int slot = r instanceof ShapedRecipe ? (i / w) * 3 + i % w : i;
            g.set(slot, pick.copyWithCount(1));
        }
        return g;
    }

    // ---------------------------------------------------------------- state for the renderer

    public ItemStack input() { return input; }
    public ItemStack job() { return job; }
    public List<ItemStack> plan() { return plan; }
    public int aether() { return aether; }
    public boolean socketPowered() { return socket; }
    /** 0..1 through the current job, -1 when idle. */
    public float phase(float pt) {
        if (job.isEmpty()) return -1;
        return Math.min(1F, (progress + (running() ? step() * pt : 0)) / WORK);
    }
    public boolean running() { return !job.isEmpty() && rpm() >= MIN_RPM; }
    private float rpm() { return socket ? 128 : Math.abs(getSpeed()); }
    private int step() { return Math.max(1, (int) (rpm() / 16)); }

    @Override
    public float calculateStressApplied() {
        float impact = socket ? 0 : 8;
        lastStressApplied = impact;
        return impact;
    }

    // ---------------------------------------------------------------- work

    @Override
    public void tick() {
        super.tick();
        if (level == null) return;
        if (level.isClientSide) {
            // the client runs the same clock so the animation is smooth; the server corrects it on start and finish
            if (running()) {
                int before = progress;
                progress += step();
                if (before < WORK / 2 && progress >= WORK / 2) shatter();
            }
            return;
        }
        if (level.getGameTime() % 20 == 0) {
            boolean s = SocketIndex.powered(level, worldPosition, Stone.REALITY);
            if (s != socket) { socket = s; if (hasNetwork()) getOrCreateNetwork().updateStressFor(this, calculateStressApplied()); sendData(); }
        }
        if (job.isEmpty()) { tryStart(); return; }
        if (rpm() < MIN_RPM) return;
        progress += step();
        if (level instanceof ServerLevel sl && level.getGameTime() % 5 == 0)
            sl.sendParticles(CRIMSON, worldPosition.getX() + 0.5, worldPosition.getY() + 0.8, worldPosition.getZ() + 0.5, 2, 0.15, 0.15, 0.15, 0.01);
        if (progress < WORK) return;
        for (ItemStack g : plan) if (!g.isEmpty()) merge(g.copy());
        if (level instanceof ServerLevel sl) {
            sl.playSound(null, worldPosition, RealitySounds.UNCRAFTER_DONE.get(), SoundSource.BLOCKS, 0.7F, 0.95F + level.random.nextFloat() * 0.1F);
            sl.sendParticles(CRIMSON, worldPosition.getX() + 0.5, worldPosition.getY() + 1.3, worldPosition.getZ() + 0.5, 24, 0.35, 0.2, 0.35, 0.02);
        }
        job = ItemStack.EMPTY;
        for (int i = 0; i < 9; i++) plan.set(i, ItemStack.EMPTY);
        progress = 0;
        setChanged(); sendData();
    }

    private void tryStart() {
        if (input.isEmpty() || level.getGameTime() % 10 != 0) return;
        if (!socket && (aether < AETHER_COST || rpm() < MIN_RPM)) return;
        Undo u = find(level, input);
        if (u == null || input.getCount() < u.count() || !fits(u.grid())) return;
        job = input.split(u.count());
        for (int i = 0; i < 9; i++) plan.set(i, u.grid().get(i).copy());
        if (!socket) aether -= AETHER_COST;
        progress = 0;
        level.playSound(null, worldPosition, RealitySounds.UNCRAFTER_START.get(), SoundSource.BLOCKS, 0.6F, 1F);
        setChanged(); sendData();
    }

    /** Client: the moment the item breaks apart into its ingredients. */
    private void shatter() {
        level.playLocalSound(worldPosition.getX() + 0.5, worldPosition.getY() + 0.8, worldPosition.getZ() + 0.5,
                RealitySounds.UNCRAFTER_SHATTER.get(), SoundSource.BLOCKS, 0.7F, 1F, false);
        double x = worldPosition.getX() + 0.5, y = worldPosition.getY() + 0.62, z = worldPosition.getZ() + 0.5;
        if (!job.isEmpty()) for (int i = 0; i < 24; i++) {                // the item splinters into its own pieces
            double a = level.random.nextDouble() * Math.PI * 2, s = 0.08 + level.random.nextDouble() * 0.12;
            level.addParticle(new net.minecraft.core.particles.ItemParticleOption(net.minecraft.core.particles.ParticleTypes.ITEM, job),
                    x, y, z, Math.cos(a) * s, 0.05 + level.random.nextDouble() * 0.18, Math.sin(a) * s);
        }
        for (int i = 0; i < 18; i++)
            level.addParticle(CRIMSON, x + (level.random.nextDouble() - 0.5) * 0.5, y + (level.random.nextDouble() - 0.3) * 0.5,
                    z + (level.random.nextDouble() - 0.5) * 0.5, 0, 0.02, 0);
        level.addParticle(net.minecraft.core.particles.ParticleTypes.FLASH, x, y, z, 0, 0, 0);
    }

    /** Room in the output for every ingredient of a grid. */
    private boolean fits(List<ItemStack> grid) {
        NonNullList<ItemStack> sim = NonNullList.withSize(9, ItemStack.EMPTY);
        for (int i = 0; i < 9; i++) sim.set(i, out.get(i).copy());
        for (ItemStack g : grid) if (!g.isEmpty() && !mergeInto(sim, g.copy())) return false;
        return true;
    }

    private void merge(ItemStack st) { mergeInto(out, st); }

    private static boolean mergeInto(NonNullList<ItemStack> into, ItemStack st) {
        for (int i = 0; i < into.size() && !st.isEmpty(); i++) {
            ItemStack o = into.get(i);
            if (!o.isEmpty() && ItemStack.isSameItemSameComponents(o, st)) {
                int n = Math.min(st.getCount(), o.getMaxStackSize() - o.getCount());
                o.grow(n); st.shrink(n);
            }
        }
        for (int i = 0; i < into.size() && !st.isEmpty(); i++)
            if (into.get(i).isEmpty()) { into.set(i, st.copy()); st.setCount(0); }
        return st.isEmpty();
    }

    // ---------------------------------------------------------------- hands, funnels, pipes

    boolean accepts(ItemStack st) { return st.is(CreateItems.AETHER_DUST.get()) || find(level, st) != null; }

    /** Hand use: Aether Dust tops the tank up, anything uncraftable goes in the input. */
    void insert(ItemStack st) {
        if (st.is(CreateItems.AETHER_DUST.get())) {
            int n = Math.min(st.getCount(), AETHER_MAX - aether);
            aether += n; st.shrink(n);
        } else if (input.isEmpty()) input = st.split(st.getCount());
        else if (ItemStack.isSameItemSameComponents(input, st)) { int n = Math.min(st.getCount(), input.getMaxStackSize() - input.getCount()); input.grow(n); st.shrink(n); }
        setChanged(); sendData();
    }

    /** Everything taken apart so far, as one list. */
    List<ItemStack> takeOutputs() {
        List<ItemStack> l = new java.util.ArrayList<>();
        for (int i = 0; i < 9; i++) if (!out.get(i).isEmpty()) { l.add(out.get(i)); out.set(i, ItemStack.EMPTY); }
        if (!l.isEmpty()) { setChanged(); sendData(); }
        return l;
    }

    ItemStack takeInput() {
        ItemStack s = input; input = ItemStack.EMPTY;
        if (!s.isEmpty()) { setChanged(); sendData(); }
        return s;
    }

    /** On break: the job in progress comes back whole (it was not taken apart yet). */
    ItemStack takeJob() {
        ItemStack s = job; job = ItemStack.EMPTY;
        for (int i = 0; i < 9; i++) plan.set(i, ItemStack.EMPTY);
        return s;
    }

    public final DustTank tank = new DustTank(() -> aether, v -> { aether = Math.max(0, Math.min(AETHER_MAX, v)); setChanged(); sendData(); },
            AETHER_MAX, true, false, () -> DustFluid.AETHER_SOURCE.get());

    /** Slot 0 input, slots 1-9 output (extract only), slot 10 Aether Dust (insert only). */
    public final IItemHandler handler = new IItemHandler() {
        @Override public int getSlots() { return 11; }
        @Override public ItemStack getStackInSlot(int slot) {
            if (slot == 0) return input;
            if (slot <= 9) return out.get(slot - 1);
            return aether == 0 ? ItemStack.EMPTY : new ItemStack(CreateItems.AETHER_DUST.get(), aether);
        }
        @Override public int getSlotLimit(int slot) { return 64; }
        @Override public boolean isItemValid(int slot, ItemStack st) {
            return slot == 0 ? !st.is(CreateItems.AETHER_DUST.get()) && find(level, st) != null : slot == 10 && st.is(CreateItems.AETHER_DUST.get());
        }
        @Override public ItemStack insertItem(int slot, ItemStack st, boolean sim) {
            if (st.is(CreateItems.AETHER_DUST.get())) {
                int n = Math.min(st.getCount(), AETHER_MAX - aether);
                if (n <= 0) return st;
                if (!sim) { aether += n; setChanged(); sendData(); }
                return st.copyWithCount(st.getCount() - n);
            }
            if (slot != 0 || !input.isEmpty() && !ItemStack.isSameItemSameComponents(input, st)) return st;
            if (input.isEmpty() && find(level, st) == null) return st;
            int n = Math.min(st.getCount(), st.getMaxStackSize() - input.getCount());
            if (n <= 0) return st;
            if (!sim) { if (input.isEmpty()) input = st.copyWithCount(n); else input.grow(n); setChanged(); sendData(); }
            return st.copyWithCount(st.getCount() - n);
        }
        @Override public ItemStack extractItem(int slot, int n, boolean sim) {
            if (slot < 1 || slot > 9) return ItemStack.EMPTY;
            ItemStack o = out.get(slot - 1);
            if (o.isEmpty() || n <= 0) return ItemStack.EMPTY;
            int k = Math.min(n, o.getCount());
            ItemStack r = o.copyWithCount(k);
            if (!sim) { o.shrink(k); setChanged(); sendData(); }
            return r;
        }
    };

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean sneaking) {
        tooltip.add(Component.literal("    ").append(Component.translatable("block.infinity.uncrafter")).withStyle(ChatFormatting.RED));
        ItemStack shown = !job.isEmpty() ? job : input;
        if (!shown.isEmpty()) tooltip.add(Component.literal("    ").append(Component.translatable("infinity.uncrafter.goggles.item", shown.getHoverName(), shown.getCount())).withStyle(ChatFormatting.GRAY));
        if (!input.isEmpty() && job.isEmpty()) {
            Undo u = find(level, input);
            if (u == null) tooltip.add(Component.literal("    ").append(Component.translatable("infinity.uncrafter.goggles.cannot")).withStyle(ChatFormatting.DARK_RED));
            else if (input.getCount() < u.count()) tooltip.add(Component.literal("    ").append(Component.translatable("infinity.uncrafter.goggles.need", u.count())).withStyle(ChatFormatting.GOLD));
        }
        if (socket) tooltip.add(Component.literal("    ").append(Component.translatable("infinity.machine.socket")).withStyle(ChatFormatting.LIGHT_PURPLE));
        else tooltip.add(Component.literal("    ").append(Component.translatable("infinity.reality_fan.goggles.aether", aether, AETHER_MAX)).withStyle(aether > 0 ? ChatFormatting.RED : ChatFormatting.DARK_RED));
        super.addToGoggleTooltip(tooltip, sneaking);
        return true;
    }

    // ---------------------------------------------------------------- save

    private static ListTag saveList(List<ItemStack> l, HolderLookup.Provider reg) {
        ListTag t = new ListTag();
        for (int i = 0; i < l.size(); i++) if (!l.get(i).isEmpty()) {
            CompoundTag c = (CompoundTag) l.get(i).save(reg);
            c.putByte("Slot", (byte) i);
            t.add(c);
        }
        return t;
    }

    private static void readList(ListTag t, NonNullList<ItemStack> into, HolderLookup.Provider reg) {
        for (int i = 0; i < into.size(); i++) into.set(i, ItemStack.EMPTY);
        for (Tag e : t) {
            CompoundTag c = (CompoundTag) e;
            int s = c.getByte("Slot");
            if (s >= 0 && s < into.size()) into.set(s, ItemStack.parseOptional(reg, c));
        }
    }

    @Override
    public void write(CompoundTag tag, HolderLookup.Provider reg, boolean client) {
        super.write(tag, reg, client);
        if (!input.isEmpty()) tag.put("Input", input.save(reg));
        if (!job.isEmpty()) tag.put("Job", job.save(reg));
        tag.put("Plan", saveList(plan, reg));
        tag.put("Out", saveList(out, reg));
        tag.putInt("Progress", progress);
        tag.putInt("Aether", aether);
        tag.putBoolean("Socket", socket);
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider reg, boolean client) {
        super.read(tag, reg, client);
        input = tag.contains("Input") ? ItemStack.parseOptional(reg, tag.getCompound("Input")) : ItemStack.EMPTY;
        job = tag.contains("Job") ? ItemStack.parseOptional(reg, tag.getCompound("Job")) : ItemStack.EMPTY;
        readList(tag.getList("Plan", Tag.TAG_COMPOUND), plan, reg);
        readList(tag.getList("Out", Tag.TAG_COMPOUND), out, reg);
        progress = tag.getInt("Progress");
        aether = tag.getInt("Aether");
        socket = tag.getBoolean("Socket");
    }
}
