package com.infinitystones.tensura.mixin.tabs;

import com.infinitystones.tensura.registry.TabSections;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Draws our creative tabs' section banners across their row, and makes banner slots inert. */
@Mixin(CreativeModeInventoryScreen.class)
public abstract class CreativeSectionsMixin {
    @Inject(method = "renderLabels", at = @At("TAIL"))
    private void infinity$banners(GuiGraphics g, int mouseX, int mouseY, CallbackInfo ci) {
        var menu = ((AbstractContainerScreen<?>) (Object) this).getMenu();
        var font = Minecraft.getInstance().font;
        for (int i = 0; i < Math.min(45, menu.slots.size()); i++) {
            Slot sl = menu.slots.get(i);
            String key = TabSections.sectionOf(sl.getItem());
            if (key == null || key.isEmpty()) continue;
            TabSections.Section sec = TabSections.byKey(key);
            if (sec == null) continue;
            int x = sl.x - 1, y = sl.y - 1, w = 9 * 18, h = 18, c = sec.color();
            g.pose().pushPose();
            g.pose().translate(0, 0, 200);                                   // over the (empty) banner items
            g.fill(x, y, x + w, y + h, 0xF0141620);                           // dark strip
            g.fillGradient(x, y, x + w, y + h, 0x55000000 | c, 0x10000000 | c);
            g.fill(x, y, x + w, y + 1, 0xFF000000 | brighten(c));             // light top edge
            g.fill(x, y + h - 1, x + w, y + h, 0xFF000000 | darken(c));       // dark bottom edge
            g.fill(x, y, x + 2, y + h, 0xFF000000 | c);                       // accent bar
            ItemStack icon = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(sec.icon())));
            g.renderItem(icon, x + 4, y + 1);                                 // drawn inside the raised layer, over the strip
            g.pose().popPose();
            g.pose().pushPose();
            g.pose().translate(0, 0, 300);
            g.drawString(font, Component.translatable("infinity.section." + key), x + 24, y + 5, 0xFF000000 | brighten(c), true);
            g.pose().popPose();
        }
    }

    @Inject(method = "slotClicked", at = @At("HEAD"), cancellable = true)
    private void infinity$inertBanner(Slot slot, int id, int button, ClickType type, CallbackInfo ci) {
        if (slot != null && TabSections.sectionOf(slot.getItem()) != null) ci.cancel();
    }

    private static int brighten(int c) {
        int r = Math.min(255, ((c >> 16) & 255) + 70), gr = Math.min(255, ((c >> 8) & 255) + 70), b = Math.min(255, (c & 255) + 70);
        return r << 16 | gr << 8 | b;
    }

    private static int darken(int c) { return (((c >> 16) & 255) / 3) << 16 | (((c >> 8) & 255) / 3) << 8 | (c & 255) / 3; }
}
