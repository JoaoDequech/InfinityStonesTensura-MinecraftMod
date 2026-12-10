package com.infinitystones.tensura.client.wheel;

import com.infinitystones.tensura.client.render.GemMesh;
import com.infinitystones.tensura.gauntlet.GauntletGems;
import com.infinitystones.tensura.skill.GauntletStones;
import com.infinitystones.tensura.skill.Stone;
import com.mojang.math.Axis;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;

/**
 * "Joias": the gauntlet in the middle of a ring of six sockets, no blur over the world. A lit socket holds its stone
 * (click to take it out); a dashed socket means you carry that stone loose (click to set it); a dim socket means the
 * stone is not with you. The line under the ring says what a click will do. Everything is decided by the server
 * ({@link GauntletGems}); this screen only shows the state it sends back.
 */
public final class GauntletGemsScreen extends Screen {
    /** Clockwise from the top, so the colours run as a rainbow around the ring. */
    private static final Stone[] ORDER = {Stone.MIND, Stone.TIME, Stone.SPACE, Stone.SOUL, Stone.REALITY, Stone.POWER};
    private static final int GOLD = 0xE9C25A, GOLD_DIM = 0x9C7A32;

    private final long openedAt = System.currentTimeMillis();
    private GauntletGems.State seen;
    private final long[] changedAt = new long[Stone.values().length];
    private ItemStack shown = ItemStack.EMPTY;
    private int shownMask = -1;
    private int cx, cy;
    private float ringR, sockR;

    public GauntletGemsScreen() { super(Component.translatable("infinity.gauntlet.title")); }

    @Override public boolean isPauseScreen() { return false; }

    @Override protected void init() {
        cx = width / 2;
        ringR = Mth.clamp((height - 172) / 2F, 34F, 74F); // room for two button rows
        sockR = Mth.clamp(ringR * 0.22F, 11F, 16F);
        cy = height / 2 - 22;
        int by = (int) (cy + ringR + sockR + 30);
        addRenderableWidget(new GoldButton(cx - 124, by, 118, 18, Component.translatable("infinity.gauntlet.gems.insert_all"), b -> request(GauntletGems.INSERT_ALL, 0)));
        addRenderableWidget(new GoldButton(cx + 6, by, 118, 18, Component.translatable("infinity.gauntlet.gems.remove_all"), b -> request(GauntletGems.REMOVE_ALL, 0)));
        // residue bank: every stone keeps its residue inside itself (Residues vault)
        addRenderableWidget(new GoldButton(cx - 124, by + 22, 118, 18, Component.translatable("infinity.gauntlet.gems.deposit"), b -> residue(com.infinitystones.tensura.residue.Residues.DEPOSIT_ALL)));
        addRenderableWidget(new GoldButton(cx + 6, by + 22, 118, 18, Component.translatable("infinity.gauntlet.gems.withdraw"), b -> residue(com.infinitystones.tensura.residue.Residues.TAKE_ALL)));
        if (seen == null && minecraft != null && minecraft.player != null) { // best guess until the server answers
            int mask = GauntletStones.carriedMask(minecraft.player);
            GauntletGems.client = new GauntletGems.State(mask >= 0, Math.max(0, mask), 0, 0);
            seen = GauntletGems.client;
        }
        request(GauntletGems.REFRESH, 0);
    }

    /** Dark glass with a gold rim, matching the ring (the stock grey button looked out of place). */
    private static final class GoldButton extends Button {
        GoldButton(int x, int y, int w, int h, Component msg, OnPress press) { super(x, y, w, h, msg, press, DEFAULT_NARRATION); }

        @Override protected void renderWidget(net.minecraft.client.gui.GuiGraphics g, int mx, int my, float pt) {
            boolean hot = isHoveredOrFocused();
            int x = getX(), y = getY();
            g.fill(x, y, x + width, y + height, hot ? 0xE0382A10 : 0xC0120E08);
            g.fill(x + 1, y + 1, x + width - 1, y + 2, hot ? 0x60FFE08A : 0x30E9C25A); // top sheen
            g.renderOutline(x, y, width, height, hot ? 0xFFFFE08A : 0xFF9C7A32);
            g.drawCenteredString(net.minecraft.client.Minecraft.getInstance().font, getMessage(), x + width / 2, y + (height - 8) / 2, hot ? 0xFFFFFFFF : 0xFFE9C25A);
        }
    }

