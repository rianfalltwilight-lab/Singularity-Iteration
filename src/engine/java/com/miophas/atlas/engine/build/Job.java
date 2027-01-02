// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.engine.build;

import com.miophas.atlas.engine.build.Ground.Look;
import java.util.*;

/**
 * One building site. It looks at every cell before it does anything to it, so it can be stopped, damaged, unloaded or loaded
 * again at any moment and goes on from what is really there. Nothing is made from nothing: a cell that is lost is paid for
 * again, and taking the building down gives back what still stands, no more and no less.
 */
public final class Job {
    public enum Mode { /** Nothing ordered. */ REST, /** Looks at the ground, changes nothing. */ SURVEY, /** Takes ground away where the building needs room. */ CLEAR, BUILD, /** Everything stands. */ DONE, /** Takes the building down, the last cell first. */ REMOVE }
    /** What the survey found. The places are the first of each kind, as x, y, z. */
    public static final class Survey { public int free, right, soft, earth, foreign, away, denied; public final ArrayList<int[]> marks = new ArrayList<>(); public boolean complete; public boolean clear(boolean earthToo) { return foreign == 0 && denied == 0 && (earthToo || earth == 0); } }
    /** Looks at cells in one tick, cells of free room in one tick, EU for a small cube. */
    public static final int LOOKS = 512, ROOM_LOOKS = 4096, EU = 250, MARKS = 64;

    public final Sheet sheet; private final BitSet paid = new BitSet(), parts = new BitSet(), chosen = new BitSet(); private final long[] credit; /** Worth of blocks that stand from an older drawing: they count as paid when this one wants them, and are never paid out. */ private final long[] stood; private final int[] front;
    private Mode mode = Mode.REST; private boolean paused, earth; private int section, cursor, blocked, moved, rest; private long room; private double ready; private String why = ""; private int[] where; private Survey survey = new Survey();
    public Job(Sheet sheet) { this.sheet = sheet; credit = new long[sheet.goods.size()]; stood = new long[credit.length]; front = new int[sheet.sections.size()]; for (int i = 0; i < front.length; i++) if (!sheet.sections.get(i).optional()) chosen.set(i); }

    public Mode mode() { return mode; } public boolean paused() { return paused; } public Survey survey() { return survey; }
    /** What holds the work up: {@code power}, {@code away}, {@code foreign}, {@code denied}, {@code earth}, {@code full}, {@code goods:name}, or nothing; and where. */
    public String why() { return why; } public int[] where() { return where; }
    public boolean chosen(int section) { return chosen.get(section); }
    public void choose(int section, boolean on) { if (sheet.sections.get(section).optional() && mode != Mode.REMOVE && (on || front[section] == 0)) { chosen.set(section, on); if (mode == Mode.DONE || mode == Mode.BUILD) go(Mode.BUILD); } }
    public void pause(boolean on) { paused = on; }
    /** How many cells of a section are done: the picture of the building follows this. */
    public int front(int section) { return front[section]; }
    /** The cell in work now, or -1. */
    public int at() { return mode == Mode.BUILD || mode == Mode.REMOVE ? Math.clamp(cursor, 0, sheet.size() - 1) : -1; }
    public double progress() { long a = 0, b = 0; for (int i = 0; i < front.length; i++) { var s = sheet.sections.get(i); if (!chosen.get(i) && front[i] == 0) continue; a += front[i]; b += s.to() - s.from(); } return b == 0 ? 0 : (double) a / b; }
    /** Any building gets done in one to six minutes. */
    public double rate() { return Math.clamp(sheet.size() / 2400.0, 3, 16); }

    public void look() { if (mode == Mode.REST || mode == Mode.DONE) { survey = new Survey(); go(Mode.SURVEY); } }
    /** Begins or goes on. {@code earth}: natural ground may be taken away. */
    public void build(boolean earth) { this.earth = earth; paused = false; go(Mode.CLEAR); room = 0; }
    /** Looks at everything again and sets right what is missing. */
    public void repair() { if (mode == Mode.DONE) go(Mode.BUILD); }
    public void remove() { paused = false; go(Mode.REMOVE); }
    private void go(Mode m) { mode = m; why = ""; where = null; blocked = moved = rest = 0; ready = 0; section = m == Mode.REMOVE ? sheet.sections.size() - 1 : 0; cursor = m == Mode.REMOVE ? sheet.size() - 1 : 0; }

