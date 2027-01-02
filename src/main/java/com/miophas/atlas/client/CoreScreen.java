// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.client;

import com.miophas.atlas.Atlas;
import com.miophas.atlas.engine.geom.Kind;
import com.miophas.atlas.net.Net;
import com.miophas.atlas.world.CoreEntity;
import com.miophas.atlas.world.CoreMenu;
import com.miophas.atlas.world.Plans;
import com.miophas.atlas.world.Store;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeSet;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.neoforge.network.PacketDistributor;

/** The window of a building: what it does, how its site gets on, what lies in its store and what it makes. The frame is that of the game; figures stand in sunk fields. */
public final class CoreScreen extends AbstractContainerScreen<CoreMenu> {
    private enum Page { RUN, SITE, STORE, MAKE }
    private static final int INK = 0x404040, PALE = 0xE6E8EA, DIM = 0x9AA0A6, GOOD = 0x8FD19E, WARN = 0xF2B84B, BAD = 0xF07A5E, FIELD = 0xFF24272B, W = CoreMenu.WIDTH, TOP = 34, END = 142, ROWS = 4, COLS = 13;
    private static Page page = Page.RUN; private CompoundTag seen = new CompoundTag(), plan = new CompoundTag(); private final Map<String, Long> goods = new LinkedHashMap<>(); private EditBox search, number; private String words = "", chosen = "", amount = "1"; private int scroll, sure; private List<String> found = List.of(); private static List<String> makes; private static Object from; private boolean earth; private String shape = "";
    private final List<Runnable> tips = new ArrayList<>();

    public CoreScreen(CoreMenu m, Inventory inv, Component title) { super(m, inv, title); imageWidth = W; imageHeight = CoreMenu.HEIGHT; titleLabelX = 8; titleLabelY = 6; inventoryLabelX = (W - 162) / 2; inventoryLabelY = CoreMenu.INVENTORY - 11; }
    private CoreEntity core() { return menu.core; } private boolean factory() { return core() != null && core().work.id().equals("daedalus"); } private boolean ring() { return core() != null && core().work.id().equals("hyperion"); } private boolean freight() { return core() != null && core().work.id().equals("hermes"); } private boolean yard() { return core() != null && core().work.id().equals("argus"); } private boolean makes() { return factory() || ring() || freight() || yard(); }
    private void send(String what, long n, String text) { if (core() != null) PacketDistributor.sendToServer(new Net.Order(core().getBlockPos(), what, n, text)); }
    private static Component t(String key, Object... with) { return Component.translatable("si_atlas." + key, with); }

    /** A report came. */
    static void hear(Net.Report r) { if (Minecraft.getInstance().screen instanceof CoreScreen s && s.core() != null && s.core().getBlockPos().equals(r.pos())) { if (r.what().equals("plan")) s.plan = r.tag(); else { s.seen = r.tag(); if (r.tag().contains("goods")) { s.goods.clear(); var g = r.tag().getCompound("goods"); g.getAllKeys().stream().sorted(Comparator.comparingLong((String k) -> -g.getLong(k))).forEach(k -> s.goods.put(k, g.getLong(k))); } var now = s.seen.getInt("layout") + "/" + s.seen.getString("job") + "/" + s.seen.getBoolean("paused") + "/" + s.seen.getBoolean("run") + "/" + s.seen.getLong("volt") + "/" + s.seen.getBoolean("whole") + "/" + chosen(s.seen) + s.seen.getString("aim") + lines(s.seen); if (!now.equals(s.shape)) { s.shape = now; s.rebuildWidgets(); } } } }

    private static String lines(CompoundTag t) { var b = new StringBuilder(); var l = t.getList("lines", Tag.TAG_COMPOUND); for (int i = 0; i < l.size(); i++) { var q = l.getCompound(i); b.append(q.getBoolean("gives") ? 'g' : 't').append(q.getBoolean("off") ? '0' : '1').append(q.getInt("rank")).append(q.getInt("tier")).append(';'); } return b.toString(); }
    private static String chosen(CompoundTag t) { var b = new StringBuilder(); var z = t.getList("zones", Tag.TAG_COMPOUND); for (int i = 0; i < z.size(); i++) b.append(z.getCompound(i).getBoolean("chosen") ? '1' : '0'); return b.toString(); }
    /** The height of a zone in the list: more of them stand closer together. */
    private int line() { return Math.clamp(68 / Math.max(1, seen.getList("zones", Tag.TAG_COMPOUND).size()), 10, 13); }
    /** New buttons, but who is typing goes on typing. */
    @Override protected void rebuildWidgets() { var old = getFocused(); int box = old == null ? 0 : old == search ? 1 : old == number ? 2 : 0, at = box == 1 ? search.getCursorPosition() : box == 2 ? number.getCursorPosition() : 0; super.rebuildWidgets(); var b = box == 1 ? search : box == 2 ? number : null; setFocused(b); if (b != null) b.moveCursorTo(at, false); }

