package com.infinitystones.tensura.skill.ability.extra.fear.client;

import com.infinitystones.tensura.skill.ability.extra.fear.FearApi;
import com.infinitystones.tensura.skill.ability.extra.fear.FearNet;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static com.infinitystones.tensura.skill.ability.extra.fear.client.FearGfx.argb;

/**
 * The control room: a full-screen, mouse + keyboard admin panel. Left: the victims with live vitals. Right: tabs for the
 * view (POV / orbit / replays / audience / groups), scenes, creatures, apparitions, effects, atmosphere, god actions and
 * self-experience presets. While watching, the middle is left free so the live view stays visible.
 */
final class ControlRoomScreen extends FearUi {
    private static final String[] TABS = {"view", "scenes", "creatures", "apparitions", "effects", "env", "god", "preset"};
    private static final int[] DURATIONS = {0, 300, 600, 1200, 1800, 3600};

    private FearNet.Panel p;
    private int tab, selIdx, victimScroll, killArm;
    private EditBox voice, presetName;
    private final CompoundTag draft = freshDraft();
    private int presetSel = -1;
    /** Content column scroll (the longer tabs don't fit in small windows) and the text drawn between buttons. */
    private int scroll, contentH;
    private record Label(int x, int y, int w, Component text, boolean header) {}
    private final List<Label> labels = new ArrayList<>();
    private static final int TOP = 44;
    private int bottom() { return height - 42; }

    ControlRoomScreen(FearNet.Panel p) {
        super(Component.translatable("infinity.fear.ui.title"), 0xC01830);
        this.p = p;
    }

    private static CompoundTag freshDraft() {
        CompoundTag t = new CompoundTag();
        t.putString("name", "");
        t.putBoolean("v2", true);
        t.put("scenes", new ListTag()); t.put("creatures", new ListTag()); t.put("invites", new ListTag());
        t.putInt("cats", 15); t.putInt("intensity", 60); t.putInt("freq", 100); t.putInt("hud", FearNet.F_METER | FearNet.F_REAL); t.putInt("battery", 100); t.putInt("duration", 0); // Fear v2: the seal objective is on by default
        t.putInt("fog", 50); t.putInt("dark", 85); t.putInt("sky", 0); t.putInt("weather", 0);
        return t;
    }

    void update(FearNet.Panel np) {
        p = np;
        if (selIdx >= p.victims().size()) selIdx = Math.max(0, p.victims().size() - 1);
        boolean editing = (voice != null && voice.isFocused()) || (presetName != null && presetName.isFocused());
        if (!editing && drag == null) rebuild();
    }

    private FearNet.VInfo cur() { return p.victims().isEmpty() ? null : p.victims().get(Mth.clamp(selIdx, 0, p.victims().size() - 1)); }

    private static Component t(String k, Object... a) { return Component.translatable("infinity.fear.ui." + k, a); }

    private static Component idName(String prefix, String id) { return Component.translatableWithFallback("infinity.fear." + prefix + "." + id, id); }

    private boolean watching() { return FearState.watchMode != 0; }

    /** All tabs in one row when they fit, otherwise two rows of four (small windows / big GUI scale). */
    private int tabsPerRow(int w) { return w / TABS.length >= 72 ? TABS.length : (TABS.length + 1) / 2; }

    private int tabY(int row, int per) { return per == TABS.length ? 6 : 3 + row * 17; }

    private int cx() { return watching() ? width - 318 : lw() + 18; }

    private int cw() { return watching() ? 310 : width - lw() - 26; }

    /** Width of the victim column: 204 on wide screens, narrower at big GUI scales so the tabs keep room. */
    private int lw() { return Mth.clamp(width / 3, 120, 204); }

    // ------------------------------------------------------------------ layout

    @Override
    protected void init() {
        // the pack's HUD (bars, side slots, hotbar) shows through the see-through panel: hide it while open
        if (!hidHud) { hudWas = minecraft.options.hideGui; minecraft.options.hideGui = true; hidHud = true; }
        voice = new EditBox(font, 0, 0, 150, 14, Component.empty());
        voice.setMaxLength(40);
        voice.setHint(t("voice.hint"));
        presetName = new EditBox(font, 0, 0, 120, 14, Component.empty());
        presetName.setMaxLength(24);
        presetName.setHint(t("preset.name"));
        presetName.setValue(draft.getString("name"));
        presetName.setResponder(s -> draft.putString("name", s));
        addRenderableWidget(voice); addRenderableWidget(presetName);
        rebuild();
    }

