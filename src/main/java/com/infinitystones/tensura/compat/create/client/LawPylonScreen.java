package com.infinitystones.tensura.compat.create.client;

import com.infinitystones.tensura.compat.create.reality.Law;
import com.infinitystones.tensura.compat.create.reality.LawNet;
import com.infinitystones.tensura.compat.create.reality.LawPylonBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;

/** The Law Pylon panel: pick one law, the radius, who it touches and whether the area shows. Sent on "Decree". */
public final class LawPylonScreen extends Screen {
    private static final int W = 360, H = 236, COLS = 3, BW = 112, BH = 18;
    private static final int BG = 0xF0140608, EDGE = 0xFFE22B3B, DIM = 0xFF5A1018;
    private final BlockPos pos;
    private final int maxRadius;
    private int law, radius, target;
    private boolean show;
    private final List<Button> lawButtons = new ArrayList<>();
    private Button targetBtn, showBtn;

    private LawPylonScreen(LawPylonBlockEntity be) {
        super(Component.translatable("block.infinity.law_pylon"));
        pos = be.getBlockPos(); maxRadius = be.maxRadius();
        law = be.law().ordinal(); radius = be.radius(); target = be.target(); show = be.showArea();
    }

    public static void open(LawPylonBlockEntity be) { Minecraft.getInstance().setScreen(new LawPylonScreen(be)); }

    private int left() { return (width - W) / 2; }
    private int top() { return (height - H) / 2; }

    @Override
    protected void init() {
        lawButtons.clear();
        Law[] all = Law.values();
        int x0 = left() + (W - COLS * (BW + 4) + 4) / 2, y0 = top() + 24;
        for (int i = 0; i < all.length; i++) {
            final int idx = i;
            Law l = all[i];
            Button b = Button.builder(label(l), btn -> { law = idx; refresh(); })
                    .bounds(x0 + (i % COLS) * (BW + 4), y0 + (i / COLS) * (BH + 2), BW, BH)
                    .tooltip(Tooltip.create(Component.translatable("infinity.law." + l.id + ".desc")
                            .append(l.strong ? Component.literal("\n").append(Component.translatable("infinity.law_pylon.strong")) : Component.empty())))
                    .build();
            lawButtons.add(addRenderableWidget(b));
        }
        int y = y0 + ((all.length + COLS - 1) / COLS) * (BH + 2) + 6;
        addRenderableWidget(new AbstractSliderButton(left() + 12, y, W - 24, 20, Component.empty(),
                (radius - LawPylonBlockEntity.MIN_RADIUS) / (double) Math.max(1, maxRadius - LawPylonBlockEntity.MIN_RADIUS)) {
            { updateMessage(); }
            @Override protected void updateMessage() { setMessage(Component.translatable("infinity.law_pylon.radius", radius)); }
            @Override protected void applyValue() { radius = LawPylonBlockEntity.MIN_RADIUS + (int) Math.round(value * (maxRadius - LawPylonBlockEntity.MIN_RADIUS)); }
        });
        y += 24;
        targetBtn = addRenderableWidget(Button.builder(Component.empty(), b -> { target = (target + 1) % 3; refresh(); })
                .bounds(left() + 12, y, (W - 28) / 2, 20).build());
        showBtn = addRenderableWidget(Button.builder(Component.empty(), b -> { show = !show; refresh(); })
                .bounds(left() + 16 + (W - 28) / 2, y, (W - 28) / 2, 20).build());
        y += 24;
        addRenderableWidget(Button.builder(Component.translatable("infinity.law_pylon.decree"), b -> {
            PacketDistributor.sendToServer(new LawNet.Set(pos, law, Mth.clamp(radius, LawPylonBlockEntity.MIN_RADIUS, maxRadius), target, show));
            onClose();
        }).bounds(left() + W / 2 - 104, y, 100, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("gui.cancel"), b -> onClose()).bounds(left() + W / 2 + 4, y, 100, 20).build());
        refresh();
    }

    private static Component label(Law l) { return Component.translatable("infinity.law." + l.id); }

    private void refresh() {
        for (int i = 0; i < lawButtons.size(); i++) {
            Law l = Law.values()[i];
            lawButtons.get(i).setMessage(i == law ? Component.literal("» ").append(label(l)).append(" «").withStyle(s -> s.withColor(0xFF6B6B))
                    : label(l).copy().withStyle(s -> s.withColor(l.strong ? 0xE8C170 : 0xD8D8D8)));
        }
        targetBtn.setMessage(Component.translatable("infinity.law_pylon.target." + target));
        showBtn.setMessage(Component.translatable(show ? "infinity.law_pylon.show_on" : "infinity.law_pylon.show_off"));
    }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float pt) {
        super.renderBackground(g, mx, my, pt);
        int x = left(), y = top();
        g.fill(x - 1, y - 1, x + W + 1, y + H + 1, EDGE);
        g.fill(x, y, x + W, y + H, BG);
        g.fill(x + 8, y + 18, x + W - 8, y + 19, DIM);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        super.render(g, mx, my, pt);
        g.drawCenteredString(font, title, width / 2, top() + 6, 0xFFE22B3B);
    }

    @Override public boolean isPauseScreen() { return false; }
}