    // ---- the buttons of each page
    private Button button(int x, int y, int w, Component c, Runnable what) { return button(x, y, w, c, null, what); }
    private Button button(int x, int y, int w, Component c, Component tip, Runnable what) { var b = Button.builder(c, q -> what.run()).bounds(leftPos + x, topPos + y, w, 16).build(); if (tip != null) b.setTooltip(Tooltip.create(tip)); return addRenderableWidget(b); }
    @Override protected void init() {
        super.init(); if (core() == null) return; if (page == Page.MAKE && !makes()) page = Page.RUN; int x = 8; for (var p : Page.values()) { if (p == Page.MAKE && !makes()) continue; var c = t("page." + (p == Page.MAKE && freight() ? "want" : p == Page.MAKE && yard() ? "lines" : p.name().toLowerCase(Locale.ROOT))); int w = Math.max(44, font.width(c) + 10); var b = button(x, 16, w, c, () -> { page = p; scroll = 0; sure = 0; rebuildWidgets(); }); b.active = p != page; x += w + 2; }
        search = number = null; var mode = seen.getString("job"); boolean idle = mode.equals("REST") || mode.equals("DONE") || mode.isEmpty(), paused = seen.getBoolean("paused");
        switch (page) {
            case RUN -> { boolean on = seen.getBoolean("run"); var b = button(W - 78, END - 18, 70, t(on ? "button.stop" : "button.start"), () -> send("run", on ? 0 : 1, "")); b.active = on || seen.getBoolean("whole"); if (core().work.id().equals("helios")) button(W - 78, END - 36, 70, t("button.trip"), t("button.trip.tip"), () -> send("trip", 0, "")).active = on;
                if (yard() || still()) return; int i = tier(seen.getLong("volt")); button(106, END - 18, 14, Component.literal("<"), () -> send("volt", i - 1, "")).active = i > 0; button(160, END - 18, 14, Component.literal(">"), () -> send("volt", i + 1, "")).active = i < 13; }
            case SITE -> {
                int n = core().work.layouts().size(), l = seen.getInt("layout"); if (n > 1) { button(8, TOP, 14, Component.literal("<"), () -> send("layout", l - 1, "")).active = l > 0 && idle; button(84, TOP, 14, Component.literal(">"), () -> send("layout", l + 1, "")).active = l < n - 1 && idle; }
                boolean out = Scenes.outlined(core().getBlockPos()); button(8, END - 18, 46, t(out ? "button.hide" : "button.show"), t("button.show.tip"), () -> { Scenes.outline(core(), !out); rebuildWidgets(); });
                button(56, END - 18, 46, t("button.look"), t("button.look.tip"), () -> send("look", 0, "")).active = idle;
                if (idle) { boolean done = mode.equals("DONE"); button(104, END - 18, 50, t(done ? "button.repair" : "button.build"), t(done ? "button.repair.tip" : "button.build.tip"), () -> send(done ? "repair" : "build", earth ? 1 : 0, "")); } else button(104, END - 18, 50, t(paused ? "button.go" : "button.pause"), () -> send("pause", 0, ""));
                button(156, END - 18, 46, t("button.earth." + (earth ? "on" : "off")), t("button.earth.tip"), () -> { earth = !earth; rebuildWidgets(); }); button(204, END - 18, 44, sure > 0 ? t("button.sure").copy().withStyle(s -> s.withColor(BAD)) : t("button.remove"), t("button.remove.tip"), () -> { if (sure > 0) { sure = 0; send("remove", 0, ""); } else sure = 60; rebuildWidgets(); }).active = !mode.equals("REMOVE");
                var z = seen.getList("zones", Tag.TAG_COMPOUND); for (int i = 0, h = line(); i < z.size() && i < 6; i++) { var q = z.getCompound(i); if (!q.getBoolean("optional")) continue; int k = i; button(84, TOP + 20 + i * h, 14, Component.literal(q.getBoolean("chosen") ? "x" : " "), t("button.zone.tip"), () -> send("zone", k, "")).setHeight(h - 1); } }
            case STORE -> search(8, 120);
            case MAKE -> { if (yard()) { lineButtons(); return; } if (ring()) { button(W - 78, END - 18, 70, t("button.any"), t("button.any.tip"), () -> send("aim", 0, "")).active = !seen.getString("aim").isEmpty(); return; } search(8, 90); number = new EditBox(font, leftPos + 102, topPos + TOP, 44, 14, Component.empty()); number.setMaxLength(7); number.setValue(amount); number.setFilter(s -> s.chars().allMatch(Character::isDigit)); number.setResponder(s -> { amount = s; ask(); }); addRenderableWidget(number); button(150, TOP - 1, 46, t(freight() ? "button.want" : "button.make"), t(freight() ? "button.want.tip" : "button.make.tip"), () -> { if (!chosen.isEmpty()) send(freight() ? "want" : "make", count(), chosen); }); }
        }
    }
    private void search(int x, int w) { search = new EditBox(font, leftPos + x, topPos + TOP, w, 14, t("search")); search.setHint(t("search").copy().withColor(DIM)); search.setMaxLength(64); search.setValue(words); search.setResponder(s -> { words = s; scroll = 0; find(); }); addRenderableWidget(search); find(); }
    private long count() { try { return Math.max(1, Long.parseLong(amount)); } catch (NumberFormatException e) { return 1; } } private void ask() { if (!chosen.isEmpty() && factory()) send("plan", count(), chosen); }
    private static int tier(long v) { int i = 0; while (i < 13 && CoreEntity.voltage(i) < v) i++; return i; }
    private boolean fits(String key) { if (words.isBlank()) return true; var w = words.toLowerCase(Locale.ROOT).trim(); return key.contains(w) || Store.item(key).getDescription().getString().toLowerCase(Locale.ROOT).contains(w); }
    private void find() {
        if (page != Page.MAKE || ring() || yard()) return; if (freight()) { wares(); return; } var mc = Minecraft.getInstance(); if (mc.level == null) return; var m = mc.level.getRecipeManager(); if (makes == null || from != m) { from = m; var all = new TreeSet<String>(); var access = mc.level.registryAccess(); m.getAllRecipesFor(RecipeType.CRAFTING).forEach(r -> { if (!r.value().isSpecial()) add(all, r.value().getResultItem(access)); }); m.getAllRecipesFor(RecipeType.SMELTING).forEach(r -> add(all, r.value().getResultItem(access))); makes = List.copyOf(all); } found = makes.stream().filter(this::fits).toList();
    }
    /** What a station can ask for: what lies anywhere in its network, and every other thing by its name. */
    private void wares() {
        var l = new ArrayList<String>(); var spare = seen.getCompound("spare"); var w = seen.getList("wants", Tag.TAG_COMPOUND); for (int i = 0; i < w.size(); i++) l.add(w.getCompound(i).getString("item")); spare.getAllKeys().stream().sorted(Comparator.comparingLong((String k) -> -spare.getLong(k)).thenComparing(k -> k)).filter(k -> !l.contains(k)).forEach(l::add); for (var k : goods.keySet()) if (!l.contains(k)) l.add(k);
        if (!words.isBlank()) { var known = new java.util.HashSet<>(l); for (var i : net.minecraft.core.registries.BuiltInRegistries.ITEM) if (i != net.minecraft.world.item.Items.AIR) { var k = Store.key(i); if (!known.contains(k) && fits(k)) l.add(k); } } found = l.stream().filter(this::fits).toList();
    }
    private static void add(TreeSet<String> all, ItemStack s) { if (!s.isEmpty() && s.isComponentsPatchEmpty()) all.add(Store.key(s.getItem())); }
    @Override protected void containerTick() { if (sure > 0 && --sure == 0) rebuildWidgets(); if (page == Page.MAKE && freight() && minecraft != null && minecraft.level != null && minecraft.level.getGameTime() % 20 == 0) wares(); if (page == Page.MAKE && factory() && !chosen.isEmpty() && minecraft != null && minecraft.level != null && minecraft.level.getGameTime() % 40 == 0) ask(); }