    private void cmd(int action, String arg, int num) {
        FearNet.VInfo v = cur();
        if (v != null) FearClient.cmd(action, v.id(), arg, num);
    }

    @Override
    protected void layout() {
        voice.visible = voice.active = false; presetName.visible = presetName.active = false;
        int x = cx(), y = 44, w = cw();
        // premium tab bar
        int per = tabsPerRow(w), tabW = w / per, th = per == TABS.length ? 22 : 15;
        for (int i = 0; i < TABS.length; i++) {
            final int k = i;
            add(x + (i % per) * tabW, tabY(i / per, per), tabW - 2, th, t("tab." + TABS[i]), tab == i, () -> { tab = k; rebuild(); });
        }
        // left column - victim list
        int ly = 44;
        List<FearNet.VInfo> vs = p.victims();
        for (int i = 0; i < vs.size(); i++) {
            final int k = i;
            Btn b = add(8, ly + i * 48, lw(), 44, Component.empty(), i == selIdx, () -> { selIdx = k; rebuild(); });
            b.label = Component.literal(vs.get(i).name());
        }
        boolean inRealm = Minecraft.getInstance().level != null && Minecraft.getInstance().level.dimension() == com.infinitystones.tensura.skill.ability.extra.fear.FearRealm.DIM;
        if (inRealm && FearState.watchMode == 0) add(8, height - 58, lw(), 18, t("booth.leave"), false, () -> { FearClient.cmd(FearNet.STOP_WATCH, new UUID(0, 0), "", 0); onClose(); });
        else add(8, height - 58, lw(), 18, t("booth"), false, () -> { FearClient.cmd(FearNet.BOOTH, new UUID(0, 0), "", 0); onClose(); });
        add(8, height - 38, lw(), 18, t("release_all"), false, () -> FearClient.cmd(FearNet.RELEASE_ALL, new UUID(0, 0), "", 0)).danger = true;
        add(8, height - 18, lw(), 14, t("close"), false, this::onClose);
        labels.clear();
        int firstContent = btns.size();
        Grid g = new Grid(x, y - scroll, w);
        FearNet.VInfo v = cur();
        switch (tab) {
            case 0 -> tabView(g, v);
            case 1 -> { g.title("scenes"); for (String s : p.scenes()) { g.btn(idName("scene", s), v != null && s.equals(v.scene()), () -> cmd(FearNet.SCENE, s, 0)); } }
            case 2 -> tabCreatures(g);
            case 3 -> { g.title("apparitions"); for (String s : p.apparitions()) g.btn(idName("apparition", s), false, () -> cmd(FearNet.APPARITION, s, 0)); g.btn(t("random"), false, () -> cmd(FearNet.APPARITION, "", 0)); }
            case 4 -> { g.title("effects"); for (int k : FearNet.EFFECTS) g.btn(Component.translatable("infinity.fear.fx." + k), false, () -> cmd(FearNet.FX, "", k)); }
            case 5 -> tabEnv(g, v);
            case 6 -> tabGod(g, v);
            default -> tabPreset(g);
        }
        g.row();
        contentH = g.y + scroll - TOP;
        int maxScroll = Math.max(0, contentH - (bottom() - TOP));
        if (scroll > maxScroll) { scroll = maxScroll; rebuild(); return; }
        for (int i = firstContent; i < btns.size(); i++) { Btn b = btns.get(i); b.hidden = b.y < TOP || b.y + b.h > bottom(); }
        for (EditBox e : new EditBox[]{voice, presetName}) if (e.visible && (e.getY() < TOP || e.getY() + e.getHeight() > bottom())) e.visible = e.active = false;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        if (mx >= cx() && mx < cx() + cw() && contentH > bottom() - TOP) {
            scroll = Mth.clamp(scroll - (int) (sy * 24), 0, Math.max(0, contentH - (bottom() - TOP)));
            rebuild();
            return true;
        }
        return super.mouseScrolled(mx, my, sx, sy);
    }

