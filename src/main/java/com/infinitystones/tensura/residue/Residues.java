package com.infinitystones.tensura.residue;

import com.infinitystones.tensura.InfinityStones;
import com.infinitystones.tensura.skill.Stone;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.EnumMap;
import java.util.Map;

/**
 * Stone residue: what a stone leaves behind. The one real stone of each kind never has to sit inside a machine;
 * residue is the currency instead. Earned by
 * <ul><li>defeating a guardian again after its stone is already claimed (and a little on the first kill),</li>
 * <li>carrying a real stone (one every ten minutes held),</li>
 * <li>using that stone's powers with the real stone (one every {@link #USES_PER_RESIDUE} uses; borrowed powers don't count).</li></ul>
 * Machines and rites that spend it are optional modules; the items always exist.
 */
@EventBusSubscriber(modid = InfinityStones.MOD_ID)
public final class Residues {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(InfinityStones.MOD_ID);
    public static final Map<Stone, DeferredItem<Item>> ITEM = new EnumMap<>(Stone.class);
    static {
        for (Stone s : Stone.values())
            ITEM.put(s, ITEMS.register(s.key + "_residue", () -> new Item(new Item.Properties().rarity(Rarity.UNCOMMON).fireResistant()) {
                @Override public void appendHoverText(ItemStack st, Item.TooltipContext ctx, java.util.List<net.minecraft.network.chat.Component> lines, net.minecraft.world.item.TooltipFlag flag) {
                    lines.add(net.minecraft.network.chat.Component.translatable("tooltip.infinity.residue").withStyle(net.minecraft.ChatFormatting.GRAY));
                }
            }));
    }

    static final int CARRY_TICKS = 20 * 60 * 10, USES_PER_RESIDUE = 25, USE_GAP_TICKS = 40;
    private static final String TAG = "infinity_residue";

    public static void init(IEventBus bus) { ITEMS.register(bus); }

    public static ItemStack stack(Stone s, int n) { return new ItemStack(ITEM.get(s).get(), n); }

    /** Guardian reward per contributor: a handful on a repeat kill (stone already claimed), two on the first. */
    public static void bossReward(Player p, Stone s, boolean stoneAlreadyClaimed) {
        give(p, stack(s, stoneAlreadyClaimed ? 6 + p.getRandom().nextInt(5) : 2));
    }

    /** The hollow guardian holds what all six left behind. */
    public static void hollowReward(Player p) {
        for (Stone s : Stone.values()) give(p, stack(s, 2));
    }

    /** A power of stone s was used successfully with the real stone. */
    public static void onPowerUsed(ServerPlayer p, Stone s) {
        CompoundTag t = data(p);
        long now = p.serverLevel().getGameTime();
        String last = "u_last_" + s.key, cnt = "u_" + s.key;
        if (now - t.getLong(last) < USE_GAP_TICKS) return;       // spamming one cheap power doesn't farm it
        t.putLong(last, now);
        int c = t.getInt(cnt) + 1;
        if (c >= USES_PER_RESIDUE) { c = 0; earn(p, s); }
        t.putInt(cnt, c);
    }