    // ---- drawing
    private void sunk(GuiGraphics g, int x, int y, int w, int h) { x += leftPos; y += topPos; g.fill(x - 1, y - 1, x + w, y + h, 0xFF373737); g.fill(x, y, x + w + 1, y + h + 1, 0xFFFFFFFF); g.fill(x, y, x + w, y + h, FIELD); }
    private void text(GuiGraphics g, Component c, int x, int y, int colour) { g.drawString(font, c, leftPos + x, topPos + y, colour, false); } private void text(GuiGraphics g, String s, int x, int y, int colour) { g.drawString(font, s, leftPos + x, topPos + y, colour, false); }
    private void right(GuiGraphics g, String s, int x, int y, int colour) { text(g, s, x - font.width(s), y, colour); }
    private void bar(GuiGraphics g, int x, int y, int w, double part, int colour) { x += leftPos; y += topPos; g.fill(x, y, x + w, y + 3, 0xFF3A3F45); g.fill(x, y, x + (int) (w * Math.clamp(part, 0, 1)), y + 3, 0xFF000000 | colour); }
    private void wrap(GuiGraphics g, Component c, int x, int y, int w, int colour, int lines) { for (var l : font.split(c, w)) { if (lines-- <= 0) return; g.drawString(font, l, leftPos + x, topPos + y, colour, false); y += 10; } }
    static String brief(double n) { double a = Math.abs(n); if (a < 10_000) return String.format(Locale.ROOT, "%,d", (long) n); String[] u = {"k", "M", "G", "T", "P", "E"}; int i = -1; while (a >= 1000 && i < u.length - 1) { a /= 1000; n /= 1000; i++; } return String.format(Locale.ROOT, a < 10 ? "%.2f%s" : a < 100 ? "%.1f%s" : "%.0f%s", n, u[i]); }