    private final class Grid {
        final int x0, w; int x, y, col; static final int COLS = 3;
        Grid(int x, int y, int w) { this.x0 = x; this.x = x; this.y = y; this.w = w; }
        int bw() { return (w - 8 * (COLS - 1)) / COLS; }
        Btn btn(Component label, boolean on, Runnable r) {
            Btn b = add(x0 + col * (bw() + 8), y, bw(), 20, label, on, r);
            if (++col >= COLS) { col = 0; y += 24; }
            return b;
        }
        void row() { if (col != 0) { col = 0; y += 24; } }
        /** Section header: a small caps label with a rule. */
        void title(String key) { row(); y += 4; labels.add(new Label(x0, y, w, t("sec." + key), true)); y += 13; }
        /** A row with a name on the left and compact buttons on the right; returns the x of the first button. */
        int item(Component name, int buttons) {
            row();
            labels.add(new Label(x0 + 4, y + 5, w - buttons * 64, name, false));
            y += 22;
            return x0 + w - buttons * 64;
        }
        void gap(int px) { y += px; }
    }

    private void tabView(Grid g, FearNet.VInfo v) {
        g.title("watch");
        g.btn(t("pov"), FearState.watchMode == 1, () -> cmd(FearNet.POV, "", 0));
        g.btn(t("orbit"), FearState.watchMode == 2, () -> cmd(FearNet.ORBIT, "", 0));
        g.btn(t("stop_watch"), false, () -> FearClient.cmd(FearNet.STOP_WATCH, new UUID(0, 0), "", 0));
        if (v != null && p.highlights().stream().anyMatch(h -> h.victim().equals(v.id()))) g.title("replays");
        for (FearNet.Hl h : p.highlights()) {
            if (v == null || !h.victim().equals(v.id())) continue;
            g.btn(Component.translatable(h.label()).append(" · " + h.ago() + "s"), false, () -> FearClient.cmd(FearNet.REPLAY, h.victim(), "", h.index()));
        }
        if (!p.candidates().isEmpty() || !p.audience().isEmpty()) g.title("audience");
        for (FearNet.Cand c : p.candidates()) g.btn(t("invite", c.name()), false, () -> { if (v != null) FearClient.cmd(FearNet.INVITE, c.id(), v.id().toString(), 0); });
        for (FearNet.Cand c : p.audience()) g.btn(t("kick", c.name()), false, () -> FearClient.cmd(FearNet.KICK_AUDIENCE, c.id(), "", 0)).danger = true;
        if (p.victims().size() > 1) g.title("groups");
        for (FearNet.VInfo o : p.victims()) {
            if (v == null || o.id().equals(v.id())) continue;
            boolean same = o.slot() == v.slot();
            g.btn(same ? t("split", o.name()) : t("join", o.name()), same, () -> {
                if (same) FearClient.cmd(FearNet.SPLIT, o.id(), "", 0); else FearClient.cmd(FearNet.JOIN, v.id(), o.id().toString(), 0);
            });
        }
    }

    private void tabCreatures(Grid g) {
        FearNet.VInfo v = cur();
        g.title("mode");
        g.btn(t("all_scare"), false, () -> cmd(FearNet.MODE, "", FearApi.SCARE));
        g.btn(t("all_killer"), v != null && (v.flags() & 4) != 0, () -> cmd(FearNet.MODE, "", FearApi.HUNT)).danger = true;
        g.btn(t("despawn_all"), false, () -> cmd(FearNet.DESPAWN, "", 0));
        g.title("spawn");
        for (String id : p.creatures()) {
            int bx = g.item(Component.translatableWithFallback("entity.infinity.fear_" + id, Character.toUpperCase(id.charAt(0)) + id.substring(1)), 3), by = g.y - 22;
            add(bx, by, 60, 18, t("row.scare"), false, () -> cmd(FearNet.SPAWN, id, FearApi.SCARE));
            add(bx + 64, by, 60, 18, t("row.kill"), false, () -> cmd(FearNet.SPAWN, id, FearApi.HUNT)).danger = true;
            add(bx + 128, by, 60, 18, t("row.hunt"), false, () -> cmd(FearNet.MODE, id, FearApi.HUNT));
        }
    }