    public void step(Ground g) {
        if (paused || mode == Mode.REST || mode == Mode.DONE) return; if (rest > 0) { rest--; return; }
        switch (mode) { case SURVEY -> scan(g); case CLEAR -> room(g); case BUILD -> build(g); case REMOVE -> remove(g); default -> { } }
    }
    private void scan(Ground g) {
        for (int n = 0; n < LOOKS * 2; n++) { if (cursor >= sheet.size()) { survey.complete = true; go(front() > 0 ? Mode.DONE : Mode.REST); return; } int i = cursor++;
            switch (g.look(sheet.x[i], sheet.y[i], sheet.z[i], sheet.what[i])) { case FREE -> survey.free++; case RIGHT, OURS, KEEP -> survey.right++; case SOFT -> survey.soft++; case EARTH -> { survey.earth++; mark(i, 0); } case FOREIGN -> { survey.foreign++; mark(i, 1); } case AWAY -> survey.away++; case DENIED -> { survey.denied++; mark(i, 2); } } }
    }
    private int front() { int n = 0; for (int f : front) n += f; return n; }
    private void mark(int i, int kind) { int n = 0; for (var m : survey.marks) if (m[3] == kind) n++; if (n < MARKS) survey.marks.add(new int[]{sheet.x[i], sheet.y[i], sheet.z[i], kind}); }

    /** The space inside: ground goes when it may, what somebody has built stays. From the top down, so that nothing falls. */
    private void room(Ground g) {
        double budget = rate() * 4; if (!earth) { go(Mode.BUILD); return; }
        for (int n = 0; n < ROOM_LOOKS; n++) { long k = room; Sheet.Box b = null; for (var r : sheet.rooms) { if (k < r.size()) { b = r; break; } k -= r.size(); } if (b == null) { go(Mode.BUILD); return; }
            int w = b.x1() - b.x0(), d = b.z1() - b.z0(), x = b.x0() + (int) (k % w), z = b.z0() + (int) (k / w % d), y = b.y1() - 1 - (int) (k / w / d); var l = g.look(x, y, z, 0);
            if (l == Look.EARTH) { if (budget-- <= 0) return; if (!g.pay(EU)) { hold("power", -1); return; } g.clear(x, y, z); } room++; }
    }
    private void hold(String why, int i) { this.why = why; where = i < 0 ? null : new int[]{sheet.x[i], sheet.y[i], sheet.z[i]}; rest = 10; }

    private void build(Ground g) {
        ready = Math.min(rate() * 2, ready + rate());
        for (int n = 0; n < LOOKS; n++) {
            while (section < front.length && (cursor >= sheet.sections.get(section).to() || !chosen.get(section))) { section++; if (section < front.length) cursor = sheet.sections.get(section).from(); }
            if (section >= front.length) { if (blocked == 0 && moved == 0) { go(Mode.DONE); return; } int b = blocked; var w = why; var p = where; go(Mode.BUILD); blocked = 0; if (b > 0) { why = w; where = p; rest = 40; } return; }
            var s = sheet.sections.get(section); int i = cursor;
            if (!parts.get(section)) { String lacks = machines(g, s.parts(), true); if (lacks != null) { hold("goods:" + lacks, -1); return; } parts.set(section); }
            var l = g.look(sheet.x[i], sheet.y[i], sheet.z[i], sheet.what[i]); boolean mine = paid.get(i);
            if (l == Look.RIGHT && mine || l == Look.KEEP) { next(i, s); continue; }
            if (mine && l != Look.RIGHT && l != Look.AWAY && l != Look.DENIED) { paid.clear(i); mine = false; }   // it is gone: whoever took it has it, so the next one is paid for again
            // it stands already, placed by hand or left from an older drawing
            if (l == Look.RIGHT) { if (stood(i)) paid.set(i); next(i, s); continue; }
            if (l == Look.AWAY || l == Look.FOREIGN || l == Look.DENIED || l == Look.EARTH && !earth) { if (blocked++ == 0) { why = l.name().toLowerCase(Locale.ROOT); where = new int[]{sheet.x[i], sheet.y[i], sheet.z[i]}; } next(i, s); continue; }
            if (ready < 1) return;
            if (!mine) { int k = sheet.good[i], need = sheet.amount[i]; if (credit[k] < need) { if (!g.take(sheet.goods.get(k), 1)) { hold("goods:" + sheet.goods.get(k), i); return; } credit[k] += sheet.unit; } }
            if (l == Look.OURS && !g.salvage(sheet.x[i], sheet.y[i], sheet.z[i])) { hold("full", i); return; }
            { if (!g.pay((long) EU * sheet.amount[i])) { hold("power", i); return; } if (l == Look.EARTH && !g.clear(sheet.x[i], sheet.y[i], sheet.z[i]) || !g.place(sheet.x[i], sheet.y[i], sheet.z[i], sheet.what[i])) { if (blocked++ == 0) { why = "denied"; where = new int[]{sheet.x[i], sheet.y[i], sheet.z[i]}; } next(i, s); continue; } ready--; moved++; }
            if (!mine) { credit[sheet.good[i]] -= sheet.amount[i]; paid.set(i); } if (blocked == 0) { why = ""; where = null; } next(i, s);
        }
    }
    private boolean stood(int i) { int k = sheet.good[i]; if (stood[k] < sheet.amount[i]) return false; stood[k] -= sheet.amount[i]; return true; }
    private void next(int i, Sheet.Section s) { cursor = i + 1; front[section] = Math.max(front[section], cursor - s.from()); }