    @Override protected void renderBg(GuiGraphics g, float part, int mx, int my) {
        int x = leftPos, y = topPos, h = imageHeight; g.fill(x + 2, y, x + W - 2, y + h, 0xFF000000); g.fill(x, y + 2, x + W, y + h - 2, 0xFF000000); g.fill(x + 1, y + 1, x + W - 1, y + h - 1, 0xFFC6C6C6); g.fill(x + 1, y + 1, x + W - 2, y + 3, 0xFFFFFFFF); g.fill(x + 1, y + 1, x + 3, y + h - 2, 0xFFFFFFFF); g.fill(x + W - 3, y + 2, x + W - 1, y + h - 1, 0xFF555555); g.fill(x + 2, y + h - 3, x + W - 1, y + h - 1, 0xFF555555);
        for (var s : menu.slots) { int a = x + s.x, b = y + s.y; g.fill(a - 1, b - 1, a + 17, b + 17, 0xFF373737); g.fill(a, b, a + 17, b + 17, 0xFFFFFFFF); g.fill(a, b, a + 16, b + 16, 0xFF8B8B8B); } if (core() == null) return; tips.clear();
        switch (page) { case RUN -> run(g, mx, my); case SITE -> site(g, mx, my); case STORE -> store(g, mx, my); case MAKE -> { if (yard()) lines(g, mx, my); else if (ring()) beam(g, mx, my); else if (freight()) wants(g, mx, my); else make(g, mx, my); } }
    }
    private void run(GuiGraphics g, int mx, int my) {
        sunk(g, 8, TOP, 92, END - TOP - 2); Figure.draw(g, core(), leftPos + 10, topPos + TOP + 2, 88, END - TOP - 6, scene()); sunk(g, 106, TOP, W - 114, END - TOP - 40); int l = 110, r = W - 12, y = TOP + 4; var phase = seen.getString("phase"); var id = core().work.id(); boolean whole = seen.getBoolean("whole");
        text(g, whole ? t("phase." + id + "." + phase) : t("phase.unbuilt"), l, y, whole ? PALE : WARN); y += 11; var hold = seen.getString("holdup"); if (!hold.isEmpty()) { text(g, t("holdup." + hold), l, y, BAD); y += 11; } else if (seen.getDouble("open") > 0 && seen.getDouble("open") < 1) { bar(g, l, y + 2, r - l, seen.getDouble("open"), 0xC8D0D8); y += 11; }
        if (still()) { basin(g, l, r, y); return; } double stored = seen.getLong("stored"), most = Math.max(1, seen.getLong("capacity")); text(g, t("stored"), l, y, DIM); right(g, brief(stored) + " / " + brief(most) + " EU", r, y, PALE); y += 10; bar(g, l, y, r - l, stored / most, 0xD98A3A); y += 6; if (water(g, l, r, y, mx, my)) { volts(g); return; }
        for (var k : List.of("made", "used", "out", "in")) { double v = seen.getDouble(k); if (v < 0.5 && (k.equals("in") || k.equals("used") || k.equals("made") && !hold.isEmpty()) || k.equals("made") && seen.contains("rain")) continue; text(g, t("flow." + k), l, y, DIM); right(g, brief(v) + " EU/t", r, y, v > 0 ? PALE : DIM); y += 10; }
        if (seen.contains("tank")) { text(g, seen.getString("liquid").isEmpty() ? t("tank.empty") : Component.translatable(seen.getString("liquid")), l, y, DIM); right(g, brief(seen.getInt("tank")) + " mB", r, y, seen.getInt("tank") > 0 ? PALE : BAD); }
        if (seen.contains("rock")) { double q = seen.getDouble("ground"); text(g, t("rock.heat"), l, y, DIM); right(g, Math.round(seen.getDouble("rock") * 100) + " %" + (q > 0 ? String.format(Locale.ROOT, "  x%.2f", q) : ""), r, y, PALE); if (my >= topPos + y - 1 && my < topPos + y + 9 && mx >= leftPos + l && mx < leftPos + r) tips.add(() -> g.renderTooltip(font, t("rock.ground"), mx, my)); }
        if (seen.contains("rain")) { text(g, t("water.brook"), l, y, DIM); right(g, brief(seen.getDouble("brook") + seen.getDouble("rain")) + " EU/t", r, y, PALE); }
        if (yard()) { wrap(g, t("line.hint"), 106, END - 33, W - 190, INK, 3); return; } volts(g);
    }
    private void volts(GuiGraphics g) { text(g, t("voltage"), 106, END - 29, INK); var v = brief(seen.getLong("volt")) + " V"; text(g, v, 140 - font.width(v) / 2, END - 14, INK); }
    private void row(GuiGraphics g, Component name, String value, int l, int r, int y, int colour) { text(g, name, l, y, DIM); right(g, value, r, y, colour); } private static String one(double n) { return String.format(Locale.ROOT, "%,.1f", n); }
    /** A dam that stands makes no energy: only its water counts. */
    private boolean still() { return core() != null && core().work.id().equals("achelous") && seen.getBoolean("whole"); }
    private void basin(GuiGraphics g, int l, int r, int y) {
        double n = seen.getDouble("pond"), most = com.miophas.atlas.engine.plant.DamPlant.HOLDS, spill = seen.getDouble("spill"); row(g, t("water.pond"), brief(n) + " / " + brief(most) + " m³", l, r, y, PALE); y += 10; bar(g, l, y, r - l, n / most, LAKE); y += 6;
        row(g, t("water.stream"), one(seen.getDouble("stream")) + " m³/s", l, r, y, PALE); y += 10; row(g, t("water.drain"), one(seen.getDouble("drain")) + " m³/s", l, r, y, seen.getDouble("drain") > 0.05 ? PALE : DIM); y += 10; if (spill > 0.05) row(g, t("water.spill"), one(spill) + " m³/s", l, r, y, WARN);
    }
    private static final int LAKE = 0x5C9BC8;
    /** What the sea or the dam above gives. True: this building has such lines, and they are all that is to say. */
    private boolean water(GuiGraphics g, int l, int r, int y, int mx, int my) {
        int top = y; boolean whole = seen.getBoolean("whole"), held = !seen.getString("holdup").isEmpty(); var tip = new ArrayList<Component>();
        if (seen.contains("dam")) {
            double way = seen.getDouble("way"), bored = seen.getDouble("bored"); boolean there = seen.getBoolean("dam"), digs = there && bored < way; if (!there) { wrap(g, t("holdup.river.hint"), l, y, r - l, WARN, 3); return true; }
            if (!digs && !held) { row(g, t("flow.made"), brief(seen.getDouble("made")) + " EU/t", l, r, y, seen.getDouble("made") > 0 ? PALE : DIM); y += 10; } if (digs) { row(g, t("water.tunnel"), t("water.of", (int) bored, (int) Math.ceil(way)).getString(), l, r, y, PALE); y += 10; bar(g, l, y, r - l, bored / Math.max(1, way), 0xD98A3A); y += 6; }
            row(g, t("water.height"), t("water.blocks", (int) Math.round(seen.getDouble("height"))).getString(), l, r, y, PALE); y += 10; if (!digs) { row(g, t("water.used"), one(seen.getDouble("water")) + " m³/s", l, r, y, seen.getDouble("water") > 0 ? PALE : DIM); y += 10; }
            var at = seen.getIntArray("dam_at"); tip.add(t("water.above", Math.round(seen.getDouble("pond") * 100), one(seen.getDouble("stream")))); if (at.length == 3) tip.add(Component.literal(at[0] + " " + at[1] + " " + at[2]).withColor(DIM)); tip.add(t("water.law").copy().withColor(DIM));
        } else if (seen.contains("sea")) {
            double sea = seen.getDouble("sea"), tide = seen.getDouble("tide"); if (whole && !held) { row(g, t("flow.made"), brief(seen.getDouble("made")) + " EU/t", l, r, y, seen.getDouble("made") > 0 ? PALE : DIM); y += 10; } if (!whole || held) { row(g, t("water.sea"), Math.round(sea * 100) + " %", l, r, y, sea < 0.3 ? BAD : sea < 0.8 ? WARN : GOOD); y += 10; }
            row(g, t("water.tide"), seen.getBoolean("ocean") ? t(Math.abs(tide) < 0.18 ? "water.slack" : tide > 0 ? "water.flood" : "water.ebb", Math.round(Math.abs(tide) * 100)).getString() : t("water.no_tide").getString(), l, r, y, seen.getBoolean("ocean") ? PALE : WARN); y += 10;
            row(g, seen.getString("liquid").isEmpty() ? t("water.heavy") : Component.translatable(seen.getString("liquid")), brief(seen.getInt("tank")) + " mB", l, r, y, seen.getInt("tank") > 0 ? PALE : DIM); y += 10; tip.add(t("water.moon")); tip.add(t("water.goods").copy().withColor(DIM));
        } else return false;
        if (!tip.isEmpty() && mx >= leftPos + l && mx < leftPos + r && my >= topPos + top - 1 && my < topPos + y) tips.add(() -> g.renderTooltip(font, tip.stream().flatMap(c -> font.split(c, 180).stream()).toList(), mx, my)); return true;
    }
    private Scene scene() { return Scenes.of(core()); }