    private void tabEnv(Grid g, FearNet.VInfo v) {
        int bw = g.bw();
        g.title("atmos");
        // dials for atmosphere controls (up = more intense/dangerous)
        dial(g.x0, g.y, 56, t("fog"), 0, 100, p.fog(), val -> cmd(FearNet.ENV, "fog", val));
        dial(g.x0 + 64, g.y, 56, t("dark"), 0, 100, p.dark(), val -> cmd(FearNet.ENV, "dark", val));
        g.y += 76;
        g.title("sky");
        for (int i = 0; i < 4; i++) { final int k = i; g.btn(t("sky." + i), p.sky() == i, () -> cmd(FearNet.ENV, "sky", k)); }
        g.title("weather");
        for (int i = 0; i < 4; i++) { final int k = i; g.btn(t("weather." + i), p.weather() == i, () -> cmd(FearNet.ENV, "weather", k)); }
        g.title("hud");
        int hud = v == null ? 0 : v.hud();
        g.btn(t("hud.meter"), (hud & FearNet.F_METER) != 0, () -> cmd(FearNet.HUD, "meter", (hud & FearNet.F_METER) != 0 ? 0 : 1));
        g.btn(t("hud.fake"), (hud & FearNet.F_FAKE) != 0, () -> cmd(FearNet.HUD, "fake", (hud & FearNet.F_FAKE) != 0 ? 0 : 1));
        g.btn(t("hud.real"), (hud & FearNet.F_REAL) != 0, () -> cmd(FearNet.HUD, "real", (hud & FearNet.F_REAL) != 0 ? 0 : 1));
        g.btn(t("hud.blackout"), (hud & FearNet.F_BLACKOUT) != 0, () -> cmd(FearNet.HUD, "blackout", (hud & FearNet.F_BLACKOUT) != 0 ? 0 : 1));
        g.btn(t("hud.unlimited"), (hud & FearNet.F_UNLIMITED) != 0, () -> cmd(FearNet.HUD, "unlimited", (hud & FearNet.F_UNLIMITED) != 0 ? 0 : 1)).danger = true;
        g.title("battery");
        g.btn(t("battery.kill"), false, () -> cmd(FearNet.BATTERY, "", 0)).danger = true;
        g.btn(t("battery.drain"), false, () -> cmd(FearNet.BATTERY, "", 1));
        g.btn(t("battery.full"), false, () -> cmd(FearNet.BATTERY, "", 2));
        g.title("director");
        g.btn(t("auto"), p.auto(), () -> cmd(FearNet.AUTO, "", p.auto() ? 0 : 1));
    }

    private void tabGod(Grid g, FearNet.VInfo v) {
        g.title("actions");
        g.btn(killArm > 0 ? t("kill_confirm") : t("kill"), killArm > 0, () -> {
            if (killArm > 0) { cmd(FearNet.KILL, "", 0); killArm = 0; } else killArm = 100;
            rebuild();
        }).danger = true;
        g.btn(t("steal"), false, () -> { cmd(FearNet.STEAL, "", 0); onClose(); });
        g.btn(t("heal"), false, () -> cmd(FearNet.HEAL, "", 0));
        g.btn(t("freeze"), v != null && (v.flags() & 2) != 0, () -> cmd(FearNet.FREEZE, "", 0));
        g.btn(t("pull"), false, () -> cmd(FearNet.PULL, "", 0));
        g.title("voice");
        voice.setX(g.x0); voice.setY(g.y + 2); voice.setWidth(g.w - 74); voice.visible = voice.active = true;
        add(g.x0 + g.w - 70, g.y, 70, 20, t("voice.send"), false, () -> { cmd(FearNet.VOICE, voice.getValue(), 0); voice.setValue(""); });
        g.y += 28;
        if (!p.candidates().isEmpty()) g.title("send");
        for (FearNet.Cand c : p.candidates()) g.btn(t("send", c.name()), false, () -> FearClient.cmd(FearNet.SEND, c.id(), "", 0));
    }

    // ------------------------------------------------------------------ presets (self experience)

    private ListTag list(String k) { return draft.getList(k, Tag.TAG_STRING); }

    private void toggleIn(String key, String value) {
        ListTag l = list(key), out = new ListTag();
        boolean had = false;
        for (Tag e : l) { if (e.getAsString().equals(value)) had = true; else out.add(e); }
        if (!had) out.add(StringTag.valueOf(value));
        draft.put(key, out);
    }