    /** Takes or gives the machines of a section, all of them or none. Returns what is missing. */
    private static String machines(Ground g, Map<String, Integer> parts, boolean take) {
        var done = new ArrayList<Map.Entry<String, Integer>>();
        for (var e : parts.entrySet()) { if (take ? g.take(e.getKey(), e.getValue()) : g.give(e.getKey(), e.getValue())) { done.add(e); continue; } for (var d : done) { if (take) g.give(d.getKey(), d.getValue()); else g.take(d.getKey(), d.getValue()); } return e.getKey(); } return null;
    }

    private void remove(Ground g) {
        ready = Math.min(rate() * 4, ready + rate() * 2);
        for (int n = 0; n < LOOKS; n++) {
            while (section >= 0 && cursor < sheet.sections.get(section).from()) { if (parts.get(section)) { if (machines(g, sheet.sections.get(section).parts(), false) != null) { hold("full", -1); return; } parts.clear(section); } front[section] = 0; section--; if (section >= 0) cursor = sheet.sections.get(section).to() - 1; }
            if (section < 0) { if (blocked > 0) { var p = where; go(Mode.REMOVE); why = "away"; where = p; rest = 40; return; } if (!settle(g)) { section = 0; cursor = -1; hold("full", -1); return; } go(Mode.REST); return; }
            int i = cursor; var l = g.look(sheet.x[i], sheet.y[i], sheet.z[i], sheet.what[i]);
            if (l == Look.AWAY) { if (blocked++ == 0) { why = "away"; where = new int[]{sheet.x[i], sheet.y[i], sheet.z[i]}; } back(i); continue; }
            boolean there = l == Look.RIGHT || l == Look.OURS; if (!there) { paid.clear(i); back(i); continue; } if (ready < 1) return;
            if (l == Look.RIGHT && !paid.get(i) && stood(i)) paid.set(i); boolean own = paid.get(i) && l == Look.RIGHT; if (own) { int k = sheet.good[i]; if (credit[k] + sheet.amount[i] >= sheet.unit) { if (!g.give(sheet.goods.get(k), 1)) { hold("full", i); return; } credit[k] -= sheet.unit; } credit[k] += sheet.amount[i]; paid.clear(i); }
            if (there) { if (own) g.clear(sheet.x[i], sheet.y[i], sheet.z[i]); else { if (!g.salvage(sheet.x[i], sheet.y[i], sheet.z[i])) { hold("full", i); return; } paid.clear(i); } ready--; } if (blocked == 0) { why = ""; where = null; } back(i);
        }
    }
    private void back(int i) { cursor = i - 1; front[section] = Math.min(front[section], i - sheet.sections.get(section).from()); }
    /** At the very end what was paid makes whole pieces again. What is left of a begun piece comes back as plain modules, {@link #PLAIN} of each good. */
    private boolean settle(Ground g) { for (int k = 0; k < credit.length; k++) { while (credit[k] >= sheet.unit) { if (!g.give(sheet.goods.get(k), 1)) return false; credit[k] -= sheet.unit; } int n = (int) (credit[k] / 8); if (n > 0) { if (!g.give(PLAIN[k], n)) return false; credit[k] = 0; } stood[k] = 0; } return true; }
    private static final String[] PLAIN = {"hull", "frame", "base", "coil", "window"};
    /** Before another drawing takes over: what is not there any more does not count as paid. False when a part cannot be seen now. */
    public boolean audit(Ground g) { for (int i = paid.nextSetBit(0); i >= 0; i = paid.nextSetBit(i + 1)) { var l = g.look(sheet.x[i], sheet.y[i], sheet.z[i], sheet.what[i]); if (l == Look.AWAY) return false; if (l != Look.RIGHT) paid.clear(i); } return true; }