    /** One sentence: what to do next. */
    private Component advice() {
        var mode = seen.getString("job"); var why = seen.getString("why"); if (seen.getBoolean("paused")) return t("next.paused"); if (!leftEmpty()) return t("next.room");
        if (mode.equals("BUILD") || mode.equals("CLEAR") || mode.equals("REMOVE")) { if (why.startsWith("goods:")) { var k = key(why.substring(6)); return t("next.goods", Store.item(k).getDescription(), lacks(k)); } if (why.equals("power") || why.equals("full")) return t("next." + why); if (!why.isEmpty()) return t("next.at." + why, where()); return t("next.now." + mode.toLowerCase(Locale.ROOT)); }
        if (mode.equals("SURVEY")) return t("next.survey"); var s = seen.getIntArray("survey"); if (!seen.getBoolean("whole") && seen.contains("sea") && seen.getDouble("sea") < 0.3) return t("next.sea"); if (seen.getBoolean("whole")) return seen.getBoolean("run") ? t("next.runs") : t("next.start"); if (mode.equals("DONE")) return t("next.repair"); if (s.length < 7) return t("next.look"); if (s[4] > 0) return t("next.foreign", s[4]); if (s[6] > 0) return t("next.denied", s[6]); if (s[5] > 0) return t("next.away"); if (s[3] > 0 && !earth) return t("next.earth", s[3]); var b = seen.getCompound("bill"); for (var k : b.getAllKeys()) if (lacks(k) > 0) return t("next.goods", Store.item(k).getDescription(), lacks(k)); return t("next.build");
    }
    private boolean leftEmpty() { return seen.getLong("total") < Math.max(1, seen.getLong("limit")); } private static String key(String k) { return k.indexOf(':') < 0 ? Atlas.ID + ":" + k : k; } private long lacks(String k) { return Math.max(0, seen.getCompound("bill").getLong(k) - goods.getOrDefault(k, 0L)); }
    private Component where() { var w = seen.getIntArray("where"); return Component.literal(w.length == 3 ? w[0] + " " + w[1] + " " + w[2] : ""); }
    private void site(GuiGraphics g, int mx, int my) {
        int n = core().work.layouts().size(); var name = n > 1 ? t("layout." + core().work.id() + "." + core().work.layouts().get(seen.getInt("layout"))) : t("layout.only"); text(g, name, n > 1 ? 53 - font.width(name) / 2 : 8, TOP + 4, INK);
        var z = seen.getList("zones", Tag.TAG_COMPOUND); for (int i = 0, h = line(); i < Math.min(6, z.size()); i++) { var q = z.getCompound(i); int y = TOP + 21 + i * h; var id = q.getString("id"); int slash = id.indexOf('/'); text(g, slash < 0 ? t("zone." + id) : t("zone." + id.substring(0, slash), Integer.parseInt(id.substring(slash + 1)) + 1), 8, y, INK); bar(g, 8, y + 8, 72, q.getDouble("good"), q.getDouble("good") >= 1 ? 0x5FA36E : 0xD98A3A); }
        sunk(g, 104, TOP, W - 112, 46); wrap(g, advice(), 107, TOP + 3, W - 118, PALE, 3); var mode = seen.getString("job"); if (!mode.isEmpty() && !mode.equals("REST")) { bar(g, 107, TOP + 39, W - 118, seen.getDouble("done"), 0xD98A3A); }
        var gs = scene(); if (gs != null && gs.ghost.on) { var s = t("outline", gs.ghost.missing, gs.ghost.wrong); text(g, s, 107, TOP + 29, gs.ghost.wrong > 0 ? BAD : DIM); }
        // what the site needs, and how much of it lies in the store
        var b = seen.getCompound("bill"); int i = 0; for (var k : b.getAllKeys().stream().sorted(Comparator.comparingLong((String k) -> -b.getLong(k))).toList()) { if (i >= 8) break; int x = 104 + i % 8 * 18, y = TOP + 52; cell(g, k, goods.getOrDefault(k, 0L), x, y, mx, my, lacks(k) == 0 || seen.getBoolean("whole") ? GOOD : WARN, t("bill", String.format("%,d", goods.getOrDefault(k, 0L)), String.format("%,d", b.getLong(k)))); i++; }
        text(g, t("bill.title"), 104, TOP + 74, INK);
    }
    private void cell(GuiGraphics g, String k, long n, int x, int y, int mx, int my, int colour, Component more) {
        int a = leftPos + x, b = topPos + y; var s = new ItemStack(Store.item(k)); g.fill(a - 1, b - 1, a + 17, b + 17, 0xFF373737); g.fill(a, b, a + 17, b + 17, 0xFFFFFFFF); g.fill(a, b, a + 16, b + 16, 0xFF8B8B8B); g.renderItem(s, a, b); var c = n == 0 && colour != WARN ? "" : brief(n); if (!c.isEmpty()) { var p = g.pose(); p.pushPose(); p.translate(a + 16, b + 16, 200); p.scale(0.6f, 0.6f, 1); g.drawString(font, c, -font.width(c), -8, 0xFF000000 | colour, true); p.popPose(); }
        if (mx >= a && my >= b && mx < a + 16 && my < b + 16) { renderSlotHighlight(g, a, b, 0); tips.add(() -> { var l = new ArrayList<>(getTooltipFromItem(Minecraft.getInstance(), s)); if (more != null) l.add(more.copy().withColor(DIM)); g.renderComponentTooltip(font, l, mx, my); }); }
    }
    private List<String> stored() { return goods.keySet().stream().filter(this::fits).toList(); }
    private void store(GuiGraphics g, int mx, int my) { right(g, brief(seen.getLong("total")) + " / " + brief(seen.getLong("limit")), W - 10, TOP + 3, INK); var l = stored(); for (int i = 0; i < COLS * ROWS + COLS; i++) { int k = i + scroll * COLS; if (k >= l.size()) break; cell(g, l.get(k), goods.get(l.get(k)), 11 + i % COLS * 18, TOP + 19 + i / COLS * 18, mx, my, 0xFFFFFF, Component.literal(String.format("%,d", goods.get(l.get(k))))); } if (l.isEmpty()) wrap(g, t("store.empty"), 11, TOP + 24, W - 24, INK, 3); }
    private void make(GuiGraphics g, int mx, int my) {
        for (int i = 0; i < COLS * 2; i++) { int k = i + scroll * COLS; if (k >= found.size()) break; cell(g, found.get(k), goods.getOrDefault(found.get(k), 0L), 11 + i % COLS * 18, TOP + 18 + i / COLS * 18, mx, my, found.get(k).equals(chosen) ? WARN : 0xFFFFFF, null); if (found.get(k).equals(chosen)) g.renderOutline(leftPos + 10 + i % COLS * 18, topPos + TOP + 17 + i / COLS * 18, 18, 18, 0xFFD98A3A); }
        sunk(g, 8, TOP + 56, 118, END - TOP - 58); sunk(g, 130, TOP + 56, W - 138, END - TOP - 58); int y = TOP + 59; if (chosen.isEmpty() || !plan.getString("item").equals(chosen)) wrap(g, t("make.choose"), 11, y, 112, DIM, 4); else { boolean ok = plan.getBoolean("ready"); text(g, plan.getBoolean("large") ? t("make.large") : t(plan.getBoolean("begun") ? "make.begun" : ok ? "make.ready" : "make.missing"), 11, y, ok ? GOOD : WARN); y += 11;
            if (ok) { text(g, t("make.cost", brief(plan.getDouble("eu")), plan.getInt("steps")), 11, y, DIM); } var m = plan.getCompound(ok ? "takes" : "missing"); int i = 0; for (var k : m.getAllKeys()) { if (i >= 6) break; cell(g, k, m.getLong(k), 12 + i++ * 18, TOP + 84, mx, my, ok ? 0xFFFFFF : WARN, null); } }
        var o = seen.getList("orders", Tag.TAG_COMPOUND); if (o.isEmpty()) wrap(g, t("make.none"), 133, TOP + 59, W - 144, DIM, 3); for (int i = 0; i < Math.min(4, o.size()); i++) { var q = o.getCompound(i); int a = TOP + 58 + i * 12; text(g, clip(Store.item(q.getString("item")).getDescription().getString(), 66), 133, a, PALE); right(g, brief(q.getLong("count")), W - 24, a, DIM); text(g, "x", W - 18, a, BAD); bar(g, 133, a + 8, W - 158, q.getDouble("done"), 0xD98A3A); }
    }
    /** What this station wants to have. The others send it by themselves as soon as they have some to spare. */
    private void wants(GuiGraphics g, int mx, int my) {
        var spare = seen.getCompound("spare"); for (int i = 0; i < COLS * 2; i++) { int k = i + scroll * COLS; if (k >= found.size()) break; var q = found.get(k); int x = 11 + i % COLS * 18, y = TOP + 18 + i / COLS * 18; cell(g, q, spare.getLong(q), x, y, mx, my, 0xFFFFFF, t("want.spare", String.format("%,d", spare.getLong(q)))); if (q.equals(chosen)) g.renderOutline(leftPos + x - 1, topPos + y - 1, 18, 18, 0xFFD98A3A); }
        right(g, t("want.net", seen.getInt("stations")).getString(), W - 10, TOP + 3, INK); sunk(g, 8, TOP + 56, 96, END - TOP - 58); sunk(g, 108, TOP + 56, W - 116, END - TOP - 58); int y = TOP + 59;
        if (seen.getInt("stations") < 2) wrap(g, t("want.alone"), 11, y, 92, WARN, 4); else if (seen.contains("load")) { var q = seen.getCompound("load"); text(g, t("want.sends"), 11, y, GOOD); text(g, clip(brief(q.getLong("count")) + " " + Store.item(q.getString("item")).getDescription().getString(), 90), 11, y + 11, PALE); text(g, "> " + q.getInt("x") + " " + q.getInt("z"), 11, y + 22, DIM); text(g, t("want.air", seen.getInt("air")), 11, y + 36, DIM); } else if (!chosen.isEmpty()) { text(g, clip(Store.item(chosen).getDescription().getString(), 90), 11, y, PALE); text(g, t("want.here", brief(goods.getOrDefault(chosen, 0L))), 11, y + 11, DIM); text(g, t("want.there", brief(spare.getLong(chosen))), 11, y + 22, DIM); text(g, t("want.air", seen.getInt("air")), 11, y + 36, DIM); } else wrap(g, t("want.choose"), 11, y, 92, DIM, 4);
        var l = seen.getList("wants", Tag.TAG_COMPOUND); if (l.isEmpty()) wrap(g, t("want.none"), 111, y, W - 122, DIM, 4); for (int i = 0; i < Math.min(4, l.size() - first(l)); i++) { var q = l.getCompound(i + first(l)); int a = TOP + 58 + i * 12; long has = q.getLong("has"), want = q.getLong("want"), air = q.getLong("coming"); var n = brief(has) + (air > 0 ? "+" + brief(air) : "") + "/" + brief(want); text(g, clip(Store.item(q.getString("item")).getDescription().getString(), W - 24 - 111 - 4 - font.width(n)), 111, a, PALE); right(g, n, W - 24, a, has >= want ? GOOD : air > 0 ? PALE : DIM); text(g, "x", W - 18, a, BAD); bar(g, 111, a + 8, W - 136, (double) has / Math.max(1, want), has >= want ? 0x5FA36E : 0xD98A3A); }
    }
    private int row; private int first(net.minecraft.nbt.ListTag l) { return Math.clamp(row, 0, Math.max(0, l.size() - 4)); }
    private static List<net.minecraft.world.item.crafting.RecipeHolder<com.miophas.atlas.world.Transmute>> changes() { var mc = Minecraft.getInstance(); return mc.level == null ? List.of() : com.miophas.atlas.world.Transmute.all(mc.level.getRecipeManager()); }
    // ---- the lines of a switchyard
    private static int line; private static final int HALF = 117, EACH = 12; private static final int[] LIGHT = {0x6B7178, 0x6FD79A, 0xC8D0D8, 0xF2B84B, 0xF07A5E};
    private void setLine(int what, int value) { send("line", com.miophas.atlas.world.Bays.order(line, what, value), ""); }
    private void lineButtons() {
        var l = seen.getList("lines", Tag.TAG_COMPOUND); if (l.isEmpty()) return; line = Math.clamp(line, 0, l.size() - 1); var q = l.getCompound(line); boolean gives = q.getBoolean("gives"), off = q.getBoolean("off"); int v = q.getInt("tier"), y = END - 18;
        button(8, y, 54, t(gives ? "button.line.gives" : "button.line.takes"), t("button.line.way.tip"), () -> setLine(0, 0)); button(64, y, 14, Component.literal("<"), t("button.line.volt.tip"), () -> setLine(2, v - 1)).active = gives && v > 0; button(122, y, 14, Component.literal(">"), t("button.line.volt.tip"), () -> setLine(2, v + 1)).active = gives && v < 13;
        button(138, y, 56, t("button.line.rank." + q.getInt("rank")), t(gives ? "button.line.rank.tip" : "button.line.rank.in"), () -> setLine(1, 0)); button(196, y, 52, t(off ? "button.line.on" : "button.line.off"), t("button.line.off.tip"), () -> setLine(3, 0));
    }
    /** On the left the lines at the front of the yard, on the right those behind it. The one that is chosen has a frame, and the buttons below are for it. */
    private void lines(GuiGraphics g, int mx, int my) {
        var l = seen.getList("lines", Tag.TAG_COMPOUND); for (int s = 0; s < 2; s++) { int x = s == 0 ? 8 : W - 8 - HALF; sunk(g, x, TOP, HALF, 6 * EACH + 2);
            for (int i = s; i < l.size(); i += 2) { var q = l.getCompound(i); int y = TOP + 1 + i / 2 * EACH, state = Math.clamp(q.getInt("state"), 0, 4); boolean gives = q.getBoolean("gives"); double flow = q.getDouble("flow"); g.fill(leftPos + x + 3, topPos + y + 3, leftPos + x + 8, topPos + y + 8, 0xFF000000 | LIGHT[state]); text(g, String.valueOf(i + 1), x + 12, y + 2, PALE); var way = t(gives ? "line.out" : "line.in"); text(g, way, x + 25, y + 2, gives ? WARN : GOOD); if (gives) text(g, brief(q.getInt("tier") > 12 ? Integer.MAX_VALUE : 32L << 2 * q.getInt("tier")) + " V", x + 29 + font.width(way), y + 2, DIM); right(g, brief(flow), x + HALF - 3, y + 2, flow > 0.5 ? PALE : DIM);
                if (i == line) g.renderOutline(leftPos + x, topPos + y, HALF, EACH, 0xFFD98A3A); if (mx >= leftPos + x && mx < leftPos + x + HALF && my >= topPos + y && my < topPos + y + EACH) tips.add(() -> g.renderComponentTooltip(font, about(q), mx, my)); } }
        if (line < l.size()) { var q = l.getCompound(line); text(g, clip(t("line.now", line + 1, t("line.state." + Math.clamp(q.getInt("state"), 0, 4))).getString(), W - 16), 8, END - 29, INK); if (q.getBoolean("gives")) { var v = brief(q.getInt("tier") > 12 ? Integer.MAX_VALUE : 32L << 2 * q.getInt("tier")); text(g, v, 100 - font.width(v) / 2, END - 14, INK); } }
    }
    private List<Component> about(CompoundTag q) {
        var l = new ArrayList<Component>(); l.add(t("line.state." + Math.clamp(q.getInt("state"), 0, 4))); l.add(t("button.line.rank." + q.getInt("rank")).copy().withColor(DIM)); l.add(Component.literal(String.format(Locale.ROOT, "%,.0f EU/t", q.getDouble("flow"))).withColor(DIM)); double b = q.getDouble("bears"), u = q.getDouble("unmet");
        l.add((b < 0 ? t("line.alone") : b > 4e9 ? t("line.bears.all") : t("line.bears", brief(b))).copy().withColor(b >= 0 && q.getInt("state") == 4 ? BAD : DIM)); if (b >= 0 && u > 0.5) l.add(t("line.unmet", brief(u)).copy().withColor(WARN)); return l;
    }
    /** What the beam can make: each target with what comes of it. The one that is hit now is framed; a click asks for one. */
    private void beam(GuiGraphics g, int mx, int my) {
        var all = changes(); var aim = seen.getString("aim"); var now = seen.getString("hits"); net.minecraft.world.item.crafting.RecipeHolder<com.miophas.atlas.world.Transmute> over = null;
        for (int i = 0; i < 12; i++) { int k = i + scroll * 4; if (k >= all.size()) break; var r = all.get(k); int x = 10 + i % 4 * 60, y = TOP + 2 + i / 4 * 22; var id = r.id().toString(); var in = r.value().from().getItems(); var key = Store.key(in[(int) (System.currentTimeMillis() / 1000 % in.length)].getItem()); long have = 0; for (var q : in) have += goods.getOrDefault(Store.key(q.getItem()), 0L);
            cell(g, key, have, x, y, mx, my, have > 0 ? 0xFFFFFF : WARN, t("beam.target")); text(g, ">", x + 21, y + 5, INK); cell(g, Store.key(r.value().to().getItem()), goods.getOrDefault(Store.key(r.value().to().getItem()), 0L), x + 30, y, mx, my, 0xFFFFFF, t("beam.cost", brief(r.value().eu()), r.value().to().getCount())); if (id.equals(aim)) g.renderOutline(leftPos + x - 2, topPos + y - 2, 52, 21, 0xFFD98A3A); else if (id.equals(now)) g.renderOutline(leftPos + x - 2, topPos + y - 2, 52, 21, 0xFF5FA36E); }
        sunk(g, 8, TOP + 70, W - 92, END - TOP - 72); var r = all.stream().filter(q -> q.id().toString().equals(now)).findFirst().orElse(null); if (r == null) wrap(g, t(aim.isEmpty() ? "beam.none" : "beam.lacks"), 11, TOP + 73, W - 98, WARN, 3); else { text(g, t(aim.isEmpty() ? "beam.by_itself" : "beam.asked", r.value().to().getHoverName()), 11, TOP + 73, PALE); text(g, t("beam.cost", brief(r.value().eu()), r.value().to().getCount()), 11, TOP + 84, DIM); bar(g, 11, TOP + 97, W - 98, seen.getDouble("beam"), 0xD98A3A); }
    }
    private String clip(String s, int w) { return font.width(s) <= w ? s : font.plainSubstrByWidth(s, w - 6) + "…"; }
    @Override public void render(GuiGraphics g, int mx, int my, float part) { super.render(g, mx, my, part); renderTooltip(g, mx, my); tips.forEach(Runnable::run); }