    private void tabPreset(Grid g) {
        presetName.setX(g.x0); presetName.setY(g.y + 2); presetName.setWidth(Math.max(60, g.w - 150)); presetName.visible = presetName.active = true;
        add(g.x0 + g.w - 146, g.y, 70, 20, t("preset.save"), false, () -> { if (!draft.getString("name").isBlank()) PacketDistributor.sendToServer(new FearNet.PresetSave(draft.copy())); });
        add(g.x0 + g.w - 72, g.y, 70, 20, t("preset.delete"), false, () -> { if (!draft.getString("name").isBlank()) FearClient.cmd(FearNet.PRESET_DELETE, new UUID(0, 0), draft.getString("name"), 0); }).danger = true;
        g.y += 24;
        add(g.x0, g.y, g.w, 20, t("preset.enter"), false, () -> { FearClient.cmd(FearNet.SELF_ENTER, new UUID(0, 0), draft.getString("name"), 0); onClose(); }).danger = true;
        g.y += 28;
        if (!FearState.presets.isEmpty()) g.title("saved");
        for (int i = 0; i < FearState.presets.size(); i++) {
            CompoundTag pr = FearState.presets.get(i);
            final int k = i;
            g.btn(Component.literal(pr.getString("name")), i == presetSel, () -> {
                presetSel = k;
                CompoundTag c = FearState.presets.get(k).copy();
                for (String key : c.getAllKeys()) draft.put(key, c.get(key));
                presetName.setValue(draft.getString("name"));
                rebuild();
            });
        }
        g.title("scenes");
        for (String s : p.scenes()) {
            int idx = -1, n = 0;
            for (Tag e : list("scenes")) { n++; if (e.getAsString().equals(s)) idx = n; }
            final String id = s;
            g.btn(idx > 0 ? Component.literal(idx + ". ").append(idName("scene", s)) : idName("scene", s), idx > 0, () -> { toggleIn("scenes", id); rebuild(); });
        }
        g.title("creatures");
        for (String s : p.creatures()) {
            String mode = "";
            for (Tag e : list("creatures")) if (e.getAsString().startsWith(s + ":")) mode = e.getAsString().substring(s.length() + 1);
            final String id = s, fm = mode;
            g.btn(idName("creature", s).copy().append(fm.isEmpty() ? "" : fm.equals("1") ? " ☠" : " ◌"), !fm.isEmpty(), () -> {
                ListTag out = new ListTag();
                for (Tag e : list("creatures")) if (!e.getAsString().startsWith(id + ":")) out.add(e);
                if (fm.isEmpty()) out.add(StringTag.valueOf(id + ":0")); else if (fm.equals("0")) out.add(StringTag.valueOf(id + ":1"));
                draft.put("creatures", out);
                rebuild();
            });
        }
        g.title("cats");
        int cats = draft.getInt("cats");
        String[] cn = {"sounds", "visual", "apparitions", "heavy"};
        for (int i = 0; i < 4; i++) { final int bit = 1 << i; g.btn(t("cat." + cn[i]), (cats & bit) != 0, () -> { draft.putInt("cats", draft.getInt("cats") ^ bit); rebuild(); }); }
        g.title("hud");
        int hud = draft.getInt("hud");
        g.btn(t("hud.meter"), (hud & FearNet.F_METER) != 0, () -> { draft.putInt("hud", draft.getInt("hud") ^ FearNet.F_METER); rebuild(); });
        g.btn(t("hud.fake"), (hud & FearNet.F_FAKE) != 0, () -> { draft.putInt("hud", draft.getInt("hud") ^ FearNet.F_FAKE); rebuild(); });
        g.btn(t("hud.real"), (hud & FearNet.F_REAL) != 0, () -> { draft.putInt("hud", draft.getInt("hud") ^ FearNet.F_REAL); rebuild(); });
        g.btn(t("hud.blackout"), (hud & FearNet.F_BLACKOUT) != 0, () -> { draft.putInt("hud", draft.getInt("hud") ^ FearNet.F_BLACKOUT); rebuild(); });
        g.btn(t("hud.unlimited"), (hud & FearNet.F_UNLIMITED) != 0, () -> { draft.putInt("hud", draft.getInt("hud") ^ FearNet.F_UNLIMITED); rebuild(); }).danger = true;
        g.title("tuning");
        // dials for intensity and frequency (danger-level controls)
        dial(g.x0, g.y, 56, t("intensity"), 0, 100, draft.getInt("intensity"), v -> draft.putInt("intensity", v));
        dial(g.x0 + 64, g.y, 56, t("freq"), 10, 200, draft.getInt("freq"), v -> draft.putInt("freq", v));
        dial(g.x0 + 128, g.y, 56, t("battery"), 10, 100, draft.getInt("battery"), v -> draft.putInt("battery", v));
        g.y += 76;
        // sliders for atmosphere (fine-tuning)
        int bw = g.bw();
        slider(g.x0, g.y, bw, t("fog"), 0, 100, draft.getInt("fog"), v -> draft.putInt("fog", v));
        slider(g.x0 + bw + 8, g.y, bw, t("dark"), 0, 100, draft.getInt("dark"), v -> draft.putInt("dark", v));
        g.y += 26;
        int di = 0;
        for (int i = 0; i < DURATIONS.length; i++) if (DURATIONS[i] == draft.getInt("duration")) di = i;
        final int cdi = di;
        g.btn(t("duration", DURATIONS[di] == 0 ? t("until_leave") : Component.literal(DURATIONS[di] / 60 + " min")), false, () -> { draft.putInt("duration", DURATIONS[(cdi + 1) % DURATIONS.length]); rebuild(); });
        g.btn(t("sky.cycle", draft.getInt("sky")), false, () -> { draft.putInt("sky", (draft.getInt("sky") + 1) % 4); rebuild(); });
        g.btn(t("weather.cycle", draft.getInt("weather")), false, () -> { draft.putInt("weather", (draft.getInt("weather") + 1) % 4); rebuild(); });
        if (!p.candidates().isEmpty()) g.title("invites");
        for (FearNet.Cand c : p.candidates()) {
            boolean inv = false;
            for (Tag e : list("invites")) if (e.getAsString().equals(c.id().toString())) inv = true;
            g.btn(t("invite", c.name()), inv, () -> { toggleIn("invites", c.id().toString()); rebuild(); });
        }
    }

