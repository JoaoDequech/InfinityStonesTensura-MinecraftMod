package com.infinitystones.tensura.entity.boss;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.network.Filterable;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WrittenBookContent;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * The diary a stone guardian leaves behind: its own corroded journal (lang keys {@code diary.infinity.<boss>.page<N>},
 * written with legacy § codes for the scratched-out and rotted words) and a last page listing, in its hand, every
 * player it has killed in this world.
 */
public final class BossDiary {
    private BossDiary() {}

    private static final int MAX_PAGES = 12;

    public static ItemStack create(ServerLevel l, String boss) {
        List<Filterable<Component>> pages = new ArrayList<>();
        for (int i = 1; i <= MAX_PAGES; i++) {
            String key = "diary.infinity." + boss + ".page" + i;
            if (!net.minecraft.locale.Language.getInstance().has(key) && i > 1) break;   // shortcut: server-side lang = en_us only, enough to count pages
            pages.add(Filterable.passThrough(Component.translatable(key)));
        }
        List<String> dead = StoneBossLedger.get(l.getServer()).kills(boss);
        MutableComponent tally = Component.translatable("diary.infinity." + boss + ".tally").withStyle(ChatFormatting.DARK_RED);
        if (dead.isEmpty()) tally.append(Component.literal("\n\n")).append(Component.translatable("diary.infinity." + boss + ".tally_none").withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
        else {
            int shown = 0;
            for (int i = dead.size() - 1; i >= 0 && shown < 11; i--, shown++)
                tally.append(Component.literal("\n" + (shown % 3 == 2 ? "§m" : "") + dead.get(i)).withStyle(ChatFormatting.BLACK));
            if (dead.size() > 11) tally.append(Component.literal("\n§8... +" + (dead.size() - 11)));
        }
        pages.add(Filterable.passThrough(tally));
        ItemStack book = new ItemStack(Items.WRITTEN_BOOK);
        String title = Component.translatable("diary.infinity." + boss + ".title").getString();
        book.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(Filterable.passThrough(title.length() > 32 ? title.substring(0, 32) : title),
                Component.translatable("diary.infinity." + boss + ".author").getString(), 3, pages, true));
        return book;
    }

    /** Drops the diary where the guardian fell: it floats down slowly and never despawns. */
    public static void drop(ServerLevel l, String boss, Vec3 at) {
        ItemEntity e = new ItemEntity(l, at.x, at.y, at.z, create(l, boss));
        e.setDeltaMovement(0, 0.25, 0);
        e.setUnlimitedLifetime();
        e.setGlowingTag(true);
        e.setPickUpDelay(40);
        l.addFreshEntity(e);
    }
}