    @SubscribeEvent
    public static void tick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.tickCount % 20 != 0 || p.isSpectator()) return;
        CompoundTag t = null;
        for (Stone s : Stone.values()) {
            if (!carriesReal(p, s)) continue;
            if (t == null) t = data(p);
            String k = "c_" + s.key;
            int v = t.getInt(k) + 20;
            if (v >= CARRY_TICKS) { v = 0; earn(p, s); }
            t.putInt(k, v);
        }
    }

    /** The real stone or an artifact holding it (mini gems are not carriers, so they never earn residue). */
    private static boolean carriesReal(Player p, Stone s) {
        return s.ownedBy(p); // inventory, hands, armour and accessory slots (the gauntlet is usually worn there)
    }

    /** Earned residue goes into the stone itself (its vault); a loose drop only if no carrier can hold it. */
    private static void earn(ServerPlayer p, Stone s) {
        ItemStack v = vault(p, s);
        if (v.isEmpty()) give(p, stack(s, 1));
        else store(v, s, stored(v, s) + 1);
        p.serverLevel().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.AMETHYST_CLUSTER_STEP, SoundSource.PLAYERS, 0.35F, 1.6F);
    }

    // ---------------- residue vault: stored inside the carrier stack ----------------

    public static final String STORE = "infinity_residue";
    public static final int MAX_STORED = 1_000_000, WITHDRAW_SOME = 16;
    /** Vault actions sent from the stone screen. */
    public static final int TAKE_ONE = 0, TAKE_SOME = 1, TAKE_ALL = 2, DEPOSIT_ALL = 3;

    /** The carrier stack (stone, artifact or gauntlet holding it) that keeps this stone's residue: first one found. */
    public static ItemStack vault(Player p, Stone s) {
        int bit = 1 << s.ordinal();
        for (ItemStack st : p.getInventory().items) if ((Stone.stackMask(st) & bit) != 0) return st;
        for (ItemStack st : p.getInventory().offhand) if ((Stone.stackMask(st) & bit) != 0) return st;
        for (ItemStack st : p.getInventory().armor) if ((Stone.stackMask(st) & bit) != 0) return st;
        ItemStack[] worn = {ItemStack.EMPTY};  // a gauntlet or artifact worn in a Curios / Accessories slot
        com.infinitystones.tensura.skill.CuriosCompat.forEach(p, st -> { if (worn[0].isEmpty() && (Stone.stackMask(st) & bit) != 0) worn[0] = st; });
        return worn[0];
    }

    public static int stored(ItemStack v, Stone s) {
        if (v.isEmpty()) return 0;
        return v.getOrDefault(net.minecraft.core.component.DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.EMPTY)
                .copyTag().getCompound(STORE).getInt(s.key);
    }

    public static int stored(Player p, Stone s) { return stored(vault(p, s), s); }

    private static void store(ItemStack v, Stone s, int n) {
        int c = Math.max(0, Math.min(MAX_STORED, n));
        net.minecraft.world.item.component.CustomData.update(net.minecraft.core.component.DataComponents.CUSTOM_DATA, v, t -> {
            CompoundTag r = t.getCompound(STORE);
            if (c == 0) r.remove(s.key); else r.putInt(s.key, c);
            if (r.isEmpty()) t.remove(STORE); else t.put(STORE, r);
        });
    }

    /** Server side of a vault button: withdraw 1 / some / all (only what fits, nothing spills), or deposit every loose one. */
    public static void vaultAction(ServerPlayer p, Stone s, int action) {
        ItemStack v = vault(p, s);
        if (v.isEmpty() || !s.ownedBy(p)) return;
        int have = stored(v, s), moved = 0;
        if (action == DEPOSIT_ALL) {
            Item it = ITEM.get(s).get();
            var inv = p.getInventory();
            for (int i = 0; i < inv.getContainerSize() && have + moved < MAX_STORED; i++) {
                ItemStack st = inv.getItem(i);
                if (!st.is(it)) continue;
                int n = Math.min(st.getCount(), MAX_STORED - have - moved);
                st.shrink(n); moved += n;
            }
            if (moved > 0) store(v, s, have + moved);
        } else {
            int want = Math.min(have, action == TAKE_ONE ? 1 : action == TAKE_SOME ? WITHDRAW_SOME : have);
            while (want > 0) {
                ItemStack st = stack(s, Math.min(64, want));
                int asked = st.getCount();
                p.getInventory().add(st);
                int got = asked - st.getCount();
                moved += got; want -= got;
                if (got < asked) break;   // inventory full: the rest stays in the stone
            }
            if (moved > 0) store(v, s, have - moved);
        }
        if (moved > 0) p.serverLevel().playSound(null, p.getX(), p.getY(), p.getZ(),
                action == DEPOSIT_ALL ? SoundEvents.AMETHYST_BLOCK_RESONATE : SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.7F, action == DEPOSIT_ALL ? 0.8F : 1.3F);
        else p.displayClientMessage(net.minecraft.network.chat.Component.translatable(action == DEPOSIT_ALL ? "infinity.residue.none_loose" : have == 0 ? "infinity.residue.empty" : "infinity.residue.full"), true);
    }

    private static void give(Player p, ItemStack st) {
        if (!p.getInventory().add(st)) p.drop(st, false);
    }

    private static CompoundTag data(Player p) {
        CompoundTag root = p.getPersistentData();
        if (!root.contains(Player.PERSISTED_NBT_TAG)) root.put(Player.PERSISTED_NBT_TAG, new CompoundTag());
        CompoundTag per = root.getCompound(Player.PERSISTED_NBT_TAG);
        if (!per.contains(TAG)) per.put(TAG, new CompoundTag());
        return per.getCompound(TAG);
    }

    private Residues() {}
}
