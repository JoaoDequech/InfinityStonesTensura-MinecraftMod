package com.infinitystones.tensura.mixin.tabs;

import com.infinitystones.tensura.registry.TabSections;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** No tooltip (nor slot highlight text) over a creative-tab section banner. */
@Mixin(AbstractContainerScreen.class)
public abstract class BannerTooltipMixin {
    @Shadow protected Slot hoveredSlot;

    @Inject(method = "renderTooltip", at = @At("HEAD"), cancellable = true)
    private void infinity$noBannerTooltip(GuiGraphics g, int x, int y, CallbackInfo ci) {
        if (hoveredSlot != null && TabSections.sectionOf(hoveredSlot.getItem()) != null) ci.cancel();
    }
}