    private void request(int action, int socket) {
        PacketDistributor.sendToServer(new GauntletGems.Request(action, socket));
        if (action != GauntletGems.REFRESH && minecraft != null)
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.AMETHYST_BLOCK_CHIME, 1.2F, 0.9F));
    }

    private void residue(int action) {
        GauntletGems.State st = GauntletGems.client;
        for (Stone s : Stone.values()) if (bit(st.sockets() | st.loose(), s)) // only stones you have, so no 'nothing here' spam
            PacketDistributor.sendToServer(new com.infinitystones.tensura.wheel.WheelPayloads.ResidueAction(s.ordinal(), action));
        for (Stone s : Stone.values()) changedAt[s.ordinal()] = System.currentTimeMillis();
        if (minecraft != null) minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.AMETHYST_BLOCK_RESONATE, action == com.infinitystones.tensura.residue.Residues.DEPOSIT_ALL ? 0.8F : 1.3F, 0.9F));
    }

    private float sx(int i) { return cx + Mth.cos(angle(i)) * ringR; }
    private float sy(int i) { return cy + Mth.sin(angle(i)) * ringR; }
    private static float angle(int i) { return -Mth.HALF_PI + i * Mth.TWO_PI / 6; }
    private float open() { float t = Mth.clamp((System.currentTimeMillis() - openedAt) / 220F, 0F, 1F); return 1 - (1 - t) * (1 - t) * (1 - t); }
    private static boolean bit(int mask, Stone s) { return (mask >> s.ordinal() & 1) != 0; }

    private int hovered(double mx, double my) {
        for (int i = 0; i < 6; i++) {
            float dx = (float) mx - sx(i), dy = (float) my - sy(i);
            if (dx * dx + dy * dy <= (sockR + 3) * (sockR + 3)) return i;
        }
        return -1;
    }

    /** Soft vignette instead of the vanilla blur, so the world stays visible behind the gauntlet. */
    @Override public void renderBackground(GuiGraphics g, int mx, int my, float pt) {
        float a = open(), diag = Mth.sqrt(width * width + height * height) / 2F;
        WheelScreen.ringGrad(g, cx, cy, 0, diag, 0, Mth.TWO_PI, alpha(0, 60 * a), alpha(0, 150 * a));
    }

    @Override public void render(GuiGraphics g, int mx, int my, float pt) {
        long now = System.currentTimeMillis();
        GauntletGems.State st = GauntletGems.client;
        if (st != seen) {
            if (seen != null) for (Stone s : Stone.values()) if (bit(st.change(), s)) changedAt[s.ordinal()] = now;
            seen = st;
        }
        renderBackground(g, mx, my, pt);
        float open = open();
        int count = Integer.bitCount(st.sockets());
        int hover = st.gauntlet() ? hovered(mx, my) : -1;

        // dais: dark glass disc, gold rim with slow ticks, the socket ring
        float dais = ringR + sockR + 12;
        WheelScreen.ringGrad(g, cx, cy, 0, dais * (0.85F + 0.15F * open), 0, Mth.TWO_PI, alpha(0x0C0A08, 235 * open), alpha(0x1A140A, 215 * open));
        WheelScreen.ring(g, cx, cy, dais - 1.2F, dais, 0, Mth.TWO_PI, alpha(GOLD_DIM, 200 * open));
        WheelScreen.ring(g, cx, cy, ringR - 0.6F, ringR + 0.6F, 0, Mth.TWO_PI, alpha(GOLD_DIM, 110 * open));
        float spin = (now % 60000) / 60000F * Mth.TWO_PI;
        for (int k = 0; k < 24; k++) {
            float a0 = spin + k * Mth.TWO_PI / 24;
            WheelScreen.ring(g, cx, cy, dais - 5, dais - 2.5F, a0, a0 + 0.06F, alpha(GOLD, 90 * open));
        }
        for (int i = 0; i < 6; i++) { // each set stone lights its stretch of the ring
            if (!bit(st.sockets(), ORDER[i])) continue;
            float a = angle(i) + Mth.HALF_PI; // ring() counts from the top, angle() from the x axis
            WheelScreen.ring(g, cx, cy, ringR - 1.4F, ringR + 1.4F, a - 0.5F, a + 0.5F, alpha(ORDER[i].color(), 210 * open));
        }

        drawCentre(g, st, count, now, open);
        for (int i = 0; i < 6; i++) drawSocket(g, st, i, i == hover, now, open);

        // title, count and the status line that explains the click
        int ty = (int) (cy - dais - 16);
        g.drawCenteredString(font, title.copy().withStyle(ChatFormatting.BOLD), cx, ty, alpha(GOLD, 255 * open));
        Component line;
        int lineCol = 0xFFB8B8C0;
        if (!st.gauntlet()) { line = Component.translatable("infinity.gauntlet.gems.none"); lineCol = 0xFFFF8080; }
        else if (hover >= 0) {
            Stone s = ORDER[hover];
            boolean set = bit(st.sockets(), s), have = bit(st.loose(), s);
            line = Component.translatable("infinity.gauntlet.socket." + s.key).withStyle(x -> x.withColor(s.color() & 0xFFFFFF))
                    .append(Component.literal("  •  ").withStyle(ChatFormatting.DARK_GRAY))
                    .append(Component.translatable(set ? "infinity.gauntlet.gems.click_remove" : have ? "infinity.gauntlet.gems.click_insert" : "infinity.gauntlet.gems.not_carried")
                            .withStyle(ChatFormatting.GRAY));
        } else if (count == 0 && st.loose() != 0) {
            line = Component.translatable("infinity.gauntlet.gems.insert_hint");
            lineCol = alpha(GOLD, 160 + 95 * (0.5F + 0.5F * Mth.sin(now / 260F)));
        } else line = Component.literal(count + " / 6");
        g.drawCenteredString(font, line, cx, (int) (cy + dais + 6), lineCol);

        super.render(g, mx, my, pt);
    }

    /** The gauntlet itself, big, carrying the stones that are really set, with a halo in their mixed colour. */
    private void drawCentre(GuiGraphics g, GauntletGems.State st, int count, long now, float open) {
        int glow = GOLD;
        if (count > 0) {
            int r = 0, gg = 0, b = 0;
            for (Stone s : Stone.values()) if (bit(st.sockets(), s)) { int c = s.color(); r += c >> 16 & 255; gg += c >> 8 & 255; b += c & 255; }
            glow = (r / count) << 16 | (gg / count) << 8 | b / count;
        }
        float pulse = 0.5F + 0.5F * Mth.sin(now / 520F);
        float core = ringR - sockR - 6;
        WheelScreen.ringGrad(g, cx, cy, 0, core, 0, Mth.TWO_PI, alpha(glow, (40 + 30 * count / 6F + 18 * pulse) * open), alpha(glow, 0));
        if (!st.gauntlet()) return;
        if (shownMask != st.sockets()) { // rebuild the display stack only when the sockets change
            shownMask = st.sockets();
            shown = new ItemStack(GauntletStones.gauntletItem());
            List<ItemStack> six = new ArrayList<>();
            for (Stone s : Stone.values()) six.add(bit(shownMask, s) ? new ItemStack(GauntletStones.gem(s)) : ItemStack.EMPTY);
            GauntletStones.setSockets(shown, six);
        }
        float k = core / 12F * (0.8F + 0.2F * open);
        g.pose().pushPose();
        g.pose().translate(cx, cy - 2 + Mth.sin(now / 700F) * 1.2F, 120);
        g.pose().scale(k, k, k);
        g.renderItem(shown, -8, -8);
        g.pose().popPose();
    }

    private void drawSocket(GuiGraphics g, GauntletGems.State st, int i, boolean hot, long now, float open) {
        Stone s = ORDER[i];
        int c = s.color() & 0xFFFFFF;
        boolean set = bit(st.sockets(), s), have = bit(st.loose(), s);
        float rv = Mth.clamp((now - openedAt - 40L * i) / 220F, 0F, 1F); // staggered reveal
        rv = 1 - (1 - rv) * (1 - rv);
        float x = sx(i), y = sy(i), r = sockR * (0.6F + 0.4F * rv) * (hot ? 1.12F : 1F);
        long ch = changedAt[s.ordinal()];
        float flash = ch == 0 ? 0 : Mth.clamp(1 - (now - ch) / 650F, 0F, 1F);
        float pulse = 0.5F + 0.5F * Mth.sin(now / 300F + i);

        if (set) WheelScreen.ringGrad(g, x, y, r * 0.6F, r * (1.9F + 0.15F * pulse), 0, Mth.TWO_PI, alpha(c, (70 + 30 * pulse) * rv), alpha(c, 0));
        WheelScreen.ringGrad(g, x, y, 0, r, 0, Mth.TWO_PI, alpha(0x07070C, 240 * rv), alpha(set ? c : 0x1C1C24, (set ? 120 : 230) * rv));
        int rim = set ? alpha(c, (200 + 55 * pulse) * rv) : have ? alpha(c, 230 * rv) : alpha(0x45454F, 220 * rv);
        if (set || !have) WheelScreen.ring(g, x, y, r - 1.6F, r, 0, Mth.TWO_PI, rim);
        else { // carried but not set: a turning dashed rim invites the click
            float t = (now % 4000) / 4000F * Mth.TWO_PI;
            for (int k = 0; k < 8; k++) WheelScreen.ring(g, x, y, r - 1.6F, r, t + k * Mth.TWO_PI / 8, t + k * Mth.TWO_PI / 8 + 0.45F, rim);
        }
        if (hot) WheelScreen.ring(g, x, y, r + 2, r + 3.2F, 0, Mth.TWO_PI, alpha(0xFFF2C8, 230 * rv));
        if (flash > 0) WheelScreen.ring(g, x, y, r + 10 * (1 - flash), r + 10 * (1 - flash) + 2, 0, Mth.TWO_PI, alpha(c, 255 * flash));

        // the stone: bright and spinning when set, a ghost of dark glass otherwise
        float lit = set ? 1F : have ? 0.35F : 0F;
        float size = r * (set ? 0.62F : 0.5F) * (1 + 0.3F * flash);
        var pose = g.pose();
        pose.pushPose();
        pose.translate(x, y + (set ? Mth.sin(now / 420F + i) * 0.8F : 0), 200);
        pose.scale(1, -1, 1);
        pose.mulPose(Axis.XP.rotationDegrees(-18F));
        pose.mulPose(Axis.YP.rotationDegrees(set || hot ? (now % 7200) / 20F + i * 60 : 25 + i * 60));
        GemMesh.draw(pose, g.bufferSource(), s, size, lit * rv, flash);
        pose.popPose();
        g.flush();

        // banked residue: motes of it circling inside the socket, more motes the more it holds, and the amount
        int stored = minecraft == null || minecraft.player == null ? 0 : com.infinitystones.tensura.residue.Residues.stored(minecraft.player, s);
        if (stored > 0) {
            int motes = Math.min(6, 1 + (int) (Math.log10(stored) * 2));
            ItemStack mote = com.infinitystones.tensura.residue.Residues.stack(s, 1);
            float orbit = r * 0.78F, t0 = (now % 5000) / 5000F * Mth.TWO_PI * (i % 2 == 0 ? 1 : -1);
            for (int k = 0; k < motes; k++) {
                float a0 = t0 + k * Mth.TWO_PI / motes;
                float mxp = x + Mth.cos(a0) * orbit, myp = y + Mth.sin(a0) * orbit * 0.55F;
                float sc = 0.32F + 0.08F * Mth.sin(a0);
                g.pose().pushPose();
                g.pose().translate(mxp, myp, Mth.sin(a0) > 0 ? 260 : 150); // in front of / behind the gem
                g.pose().scale(sc, sc, sc);
                g.renderItem(mote, -8, -8);
                g.pose().popPose();
            }
            String n = stored >= 10000 ? (stored / 1000) + "k" : String.valueOf(stored);
            g.pose().pushPose();
            g.pose().translate(x, y + r * 0.55F, 300);
            g.pose().scale(0.6F, 0.6F, 1);
            g.drawCenteredString(font, n, 0, 0, alpha(c, 255 * rv));
            g.pose().popPose();
        }

        // name outside the ring, small, anchored away from the centre
        float a = angle(i), lr = ringR + r + 9;
        int lx = (int) (cx + Mth.cos(a) * lr), ly = (int) (cy + Mth.sin(a) * lr) - 3;
        Component name = Component.translatable("infinity.gauntlet.socket." + s.key);
        int w = font.width(name);
        int tx = Mth.cos(a) > 0.3F ? 0 : Mth.cos(a) < -0.3F ? -w : -w / 2;
        g.pose().pushPose();
        g.pose().translate(lx, ly, 0);
        g.pose().scale(0.75F, 0.75F, 1);
        g.drawString(font, name, tx, 0, set ? alpha(c, 255 * rv) : have ? alpha(0xC8C8D0, 255 * rv) : alpha(0x6A6A72, 255 * rv), true);
        g.pose().popPose();
    }

    private static int alpha(int rgb, float a) { return (Mth.clamp((int) a, 0, 255) << 24) | (rgb & 0xFFFFFF); }

    @Override public boolean mouseClicked(double mx, double my, int button) {
        if (super.mouseClicked(mx, my, button)) return true;
        if (button != 0) return false;
        GauntletGems.State st = GauntletGems.client;
        int i = st.gauntlet() ? hovered(mx, my) : -1;
        if (i < 0) return false;
        Stone stone = ORDER[i];
        request(bit(st.sockets(), stone) ? GauntletGems.REMOVE : GauntletGems.INSERT, stone.ordinal());
        return true;
    }
}