    // ------------------------------------------------------------------ rendering

    @Override
    public void tick() {
        super.tick();
        if (killArm > 0 && --killArm == 0) rebuild();
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        if (!watching()) g.fill(0, 0, width, height, argb(0.62F, 0x050204));
        else { g.fill(0, 0, lw() + 12, height, argb(0.62F, 0x050204)); g.fill(width - 322, 0, width, height, argb(0.62F, 0x050204)); }
        // premium header gradient
        FearGfx.vgrad(g, 0, 0, width, 38, argb(0.85F, 0x300008), argb(0F, 0x300008));
        // header accent line
        g.fill(0, 37, width, 38, argb(0.6F, accent));
        g.drawString(font, t("title"), 12, 10, 0xFFE0A0A0, true);
        g.pose().pushPose();
        g.pose().translate(12, 23, 0);
        g.pose().scale(0.7F, 0.7F, 1);
        g.drawString(font, t("hint"), 0, 0, 0xFF8A7070, false);
        g.pose().popPose();
        // tab bar highlight
        int tx = cx(), tw = cw();
        int per = tabsPerRow(tw), activeTabX = tx + (tab % per) * (tw / per), ly = tabY(tab / per, per) + (per == TABS.length ? 22 : 15);
        g.fill(activeTabX, ly, activeTabX + tw / per - 2, ly + 2, argb(0.9F, accent));
        FearNet.VInfo cur = cur();
        // victim cards with premium styling
        List<FearNet.VInfo> vs = p.victims();
        for (int i = 0; i < vs.size(); i++) {
            FearNet.VInfo v = vs.get(i);
            int y = 44 + i * 48;
            boolean sel = i == selIdx;
            // card background
            g.fill(8, y, 8 + lw(), y + 44, argb(sel ? 0.45F : 0.25F, 0x0A0608));
            if (sel) g.fill(8, y, 10, y + 44, argb(0.9F, accent));
            // health bar
            float hp = Mth.clamp(v.health() / 20F, 0, 1);
            g.fill(14, y + 18, 14 + (int) ((lw() - 12) * hp), y + 21, argb(0.9F, hp > 0.5F ? 0xC83030 : 0xE06030));
            // fear bar with color shift
            float fk = Mth.clamp(v.fear() / 100F, 0, 1);
            int fearCol = fk > 0.66F ? 0xFF3040 : fk > 0.33F ? 0xD0A040 : 0x40C870;
            g.fill(14, y + 24, 14 + (int) ((lw() - 12) * fk), y + 27, argb(0.9F, fearCol));
            // info text
            g.drawString(font, Component.empty().append(idName("scene", v.scene())).append(" · " + v.secs() / 60 + ":" + String.format("%02d", v.secs() % 60)), 14, y + 30, 0xFFB8A8A0, false);
            String fl = ((v.flags() & 1) != 0 ? "☼ " : "○ ") + ((v.flags() & 2) != 0 ? "❄ " : "") + ((v.flags() & 4) != 0 ? "☠ " : "") + ((v.flags() & 8) != 0 ? "◉" : "") + " " + v.battery() + "%";
            g.drawString(font, fl, 8 + lw() - font.width(fl) - 4, y + 18 - 12, 0xFFC8B890, false);
            g.drawString(font, v.name(), 14, y + 6, sel ? 0xFFFFE8D0 : 0xFFD0C0B8, false);
        }
        if (vs.isEmpty()) g.drawString(font, t("no_victims"), 14, 50, 0xFF907878, false);
        scanlines(g, 0, 0, watching() ? lw() + 12 : width, height, 0.10F);
        for (Label l : labels) {
            if (l.y() < TOP - 2 || l.y() + 9 > bottom()) continue;
            if (l.header()) {
                int lw0 = (int) (font.width(l.text()) * 0.75F);
                g.pose().pushPose();
                g.pose().translate(l.x(), l.y(), 0);
                g.pose().scale(0.75F, 0.75F, 1);
                g.drawString(font, l.text(), 0, 0, argb(0.95F, 0xE07070), false);
                g.pose().popPose();
                g.fill(l.x() + lw0 + 6, l.y() + 3, l.x() + l.w(), l.y() + 4, argb(0.45F, accent));
            } else fitLabel(g, l.text(), l.x(), l.y(), l.w() - 8, 0xFFD8C8C0);
        }
        if (contentH > bottom() - TOP) { // scroll bar
            int track = bottom() - TOP, bar = Math.max(16, track * track / contentH), x0 = cx() + cw() + 3;
            int by = TOP + (int) ((track - bar) * (scroll / (float) Math.max(1, contentH - track)));
            g.fill(x0, TOP, x0 + 2, bottom(), argb(0.25F, 0xFFFFFF));
            g.fill(x0, by, x0 + 2, by + bar, argb(0.85F, accent));
        }
        drawBtns(g, mx, my, pt);
        drawToast(g, cx() + 4, height - 22);
        if (cur != null) g.drawString(font, Component.translatable("infinity.fear.ui.selected", cur.name()), cx(), height - 36, 0xFFA89890, false);
        super.render(g, mx, my, pt);
    }