    /**
     * Takes over the site of another drawing of the same building. A place in the old sheet, moved by {@code d}, is the same place here. What was
     * paid there and is wanted here just so stays paid; the rest has to go: the answer names its places in the old sheet. Its worth comes with
     * {@link #refund} when it is really gone, and not before.
     */
    public int[] adopt(Job from, int dx, int dy, int dz) {
        var at = new HashMap<Long, Integer>(); for (int i = 0; i < sheet.size(); i++) at.put(com.miophas.atlas.engine.geom.LongMap.key(sheet.x[i], sheet.y[i], sheet.z[i]), i); var go = new ArrayList<Integer>(); var old = from.sheet;
        for (int i = from.paid.nextSetBit(0); i >= 0; i = from.paid.nextSetBit(i + 1)) { var j = at.get(com.miophas.atlas.engine.geom.LongMap.key(old.x[i] + dx, old.y[i] + dy, old.z[i] + dz)); if (j != null && sheet.what[j] == old.what[i]) paid.set(j); else go.add(i); }
        for (int k = 0; k < credit.length; k++) { credit[k] += from.credit[k]; stood[k] += from.stood[k]; } for (int i = 0; i < old.sections.size(); i++) for (int j = 0; j < front.length; j++) if (old.sections.get(i).id().equals(sheet.sections.get(j).id())) { if (from.parts.get(i)) parts.set(j); if (sheet.sections.get(j).optional()) chosen.set(j, from.chosen.get(i)); }
        if (from.mode != Mode.REST) go(Mode.BUILD); return go.stream().mapToInt(Integer::intValue).toArray();
    }
    /** The worth of a block that the old drawing had and that has now been taken away. */
    public void refund(int good, int amount) { credit[good] += amount; }
    /** All that was given to the site and does not stand: the machines and what is left of begun pieces. The site has nothing of it afterwards. */
    public Map<String, Long> hand() {
        var o = new HashMap<String, Long>(); for (int i = parts.nextSetBit(0); i >= 0; i = parts.nextSetBit(i + 1)) sheet.sections.get(i).parts().forEach((k, n) -> o.merge(k, (long) n, Long::sum)); parts.clear();
        for (int k = 0; k < credit.length; k++) { if (credit[k] >= sheet.unit) o.merge(sheet.goods.get(k), credit[k] / sheet.unit, Long::sum); long n = credit[k] % sheet.unit / 8; if (n > 0) o.merge(PLAIN[k], n, Long::sum); credit[k] = stood[k] = 0; } return o;
    }

    // ---- saving
    public record State(String mode, boolean paused, boolean earth, int cells, long[] paid, long[] parts, long[] chosen, long[] credit, long[] spent, long[] stood, int[] front) { }
    public State save() { var spent = new long[credit.length]; for (int i = paid.nextSetBit(0); i >= 0; i = paid.nextSetBit(i + 1)) spent[sheet.good[i]] += sheet.amount[i]; return new State(mode.name(), paused, earth, sheet.size(), paid.toLongArray(), parts.toLongArray(), chosen.toLongArray(), credit.clone(), spent, stood.clone(), front.clone()); }
    /** Goes on from a saved state. Work begins at the front again: it looks before it acts, so nothing is done twice. */
    public void load(State s) {
        if (s.credit.length != credit.length) return; System.arraycopy(s.credit, 0, credit, 0, credit.length); if (s.stood.length == stood.length) System.arraycopy(s.stood, 0, stood, 0, stood.length);
        if (s.cells != sheet.size() || s.front.length != front.length) { for (int k = 0; k < credit.length; k++) stood[k] += s.spent[k]; if (s.front.length == front.length) { parts.clear(); parts.or(BitSet.valueOf(s.parts)); chosen.or(BitSet.valueOf(s.chosen)); } if (!s.mode.equals("REST")) go(Mode.BUILD); return; }   // a newer drawing: what was paid counts for it
        paid.clear(); paid.or(BitSet.valueOf(s.paid)); parts.clear(); parts.or(BitSet.valueOf(s.parts)); chosen.clear(); chosen.or(BitSet.valueOf(s.chosen)); System.arraycopy(s.front, 0, front, 0, front.length); paused = s.paused; earth = s.earth; go(Mode.valueOf(s.mode)); if (mode == Mode.SURVEY) mode = front() > 0 ? Mode.DONE : Mode.REST;
    }
}