    // ---- hands
    private int at(double mx, double my, int top, int rows) { int x = (int) mx - leftPos - 11, y = (int) my - topPos - top; return x < 0 || y < 0 || x >= COLS * 18 || y >= rows * 18 ? -1 : x / 18 + (y / 18 + scroll) * COLS; }
    @Override public boolean mouseClicked(double mx, double my, int b) {
        if (getFocused() instanceof EditBox e && !e.isMouseOver(mx, my)) setFocused(null);
        if (page == Page.STORE) { int i = at(mx, my, TOP + 19, ROWS + 1); var l = stored(); if (i >= 0 && i < l.size()) { send("take", b == 1 ? 1 : 64, l.get(i)); return true; } }
        if (page == Page.MAKE && yard()) { int x = (int) mx - leftPos, y = (int) my - topPos - TOP - 1, s = x >= 8 && x < 8 + HALF ? 0 : x >= W - 8 - HALF && x < W - 8 ? 1 : -1, k = s < 0 || y < 0 || y >= 6 * EACH ? -1 : y / EACH * 2 + s; if (k >= 0 && k < seen.getList("lines", Tag.TAG_COMPOUND).size()) { line = k; rebuildWidgets(); return true; } }
        if (page == Page.MAKE && ring()) { int x = (int) mx - leftPos - 8, y = (int) my - topPos - TOP, k = x < 0 || y < 0 || x >= 240 || y >= 66 || x % 60 > 52 ? -1 : x / 60 + (y / 22 + scroll) * 4; var l = changes(); if (k >= 0 && k < l.size()) { var id = l.get(k).id().toString(); send("aim", 0, id.equals(seen.getString("aim")) ? "" : id); return true; } }
        if (page == Page.MAKE && freight() && mx >= leftPos + W - 20 && mx < leftPos + W - 10 && my >= topPos + TOP + 58) { var l = seen.getList("wants", Tag.TAG_COMPOUND); int k = ((int) my - topPos - TOP - 58) / 12; if (k < 4 && k + first(l) < l.size()) { send("want", 0, l.getCompound(k + first(l)).getString("item")); return true; } }
        if (page == Page.MAKE && !ring()) { int i = at(mx, my, TOP + 18, 2); if (i >= 0 && i < found.size()) { chosen = found.get(i); plan = new CompoundTag(); ask(); return true; } var o = seen.getList("orders", Tag.TAG_COMPOUND); int k = ((int) my - topPos - TOP - 58) / 12; if (mx >= leftPos + W - 20 && mx < leftPos + W - 10 && my >= topPos + TOP + 58 && k < Math.min(4, o.size())) { send("cancel", o.getCompound(k).getInt("id"), ""); return true; } }
        return super.mouseClicked(mx, my, b);
    }
    @Override public boolean mouseScrolled(double mx, double my, double dx, double dy) { if (page == Page.MAKE && freight() && my >= topPos + TOP + 56) { var l = seen.getList("wants", Tag.TAG_COMPOUND); row = Math.clamp(first(l) - (int) Math.signum(dy), 0, Math.max(0, l.size() - 4)); return true; } if (page == Page.MAKE && ring()) { scroll = Math.clamp(scroll - (int) Math.signum(dy), 0, Math.max(0, (changes().size() + 3) / 4 - 3)); return true; } int n = page == Page.STORE ? stored().size() : page == Page.MAKE ? found.size() : 0, rows = page == Page.STORE ? ROWS + 1 : 2; scroll = Math.clamp(scroll - (int) Math.signum(dy), 0, Math.max(0, (n + COLS - 1) / COLS - rows)); return true; }
    @Override public boolean keyPressed(int key, int scan, int mods) { for (AbstractWidget w : new AbstractWidget[]{search, number}) if (w != null && w.isFocused() && key != 256) { w.keyPressed(key, scan, mods); return true; } return super.keyPressed(key, scan, mods); }
}