    @Override public void renderBackground(GuiGraphics g, int mx, int my, float pt) {}

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        boolean typing = (voice != null && voice.isFocused()) || (presetName != null && presetName.isFocused());
        if (!typing) {
            if (key == GLFW.GLFW_KEY_ESCAPE || FearClient.PANEL_KEY.matches(key, scan)) { onClose(); return true; }
            if (key >= GLFW.GLFW_KEY_1 && key <= GLFW.GLFW_KEY_8) { tab = key - GLFW.GLFW_KEY_1; rebuild(); return true; }
            if (key == GLFW.GLFW_KEY_TAB && !p.victims().isEmpty()) { selIdx = (selIdx + 1) % p.victims().size(); rebuild(); return true; }
        } else if (key == GLFW.GLFW_KEY_ESCAPE) { setFocused(null); return true; }
        if (typing && key == GLFW.GLFW_KEY_ENTER && voice.isFocused()) { cmd(FearNet.VOICE, voice.getValue(), 0); voice.setValue(""); return true; }
        return super.keyPressed(key, scan, mods);
    }

    private boolean hidHud, hudWas;

    @Override
    public void removed() {
        if (hidHud) minecraft.options.hideGui = hudWas;
        super.removed();
    }

    @Override
    public void onClose() {
        PacketDistributor.sendToServer(new FearNet.Request(false));
        Minecraft.getInstance().setScreen(null);
    }
}